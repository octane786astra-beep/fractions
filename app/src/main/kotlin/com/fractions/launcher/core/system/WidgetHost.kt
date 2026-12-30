package com.fractions.launcher.core.system

import android.app.Activity
import android.app.ActivityOptions
import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.util.SizeF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.RemoteViews
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.fractions.launcher.core.data.AppStartable
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.text.Collator
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** A widget that another app offers. */
@Immutable
data class HostableWidget(val provider: ComponentName, val userSerial: Long, val label: String, val shape: WidgetShape? = null)

/** What an app says about the size of its widget. Lengths in dp, 0 where it says nothing. */
@Immutable
data class WidgetShape(
    val minWidth: Float,
    val minHeight: Float,
    val minResizeWidth: Float = 0f,
    val minResizeHeight: Float = 0f,
    val maxResizeWidth: Float = 0f,
    val maxResizeHeight: Float = 0f,
    /** The size the app wishes for, in cells of a home screen grid. */
    val targetColumns: Int = 0,
    val targetRows: Int = 0,
    val horizontal: Boolean = true,
    val vertical: Boolean = true,
)

/** An app together with the widgets it offers. */
@Immutable
data class WidgetApp(
    val packageName: String,
    val userSerial: Long,
    val label: String,
    /** Null for apps without an entry in the app list. They carry their own [icon] instead. */
    val key: AppKey?,
    val icon: ImageBitmap?,
    val widgets: List<HostableWidget>,
)

/** How a widget looks before it is added. */
sealed interface WidgetPreview {
    /** A picture that the app supplies. */
    class Picture(val image: ImageBitmap) : WidgetPreview

    /** Real views, which take the size that the widget will have. */
    class Views(val create: (Context) -> View) : WidgetPreview
}

/** The app behind a widget that is already on the page. */
@Immutable
data class HostedWidgetApp(val label: String, val key: AppKey?, val icon: ImageBitmap?)

/** Hosts the widgets of other apps. Widget views need the main thread; everything that may be slow is a suspend function. */
@Singleton
class WidgetHost @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val catalog: AppCatalog,
) : AppStartable {
    private val manager = AppWidgetManager.getInstance(context)
    private val users = context.getSystemService(UserManager::class.java)
    private val packages = context.packageManager
    private val density = context.resources.displayMetrics
    private val host = Host()

    /** The corner radius of widgets on this phone. */
    private val corner: Float =
        if (Build.VERSION.SDK_INT >= 31) context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) else OLD_CORNER_DP * density.density

    /**
     * The views on screen by widget id. A pinned card can show the same widget twice, but Android updates only the newest view.
     * Known limit: we pass on normal updates, but there is no public way to pass on new list entries to the older view.
     */
    private val views = HashMap<Int, MutableList<HostedView>>()
    private var reused: HostedView? = null

    private val _version = MutableStateFlow(0)

    /** Changes when providers were installed, updated or removed. */
    val version: StateFlow<Int> = _version.asStateFlow()

    private val versions = HashMap<Int, MutableStateFlow<Int>>()

    /** Changes when the app behind this one widget was updated, so that the others stay as they are. */
    fun versionOf(widgetId: Int): StateFlow<Int> = versionFlow(widgetId)

    private fun versionFlow(widgetId: Int) = versions.getOrPut(widgetId) { MutableStateFlow(0) }

    /** Listens for updates exactly while one of our activities is visible. */
    override fun start() {
        (context as Application).registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var visible = 0

            override fun onActivityStarted(activity: Activity) {
                // Throws when the system server is restarting. The next start tries again.
                if (visible++ == 0) runCatching { host.startListening() }
            }

            override fun onActivityStopped(activity: Activity) {
                if (--visible == 0) runCatching { host.stopListening() }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    // Finding widgets

    suspend fun installed(): List<WidgetApp> = withContext(Dispatchers.IO) {
        val apps = catalog.apps.filterNotNull().first()
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        users.userProfiles.flatMap { user ->
            val serial = users.getSerialNumberForUser(user)
            // A locked work profile throws; it simply offers nothing.
            runCatching { manager.getInstalledProvidersForProfile(user) }.getOrDefault(emptyList())
                .filter(::isOffered)
                .groupBy { it.provider.packageName }
                .map { (packageName, providers) ->
                    val app = describe(packageName, serial, apps)
                    WidgetApp(
                        packageName, serial, app.label, app.key, app.icon,
                        providers.map { HostableWidget(it.provider, serial, it.loadLabel(packages).orEmpty().trim().ifEmpty { app.label }, shapeOf(it)) },
                    )
                }
        }.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    private fun isOffered(info: AppWidgetProviderInfo): Boolean {
        val forHome = info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0
        val hidden = Build.VERSION.SDK_INT >= 28 && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
        return forHome && !hidden && info.provider.packageName != context.packageName
    }

    private fun describe(packageName: String, serial: Long, apps: List<AppInfo>): HostedWidgetApp {
        val app = apps.firstOrNull { it.packageName == packageName && it.key.userSerial == serial }
        if (app != null) return HostedWidgetApp(app.label, app.key, null)
        return try {
            val info = packages.getApplicationInfo(packageName, 0)
            HostedWidgetApp(packages.getApplicationLabel(info).toString(), null, packages.getApplicationIcon(info).toImage(ICON_PX))
        } catch (e: PackageManager.NameNotFoundException) {
            HostedWidgetApp(packageName, null, null)
        }
    }

    /** The best preview that the app supplies for its widget: with the user's own content, with sample content, or a picture. */
    suspend fun preview(widget: HostableWidget): WidgetPreview? = withContext(Dispatchers.IO) {
        val info = runCatching { providerInfo(widget) }.getOrNull() ?: return@withContext null
        generatedPreview(info) ?: layoutPreview(info)
            ?: runCatching { info.loadPreviewImage(context, density.densityDpi)?.toImage(PREVIEW_PX) }.getOrNull()?.let { WidgetPreview.Picture(it) }
    }

    private fun generatedPreview(info: AppWidgetProviderInfo): WidgetPreview? {
        val home = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
        if (Build.VERSION.SDK_INT < 35 || info.generatedPreviewCategories and home == 0) return null
        val views = runCatching { manager.getWidgetPreview(info.provider, info.profile, home) }.getOrNull() ?: return null
        return WidgetPreview.Views { previewView(it, info, views) }
    }

    private fun layoutPreview(info: AppWidgetProviderInfo): WidgetPreview? {
        if (Build.VERSION.SDK_INT < 31 || info.previewLayout == 0) return null
        val sample = info.clone().apply { initialLayout = info.previewLayout }
        return WidgetPreview.Views { previewView(it, sample, null) }
    }

    /** Without [content] the view shows the first layout of [info]. */
    private fun previewView(activityContext: Context, info: AppWidgetProviderInfo, content: RemoteViews?): View =
        HostedView(activityContext).apply {
            setAppWidget(AppWidgetManager.INVALID_APPWIDGET_ID, info)
            updateAppWidget(content)
        }

    /** Null when the app behind the widget was removed. */
    suspend fun appOf(widgetId: Int): HostedWidgetApp? = withContext(Dispatchers.IO) {
        val info = manager.getAppWidgetInfo(widgetId) ?: return@withContext null
        val apps = catalog.apps.filterNotNull().first()
        describe(info.provider.packageName, users.getSerialNumberForUser(info.profile), apps)
    }

    private fun providerInfo(widget: HostableWidget): AppWidgetProviderInfo? {
        val user = users.getUserForSerialNumber(widget.userSerial) ?: return null
        return manager.getInstalledProvidersForProfile(user).firstOrNull { it.provider == widget.provider }
    }

    // Adding and removing

    fun allocateId(): Int = host.allocateAppWidgetId()

    /** Every id we own, including ids left over from a setup that was interrupted. */
    fun ownedIds(): List<Int> = host.appWidgetIds.toList()

    fun delete(widgetId: Int) {
        versions -= widgetId
        host.deleteAppWidgetId(widgetId)
    }

    /**
     * False when the user has to agree first: show [bindIntent] then. [size] comes from [sizeOptions], so that the first thing the app
     * draws already fits.
     */
    fun bind(widgetId: Int, widget: HostableWidget, size: Bundle?): Boolean {
        val user = users.getUserForSerialNumber(widget.userSerial) ?: return false
        return manager.bindAppWidgetIdIfAllowed(widgetId, user, widget.provider, size)
    }

    fun bindIntent(widgetId: Int, widget: HostableWidget, size: Bundle?): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, widget.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, users.getUserForSerialNumber(widget.userSerial))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, size)

    /**
     * Opens the widget's own setup screen. Its answer arrives in the activity's onActivityResult.
     * Returns false when there is nothing to set up, or when setup can wait until the user asks for it.
     */
    fun configure(activity: Activity, widgetId: Int, requestCode: Int): Boolean {
        val info = manager.getAppWidgetInfo(widgetId) ?: return false
        if (info.configure == null) return false
        val canWait = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        if (Build.VERSION.SDK_INT >= 28 && info.widgetFeatures and canWait == canWait) return false
        return openSetup(activity, widgetId, requestCode)
    }

    private fun openSetup(activity: Activity, widgetId: Int, requestCode: Int): Boolean {
        // From Android 14 on, the sender must say that its own visible window may open the activity.
        val options = if (Build.VERSION.SDK_INT >= 34) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else {
            null
        }
        return try {
            host.startAppWidgetConfigureActivityForResult(activity, widgetId, 0, requestCode, options)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

    /** Null when the app no longer offers the widget. */
    suspend fun shapeOf(widget: HostableWidget): WidgetShape? = withContext(Dispatchers.IO) {
        runCatching { providerInfo(widget) }.getOrNull()?.let(::shapeOf)
    }

    /** Null when the widget no longer exists. */
    fun shapeOf(widgetId: Int): WidgetShape? = infoOf(widgetId)?.let(::shapeOf)

    private fun shapeOf(info: AppWidgetProviderInfo): WidgetShape {
        fun dp(pixels: Int) = pixels / density.density
        val fromS = Build.VERSION.SDK_INT >= 31
        return WidgetShape(
            minWidth = dp(info.minWidth), minHeight = dp(info.minHeight),
            minResizeWidth = dp(info.minResizeWidth), minResizeHeight = dp(info.minResizeHeight),
            maxResizeWidth = if (fromS) dp(info.maxResizeWidth) else 0f, maxResizeHeight = if (fromS) dp(info.maxResizeHeight) else 0f,
            targetColumns = if (fromS) info.targetCellWidth else 0, targetRows = if (fromS) info.targetCellHeight else 0,
            horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
            vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
        )
    }

    /** The views on screen know their provider already, which saves a call to the system. */
    private fun infoOf(widgetId: Int): AppWidgetProviderInfo? = views[widgetId]?.lastOrNull()?.appWidgetInfo ?: manager.getAppWidgetInfo(widgetId)

    /** Whether the widget has a setup screen that may be opened again. */
    fun canSetUp(widgetId: Int): Boolean {
        val info = infoOf(widgetId) ?: return false
        return Build.VERSION.SDK_INT >= 28 && info.configure != null &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
    }

    /** Opens the setup screen of a widget that is already on the page. Its app updates the widget itself. */
    fun setUpAgain(activity: Activity, widgetId: Int) = openSetup(activity, widgetId, REQUEST_AGAIN)

    // Showing

    /** Null when the widget no longer exists. Give the view back with [release]. */
    fun createView(activityContext: Context, widgetId: Int): View? {
        val info = manager.getAppWidgetInfo(widgetId) ?: return null
        val view = host.createView(activityContext, widgetId, info) as HostedView
        views.getOrPut(widgetId) { mutableListOf() } += view
        return view
    }

    fun release(view: View) {
        val hosted = view as? HostedView ?: return
        val siblings = views[hosted.appWidgetId] ?: return
        val wasNewest = siblings.lastOrNull() === hosted
        siblings -= hosted
        val next = siblings.lastOrNull()
        if (next == null) {
            views -= hosted.appWidgetId
        } else if (wasNewest) {
            // Creating the view "again" makes the remaining one receive the updates.
            val info = manager.getAppWidgetInfo(hosted.appWidgetId) ?: return
            reused = next
            host.createView(next.context, hosted.appWidgetId, info)
            reused = null
        }
    }

    /** Tells the provider how much room its widget has, so that it can choose a layout. */
    suspend fun setSize(widgetId: Int, widthDp: Int, heightDp: Int, columns: Int, rows: Int) = withContext(Dispatchers.IO) {
        runCatching {
            val known = manager.getAppWidgetOptions(widgetId)
            // Every call wakes the other app, so an unchanged size is not sent again.
            val same = known.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) == widthDp &&
                known.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) == heightDp &&
                known.getInt(OPTION_SAMSUNG_COLUMNS) == columns && known.getInt(OPTION_SAMSUNG_ROWS) == rows
            if (!same) {
                manager.updateAppWidgetOptions(widgetId, sizeOptions(widthDp, heightDp, columns, rows))
            }
        }
        Unit
    }

    /**
     * We give widgets no padding, so the size is the one that the app can fill. Samsung's own widgets also look at the number of cells,
     * which its home screen tells them.
     */
    fun sizeOptions(widthDp: Int, heightDp: Int, columns: Int, rows: Int) = Bundle().apply {
        putInt(OPTION_SAMSUNG_COLUMNS, columns)
        putInt(OPTION_SAMSUNG_ROWS, rows)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        if (Build.VERSION.SDK_INT >= 31) {
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
        }
    }

    private inner class Host : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
            reused ?: HostedView(context)

        override fun onProviderChanged(appWidgetId: Int, appWidget: AppWidgetProviderInfo?) {
            super.onProviderChanged(appWidgetId, appWidget)
            versionFlow(appWidgetId).update { it + 1 }
        }

        override fun onProvidersChanged() = _version.update { it + 1 }
    }

    private inner class HostedView(context: Context) : AppWidgetHostView(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var list: View? = null

        /** The page has the finger back. A list would ask for it again at once, even when it cannot scroll any further. */
        private var released = false

        init {
            // The views of a widget are built in the background, so that the page keeps moving.
            setExecutor(Dispatchers.Default.asExecutor())
        }

        /** Android adds a margin of its own, which is meant for widgets without a grid around them. */
        override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
            super.setAppWidget(appWidgetId, info)
            setPadding(0, 0, 0, 0)
        }

        /**
         * The page takes a finger that moves, so a list inside the widget could never scroll. While the finger is on a list, the page is
         * asked to wait. It gets the finger back when that moves sideways, or when the list has reached its end.
         */
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    released = false
                    list = listAt(this, event.x, event.y)
                    if (list != null) parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> list?.let { list ->
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (max(abs(dx), abs(dy)) > slop) {
                        if (abs(dx) > abs(dy) || !list.canScrollVertically(if (dy < 0) 1 else -1)) {
                            released = true
                            parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        // Decided once per touch.
                        this.list = null
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> list = null
            }
            return super.dispatchTouchEvent(event)
        }

        /** Samsung's direct call widget has no first layout. Android would show an error until the app has drawn it. */
        override fun getDefaultView(): View = if (appWidgetInfo?.initialLayout == 0) View(context) else super.getDefaultView()

        override fun requestDisallowInterceptTouchEvent(disallow: Boolean) {
            if (!disallow || !released) super.requestDisallowInterceptTouchEvent(disallow)
        }

        private fun listAt(view: View, x: Float, y: Float): View? {
            if (view.canScrollVertically(1) || view.canScrollVertically(-1)) return view
            if (view !is ViewGroup) return null
            for (index in view.childCount - 1 downTo 0) {
                val child = view.getChildAt(index)
                val childX = x + view.scrollX - child.left - child.translationX
                val childY = y + view.scrollY - child.top - child.translationY
                if (child.visibility != VISIBLE || childX < 0 || childY < 0 || childX >= child.width || childY >= child.height) continue
                listAt(child, childX, childY)?.let { return it }
            }
            return null
        }

        /**
         * Round corners as on every home screen since Android 12. A widget that rounds its own background keeps that shape.
         * Older widgets are cut to the system's radius.
         */
        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            super.onLayout(changed, left, top, right, bottom)
            val background = findViewById<View>(android.R.id.background) ?: getChildAt(0)
            if (background == null || (background.id == android.R.id.background && background.clipToOutline)) {
                clipToOutline = false
                return
            }
            val area = Rect(0, 0, background.width, background.height)
            runCatching { offsetDescendantRectToMyCoords(background, area) }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(area, corner)
            }
            clipToOutline = true
        }

        override fun updateAppWidget(remoteViews: RemoteViews?) {
            super.updateAppWidget(remoteViews)
            val siblings = views[appWidgetId] ?: return
            if (siblings.lastOrNull() === this) siblings.dropLast(1).forEach { it.updateAppWidget(remoteViews) }
        }
    }

    private fun Drawable.toImage(maxSide: Int): ImageBitmap {
        val width = if (intrinsicWidth > 0) intrinsicWidth else maxSide
        val height = if (intrinsicHeight > 0) intrinsicHeight else maxSide
        val scale = min(1f, maxSide / max(width, height).toFloat())
        val bitmap = Bitmap.createBitmap(
            (width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888,
        )
        setBounds(0, 0, bitmap.width, bitmap.height)
        draw(Canvas(bitmap))
        return bitmap.asImageBitmap()
    }

    companion object {
        fun setGrayscale(view: View, grayscale: Boolean) {
            if (grayscale) view.setLayerType(View.LAYER_TYPE_HARDWARE, GrayPaint) else view.setLayerType(View.LAYER_TYPE_NONE, null)
        }

        private const val HOST_ID = 1024
        private const val OPTION_SAMSUNG_COLUMNS = "semAppWidgetColumnSpan"
        private const val OPTION_SAMSUNG_ROWS = "semAppWidgetRowSpan"
        private const val REQUEST_AGAIN = 0x5E7
        private const val ICON_PX = 144
        private const val OLD_CORNER_DP = 16f
        private const val PREVIEW_PX = 1000
        private val GrayPaint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class WidgetHostModule {
    @Binds @IntoSet abstract fun widgetHost(impl: WidgetHost): AppStartable
}

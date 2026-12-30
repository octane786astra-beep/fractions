package com.fractions.launcher.core.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Xml
import androidx.annotation.WorkerThread
import androidx.compose.runtime.Immutable
import androidx.core.content.res.ResourcesCompat
import com.fractions.launcher.core.data.apps.AppKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

@Immutable
data class IconPack(val packageName: String, val label: String)

/** Icon packs made for ADW, Nova and similar launchers. They all list their icons in a file called appfilter.xml. */
@Singleton
class IconPacks @Inject constructor(@param:ApplicationContext private val context: Context) {
    private class Loaded(val packageName: String, val resources: Resources, val icons: Map<String, String>)

    /** Only the pack in use is kept. A large one has thousands of entries. */
    private var loaded: Loaded? = null

    suspend fun installed(): List<IconPack> = withContext(Dispatchers.IO) {
        val manager = context.packageManager
        PACK_FILTERS
            .flatMap { manager.queryIntentActivities(it, PackageManager.GET_META_DATA) }
            .distinctBy { it.activityInfo.packageName }
            .map { IconPack(it.activityInfo.packageName, it.activityInfo.applicationInfo.loadLabel(manager).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    /** The icon that [pack] has for this app, or null when it has none or is no longer installed. */
    @WorkerThread
    fun drawable(pack: String, key: AppKey, density: Int): Drawable? {
        val source = open(pack) ?: return null
        val name = source.icons[componentId(key.packageName, key.className)] ?: return null
        val id = drawableId(source, name)
        return if (id == 0) null else runCatching { ResourcesCompat.getDrawableForDensity(source.resources, id, density, null) }.getOrNull()
    }

    /** Call this when [packageName] was updated or removed. */
    @Synchronized
    fun forget(packageName: String) {
        if (loaded?.packageName == packageName) loaded = null
    }

    @Synchronized
    private fun open(pack: String): Loaded? {
        loaded?.takeIf { it.packageName == pack }?.let { return it }
        val resources = try {
            context.packageManager.getResourcesForApplication(pack)
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        }
        return Loaded(pack, resources, readFilter(pack, resources)).also { loaded = it }
    }

    /** The file is a compiled resource in most packs, and a plain file among the assets or raw resources in others. */
    private fun readFilter(pack: String, resources: Resources): Map<String, String> = try {
        val compiled = findId(resources, FILTER, "xml", pack)
        if (compiled != 0) {
            resources.getXml(compiled).use { readItems(it) }
        } else {
            val raw = findId(resources, FILTER, "raw", pack)
            val stream = if (raw != 0) resources.openRawResource(raw) else resources.assets.open("$FILTER.xml")
            stream.use { readItems(Xml.newPullParser().apply { setInput(it, null) }) }
        }
    } catch (e: IOException) {
        emptyMap()
    } catch (e: XmlPullParserException) {
        emptyMap()
    } catch (e: Resources.NotFoundException) {
        emptyMap()
    }

    private fun readItems(parser: XmlPullParser): Map<String, String> {
        val icons = HashMap<String, String>()
        while (true) {
            val event = parser.next()
            if (event == XmlPullParser.END_DOCUMENT) return icons
            if (event != XmlPullParser.START_TAG || parser.name != "item") continue
            val component = parseComponent(parser.getAttributeValue(null, "component")) ?: continue
            val drawable = parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() } ?: continue
            // Packs repeat some apps. The first entry is the one that other launchers use.
            if (component !in icons) icons[component] = drawable
        }
    }

    private fun drawableId(source: Loaded, name: String): Int {
        val id = findId(source.resources, name, "drawable", source.packageName)
        return if (id != 0) id else findId(source.resources, name, "mipmap", source.packageName)
    }

    @Suppress("DiscouragedApi")
    private fun findId(resources: Resources, name: String, type: String, pack: String): Int = resources.getIdentifier(name, type, pack)

    private companion object {
        const val FILTER = "appfilter"
        val PACK_FILTERS = listOf(
            Intent("org.adw.launcher.THEMES"),
            Intent("org.adw.launcher.icons.ACTION_PICK_ICON"),
            Intent("com.novalauncher.THEME"),
            Intent("com.gau.go.launcherex.theme"),
            Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"),
            Intent(Intent.ACTION_MAIN).addCategory("com.teslacoilsw.launcher.THEME"),
        )
    }
}

private fun componentId(packageName: String, className: String) = "$packageName/$className"

/** Turns `ComponentInfo{com.example/.Main}` into `com.example/com.example.Main`. Null for entries that name no activity. */
internal fun parseComponent(text: String?): String? {
    if (text == null || !text.startsWith("ComponentInfo{") || !text.endsWith("}")) return null
    val inside = text.removePrefix("ComponentInfo{").removeSuffix("}")
    val packageName = inside.substringBefore('/', "").trim()
    val className = inside.substringAfter('/', "").trim()
    if (packageName.isEmpty() || className.isEmpty()) return null
    return componentId(packageName, if (className.startsWith('.')) packageName + className else className)
}

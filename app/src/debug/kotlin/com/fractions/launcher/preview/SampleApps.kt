package com.fractions.launcher.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.ui.AppIconImage
import com.fractions.launcher.core.ui.AppIconSource
import kotlinx.coroutines.flow.MutableStateFlow

/** Invented apps with plain stand-in icons, for previews only. */
object SampleApps {
    private fun app(name: String, packageName: String = "com.example." + name.lowercase().replace(" ", "")) =
        AppInfo(AppKey(packageName, "Main"), name)

    val phone = app("Phone", "com.google.android.dialer")
    val messages = app("Messages", "com.google.android.apps.messaging")
    val camera = app("Camera", "com.android.camera2")
    val clock = app("Clock", "com.google.android.deskclock")
    val calculator = app("Calculator", "com.google.android.calculator")
    val settings = app("Settings", "com.android.settings")
    val gallery = app("Gallery", "com.android.gallery3d")
    val maps = app("Maps", "com.google.android.apps.maps")

    val all: List<AppInfo> = (
        listOf(phone, messages, camera, clock, calculator, settings, gallery, maps) + listOf(
            "Bankly", "Beat Studio", "Bookworm", "Chatter", "City Transit", "Daily News", "Fit Track", "Flick", "Friendly",
            "Green Garden", "Headlines", "Ideas", "Kids World", "Learnly", "Moonlight Radio", "Movie Night", "Paint Box", "Parcel",
            "Puzzle Quest", "Recipes", "Ride Share", "Sketch", "Spendwise", "Study Timer", "Taskboard", "Travel Book", "Voice Memo", "Wavelength",
        ).map { app(it) }
        ).sortedBy { it.label.lowercase() }

    fun named(vararg names: String): List<AppInfo> = names.map { name -> all.first { it.label == name } }
}

object SampleIcons : AppIconSource {
    override val version = MutableStateFlow(0)
    private val icons = HashMap<AppKey, AppIconImage>()
    override fun cached(key: AppKey) = icons.getOrPut(key) { AppIconImage(draw(key), tintable = key.hashCode() % 3 != 0) }
    override suspend fun load(key: AppKey) = cached(key)

    private fun draw(key: AppKey) = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        val tinted = key.hashCode() % 3 != 0
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (tinted) 0xFFFFFFFF.toInt() else android.graphics.Color.HSVToColor(floatArrayOf((key.hashCode() and 0xFF) * 1.4f, 0.6f, 0.85f)) }
        when ((key.hashCode() and 0xFFFF) % 3) {
            0 -> canvas.drawCircle(48f, 48f, 42f, paint)
            1 -> canvas.drawRoundRect(8f, 8f, 88f, 88f, 24f, 24f, paint)
            else -> {
                canvas.drawRoundRect(10f, 14f, 86f, 44f, 15f, 15f, paint)
                canvas.drawRoundRect(10f, 52f, 60f, 82f, 15f, 15f, paint)
            }
        }
    }.asImageBitmap()
}

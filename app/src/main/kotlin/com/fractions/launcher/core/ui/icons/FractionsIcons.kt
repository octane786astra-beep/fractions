package com.fractions.launcher.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** How one shape of an icon is painted. */
internal enum class IconInk { LINE, SOLID, BLOB }

/** One path of an icon, in a 24 x 24 grid. */
internal class IconShape(val data: String, val ink: IconInk)

/** An open or closed line. */
internal fun line(data: String): IconShape = IconShape(data, IconInk.LINE)

/** A filled area with sharp corners. */
internal fun solid(data: String): IconShape = IconShape(data, IconInk.SOLID)

/** A filled area that is also outlined, which rounds its corners. */
internal fun blob(data: String): IconShape = IconShape(data, IconInk.BLOB)

/** A circle outline. */
internal fun ring(cx: Double, cy: Double, r: Double): IconShape = IconShape(circleData(cx, cy, r), IconInk.LINE)

/** A filled circle. */
internal fun disc(cx: Double, cy: Double, r: Double): IconShape = IconShape(circleData(cx, cy, r), IconInk.SOLID)

/** A rounded rectangle outline. */
internal fun box(x: Double, y: Double, w: Double, h: Double, r: Double): IconShape {
    val corner = "a${num(r)} ${num(r)} 0 0 1"
    val data = "M${num(x + r)} ${num(y)} H${num(x + w - r)} $corner ${num(r)} ${num(r)} " +
        "V${num(y + h - r)} $corner ${num(-r)} ${num(r)} " +
        "H${num(x + r)} $corner ${num(-r)} ${num(-r)} " +
        "V${num(y + r)} $corner ${num(r)} ${num(-r)} Z"
    return IconShape(data, IconInk.LINE)
}

private fun circleData(cx: Double, cy: Double, r: Double): String {
    val arc = "a${num(r)} ${num(r)} 0 1 0"
    return "M${num(cx - r)} ${num(cy)} $arc ${num(2 * r)} 0 $arc ${num(-2 * r)} 0 Z"
}

private fun num(value: Double): String = value.toFloat().toString()

private const val GRID = 24f
private const val STROKE = 1.9f

/** Builds an icon the first time it is used. */
internal fun icon(name: String, vararg shapes: IconShape, color: Color = Color.Black, stroke: Float = STROKE): Lazy<ImageVector> = lazy {
    val brush = SolidColor(color)
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = GRID,
        viewportHeight = GRID,
    )
    shapes.forEach { shape ->
        builder.addPath(
            pathData = addPathNodes(shape.data),
            fill = if (shape.ink == IconInk.LINE) null else brush,
            stroke = if (shape.ink == IconInk.SOLID) null else brush,
            strokeLineWidth = if (shape.ink == IconInk.SOLID) 0f else stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    builder.build()
}

/** Our own line icons. They are black and take their colour from the tint they are drawn with. */
object FractionsIcons {

    // Pages, quick actions and themes

    /** In the input bar and beside web results, heavier than the other icons. */
    val SearchBold: ImageVector by icon("SearchBold", ring(10.8, 10.8, 7.1), line("M16 16 L20.3 20.3"), stroke = 2.85f)
    val Search: ImageVector by icon("Search", ring(10.4, 10.4, 6.9), line("M15.5 15.5 L20.4 20.4"))
    val Chat: ImageVector by icon(
        "Chat",
        line("M4.9 15.6 A8.6 8.6 0 1 1 8.4 19.2 L3.6 20.4 Z"),
        line("M9 10 H16 M9 13.6 H13.4"),
    )
    /** In the input bar of Conversations. */
    val ChatBold: ImageVector by icon(
        "ChatBold",
        line("M4.9 15.6 A8.6 8.6 0 1 1 8.4 19.2 L3.6 20.4 Z"),
        line("M9 10 H16 M9 13.6 H13.4"),
        stroke = 2.4f,
    )
    val ChatSetup: ImageVector by icon(
        "ChatSetup",
        line("M12.6 4.4 A8 8 0 0 0 4.5 15.8 L3.4 20.8 L8.2 19.5 A8 8 0 0 0 19.6 11.6"),
        ring(18.2, 5.8, 2.9),
    )
    val Archive: ImageVector by icon(
        "Archive",
        box(3.0, 4.0, 18.0, 4.8, 1.4),
        line("M4.8 8.8 V18 a2 2 0 0 0 2 2 H17.2 a2 2 0 0 0 2 -2 V8.8"),
        line("M12 11.6 V16.8 M9.6 14.4 L12 16.8 L14.4 14.4"),
    )
    val Unarchive: ImageVector by icon(
        "Unarchive",
        box(3.0, 4.0, 18.0, 4.8, 1.4),
        line("M4.8 8.8 V18 a2 2 0 0 0 2 2 H17.2 a2 2 0 0 0 2 -2 V8.8"),
        line("M12 17 V11.8 M9.6 14.2 L12 11.8 L14.4 14.2"),
    )
    val ThemeDark: ImageVector by icon("ThemeDark", ring(12.0, 12.0, 8.6), solid("M3.4 12 A8.6 8.6 0 0 0 20.6 12 Z"))
    val ThemeLight: ImageVector by icon("ThemeLight", ring(12.0, 12.0, 8.6))
    val ThemeSun: ImageVector by icon(
        "ThemeSun",
        ring(12.0, 12.0, 3.6),
        line("M12 4.9 V2.6 M12 19.1 V21.4 M4.9 12 H2.6 M19.1 12 H21.4"),
        line("M7 7 L5.4 5.4 M17 7 L18.6 5.4 M7 17 L5.4 18.6 M17 17 L18.6 18.6"),
    )
    val ThemeFocus: ImageVector by icon(
        "ThemeFocus",
        line("M4 16.2 a8 8 0 0 1 16 0 Z"),
        line("M2.8 19.8 H21.2 M12 8.2 V5.2 M10.2 5 H13.8"),
    )
    val Plus: ImageVector by icon("Plus", line("M12 4.8 V19.2 M4.8 12 H19.2"))
    val SettingsPills: ImageVector by icon(
        "SettingsPills",
        box(2.8, 3.6, 18.4, 7.2, 3.6),
        box(2.8, 13.2, 18.4, 7.2, 3.6),
        disc(6.8, 7.2, 1.3),
        disc(17.2, 16.8, 1.3),
    )
    val Tiles: ImageVector by icon("Tiles", box(3.0, 3.0, 12.4, 12.4, 3.0), box(8.6, 8.6, 12.4, 12.4, 3.0))
    val Layers: ImageVector by icon(
        "Layers",
        line("M12 3.8 L21 9 L12 14.2 L3 9 Z"),
        line("M3 14.8 L12 20 L21 14.8"),
    )
    val Lotus: ImageVector by icon(
        "Lotus",
        line("M12 4.2 C15.6 7.6 16.2 13 12 19.4 C7.8 13 8.4 7.6 12 4.2 Z"),
        line("M8.3 10.4 C6.6 9.4 4.8 9 2.9 9.2 C3 15 6.4 19 12 19.4"),
        line("M15.7 10.4 C17.4 9.4 19.2 9 21.1 9.2 C21 15 17.6 19 12 19.4"),
    )
    val Key: ImageVector by icon(
        "Key",
        ring(7.8, 16.2, 4.5),
        line("M11 13 L20 4 M15.4 8.6 L18.2 11.4 M18.6 5.4 L20.8 7.6"),
    )
    val Info: ImageVector by icon("Info", ring(12.0, 12.0, 8.8), line("M12 11.4 V16.2"), disc(12.0, 7.9, 1.2))
    val Alert: ImageVector by icon("Alert", ring(12.0, 12.0, 8.8), line("M12 7.6 V12.6"), disc(12.0, 16.1, 1.2))

    // Settings entries

    val Restart: ImageVector by icon(
        "Restart",
        line("M19.6 8.7 A8.4 8.4 0 1 0 20.3 13.4"),
        line("M20.2 4 V8.8 H15.4"),
    )
    val Onboarding: ImageVector by icon(
        "Onboarding",
        ring(5.8, 5.8, 2.6),
        ring(18.2, 5.8, 2.6),
        ring(18.2, 18.2, 2.6),
        ring(5.8, 18.2, 2.6),
        line("M8.4 5.8 H15.6 M18.2 8.4 V15.6 M15.6 18.2 H8.4"),
    )
    val Globe: ImageVector by icon(
        "Globe",
        ring(12.0, 12.0, 9.0),
        line("M12 3 C7.2 7.8 7.2 16.2 12 21 C16.8 16.2 16.8 7.8 12 3 Z M3 12 H21"),
    )
    val Home: ImageVector by icon(
        "Home",
        line("M4 10.4 L12 3.6 L20 10.4 V18.2 a2.2 2.2 0 0 1 -2.2 2.2 H6.2 a2.2 2.2 0 0 1 -2.2 -2.2 Z"),
        line("M9.4 16.2 H14.6"),
    )
    val Haptic: ImageVector by icon(
        "Haptic",
        line("M7.8 21 V13.8 a4.2 4.2 0 0 1 8.4 0 V21"),
        line("M6.4 8.8 a7.2 7.2 0 0 1 11.2 0"),
        line("M4 5.8 a10.6 10.6 0 0 1 16 0"),
    )
    val IconPack: ImageVector by icon("IconPack", box(3.0, 3.0, 11.8, 11.8, 2.6), ring(15.0, 15.0, 6.0))
    val Mountains: ImageVector by icon(
        "Mountains",
        line("M2.8 19.6 L8.8 9.8 L12.8 16.2 L15.2 12.8 L21.2 19.6 Z"),
        line("M15 8 a1.7 1.7 0 0 1 0.2 -3.3 a2.5 2.5 0 0 1 4.6 0.4 a1.5 1.5 0 0 1 -0.2 2.9 Z"),
    )
    val BlurDots: ImageVector by icon(
        "BlurDots",
        disc(9.4, 9.4, 1.9), disc(14.6, 9.4, 1.9), disc(9.4, 14.6, 1.9), disc(14.6, 14.6, 1.9),
        disc(9.4, 4.2, 1.2), disc(14.6, 4.2, 1.2), disc(9.4, 19.8, 1.2), disc(14.6, 19.8, 1.2),
        disc(4.2, 9.4, 1.2), disc(4.2, 14.6, 1.2), disc(19.8, 9.4, 1.2), disc(19.8, 14.6, 1.2),
        disc(4.6, 4.6, 0.7), disc(19.4, 4.6, 0.7), disc(4.6, 19.4, 0.7), disc(19.4, 19.4, 0.7),
    )
    val PhoneNavbar: ImageVector by icon(
        "PhoneNavbar",
        box(5.6, 2.6, 12.8, 18.8, 2.8),
        line("M9 17.6 H15 M10.2 8 L13.8 11.6 M13.8 8 L10.2 11.6"),
    )
    val Backup: ImageVector by icon(
        "Backup",
        line("M4.4 5.8 a7.6 2.8 0 1 0 15.2 0 a7.6 2.8 0 1 0 -15.2 0 Z"),
        line("M4.4 5.8 V18.2 a7.6 2.8 0 0 0 15.2 0 V5.8"),
        line("M12 17.4 V12 M9.6 14.4 L12 12 L14.4 14.4"),
    )
    val Categorize: ImageVector by icon(
        "Categorize",
        ring(6.8, 6.8, 3.5),
        box(13.7, 3.3, 7.0, 7.0, 1.4),
        line("M6.8 13.9 L10.5 20.4 H3.1 Z"),
        ring(17.2, 17.2, 3.5),
    )
    val Drawers: ImageVector by icon(
        "Drawers",
        ring(5.3, 7.2, 2.5),
        box(10.8, 4.7, 10.4, 5.0, 2.5),
        ring(5.3, 16.8, 2.5),
        box(10.8, 14.3, 10.4, 5.0, 2.5),
    )
    val InfinityOff: ImageVector by icon(
        "InfinityOff",
        line("M12 12 C10 9 8.6 7.8 6.8 7.8 a4.2 4.2 0 0 0 0 8.4 C8.6 16.2 10 15 12 12 C14 9 15.4 7.8 17.2 7.8 a4.2 4.2 0 0 1 0 8.4 C15.4 16.2 14 15 12 12 Z"),
        line("M8.4 20.4 L15.6 3.6"),
    )
    val PullDown: ImageVector by icon("PullDown", line("M4.4 4 H19.6 M12 8.4 V20 M7.2 15.2 L12 20 L16.8 15.2"))
    val Lock: ImageVector by icon(
        "Lock",
        box(4.6, 10.4, 14.8, 10.6, 2.8),
        line("M7.9 10.4 V7.1 a4.1 4.1 0 0 1 8.2 0 V10.4 M12 14.8 V17"),
        disc(12.0, 14.6, 1.4),
    )
    val Unlock: ImageVector by icon(
        "Unlock",
        box(4.6, 10.4, 14.8, 10.6, 2.8),
        line("M7.9 10.4 V7.1 a4.1 4.1 0 0 1 7.9 -1.5 M12 14.8 V17"),
        disc(12.0, 14.6, 1.4),
    )
    val Eye: ImageVector by icon(
        "Eye",
        line("M2.4 12 C5 7.6 8.2 5.6 12 5.6 C15.8 5.6 19 7.6 21.6 12 C19 16.4 15.8 18.4 12 18.4 C8.2 18.4 5 16.4 2.4 12 Z"),
        ring(12.0, 12.0, 3.0),
    )
    val EyeOff: ImageVector by icon(
        "EyeOff",
        line("M2.4 12 C5 7.6 8.2 5.6 12 5.6 C15.8 5.6 19 7.6 21.6 12 C19 16.4 15.8 18.4 12 18.4 C8.2 18.4 5 16.4 2.4 12 Z"),
        line("M15.4 12.5 A3.4 3.4 0 0 1 12.7 15.3 M8.6 11.5 A3.4 3.4 0 0 1 11.3 8.7"),
        line("M4.4 20 L19.6 4"),
    )
    val SunSmall: ImageVector by icon(
        "SunSmall",
        ring(12.0, 12.0, 3.0),
        line("M12 5.9 V4.8 M12 18.1 V19.2 M5.9 12 H4.8 M18.1 12 H19.2"),
        line("M7.7 7.7 L6.9 6.9 M16.3 7.7 L17.1 6.9 M7.7 16.3 L6.9 17.1 M16.3 16.3 L17.1 17.1"),
    )
    val Grayscale: ImageVector by icon(
        "Grayscale",
        ring(12.0, 12.0, 8.8),
        line("M18.2 5.8 L5.8 18.2 M15 9 L20.4 14.4 M12 12 L18.2 18.2 M9 15 L14.4 20.4"),
    )
    val Hourglass: ImageVector by icon(
        "Hourglass",
        line("M5.6 3.4 H18.4 M5.6 20.6 H18.4"),
        line("M7.2 3.4 V7 L12 12 L16.8 7 V3.4 M7.2 20.6 V17 L12 12 L16.8 17 V20.6"),
    )
    val Headset: ImageVector by icon(
        "Headset",
        line("M5 12.8 V10.6 a7 7 0 0 1 14 0 V12.8"),
        box(3.0, 12.8, 4.0, 5.8, 1.8),
        box(17.0, 12.8, 4.0, 5.8, 1.8),
        line("M19 18.6 C19 20.4 17 21 13.4 21"),
    )
    val ThumbUp: ImageVector by icon(
        "ThumbUp",
        box(3.0, 10.4, 4.2, 10.0, 1.4),
        line("M7.2 11.4 L10.8 3.8 C12.8 3.8 13.8 5.2 13.6 7 L13.2 9.6 H18.4 a2.4 2.4 0 0 1 2.3 2.9 L19.4 18.4 a2.6 2.6 0 0 1 -2.5 2 H7.2"),
    )
    val Share: ImageVector by icon(
        "Share",
        ring(6.0, 12.0, 2.8),
        ring(17.6, 5.8, 2.8),
        ring(17.6, 18.2, 2.8),
        line("M8.5 10.7 L15.1 7.1 M8.5 13.3 L15.1 16.9"),
    )
    val ShieldCheck: ImageVector by icon(
        "ShieldCheck",
        line("M12 2.8 L19.6 5.6 V11.4 C19.6 16 16.6 19.4 12 21.2 C7.4 19.4 4.4 16 4.4 11.4 V5.6 Z"),
        line("M8.6 11.9 L11.1 14.4 L15.5 9.7"),
    )
    val Document: ImageVector by icon(
        "Document",
        box(4.8, 2.8, 14.4, 18.4, 2.6),
        line("M8.6 8 H15.4 M8.6 12 H15.4 M8.6 16 H12.4"),
    )
    val Wrench: ImageVector by icon(
        "Wrench",
        line("M20.2 7.2 a5.2 5.2 0 0 1 -6.9 6.3 L7.4 19.4 a2 2 0 0 1 -2.8 -2.8 L10.5 10.7 a5.2 5.2 0 0 1 6.3 -6.9 L13.8 6.8 L14.3 9.7 L17.2 10.2 Z"),
    )

    // Arrows and basic actions

    val ArrowDown: ImageVector by icon("ArrowDown", line("M12 4 V20 M6 14 L12 20 L18 14"))
    val ChevronDown: ImageVector by icon("ChevronDown", line("M5.5 8.8 L12 15.3 L18.5 8.8"))
    val ChevronUp: ImageVector by icon("ChevronUp", line("M5.5 15.2 L12 8.7 L18.5 15.2"))
    val ChevronRight: ImageVector by icon("ChevronRight", line("M8.8 5.5 L15.3 12 L8.8 18.5"))
    val Back: ImageVector by icon("Back", line("M20 12 H4 M10.2 5.8 L4 12 L10.2 18.2"))
    val Close: ImageVector by icon("Close", line("M5.6 5.6 L18.4 18.4 M18.4 5.6 L5.6 18.4"))
    val Check: ImageVector by icon("Check", line("M4.4 12.6 L9.5 17.7 L19.6 6.6"))
    val Trash: ImageVector by icon(
        "Trash",
        line("M4 6.6 H20 M9 6.6 V5 a1.8 1.8 0 0 1 1.8 -1.8 H13.2 a1.8 1.8 0 0 1 1.8 1.8 V6.6"),
        line("M6 6.6 L6.8 18.8 a2 2 0 0 0 2 1.9 H15.2 a2 2 0 0 0 2 -1.9 L18 6.6"),
        line("M10.2 10.8 V16.4 M13.8 10.8 V16.4"),
    )
    val Pencil: ImageVector by icon(
        "Pencil",
        line("M4 20 L5 15.6 L15.8 4.8 a2.4 2.4 0 0 1 3.4 3.4 L8.4 19 Z M13.4 7.2 L16.8 10.6"),
    )
    val Pin: ImageVector by icon(
        "Pin",
        line("M8 3.4 H16 M9.4 3.4 V9.4 L6.4 12.8 V14.6 H17.6 V12.8 L14.6 9.4 V3.4 M12 14.6 V21"),
    )
    val Unpin: ImageVector by icon(
        "Unpin",
        line("M8 3.4 H16 M9.4 3.4 V9.4 L6.4 12.8 V14.6 H17.6 V12.8 L14.6 9.4 V3.4 M12 14.6 V21"),
        line("M3.6 4.4 L20.4 19.6"),
    )
    val Resize: ImageVector by icon(
        "Resize",
        line("M13.4 4 H20 V10.6 M20 4 L13.8 10.2 M10.6 20 H4 V13.4 M4 20 L10.2 13.8"),
    )
    val Rename: ImageVector by icon(
        "Rename",
        line("M10 6.6 H5 a2.4 2.4 0 0 0 -2.4 2.4 V15 a2.4 2.4 0 0 0 2.4 2.4 H10"),
        line("M18 6.6 H19 a2.4 2.4 0 0 1 2.4 2.4 V15 a2.4 2.4 0 0 1 -2.4 2.4 H18"),
        line("M14 3.6 V20.4 M11.8 3.6 H16.2 M11.8 20.4 H16.2"),
    )
    val Dock: ImageVector by icon(
        "Dock",
        box(3.0, 3.4, 18.0, 17.2, 3.2),
        line("M3 12.4 H21"),
        disc(7.8, 16.5, 1.3),
        disc(12.0, 16.5, 1.3),
        disc(16.2, 16.5, 1.3),
    )
    val Select: ImageVector by icon(
        "Select",
        line("M3.4 7.2 V6 a2.6 2.6 0 0 1 2.6 -2.6 H7.2 M16.8 3.4 H18 a2.6 2.6 0 0 1 2.6 2.6 V7.2"),
        line("M20.6 16.8 V18 a2.6 2.6 0 0 1 -2.6 2.6 H16.8 M7.2 20.6 H6 a2.6 2.6 0 0 1 -2.6 -2.6 V16.8"),
        line("M11 3.4 H13 M20.6 11 V13 M13 20.6 H11 M3.4 13 V11"),
        line("M8.4 12.2 L11 14.8 L15.8 9.6"),
    )
    val Dashboard: ImageVector by icon(
        "Dashboard",
        box(3.2, 3.2, 7.2, 10.2, 1.8),
        box(3.2, 16.8, 7.2, 4.0, 1.6),
        box(13.6, 3.2, 7.2, 4.0, 1.6),
        box(13.6, 10.6, 7.2, 10.2, 1.8),
    )
    val Remove: ImageVector by icon("Remove", ring(12.0, 12.0, 8.8), line("M8 12 H16"))
    val Uninstall: ImageVector by icon(
        "Uninstall",
        box(3.4, 3.4, 17.2, 17.2, 4.2),
        line("M9 9 L15 15 M15 9 L9 15"),
    )
    val Sort: ImageVector by icon(
        "Sort",
        line("M7.2 4.6 V19.4 M3.8 16 L7.2 19.4 L10.6 16"),
        line("M14 6 H20.6 M14 12 H18.8 M14 18 H17"),
    )

    // Conversations

    val Mute: ImageVector by icon(
        "Mute",
        line("M6 16.6 V10.8 a6 6 0 0 1 12 0 V16.6 M4 16.6 H20 M12 4.8 V3 M10 20.2 C10.8 21 13.2 21 14 20.2"),
        line("M3.6 4 L20.4 20.8"),
    )
    val Unmute: ImageVector by icon(
        "Unmute",
        line("M6 16.6 V10.8 a6 6 0 0 1 12 0 V16.6 M4 16.6 H20 M12 4.8 V3 M10 20.2 C10.8 21 13.2 21 14 20.2"),
    )
    val Tag: ImageVector by icon(
        "Tag",
        line("M3.4 5.4 a2 2 0 0 1 2 -2 H11.8 L20.2 11.8 a2 2 0 0 1 0 2.8 L14.6 20.2 a2 2 0 0 1 -2.8 0 L3.4 11.8 Z"),
        disc(8.0, 8.0, 1.4),
    )
    val Merge: ImageVector by icon(
        "Merge",
        line("M5 4 C5 9.4 12 9 12 14.4 V20.2 M19 4 C19 9.4 12 9 12 14.4 M8.4 16.6 L12 20.2 L15.6 16.6"),
    )
    val Unmerge: ImageVector by icon(
        "Unmerge",
        line("M12 20.4 V16 C12 10.4 6 11 6 4.2 M12 16 C12 10.4 18 11 18 4.2"),
        line("M2.8 7.4 L6 4.2 L9.2 7.4 M14.8 7.4 L18 4.2 L21.2 7.4"),
    )
    val MarkRead: ImageVector by icon("MarkRead", line("M2.4 12.8 L6.8 17.2 L15.8 7.2 M11.8 17 L12 17.2 L21.4 7.2"))
    val OpenInApp: ImageVector by icon(
        "OpenInApp",
        line("M11 4.6 H6.6 a2.6 2.6 0 0 0 -2.6 2.6 V17.4 a2.6 2.6 0 0 0 2.6 2.6 H16.8 a2.6 2.6 0 0 0 2.6 -2.6 V13"),
        line("M14.6 3.6 H20.4 V9.4 M20.4 3.6 L11.6 12.4"),
    )
    val Send: ImageVector by icon("Send", line("M20.6 3.4 L14.4 20.6 L10.6 13.4 L3.4 9.6 Z M20.6 3.4 L10.6 13.4"))
    val Copy: ImageVector by icon(
        "Copy",
        box(3.4, 8.2, 11.6, 12.4, 2.6),
        line("M8.6 5.8 V6 a2.6 2.6 0 0 1 2.6 -2.6 H18 a2.6 2.6 0 0 1 2.6 2.6 V13.2 a2.6 2.6 0 0 1 -2.2 2.6"),
    )

    // Media

    val Play: ImageVector by icon("Play", blob("M7.6 5 L18.8 12 L7.6 19 Z"))
    val Pause: ImageVector by icon("Pause", blob("M7 5.4 H9 V18.6 H7 Z"), blob("M15 5.4 H17 V18.6 H15 Z"))
    val Next: ImageVector by icon("Next", blob("M5.2 6 L14.4 12 L5.2 18 Z"), line("M18.8 5.6 V18.4"))
    val Previous: ImageVector by icon("Previous", blob("M18.8 6 L9.6 12 L18.8 18 Z"), line("M5.2 5.6 V18.4"))
    val Music: ImageVector by icon(
        "Music",
        line("M9 17.6 V5.6 L19.6 3.4 V15.4"),
        ring(6.2, 17.6, 2.8),
        ring(16.8, 15.4, 2.8),
    )
    val Person: ImageVector by icon("Person", ring(12.0, 7.8, 4.2), line("M4 20.4 a8 5.6 0 0 1 16 0"))
    val Group: ImageVector by icon(
        "Group",
        ring(9.0, 8.4, 3.7),
        line("M2.4 19.8 a6.6 5 0 0 1 13.2 0"),
        line("M15.4 4.9 a3.7 3.7 0 0 1 0 7 M18 15.2 C20.2 16 21.4 17.4 21.6 19.8"),
    )
    val Camera: ImageVector by icon(
        "Camera",
        line("M3 9.2 a2.6 2.6 0 0 1 2.6 -2.6 H7.4 L9.2 4.2 H14.8 L16.6 6.6 H18.4 a2.6 2.6 0 0 1 2.6 2.6 V17.2 a2.6 2.6 0 0 1 -2.6 2.6 H5.6 a2.6 2.6 0 0 1 -2.6 -2.6 Z"),
        ring(12.0, 13.0, 3.6),
    )
    val Image: ImageVector by icon(
        "Image",
        box(3.0, 4.0, 18.0, 16.0, 3.2),
        disc(8.2, 9.0, 1.6),
        line("M3.6 17.4 L8.6 13.4 L11.6 15.8 L15.6 11.2 L20.6 16"),
    )
    val Download: ImageVector by icon(
        "Download",
        line("M12 3.6 V15 M7.2 10.4 L12 15.2 L16.8 10.4"),
        line("M4 15.6 V17.8 a2.6 2.6 0 0 0 2.6 2.6 H17.4 a2.6 2.6 0 0 0 2.6 -2.6 V15.6"),
    )
    val Upload: ImageVector by icon(
        "Upload",
        line("M12 15.2 V3.8 M7.2 8.4 L12 3.6 L16.8 8.4"),
        line("M4 15.6 V17.8 a2.6 2.6 0 0 0 2.6 2.6 H17.4 a2.6 2.6 0 0 0 2.6 -2.6 V15.6"),
    )
    val Location: ImageVector by icon(
        "Location",
        line("M12 21.2 C7.4 16.8 5 13.2 5 10 a7 7 0 0 1 14 0 C19 13.2 16.6 16.8 12 21.2 Z"),
        ring(12.0, 10.0, 2.5),
    )

    // Calculator

    val Backspace: ImageVector by icon(
        "Backspace",
        line("M8.8 5.4 H18.6 a2.6 2.6 0 0 1 2.6 2.6 V16 a2.6 2.6 0 0 1 -2.6 2.6 H8.8 L2.8 12 Z"),
        line("M11.4 9.4 L16.6 14.6 M16.6 9.4 L11.4 14.6"),
    )
    val Divide: ImageVector by icon("Divide", line("M4.8 12 H19.2"), disc(12.0, 6.2, 1.6), disc(12.0, 17.8, 1.6))
    val Multiply: ImageVector by icon("Multiply", line("M6.8 6.8 L17.2 17.2 M17.2 6.8 L6.8 17.2"))
    val Subtract: ImageVector by icon("Subtract", line("M4.8 12 H19.2"))
    val Add: ImageVector by icon("Add", line("M12 4.8 V19.2 M4.8 12 H19.2"))
    val Percent: ImageVector by icon(
        "Percent",
        ring(7.2, 7.2, 2.7),
        ring(16.8, 16.8, 2.7),
        line("M18.6 5.4 L5.4 18.6"),
    )
    val Equals: ImageVector by icon("Equals", line("M4.8 8.8 H19.2 M4.8 15.2 H19.2"))

    // Weather

    val WeatherClearDay: ImageVector by icon(
        "WeatherClearDay",
        ring(12.0, 12.0, 4.4),
        line("M12 4.4 V2.6 M12 19.6 V21.4 M4.4 12 H2.6 M19.6 12 H21.4"),
        line("M6.6 6.6 L5.4 5.4 M17.4 6.6 L18.6 5.4 M6.6 17.4 L5.4 18.6 M17.4 17.4 L18.6 18.6"),
    )
    val WeatherClearNight: ImageVector by icon(
        "WeatherClearNight",
        line("M20.4 14.4 A8.8 8.8 0 1 1 9.6 3.6 A6.9 6.9 0 0 0 20.4 14.4 Z"),
    )
    val WeatherPartlyDay: ImageVector by icon(
        "WeatherPartlyDay",
        line("M9.4 20 a3.55 3.55 0 0 1 -0.3 -7 a4.8 4.8 0 0 1 9 -0.9 a4 4 0 0 1 -0.4 7.9 Z"),
        line("M6.4 10.7 A3.2 3.2 0 1 1 11.7 7.6"),
        line("M8.6 2.9 V2 M3.1 8.4 H2.2 M4.8 4.6 L4.1 3.9 M12.4 4.6 L13.1 3.9"),
    )
    val WeatherPartlyNight: ImageVector by icon(
        "WeatherPartlyNight",
        line("M9.4 20 a3.55 3.55 0 0 1 -0.3 -7 a4.8 4.8 0 0 1 9 -0.9 a4 4 0 0 1 -0.4 7.9 Z"),
        line("M4.6 11.8 A5.2 5.2 0 0 1 8.6 2.7 A4.2 4.2 0 0 0 13.1 7.4"),
    )
    val WeatherCloudy: ImageVector by icon(
        "WeatherCloudy",
        line("M6.8 20 a3.55 3.55 0 0 1 -0.3 -7 a4.8 4.8 0 0 1 9 -0.9 a4 4 0 0 1 -0.4 7.9 Z"),
        line("M9.4 5.8 a4.6 4.6 0 0 1 8.4 1.5 a3.6 3.6 0 0 1 2.6 6"),
    )
    val WeatherFog: ImageVector by icon(
        "WeatherFog",
        line("M7.6 14.8 a4.1 4.1 0 0 1 -0.4 -8 a5.4 5.4 0 0 1 10.2 -1 a4.6 4.6 0 0 1 -0.4 9 Z"),
        line("M5 18.2 H19 M8 21.4 H16"),
    )
    val WeatherRain: ImageVector by icon(
        "WeatherRain",
        line("M7.6 15 a4.1 4.1 0 0 1 -0.4 -8 a5.4 5.4 0 0 1 10.2 -1 a4.6 4.6 0 0 1 -0.4 9 Z"),
        line("M8.2 18.4 L7.2 21.2 M12.6 18.4 L11.6 21.2 M17 18.4 L16 21.2"),
    )
    val WeatherSnow: ImageVector by icon(
        "WeatherSnow",
        line("M7.6 15 a4.1 4.1 0 0 1 -0.4 -8 a5.4 5.4 0 0 1 10.2 -1 a4.6 4.6 0 0 1 -0.4 9 Z"),
        disc(7.8, 18.8, 1.2),
        disc(12.0, 21.0, 1.2),
        disc(16.2, 18.8, 1.2),
    )
    val WeatherThunder: ImageVector by icon(
        "WeatherThunder",
        line("M7.6 15 a4.1 4.1 0 0 1 -0.4 -8 a5.4 5.4 0 0 1 10.2 -1 a4.6 4.6 0 0 1 -0.4 9"),
        line("M12.8 11.8 L10 16.6 H14 L11.4 21.2"),
    )
    val Wind: ImageVector by icon(
        "Wind",
        line("M3 8.6 H9.6 a2.6 2.6 0 1 0 -2.6 -2.6"),
        line("M3 12.6 H17.6 a3 3 0 1 0 -3 -3"),
        line("M3 16.6 H12.4 a2.3 2.3 0 1 1 -2.3 2.3"),
    )
    val Humidity: ImageVector by icon(
        "Humidity",
        line("M12 2.8 C8.4 7 5.4 10.6 5.4 14.4 a6.6 6.6 0 0 0 13.2 0 C18.6 10.6 15.6 7 12 2.8 Z"),
        line("M9 14.8 a3 3 0 0 0 2.8 2.8"),
    )
    val Umbrella: ImageVector by icon(
        "Umbrella",
        line("M3 12.6 a9 9 0 0 1 18 0 Z M12 3.6 V2.6"),
        line("M12 12.6 V18.8 a2.3 2.3 0 0 0 4.6 0"),
    )

    // Root cards and security

    val Calculator: ImageVector by icon(
        "Calculator",
        box(4.6, 2.8, 14.8, 18.4, 3.0),
        line("M8.6 7.4 H15.4"),
        disc(8.6, 12.2, 1.2), disc(12.0, 12.2, 1.2), disc(15.4, 12.2, 1.2),
        disc(8.6, 16.6, 1.2), disc(12.0, 16.6, 1.2), disc(15.4, 16.6, 1.2),
    )
    val Converter: ImageVector by icon(
        "Converter",
        line("M4 9 H20 L15.4 4.4 M20 15 H4 L8.6 19.6"),
    )
    val Notes: ImageVector by icon(
        "Notes",
        line("M11.4 4.4 H6.2 a2.6 2.6 0 0 0 -2.6 2.6 V17.8 a2.6 2.6 0 0 0 2.6 2.6 H17 a2.6 2.6 0 0 0 2.6 -2.6 V12.6"),
        line("M9.2 14.8 L9.9 11.6 L17.8 3.7 a1.75 1.75 0 0 1 2.5 2.5 L12.4 14.1 Z"),
    )
    val Fingerprint: ImageVector by icon(
        "Fingerprint",
        line("M12 11.4 V13.4 C12 16.4 11.4 18.8 10.2 21"),
        line("M8.6 15 C8.5 16.8 8 18.4 7.2 19.8 M8.6 11.4 a3.4 3.4 0 0 1 6.8 0 V13.2 C15.4 16.2 15 18.6 14.2 20.8"),
        line("M5 15.8 V11.4 a7 7 0 0 1 12 -4.9 M18.8 9.8 C19 10.6 19 11 19 11.6 V13 C19 15 18.8 16.8 18.4 18.6"),
        line("M6.2 4.2 a9.6 9.6 0 0 1 11.6 0"),
    )

    /** Every icon with its name, for a preview sheet. */
    val all: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Search" to Search,
            "SearchBold" to SearchBold,
            "ChatBold" to ChatBold,
            "Chat" to Chat,
            "ChatSetup" to ChatSetup,
            "Archive" to Archive,
            "Unarchive" to Unarchive,
            "ThemeDark" to ThemeDark,
            "ThemeLight" to ThemeLight,
            "ThemeSun" to ThemeSun,
            "ThemeFocus" to ThemeFocus,
            "Plus" to Plus,
            "SettingsPills" to SettingsPills,
            "Tiles" to Tiles,
            "Layers" to Layers,
            "Lotus" to Lotus,
            "Key" to Key,
            "Info" to Info,
            "Alert" to Alert,
            "Restart" to Restart,
            "Onboarding" to Onboarding,
            "Globe" to Globe,
            "Home" to Home,
            "Haptic" to Haptic,
            "IconPack" to IconPack,
            "Mountains" to Mountains,
            "BlurDots" to BlurDots,
            "PhoneNavbar" to PhoneNavbar,
            "Backup" to Backup,
            "Categorize" to Categorize,
            "Drawers" to Drawers,
            "InfinityOff" to InfinityOff,
            "PullDown" to PullDown,
            "Lock" to Lock,
            "Unlock" to Unlock,
            "Eye" to Eye,
            "EyeOff" to EyeOff,
            "SunSmall" to SunSmall,
            "Grayscale" to Grayscale,
            "Hourglass" to Hourglass,
            "Headset" to Headset,
            "ThumbUp" to ThumbUp,
            "Share" to Share,
            "ShieldCheck" to ShieldCheck,
            "Document" to Document,
            "Wrench" to Wrench,
            "ArrowDown" to ArrowDown,
            "ChevronDown" to ChevronDown,
            "ChevronUp" to ChevronUp,
            "ChevronRight" to ChevronRight,
            "Back" to Back,
            "Close" to Close,
            "Check" to Check,
            "Trash" to Trash,
            "Pencil" to Pencil,
            "Pin" to Pin,
            "Unpin" to Unpin,
            "Resize" to Resize,
            "Rename" to Rename,
            "Dock" to Dock,
            "Select" to Select,
            "Dashboard" to Dashboard,
            "Remove" to Remove,
            "Uninstall" to Uninstall,
            "Sort" to Sort,
            "Mute" to Mute,
            "Unmute" to Unmute,
            "Tag" to Tag,
            "Merge" to Merge,
            "Unmerge" to Unmerge,
            "MarkRead" to MarkRead,
            "OpenInApp" to OpenInApp,
            "Send" to Send,
            "Copy" to Copy,
            "Play" to Play,
            "Pause" to Pause,
            "Next" to Next,
            "Previous" to Previous,
            "Music" to Music,
            "Person" to Person,
            "Group" to Group,
            "Camera" to Camera,
            "Image" to Image,
            "Download" to Download,
            "Upload" to Upload,
            "Location" to Location,
            "Backspace" to Backspace,
            "Divide" to Divide,
            "Multiply" to Multiply,
            "Subtract" to Subtract,
            "Add" to Add,
            "Percent" to Percent,
            "Equals" to Equals,
            "WeatherClearDay" to WeatherClearDay,
            "WeatherClearNight" to WeatherClearNight,
            "WeatherPartlyDay" to WeatherPartlyDay,
            "WeatherPartlyNight" to WeatherPartlyNight,
            "WeatherCloudy" to WeatherCloudy,
            "WeatherFog" to WeatherFog,
            "WeatherRain" to WeatherRain,
            "WeatherSnow" to WeatherSnow,
            "WeatherThunder" to WeatherThunder,
            "Wind" to Wind,
            "Humidity" to Humidity,
            "Umbrella" to Umbrella,
            "Calculator" to Calculator,
            "Converter" to Converter,
            "Notes" to Notes,
            "Fingerprint" to Fingerprint,
        )
    }
}

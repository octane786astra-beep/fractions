package com.fractions.launcher.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

private fun glyph(name: String, vararg shapes: IconShape): Lazy<ImageVector> =
    icon(name, *shapes, color = Color.White)

/**
 * Our "Fractions Icons": white line drawings for common kinds of system apps.
 * They show what an app does and never copy its logo. Other apps keep their own icon.
 */
object AppGlyphs {

    val Phone: ImageVector by glyph(
        "Phone",
        line("M5.6 3.4 H8 L10.2 8.2 L7.8 10.4 C8.9 12.9 11.1 15.1 13.6 16.2 L15.8 13.8 L20.6 16 V18.4 a2.2 2.2 0 0 1 -2.4 2.2 C10.4 20 4 13.6 3.4 5.8 a2.2 2.2 0 0 1 2.2 -2.4 Z"),
    )
    val Messages: ImageVector by glyph(
        "Messages",
        line("M5.6 4 H18.4 a2.6 2.6 0 0 1 2.6 2.6 V14.4 a2.6 2.6 0 0 1 -2.6 2.6 H11 L6.6 20.6 V17 H5.6 a2.6 2.6 0 0 1 -2.6 -2.6 V6.6 a2.6 2.6 0 0 1 2.6 -2.6 Z"),
        disc(8.0, 10.5, 1.2), disc(12.0, 10.5, 1.2), disc(16.0, 10.5, 1.2),
    )
    val Contacts: ImageVector by glyph(
        "Contacts",
        box(4.8, 2.8, 15.4, 18.4, 2.8),
        ring(12.5, 9.2, 2.5),
        line("M8.3 17 a4.2 3.2 0 0 1 8.4 0 M2.8 8 H4.8 M2.8 16 H4.8"),
    )
    val Camera: ImageVector by glyph(
        "Camera",
        line("M3 9.2 a2.6 2.6 0 0 1 2.6 -2.6 H7.4 L9.2 4.2 H14.8 L16.6 6.6 H18.4 a2.6 2.6 0 0 1 2.6 2.6 V17.2 a2.6 2.6 0 0 1 -2.6 2.6 H5.6 a2.6 2.6 0 0 1 -2.6 -2.6 Z"),
        ring(12.0, 13.0, 3.6),
    )
    val Gallery: ImageVector by glyph(
        "Gallery",
        box(3.0, 7.0, 18.0, 13.8, 2.8),
        line("M6.4 3.4 H17.6"),
        line("M3.6 18.6 L8.8 13.8 L12 16.6 L15.4 13 L20.6 17.6"),
        disc(8.0, 10.9, 1.2),
    )
    val Clock: ImageVector by glyph("Clock", ring(12.0, 12.0, 8.8), line("M12 7 V12 L15.4 14.2"))
    val Calendar: ImageVector by glyph(
        "Calendar",
        box(3.4, 4.8, 17.2, 16.0, 2.8),
        line("M3.4 10 H20.6 M8 2.8 V6.4 M16 2.8 V6.4"),
        disc(8.0, 15.4, 1.2), disc(12.0, 15.4, 1.2), disc(16.0, 15.4, 1.2),
    )
    val Calculator: ImageVector by glyph(
        "Calculator",
        box(3.4, 3.4, 17.2, 17.2, 3.4),
        line("M12 3.4 V20.6 M3.4 12 H20.6 M7.7 6.4 V9 M6.4 7.7 H9 M15 7.7 H17.6 M6.8 15.4 L8.8 17.4 M8.8 15.4 L6.8 17.4 M15 16.4 H17.6"),
    )
    val Settings: ImageVector by glyph(
        "Settings",
        line("M10.44 5.49 L10.67 3.1 L13.33 3.1 L13.56 5.49 L15.5 6.29 L17.35 4.77 L19.23 6.65 L17.71 8.5 L18.51 10.44 L20.9 10.67 L20.9 13.33 L18.51 13.56 L17.71 15.5 L19.23 17.35 L17.35 19.23 L15.5 17.71 L13.56 18.51 L13.33 20.9 L10.67 20.9 L10.44 18.51 L8.5 17.71 L6.65 19.23 L4.77 17.35 L6.29 15.5 L5.49 13.56 L3.1 13.33 L3.1 10.67 L5.49 10.44 L6.29 8.5 L4.77 6.65 L6.65 4.77 L8.5 6.29 Z"),
        ring(12.0, 12.0, 2.6),
    )
    val Browser: ImageVector by glyph(
        "Browser",
        ring(12.0, 12.0, 9.0),
        line("M12 3 C7.2 7.8 7.2 16.2 12 21 C16.8 16.2 16.8 7.8 12 3 Z M3 12 H21"),
    )
    val Mail: ImageVector by glyph("Mail", box(3.0, 5.0, 18.0, 14.0, 2.8), line("M4 7.2 L12 13.2 L20 7.2"))
    val Maps: ImageVector by glyph(
        "Maps",
        line("M3.4 6.2 L9 3.8 L15 6.2 L20.6 3.8 V17.8 L15 20.2 L9 17.8 L3.4 20.2 Z M9 3.8 V17.8 M15 6.2 V20.2"),
    )
    val Music: ImageVector by glyph(
        "Music",
        ring(8.2, 17.2, 3.2),
        line("M11.4 17.2 V3.6 C12 6.8 17.4 6.8 17.2 11.4"),
    )
    val VideoPlayer: ImageVector by glyph(
        "VideoPlayer",
        box(3.0, 4.6, 18.0, 14.8, 3.2),
        blob("M10.6 9.6 L14.6 12 L10.6 14.4 Z"),
    )
    val Store: ImageVector by glyph(
        "Store",
        line("M5.2 8 H18.8 L20 18.6 a2 2 0 0 1 -2 2.2 H6 a2 2 0 0 1 -2 -2.2 Z"),
        line("M8.4 11.6 V6.8 a3.6 3.6 0 0 1 7.2 0 V11.6"),
    )
    val Notes: ImageVector by glyph(
        "Notes",
        line("M6.4 3.4 H17.6 a2.6 2.6 0 0 1 2.6 2.6 V14.6 L14.2 20.6 H6.4 a2.6 2.6 0 0 1 -2.6 -2.6 V6 a2.6 2.6 0 0 1 2.6 -2.6 Z"),
        line("M20.2 14.6 H14.2 V20.6 M8 8 H16 M8 12 H12.4"),
    )
    val Files: ImageVector by glyph(
        "Files",
        line("M3 7 a2.4 2.4 0 0 1 2.4 -2.4 H9.4 L12 7.4 H18.6 a2.4 2.4 0 0 1 2.4 2.4 V17 a2.4 2.4 0 0 1 -2.4 2.4 H5.4 a2.4 2.4 0 0 1 -2.4 -2.4 Z M3.2 11.4 H20.8"),
    )
    val Weather: ImageVector by glyph(
        "Weather",
        line("M9.4 20 a3.55 3.55 0 0 1 -0.3 -7 a4.8 4.8 0 0 1 9 -0.9 a4 4 0 0 1 -0.4 7.9 Z"),
        line("M6.4 10.7 A3.2 3.2 0 1 1 11.7 7.6"),
        line("M8.6 2.9 V2 M3.1 8.4 H2.2 M4.8 4.6 L4.1 3.9 M12.4 4.6 L13.1 3.9"),
    )
    val Health: ImageVector by glyph(
        "Health",
        line("M12 20.4 C5.6 16 3 12.6 3 9 a4.7 4.7 0 0 1 9 -2.1 a4.7 4.7 0 0 1 9 2.1 C21 12.6 18.4 16 12 20.4 Z"),
        line("M7 12 H9.6 L11.2 9.6 L13.2 14.2 L14.6 12 H17"),
    )
    val Wallet: ImageVector by glyph(
        "Wallet",
        box(3.0, 7.0, 18.0, 13.2, 2.8),
        line("M5.4 7 L16 3.6 V7"),
        disc(16.6, 13.6, 1.5),
    )
    val Cloud: ImageVector by glyph(
        "Cloud",
        line("M7.4 18.6 a4.1 4.1 0 0 1 -0.4 -8 a5.4 5.4 0 0 1 10.2 -1 a4.6 4.6 0 0 1 -0.4 9 Z"),
    )
    val VideoCall: ImageVector by glyph(
        "VideoCall",
        box(2.8, 6.0, 12.6, 12.0, 2.8),
        line("M15.4 10.8 L21.2 7.4 V16.6 L15.4 13.2"),
    )
    val Recorder: ImageVector by glyph(
        "Recorder",
        box(9.0, 2.8, 6.0, 11.4, 3.0),
        line("M5.6 11.4 a6.4 6.4 0 0 0 12.8 0 M12 17.8 V21.2 M8.6 21.2 H15.4"),
    )
    val Radio: ImageVector by glyph(
        "Radio",
        box(3.0, 8.2, 18.0, 12.4, 2.8),
        line("M6.4 8.2 L16.8 3.4 M14.4 12.4 H17.4 M14.4 16.4 H17.4"),
        ring(8.6, 14.4, 2.6),
    )
    val Keyboard: ImageVector by glyph(
        "Keyboard",
        box(2.6, 5.6, 18.8, 12.8, 2.8),
        disc(6.8, 10.0, 1.1), disc(10.3, 10.0, 1.1), disc(13.7, 10.0, 1.1), disc(17.2, 10.0, 1.1),
        line("M8.4 14.4 H15.6"),
    )
    val Tools: ImageVector by glyph(
        "Tools",
        box(3.0, 8.0, 18.0, 12.0, 2.6),
        line("M8.4 8 V6 a2 2 0 0 1 2 -2 H13.6 a2 2 0 0 1 2 2 V8 M3 13.4 H21 M9 12 V14.8 M15 12 V14.8"),
    )
    val Security: ImageVector by glyph(
        "Security",
        line("M12 2.8 L19.6 5.6 V11.4 C19.6 16 16.6 19.4 12 21.2 C7.4 19.4 4.4 16 4.4 11.4 V5.6 Z"),
        disc(12.0, 10.6, 1.7),
        line("M12 11 V14.4"),
    )
    val Translate: ImageVector by glyph(
        "Translate",
        line("M2.8 14 L6.8 4.4 L10.8 14 M4.2 11 H9.4"),
        line("M12.8 11.4 H21.2 M17 9 V11.4 M19.8 11.4 C19 15.4 16.6 18.8 13.2 20.6 M14.2 11.4 C15 15.4 17.6 18.8 20.8 20.6"),
    )
    val Books: ImageVector by glyph(
        "Books",
        line("M12 6.6 C9.8 5 6.6 4.4 3 4.8 V18 C6.6 17.6 9.8 18.2 12 19.8 C14.2 18.2 17.4 17.6 21 18 V4.8 C17.4 4.4 14.2 5 12 6.6 Z M12 6.6 V19.8"),
    )
    val Podcast: ImageVector by glyph(
        "Podcast",
        disc(12.0, 11.0, 2.0),
        line("M8.8 14.8 A5 5 0 1 1 15.2 14.8 M7.2 17.9 A8.4 8.4 0 1 1 16.8 17.9 M12 15 V21"),
    )
    val Games: ImageVector by glyph(
        "Games",
        line("M7.6 6.4 H16.4 C19.4 6.4 20.8 8.8 21.4 12.6 C22 16.6 20.8 18.2 19.2 18.2 C17.4 18.2 16.6 15.4 14.6 15.4 H9.4 C7.4 15.4 6.6 18.2 4.8 18.2 C3.2 18.2 2 16.6 2.6 12.6 C3.2 8.8 4.6 6.4 7.6 6.4 Z"),
        line("M8.6 9.2 V12.6 M6.9 10.9 H10.3"),
        disc(14.6, 12.2, 1.15), disc(17.0, 9.8, 1.15),
    )
    val Themes: ImageVector by glyph(
        "Themes",
        line("M12 3.2 A8.8 8.8 0 0 0 12 20.8 C13.8 20.8 14.2 19.6 13.6 18.2 C12.8 16.6 13.8 15.2 15.6 15.2 H17.8 C19.8 15.2 20.8 14 20.8 12 A8.8 8.8 0 0 0 12 3.2 Z"),
        disc(7.6, 12.6, 1.3), disc(9.6, 8.2, 1.3), disc(14.6, 7.8, 1.3),
    )
    val Assistant: ImageVector by glyph(
        "Assistant",
        line("M10 5 C10.8 10 12 11.2 17 12 C12 12.8 10.8 14 10 19 C9.2 14 8 12.8 3 12 C8 11.2 9.2 10 10 5 Z"),
        line("M18.4 3.4 V7.4 M16.4 5.4 H20.4 M18.4 17 V20.2 M16.8 18.6 H20"),
    )
    val Search: ImageVector by glyph("Search", ring(10.4, 10.4, 6.9), line("M15.5 15.5 L20.4 20.4"))

    /** Every glyph with its name, for a preview sheet. */
    val all: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "Phone" to Phone,
            "Messages" to Messages,
            "Contacts" to Contacts,
            "Camera" to Camera,
            "Gallery" to Gallery,
            "Clock" to Clock,
            "Calendar" to Calendar,
            "Calculator" to Calculator,
            "Settings" to Settings,
            "Browser" to Browser,
            "Mail" to Mail,
            "Maps" to Maps,
            "Music" to Music,
            "VideoPlayer" to VideoPlayer,
            "Store" to Store,
            "Notes" to Notes,
            "Files" to Files,
            "Weather" to Weather,
            "Health" to Health,
            "Wallet" to Wallet,
            "Cloud" to Cloud,
            "VideoCall" to VideoCall,
            "Recorder" to Recorder,
            "Radio" to Radio,
            "Keyboard" to Keyboard,
            "Tools" to Tools,
            "Security" to Security,
            "Translate" to Translate,
            "Books" to Books,
            "Podcast" to Podcast,
            "Games" to Games,
            "Themes" to Themes,
            "Assistant" to Assistant,
            "Search" to Search,
        )
    }

    /**
     * The glyph for a well-known system app, or null when the app should keep its own icon.
     * Only the exact package decides. The label is used once: on some phones one package is both Phone and Contacts.
     */
    fun forApp(packageName: String, label: String): ImageVector? = when (packageName) {
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.oneplus.dialer",
        -> Phone

        "com.google.android.apps.messaging",
        "com.android.messaging",
        "com.android.mms",
        "com.samsung.android.messaging",
        "com.oneplus.mms",
        -> Messages

        "com.android.contacts",
        "com.oneplus.contacts",
        -> if (looksLikeDialer(label)) Phone else Contacts

        "com.google.android.contacts",
        "com.samsung.android.app.contacts",
        "com.samsung.android.contacts",
        -> Contacts

        "com.google.android.GoogleCamera",
        "com.google.ar.lens",
        "com.android.camera",
        "com.android.camera2",
        "com.sec.android.app.camera",
        "com.oneplus.camera",
        "com.oppo.camera",
        "com.oplus.camera",
        -> Camera

        "com.google.android.apps.photos",
        "com.google.android.apps.photosgo",
        "com.android.gallery3d",
        "com.sec.android.gallery3d",
        "com.miui.gallery",
        "com.oneplus.gallery",
        "com.coloros.gallery3d",
        -> Gallery

        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.coloros.alarmclock",
        -> Clock

        "com.google.android.calendar",
        "com.android.calendar",
        "com.samsung.android.calendar",
        "com.xiaomi.calendar",
        "com.oneplus.calendar",
        "com.coloros.calendar",
        -> Calendar

        "com.google.android.calculator",
        "com.android.calculator2",
        "com.sec.android.app.popupcalculator",
        "com.miui.calculator",
        "com.oneplus.calculator",
        "com.coloros.calculator",
        -> Calculator

        "com.android.settings",
        -> Settings

        "com.android.chrome",
        "com.android.browser",
        "com.sec.android.app.sbrowser",
        "com.mi.globalbrowser",
        "com.heytap.browser",
        -> Browser

        "com.google.android.gm",
        "com.google.android.gm.lite",
        "com.android.email",
        "com.samsung.android.email.provider",
        -> Mail

        "com.google.android.apps.maps",
        "com.google.android.apps.mapslite",
        -> Maps

        "com.google.android.apps.youtube.music",
        "com.google.android.music",
        "com.android.music",
        "com.sec.android.app.music",
        "com.miui.player",
        "com.heytap.music",
        -> Music

        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.google.android.videos",
        "com.samsung.android.video",
        "com.samsung.android.videolist",
        "com.miui.video",
        "com.miui.videoplayer",
        "com.coloros.video",
        -> VideoPlayer

        "com.android.vending",
        "com.sec.android.app.samsungapps",
        "com.xiaomi.mipicks",
        "com.heytap.market",
        "com.oppo.market",
        -> Store

        "com.google.android.keep",
        "com.samsung.android.app.notes",
        "com.miui.notes",
        "com.oneplus.note",
        "com.coloros.note",
        -> Notes

        "com.google.android.documentsui",
        "com.android.documentsui",
        "com.google.android.apps.nbu.files",
        "com.sec.android.app.myfiles",
        "com.mi.android.globalFileexplorer",
        "com.android.fileexplorer",
        "com.oneplus.filemanager",
        "com.coloros.filemanager",
        -> Files

        "com.google.android.apps.weather",
        "com.sec.android.daemonapp",
        "com.miui.weather2",
        "net.oneplus.weather",
        "com.coloros.weather",
        "com.coloros.weather2",
        -> Weather

        "com.google.android.apps.fitness",
        "com.google.android.apps.healthdata",
        "com.sec.android.app.shealth",
        "com.mi.health",
        "com.heytap.health",
        -> Health

        "com.google.android.apps.walletnfcrel",
        "com.google.android.apps.nbu.paisa.user",
        "com.samsung.android.spay",
        "com.samsung.android.spaymini",
        -> Wallet

        "com.google.android.apps.docs",
        "com.google.android.apps.subscriptions.red",
        "com.samsung.android.scloud",
        "com.miui.cloudservice",
        "com.heytap.cloud",
        -> Cloud

        "com.google.android.apps.tachyon",
        "com.google.android.apps.meetings",
        -> VideoCall

        "com.google.android.apps.recorder",
        "com.android.soundrecorder",
        "com.sec.android.app.voicenote",
        "com.oneplus.soundrecorder",
        "com.coloros.soundrecorder",
        -> Recorder

        "com.android.fmradio",
        "com.caf.fmradio",
        "com.miui.fm",
        "com.sec.android.app.fm",
        -> Radio

        "com.google.android.inputmethod.latin",
        "com.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        -> Keyboard

        "com.android.stk",
        "com.miui.compass",
        "com.coloros.compass2",
        "com.xiaomi.scanner",
        -> Tools

        "com.google.android.apps.adm",
        "com.google.android.apps.authenticator2",
        "com.samsung.android.lool",
        "com.samsung.knox.securefolder",
        "com.miui.securitycenter",
        "com.oneplus.security",
        "com.coloros.phonemanager",
        -> Security

        "com.google.android.apps.translate",
        "com.samsung.android.app.interpreter",
        -> Translate

        "com.google.android.apps.books",
        "com.google.android.apps.magazines",
        -> Books

        "com.google.android.apps.podcasts",
        -> Podcast

        "com.google.android.play.games",
        "com.samsung.android.game.gamehome",
        "com.xiaomi.glgm",
        "com.oplus.games",
        "com.coloros.gamespace",
        -> Games

        "com.google.android.apps.wallpaper",
        "com.android.wallpaper",
        "com.android.thememanager",
        "com.samsung.android.themestore",
        "com.heytap.themestore",
        -> Themes

        "com.google.android.apps.googleassistant",
        "com.google.android.apps.bard",
        "com.samsung.android.bixby.agent",
        "com.miui.voiceassist",
        -> Assistant

        "com.google.android.googlequicksearchbox",
        -> Search

        else -> null
    }

    private fun looksLikeDialer(label: String): Boolean =
        label.contains("phone", ignoreCase = true) || label.contains("dial", ignoreCase = true)
}

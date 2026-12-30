package com.fractions.launcher.core.data.settings

import com.fractions.launcher.core.theme.ThemeMode
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class HapticsMode { FOLLOW_SYSTEM, ENABLED, DISABLED }
enum class DrawerVertical { TOP, CENTER, BOTTOM }
enum class DrawerHorizontal { LEFT, CENTER }
enum class Units { METRIC, IMPERIAL }

@Serializable
data class WeatherPlace(val name: String, val latitude: Double, val longitude: Double, val isCurrentLocation: Boolean = false)

/** Every simple preference. New fields need a default value, so that old files keep loading. */
@Serializable
data class Settings(
    // Look
    val theme: ThemeMode = ThemeMode.DARK,
    val followSystemTheme: Boolean = false,
    val wallpaper: String = DEFAULT_WALLPAPER,
    /** File names in private storage, used when [wallpaper] is [CUSTOM_WALLPAPER]. */
    val customWallpaperLight: String? = null,
    val customWallpaperDark: String? = null,
    val blurredBackgrounds: Boolean = true,
    val ignoreNavbarHeight: Boolean = false,
    /** [ICONS_PLAIN], [ICONS_SYSTEM] or the package name of an icon pack. */
    val iconPack: String = ICONS_PLAIN,
    val grayscaleIcons: Boolean = false,
    val haptics: HapticsMode = HapticsMode.FOLLOW_SYSTEM,
    val hapticsInAppDrawer: Boolean = false,
    // Tiles
    val hidePermanentNotifications: Boolean = true,
    val pullDownOpensControlPanel: Boolean = false,
    val doubleTapToLock: Boolean = false,
    val drawerVertical: DrawerVertical = DrawerVertical.CENTER,
    val drawerHorizontal: DrawerHorizontal = DrawerHorizontal.CENTER,
    val showDrawerIcons: Boolean = false,
    val largeTiles: Boolean = false,
    /** Size of the drawer names on the home page, in percent of the normal size. */
    val drawerTextPercent: Int = 100,
    /** Size of the app names on tiles, in percent of the normal size. */
    val tileTextPercent: Int = 100,
    val lastOpenDrawers: List<Long> = emptyList(),
    /** True once the first layout was created, so that new apps go to the drawer "New" from then on. */
    val layoutCreated: Boolean = false,
    // Search
    val searchEngine: String? = null,
    val searchHiddenApps: Boolean = false,
    // Root
    val weatherUnits: Units = Units.METRIC,
    val weatherPlace: WeatherPlace? = null,
    /** Off since widgets keep the look of their app. The new stored name makes that count for everyone who had the old default. */
    @SerialName("grayWidgets") val grayscaleWidgets: Boolean = false,
    val showPinnedInRoot: Boolean = false,
    // Digital wellbeing
    val usageReminders: Boolean = true,
    // Conversations
    val conversationsSetupDone: Boolean = false,
    /** Null means every supported app. */
    val conversationApps: Set<String>? = null,
    /** Debug builds read only the test app until this is on. */
    val readRealApps: Boolean = false,
    val replaceNotifications: Boolean = false,
    // Onboarding
    val onboardingDone: Boolean = false,
    val onboardingStep: Int = 0,
    val guessedMinutes: Int = 180,
    val distractingApps: List<String> = emptyList(),
) {
    val columns: Int get() = if (largeTiles) 4 else 5

    companion object {
        const val DEFAULT_WALLPAPER = "forms"
        const val CUSTOM_WALLPAPER = "custom"
        const val ICONS_PLAIN = "plain"
        const val ICONS_SYSTEM = "system"
        const val TEXT_STEP = 5
        val DrawerTextRange = 50..130
        val TileTextRange = 80..140
    }
}

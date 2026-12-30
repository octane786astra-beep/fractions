package com.fractions.launcher.core.data.category

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCategorizerTest {

    private fun app(
        label: String,
        packageName: String = "com.example.unknown",
        systemCategory: Int = -1,
        key: String = "$packageName/$label",
    ) = CategorizerApp(key, packageName, label, systemCategory)

    private fun categoryOf(
        label: String,
        packageName: String = "com.example.unknown",
        systemCategory: Int = -1,
    ): AppCategory? = AppCategorizer.categorize(app(label, packageName, systemCategory))

    @Test
    fun knownPackagesAreRecognisedWhateverTheirLabel() {
        val expected = mapOf(
            "com.google.android.apps.photos" to AppCategory.CREATIVITY,
            "com.google.android.youtube" to AppCategory.ENTERTAINMENT,
            "com.google.android.apps.youtube.kids" to AppCategory.FAMILY,
            "com.phonepe.app" to AppCategory.FINANCE,
            "com.chess" to AppCategory.GAMES,
            "in.swiggy.android" to AppCategory.LIFESTYLE,
            "com.flipkart.android" to AppCategory.LIFESTYLE,
            "com.samsung.android.dialer" to AppCategory.MESSAGING,
            "com.google.android.gm" to AppCategory.MESSAGING,
            "com.whatsapp" to AppCategory.MESSAGING,
            "com.ubercab" to AppCategory.MOBILITY,
            "com.miui.notes" to AppCategory.PRODUCTIVITY,
            "com.instagram.android" to AppCategory.SOCIAL,
        )
        for ((packageName, category) in expected) {
            assertEquals(packageName, category, categoryOf("Xyz", packageName))
        }
    }

    @Test
    fun knownPackageWinsOverKeywordAndSystemCategory() {
        assertEquals(
            AppCategory.MESSAGING,
            categoryOf("Chess Games", "com.whatsapp", systemCategory = 0),
        )
    }

    @Test
    fun labelKeywordsAreUsedForUnknownPackages() {
        assertEquals(AppCategory.FINANCE, categoryOf("Village Bank"))
        assertEquals(AppCategory.MOBILITY, categoryOf("City Taxi"))
        assertEquals(AppCategory.LIFESTYLE, categoryOf("Food Delivery"))
        assertEquals(AppCategory.MESSAGING, categoryOf("Messages"))
        assertEquals(AppCategory.PRODUCTIVITY, categoryOf("To-Do"))
        assertEquals(AppCategory.CREATIVITY, categoryOf("CAMERA"))
    }

    @Test
    fun keywordsMatchWholeWordsOnly() {
        assertNull(categoryOf("Banker's Lamp Shopfitter"))
        assertNull(categoryOf("Mapleleaf"))
        assertNull(categoryOf("Gameness"))
    }

    @Test
    fun digitsAndCapitalsInsideNamesAreWordBorders() {
        assertEquals(AppCategory.LIFESTYLE, categoryOf("Health24"))
        assertEquals(AppCategory.CREATIVITY, categoryOf("PhotoBooth"))
    }

    @Test
    fun longerPhrasesWinOverSingleWords() {
        assertEquals(AppCategory.CREATIVITY, categoryOf("Video Editor"))
        assertEquals(AppCategory.ENTERTAINMENT, categoryOf("Video Player"))
        assertEquals(AppCategory.MESSAGING, categoryOf("Video Call"))
        assertEquals(AppCategory.PRODUCTIVITY, categoryOf("Mind Map"))
        assertEquals(AppCategory.FAMILY, categoryOf("Kids Games"))
    }

    @Test
    fun packageKeywordsAreUsedWhenTheLabelSaysNothing() {
        assertEquals(AppCategory.PRODUCTIVITY, categoryOf("Xyz", "com.vendor.calculator2"))
        assertEquals(AppCategory.CREATIVITY, categoryOf("Xyz", "com.vendor.camera"))
    }

    @Test
    fun labelKeywordWinsOverPackageKeyword() {
        assertEquals(AppCategory.FINANCE, categoryOf("Bank", "com.vendor.camera"))
    }

    @Test
    fun systemCategoryIsTheLastResort() {
        val expected = mapOf(
            0 to AppCategory.GAMES,
            1 to AppCategory.ENTERTAINMENT,
            2 to AppCategory.ENTERTAINMENT,
            3 to AppCategory.CREATIVITY,
            4 to AppCategory.SOCIAL,
            5 to AppCategory.ENTERTAINMENT,
            6 to AppCategory.MOBILITY,
            7 to AppCategory.PRODUCTIVITY,
        )
        for ((systemCategory, category) in expected) {
            assertEquals(category, categoryOf("Xyz", systemCategory = systemCategory))
        }
        assertEquals(AppCategory.FINANCE, categoryOf("Bank", systemCategory = 0))
    }

    @Test
    fun unknownAppsHaveNoCategory() {
        assertNull(categoryOf("Xyz"))
        assertNull(categoryOf(""))
        assertNull(categoryOf("Xyz", systemCategory = 8))
        assertNull(categoryOf("Xyz", systemCategory = 99))
    }

    @Test
    fun layoutOrdersDrawersAndAppsAndSkipsEmptyDrawers() {
        val layout = AppCategorizer.layout(
            listOf(
                app("Zeta", "com.instagram.android"),
                app("beta", "com.whatsapp"),
                app("Alpha", "org.telegram.messenger"),
                app("Gamma", "com.discord"),
                app("Omega", "com.google.android.apps.photos"),
            ),
        )
        assertEquals(
            listOf(AppCategory.CREATIVITY, AppCategory.MESSAGING, AppCategory.SOCIAL),
            layout.drawers.map { it.category },
        )
        assertEquals(listOf("Alpha", "beta", "Gamma"), layout.drawers[1].apps.map { it.label })
        assertTrue(layout.uncategorized.isEmpty())
    }

    @Test
    fun overflowGoesToUncategorizedInAlphabeticalOrder() {
        val games = (1..10).map { number -> app("Game " + number.toString().padStart(2, '0')) }
        val layout = AppCategorizer.layout((games + app("Aaa")).asReversed())
        assertEquals(1, layout.drawers.size)
        assertEquals(games.take(8), layout.drawers[0].apps)
        assertEquals(listOf("Aaa", "Game 09", "Game 10"), layout.uncategorized.map { it.label })
    }

    @Test
    fun disabledCategoriesGetNoDrawer() {
        val layout = AppCategorizer.layout(
            apps = listOf(app("Bank"), app("Camera")),
            enabled = setOf(AppCategory.FINANCE),
        )
        assertEquals(listOf(AppCategory.FINANCE), layout.drawers.map { it.category })
        assertEquals(listOf("Camera"), layout.uncategorized.map { it.label })
    }

    @Test
    fun noRoomOrNoAppsMeansNoDrawers() {
        val withoutRoom = AppCategorizer.layout(listOf(app("Bank")), maxPerDrawer = 0)
        assertTrue(withoutRoom.drawers.isEmpty())
        assertEquals(1, withoutRoom.uncategorized.size)

        val withoutApps = AppCategorizer.layout(emptyList())
        assertTrue(withoutApps.drawers.isEmpty())
        assertTrue(withoutApps.uncategorized.isEmpty())
    }

    @Test
    fun appsWithTheSameNameAreAllKept() {
        val personal = app("Bank", key = "personal")
        val work = app("Bank", key = "work")
        val layout = AppCategorizer.layout(listOf(work, personal))
        assertEquals(listOf(personal, work), layout.drawers.single().apps)
    }
}

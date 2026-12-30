package com.fractions.launcher.core.data.onboarding

import android.content.Context
import com.fractions.launcher.core.data.category.AppCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The categories picked in onboarding. They are kept until they become drawers, in its last step at the latest. */
@Singleton
class OnboardingChoices @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val file by lazy { context.getSharedPreferences("onboarding", Context.MODE_PRIVATE) }

    /** Null when nothing was picked, or when the user kept the layout they have. */
    suspend fun categories(): Set<AppCategory>? = withContext(Dispatchers.IO) {
        val names = file.getStringSet(CATEGORIES, null) ?: return@withContext null
        AppCategory.entries.filterTo(mutableSetOf()) { it.name in names }
    }

    suspend fun setCategories(categories: Set<AppCategory>?) {
        withContext(Dispatchers.IO) {
            val editor = file.edit()
            if (categories == null) editor.remove(CATEGORIES) else editor.putStringSet(CATEGORIES, categories.mapTo(mutableSetOf()) { it.name })
            editor.commit()
        }
    }

    private companion object {
        const val CATEGORIES = "categories"
    }
}

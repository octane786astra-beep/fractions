package com.fractions.launcher.core.data.tiles

import android.content.Context
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppStartable
import com.fractions.launcher.core.data.category.AppCategory
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

val AppCategory.title: Int
    get() = when (this) {
        AppCategory.CREATIVITY -> R.string.category_creativity
        AppCategory.ENTERTAINMENT -> R.string.category_entertainment
        AppCategory.FAMILY -> R.string.category_family
        AppCategory.FINANCE -> R.string.category_finance
        AppCategory.GAMES -> R.string.category_games
        AppCategory.LIFESTYLE -> R.string.category_lifestyle
        AppCategory.MESSAGING -> R.string.category_messaging
        AppCategory.MOBILITY -> R.string.category_mobility
        AppCategory.PRODUCTIVITY -> R.string.category_productivity
        AppCategory.SOCIAL -> R.string.category_social
    }

class ResourceDrawerNames @Inject constructor(@param:ApplicationContext private val context: Context) : DrawerNames {
    override fun of(category: AppCategory): String = context.getString(category.title)
    override val new: String get() = context.getString(R.string.drawer_new)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class TilesModule {
    @Binds abstract fun names(impl: ResourceDrawerNames): DrawerNames
    @Binds @IntoSet abstract fun startable(impl: TilesRepository): AppStartable
}

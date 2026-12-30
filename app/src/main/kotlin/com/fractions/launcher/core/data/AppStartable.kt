package com.fractions.launcher.core.data

/** Work that starts with the process, also when Android starts us only for a service. Bind with `@Binds @IntoSet`. */
interface AppStartable {
    fun start()
}

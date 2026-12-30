package com.fractions.launcher.core.data.conversations

import com.fractions.launcher.core.data.settings.Settings

data class SupportedChatApp(val packageName: String, val name: String)

/** The chat apps whose notifications become conversations. */
object ChatApps {
    /** The `:fakechat` module, accepted in debug builds only. */
    val testApp = SupportedChatApp("com.fractions.fakechat", "Fake Chat")

    val supported = listOf(
        SupportedChatApp("com.whatsapp", "WhatsApp"),
        SupportedChatApp("com.instagram.android", "Instagram"),
        SupportedChatApp("com.facebook.orca", "Messenger"),
        SupportedChatApp("org.telegram.messenger", "Telegram"),
        SupportedChatApp("org.thoughtcrime.securesms", "Signal"),
        SupportedChatApp("com.discord", "Discord"),
        SupportedChatApp("com.Slack", "Slack"),
    )

    private val packages = supported.map { it.packageName }.toSet()

    fun nameOf(packageName: String): String =
        (supported + testApp).firstOrNull { it.packageName == packageName }?.name ?: packageName

    fun chosen(selection: Set<String>?): Set<String> = selection?.intersect(packages) ?: packages

    /**
     * The packages that may be read. Notification access is also given for the media player, so nothing is read before the
     * user has finished the setup of Conversations. A debug build keeps away from real chats until the user allows it.
     */
    fun accepted(settings: Settings, debug: Boolean): Set<String> {
        val chosen = chosen(settings.conversationApps)
        return when {
            !debug -> if (settings.conversationsSetupDone) chosen else emptySet()
            settings.readRealApps -> chosen + testApp.packageName
            else -> setOf(testApp.packageName)
        }
    }

    /** The new value of [Settings.conversationApps] when one app is switched. Null stands for all of them. */
    fun withApp(selection: Set<String>?, packageName: String, on: Boolean): Set<String>? {
        val next = chosen(selection).let { if (on) it + packageName else it - packageName }
        return next.takeUnless { it == packages }
    }
}

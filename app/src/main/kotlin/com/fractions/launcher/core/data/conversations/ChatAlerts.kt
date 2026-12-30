package com.fractions.launcher.core.data.conversations

/** What happens to Fractions' own notification of a thread. */
enum class AlertChange { ALERT, KEEP, REMOVE }

/** Decides when Fractions speaks up in place of a chat app, and what it says. */
object ChatAlerts {
    /** Enough to follow the chat. Android shows fewer still. */
    const val MAX_MESSAGES = 10

    /**
     * [added] are the messages that were stored just now. [replaced] is false while the chat app's own notification stays in the shade,
     * and [onScreen] is true while the user is looking at the thread.
     */
    fun changeFor(
        added: List<IncomingMessage>,
        replaced: Boolean,
        read: Boolean,
        muted: Boolean,
        archived: Boolean,
        onScreen: Boolean,
    ): AlertChange = when {
        !replaced || read || muted || archived || onScreen -> AlertChange.REMOVE
        // Chat apps often post the same messages again.
        added.none { !it.fromMe } -> AlertChange.KEEP
        else -> AlertChange.ALERT
    }

    /**
     * The unread messages. Our notification goes away as soon as the chat is read, so the ones it shows now, [shown], are unread too.
     * An answer means that everything before it was read.
     */
    fun messagesToShow(shown: List<IncomingMessage>, added: List<IncomingMessage>): List<IncomingMessage> =
        (shown + added).sortedBy { it.time }.takeLastWhile { !it.fromMe }.takeLast(MAX_MESSAGES)
}

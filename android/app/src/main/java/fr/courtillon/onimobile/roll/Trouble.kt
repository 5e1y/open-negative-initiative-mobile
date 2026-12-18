package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.R

/** A passing fact, said a moment on the chrome's edge; `on` is the screen it belongs to, any screen if none. */
data class Notice(val kind: NoticeKind, val action: NoticeAction? = null, val id: Int = 0, val on: Step? = null)

enum class NoticeKind { RESET }

/** What a notice of each kind says. */
fun NoticeKind.words(): Int = when (this) {
    NoticeKind.RESET -> R.string.notice_reset
}

/** The one thing a notice offers: taking back what was just done, or the words behind it. */
sealed class NoticeAction {
    class Undo(val run: () -> Unit) : NoticeAction()
    class Details(val reason: String) : NoticeAction()
}

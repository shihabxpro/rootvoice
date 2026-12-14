package io.github.shihabxpro.rootvoice.actions

/** Navigation targets that need an accessibility service (or root) to reach. */
enum class GlobalTarget { BACK, HOME, RECENTS, NOTIFICATIONS, QUICK_SETTINGS }

/**
 * Implemented by the accessibility service. Kept as an interface so the
 * executor does not depend on the app module and can run without it.
 */
interface GlobalActions {
    fun perform(target: GlobalTarget): Boolean
    fun typeText(text: String): Boolean
}

/**
 * What happened, phrased for the receipt strip. [undo] is only meaningful when
 * [undoLabel] is present; it restores the previous state when tapped.
 */
class ActionResult(
    val ok: Boolean,
    val receipt: String,
    val detail: String? = null,
    val undoLabel: String? = null,
    val undo: (suspend () -> Unit)? = null,
    val mono: Boolean = false,
)

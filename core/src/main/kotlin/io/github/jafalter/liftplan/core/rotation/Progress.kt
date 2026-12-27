package io.github.jafalter.liftplan.core.rotation

import io.github.jafalter.liftplan.core.plan.WorkoutPlan

enum class Deload {
    /** Lighter weights for one session, after a break or being sick. */
    COMEBACK,

    /** Fewer sets and lighter weights until the end of the current week. */
    WEEK
}

/** Where you are in a plan. Both indexes start at 0. */
data class PlanState(val week: Int = 0, val session: Int = 0, val deload: Deload? = null)

/** The current state, and the one before the last action so that it can be undone. */
data class Progress(val current: PlanState = PlanState(), val previous: PlanState? = null) {
    val canUndo get() = previous != null
}

/**
 * Applies the actions of the home screen to a [Progress].
 *
 * If the plan was edited and no longer has the saved session, every function continues from the start of that week, or
 * from the start of the plan if the week is gone too.
 */
class Rotation(private val plan: WorkoutPlan) {
    init {
        require(plan.weeks.isNotEmpty() && plan.weeks.all { plan.sessionsOf(it).isNotEmpty() }) {
            "The plan needs at least one week, and a session in every week"
        }
    }

    /** Moves on after a session was finished or skipped. */
    fun advance(progress: Progress): Progress {
        val state = locate(progress.current)
        val next = if (state.session < plan.sessionsOf(plan.weeks[state.week]).lastIndex) {
            state.copy(session = state.session + 1, deload = state.deload.takeIf { it == Deload.WEEK })
        } else {
            PlanState(week = (state.week + 1) % plan.weeks.size)
        }
        return Progress(current = next, previous = state)
    }

    /** A week that is already a deload as written must not be reduced again. */
    fun canStart(deload: Deload, progress: Progress): Boolean =
        deload == Deload.COMEBACK || !plan.weeks[locate(progress.current).week].deload

    /** Starts a deload, replacing the active one. */
    fun start(deload: Deload, progress: Progress): Progress {
        require(canStart(deload, progress)) { "This week is already a deload" }
        return changeDeload(progress, deload)
    }

    fun stopDeload(progress: Progress): Progress = changeDeload(progress, null)

    /** Takes back the last action. Does nothing if there is none. */
    fun undo(progress: Progress): Progress = Progress(current = locate(progress.previous ?: progress.current))

    /** Makes sure that [state] points to a session that exists. */
    internal fun locate(state: PlanState): PlanState {
        val week = plan.weeks.getOrNull(state.week) ?: return PlanState()
        val located = if (state.session in plan.sessionsOf(week).indices) state else PlanState(week = state.week)
        return if (week.deload && located.deload == Deload.WEEK) located.copy(deload = null) else located
    }

    private fun changeDeload(progress: Progress, deload: Deload?): Progress {
        val state = locate(progress.current)
        // Pressing the same button twice must not use up the undo step.
        if (state.deload == deload) return progress.copy(current = state)
        return Progress(current = state.copy(deload = deload), previous = state)
    }
}

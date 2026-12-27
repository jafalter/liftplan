package io.github.jafalter.liftplan.training

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.plan.readableId
import io.github.jafalter.liftplan.core.rotation.Deload
import io.github.jafalter.liftplan.core.rotation.PlanState
import io.github.jafalter.liftplan.core.rotation.Progress
import io.github.jafalter.liftplan.core.rotation.Rotation
import io.github.jafalter.liftplan.library.Library

/** The current plan and where you are in it. Every change is saved right away. */
class Training(private val files: TrainingFiles, private val library: Library, starterPlan: () -> WorkoutPlan) {
    var plan by mutableStateOf(files.plan.load() ?: starterPlan())
        private set

    var progress by mutableStateOf(files.progress.load() ?: Progress())
        private set

    private val rotation get() = Rotation(plan)

    /** Moves on after the session was finished or skipped. */
    fun advance() = update(rotation.advance(progress))

    fun undo() = update(rotation.undo(progress))

    fun canStart(deload: Deload) = rotation.canStart(deload, progress)

    fun startDeload(deload: Deload) = update(rotation.start(deload, progress))

    fun stopDeload() = update(rotation.stopDeload(progress))

    /** The session that [newPlan] has at the current place. Gives null if it has none. */
    fun placeIn(newPlan: WorkoutPlan): Place? {
        val week = newPlan.weeks.getOrNull(progress.current.week) ?: return null
        val session = newPlan.sessionsOf(week).getOrNull(progress.current.session) ?: return null
        return Place(week.name, session.name)
    }

    /**
     * Replaces the plan. One-rep maxes that the new plan does not set are kept.
     *
     * @param keepPlace false starts at the first session.
     */
    fun replacePlan(newPlan: WorkoutPlan, keepPlace: Boolean) {
        plan = newPlan.copy(oneRepMaxKg = plan.oneRepMaxKg + newPlan.oneRepMaxKg)
        files.plan.save(plan)
        // The last action belongs to the old plan, so it cannot be undone any more.
        update(Progress(current = if (keepPlace) progress.current else PlanState()))
    }

    /** The name from the library, or one made from the id, so that `weighted-dip` is not shown as "Dip". */
    fun nameOf(id: String): String = library.catalogue.find(id)?.takeIf { it.id == id }?.name
        ?: readableId(id)

    /** Your own tips, or else the original ones. */
    fun tipsFor(id: String): List<String> = library.ownTipsFor(id) ?: originalTipsFor(id)

    fun hasOwnTips(id: String): Boolean = library.ownTipsFor(id) != null

    /** Empty tips are left out. */
    fun setTips(id: String, tips: List<String>) {
        val filled = tips.map { it.trim() }.filter { it.isNotEmpty() }
        library.setOwnTips(id, filled.takeIf { it != originalTipsFor(id) })
    }

    fun resetTips(id: String) = library.setOwnTips(id, null)

    /** The tips from the plan first, then the starter tips. */
    private fun originalTipsFor(id: String): List<String> =
        (planIdsFor(id).flatMap { plan.tips[it].orEmpty() } + library.starterTipsFor(id)).distinct()

    /** True if the plan has a set of this exercise with a percentage of the one-rep max. */
    fun usesOneRepMax(id: String): Boolean {
        val ids = planIdsFor(id)
        return plan.allExercises().any { it.exercise in ids && it.usesOneRepMax }
    }

    fun oneRepMaxKg(id: String): Double? = planIdsFor(id).firstNotNullOfOrNull { plan.oneRepMaxKg[it] }

    /** @param weightKg null removes it. */
    fun setOneRepMaxKg(id: String, weightKg: Double?) {
        val ids = planIdsFor(id)
        val others = plan.oneRepMaxKg - ids
        plan = plan.copy(oneRepMaxKg = if (weightKg == null) others else others + ids.associateWith { weightKg })
        files.plan.save(plan)
    }

    /**
     * An id that the plan uses stands for itself. An exercise opened from the library can have another id in the plan,
     * for example `dip` and `weighted-dip`.
     */
    private fun planIdsFor(id: String): Set<String> {
        val planIds = plan.allExercises().map { it.exercise }.toSet()
        return if (id in planIds) setOf(id) else planIds.filter { library.mainId(it) == library.mainId(id) }.toSet()
    }

    private fun update(newProgress: Progress) {
        progress = newProgress
        files.progress.save(newProgress)
    }
}

/** The names of a week and a session in it. */
data class Place(val week: String, val session: String)

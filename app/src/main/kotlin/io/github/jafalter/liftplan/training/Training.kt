package io.github.jafalter.liftplan.training

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.jafalter.liftplan.Library
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.rotation.Deload
import io.github.jafalter.liftplan.core.rotation.Progress
import io.github.jafalter.liftplan.core.rotation.Rotation

/** The current plan and where you are in it. Every change is saved right away. */
class Training(private val files: TrainingFiles, private val library: Library, starterPlan: () -> WorkoutPlan) {
    var plan by mutableStateOf(files.loadPlan() ?: starterPlan())
        private set

    var progress by mutableStateOf(files.loadProgress() ?: Progress())
        private set

    private val rotation get() = Rotation(plan)

    /** Moves on after the session was finished or skipped. */
    fun advance() = update(rotation.advance(progress))

    fun undo() = update(rotation.undo(progress))

    fun canStart(deload: Deload) = rotation.canStart(deload, progress)

    fun startDeload(deload: Deload) = update(rotation.start(deload, progress))

    fun stopDeload() = update(rotation.stopDeload(progress))

    /** The name from the library, or one made from the id, so that `weighted-dip` is not shown as "Dip". */
    fun nameOf(id: String): String = library.catalogue.find(id)?.takeIf { it.id == id }?.name
        ?: id.replace('-', ' ').replaceFirstChar(Char::uppercase)

    /** The tips from the plan first, then the starter tips. */
    fun tipsFor(id: String): List<String> {
        val starterTips = library.tips[libraryId(id)].orEmpty()
        return (planIdsFor(id).flatMap { plan.tips[it].orEmpty() } + starterTips).distinct()
    }

    /** True if the plan has a set of this exercise with a percentage of the one-rep max. */
    fun usesOneRepMax(id: String): Boolean {
        val ids = planIdsFor(id)
        return plannedExercises().any { it.exercise in ids && it.sets.any { set -> set.percent != null } }
    }

    fun oneRepMaxKg(id: String): Double? = planIdsFor(id).firstNotNullOfOrNull { plan.oneRepMaxKg[it] }

    /** @param weightKg null removes it. */
    fun setOneRepMaxKg(id: String, weightKg: Double?) {
        val ids = planIdsFor(id)
        val others = plan.oneRepMaxKg - ids
        plan = plan.copy(oneRepMaxKg = if (weightKg == null) others else others + ids.associateWith { weightKg })
        files.savePlan(plan)
    }

    /**
     * An id that the plan uses stands for itself. An exercise opened from the library can have another id in the plan,
     * for example `dip` and `weighted-dip`.
     */
    private fun planIdsFor(id: String): Set<String> {
        val planIds = plannedExercises().map { it.exercise }.toSet()
        return if (id in planIds) setOf(id) else planIds.filter { libraryId(it) == libraryId(id) }.toSet()
    }

    private fun plannedExercises() = plan.weeks.flatMap { it.sessions }.flatMap { it.exercises }

    private fun libraryId(id: String) = library.catalogue.find(id)?.id ?: id

    private fun update(newProgress: Progress) {
        progress = newProgress
        files.saveProgress(newProgress)
    }
}

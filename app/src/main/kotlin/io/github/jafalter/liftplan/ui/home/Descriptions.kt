package io.github.jafalter.liftplan.ui.home

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.plan.Band
import io.github.jafalter.liftplan.core.plan.BandStrength
import io.github.jafalter.liftplan.core.plan.ExerciseGroup
import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.GroupType
import io.github.jafalter.liftplan.core.plan.Interval
import io.github.jafalter.liftplan.core.plan.Kilograms
import io.github.jafalter.liftplan.core.plan.Ladder
import io.github.jafalter.liftplan.core.plan.Load
import io.github.jafalter.liftplan.core.plan.Meters
import io.github.jafalter.liftplan.core.plan.Percent
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.RepMax
import io.github.jafalter.liftplan.core.plan.Reps
import io.github.jafalter.liftplan.core.plan.RepsInReserve
import io.github.jafalter.liftplan.core.plan.Score
import io.github.jafalter.liftplan.core.plan.Seconds
import io.github.jafalter.liftplan.core.plan.Session
import io.github.jafalter.liftplan.core.plan.SessionKind
import io.github.jafalter.liftplan.core.plan.Sets
import io.github.jafalter.liftplan.core.plan.TotalReps
import io.github.jafalter.liftplan.core.rotation.NextSession
import io.github.jafalter.liftplan.ui.formatNumber

private const val SECONDS_PER_MINUTE = 60

/** Kind, duration and score of a session. Empty if the plan has none of them. */
@Composable
fun describe(session: Session): String = join(
    session.kind?.let {
        stringResource(
            when (it) {
                SessionKind.LIFT -> R.string.home_kind_lift
                SessionKind.REGEN -> R.string.home_kind_regen
                SessionKind.CHALLENGE -> R.string.home_kind_challenge
            }
        )
    },
    session.durationMinutes?.let { stringResource(R.string.home_duration, it) },
    session.score?.let {
        stringResource(
            when (it) {
                Score.ROUNDS -> R.string.home_score_rounds
                Score.TIME -> R.string.home_score_time
            }
        )
    }
)

/** One line for each group of equal sets. */
@Composable
fun describe(exercise: PlannedExercise, session: NextSession): List<String> = when (val work = exercise.work) {
    is Sets -> work.sets.flatMap { set ->
        val line = join(
            perSide(describeTarget(set), exercise.perSide || set.perSide),
            describeLoad(set.load, session.weightKg(exercise.exercise, set.load)),
            describeReserve(set.rir),
            set.restSeconds?.let { stringResource(R.string.home_rest, formatDuration(it)) }
        )
        listOfNotNull(line, set.dropRule)
    }

    is Interval -> listOf(perSide(describeInterval(work), exercise.perSide))

    is Ladder -> listOf(
        join(
            perSide(stringResource(R.string.home_steps, work.steps.joinToString(" / ")), exercise.perSide),
            describeLoad(work.load, session.weightKg(exercise.exercise, work.load)),
            describeReserve(work.rir),
            if (work.restSeconds.isEmpty()) {
                null
            } else {
                stringResource(R.string.home_rest, work.restSeconds.map { formatDuration(it) }.joinToString(" / "))
            }
        )
    )
}

@Composable
fun describeRounds(group: ExerciseGroup): String = join(
    pluralStringResource(R.plurals.home_rounds, group.rounds, group.rounds),
    group.restBetweenRoundsSeconds?.let { stringResource(R.string.home_rest_between_rounds, formatDuration(it)) }
)

@get:StringRes
val GroupType.label: Int
    get() = when (this) {
        GroupType.CIRCUIT -> R.string.home_group_circuit
        GroupType.FLOW -> R.string.home_group_flow
        GroupType.SUPERSET -> R.string.home_group_superset
    }

@Composable
private fun describeTarget(set: ExerciseSet): String = when (val target = set.target) {
    is Reps -> stringResource(R.string.home_reps, set.count, target.reps)
    is Seconds -> stringResource(R.string.home_times, set.count, formatDuration(target.seconds))
    is Meters -> stringResource(R.string.home_meters, set.count, target.meters)
    is TotalReps -> pluralStringResource(R.plurals.home_total_reps, target.reps, target.reps)
}

@Composable
private fun describeInterval(interval: Interval): String {
    val work = formatDuration(interval.workSeconds)
    return if (interval.restSeconds == 0) {
        stringResource(R.string.home_interval_without_rest, interval.rounds, work)
    } else {
        stringResource(R.string.home_interval, interval.rounds, work, formatDuration(interval.restSeconds))
    }
}

@Composable
private fun describeLoad(load: Load?, weightKg: Double?): String? = when (load) {
    is Percent -> {
        val percent = formatNumber(load.percent)
        if (weightKg == null) {
            stringResource(R.string.home_percent, percent)
        } else {
            stringResource(R.string.home_weight, formatNumber(weightKg), percent)
        }
    }

    is Kilograms -> stringResource(R.string.home_kg, formatNumber(load.kg))

    is Band -> stringResource(
        when (load.strength) {
            BandStrength.LIGHT -> R.string.home_band_light
            BandStrength.MEDIUM -> R.string.home_band_medium
            BandStrength.HEAVY -> R.string.home_band_heavy
        }
    )

    is RepMax -> stringResource(R.string.home_rep_max, load.reps)

    null -> null
}

@Composable
private fun describeReserve(rir: RepsInReserve?): String? = rir?.let {
    stringResource(R.string.home_reps_in_reserve, if (it.min == it.max) "${it.min}" else "${it.min}–${it.max}")
}

@Composable
private fun perSide(text: String, perSide: Boolean) =
    if (perSide) stringResource(R.string.home_per_side, text) else text

/** 45 s, 90 s, 20 min or 2:30 min. */
@Composable
private fun formatDuration(seconds: Int): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return when {
        minutes < 2 -> stringResource(R.string.seconds, seconds)
        rest == 0 -> stringResource(R.string.minutes, minutes)
        else -> stringResource(R.string.minutes_and_seconds, minutes, rest)
    }
}

private fun join(vararg parts: String?) = parts.filterNotNull().joinToString(" · ")

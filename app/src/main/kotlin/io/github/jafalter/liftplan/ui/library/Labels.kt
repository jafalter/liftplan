package io.github.jafalter.liftplan.ui.library

import androidx.annotation.StringRes
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Muscle

@get:StringRes
val Muscle.label: Int
    get() = when (this) {
        Muscle.CHEST -> R.string.muscle_chest
        Muscle.BACK -> R.string.muscle_back
        Muscle.LOWER_BACK -> R.string.muscle_lower_back
        Muscle.TRAPS -> R.string.muscle_traps
        Muscle.SHOULDERS -> R.string.muscle_shoulders
        Muscle.BICEPS -> R.string.muscle_biceps
        Muscle.TRICEPS -> R.string.muscle_triceps
        Muscle.FOREARMS -> R.string.muscle_forearms
        Muscle.CORE -> R.string.muscle_core
        Muscle.GLUTES -> R.string.muscle_glutes
        Muscle.QUADS -> R.string.muscle_quads
        Muscle.HAMSTRINGS -> R.string.muscle_hamstrings
        Muscle.ADDUCTORS -> R.string.muscle_adductors
        Muscle.ABDUCTORS -> R.string.muscle_abductors
        Muscle.CALVES -> R.string.muscle_calves
    }

@get:StringRes
val Equipment.label: Int
    get() = when (this) {
        Equipment.BARBELL -> R.string.equipment_barbell
        Equipment.EZ_BAR -> R.string.equipment_ez_bar
        Equipment.DUMBBELL -> R.string.equipment_dumbbell
        Equipment.CABLE -> R.string.equipment_cable
        Equipment.MACHINE -> R.string.equipment_machine
        Equipment.SMITH_MACHINE -> R.string.equipment_smith_machine
        Equipment.BODYWEIGHT -> R.string.equipment_bodyweight
        Equipment.BAND -> R.string.equipment_band
        Equipment.OTHER -> R.string.equipment_other
    }

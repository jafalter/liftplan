package io.github.jafalter.liftplan.ui

import java.text.DecimalFormat

/** Without needless zeros: 80, 82.5. Uses the decimal separator of the phone's language. */
fun formatNumber(number: Double): String = DecimalFormat("0.##").format(number)

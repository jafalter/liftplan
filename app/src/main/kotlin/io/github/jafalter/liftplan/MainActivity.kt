package io.github.jafalter.liftplan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.LiftPlanNavigation
import io.github.jafalter.liftplan.ui.LiftPlanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LiftPlanApplication
        setContent {
            LiftPlanTheme {
                Surface(Modifier.fillMaxSize()) {
                    val training by produceState<Training?>(null) {
                        value = withContext(Dispatchers.IO) { app.training }
                    }
                    training?.let { LiftPlanNavigation(app.library, it) }
                }
            }
        }
    }
}

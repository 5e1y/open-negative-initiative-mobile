package fr.courtillon.onimobile.ds

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** The design system's specimen on a phone, debug builds only: `adb shell am start -n <app>/.ds.SpecimenActivity`. */
class SpecimenActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(state)
        setContent {
            ProvideHaptics {
                Surface(Modifier.fillMaxSize(), ground = Ground.GROUND, alignment = Alignment.TopCenter) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) { Specimen() }
                }
            }
        }
    }
}

package com.kanzati.prescriptioneye

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kanzati.prescriptioneye.ui.screens.MainScreen
import com.kanzati.prescriptioneye.ui.theme.PrescriptionEyeTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-activity entry point for Prescription Eye.
 *
 * @AndroidEntryPoint enables Hilt injection into the activity and all
 * composables that use [hiltViewModel].
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrescriptionEyeTheme {
                MainScreen()
            }
        }
    }
}

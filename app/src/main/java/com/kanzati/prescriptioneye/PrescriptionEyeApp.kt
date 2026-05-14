package com.kanzati.prescriptioneye

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application class required by Hilt for compile-time dependency injection.
 *
 * Declare in AndroidManifest.xml:
 *   android:name=".PrescriptionEyeApp"
 */
@HiltAndroidApp
class PrescriptionEyeApp : Application()

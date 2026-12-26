package com.dailyflow.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import dagger.hilt.android.HiltAndroidApp
import java.util.Locale

@HiltAndroidApp
class DailyFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            appLocales.get(0)?.let { selectedLocale ->
                Locale.setDefault(selectedLocale)
            }
        }
    }
}

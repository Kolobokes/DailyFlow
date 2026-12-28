# Project-specific R8 / ProGuard rules for DailyFlow (DayScript)

# Keep data classes and Room entities
-keep class com.dailyflow.app.data.model.** { *; }
-keep class com.dailyflow.app.data.entity.** { *; }

# Keep SQLCipher classes
-keep class net.sqlcipher.** { *; }

# Keep Hilt generated classes and entry points
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class com.dailyflow.app.widget.WidgetEntryPoint { *; }

# Keep Jetpack Glance widget receiver and ActionCallback implementations (instantiated by reflection)
-keep class com.dailyflow.app.widget.DailyFlowTodayWidgetReceiver { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Keep Compose runtime
-keep class androidx.compose.runtime.** { *; }

# Preserve source file & line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

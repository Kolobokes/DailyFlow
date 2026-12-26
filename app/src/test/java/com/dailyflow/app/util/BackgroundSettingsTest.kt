package com.dailyflow.app.util

import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.BackgroundPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSettingsTest {

    @Test
    fun computeInSampleSize_scalesDownLargePhotosByPowersOfTwo() {
        assertEquals(1, BackgroundImageManager.computeInSampleSize(1080, 1920, 1440))
        assertEquals(2, BackgroundImageManager.computeInSampleSize(3000, 4000, 1440))
        assertEquals(4, BackgroundImageManager.computeInSampleSize(6000, 8000, 1440))
    }

    @Test
    fun appearanceSettings_hasActiveBackgroundReflectsPresetAndPath() {
        assertFalse(AppearanceSettings().hasActiveBackground)
        assertTrue(AppearanceSettings(backgroundPreset = BackgroundPreset.AURORA_MIST).hasActiveBackground)
        assertFalse(
            AppearanceSettings(
                backgroundPreset = BackgroundPreset.CUSTOM_IMAGE,
                customBackgroundPath = null
            ).hasActiveBackground
        )
        assertTrue(
            AppearanceSettings(
                backgroundPreset = BackgroundPreset.CUSTOM_IMAGE,
                customBackgroundPath = "/data/user/0/com.dailyflow.app/files/backgrounds/bg.jpg"
            ).hasActiveBackground
        )
    }

    @Test
    fun backgroundPreset_fromKeyFallsBackToNone() {
        assertEquals(BackgroundPreset.OCEAN_DEPTH, BackgroundPreset.fromKey("ocean_depth"))
        assertEquals(BackgroundPreset.CUSTOM_IMAGE, BackgroundPreset.fromKey("custom_image"))
        assertEquals(BackgroundPreset.NONE, BackgroundPreset.fromKey("unknown_key"))
        assertEquals(BackgroundPreset.NONE, BackgroundPreset.fromKey(null))
    }
}

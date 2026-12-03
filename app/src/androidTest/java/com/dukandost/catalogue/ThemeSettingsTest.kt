package com.dukandost.catalogue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dukandost.catalogue.presentation.theme.AppThemeMode
import com.dukandost.catalogue.presentation.theme.ThemeSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeSettingsTest {
    @Test fun selectedThemePersistsAndCanBeChanged() = runBlocking {
        val settings = ThemeSettings(ApplicationProvider.getApplicationContext<Context>())
        val previous = settings.mode.first()
        try {
            settings.setMode(AppThemeMode.DARK)
            assertEquals(AppThemeMode.DARK, settings.mode.first())
            settings.setMode(AppThemeMode.LIGHT)
            assertEquals(AppThemeMode.LIGHT, settings.mode.first())
        } finally {
            settings.setMode(previous)
        }
    }
}

package com.dukandost.catalogue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.dukandost.catalogue.backup.CatalogueBackupService
import com.dukandost.catalogue.presentation.home.CatalogueHomeScreen
import com.dukandost.catalogue.presentation.theme.DukanDostTheme
import com.dukandost.catalogue.presentation.theme.AppThemeMode
import com.dukandost.catalogue.presentation.theme.ThemeSettings
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var backupService: CatalogueBackupService
    @Inject lateinit var themeSettings: ThemeSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            val themeMode by themeSettings.mode.collectAsState(initial = AppThemeMode.SYSTEM)
            DukanDostTheme(themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) { RecoveryGate(backupService) }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun RecoveryGate(backup: CatalogueBackupService) {
    var attempt by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(attempt) {
        failure = null
        try { backup.recoverInterruptedRestore(); ready = true }
        catch (error: Exception) { failure = error.message ?: "Recovery couldn't finish." }
    }
    if (ready) CatalogueHomeScreen()
    else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (failure == null) {
            CircularProgressIndicator()
            Text("Checking catalogue data…", modifier = Modifier.padding(top = 12.dp))
        } else {
            Text("Catalogue recovery needs attention")
            Text(failure.orEmpty())
            TextButton(onClick = { attempt++ }) { Text("Try again") }
        }
    }
}

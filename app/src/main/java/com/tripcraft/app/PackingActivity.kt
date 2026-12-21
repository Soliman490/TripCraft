package com.tripcraft.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tripcraft.app.data.settings.UserPreferencesRepository
import com.tripcraft.app.features.packing.PackingScreen
import com.tripcraft.app.ui.theme.TripCraftTheme

class PackingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val tripId = intent.getIntExtra("ID", 1)

        setContent {
            val context = LocalContext.current
            val prefsRepo = remember { UserPreferencesRepository(context) }
            val darkModeSetting by prefsRepo.darkModeFlow.collectAsState(initial = "System")
            val isDarkTheme = when (darkModeSetting) {
                "Light" -> false
                "Dark" -> true
                else -> isSystemInDarkTheme()
            }

            TripCraftTheme(darkTheme = isDarkTheme) {
                Scaffold { innerPadding ->
                    PackingScreen(
                        tripId = tripId,
                        onBack = { finish() },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

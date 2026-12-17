package com.mrboora.plate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mrboora.plate.ui.theme.PlateTheme

/**
 * What Health Connect opens from Plate's steps permission. Health Connect requires this screen.
 * Plain words only (placeholder until the design thread draws it).
 */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PlateTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
                        Text("Steps in Plate", style = MaterialTheme.typography.headlineSmall)
                        Text(TEXT, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { finish() }, Modifier.padding(top = 16.dp)) { Text("Close") }
                    }
                }
            }
        }
    }

    companion object {
        const val TEXT = "Plate reads your daily steps from Health Connect, and nothing else. It never writes to Health Connect.\n\n" +
            "Steps are used for one thing: picking how active your weekdays and days off usually are, from the last 28 days. " +
            "That sets how much you burn on those days. Steps never add calories of their own.\n\n" +
            "Your steps stay on your phone. Plate doesn't save them, send them anywhere, or share them. " +
            "You can turn this off any time in Plate's Profile, or in Health Connect."
    }
}

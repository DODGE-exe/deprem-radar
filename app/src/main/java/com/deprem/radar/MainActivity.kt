package com.deprem.radar

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    private val vm: QuakeViewModel by viewModels()

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { startMonitor() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            load(this@MainActivity, getSharedPreferences("osm", MODE_PRIVATE))
        }
        if (Build.VERSION.SDK_INT >= 33) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startMonitor()
        }
        setContent { MaterialTheme { App(vm) } }
    }

    private fun startMonitor() {
        ContextCompat.startForegroundService(this, Intent(this, QuakeService::class.java))
    }
}

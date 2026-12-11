package com.aurafit.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.aurafit.app.data.repository.SupabaseAuthCallbackParser
import com.aurafit.app.navigation.AuraNavHost
import com.aurafit.app.ui.theme.AuraFitTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission granted or denied; timer works in-app either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as AuraFitApp
        splash.setKeepOnScreenCondition { !app.isSeeded.value }

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        handleAuthCallbackIntent(intent)

        setContent {
            AuraFitTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AuraNavHost(container = app.container)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthCallbackIntent(intent)
    }

    private fun handleAuthCallbackIntent(intent: Intent?) {
        val uriString = intent?.data?.toString() ?: return
        val tokens = SupabaseAuthCallbackParser.parse(uriString) ?: return
        if (tokens.accessToken.isBlank()) return

        val app = application as AuraFitApp
        lifecycleScope.launch {
            runCatching {
                app.container.authRepository.completeSupabaseOAuthCallback(tokens.accessToken)
                app.container.syncRepository.enqueueImmediateSync()
            }
        }
    }
}

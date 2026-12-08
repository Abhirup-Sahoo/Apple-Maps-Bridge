package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.BridgeDatabase
import com.example.data.BridgeRepository
import com.example.data.PreferencesRepository
import com.example.ui.AppleMapsBridgeApp
import com.example.ui.BridgeViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: BridgeViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = BridgeDatabase.getInstance(applicationContext)
        val repository = BridgeRepository(database.bridgeLinkDao())
        val preferencesRepository = PreferencesRepository(applicationContext)
        val factory = BridgeViewModel.Factory(
            repository = repository,
            preferencesRepository = preferencesRepository
        )
        viewModel = ViewModelProvider(this, factory)[BridgeViewModel::class.java]

        if (savedInstanceState == null) {
            dispatchIncomingIntent(intent)
        }

        setContent {
            AppleMapsBridgeApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchIncomingIntent(intent)
    }

    internal fun extractUrlPayload(incoming: Intent?): String? {
        if (incoming == null) return null
        return when (incoming.action) {
            Intent.ACTION_VIEW -> incoming.dataString?.trim()?.takeIf { it.isNotEmpty() }
            Intent.ACTION_SEND -> {
                if (incoming.type?.startsWith("text/") == true) {
                    incoming.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }
            else -> null
        }
    }

    private fun dispatchIncomingIntent(incoming: Intent?) {
        val payload = extractUrlPayload(incoming)
        if (!payload.isNullOrBlank()) {
            viewModel.handleIncomingIntent(payload)
        }
    }
}

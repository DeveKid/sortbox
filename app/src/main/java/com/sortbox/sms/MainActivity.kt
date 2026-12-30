package com.sortbox.sms

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sortbox.sms.ui.state.MainViewModel
import com.sortbox.sms.ui.theme.SortboxTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val pendingDeepLink = MutableStateFlow<Pair<String, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLink(intent)
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val dynamicColor by viewModel.dynamicColor.collectAsState()
            val deepLink by pendingDeepLink.collectAsState()
            SortboxTheme(themeMode = themeMode, dynamicColor = dynamicColor) {
                SortboxNavHost(
                    viewModel = viewModel,
                    pendingDeepLink = deepLink,
                    onConsumeDeepLink = { pendingDeepLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        val threadKey = intent?.getStringExtra(EXTRA_THREAD_KEY)?.takeIf { it.isNotBlank() } ?: return
        val highlightId = intent.getLongExtra(EXTRA_HIGHLIGHT_ID, -1L)
        pendingDeepLink.value = threadKey to highlightId
        intent.removeExtra(EXTRA_THREAD_KEY)
        intent.removeExtra(EXTRA_HIGHLIGHT_ID)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionAndAutoSync()
    }

    companion object {
        const val EXTRA_THREAD_KEY = "extra_thread_key"
        const val EXTRA_HIGHLIGHT_ID = "extra_highlight_id"
    }
}

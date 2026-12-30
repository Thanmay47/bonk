package com.bonk

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.bonk.ui.BonkRoot
import com.bonk.ui.BonkTheme
import com.bonk.ui.MatchBars
import com.bonk.ui.matchBars
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** What a notification or widget asked to open. Cleared once shown. */
    private val request = MutableStateFlow<CheckInRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        matchBars()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) read(intent)
        setContent {
            MatchBars()
            BonkTheme { BonkRoot(request) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        request.value = when (intent.action) {
            ACTION_CHECK_IN -> CheckInRequest.Existing(intent.getLongExtra(EXTRA_ID, 0))
            ACTION_NEW_CHECK_IN -> CheckInRequest.New
            else -> return
        }
    }

    companion object {
        private const val ACTION_CHECK_IN = "com.bonk.CHECK_IN"
        private const val ACTION_NEW_CHECK_IN = "com.bonk.NEW_CHECK_IN"
        private const val EXTRA_ID = "id"

        fun intent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        fun checkInIntent(context: Context, id: Long): Intent = intent(context).setAction(ACTION_CHECK_IN).putExtra(EXTRA_ID, id)

        fun newCheckInIntent(context: Context): Intent = intent(context).setAction(ACTION_NEW_CHECK_IN)
    }
}

sealed interface CheckInRequest {
    data class Existing(val id: Long) : CheckInRequest
    data object New : CheckInRequest
}

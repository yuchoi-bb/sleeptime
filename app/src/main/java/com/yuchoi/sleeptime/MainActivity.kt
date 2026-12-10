package com.yuchoi.sleeptime

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.yuchoi.sleeptime.ui.App
import com.yuchoi.sleeptime.widget.SleepWidget

class MainActivity : ComponentActivity() {
    /** onResume 마다 증가 → 화면이 최신 시각/데이터로 다시 계산됨 */
    private val resumeTick = mutableIntStateOf(0)

    /** 셔틀Go 등에서 '공유'로 받은 텍스트 */
    private val sharedText = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            App(
                resumeTick = resumeTick.intValue,
                sharedText = sharedText.value,
                onShareHandled = { sharedText.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            sharedText.value = text
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
        SleepWidget.refreshAll(this)
    }
}

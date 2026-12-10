package com.yuchoi.sleeptime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import com.yuchoi.sleeptime.ui.App
import com.yuchoi.sleeptime.widget.SleepWidget

class MainActivity : ComponentActivity() {
    /** onResume 마다 증가 → 화면이 최신 시각/데이터로 다시 계산됨 */
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App(resumeTick.intValue) }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
        SleepWidget.refreshAll(this)
    }
}

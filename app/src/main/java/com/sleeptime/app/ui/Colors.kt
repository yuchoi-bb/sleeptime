package com.sleeptime.app.ui

import androidx.compose.ui.graphics.Color
import com.sleeptime.app.data.Destination

object C {
    val Bg = Color(0xFF16132B)
    val Card = Color(0xFF221D40)
    val Line = Color(0xFF3A3363)
    val Ink = Color(0xFFF1EEFF)
    val Mute = Color(0xFFA9A2CF)
    val Acc = Color(0xFFC6B6FF)
    val Wake = Color(0xFFFF9E7A)
    val Ok = Color(0xFF9BE3C4)
    val Cycle = Color(0xFF5B4FA8)
    val Spare = Color(0xFF2C2550)
}

fun destBg(d: Destination) = when (d) {
    Destination.H1 -> Color(0xFFFFD3C2)
    Destination.DSR -> Color(0xFFC9F2E0)
}

fun destInk(d: Destination) = when (d) {
    Destination.H1 -> Color(0xFF5A1D08)
    Destination.DSR -> Color(0xFF0B3D2A)
}

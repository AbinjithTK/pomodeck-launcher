package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import app.rive.runtime.kotlin.core.Fit
import app.rive.runtime.kotlin.core.Loop
import com.ajstudio.pomodecklauncher.R
import com.ajstudio.pomodecklauncher.domain.Mood

/** The artboard's own background colour, so the circle and the animation meet without a seam. */
val PomoBack = Color(0xFF101119)

/**
 * Pomo's animated face from the Rive file (artboard "Pomo": sleep, wake, work, done).
 * The artboard is wider than Pomo, so the view is drawn larger than the circle and cropped.
 * If Rive cannot load, a plain red circle stands in.
 */
@Composable
fun PomoFace(mood: Mood?, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = remember {
        runCatching {
            RiveAnimationView(context).apply {
                setRiveResource(R.raw.pomo, artboardName = "Pomo", autoplay = false, fit = Fit.COVER)
            }
        }.getOrNull()
    }
    Box(modifier.requiredSize(size).clip(CircleShape).background(PomoBack), contentAlignment = Alignment.Center) {
        if (view == null) {
            Box(Modifier.requiredSize(size * 0.7f).background(PomoRed, CircleShape))
        } else {
            AndroidView(factory = { view }, modifier = Modifier.requiredSize(size * 1.3f))
        }
    }
    LaunchedEffect(view, mood) {
        val v = view ?: return@LaunchedEffect
        val clip = when (mood) {
            null, Mood.SLEEPY -> "sleep"
            Mood.SPOOKY -> "wake"
            Mood.HAPPY -> "done"
            Mood.CALM, Mood.TALK -> "work"
        }
        runCatching { v.stop(); v.play(clip, Loop.LOOP) }
    }
}

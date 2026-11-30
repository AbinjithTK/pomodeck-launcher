package com.ajstudio.pomodecklauncher.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.text.TextStyle

/**
 * Hosts the Widgets page on its own until the home pager gets its hook (the next slice). It is only
 * registered in the debug manifest, so a release build has no way in yet.
 */
class WidgetsActivity : ComponentActivity() {
    private val vm: WidgetsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent { ProvideTextStyle(TextStyle(fontFamily = Sans)) { WidgetsPage(vm, onExit = { finish() }) } }
    }
}

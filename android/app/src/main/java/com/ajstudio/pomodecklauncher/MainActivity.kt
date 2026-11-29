package com.ajstudio.pomodecklauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.ui.HomeScreen

class MainActivity : ComponentActivity() {
    private val vm: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark system bars with light icons, to match the true-dark home screen.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            // A launcher has nowhere to go "back" to; Back just closes a card.
            BackHandler { vm.dismiss() }
            HomeScreen(
                state = state,
                onLaunch = { Apps.launch(this, it) },
                onSubmit = vm::submit,
                onConfirm = vm::confirmPlan,
                onDismiss = vm::dismiss,
                ghosts = com.ajstudio.pomodecklauncher.ui.GhostActions(
                    line = vm::ghostLine,
                    bringBack = vm::bringBack,
                    layToRest = vm::layToRest,
                    turnOn = vm::turnOnGhosts,
                    dismissOffer = vm::dismissGhostOffer,
                ),
                haunt = com.ajstudio.pomodecklauncher.ui.HauntActions(
                    isHaunted = vm::isHaunted,
                    tap = vm::tapHaunted,
                    openNow = vm::openAnyway,
                    setHaunted = vm::setHaunted,
                    insightButton = vm::insightButton,
                    applyInsight = vm::applyInsight,
                    dismissInsight = vm::dismissInsight,
                ),
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // On-device inference only runs while the app is in the foreground, which is
        // exactly when a launcher is showing. Prepare Pomo's line here.
        vm.onHomeShown()
        vm.refreshApps()
    }
}

package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ArcadeViewModel
import com.example.ui.screens.PixelFlapWorldStage
import com.example.ui.theme.PixelFlapTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            PixelFlapTheme {
                val viewModel: ArcadeViewModel = viewModel()
                val profile by viewModel.profile.collectAsStateWithLifecycle()
                val topRuns by viewModel.topRuns.collectAsStateWithLifecycle()
                val todayDaily by viewModel.todayDaily.collectAsStateWithLifecycle()
                val hud by viewModel.hudState.collectAsStateWithLifecycle()
                val destination by viewModel.destination.collectAsStateWithLifecycle()

                LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
                    viewModel.onHostPaused()
                }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.onHostResumed()
                }

                PixelFlapWorldStage(
                    viewModel = viewModel,
                    profile = profile,
                    topRuns = topRuns,
                    todayDaily = todayDaily,
                    hud = hud,
                    destination = destination
                )
            }
        }
    }
}

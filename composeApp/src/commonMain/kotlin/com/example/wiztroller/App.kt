package com.example.wiztroller

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.wiztroller.ui.screens.BulbControlScreen
import com.example.wiztroller.ui.screens.BulbListScreen
import com.example.wiztroller.ui.theme.WizTrollerTheme
import com.example.wiztroller.viewmodel.BulbViewModel

/**
 * Root composable for the WiZ Controller app.
 * Manages simple navigation between bulb list and bulb control screens.
 */
@Composable
fun App(viewModel: BulbViewModel) {
    WizTrollerTheme(darkTheme = true) {
        val selectedBulb by viewModel.selectedBulb.collectAsState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = selectedBulb?.mac,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (targetState != null) {
                        // Going to control screen
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        // Going back to list
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it } + fadeOut())
                    }
                },
                label = "navigation",
                contentAlignment = Alignment.Center,
                contentKey = { it ?: "list" }
            ) { mac ->
                if (mac != null) {
                    BulbControlScreen(
                        viewModel = viewModel,
                        bulbMac = mac,
                        onBack = { viewModel.selectBulb(null) }
                    )
                } else {
                    BulbListScreen(
                        viewModel = viewModel,
                        onBulbClick = { viewModel.selectBulb(it) }
                    )
                }
            }
        }
    }
}

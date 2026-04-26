package com.example.wiztroller

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.wiztroller.viewmodel.BulbViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BulbViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Share the Application's repository with the ViewModel
        viewModel.useRepository(WizApplication.instance.repository)

        // Handle predictive back gesture
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val selectedBulb = viewModel.selectedBulb.value
                if (selectedBulb != null) {
                    // If we're viewing a bulb detail screen, go back to main list
                    viewModel.selectBulb(null)
                } else {
                    // If no bulb selected, allow default back behavior
                    // (which will close the app since we're at the root)
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        setContent {
            App(viewModel)
        }
    }

    /**
     * Legacy back button support
     */
    override fun onBackPressed() {
        val selectedBulb = viewModel.selectedBulb.value
        if (selectedBulb != null) {
            viewModel.selectBulb(null)
        } else {
            super.onBackPressed()
        }
    }
}

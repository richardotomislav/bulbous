package com.rtapps.bulbous

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import com.rtapps.bulbous.viewmodel.BulbViewModel

class MainActivity : ComponentActivity() {

    companion object {
        var instance: MainActivity? = null
    }

    private val viewModel: BulbViewModel by viewModels()
    private var logsToExport = ""

    private val createDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let {
            contentResolver.openOutputStream(it)?.use { out ->
                out.write(logsToExport.toByteArray())
            }
            android.widget.Toast.makeText(this, "Logs exported successfully", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun exportLogs(logs: String) {
        logsToExport = logs
        createDocumentLauncher.launch("wiz_controller_logs.txt")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        instance = this

        // Share the Application's repository with the ViewModel
        viewModel.useRepository(BulbousApplication.instance.repository)

        // Handle predictive back gesture
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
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
                }
            }
        })

        setContent {
            App(viewModel)
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) {
            instance = null
        }
    }
}




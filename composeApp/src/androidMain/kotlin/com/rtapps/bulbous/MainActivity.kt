package com.rtapps.bulbous

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import java.lang.ref.WeakReference
import org.koin.android.ext.android.get

class MainActivity : ComponentActivity() {

    companion object {
        // Weak holder: Platform.android.kt's exportLogs needs the current activity for the
        // document-picker launcher, but a strong static Activity reference would leak the
        // whole view hierarchy across recreations.
        private var instanceRef: WeakReference<MainActivity>? = null
        val instance: MainActivity? get() = instanceRef?.get()
    }

    /**
     * Resolves [BulbViewModel] with the Koin-provided repository and visibility facade
     * singletons, while still letting Android's `ViewModelStore` own the instance's lifecycle
     * (survives config changes) — avoids pulling in koin-compose-viewmodel for a single call site.
     */
    private val viewModelFactory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return BulbViewModel(get<BulbRepository>(), get<BulbActionsFacade>()) as T
        }
    }

    private val viewModel: BulbViewModel by viewModels { viewModelFactory }

    // Resolve from Koin like the desktop entry point does, so both platforms share one wiring
    // path instead of Android falling back to App()'s default remember{} construction.
    private val themeViewModel: ThemeViewModel by lazy { get<ThemeViewModel>() }
    private var logsToExport = ""

    private val createDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let {
            contentResolver.openOutputStream(it)?.use { out ->
                out.write(logsToExport.toByteArray())
            }
            android.widget.Toast.makeText(this, getString(R.string.toast_logs_exported), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun exportLogs(logs: String) {
        logsToExport = logs
        createDocumentLauncher.launch("wiz_controller_logs.txt")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        instanceRef = WeakReference(this)

        // System back is owned by the shell (`AppBackHandler` in AppShell/App): it pops pushed
        // routes and returns to the Luces tab before the activity's default (exit) applies.

        setContent {
            App(viewModel, themeViewModel)
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() == this) {
            instanceRef = null
        }
    }
}




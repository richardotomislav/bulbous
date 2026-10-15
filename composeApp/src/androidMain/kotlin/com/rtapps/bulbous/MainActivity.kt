package com.rtapps.bulbous

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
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
import com.rtapps.bulbous.schedule.ScheduleEngine
import com.rtapps.bulbous.util.AndroidNotificationPermission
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

    /** The notice permission and the schedule engine, both Koin singletons — see PlatformModule. */
    private val notifications: AndroidNotificationPermission = get()
    private val scheduleEngine: ScheduleEngine by lazy { get<ScheduleEngine>() }

    /**
     * The POST_NOTIFICATIONS dialog. Registered here, before onStart as Android requires, so the
     * first-launch ask and the Ajustes row launch the same request; the result only refreshes the
     * permission's state, because a granted dialog is not the app's event.
     */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { notifications.refresh() }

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

    /** Launches the POST_NOTIFICATIONS dialog — see [AndroidNotificationPermission.request]. */
    fun launchNotificationPermissionRequest() {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** Opens this app's notification settings; the only way back once the OS stops asking. */
    fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        instanceRef = WeakReference(this)

        // Story 18: ask once, at first launch, with the app in front of the user. A denial costs the
        // two notices and nothing else — the in-app missed-run report does not depend on it.
        if (notifications.shouldAskOnFirstLaunch()) {
            notifications.markAsked()
            notifications.request()
        }

        // The cold-start half of the window rule: report what the app slept through, fire nothing
        // late (ADR-0002). Re-entered whenever the activity is recreated, which is harmless — the
        // boundary it measures from has already moved past the last decision.
        scheduleEngine.onAppStart()

        // System back is owned by the shell (`AppBackHandler` in AppShell/App): it pops pushed
        // routes and returns to the Luces tab before the activity's default (exit) applies.

        setContent {
            App(viewModel, themeViewModel)
        }
    }

    override fun onStop() {
        // The boundary the next cold start measures the gap from: while this process is alive its
        // alarms keep evaluating, but once it is gone the last instant it was awake is this one.
        scheduleEngine.onBackground()
        super.onStop()
    }

    override fun onStart() {
        super.onStart()
        // Coming back from the system permission dialog (or from the app's own notification
        // settings) is the only signal that the notice permission changed outside the app.
        notifications.refresh()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() == this) {
            instanceRef = null
        }
    }
}




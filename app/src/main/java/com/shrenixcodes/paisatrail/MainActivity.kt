package com.shrenixcodes.paisatrail

import android.content.Intent
import android.os.Bundle
import android.app.KeyguardManager
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val request = mutableStateOf<AddRequest?>(null)
    private val today = mutableStateOf(LocalDate.now())

    // App lock: asks for fingerprint or screen-lock PIN on open, and after a minute away.
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val lockOn = mutableStateOf(false)
    private val locked = mutableStateOf(false)
    private var leftAt = 0L // when the app was last left unlocked (elapsedRealtime); 0 = not unlocked yet
    private var authenticating = false // the PIN screen stops this activity; don't prompt twice
    private lateinit var prompt: BiometricPrompt

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super.onCreate: swaps the launch theme for the app theme. Held only until the
        // first data arrives (usually a few frames), never longer than a second.
        var ready = false
        installSplashScreen().setKeepOnScreenCondition { !ready }
        lifecycleScope.launch { delay(1_000); ready = true }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lockOn.value = prefs.getBoolean("app_lock", false)
        savedInstanceState?.let { leftAt = it.getLong("leftAt"); locked.value = it.getBoolean("locked") }
        applySecureFlag()
        prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authenticating = false
                locked.value = false
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { authenticating = false }
        })
        // Only on a fresh start: after rotation the sheet's own state is restored instead.
        if (savedInstanceState == null) handle(intent)
        val db = AppDb.get(this)
        loadCategories(this)
        // Refresh the date whenever the app is visible and again at each midnight while it stays open.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    today.value = LocalDate.now()
                    write { db.addDueRecurring(LocalDate.now()) }
                    val now = LocalDateTime.now()
                    delay(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + 1_000)
                }
            }
        }
        val dao = db.expenses()
        val all = dao.all()
        setContent {
            PaisaTheme {
                // null while loading, so the empty state never flashes on launch
                val expenses by all.collectAsState(initial = null)
                if (expenses != null || locked.value) ready = true
                val rules by db.recurring().all().collectAsState(initial = emptyList())
                if (locked.value) { LockScreen(::unlock); return@PaisaTheme }
                HomeScreen(
                    expenses,
                    onSave = { write { dao.save(it) } },
                    onDelete = { write { dao.delete(it) } },
                    onImport = { write { dao.insertAll(it) } },
                    recurring = rules,
                    onAddRecurring = { write { db.recurring().add(it) } },
                    onStopRecurring = { write { db.recurring().delete(it) } },
                    today = today.value,
                    appLock = lockOn.value,
                    onAppLockChange = ::setAppLock,
                    request = request.value,
                    onRequestHandled = { request.value = null },
                    // Opened from another app's Share menu: go back to that app once the expense is done.
                    onRequestDone = { if (intent?.action == Intent.ACTION_SEND) finish() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (lockOn.value && (leftAt == 0L || SystemClock.elapsedRealtime() - leftAt > 60_000)) locked.value = true
        if (locked.value) unlock()
    }

    override fun onStop() {
        super.onStop()
        if (!locked.value) leftAt = SystemClock.elapsedRealtime()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("leftAt", leftAt)
        outState.putBoolean("locked", locked.value)
    }

    private fun unlock() {
        if (authenticating) return
        authenticating = true
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Paisa Trail")
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build(),
        )
    }

    private fun setAppLock(on: Boolean) {
        if (on && !getSystemService(KeyguardManager::class.java).isDeviceSecure) {
            Toast.makeText(this, "Set a screen lock (PIN, pattern or fingerprint) on your phone first", Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putBoolean("app_lock", on).apply()
        lockOn.value = on
        leftAt = SystemClock.elapsedRealtime() // turning it on shouldn't lock you out this second
        applySecureFlag()
        Toast.makeText(this, if (on) "App lock on: unlock needed after a minute away" else "App lock off", Toast.LENGTH_SHORT).show()
    }

    /** With the lock on, also hide the app's content in Recents and block screenshots. */
    private fun applySecureFlag() {
        if (lockOn.value) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** Every database write goes through here, so the widget always matches the app. */
    private fun write(block: suspend () -> Unit) = appScope.launch {
        block()
        refreshWidgets(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND, ACTION_CAPTURE -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                request.value = AddRequest(text?.let(::findAmount), income = text != null && looksLikeIncome(text))
            }
            ACTION_ADD -> request.value = AddRequest(null)
        }
    }

    companion object {
        const val ACTION_ADD = "com.shrenixcodes.paisatrail.ADD"
        const val ACTION_CAPTURE = "com.shrenixcodes.paisatrail.CAPTURE"
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🔒", style = MaterialTheme.typography.displayMedium)
            Text("Paisa Trail is locked", style = MaterialTheme.typography.titleMedium)
            Button(onUnlock) { Text("Unlock") }
        }
    }
}

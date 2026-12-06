package com.shrenixcodes.paisatrail

import android.content.Intent
import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import android.app.KeyguardManager
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import kotlinx.coroutines.CancellationException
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

    private val quickAdd = mutableStateOf(false)
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) setQuickAdd(true) else toast("Allow notifications to show quick add")
    }

    private val update = mutableStateOf<Release?>(null)
    private val updating = mutableStateOf(false)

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
        // At most once a day, on a fresh start.
        if (savedInstanceState == null && System.currentTimeMillis() - prefs.getLong("update_checked_at", 0) > 86_400_000) {
            checkForUpdate(manual = false)
        }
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
                    onCheckUpdates = { checkForUpdate(manual = true) },
                    quickAdd = quickAdd.value,
                    onQuickAddChange = ::setQuickAdd,
                    onAddTile = if (Build.VERSION.SDK_INT >= 33) ::addTile else null,
                    // Opened from another app's Share menu: go back to that app once the expense is done.
                    onRequestDone = { if (intent?.action == Intent.ACTION_SEND) finish() },
                )
                update.value?.let { release ->
                    UpdateDialog(release, updating.value, onUpdate = { startUpdate(release) }, onLater = { skipUpdate(release) })
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Re-pin after a reboot or a swipe-away (Android 14+ lets users dismiss it).
        quickAdd.value = prefs.getBoolean("quick_add", false)
        if (quickAdd.value) showQuickAdd(this)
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

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun checkForUpdate(manual: Boolean) = lifecycleScope.launch {
        val release = try { latestRelease() } catch (e: Exception) { if (e is CancellationException) throw e; null }
        if (release != null) prefs.edit().putLong("update_checked_at", System.currentTimeMillis()).apply()
        when {
            release == null -> if (manual) toast("Couldn't reach GitHub. Try again later")
            !isNewer(release.version, installedVersion(this@MainActivity)) ->
                if (manual) toast("You have the latest version (${installedVersion(this@MainActivity)})")
            !manual && prefs.getString("skipped_update", null) == release.version -> Unit // asked before; "Not now"
            else -> update.value = release
        }
    }

    private fun startUpdate(release: Release) = lifecycleScope.launch {
        updating.value = true
        try {
            val file = downloadApk(applicationContext, release.apkUrl)
            if (installApk(this@MainActivity, file)) update.value = null
            else toast("Allow installs from Paisa Trail, then tap Update again")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            toast("Download failed. Check your connection and try again")
        } finally {
            updating.value = false
        }
    }

    private fun skipUpdate(release: Release) {
        prefs.edit().putString("skipped_update", release.version).apply()
        update.value = null
    }

    private fun setQuickAdd(on: Boolean) {
        if (on && !showQuickAdd(this)) {
            if (Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (!on) hideQuickAdd(this)
        prefs.edit().putBoolean("quick_add", on).apply()
        quickAdd.value = on
    }

    @RequiresApi(33)
    private fun addTile() {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, QuickAddTile::class.java),
            getString(R.string.shortcut_add),
            Icon.createWithResource(this, R.drawable.ic_launcher_foreground),
            mainExecutor,
        ) { }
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
            ACTION_ADD_INCOME -> request.value = AddRequest(null, income = true)
        }
    }

    companion object {
        const val ACTION_ADD = "com.shrenixcodes.paisatrail.ADD"
        const val ACTION_ADD_INCOME = "com.shrenixcodes.paisatrail.ADD_INCOME"
        const val ACTION_CAPTURE = "com.shrenixcodes.paisatrail.CAPTURE"
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val p = palette
    Box(Modifier.fillMaxSize().background(p.bg).padding(32.dp)) {
        Column(
            Modifier.align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(72.dp).background(p.accent, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
                Sym(R.drawable.ic_sym_lock, tint = p.onAccent, size = 32.dp)
            }
            Text("Paisa Trail is locked", style = Type.title, color = p.text1)
            Text("Unlock to see your spending", style = Type.body, color = p.text2)
        }
        BigButton("Unlock", onUnlock, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun UpdateDialog(release: Release, busy: Boolean, onUpdate: () -> Unit, onLater: () -> Unit) {
    BoldDialog(
        "Update to ${release.version}?",
        onDismiss = { if (!busy) onLater() },
        text = {
            Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                Text(release.notes.ifBlank { "A new version of Paisa Trail is ready." }.take(1_500), style = Type.body)
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent, trackColor = palette.surface3)
                }
            }
        },
        confirm = { DialogButton(if (busy) "Downloading…" else "Update", onUpdate, Tone.Accent, enabled = !busy) },
        dismiss = { DialogButton("Not now", onLater, enabled = !busy) },
    )
}

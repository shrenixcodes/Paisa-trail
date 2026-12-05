package com.shrenixcodes.paisatrail

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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

class MainActivity : ComponentActivity() {
    private val request = mutableStateOf<AddRequest?>(null)
    private val today = mutableStateOf(LocalDate.now())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                val rules by db.recurring().all().collectAsState(initial = emptyList())
                HomeScreen(
                    expenses,
                    onSave = { write { dao.save(it) } },
                    onDelete = { write { dao.delete(it) } },
                    onImport = { write { dao.insertAll(it) } },
                    recurring = rules,
                    onAddRecurring = { write { db.recurring().add(it) } },
                    onStopRecurring = { write { db.recurring().delete(it) } },
                    today = today.value,
                    request = request.value,
                    onRequestHandled = { request.value = null },
                    // Opened from another app's Share menu: go back to that app once the expense is done.
                    onRequestDone = { if (intent?.action == Intent.ACTION_SEND) finish() },
                )
            }
        }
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
            Intent.ACTION_SEND -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                request.value = AddRequest(text?.let(::findAmount), income = text != null && looksLikeIncome(text))
            }
            ACTION_ADD -> request.value = AddRequest(null)
        }
    }

    companion object {
        const val ACTION_ADD = "com.shrenixcodes.paisatrail.ADD"
    }
}

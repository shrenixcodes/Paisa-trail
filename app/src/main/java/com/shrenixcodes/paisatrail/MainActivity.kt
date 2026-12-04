package com.shrenixcodes.paisatrail

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val request = mutableStateOf<AddRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh start: after rotation the sheet's own state is restored instead.
        if (savedInstanceState == null) handle(intent)
        val dao = AppDb.get(this).expenses()
        val all = dao.all()
        setContent {
            PaisaTheme {
                // null while loading, so the empty state never flashes on launch
                val expenses by all.collectAsState(initial = null)
                HomeScreen(
                    expenses,
                    onSave = { appScope.launch { dao.save(it) } },
                    onDelete = { appScope.launch { dao.delete(it) } },
                    request = request.value,
                    onRequestHandled = { request.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> request.value = AddRequest(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.let(::findAmount))
            ACTION_ADD -> request.value = AddRequest(null)
        }
    }

    companion object {
        const val ACTION_ADD = "com.shrenixcodes.paisatrail.ADD"
    }
}

package com.shrenixcodes.paisatrail

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = AppDb.get(this).expenses()
        val all = dao.all()
        setContent {
            PaisaTheme {
                // null while loading, so the empty state never flashes on launch
                val expenses by all.collectAsState(initial = null)
                HomeScreen(
                    expenses,
                    onSave = { lifecycleScope.launch { dao.save(it) } },
                    onDelete = { lifecycleScope.launch { dao.delete(it) } },
                )
            }
        }
    }
}

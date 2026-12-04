package com.shrenixcodes.paisatrail

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val categories = listOf("Food", "Travel", "Bills", "Shopping", "Other")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = AppDb.get(this).expenses()
        val all = dao.all()
        setContent {
            MaterialTheme {
                val expenses by all.collectAsState(initial = emptyList())
                Surface(Modifier.fillMaxSize()) {
                    Screen(
                        expenses,
                        onAdd = { lifecycleScope.launch { dao.add(it) } },
                        onDelete = { lifecycleScope.launch { dao.delete(it) } },
                    )
                }
            }
        }
    }
}

private fun date(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

@Composable
private fun Screen(expenses: List<Expense>, onAdd: (Expense) -> Unit, onDelete: (Expense) -> Unit) {
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(categories.first()) }
    var pendingDelete by remember { mutableStateOf<Expense?>(null) }
    val paise = parsePaise(amount)
    val month = YearMonth.now()
    val total = expenses.filter { YearMonth.from(date(it.createdAt)) == month }.sumOf { it.paise }

    Column(
        Modifier.safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("This month: ${formatPaise(total)}", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            amount, { amount = it },
            label = { Text("Amount (₹)") },
            isError = amount.isNotEmpty() && paise == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            note, { note = it },
            label = { Text("Note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach {
                FilterChip(selected = it == category, onClick = { category = it }, label = { Text(it) })
            }
        }
        Button(
            onClick = {
                onAdd(Expense(paise = paise!!, category = category, note = note.trim()))
                amount = ""
                note = ""
            },
            enabled = paise != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Add expense") }

        LazyColumn(Modifier.weight(1f)) {
            items(expenses, key = { it.id }) { e ->
                ListItem(
                    headlineContent = { Text("${formatPaise(e.paise)} · ${e.category}") },
                    supportingContent = {
                        val day = date(e.createdAt).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                        Text(if (e.note.isEmpty()) day else "$day · ${e.note}")
                    },
                    trailingContent = { TextButton({ pendingDelete = e }) { Text("Delete") } },
                )
            }
        }
    }

    pendingDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ${formatPaise(e.paise)}?") },
            confirmButton = { TextButton({ onDelete(e); pendingDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton({ pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

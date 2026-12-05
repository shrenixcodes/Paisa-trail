@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.shrenixcodes.paisatrail

import android.content.Context
import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.core.app.NotificationManagerCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import kotlin.math.abs
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** Expense categories: built-in ones, then the user's own. Reading it in a composable recomposes on changes. */
private val categories: Map<String, String> get() = builtInCategories + customCategories

private val incomeCategories = linkedMapOf(
    "Salary" to "💼", "Refund" to "↩️", "Gift" to "🎁", "Income" to "💰",
)

private fun iconFor(category: String) = categories[category] ?: incomeCategories[category] ?: "🏷️"

/** Filter value meaning "all income", kept apart from real category names. */
private const val INCOME_FILTER = "\u0000income"

private val csvTypes = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/octet-stream")

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")

private val easeOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

private fun localDay(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun HomeScreen(
    expenses: List<Expense>?,
    onSave: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    onImport: (List<Expense>) -> Unit = {},
    today: LocalDate = LocalDate.now(),
    request: AddRequest? = null,
    onRequestHandled: () -> Unit = {},
    onRequestDone: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    quickAdd: Boolean = false,
    onQuickAddChange: (Boolean) -> Unit = {},
    onAddTile: (() -> Unit)? = null,
    appLock: Boolean = false,
    onAppLockChange: (Boolean) -> Unit = {},
    recurring: List<Recurring> = emptyList(),
    onAddRecurring: (Recurring) -> Unit = {},
    onStopRecurring: (Recurring) -> Unit = {},
) {
    // True while the open sheet came from a share or shortcut, so closing it can hand back to that app.
    var fromRequest by rememberSaveable { mutableStateOf(false) }
    var prefill by rememberSaveable { mutableStateOf<Long?>(null) }
    var prefillIncome by rememberSaveable { mutableStateOf(false) }
    // null = closed, 0 = new expense, otherwise the id being edited
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var budget by remember { mutableLongStateOf(prefs.getLong("budget", 0L)) }
    var editingBudget by rememberSaveable { mutableStateOf(false) }
    // Which settings dialog is open, if any.
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Bumped on every opening so the sheet never reuses a previous opening's fields
    // (e.g. a shared SMS arriving while an edit is open must not save over that edit as a copy).
    var sheetSession by rememberSaveable { mutableIntStateOf(0) }
    fun openSheet(id: Long) { sheetSession++; sheetId = id }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        prefill = request.paise
        prefillIncome = request.income
        openSheet(0L)
        fromRequest = true
        onRequestHandled()
    }
    var monthKey by rememberSaveable { mutableIntStateOf(YearMonth.now().key()) }
    val month = monthOfKey(monthKey)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // ponytail: the file is read on the main thread; fine for exports of a few thousand rows.
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val message = runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            val result = parseCsv(text)
            val seen = expenses.orEmpty().map { it.importKey() }.toHashSet()
            val fresh = result.expenses.filter { seen.add(it.importKey()) } // also drops repeats within the file
            onImport(fresh)
            listOfNotNull(
                "Imported ${fresh.size} " + if (fresh.size == 1) "entry" else "entries",
                (result.expenses.size - fresh.size).takeIf { it > 0 }?.let { "$it already here" },
                result.unreadable.takeIf { it > 0 }?.let { "$it unreadable" },
            ).joinToString(" · ")
        }.getOrElse { it.message ?: "Couldn't read that file" }
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun delete(e: Expense) {
        onDelete(e)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                "Deleted ${formatPaise(e.paise)}", actionLabel = "Undo", duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) onSave(e)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Paisa Trail", fontWeight = FontWeight.SemiBold) },
                actions = {
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        TextButton({ menu = true }, Modifier.semantics { contentDescription = "More options" }) {
                            Text("⋮", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
                        }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Export CSV") },
                                enabled = !expenses.isNullOrEmpty(),
                                onClick = {
                                    menu = false
                                    runCatching { shareCsv(context, expenses.orEmpty()) }
                                        .onFailure { Toast.makeText(context, "Couldn't export expenses", Toast.LENGTH_LONG).show() }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Import CSV") },
                                onClick = { menu = false; importer.launch(csvTypes) },
                            )
                            // Groups: data · organising · ways to add · app (matches the Figma design).
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Categories") }, onClick = { menu = false; dialog = "categories" })
                            DropdownMenuItem(text = { Text("Repeating entries") }, onClick = { menu = false; dialog = "recurring" })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Payment capture") }, onClick = { menu = false; dialog = "capture" })
                            DropdownMenuItem(
                                text = { Text(if (quickAdd) "Quick-add notification: on" else "Quick-add notification: off") },
                                onClick = { menu = false; onQuickAddChange(!quickAdd) },
                            )
                            onAddTile?.let { add ->
                                DropdownMenuItem(text = { Text("Add Quick Settings tile") }, onClick = { menu = false; add() })
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (appLock) "App lock: on" else "App lock: off") },
                                onClick = { menu = false; onAppLockChange(!appLock) },
                            )
                            DropdownMenuItem(text = { Text("Check for updates") }, onClick = { menu = false; onCheckUpdates() })
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { AddButton { fromRequest = false; prefill = null; prefillIncome = false; openSheet(0L) } },
    ) { padding ->
        if (expenses == null) return@Scaffold
        val inMonth = expenses.filter { YearMonth.from(localDay(it.createdAt)) == month }
        val shown = inMonth.filter {
            (filter == null || (filter == INCOME_FILTER && it.isIncome) || it.category == filter) &&
                (query.isBlank() || it.note.contains(query.trim(), ignoreCase = true) || it.category.contains(query.trim(), ignoreCase = true))
        }
        val days = shown.groupBy { localDay(it.createdAt) }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "summary") {
                val spentByMonth = expenses.filterNot { it.isIncome }
                    .groupBy { YearMonth.from(localDay(it.createdAt)) }
                    .mapValues { (_, list) -> list.sumOf { it.paise } }
                Summary(
                    month, inMonth, today,
                    previous = spentByMonth[month.minusMonths(1)] ?: 0,
                    history = (5L downTo 0L).map { month.minusMonths(it) }.map { it to (spentByMonth[it] ?: 0L) },
                    onMonth = { monthKey = it.key() }, budget = budget, onBudget = { editingBudget = true })
            }
            when {
                expenses.isEmpty() -> item(key = "empty") { EmptyState() }
                inMonth.isEmpty() -> item(key = "empty-month") {
                    Text(
                        "Nothing recorded in ${month.format(monthFormat)}",
                        Modifier.animateItem().fillMaxWidth().padding(32.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (inMonth.isNotEmpty()) {
                item(key = "filters") {
                    Box(Modifier.animateItem()) {
                        Filters(query, { query = it }, filter, { filter = it })
                    }
                }
                if (shown.isEmpty()) item(key = "no-match") {
                    Text(
                        "No matching expenses",
                        Modifier.animateItem().fillMaxWidth().padding(32.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            days.forEach { (day, list) ->
                item(key = "day-$day") {
                    Row(
                        Modifier.animateItem().fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                            .semantics(mergeDescendants = true) { heading() },
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(dayLabel(day, today), style = MaterialTheme.typography.titleSmall)
                        val spent = list.filterNot { it.isIncome }.sumOf { it.paise }
                        Text(
                            if (spent > 0) formatPaise(spent) else "+" + formatPaise(list.sumOf { it.paise }),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
                items(list, key = { it.id }) { e ->
                    Box(Modifier.animateItem()) { ExpenseRow(e, onEdit = { fromRequest = false; openSheet(e.id) }) { delete(e) } }
                }
            }
        }
    }

    when (dialog) {
        "recurring" -> RecurringDialog(recurring, onStopRecurring) { dialog = null }
        "categories" -> CategoriesDialog(onAdd = { dialog = "new-category" }) { dialog = null }
        "new-category" -> NewCategoryDialog { dialog = "categories" }
        "capture" -> CaptureDialog { dialog = null }
    }

    if (editingBudget) BudgetDialog(budget) {
        budget = it
        prefs.edit().putLong("budget", it).apply()
        scope.launch { refreshWidgets(context) }
        editingBudget = false
    }

    sheetId?.let { id ->
        val initial = expenses?.find { it.id == id }
        if (id == 0L || initial != null) key(sheetSession) {
            AddSheet(
                initial,
                prefillPaise = prefill,
                prefillIncome = prefillIncome,
                // Close first, then delete: deleting removes the expense this sheet is showing.
                onDelete = { initial?.let(::delete) },
                onSave = {
                    onSave(it)
                    // Show the saved expense: open its month and drop filters that could hide it.
                    monthKey = YearMonth.from(localDay(it.createdAt)).key()
                    query = ""
                    filter = null
                },
                onRepeat = onAddRecurring,
                onClose = {
                    sheetId = null
                    prefill = null
                    prefillIncome = false
                    if (fromRequest) { fromRequest = false; onRequestDone() }
                },
            )
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(160, easing = easeOut), label = "press")
    ExtendedFloatingActionButton(
        onClick = onClick,
        interactionSource = source,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) { Text("+  Add expense") }
}

@Composable
private fun Summary(
    month: YearMonth,
    list: List<Expense>,
    today: LocalDate,
    previous: Long,
    history: List<Pair<YearMonth, Long>>,
    onMonth: (YearMonth) -> Unit, budget: Long, onBudget: () -> Unit) {
    val spending = list.filterNot { it.isIncome }
    val total = spending.sumOf { it.paise }
    val received = list.filter { it.isIncome }.sumOf { it.paise }
    Card(
        Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        // Lines like "Received" or the budget bar come and go; grow the card instead of jumping.
        Column(
            Modifier.then(if (LocalReduceMotion.current) Modifier else Modifier.animateContentSize(tween(250, easing = easeOut))).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ onMonth(month.minusMonths(1)) }, Modifier.semantics { contentDescription = "Previous month" }) {
                    Text("‹", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
                }
                MonthLabel(month, Modifier.weight(1f))
                TextButton(
                    { onMonth(month.plusMonths(1)) },
                    Modifier.semantics { contentDescription = "Next month" },
                    enabled = month < YearMonth.from(today),
                ) { Text("›", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge) }
            }
            Column {
                Text("Spent", Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
                Total(total)
                changeLabel(total, previous)?.let {
                    Text(
                        "$it vs ${month.minusMonths(1).format(DateTimeFormatter.ofPattern("MMMM"))}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
            }
            if (received > 0) {
                Text(
                    "Received ${formatPaise(received)} · Net ${if (received >= total) "+" else "−"}${formatPaise(abs(received - total))}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (total > 0) DailyChart(month, spending)
            if (month == YearMonth.from(today)) {
                projectMonth(total, today.dayOfMonth, month.lengthOfMonth())?.let { projected ->
                    val overBudget = budget > 0 && projected > budget
                    Text(
                        "On pace for ${formatPaise(projected)} by month end" + if (overBudget) " — above budget" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (overBudget) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                }
            }
            if (budget > 0) BudgetBar(total, budget)
            TextButton(onBudget, contentPadding = PaddingValues(0.dp)) {
                Text(if (budget > 0) "Edit budget" else "Set a monthly budget")
            }
            spending.groupBy { it.category }
                .mapValues { (_, items) -> items.sumOf { it.paise } }
                .entries.sortedByDescending { it.value }
                .forEach { (name, paise) ->
                    key(name) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                IconLabel(iconFor(name), name, Modifier.weight(1f))
                                Text(formatPaise(paise))
                            }
                            CategoryBar(paise.toFloat() / total)
                        }
                    }
                }
            if (history.count { it.second > 0 } >= 2) {
                Text("Last 6 months", Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
                MonthsChart(history, month, YearMonth.from(today), onMonth)
            }
        }
    }
}

@Composable
private fun MonthLabel(month: YearMonth, modifier: Modifier) {
    val reduce = LocalReduceMotion.current
    // Slides in from the side you navigated toward: spatial consistency.
    AnimatedContent(
        month, modifier,
        transitionSpec = {
            if (reduce) return@AnimatedContent fadeIn(tween(150)) togetherWith fadeOut(tween(150))
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(220, easing = easeOut)) { it / 5 * dir } + fadeIn(tween(220, easing = easeOut)))
                .togetherWith(slideOutHorizontally(tween(160, easing = easeOut)) { -it / 5 * dir } + fadeOut(tween(120)))
        },
        label = "month",
    ) { Text(it.format(monthFormat), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun Total(paise: Long) {
    val reduce = LocalReduceMotion.current
    AnimatedContent(
        paise,
        transitionSpec = {
            if (reduce) return@AnimatedContent fadeIn(tween(150)) togetherWith fadeOut(tween(150))
            val dir = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(200, easing = easeOut)) { it / 3 * dir } + fadeIn(tween(200, easing = easeOut)))
                .togetherWith(slideOutVertically(tween(150, easing = easeOut)) { -it / 3 * dir } + fadeOut(tween(100)))
        },
        label = "total",
    ) { Text(formatPaise(it), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold) }
}

@Composable
private fun CategoryBar(fraction: Float) = ProgressBar(fraction, MaterialTheme.colorScheme.primary)

@Composable
private fun DailyChart(month: YearMonth, list: List<Expense>) {
    val perDay = LongArray(month.lengthOfMonth())
    list.forEach { perDay[localDay(it.createdAt).dayOfMonth - 1] += it.paise }
    val peak = perDay.indices.maxBy { perDay[it] }
    val max = perDay[peak].coerceAtLeast(1)
    // Bars grow in when a month is opened; read only in the draw phase, so no recomposition per frame.
    val grow = remember(month) { Animatable(0f) }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(month) { if (reduce) grow.snapTo(1f) else grow.animateTo(1f, tween(350, easing = easeOut)) }
    val bar = MaterialTheme.colorScheme.primary
    val description = "Daily spending chart. Highest: ${formatPaise(perDay[peak])} on " +
        month.atDay(peak + 1).format(DateTimeFormatter.ofPattern("d MMM"))
    Canvas(Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = description }) {
        val slot = size.width / perDay.size
        val w = slot * 0.6f
        perDay.forEachIndexed { i, paise ->
            if (paise == 0L) return@forEachIndexed
            val h = maxOf(size.height * paise / max, 3.dp.toPx()) * grow.value
            drawRoundRect(bar, Offset(i * slot + (slot - w) / 2, size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    }
}

/** Spending per month, ending at the month on screen; tap a bar to open that month. */
/** "🍜 Food" on screen; TalkBack reads just "Food". */
@Composable
private fun IconLabel(icon: String, name: String, modifier: Modifier = Modifier) =
    Text("$icon $name", modifier.semantics { contentDescription = name })

@Composable
private fun MonthsChart(history: List<Pair<YearMonth, Long>>, selected: YearMonth, current: YearMonth, onMonth: (YearMonth) -> Unit) {
    val max = history.maxOf { it.second }.coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        history.forEachIndexed { i, (m, paise) ->
            key(i) {
                val fraction by animateFloatAsState(paise.toFloat() / max, tween(300, easing = easeOut), label = "month-bar")
                val label = m.format(DateTimeFormatter.ofPattern("MMM"))
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = m <= current, onClickLabel = "Show ${m.format(monthFormat)}") { onMonth(m) }
                        .semantics(mergeDescendants = true) { contentDescription = "${m.format(monthFormat)}: ${formatPaise(paise)}" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth(0.6f)
                                .fillMaxHeight(if (paise > 0) fraction.coerceAtLeast(0.04f) else 0f)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (m == selected) 1f else 0.35f),
                                    RoundedCornerShape(4.dp),
                                ),
                        )
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = if (m == selected) FontWeight.Bold else null)
                }
            }
        }
    }
}

@Composable
private fun BudgetBar(spent: Long, budget: Long) {
    val over = spent > budget
    val color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            if (over) "${formatPaise(spent - budget)} over budget" else "${formatPaise(budget - spent)} left of ${formatPaise(budget)}",
            color = if (over) MaterialTheme.colorScheme.error else Color.Unspecified,
            style = MaterialTheme.typography.bodyMedium,
        )
        ProgressBar((spent.toFloat() / budget).coerceIn(0f, 1f), color)
    }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    val shown by animateFloatAsState(fraction, tween(300, easing = easeOut), label = "progress")
    val tint by animateColorAsState(color, tween(200), label = "progressColor")
    LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth(), color = tint)
}

@Composable
private fun BudgetDialog(current: Long, onSet: (Long) -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (current > 0) paiseInput(current) else "") }
    val paise = parsePaise(text)
    AlertDialog(
        onDismissRequest = { onSet(current) },
        title = { Text("Monthly budget") },
        text = {
            OutlinedTextField(
                text, { text = it },
                prefix = { Text("₹ ") },
                isError = text.isNotEmpty() && paise == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
            )
        },
        confirmButton = { TextButton({ onSet(paise!!) }, enabled = paise != null) { Text("Save") } },
        dismissButton = {
            if (current > 0) TextButton({ onSet(0) }) { Text("Remove") }
            else TextButton({ onSet(current) }) { Text("Cancel") }
        },
    )
}

@Composable
private fun Filters(query: String, onQuery: (String) -> Unit, filter: String?, onFilter: (String?) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            query, { onQuery(it.take(60)) },
            placeholder = { Text("Search notes") },
            leadingIcon = { Text("🔍") },
            trailingIcon = if (query.isEmpty()) null else ({ TextButton({ onQuery("") }) { Text("Clear") } }),
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filter == null, { onFilter(null) }, { Text("All") })
            FilterChip(filter == INCOME_FILTER, { onFilter(if (filter == INCOME_FILTER) null else INCOME_FILTER) }, { IconLabel("💰", "Income") })
            categories.forEach { (name, icon) ->
                FilterChip(filter == name, { onFilter(if (filter == name) null else name) }, { IconLabel(icon, name) })
            }
        }
    }
}

@Composable
private fun NewCategoryDialog(onDone: (String?) -> Unit) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf("🏷️") }
    val error = categoryNameError(name, categories.keys + incomeCategories.keys)
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("New category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(icon, { icon = it.take(8) }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.width(120.dp))
                OutlinedTextField(
                    name, { name = it.take(20) },
                    label = { Text("Name") },
                    isError = name.isNotEmpty() && error != null,
                    supportingText = if (name.isNotEmpty() && error != null) ({ Text(error) }) else null,
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                {
                    val clean = name.trim()
                    addCategory(context, clean, icon.trim().ifEmpty { "🏷️" })
                    onDone(clean)
                },
                enabled = error == null,
            ) { Text("Add") }
        },
        dismissButton = { TextButton({ onDone(null) }) { Text("Cancel") } },
    )
}

@Composable
private fun CategoriesDialog(onAdd: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Your categories") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (customCategories.isEmpty()) Text("Add your own, like 🏋️ Gym or 📚 Books. Built-in ones stay.")
                customCategories.forEach { (name, icon) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconLabel(icon, name, Modifier.weight(1f))
                        // Entries already using it keep the name; only the chip goes away.
                        TextButton({ removeCategory(context, name) }) { Text("Remove") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
        dismissButton = { TextButton(onAdd) { Text("Add") } },
    )
}

@Composable
private fun CaptureDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val on = remember { NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName) }
    val openSettings = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); onClose() }
    // Ask to post our own "add this?" notifications first, then open notification access.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { openSettings() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Payment capture: ${if (on) "on" else "off"}") },
        text = {
            Text(
                "Paisa Trail can read payment notifications from UPI apps and bank SMS and offer to add each one. " +
                    "You decide on every entry, and nothing leaves your phone.\n\n" +
                    if (on) "To turn it off, switch off Paisa Trail in notification access." else "To turn it on, allow Paisa Trail in notification access.",
            )
        },
        confirmButton = {
            TextButton({
                if (Build.VERSION.SDK_INT >= 33 && !on) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else openSettings()
            }) { Text("Open settings") }
        },
        dismissButton = { TextButton(onClose) { Text("Close") } },
    )
}

@Composable
private fun RecurringDialog(rules: List<Recurring>, onStop: (Recurring) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Repeating entries") },
        text = {
            if (rules.isEmpty()) {
                Text("Nothing repeats yet. Turn on “Repeat every month” when you add an entry.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    rules.forEach { r ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text((if (r.isIncome) "+" else "") + formatPaise(r.paise) + " · " + r.note.ifEmpty { r.category })
                                Text("Every month on day ${r.dayOfMonth} · ${r.category}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton({ onStop(r) }) { Text("Stop") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
    )
}

@Composable
private fun EmptyState() {
    // Fades and rises in once, on a first-ever launch.
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(shown, enter = fadeIn(tween(300, easing = easeOut)) + slideInVertically(tween(300, easing = easeOut)) { it / 8 }) {
        EmptyStateContent()
    }
}

@Composable
private fun EmptyStateContent() {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🪙", style = MaterialTheme.typography.displayMedium)
        Text("No expenses yet", style = MaterialTheme.typography.titleMedium)
        Text("Tap “Add expense” to record your first one.", textAlign = TextAlign.Center)
    }
}

@Composable
private fun ExpenseRow(e: Expense, onEdit: () -> Unit, onDelete: () -> Unit) {
    // Deliberately not saveable: an undone expense must come back un-swiped.
    val state = remember(e.id) {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f })
    }
    val delete by rememberUpdatedState(onDelete)
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state.currentValue) {
        if (state.currentValue == SwipeToDismissBoxValue.EndToStart) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            delete()
        }
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        modifier = Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("Delete") { delete(); true })
        },
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Text("Delete", color = MaterialTheme.colorScheme.onErrorContainer) }
        },
    ) {
        ListItem(
            modifier = Modifier.clickable(onClickLabel = "Edit", onClick = onEdit),
            leadingContent = {
                Box(
                    Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(iconFor(e.category), Modifier.clearAndSetSemantics {}) }
            },
            supportingContent = if (e.note.isEmpty()) null else ({ Text(e.category) }),
            trailingContent = {
                Text(
                    (if (e.isIncome) "+" else "") + formatPaise(e.paise),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (e.isIncome) MaterialTheme.colorScheme.primary else Color.Unspecified,
                )
            },
        ) { Text(e.note.ifEmpty { e.category }) }
    }
}

@Composable
private fun AddSheet(
    initial: Expense?,
    prefillPaise: Long?,
    prefillIncome: Boolean,
    onSave: (Expense) -> Unit,
    onDelete: () -> Unit,
    onRepeat: (Recurring) -> Unit,
    onClose: () -> Unit,
) {
    var repeat by rememberSaveable { mutableStateOf(false) }
    var addingCategory by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val startAmount = initial?.let { paiseInput(it.paise) } ?: prefillPaise?.let(::paiseInput) ?: ""
    // TextFieldValue so a prefilled amount starts with the cursor after it, not before it.
    var amountField by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(startAmount, TextRange(startAmount.length)))
    }
    val amount = amountField.text
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val startIncome = initial?.isIncome ?: prefillIncome
    var income by rememberSaveable { mutableStateOf(startIncome) }
    val startCategory = initial?.category ?: (if (startIncome) incomeCategories else categories).keys.first()
    var category by rememberSaveable { mutableStateOf(startCategory) }
    var epochDay by rememberSaveable { mutableLongStateOf((initial?.let { localDay(it.createdAt) } ?: today).toEpochDay()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    val paise = parsePaise(amount)
    val day = LocalDate.ofEpochDay(epochDay)
    // Values the sheet opened with; anything else counts as unsaved input.
    val dirty = !saved && (
        amount != startAmount ||
            note != (initial?.note ?: "") ||
            income != startIncome ||
            category != startCategory ||
            epochDay != (initial?.let { localDay(it.createdAt) } ?: today).toEpochDay()
        )
    val dirtyNow by rememberUpdatedState(dirty)
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    // Swipe-down, back and outside taps ask first when there is unsaved input.
    val sheet = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = {
            // saved/discarding are read live: save() hides the sheet before the next recomposition updates dirtyNow.
            if (it == SheetValue.Hidden && !saved && !discarding && dirtyNow) { askDiscard = true; false } else true
        },
    )
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }

    fun close(then: () -> Unit = {}) {
        scope.launch { sheet.hide() }.invokeOnCompletion { onClose(); then() }
    }

    fun save() {
        if (paise == null || saved) return
        saved = true
        // Keep the original time when the day is unchanged so the entry keeps its place in the list.
        val createdAt = if (initial != null && localDay(initial.createdAt) == day) initial.createdAt
        else day.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        onSave(Expense(initial?.id ?: 0, paise, category, note.trim(), createdAt, income))
        // This month's entry is the one just saved, so the rule starts from the next month.
        if (repeat && initial == null) {
            onRepeat(Recurring(paise = paise, category = category, note = note.trim(), isIncome = income, dayOfMonth = day.dayOfMonth, lastMonth = YearMonth.from(day).key()))
        }
        close()
    }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) {
        // The sheet's window may not be attached yet on some devices; a missed focus is harmless.
        LaunchedEffect(Unit) {
            if (initial == null) try { focus.requestFocus() } catch (_: IllegalStateException) {}
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${if (initial == null) "New" else "Edit"} ${if (income) "income" else "expense"}",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(false to "Expense", true to "Income").forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = income == value,
                        onClick = {
                            if (income != value) {
                                income = value
                                category = (if (value) incomeCategories else categories).keys.first()
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
            OutlinedTextField(
                amountField, { amountField = it },
                label = { Text("Amount") },
                prefix = { Text("₹ ") },
                textStyle = MaterialTheme.typography.headlineMedium,
                isError = amount.isNotEmpty() && paise == null,
                supportingText = if (amount.isNotEmpty() && paise == null) {
                    { Text("Enter an amount above ₹0, like 250 or 1,250.50") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                // Default Next stops on the chips between the two fields; go straight to the note.
                keyboardActions = KeyboardActions(onNext = { noteFocus.requestFocus() }),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (income) incomeCategories else categories).forEach { (name, icon) ->
                    FilterChip(name == category, { category = name }, { IconLabel(icon, name) })
                }
                if (!income) AssistChip(onClick = { addingCategory = true }, label = { Text("+ New") })
            }
            OutlinedTextField(
                note, { note = it.take(60) },
                label = { Text("Note (optional)") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(noteFocus),
            )
            AssistChip(onClick = { picking = true }, label = { Text("📅  ${dayLabel(day, today)}") })
            if (initial == null) {
                Row(
                    Modifier.fillMaxWidth().toggleable(repeat, role = Role.Switch, onValueChange = { repeat = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Repeat every month on day ${day.dayOfMonth}", Modifier.weight(1f))
                    Switch(repeat, onCheckedChange = null)
                }
            }
            Button(
                onClick = ::save,
                enabled = paise != null && !saved,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (initial != null) "Save changes" else if (income) "Save income" else "Save expense") }
            if (initial != null) {
                TextButton(
                    onClick = { saved = true; close(then = onDelete) },
                    enabled = !saved,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete expense") }
            }
        }
    }

    if (addingCategory) NewCategoryDialog { added -> addingCategory = false; if (added != null) category = added }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(if (initial == null) "Discard this expense?" else "Discard your changes?") },
            confirmButton = {
                TextButton({ askDiscard = false; discarding = true; close() }) { Text("Discard") }
            },
            dismissButton = { TextButton({ askDiscard = false }) { Text("Keep editing") } },
        )
    }

    if (picking) {
        // DatePicker works in UTC midnights; no future dates.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() <= today
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let {
                        epochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}

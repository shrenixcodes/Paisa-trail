@file:OptIn(ExperimentalMaterial3Api::class)

package com.shrenixcodes.paisatrail

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** Expense categories: built-in ones, then the user's own. Reading it in a composable recomposes on changes. */
val expenseCategories: List<String> get() = builtInCategories.keys.toList() + customCategories.map { it.first }

/** Filter value meaning "all income", kept apart from real category names. */
const val INCOME_FILTER = "\u0000income"

private val csvTypes = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/octet-stream")

val monthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

fun localDay(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

/** Overview entrance: one clock for all cards, so items scrolled in later don't replay it. */
const val INTRO_MS = 540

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
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var budget by remember { mutableLongStateOf(prefs.getLong("budget", 0L)) }
    var editingBudget by rememberSaveable { mutableStateOf(false) }
    // Which settings dialog is open, if any.
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    // null = closed, 0 = new entry, otherwise the id being edited
    var sheetId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Bumped on every opening so the sheet never reuses a previous opening's fields
    // (e.g. a shared SMS arriving while an edit is open must not save over that edit as a copy).
    var sheetSession by rememberSaveable { mutableIntStateOf(0) }
    fun openSheet(id: Long) { sheetSession++; sheetId = id }
    var history by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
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
    var monthKey by rememberSaveable { mutableIntStateOf(YearMonth.from(today).key()) }
    val month = monthOfKey(monthKey)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val intro = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(expenses != null) { if (expenses != null) intro.animateTo(1f, tween(INTRO_MS, easing = LinearEasing)) }
    val overviewList = rememberLazyListState()

    BackHandler(history) { history = false }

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

    val menu: @Composable () -> Unit = {
        MoreMenu(
            canExport = !expenses.isNullOrEmpty(),
            onExport = {
                runCatching { shareCsv(context, expenses.orEmpty()) }
                    .onFailure { Toast.makeText(context, "Couldn't export expenses", Toast.LENGTH_LONG).show() }
            },
            onImport = { importer.launch(csvTypes) },
            onDialog = { dialog = it },
            quickAdd = quickAdd, onQuickAddChange = onQuickAddChange, onAddTile = onAddTile,
            appLock = appLock, onAppLockChange = onAppLockChange, onCheckUpdates = onCheckUpdates,
        )
    }
    val onEdit = { e: Expense -> fromRequest = false; openSheet(e.id) }

    Scaffold(
        containerColor = palette.bg,
        snackbarHost = { SnackbarHost(snackbar) { UndoToast(it) } },
        floatingActionButton = { AddButton { fromRequest = false; prefill = null; prefillIncome = false; openSheet(0L) } },
    ) { padding ->
        if (expenses == null) return@Scaffold
        AnimatedContent(
            history,
            Modifier.padding(padding),
            transitionSpec = {
                if (reduce) return@AnimatedContent fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                // History comes in from the right and leaves the way it came.
                val dir = if (targetState) 1 else -1
                (slideInHorizontally(tween(280, easing = easeOut)) { it / 6 * dir } + fadeIn(tween(220, easing = easeOut)))
                    .togetherWith(slideOutHorizontally(tween(200, easing = easeOut)) { -it / 10 * dir } + fadeOut(tween(150)))
            },
            label = "screen",
        ) { showHistory ->
            if (showHistory) History(
                expenses, month, today, query, { query = it }, filter, { filter = it },
                startSearching = searching,
                onBack = { history = false },
                onEdit = onEdit, onDelete = ::delete, menu = menu,
            ) else Overview(
                expenses, month, today, budget,
                onMonth = { if (it <= YearMonth.from(today)) monthKey = it.key() },
                onBudget = { editingBudget = true },
                onHistory = { search, category ->
                    searching = search
                    filter = category
                    if (!search) query = ""
                    history = true
                },
                onEdit = onEdit, onDelete = ::delete,
                intro = intro, list = overviewList, menu = menu,
            )
        }
    }

    when (dialog) {
        "recurring" -> RecurringDialog(recurring, onStopRecurring) { dialog = null }
        "categories" -> CategoriesDialog(onAdd = { dialog = "new-category" }) { dialog = null }
        "new-category" -> NewCategoryDialog { dialog = "categories" }
        "capture" -> CaptureDialog { dialog = null }
    }

    if (editingBudget) BudgetSheet(budget) {
        if (it != null) {
            budget = it
            prefs.edit().putLong("budget", it).apply()
            scope.launch { refreshWidgets(context) }
        }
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
                    // Show the saved entry: open its month and drop filters that could hide it.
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

/** 64dp lime button; glows in the dark theme. */
@Composable
private fun AddButton(onClick: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .then(if (p.dark) Modifier.shadow(20.dp, shape, ambientColor = p.accent, spotColor = p.accent) else Modifier.shadow(8.dp, shape))
            .size(64.dp)
            .tap(shape, onClick = onClick)
            .background(p.accent)
            .semantics { contentDescription = "Add expense" },
        contentAlignment = Alignment.Center,
    ) { Sym(R.drawable.ic_sym_add, tint = p.onAccent, size = 28.dp) }
}

/** The ⋮ menu, grouped: data · organising · ways to add · app. */
@Composable
private fun MoreMenu(
    canExport: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDialog: (String) -> Unit,
    quickAdd: Boolean,
    onQuickAddChange: (Boolean) -> Unit,
    onAddTile: (() -> Unit)?,
    appLock: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
) {
    val p = palette
    var open by remember { mutableStateOf(false) }
    @Composable
    fun Item(text: String, value: String? = null, enabled: Boolean = true, action: () -> Unit) = DropdownMenuItem(
        text = { Text(text, style = Type.bodyStrong) },
        trailingIcon = if (value == null) null else ({ Text(value, style = Type.caption, color = p.text2) }),
        enabled = enabled,
        onClick = { open = false; action() },
        colors = MenuDefaults.itemColors(textColor = p.text1, disabledTextColor = p.text3),
    )
    @Composable
    fun Divider() = HorizontalDivider(Modifier.padding(vertical = 4.dp), color = p.hairline)
    Box {
        CircleButton(R.drawable.ic_sym_more_vert, "More options", { open = true })
        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(20.dp), containerColor = p.surface2) {
            Item("Export CSV", enabled = canExport, action = onExport)
            Item("Import CSV", action = onImport)
            Divider()
            Item("Categories") { onDialog("categories") }
            Item("Repeating entries") { onDialog("recurring") }
            Divider()
            Item("Payment capture") { onDialog("capture") }
            Item("Quick-add notification", if (quickAdd) "On" else "Off") { onQuickAddChange(!quickAdd) }
            onAddTile?.let { Item("Add Quick Settings tile", action = it) }
            Divider()
            Item("App lock", if (appLock) "On" else "Off") { onAppLockChange(!appLock) }
            Item("Check for updates", action = onCheckUpdates)
        }
    }
}

/** Fades and rises in, staggered by [index], on the shared [intro] clock. Read in draw, so no recomposition. */
fun Modifier.stagger(intro: Animatable<Float, *>, index: Int): Modifier = graphicsLayer {
    val ms = intro.value * INTRO_MS - index * 40
    val t = easeOut.transform((ms / 300f).coerceIn(0f, 1f))
    alpha = t
    translationY = (1 - t) * 12.dp.toPx()
}

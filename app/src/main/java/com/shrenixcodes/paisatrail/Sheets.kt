@file:OptIn(ExperimentalMaterial3Api::class)

package com.shrenixcodes.paisatrail

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.launch

/** Keypad text to paise; a trailing "." while typing still counts. */
private fun keypadPaise(text: String) = parsePaise(text.removeSuffix("."))

/** "₹ 1,250" with a blinking caret; grey "0" while empty. */
@Composable
private fun AmountHero(text: String, modifier: Modifier = Modifier) {
    val p = palette
    val shown = displayInput(text)
    val style = when {
        shown.length > 12 -> Type.hero.copy(fontSize = 34.sp, lineHeight = 40.sp)
        shown.length > 8 -> Type.hero.copy(fontSize = 42.sp, lineHeight = 48.sp)
        else -> Type.hero
    }
    val reduce = LocalReduceMotion.current
    val blink by rememberInfiniteTransition(label = "caret").animateFloat(
        1f, if (reduce) 1f else 0f,
        infiniteRepeatable(tween(530), RepeatMode.Reverse), label = "caret",
    )
    Row(
        modifier.fillMaxWidth().height(64.dp)
            .clearAndSetSemantics { contentDescription = "Amount, " + if (text.isEmpty()) "empty" else "₹$shown" },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("₹", Modifier.padding(end = 4.dp), style = Type.heroUnit, color = p.text2)
        Text(shown.ifEmpty { "0" }, style = style, color = if (text.isEmpty()) p.text3 else p.text1, maxLines = 1)
        Box(Modifier.padding(start = 4.dp).size(3.dp, 44.dp).graphicsLayer { alpha = blink }.background(p.accent, CircleShape))
    }
}

@Composable
fun AddSheet(
    initial: Expense?,
    prefillPaise: Long?,
    prefillIncome: Boolean,
    onSave: (Expense) -> Unit,
    onDelete: () -> Unit,
    onRepeat: (Recurring) -> Unit,
    onClose: () -> Unit,
) {
    val p = palette
    var repeat by rememberSaveable { mutableStateOf(false) }
    var addingCategory by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val startAmount = initial?.let { paiseInput(it.paise) } ?: prefillPaise?.let(::paiseInput) ?: ""
    var amount by rememberSaveable { mutableStateOf(startAmount) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    val startIncome = initial?.isIncome ?: prefillIncome
    var income by rememberSaveable { mutableStateOf(startIncome) }
    val startCategory = initial?.category ?: (if (startIncome) incomeCategories else expenseCategories).first()
    var category by rememberSaveable { mutableStateOf(startCategory) }
    var epochDay by rememberSaveable { mutableLongStateOf((initial?.let { localDay(it.createdAt) } ?: today).toEpochDay()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    val paise = keypadPaise(amount)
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
    val focusManager = LocalFocusManager.current
    val kind = if (income) "income" else "expense"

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

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = p.surface1,
        dragHandle = { BottomSheetDefaults.DragHandle(color = p.surface3) },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircleButton(R.drawable.ic_sym_close, "Close", { if (dirty) askDiscard = true else close() }, container = p.surface2)
                Text(
                    "${if (initial == null) "New" else "Edit"} $kind",
                    Modifier.weight(1f).semantics { heading() },
                    style = Type.bodyStrong, color = p.text1, textAlign = TextAlign.Center,
                )
                if (initial != null) {
                    CircleButton(
                        R.drawable.ic_sym_delete, "Delete $kind",
                        { saved = true; close(then = onDelete) },
                        enabled = !saved, container = p.surface2, tint = p.negative,
                    )
                } else Spacer(Modifier.size(40.dp))
            }
            Segmented(
                listOf("Expense", "Income"), if (income) 1 else 0,
                onSelect = { i ->
                    val value = i == 1
                    if (income != value) {
                        income = value
                        category = (if (value) incomeCategories else expenseCategories).first()
                    }
                },
            )
            AmountHero(amount)
            if (amount.isNotEmpty() && paise == null && !amount.endsWith(".")) {
                Text(
                    "Enter an amount above ₹0",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = Type.caption, color = p.negative,
                )
            }
            NoteField(note, { note = it.take(60) }, onDone = { focusManager.clearFocus() })
            Overline("Category")
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                (if (income) incomeCategories else expenseCategories).forEach { name ->
                    CategoryChoice(name, name == category) { category = name }
                }
                if (!income) NewCategoryChoice { addingCategory = true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(dayLabel(day, today), { picking = true }, icon = R.drawable.ic_sym_calendar_today)
                if (initial == null) {
                    Pill(
                        "Repeat monthly", { repeat = !repeat }, icon = R.drawable.ic_sym_repeat,
                        selected = repeat, role = Role.Checkbox,
                        modifier = Modifier.semantics { contentDescription = "Repeat every month on day ${day.dayOfMonth}" },
                    )
                }
            }
            Keypad({ amount = typeKey(amount, it) })
            BigButton(
                if (initial != null) "Save changes" else "Save $kind",
                ::save,
                enabled = paise != null && !saved,
            )
        }
    }

    if (addingCategory) NewCategoryDialog { added -> addingCategory = false; if (added != null) category = added }

    if (askDiscard) {
        BoldDialog(
            if (initial == null) "Discard this $kind?" else "Discard your changes?",
            onDismiss = { askDiscard = false },
            confirm = { DialogButton("Discard", { askDiscard = false; discarding = true; close() }, Tone.Danger) },
            dismiss = { DialogButton("Keep editing", { askDiscard = false }) },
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
            colors = DatePickerDefaults.colors(containerColor = palette.surface2),
        ) { DatePicker(picker, colors = DatePickerDefaults.colors(containerColor = palette.surface2)) }
    }
}

/** "Add a note" pill that is itself the text field. */
@Composable
private fun NoteField(note: String, onNote: (String) -> Unit, onDone: () -> Unit) {
    val p = palette
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(min = 160.dp, max = 300.dp).height(40.dp).background(p.surface2, CircleShape).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Sym(R.drawable.ic_sym_edit_note, tint = p.text2, size = 18.dp)
            BasicTextField(
                note, onNote,
                Modifier.width(IntrinsicSize.Min).widthIn(min = 100.dp).semantics { contentDescription = "Note" },
                textStyle = Type.chip.copy(color = p.text1),
                singleLine = true,
                cursorBrush = SolidColor(p.accentText),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (note.isEmpty()) Text("Add a note", style = Type.chip, color = p.text2)
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun CategoryChoice(name: String, selected: Boolean, onClick: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(52.dp * 0.32f)
    Column(
        Modifier.width(64.dp).clip(RoundedCornerShape(16.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryTile(name, if (selected) Modifier.border(2.dp, p.accent, shape) else Modifier, size = 52.dp)
        Text(name, style = Type.caption, color = if (selected) p.text1 else p.text2, maxLines = 1)
    }
}

@Composable
private fun NewCategoryChoice(onClick: () -> Unit) {
    val p = palette
    Column(
        Modifier.width(64.dp).tap(RoundedCornerShape(16.dp), label = "New category", onClick = onClick).padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(52.dp).background(p.surface2, RoundedCornerShape(52.dp * 0.32f)), contentAlignment = Alignment.Center) {
            Sym(R.drawable.ic_sym_add, tint = p.text2)
        }
        Text("New", style = Type.caption, color = p.text2)
    }
}

/** Budget on the same keypad; [onDone] gets the new budget (0 removes it) or null when dismissed. */
@Composable
fun BudgetSheet(current: Long, onDone: (Long?) -> Unit) {
    val p = palette
    var amount by rememberSaveable { mutableStateOf(if (current > 0) paiseInput(current) else "") }
    val paise = keypadPaise(amount)
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    fun finish(value: Long?) { scope.launch { sheet.hide() }.invokeOnCompletion { onDone(value) } }
    ModalBottomSheet(
        onDismissRequest = { onDone(null) },
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = p.surface1,
        dragHandle = { BottomSheetDefaults.DragHandle(color = p.surface3) },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircleButton(R.drawable.ic_sym_close, "Close", { finish(null) }, container = p.surface2)
                Text(
                    "Monthly budget", Modifier.weight(1f).semantics { heading() },
                    style = Type.bodyStrong, color = p.text1, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(40.dp))
            }
            AmountHero(amount)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                listOf(10_000, 15_000, 25_000, 50_000).forEach { rupees ->
                    Pill("₹${rupees / 1000}k", { amount = rupees.toString() }, selected = amount == rupees.toString())
                }
            }
            Keypad({ amount = typeKey(amount, it) })
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (current > 0) BigButton("Remove", { finish(0) }, Modifier.weight(1f), container = p.surface2, content = p.text1)
                BigButton("Save budget", { finish(paise) }, Modifier.weight(1f), enabled = paise != null)
            }
        }
    }
}

@Composable
fun NewCategoryDialog(onDone: (String?) -> Unit) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf("🏷️") }
    val error = categoryNameError(name, expenseCategories + incomeCategories)
    BoldDialog(
        "New category",
        onDismiss = { onDone(null) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    icon, { icon = it.take(8) }, label = { Text("Emoji") }, singleLine = true,
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.width(120.dp),
                )
                OutlinedTextField(
                    name, { name = it.take(20) },
                    label = { Text("Name") },
                    isError = name.isNotEmpty() && error != null,
                    supportingText = if (name.isNotEmpty() && error != null) ({ Text(error) }) else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirm = {
            DialogButton("Add", {
                val clean = name.trim()
                addCategory(context, clean, icon.trim().ifEmpty { "🏷️" })
                onDone(clean)
            }, Tone.Accent, enabled = error == null)
        },
        dismiss = { DialogButton("Cancel", { onDone(null) }) },
    )
}

@Composable
fun CategoriesDialog(onAdd: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val p = palette
    BoldDialog(
        "Your categories",
        onDismiss = onClose,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (customCategories.isEmpty()) Text("Add your own, like 🏋️ Gym or 📚 Books. Built-in ones stay.", style = Type.body)
                customCategories.toList().forEach { (name, _) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryTile(name, size = 36.dp)
                        Text(name, Modifier.weight(1f), style = Type.bodyStrong, color = p.text1)
                        // Entries already using it keep the name; only the choice goes away.
                        Pill("Remove", { removeCategory(context, name) }, height = 32.dp)
                    }
                }
            }
        },
        confirm = { DialogButton("Done", onClose, Tone.Accent) },
        dismiss = { DialogButton("Add", onAdd) },
    )
}

@Composable
fun CaptureDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val on = remember { NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName) }
    val openSettings = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); onClose() }
    // Ask to post our own "add this?" notifications first, then open notification access.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { openSettings() }
    BoldDialog(
        "Payment capture: ${if (on) "on" else "off"}",
        onDismiss = onClose,
        text = {
            Text(
                "Paisa Trail can read payment notifications from UPI apps and bank SMS and offer to add each one. " +
                    "You decide on every entry, and nothing leaves your phone.\n\n" +
                    if (on) "To turn it off, switch off Paisa Trail in notification access." else "To turn it on, allow Paisa Trail in notification access.",
                style = Type.body,
            )
        },
        confirm = {
            DialogButton("Open settings", {
                if (Build.VERSION.SDK_INT >= 33 && !on) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else openSettings()
            }, Tone.Accent)
        },
        dismiss = { DialogButton("Close", onClose) },
    )
}

@Composable
fun RecurringDialog(rules: List<Recurring>, onStop: (Recurring) -> Unit, onClose: () -> Unit) {
    val p = palette
    BoldDialog(
        "Repeating entries",
        onDismiss = onClose,
        text = {
            if (rules.isEmpty()) {
                Text("Nothing repeats yet. Turn on “Repeat monthly” when you add an entry.", style = Type.body)
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rules.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CategoryTile(r.category, size = 36.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    (if (r.isIncome) "+" else "") + formatPaise(r.paise) + " · " + r.note.ifEmpty { r.category },
                                    style = Type.bodyStrong, color = p.text1,
                                )
                                Text("Every month on day ${r.dayOfMonth}", style = Type.caption, color = p.text2)
                            }
                            Pill("Stop", { onStop(r) }, height = 32.dp)
                        }
                    }
                }
            }
        },
        confirm = { DialogButton("Done", onClose, Tone.Accent) },
    )
}

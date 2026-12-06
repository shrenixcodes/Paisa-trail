@file:OptIn(ExperimentalMaterial3Api::class)

package com.shrenixcodes.paisatrail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

@Composable
fun History(
    expenses: List<Expense>,
    month: YearMonth,
    today: LocalDate,
    query: String,
    onQuery: (String) -> Unit,
    filter: String?,
    onFilter: (String?) -> Unit,
    startSearching: Boolean,
    onBack: () -> Unit,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    menu: @Composable () -> Unit,
) {
    val p = palette
    var searchOpen by rememberSaveable { mutableStateOf(startSearching || query.isNotEmpty()) }
    val inMonth = expenses.filter { YearMonth.from(localDay(it.createdAt)) == month }
    val shown = inMonth.filter {
        (filter == null || (filter == INCOME_FILTER && it.isIncome) || it.category == filter) &&
            (query.isBlank() || it.note.contains(query.trim(), ignoreCase = true) || it.category.contains(query.trim(), ignoreCase = true))
    }
    val days = shown.groupBy { localDay(it.createdAt) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircleButton(R.drawable.ic_sym_chevron_left, "Back", onBack)
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("History", Modifier.semantics { heading() }, style = Type.title, color = p.text1)
                    Text(month.format(monthFormat), style = Type.caption, color = p.text2)
                }
                CircleButton(
                    if (searchOpen) R.drawable.ic_sym_close else R.drawable.ic_sym_search,
                    if (searchOpen) "Close search" else "Search",
                    { if (searchOpen) onQuery(""); searchOpen = !searchOpen },
                )
                menu()
            }
        }
        item(key = "search") {
            AnimatedVisibility(
                searchOpen,
                enter = fadeIn(tween(200, easing = easeOut)) + expandVertically(tween(250, easing = easeOut)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(200, easing = easeOut)),
            ) { SearchField(query, onQuery, focus = startSearching) }
        }
        item(key = "filters") { Filters(filter, onFilter) }
        item(key = "totals") {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel(Modifier.weight(1f), padding = 16.dp) {
                    Overline("Spent")
                    Money(shown.filterNot { it.isIncome }.sumOf { it.paise }, big = Type.amountLarge)
                }
                Panel(Modifier.weight(1f), padding = 16.dp) {
                    Overline("Received")
                    Money(shown.filter { it.isIncome }.sumOf { it.paise }, big = Type.amountLarge, color = p.positive, sign = "+")
                }
            }
        }
        if (shown.isEmpty()) item(key = "none") {
            Text(
                if (inMonth.isEmpty()) "Nothing recorded in ${month.format(monthFormat)}" else "No matching entries",
                Modifier.fillMaxWidth().padding(32.dp),
                textAlign = TextAlign.Center, style = Type.body, color = p.text2,
            )
        }
        days.forEach { (day, list) ->
            item(key = "day-$day") {
                Column(Modifier.animateItem().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp).semantics(mergeDescendants = true) { heading() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(dayLabel(day, today).uppercase(), Modifier.weight(1f), style = Type.overline, color = p.text2)
                        val spent = list.filterNot { it.isIncome }.sumOf { it.paise }
                        Text(
                            if (spent > 0) formatPaise(spent) else "+" + formatPaise(list.sumOf { it.paise }),
                            style = Type.caption, color = p.text2,
                        )
                    }
                    EntryGroup(list, today, onEdit, onDelete)
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, focus: Boolean) {
    val p = palette
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focus) runCatching { requester.requestFocus() } }
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(48.dp).background(p.surface1, CircleShape).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Sym(R.drawable.ic_sym_search, tint = p.text2, size = 20.dp)
        BasicTextField(
            query, { onQuery(it.take(60)) },
            Modifier.weight(1f).focusRequester(requester),
            textStyle = Type.body.copy(color = p.text1),
            singleLine = true,
            cursorBrush = SolidColor(p.accentText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search notes", style = Type.body, color = p.text3)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) Pill("Clear", { onQuery("") }, height = 36.dp)
    }
}

@Composable
private fun Filters(filter: String?, onFilter: (String?) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Pill("All", { onFilter(null) }, selected = filter == null, role = Role.Tab)
        FilterPill("Income", "Income", filter == INCOME_FILTER) { onFilter(if (filter == INCOME_FILTER) null else INCOME_FILTER) }
        expenseCategories.forEach { name ->
            FilterPill(name, name, filter == name) { onFilter(if (filter == name) null else name) }
        }
    }
}

/** Pill with the category's own icon colour while unselected. */
@Composable
private fun FilterPill(label: String, category: String, selected: Boolean, onClick: () -> Unit) {
    val p = palette
    val look = categoryLook(category)
    Row(
        Modifier.height(36.dp).tap(CircleShape, role = Role.Tab, onClick = onClick)
            .background(if (selected) p.accent else p.surface1)
            .semantics { this.selected = selected }
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (look.icon != null) Sym(look.icon, tint = if (selected) p.onAccent else look.color, size = 18.dp)
        else Text(look.emoji, style = Type.chip)
        Text(label, style = Type.chip, color = if (selected) p.onAccent else p.text1, maxLines = 1)
    }
}

/** One entry: tile, note, "Food · 5:10 pm", amount. Swipe left to delete. */
@Composable
fun ExpenseRow(e: Expense, today: LocalDate, withDay: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val p = palette
    // Deliberately not saveable: an undone entry must come back un-swiped.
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
    val day = localDay(e.createdAt)
    val time = java.time.Instant.ofEpochMilli(e.createdAt).atZone(java.time.ZoneId.systemDefault())
        .format(timeFormat).lowercase()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        modifier = Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("Delete") { delete(); true })
        },
        backgroundContent = {
            Box(
                // Only while swiping: otherwise its edge shows around the card's rounded corners.
                Modifier.fillMaxSize()
                    .background(if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) p.negative else androidx.compose.ui.graphics.Color.Transparent)
                    .padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Sym(R.drawable.ic_sym_delete, tint = androidx.compose.ui.graphics.Color.White) }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().background(p.surface1).clickable(onClickLabel = "Edit", onClick = onEdit)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CategoryTile(e.category)
            Column(Modifier.weight(1f)) {
                Text(e.note.ifEmpty { e.category }, style = Type.bodyStrong, color = p.text1, maxLines = 1)
                Text(
                    e.category + " · " + if (withDay) dayLabel(day, today) else time,
                    style = Type.caption, color = p.text2, maxLines = 1,
                )
            }
            Money(e.paise, color = if (e.isIncome) p.positive else p.text1, sign = if (e.isIncome) "+" else "")
        }
    }
}

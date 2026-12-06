package com.shrenixcodes.paisatrail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val shortMonth = DateTimeFormatter.ofPattern("MMM")
private val longMonth = DateTimeFormatter.ofPattern("MMMM")

@Composable
fun Overview(
    expenses: List<Expense>,
    month: YearMonth,
    today: LocalDate,
    budget: Long,
    onMonth: (YearMonth) -> Unit,
    onBudget: () -> Unit,
    onHistory: (search: Boolean, category: String?) -> Unit,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    intro: Animatable<Float, *>,
    list: LazyListState,
    menu: @Composable () -> Unit,
) {
    val p = palette
    val current = YearMonth.from(today)
    val inMonth = expenses.filter { YearMonth.from(localDay(it.createdAt)) == month }
    val spending = inMonth.filterNot { it.isIncome }
    val total = spending.sumOf { it.paise }
    val received = inMonth.filter { it.isIncome }.sumOf { it.paise }
    val spentByMonth = expenses.filterNot { it.isIncome }
        .groupBy { YearMonth.from(localDay(it.createdAt)) }
        .mapValues { (_, l) -> l.sumOf { it.paise } }
    val sixMonths = (5L downTo 0L).map { month.minusMonths(it) }.map { it to (spentByMonth[it] ?: 0L) }
    val card = Modifier.padding(horizontal = 16.dp)

    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 8.dp).stagger(intro, 0),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MonthPicker(month, current, onMonth)
                Spacer(Modifier.weight(1f))
                CircleButton(R.drawable.ic_sym_search, "Search", { onHistory(true, null) })
                menu()
            }
        }
        item(key = "hero") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).stagger(intro, 1), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Overline(if (month == current) "Spent this month" else "Spent in ${month.format(longMonth)}")
                Hero(total)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    changeLabel(total, spentByMonth[month.minusMonths(1)] ?: 0)?.let { label ->
                        val up = label.startsWith("↑")
                        val tone = when { label == "Same" -> p.text2; up -> p.negative; else -> p.positive }
                        val vs = month.minusMonths(1).format(shortMonth)
                        StatChip(
                            if (label == "Same") "Same as $vs" else "${label.drop(2)} vs $vs",
                            tone,
                            if (label == "Same") null else if (up) R.drawable.ic_sym_trending_up else R.drawable.ic_sym_trending_down,
                        )
                    }
                    if (received > 0) StatChip("+${formatPaise(received).removeSuffix(".00")} received", p.positive)
                }
            }
        }
        if (expenses.isEmpty()) {
            item(key = "empty") { EmptyState(card.stagger(intro, 2)) }
            return@LazyColumn
        }
        item(key = "budget") { BudgetCard(total, budget, month, today, onBudget, card.stagger(intro, 2)) }
        if (total > 0) {
            item(key = "daily") { DailyCard(month, today, spending, card.stagger(intro, 3)) }
            item(key = "categories") { CategoriesCard(spending, total, { onHistory(false, it) }, card.stagger(intro, 4)) }
        }
        if (sixMonths.count { it.second > 0 } >= 2) {
            item(key = "months") { MonthsCard(sixMonths, month, current, onMonth, card.stagger(intro, 5)) }
        }
        if (inMonth.isEmpty()) item(key = "nothing") {
            Text(
                "Nothing recorded in ${month.format(monthFormat)}",
                Modifier.fillMaxWidth().padding(32.dp),
                textAlign = TextAlign.Center, style = Type.body, color = p.text2,
            )
        } else {
            item(key = "recent-title") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp).stagger(intro, 6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Overline("Recent", Modifier.weight(1f))
                    Text(
                        "See all",
                        Modifier.tap(CircleShape, label = "See all entries") { onHistory(false, null) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = Type.chip, color = p.accentText,
                    )
                }
            }
            item(key = "recent") {
                EntryGroup(inMonth.take(5), today, onEdit, onDelete, card.stagger(intro, 6), withDay = true)
            }
        }
    }
}

/** "December ▾": lists this month and the 11 before it. */
@Composable
private fun MonthPicker(month: YearMonth, current: YearMonth, onMonth: (YearMonth) -> Unit) {
    val p = palette
    var open by remember { mutableStateOf(false) }
    val label = if (month.year == current.year) month.format(longMonth) else month.format(monthFormat)
    Box {
        Row(
            Modifier.height(40.dp).tap(CircleShape, label = "Choose month") { open = true }.background(p.surface1)
                .semantics(mergeDescendants = true) { contentDescription = "Month: ${month.format(monthFormat)}" }
                .padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AnimatedContent(
                label,
                transitionSpec = { fadeIn(tween(200, easing = easeOut)) togetherWith fadeOut(tween(120)) },
                label = "month",
            ) { Text(it, style = Type.bodyStrong, color = p.text1) }
            Sym(R.drawable.ic_sym_keyboard_arrow_down, tint = p.text2, size = 20.dp)
        }
        DropdownMenu(open, { open = false }, shape = RoundedCornerShape(20.dp), containerColor = p.surface2) {
            val months = (0L..11L).map { current.minusMonths(it) }.let { if (month in it) it else it + month }
            months.forEach { m ->
                DropdownMenuItem(
                    text = { Text(if (m.year == current.year) m.format(longMonth) else m.format(monthFormat), style = Type.bodyStrong) },
                    trailingIcon = if (m == month) ({ Sym(R.drawable.ic_sym_check, tint = p.accentText, size = 20.dp) }) else null,
                    onClick = { open = false; onMonth(m) },
                    colors = MenuDefaults.itemColors(textColor = p.text1),
                )
            }
        }
    }
}

/** The big number; rolls up or down when it changes. */
@Composable
private fun Hero(paise: Long) {
    val reduce = LocalReduceMotion.current
    AnimatedContent(
        paise,
        transitionSpec = {
            if (reduce) return@AnimatedContent fadeIn(tween(150)) togetherWith fadeOut(tween(150))
            val dir = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(250, easing = easeOut)) { it / 4 * dir } + fadeIn(tween(250, easing = easeOut)))
                .togetherWith(slideOutVertically(tween(180, easing = easeOut)) { -it / 4 * dir } + fadeOut(tween(120)))
        },
        label = "hero",
    ) { Money(it, Modifier.semantics { contentDescription = formatPaise(it) }, big = Type.hero, small = Type.heroUnit) }
}

@Composable
private fun StatChip(text: String, tone: Color, icon: Int? = null) {
    Row(
        Modifier.height(32.dp).background(tone.copy(alpha = 0.14f), CircleShape).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Sym(it, tint = tone, size = 16.dp) }
        Text(text, style = Type.chip, color = tone)
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    val p = palette
    Panel(modifier, padding = 28.dp) {
        Box(Modifier.size(56.dp).background(p.accent, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            Sym(R.drawable.ic_sym_add, tint = p.onAccent, size = 28.dp)
        }
        Text("Your trail starts here", style = Type.title, color = p.text1)
        Text(
            "Tap + to add your first expense. Everything stays on this phone.",
            style = Type.body, color = p.text2,
        )
    }
}

@Composable
private fun BudgetCard(spent: Long, budget: Long, month: YearMonth, today: LocalDate, onBudget: () -> Unit, modifier: Modifier) {
    val p = palette
    val isCurrent = month == YearMonth.from(today)
    if (budget <= 0) {
        // No budget yet: a quiet prompt, plus the month-end estimate it would be compared with.
        Panel(modifier) {
            Text("Monthly budget", style = Type.bodyStrong, color = p.text1)
            if (isCurrent) projectMonth(spent, today.dayOfMonth, month.lengthOfMonth())?.let {
                Text("On pace for ${formatPaise(it)} by month end", style = Type.caption, color = p.text2)
            }
            Pill("Set a monthly budget", onBudget, icon = R.drawable.ic_sym_add)
        }
        return
    }
    val over = spent > budget
    val fraction by animateFloatAsState((spent.toFloat() / budget).coerceIn(0f, 1f), tween(400, easing = easeOut), label = "budget")
    val barColor = if (over) p.negative else p.accent
    Panel(modifier.tap(RoundedCornerShape(24.dp), label = "Edit budget", onClick = onBudget)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Monthly budget", Modifier.weight(1f), style = Type.bodyStrong, color = p.text1)
            Text(formatPaise(budget).removeSuffix(".00"), style = Type.amount, color = p.text2)
        }
        val pace = if (isCurrent) today.dayOfMonth.toFloat() / month.lengthOfMonth() else null
        Canvas(Modifier.fillMaxWidth().height(14.dp).clearAndSetSemantics {}) {
            val track = 10.dp.toPx()
            val top = (size.height - track) / 2
            val r = CornerRadius(track / 2)
            drawRoundRect(p.chartLo, Offset(0f, top), Size(size.width, track), r)
            if (fraction > 0f) drawRoundRect(barColor, Offset(0f, top), Size(maxOf(size.width * fraction, track), track), r)
            // Where spending "should" be today if it were spread evenly.
            pace?.let { drawRect(p.text1, Offset(size.width * it - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (over) "${formatPaise(spent - budget)} over budget" else "${formatPaise(budget - spent)} left",
                Modifier.weight(1f), style = Type.bodyStrong, color = if (over) p.negative else p.text1,
            )
            if (isCurrent) {
                val left = month.lengthOfMonth() - today.dayOfMonth
                Text(
                    when (left) { 0 -> "Last day"; 1 -> "1 day to go"; else -> "$left days to go" },
                    style = Type.caption, color = p.text2,
                )
            }
        }
        if (isCurrent && !over) projectMonth(spent, today.dayOfMonth, month.lengthOfMonth())?.takeIf { it > budget }?.let { projected ->
            val ratio = projected.toDouble() / budget
            Row(
                Modifier.fillMaxWidth().background(p.warning.copy(alpha = 0.14f), RoundedCornerShape(12.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Sym(R.drawable.ic_sym_warning, tint = p.warning, size = 18.dp)
                Text(
                    "On pace for ${formatPaise(projected)} — " +
                        if (ratio >= 1.95) "about ${ratio.roundToInt()}× your budget" else "${((ratio - 1) * 100).roundToInt()}% over budget",
                    style = Type.caption, color = p.warning,
                )
            }
        }
    }
}

@Composable
private fun DailyCard(month: YearMonth, today: LocalDate, spending: List<Expense>, modifier: Modifier) {
    val p = palette
    val days = month.lengthOfMonth()
    val perDay = LongArray(days)
    spending.forEach { perDay[localDay(it.createdAt).dayOfMonth - 1] += it.paise }
    val peak = perDay.indices.maxBy { perDay[it] }
    val max = perDay[peak].coerceAtLeast(1)
    val todayIndex = if (YearMonth.from(today) == month) today.dayOfMonth - 1 else -1
    // Bars grow in when a month is opened; read only in the draw phase, so no recomposition per frame.
    val grow = remember(month) { Animatable(0f) }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(month) { if (reduce) grow.snapTo(1f) else grow.animateTo(1f, tween(450, easing = easeOut)) }
    val description = "Daily spending chart. Highest: ${formatPaise(perDay[peak])} on " +
        month.atDay(peak + 1).format(DateTimeFormatter.ofPattern("d MMM"))
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Daily spend", Modifier.weight(1f), style = Type.bodyStrong, color = p.text1)
            Text("${month.format(shortMonth)} 1 – $days", style = Type.caption, color = p.text2)
        }
        Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = description }) {
            val slot = size.width / days
            val w = 6.dp.toPx().coerceAtMost(slot * 0.8f)
            val dot = 3.dp.toPx()
            perDay.forEachIndexed { i, paise ->
                val x = i * slot + (slot - w) / 2
                if (paise == 0L) {
                    drawRoundRect(p.chartLo, Offset(i * slot + (slot - dot) / 2, size.height - dot), Size(dot, dot), CornerRadius(dot / 2))
                } else {
                    val h = maxOf(size.height * paise / max, w) * grow.value
                    drawRoundRect(
                        if (i == todayIndex) p.chartHi else p.text3,
                        Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(1, 8, 15, 22, days).forEach { Text("$it", style = Type.caption, color = p.text3) }
        }
    }
}

@Composable
private fun CategoriesCard(spending: List<Expense>, total: Long, onCategory: (String) -> Unit, modifier: Modifier) {
    val p = palette
    val byCategory = spending.groupBy { it.category }
        .mapValues { (_, l) -> l.sumOf { it.paise } }
        .entries.sortedByDescending { it.value }
    val colors = byCategory.map { categoryLook(it.key).color }
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Where it went", Modifier.weight(1f), style = Type.bodyStrong, color = p.text1)
            Text(if (byCategory.size == 1) "1 category" else "${byCategory.size} categories", style = Type.caption, color = p.text2)
        }
        // One bar split by category, each piece rounded, small gaps between.
        Canvas(Modifier.fillMaxWidth().height(10.dp).clearAndSetSemantics {}) {
            val gap = 4.dp.toPx()
            val usable = size.width - gap * (byCategory.size - 1)
            var x = 0f
            byCategory.forEachIndexed { i, (_, paise) ->
                val w = maxOf(usable * paise / total, size.height)
                drawRoundRect(colors[i], Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2))
                x += w + gap
            }
        }
        Column {
            byCategory.forEach { (name, paise) ->
                key(name) {
                    val pct = (paise * 100 / total).toInt()
                    Row(
                        Modifier.fillMaxWidth().tap(RoundedCornerShape(14.dp), label = "Show $name entries") { onCategory(name) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CategoryTile(name, size = 36.dp)
                        Text(name, Modifier.weight(1f), style = Type.bodyStrong, color = p.text1, maxLines = 1)
                        Text("$pct%", style = Type.caption, color = p.text2)
                        Money(paise)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthsCard(
    history: List<Pair<YearMonth, Long>>,
    selected: YearMonth,
    current: YearMonth,
    onMonth: (YearMonth) -> Unit,
    modifier: Modifier,
) {
    val p = palette
    val max = history.maxOf { it.second }.coerceAtLeast(1)
    Panel(modifier) {
        Text("Last 6 months", style = Type.bodyStrong, color = p.text1)
        Row(
            Modifier.fillMaxWidth().height(112.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            history.forEachIndexed { i, (m, paise) ->
                key(i) {
                    val fraction by animateFloatAsState(paise.toFloat() / max, tween(400, easing = easeOut), label = "month-bar")
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .tap(RoundedCornerShape(12.dp), enabled = m <= current, label = "Show ${m.format(monthFormat)}") { onMonth(m) }
                            .semantics(mergeDescendants = true) { contentDescription = "${m.format(monthFormat)}: ${formatPaise(paise)}" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier.fillMaxWidth(0.7f)
                                    .fillMaxHeight(if (paise > 0) fraction.coerceAtLeast(0.04f) else 0.02f)
                                    .background(if (m == selected) p.chartHi else p.chartLo, RoundedCornerShape(8.dp)),
                            )
                        }
                        Text(m.format(shortMonth), style = Type.caption, color = if (m == selected) p.text1 else p.text3)
                    }
                }
            }
        }
    }
}

/** Entries in one rounded card, hairlines between them. */
@Composable
fun EntryGroup(
    entries: List<Expense>,
    today: LocalDate,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    withDay: Boolean = false,
) {
    val p = palette
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.surface1).padding(vertical = 4.dp)) {
        entries.forEachIndexed { i, e ->
            key(e.id) {
                if (i > 0) HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = p.hairline)
                ExpenseRow(e, today, withDay, onEdit = { onEdit(e) }, onDelete = { onDelete(e) })
            }
        }
    }
}

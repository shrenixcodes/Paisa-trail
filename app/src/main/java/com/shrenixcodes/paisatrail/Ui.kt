package com.shrenixcodes.paisatrail

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A Material Symbols Rounded icon from res/drawable. */
@Composable
fun Sym(@DrawableRes id: Int, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp) =
    Icon(painterResource(id), null, modifier.size(size), tint)

/** Shrinks a little while held: feedback that the tap landed. Never from 0, never on reduce-motion. */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.97f): Modifier {
    val down by source.collectIsPressedAsState()
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(
        if (down && !reduce) pressed else 1f, tween(if (down) 100 else 200, easing = easeOut), label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Clickable with ripple clipped to [shape] and a press scale. */
@Composable
fun Modifier.tap(
    shape: Shape,
    enabled: Boolean = true,
    scale: Float = 0.97f,
    label: String? = null,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return pressScale(source, scale).clip(shape)
        .clickable(interactionSource = source, indication = ripple(), enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

class CategoryLook(@DrawableRes val icon: Int?, val emoji: String, val color: Color)

@Composable
fun categoryLook(name: String): CategoryLook {
    val p = palette
    return when (name) {
        "Food" -> CategoryLook(R.drawable.ic_sym_restaurant, "", p.food)
        "Travel" -> CategoryLook(R.drawable.ic_sym_directions_bus, "", p.travel)
        "Bills" -> CategoryLook(R.drawable.ic_sym_receipt_long, "", p.bills)
        "Shopping" -> CategoryLook(R.drawable.ic_sym_shopping_bag, "", p.shopping)
        "Other" -> CategoryLook(R.drawable.ic_sym_category, "", p.other)
        "Salary" -> CategoryLook(R.drawable.ic_sym_work, "", p.positive)
        "Refund" -> CategoryLook(R.drawable.ic_sym_undo, "", p.positive)
        "Gift" -> CategoryLook(R.drawable.ic_sym_redeem, "", p.positive)
        "Income" -> CategoryLook(R.drawable.ic_sym_payments, "", p.positive)
        // The user's own categories keep their emoji; the tint is stable per name.
        else -> CategoryLook(
            null,
            customCategories.find { it.first == name }?.second ?: "🏷️",
            listOf(p.travel, p.bills, p.shopping, p.food)[Math.floorMod(name.hashCode(), 4)],
        )
    }
}

/** Category icon on a tile tinted with its colour (16%). */
@Composable
fun CategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val look = categoryLook(category)
    Box(
        modifier.size(size).background(look.color.copy(alpha = 0.16f), RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        if (look.icon != null) Sym(look.icon, tint = look.color, size = size * 0.5f)
        else Text(look.emoji, fontSize = (size.value * 0.42f).sp)
    }
}

/** The design's card: surface-1, radius 24. */
@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) =
    Column(
        modifier.fillMaxWidth().background(palette.surface1, RoundedCornerShape(24.dp)).padding(padding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )

@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = palette.text2) =
    Text(text.uppercase(), modifier.semantics { heading() }, style = Type.overline, color = color)

/** "₹1,250.50" with the ₹ and paise dimmed, as in the design's hero numbers. */
@Composable
fun Money(
    paise: Long,
    modifier: Modifier = Modifier,
    big: TextStyle = Type.amount,
    small: TextStyle = big,
    color: Color = palette.text1,
    sign: String = "",
) {
    val text = formatPaise(paise)
    val dim = palette.text2
    Text(
        buildAnnotatedString {
            withStyle(small.toSpanStyle().copy(color = if (sign.isEmpty()) dim else color)) { append(sign + "₹") }
            withStyle(SpanStyle(color = color)) { append(text.substring(1).substringBefore('.')) }
            withStyle(small.toSpanStyle().copy(color = dim)) { append("." + text.substringAfter('.')) }
        },
        modifier,
        style = big,
        maxLines = 1,
    )
}

@Composable
fun CircleButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = palette.surface1,
    tint: Color = palette.text1,
) = Box(
    modifier.size(40.dp).tap(CircleShape, enabled, onClick = onClick).background(container)
        .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
) { Sym(icon, tint = if (enabled) tint else palette.text3, size = 20.dp) }

/** Rounded chip; [selected] fills it with the accent. */
@Composable
fun Pill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    selected: Boolean = false,
    role: Role = Role.Button,
    height: Dp = 36.dp,
) {
    val p = palette
    val bg by animateColorAsState(if (selected) p.accent else p.surface2, tween(160), label = "pill")
    val fg = if (selected) p.onAccent else p.text1
    Row(
        modifier.height(height).tap(CircleShape, role = role, onClick = onClick).background(bg)
            .semantics { if (role == Role.Checkbox || role == Role.Tab) this.selected = selected }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Sym(it, tint = fg, size = 18.dp) }
        Text(text, style = Type.chip, color = fg, maxLines = 1)
    }
}

/** Full-width action; accent unless told otherwise. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = palette.accent,
    content: Color = palette.onAccent,
) {
    val p = palette
    val bg by animateColorAsState(if (enabled) container else p.surface3, tween(160), label = "button")
    Box(
        modifier.fillMaxWidth().height(56.dp).tap(RoundedCornerShape(18.dp), enabled, onClick = onClick).background(bg),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.button, color = if (enabled) content else p.text3) }
}

enum class Tone { Quiet, Accent, Danger }

@Composable
fun DialogButton(text: String, onClick: () -> Unit, tone: Tone = Tone.Quiet, enabled: Boolean = true) {
    val p = palette
    val (bg, fg) = when {
        !enabled -> p.surface3 to p.text3
        tone == Tone.Accent -> p.accent to p.onAccent
        tone == Tone.Danger -> p.negative to Color.White
        else -> p.surface3 to p.text1
    }
    Box(
        Modifier.heightIn(min = 44.dp).tap(CircleShape, enabled, onClick = onClick).background(bg).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.chip, color = fg) }
}

/** AlertDialog in the design's colours: surface-2, radius 28, pill buttons. */
@Composable
fun BoldDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: @Composable () -> Unit,
    dismiss: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) = AlertDialog(
    onDismissRequest = onDismiss,
    confirmButton = confirm,
    dismissButton = dismiss,
    title = { Text(title, style = Type.title) },
    text = text,
    shape = RoundedCornerShape(28.dp),
    containerColor = palette.surface2,
    titleContentColor = palette.text1,
    textContentColor = palette.text2,
)

/** Snackbar as the design's undo toast: surface-3 with an accent action pill. */
@Composable
fun UndoToast(data: SnackbarData) {
    val p = palette
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
            .background(p.surface3, RoundedCornerShape(18.dp)).heightIn(min = 56.dp)
            .padding(start = 18.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(data.visuals.message, Modifier.weight(1f).padding(vertical = 12.dp), style = Type.bodyStrong, color = p.text1)
        data.visuals.actionLabel?.let { Pill(it, { data.performAction() }, selected = true) }
    }
}

/** Two-way switch with a sliding indicator. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = palette
    val reduce = LocalReduceMotion.current
    BoxWithConstraints(modifier.fillMaxWidth().height(44.dp).background(p.surface2, CircleShape).padding(4.dp)) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, tween(if (reduce) 0 else 250, easing = easeOut), label = "segment")
        Box(Modifier.offset(x = x).width(w).fillMaxHeight().background(p.accent, CircleShape))
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(i == selected, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = Type.chip, color = if (i == selected) p.onAccent else p.text2) }
            }
        }
    }
}

/** 3×4 number pad: digits, '.', and '\b' for backspace. */
@Composable
fun Keypad(onKey: (Char) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val p = palette
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("123", "456", "789", ".0\b").forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier.weight(1f).height(56.dp)
                            .tap(RoundedCornerShape(18.dp), scale = 0.92f) {
                                haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                                onKey(k)
                            }
                            .then(
                                when (k) {
                                    '\b' -> Modifier.clearAndSetSemantics { contentDescription = "Backspace"; role = Role.Button }
                                    '.' -> Modifier.clearAndSetSemantics { contentDescription = "Decimal point"; role = Role.Button }
                                    else -> Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == '\b') Sym(R.drawable.ic_sym_backspace, tint = p.text1)
                        else Text(k.toString(), style = Type.keypad, color = p.text1)
                    }
                }
            }
        }
    }
}

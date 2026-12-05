package com.shrenixcodes.paisatrail

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Home-screen widget: this month's spending, budget left, and a quick Add button. */
class SpendWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val month = YearMonth.now()
        val zone = ZoneId.systemDefault()
        val spent = AppDb.get(context).expenses().spentBetween(
            month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        val budget = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getLong("budget", 0L)
        val open = Intent(context, MainActivity::class.java)
        val add = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_ADD)
        val label = month.format(DateTimeFormatter.ofPattern("MMMM"))
        provideContent {
            GlanceTheme {
                val small = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
                Column(
                    GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(GlanceTheme.colors.widgetBackground)
                        .padding(12.dp).clickable(actionStartActivity(open)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Spent in $label", style = small)
                    Text(formatPaise(spent), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                    if (budget > 0) {
                        Text(if (spent > budget) "${formatPaise(spent - budget)} over budget" else "${formatPaise(budget - spent)} left", style = small)
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    Button("+ Add", onClick = actionStartActivity(add))
                }
            }
        }
    }
}

class SpendWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SpendWidget()
}

/** Redraws any widgets after the data they show changes. Safe to call with none placed. */
suspend fun refreshWidgets(context: Context) {
    try {
        SpendWidget().updateAll(context)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e // a widget glitch must never break a save
    }
}

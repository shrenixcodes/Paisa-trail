package com.shrenixcodes.paisatrail

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as Fixed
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
                // The app's Bold palette: surface-1, text-1/2, lime accent.
                val surface = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF131614))
                val text1 = ColorProvider(day = Color(0xFF0B0E0C), night = Color(0xFFF3F6F4))
                val text2 = ColorProvider(day = Color(0xFF5B645F), night = Color(0xFF9BA5A0))
                val small = TextStyle(color = text2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Column(
                    GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(surface)
                        .padding(16.dp).clickable(actionStartActivity(open)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("SPENT IN ${label.uppercase()}", style = small)
                    Text(formatPaise(spent), style = TextStyle(color = text1, fontSize = 24.sp, fontWeight = FontWeight.Bold))
                    if (budget > 0) {
                        Text(if (spent > budget) "${formatPaise(spent - budget)} over budget" else "${formatPaise(budget - spent)} left", style = small)
                    }
                    Spacer(GlanceModifier.height(8.dp))
                    Button(
                        "+ Add",
                        onClick = actionStartActivity(add),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = Fixed(Color(0xFFD4FF3A)),
                            contentColor = Fixed(Color(0xFF0A0C0B)),
                        ),
                    )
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

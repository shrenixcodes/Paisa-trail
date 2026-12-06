package com.shrenixcodes.paisatrail

import android.graphics.Bitmap
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Seeds demo data and saves screenshots that CI copies into docs/screenshots for the README. */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ctx = instrumentation.targetContext

    private fun at(day: LocalDate, hour: Int) = day.atTime(hour, 15).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun captureReadmeScreens() {
        val today = LocalDate.now()
        runBlocking {
            val db = AppDb.get(ctx)
            db.clearAllTables()
            val dao = db.expenses()
            listOf(
                Expense(paise = 45_000_00, category = "Salary", note = "December salary", createdAt = at(YearMonth.now().atDay(1), 9), isIncome = true),
                Expense(paise = 640_00, category = "Food", note = "Biryani with friends", createdAt = at(today.minusDays(2), 20)),
                Expense(paise = 2_380_50, category = "Shopping", note = "Groceries", createdAt = at(today.minusDays(1), 18)),
                Expense(paise = 1_450_00, category = "Bills", note = "Electricity bill", createdAt = at(today.minusDays(1), 11)),
                Expense(paise = 500_00, category = "Travel", note = "Metro card recharge", createdAt = at(today, 9)),
                Expense(paise = 40_00, category = "Food", note = "Chai at the corner stall", createdAt = at(today, 17)),
            ).filter { YearMonth.from(Instant(it.createdAt)) == YearMonth.now() }.forEach { dao.save(it) }
        }
        ctx.getSharedPreferences("settings", 0).edit().putLong("budget", 15_000_00).commit()

        ActivityScenario.launch(MainActivity::class.java).use {
            rule.waitUntil(10_000) { rule.onAllNodesWithText("received", substring = true).fetchSemanticsNodes().isNotEmpty() }
            Thread.sleep(1_500) // let the entrance and chart animations settle
            shot("home")
            // History, through the overview's "See all".
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(6)
            rule.onNodeWithText("See all").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithText("History").fetchSemanticsNodes().isNotEmpty() }
            Thread.sleep(1_000)
            shot("list")
            rule.onNodeWithContentDescription("Add expense").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithText("New expense").fetchSemanticsNodes().isNotEmpty() }
            "250".forEach { rule.onNodeWithText(it.toString()).performClick() }
            Thread.sleep(1_500)
            shot("add")
        }
    }

    private fun Instant(millis: Long) = java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun shot(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(ctx.getExternalFilesDir(null), "screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

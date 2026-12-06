package com.shrenixcodes.paisatrail

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeaturesTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun clear() = runBlocking {
        AppDb.get(ctx).clearAllTables()
        ctx.getSharedPreferences("settings", 0).edit().clear().commit()
        customCategories.clear()
    }

    private fun waitFor(text: String, substring: Boolean = false) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty() }

    private fun waitGone(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

    @Test fun customCategoryWithMonthlyRepeat() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Your trail starts here")
            rule.onNodeWithContentDescription("Add expense").performClick()
            waitFor("New expense")
            "999".forEach { rule.onNodeWithText(it.toString()).performClick() }

            rule.onNodeWithText("New").performScrollTo().performClick()
            waitFor("New category")
            rule.onNodeWithText("Name").performTextInput("Gym")
            rule.onNodeWithText("Add").performClick()
            waitGone("New category")
            rule.onNodeWithText("Gym").assertIsSelected()

            rule.onNodeWithContentDescription("Repeat every month", substring = true).performScrollTo().performClick()
            rule.onNodeWithText("Save expense").performScrollTo().performClick()
            waitGone("New expense")
            waitFor("Gym")

            rule.onNodeWithContentDescription("More options").performClick()
            rule.onNodeWithText("Repeating entries").performClick()
            waitFor("Every month on day", substring = true)
            rule.onNodeWithText("Stop").performClick()
            waitFor("Nothing repeats yet", substring = true)
        }
    }
}

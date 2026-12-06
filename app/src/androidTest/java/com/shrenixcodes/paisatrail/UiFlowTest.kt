package com.shrenixcodes.paisatrail

import android.content.Intent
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
class UiFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun clear() = runBlocking {
        AppDb.get(ctx).clearAllTables()
        ctx.getSharedPreferences("settings", 0).edit().clear().commit()
        Unit
    }

    private fun waitFor(text: String) = rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun waitForDescription(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty() }
    private fun waitGone(text: String) = try {
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    } catch (e: Throwable) {
        // Dump what is on screen so a CI failure says why.
        throw AssertionError("\"$text\" still shown. Screen:\n" + rule.onAllNodes(isRoot()).printToString(maxDepth = 30), e)
    }

    @Test fun addEditDeleteAndUndo() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Your trail starts here")
            rule.onNodeWithContentDescription("Add expense").performClick()
            waitFor("New expense")
            "250".forEach { rule.onNodeWithText(it.toString()).performClick() }
            rule.onNodeWithContentDescription("Amount, ₹250").assertExists()
            rule.onNodeWithContentDescription("Note").performTextInput("Chai test")
            rule.onNodeWithText("Save expense").performScrollTo().performClick()
            waitGone("New expense")
            waitFor("Chai test")
            // Accessibility: the month switch is labelled for TalkBack.
            rule.onNodeWithContentDescription("Month:", substring = true).assertHasClickAction()

            rule.onNodeWithText("Chai test").performClick()
            waitFor("Edit expense")
            rule.onNodeWithContentDescription("Delete expense").performClick()
            waitGone("Chai test")
            waitFor("Undo")
            rule.onNodeWithText("Undo").performClick()
            waitFor("Chai test")
        }
    }

    @Test fun sharedPaymentSmsOpensPrefilledExpense() {
        share("Rs.480.00 debited from A/c XX1234 to VPA cafe@upi").use {
            waitFor("New expense")
            waitForDescription("Amount, ₹480")
        }
    }

    @Test fun sharedCreditSmsOpensAsIncome() {
        share("Rs 500.00 credited to your A/c XX1234 by VPA friend@upi").use {
            waitFor("New income")
            waitForDescription("Amount, ₹500")
        }
    }

    private fun share(text: String) = ActivityScenario.launch<MainActivity>(
        Intent(ctx, MainActivity::class.java)
            .setAction(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text),
    )
}

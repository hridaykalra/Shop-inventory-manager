package com.dukandost.catalogue

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogueGesturesTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun removeFromCardRequiresConfirmation() {
        val name = "Gesture item"
        fun waitFor(label: String) {
            ui.waitUntil(15_000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        }
        waitFor("Settings")
        ui.onNodeWithText("Settings").performClick()
        ui.onNode(isToggleable()).performClick()
        ui.onNodeWithText("Catalogue").performClick()
        ui.onNodeWithText("+ Add").performClick()
        ui.onNode(hasSetTextAction() and hasText("Category name")).performTextInput("Gesture shelf")
        ui.onNodeWithText("Create").performClick()
        waitFor("Gesture shelf")
        ui.onNodeWithText("Gesture shelf").performClick()
        ui.onNodeWithText("Add product", useUnmergedTree = true).performClick()
        ui.onNode(hasSetTextAction() and hasText("Product name")).performTextInput(name)
        ui.onNode(hasSetTextAction() and hasText("Price (₹)")).performTextInput("12.50")
        ui.onNodeWithText("Save").performClick()
        waitFor(name)
        ui.onNodeWithText(name).performTouchInput { longClick() }
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithText(name).performTouchInput { longClick() }
        ui.onNodeWithText("Remove").performClick()
        waitFor("Nothing on this shelf yet")
        ui.onNodeWithText(name).assertDoesNotExist()
    }
}

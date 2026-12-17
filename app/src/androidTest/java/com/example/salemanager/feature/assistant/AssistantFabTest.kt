package com.example.salemanager.feature.assistant

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AssistantFabTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun shownAndClickableWhenVisible() {
        var clicks = 0
        rule.setContent { AssistantFab(visible = true, onClick = { clicks++ }) }
        rule.onNodeWithTag("assistant_fab").assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun notDrawnWhenHidden() {
        rule.setContent { AssistantFab(visible = false, onClick = {}) }
        rule.onNodeWithTag("assistant_fab").assertDoesNotExist()
    }
}

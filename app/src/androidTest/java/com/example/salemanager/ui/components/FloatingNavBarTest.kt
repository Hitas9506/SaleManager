package com.example.salemanager.ui.components

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FloatingNavBarTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun addSheetHiddenByDefault_opensOnAddClick_navigatesAndClosesOnTileClick() {
        var navigatedRoute: String? = null
        rule.setContent {
            var expanded by remember { mutableStateOf(false) }
            FloatingPillNavBar(
                currentRoute = "dashboard",
                onSelectRoute = { navigatedRoute = it },
                onAssistantClick = {},
                expanded = expanded,
                onExpandedChange = { expanded = it },
            )
        }

        rule.onNodeWithTag("add_sheet").assertDoesNotExist()

        rule.onNodeWithTag("nav_add_button").performClick()
        rule.onNodeWithTag("add_sheet").assertIsDisplayed()

        rule.onNodeWithText("Nhập hàng").performClick()
        assertEquals("purchase", navigatedRoute)
        rule.onNodeWithTag("add_sheet").assertDoesNotExist()
    }

    @Test
    fun centerCameraButton_invokesCameraCallback() {
        var cameraClicked = false
        rule.setContent {
            FloatingPillNavBar(
                currentRoute = "dashboard",
                onSelectRoute = {},
                onAssistantClick = {},
                onCameraClick = { cameraClicked = true },
            )
        }

        rule.onNodeWithTag("nav_camera_button").assertIsDisplayed().performClick()
        assertEquals(true, cameraClicked)
    }

    @Test
    fun backPressClosesAddSheet() {
        var dispatcher: OnBackPressedDispatcher? = null
        rule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            var expanded by remember { mutableStateOf(true) }
            BackHandler(enabled = expanded) { expanded = false }
            FloatingPillNavBar(
                currentRoute = "dashboard",
                onSelectRoute = {},
                onAssistantClick = {},
                expanded = expanded,
                onExpandedChange = { expanded = it },
            )
        }

        rule.onNodeWithTag("add_sheet").assertIsDisplayed()
        rule.runOnUiThread { dispatcher?.onBackPressed() }
        rule.waitForIdle()
        rule.onNodeWithTag("add_sheet").assertDoesNotExist()
    }
}

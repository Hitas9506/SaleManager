package com.example.hitasshop.feature.catalog

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.model.PriceTier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductQuickAddTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun quickAddSheetCreatesThreeTierProductFromThreeFields() {
        val store = InMemoryStore()
        val vm = ProductEditViewModel(store, null)
        var savedId: String? = null

        rule.setContent {
            ProductQuickAddForm(
                viewModel = vm,
                onSaved = { savedId = it },
                onCancel = {},
            )
        }

        rule.onNodeWithTag("quick_add_name").performTextInput("Dây thử")
        rule.onNodeWithText("Cuộn + mét").performClick()
        rule.onNodeWithTag("quick_add_price").performTextInput("25000")
        rule.onNodeWithTag("quick_add_save").performClick()
        rule.waitForIdle()

        val saved = runBlocking { store.observeAll().first().single() }
        assertEquals(saved.id, savedId)
        assertEquals("Dây thử", saved.name)
        assertEquals(25_000L, PriceResolver.price(saved, "m", PriceTier.RETAIL))
        assertEquals(25_000L, PriceResolver.price(saved, "m", PriceTier.CONTRACTOR))
        assertEquals(25_000L, PriceResolver.price(saved, "m", PriceTier.WALK_IN))
    }
}

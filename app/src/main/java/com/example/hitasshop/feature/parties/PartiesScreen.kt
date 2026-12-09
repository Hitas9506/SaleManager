package com.example.hitasshop.feature.parties

import androidx.compose.runtime.Composable
import com.example.hitasshop.domain.model.PartyType

@Composable
fun PartiesScreen(
    onSelectParty: (PartyType, String) -> Unit,
    onBack: () -> Unit = {},
    onOpenPriceImport: (() -> Unit)? = null,
) {
    DebtsScreen(
        onSelectParty = onSelectParty,
        onOpenPriceImport = onOpenPriceImport,
    )
}

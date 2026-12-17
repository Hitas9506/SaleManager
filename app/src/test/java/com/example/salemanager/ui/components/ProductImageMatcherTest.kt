package com.example.salemanager.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductImageMatcherTest {
    private val index = ProductImageMatcher.buildAssetIndex(
        listOf(
            "bang_keo_dien.webp",
            "bo_voi_xit_ve_sinh.jpg",
            "cu_sen_lanh.jpg",
            "cu_sen_nong_lanh.jpg",
            "ruot_ga_16.jpg",
            "ruot_ga_20.webp",
            "voi_lavabo.jpg",
            "voi_rua_bat.jpg",
            "ignore_me.txt",
        ),
    )

    @Test
    fun `matches exact product id and diacritic product name`() {
        assertEquals(
            "bang_keo_dien.webp",
            ProductImageMatcher.matchAsset("bang-keo-dien", "Băng keo điện", emptyList(), index),
        )
        assertEquals(
            "bo_voi_xit_ve_sinh.jpg",
            ProductImageMatcher.matchAsset("custom_1", "Bộ vòi xịt vệ sinh", emptyList(), index),
        )
        assertEquals(
            "cu_sen_nong_lanh.jpg",
            ProductImageMatcher.matchAsset("custom_2", "Củ sen nóng lạnh", emptyList(), index),
        )
    }

    @Test
    fun `matches alias and token containment while respecting numeric size`() {
        assertEquals(
            "ruot_ga_20.webp",
            ProductImageMatcher.matchAsset("p_rg", "Ống luồn", listOf("ruột gà 20"), index),
        )
        assertEquals(
            "ruot_ga_20.webp",
            ProductImageMatcher.matchAsset("p_rg2", "Ruột gà 20 Tiến Phát", emptyList(), index),
        )
        assertEquals(
            "ruot_ga_16.jpg",
            ProductImageMatcher.matchAsset("p_rg16", "Ruột gà 16", emptyList(), index),
        )
        assertNull(
            ProductImageMatcher.matchAsset("p_other", "Ổ cắm điện", emptyList(), index),
        )
    }
}

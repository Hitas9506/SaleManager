package com.example.salemanager.domain.assistant

import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductMatcherTest {
    private val wire = Fixtures.wire().copy(category = "Đồ điện")
    private val net = wire.copy(id = "p3", name = "Dây mạng Cat6", category = "Mạng")
    private val sw = wire.copy(
        id = "p2",
        name = "Công tắc đôi",
        category = "Công tắc",
        supplierCodes = mapOf("s1" to "CT-02"),
        specs = mapOf("Màu" to "Trắng"),
    )

    private fun ids(q: String, limit: Int = 5) =
        ProductMatcher.search(q, listOf(net, sw, wire), limit).map { it.id }

    @Test
    fun `matches without diacritics`() {
        assertEquals("p1", ids("day dien 2.5").first())
    }

    @Test
    fun `hang khop nhieu tu hon xep truoc`() {
        assertEquals(listOf("p1", "p3"), ids("dây điện"))
    }

    @Test
    fun `matches supplier code and specs`() {
        assertEquals(listOf("p2"), ids("ct-02"))
        assertEquals(listOf("p2"), ids("trắng"))
    }

    @Test
    fun `blank query returns nothing and limit applies`() {
        assertTrue(ids("   ").isEmpty())
        assertEquals(1, ids("dây", limit = 1).size)
    }

    @Test
    fun `normalize keeps diacritics and collapses spaces`() {
        assertEquals("dây điện 2.5", NameNormalizer.normalize("  DÂY   điện 2.5 "))
    }

    @Test
    fun `rank gives 1 for exact name or exact alias`() {
        val aliased = wire.copy(aliases = listOf("dd 2.5"))
        assertEquals(1.0, ProductMatcher.rank("Dây điện 2.5", listOf(aliased)).single().score, 1e-9)
        assertEquals(1.0, ProductMatcher.rank("dd 2.5", listOf(aliased)).single().score, 1e-9)
    }

    @Test
    fun `rank orders by jaccard`() {
        val aliased = wire.copy(aliases = listOf("dd 2.5"))
        val double = wire.copy(id = "p2", name = "Dây điện 2.5 đôi", aliases = emptyList())
        val r = ProductMatcher.rank("day dien", listOf(double, aliased))
        assertEquals(listOf("p1", "p2"), r.map { it.product.id })
        assertEquals(2.0 / 3, r[0].score, 1e-9)
        assertEquals(0.5, r[1].score, 1e-9)
    }

    @Test
    fun `search also looks in aliases`() {
        val aliased = wire.copy(aliases = listOf("dd 2.5"))
        val other = wire.copy(id = "x", name = "Ổ cắm", category = "Khác", aliases = emptyList())
        assertEquals(listOf("p1"), ProductMatcher.search("dd", listOf(aliased, other)).map { it.id })
    }

    @Test
    fun `rank matches vietnamese abbreviations and dynamic acronyms without aliases`() {
        val noAliasWire = wire.copy(id = "p1", name = "Dây điện 2.5", aliases = emptyList())
        val tape = wire.copy(id = "p4", name = "Băng keo điện", aliases = emptyList())
        val panel = wire.copy(id = "p5", name = "Tủ điện đôi", aliases = emptyList())
        val list = listOf(noAliasWire, tape, panel)

        val ddMatch = ProductMatcher.rank("dd 2.5", list).first()
        assertEquals("p1", ddMatch.product.id)
        assertTrue(ddMatch.score >= 0.85)

        val bkMatch = ProductMatcher.rank("bk điện", list).first()
        assertEquals("p4", bkMatch.product.id)
        assertTrue(bkMatch.score >= 0.8)

        val acroMatch = ProductMatcher.rank("tdd", list).first()
        assertEquals("p5", acroMatch.product.id)
        assertTrue(acroMatch.score >= 0.8)
    }

    @Test
    fun `numeric spec conflict penalizes mismatched sizes`() {
        val wire25 = wire.copy(id = "p1", name = "Dây điện 2.5", aliases = emptyList())
        val ranked = ProductMatcher.rank("dd 1.5", listOf(wire25))
        assertTrue(ranked.isEmpty() || ranked.first().score < 0.5)
    }

    @Test
    fun `matches product with extra supplier words like bang keo dien nano`() {
        val tape = wire.copy(id = "p_tape", name = "Băng keo điện", aliases = emptyList())
        val match = ProductMatcher.rank("băng keo điện nano", listOf(tape)).single()
        assertEquals("p_tape", match.product.id)
        assertTrue("Expected score >= 0.80 but was ${match.score}", match.score >= 0.80)

        val abbr = ProductMatcher.rank("bkd", listOf(tape)).single()
        assertEquals("p_tape", abbr.product.id)
        assertTrue("Expected score >= 0.80 but was ${abbr.score}", abbr.score >= 0.80)
    }

    @Test
    fun `exact match ranks 1_0 above shorter subset match`() {
        val tape = wire.copy(id = "p_tape", name = "Băng keo điện", aliases = emptyList())
        val tape3m = wire.copy(id = "p_3m", name = "Băng keo điện 3M", aliases = emptyList())
        val ranked = ProductMatcher.rank("Băng keo điện 3M", listOf(tape, tape3m))
        assertEquals("p_3m", ranked.first().product.id)
        assertEquals(1.0, ranked.first().score, 1e-9)
    }
}

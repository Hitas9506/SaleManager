# Giai đoạn 4: Luồng thao tác nhanh (UX) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Người bán thêm một dòng hàng vào giỏ trong **1-2 chạm**, lập hóa đơn 3 dòng trong **dưới 30 giây**, thêm khách giữa lúc bán trong **dưới 5 giây**. Hàng, khách, nhà cung cấp luôn hiện sẵn thành danh sách, không giấu sau nút. Form thêm mới chỉ hỏi thứ bắt buộc.

**Architecture:** Chỉ đổi lớp `feature` và `ui`, cộng vài hàm thuần mới ở `domain` (lọc hàng, đơn vị mặc định, giá theo mức, gợi ý số tiền trả nợ). **Không đổi luật tính tiền, kho, nợ của giai đoạn 1-3.** `SaleBuilder`, `PurchaseBuilder`, `Ledger`, `PriceResolver`, `Costing` giữ nguyên. Màn hình mới dựng trên `SaleViewModel`, `PurchaseViewModel`, `ProductEditViewModel`, `PartyDetailViewModel` có sẵn, thêm hàm thao tác nhanh, không viết lại.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, JUnit4, kotlinx-coroutines-test, Compose UI test.

**Spec:** Chưa có spec riêng. Nguồn là yêu cầu của người dùng ngày 2026-12-08 (bán hàng phải chạm vào ô thêm hàng rồi vuốt xuống cuối mới ghi số lượng; thêm khách và nhà cung cấp quá rối, khách chỉ cần đổi giữa 3 loại; sản phẩm, nhà cung cấp, khách phải bấm nút mới xem được) và phân tích UX trong cùng cuộc trò chuyện. Người thực thi đọc thêm plan giai đoạn 1 (`2026-12-05-store-manager.md`), trợ lý (`2026-12-06-assistant.md`), phiếu (`2026-12-06-slip-invoice.md`), giai đoạn 3 (`2026-12-06-backend-hardening.md`). Plan viết theo tài liệu, chưa đối chiếu code thật: tên nào lệch thì theo code thật và ghi vào Extension Log.

**Phụ thuộc đã phải xong:** giai đoạn 1 Task 9-12 (màn hình hiện có), Task 14 (`VndFormat`), Task 16 (`MoneyParser`), giai đoạn 2 Task 18 (`ProductMatcher`), giai đoạn 3 **Task 2** (số hóa đơn và `paymentId` ổn định, `CommitResult`) và **Task 3** (`updateDetails`, `updateProfile`). Task 39, 40 dùng `updateDetails`/`updateProfile`: nếu giai đoạn 3 chưa xong thì làm giai đoạn 3 trước, không dùng `upsert` để sửa hồ sơ.

## Global Constraints

Từ các giai đoạn trước (nguyên văn giá trị):
- Số lượng `Long` đơn vị nhỏ nhất, tiền `Long` đồng VND. Ba mức giá `RETAIL`, `CONTRACTOR`, `WALK_IN`. Không dùng `Double`/`Float` cho số lượng hay tiền.
- Bán thiếu kho thì chặn. Người bán sửa giá từng dòng, giá thấp hơn giá vốn thì cảnh báo nhưng vẫn bán. Công nợ hai chiều, trả từng phần.
- Không thay đổi domain semantics nếu chưa có test. Không đổi Firestore schema. `feature` chỉ phụ thuộc interface repository.
- Giao diện dùng token và component trong `ui/theme` và `ui/components/HitasComponents.kt`, không dùng `androidx.compose.material3.FilterChip` trực tiếp, không viết màu cứng.
- Bán hàng, nhập hàng, công nợ phải chạy khi mất mạng. Màn hình mới không được chặn bằng trạng thái chờ mạng.

Quyết định của plan (người dùng có thể đổi):
- **Bốn tab:** Bán, Kho, Công nợ, Tổng quan. Nhập hàng là nút trong tab Kho. Khách và nhà cung cấp nằm trong tab Công nợ. Nút Quét mã ở giữa thanh dưới bị bỏ, chức năng quét (nếu đang có) chuyển thành biểu tượng ở cuối ô tìm hàng. Plan **không** thêm hành vi quét mới.
- **Chạm hàng = thêm 1 đơn vị mặc định vào giỏ.** Đơn vị mặc định = đơn vị có `factor` nhỏ nhất mà có giá ở mức khách hiện tại, không có thì đơn vị `factor` nhỏ nhất (`DefaultUnit`, cùng luật với `SlipMatcher.resolve`).
- **Mỗi cặp (hàng, đơn vị) một dòng trong giỏ.** Chạm lại hoặc bấm `+` cộng vào dòng đó, không sinh dòng trùng. Đổi đơn vị của một dòng đặt lại số lượng về 1 đơn vị mới.
- **Hàng hết kho vẫn thêm được** vào giỏ để người bán thấy lỗi rõ ràng (giống luồng quét phiếu), nút Bán khóa.
- **Bộ lọc hàng:** Tất cả, Còn hàng, Hết hàng, Tồn âm. Chưa có "Sắp hết" vì chưa có ngưỡng tồn tối thiểu trong model (thêm ngưỡng là đổi schema, để giai đoạn sau).
- **Tạo nhanh hàng** chỉ có tên, mẫu đơn vị, giá lẻ. Giá thợ và giá vãng lai mặc định **bằng giá lẻ** (`FIXED`), để hàng mới bán được cho cả 3 mức khách, không rơi vào lỗi `NoPrice`. Người dùng chỉnh bằng chip phần trăm so với giá lẻ.
- **Khách chỉ cần tên và loại** (3 chip). Số điện thoại tùy chọn, ẩn sau một dòng "Thêm số điện thoại". Khách không bắt buộc khi bán; chỉ cần khi ghi nợ.
- **Trùng tên:** so tên sau khi bỏ dấu, chữ thường, gộp khoảng trắng (`TextFold`). Gõ tên đã có thì chọn khách cũ, không tạo thêm.
- **Tab Công nợ liệt kê mọi khách và nhà cung cấp**, người còn nợ xếp trước. Đổi loại khách bằng một chạm vào chip loại (xoay vòng Lẻ, Thợ, Vãng lai).
- **Không đổi dữ liệu:** không trường mới, không migration.

## Review Focus

Các tình huống spec ngầm hiểu nhưng không nói. Mỗi dòng có test ở task chủ.

1. Chạm nhanh liên tiếp một hàng (hoặc chạm hai lần do tay run): cộng vào một dòng, không sinh dòng trùng, không tạo dòng số lượng 0. Task 36.
2. Hàng tạo nhanh không có giá thợ và giá vãng lai thì bán cho thợ ra lỗi `NoPrice`. Hàng tạo nhanh phải bán được cả 3 mức. Task 39.
3. Gõ tên khách đã có, khác hoa thường hoặc dấu ("anh ba" so với "Anh Ba"): chọn khách cũ, không tạo bản trùng. Task 37, 40.
4. Đổi loại khách ở tab Công nợ bằng bản đọc cũ không được ghi đè số nợ vừa đổi, và không đổi giỏ đang mở ở màn Bán. Task 40.
5. Nút trợ lý nổi không che thanh giỏ hoặc nút Bán. Ghi nợ bị khóa khi chưa chọn khách. Task 37, 38, 42.

## Mốc độc lập

Mỗi task kết thúc bằng thứ chạy và test được. Mốc: **M16 = Task 35-38** (màn Bán mới, dùng được ngay), **M17 = Task 39-40** (Kho, Công nợ), **M18 = Task 41-42** (Nhập hàng, bốn tab, đo thời gian). Dừng được ở cuối mỗi mốc.

## Cấu trúc file

```
app/src/main/java/com/example/hitasshop/
  domain/TextFold.kt                    # bỏ dấu, chữ thường, gộp khoảng trắng
  domain/catalog/{CatalogFilter.kt, DefaultUnit.kt, TierPricing.kt, UnitTemplate.kt}
  domain/PartyMatcher.kt, domain/PayPresets.kt
  feature/sale/{SaleViewModel.kt, SaleScreen.kt, CatalogRow.kt, CartBar.kt, CartSheet.kt, TierSegmented.kt, CustomerPicker.kt, SaleErrorText.kt}
  feature/catalog/{ProductListViewModel.kt, ProductListScreen.kt, ProductEditViewModel.kt, ProductEditScreen.kt}
  feature/parties/{PartyListViewModel.kt, PartyQuickAddViewModel.kt, DebtsScreen.kt, PartyQuickAddSheet.kt, PaySheet.kt}
  feature/purchase/{PurchaseViewModel.kt, PurchaseScreen.kt}
  feature/Navigation.kt
docs/ux/phase4-verification.md
```

## Bảng chữ trên giao diện

Chữ ngắn, nút có động từ, lỗi nói rõ phải làm gì. Đặt trong `res/values/strings.xml`, tên khóa ở cột trái.

| Khóa | Chữ |
|---|---|
| `sale_search_hint` | Tìm hàng theo tên hoặc mã |
| `sale_cart_bar` | {n} dòng · {tiền} |
| `sale_open_cart` | Xem giỏ |
| `sale_submit` | Bán · {tiền} |
| `sale_saved` | Đã lưu hóa đơn {số} |
| `sale_credit_toggle` | Ghi nợ |
| `err_insufficient` | Chỉ còn {tồn}. Giảm số lượng. |
| `err_no_price` | {tên} chưa có giá cho mức này. Sửa giá hoặc đổi mức giá. |
| `err_debt_no_customer` | Chọn khách để ghi nợ. |
| `err_paid_over` | Tiền thu vượt tổng. Nhập lại số tiền. |
| `err_invalid_price` | Giá không hợp lệ. Nhập số từ 0 trở lên. |
| `warn_below_cost` | Giá thấp hơn giá vốn. Vẫn bán được. |
| `customer_add` | Thêm khách "{tên}" |
| `customer_none` | Khách vãng lai |
| `stock_empty` | Chưa có hàng. Thêm hàng đầu tiên. |
| `search_empty` | Không thấy "{từ khóa}". Thêm hàng này? |
| `debts_empty_customers` | Chưa có khách. Thêm khách đầu tiên. |
| `pay_all` / `pay_half` | Hết nợ / Một nửa |
| `pay_collect` / `pay_pay` | Thu {tiền} / Trả {tiền} |
| `price_missing` | Chưa có giá |

---

### Task 35: Lọc hàng, đơn vị mặc định, bỏ dấu dùng chung

**Files:**
- Create: `domain/TextFold.kt`, `domain/catalog/CatalogFilter.kt`, `domain/catalog/DefaultUnit.kt`
- Modify: `domain/assistant/ProductMatcher.kt` (dùng `TextFold.fold` thay hàm bỏ dấu riêng), `domain/slip/SlipMatcher.kt` (nhánh `unitText` rỗng dùng `DefaultUnit.pick`)
- Test: `domain/TextFoldTest.kt`, `domain/catalog/CatalogFilterTest.kt`, `domain/catalog/DefaultUnitTest.kt`; `ProductMatcherTest` và `SlipMatcherTest` giữ xanh

**Interfaces:**
- Consumes: `Product`, `UnitDef`, `PriceTier`, `PriceResolver.price` (GĐ1), `ProductMatcher.search` (GĐ2 Task 18)
- Produces:

```kotlin
object TextFold { fun fold(s: String): String }     // bỏ dấu tiếng Việt (NFD, đ→d), chữ thường, cắt và gộp khoảng trắng
enum class StockFilter { ALL, IN_STOCK, OUT_OF_STOCK, NEGATIVE }
object CatalogFilter {
    fun apply(products: List<Product>, query: String, category: String?, stock: StockFilter): List<Product>
    fun categories(products: List<Product>): List<String>
}
object DefaultUnit { fun pick(product: Product, tier: PriceTier): UnitDef }
```

Quy tắc `apply`: `query` rỗng sau `fold` → mọi hàng xếp theo `TextFold.fold(name)` tăng dần; có từ khóa → `ProductMatcher.search(query, products, limit = Int.MAX_VALUE)` giữ thứ tự điểm. Sau đó lọc `category` (so bằng nhau, `null` = mọi danh mục) và `stock` (`IN_STOCK` = `stockBase > 0`, `OUT_OF_STOCK` = `== 0`, `NEGATIVE` = `< 0`). `categories`: danh mục không rỗng, không trùng, xếp theo `fold`. `DefaultUnit.pick`: đơn vị `factor` nhỏ nhất có `PriceResolver.price(product, unit.id, tier) != null`, không có thì đơn vị `factor` nhỏ nhất.

- [ ] **Step 1: Write the failing tests**

```kotlin
class TextFoldTest {
    @Test fun `removes diacritics, lowercases and collapses spaces`() {
        assertEquals("day dien 2.5", TextFold.fold("  Dây   ĐIỆN 2.5 "))
        assertEquals("do dien", TextFold.fold("Đồ điện"))
    }
}
class CatalogFilterTest {
    private val a = Fixtures.wire().copy(category = "Đồ điện")                                              // p1, tồn 2500
    private val b = a.copy(id = "p2", name = "Ổ cắm đôi", stockBase = 0, stockValue = 0)
    private val c = a.copy(id = "p3", name = "Sơn trắng", category = "Sơn", stockBase = -5, stockValue = 0)
    private val all = listOf(c, b, a)
    private fun ids(q: String = "", cat: String? = null, st: StockFilter = StockFilter.ALL) =
        CatalogFilter.apply(all, q, cat, st).map { it.id }

    @Test fun `blank query lists everything sorted by folded name`() { assertEquals(listOf("p1", "p2", "p3"), ids()) }
    @Test fun `query ignores accents`() { assertEquals(listOf("p2"), ids("o cam")) }
    @Test fun `category and stock filters combine with the query`() {
        assertEquals(listOf("p3"), ids(cat = "Sơn"))
        assertEquals(listOf("p1"), ids(st = StockFilter.IN_STOCK))
        assertEquals(listOf("p2"), ids(st = StockFilter.OUT_OF_STOCK))
        assertEquals(listOf("p3"), ids(st = StockFilter.NEGATIVE))
        assertTrue(ids("son", cat = "Đồ điện").isEmpty())
    }
    @Test fun `categories are distinct, non blank and sorted`() {
        assertEquals(listOf("Đồ điện", "Sơn"), CatalogFilter.categories(all + a.copy(id = "p4", category = "")))
    }
}
class DefaultUnitTest {
    @Test fun `smallest priced unit wins, else smallest unit`() {
        val wire = Fixtures.wire()                                                                          // giá lẻ cho cuộn và m
        assertEquals("m", DefaultUnit.pick(wire, PriceTier.RETAIL).id)
        assertEquals("cm", DefaultUnit.pick(wire, PriceTier.CONTRACTOR).id)                                 // không có giá thợ
        assertEquals("cm", DefaultUnit.pick(wire.copy(prices = emptyList()), PriceTier.RETAIL).id)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*TextFoldTest" --tests "*CatalogFilterTest" --tests "*DefaultUnitTest"`
Expected: FAIL, `TextFold` chưa định nghĩa.

- [ ] **Step 3: Implement** theo Interfaces. Chuyển hàm bỏ dấu đang nằm trong `ProductMatcher` sang `TextFold` và cho `ProductMatcher` gọi lại; `SlipMatcher.resolve` gọi `DefaultUnit.pick` cho nhánh không có chữ đơn vị. Không đổi hành vi của hai lớp này.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2 cộng `--tests "*ProductMatcherTest" --tests "*SlipMatcherTest"`
Expected: PASS, test cũ vẫn xanh.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(catalog): shared text fold, catalog filter and default unit"
```

---

### Task 36: Giỏ chạm nhanh và danh sách hàng trong màn Bán

**Files:**
- Modify: `feature/sale/SaleViewModel.kt`
- Test: `feature/sale/SaleViewModelTest.kt`

**Interfaces:**
- Consumes: `CatalogFilter`, `DefaultUnit`, `TextFold` (Task 35), `Quantities`, `VndFormat`, `PriceResolver`, `SaleBuilder` (GĐ1)
- Produces: thêm vào `SaleViewModel`

```kotlin
data class CatalogItemUi(
    val product: Product, val priceText: String, val stockText: String, val outOfStock: Boolean,
    val units: List<UnitDef>, val cartUnitId: String?, val cartUnitName: String?, val cartCount: String?, val cartLineIndex: Int?)
// SaleUiState thêm: catalog: List<CatalogItemUi>, query: String, category: String?, stockFilter: StockFilter,
//                   categories: List<String>, lineCount: Int; mỗi dòng giỏ có productId, unitId, qtyBase
fun setQuery(q: String); fun setCategory(c: String?); fun setStockFilter(f: StockFilter)
fun tap(productId: String)                       // +1 đơn vị mặc định
fun step(index: Int, deltaUnits: Int)            // +1 hoặc -1 đơn vị của dòng; về <= 0 thì bỏ dòng
fun setLineUnit(index: Int, unitId: String)      // đổi đơn vị, số lượng về 1 đơn vị mới
```

Quy tắc: `tap` dùng `DefaultUnit.pick(product, tier)`; nếu giỏ đã có dòng (hàng, đơn vị đó) thì cộng `factor` vào `qtyBase` dòng ấy, ngược lại thêm dòng mới 1 đơn vị. `step` cộng `deltaUnits × factor`, kết quả `<= 0` thì bỏ dòng; giá đã sửa của dòng được giữ. `setLineUnit` đặt `qtyBase = factor` đơn vị mới, `listPrice` tính lại, giá đã sửa bị bỏ (giá niêm yết đổi theo đơn vị). `priceText` = `"{VndFormat}đ/{tên đơn vị mặc định}"`, không có giá thì chuỗi `price_missing`. `cartCount` = số lượng của dòng đầu tiên chứa hàng ấy theo đơn vị của dòng (ví dụ `"3"`), `cartLineIndex` là chỉ số dòng đó. Mọi thay đổi vẫn chạy `SaleBuilder` để cập nhật `preview` như Task 11. `catalog` tự cập nhật khi đổi tab mức giá, từ khóa, lọc, giỏ, hoặc kho.

- [ ] **Step 1: Write the failing tests**

```kotlin
// SaleViewModelTest (thêm; seeded() có Fixtures.wire() kho 2500 và Customer c1 mặc định CONTRACTOR)
@Test fun `tap adds one default unit and a second tap joins the same line`() = runTest {
    val v = vm(seeded()); v.tap("p1"); v.tap("p1")
    assertEquals(1, v.state.value.lines.size); assertEquals("m", v.state.value.lines[0].unitId); assertEquals(200L, v.state.value.lines[0].qtyBase)
}
@Test fun `step down to zero removes the line and step keeps an overridden price`() = runTest {
    val v = vm(seeded()); v.tap("p1"); v.overridePrice(0, 20_000); v.step(0, +1)
    assertEquals(20_000L, v.state.value.lines[0].unitPrice); assertEquals(200L, v.state.value.lines[0].qtyBase)
    v.step(0, -1); v.step(0, -1)
    assertTrue(v.state.value.lines.isEmpty())
}
@Test fun `changing unit resets to one unit of the new unit with its list price`() = runTest {
    val v = vm(seeded()); v.tap("p1"); v.step(0, +2); v.setLineUnit(0, "roll")
    assertEquals(1000L, v.state.value.lines[0].qtyBase); assertEquals(230_000L, v.state.value.lines[0].listPrice)
}
@Test fun `tap in another unit creates a second line`() = runTest {
    val v = vm(seeded()); v.tap("p1"); v.setLineUnit(0, "roll"); v.tap("p1")
    assertEquals(2, v.state.value.lines.size)                                                       // dòng cuộn + dòng mét mới
}
@Test fun `out of stock product can be tapped and the preview explains why`() = runTest {
    val s = seeded().also { it.upsert(Fixtures.wire(stockBase = 0, stockValue = 0).copy(id = "p2", name = "Hết")) }
    val v = vm(s); v.tap("p2")
    assertEquals(1, v.state.value.lines.size)
    assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
}
@Test fun `tier without prices still adds the smallest unit and preview says no price`() = runTest {
    val v = vm(seeded()); v.setTier(PriceTier.CONTRACTOR); v.tap("p1")
    assertEquals("cm", v.state.value.lines[0].unitId)
    assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.NoPrice)
}
@Test fun `catalog rows show tier price, cart count and follow the search`() = runTest {
    val v = vm(seeded()); advanceUntilIdle()
    assertEquals("25.000đ/m", v.state.value.catalog.single().priceText)
    v.tap("p1"); v.tap("p1"); advanceUntilIdle()
    assertEquals("2", v.state.value.catalog.single().cartCount)
    v.setQuery("zzz"); advanceUntilIdle(); assertTrue(v.state.value.catalog.isEmpty())
    v.setQuery(""); v.setTier(PriceTier.CONTRACTOR); advanceUntilIdle()
    assertEquals("Chưa có giá", v.state.value.catalog.single().priceText)
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*SaleViewModelTest"`
Expected: FAIL, `tap`, `step`, `catalog` chưa có.

- [ ] **Step 3: Implement** theo Interfaces. `catalog` dựng bằng `combine(products.observeAll(), nội dung giỏ, tier, query, category, stockFilter)`. `SaleLineUi` nếu chưa có `productId`, `unitId`, `qtyBase` thì thêm. Giữ nguyên `addLine`, `setLineQty`, `overridePrice`, `submit` đã có.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS (7 test mới, test cũ của Task 11 và Task 33 vẫn xanh).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(sale): tap-to-add cart, stepper ops and live catalog rows"
```

---

### Task 37: Khách tại chỗ và công tắc ghi nợ

**Files:**
- Create: `domain/PartyMatcher.kt`
- Modify: `feature/sale/SaleViewModel.kt`
- Test: `domain/PartyMatcherTest.kt`, `feature/sale/SaleViewModelTest.kt`

**Interfaces:**
- Consumes: `TextFold` (Task 35), `CustomerRepository.observeCustomers/upsert/getCustomer`, `Customer`
- Produces:

```kotlin
object PartyMatcher { fun <T> search(query: String, items: List<T>, name: (T) -> String, limit: Int = 5): List<T> }   // chứa từ khóa sau fold; rỗng thì trả rỗng; tên bắt đầu bằng từ khóa xếp trước
sealed interface QuickAddResult {
    data class Created(val customer: Customer) : QuickAddResult
    data class Existing(val customer: Customer) : QuickAddResult
    object BlankName : QuickAddResult
}
// SaleViewModel thêm:
fun setCustomerQuery(q: String)
suspend fun quickAddCustomer(name: String): QuickAddResult
fun setOnCredit(on: Boolean)
// SaleUiState thêm: customerQuery: String, customerMatches: List<Customer>, canQuickAdd: Boolean, onCredit: Boolean, canCredit: Boolean
```

Quy tắc: `quickAddCustomer`: tên rỗng sau cắt → `BlankName`; trùng tên theo `fold` với khách có sẵn → chọn khách đó, trả `Existing`, không ghi; còn lại tạo `Customer(id = "", name = tên đã cắt, defaultTier = tier hiện tại)`, `upsert`, chọn khách, trả `Created`. `canQuickAdd` = từ khóa không rỗng và không khách nào trùng `fold` hoàn toàn. `canCredit` = đã chọn khách. `setOnCredit(true)` khi `canCredit` sai thì bỏ qua; khi đúng đặt `paid = 0`. `setOnCredit(false)` đặt `paid = total`. Bỏ chọn khách khi đang `onCredit` thì `onCredit = false`, `paid = total`. Khi `onCredit = false`, `paid` luôn bằng `total` theo giỏ.

- [ ] **Step 1: Write the failing tests**

```kotlin
class PartyMatcherTest {
    private val items = listOf("Anh Ba", "Chị Tư", "Ba Hùng")
    @Test fun `contains match ignores accents and starts-with comes first`() {
        assertEquals(listOf("Ba Hùng", "Anh Ba"), PartyMatcher.search("ba", items, { it }))
        assertEquals(listOf("Chị Tư"), PartyMatcher.search("CHI tu", items, { it }))
    }
    @Test fun `blank query and limit`() {
        assertTrue(PartyMatcher.search("  ", items, { it }).isEmpty()); assertEquals(1, PartyMatcher.search("a", items, { it }, limit = 1).size)
    }
}
// SaleViewModelTest (thêm)
@Test fun `quick add creates a customer with the current tier and selects it`() = runTest {
    val s = seeded(); val v = vm(s); v.setTier(PriceTier.WALK_IN)
    val r = v.quickAddCustomer("  Anh Tư ") as QuickAddResult.Created
    assertEquals("Anh Tư", r.customer.name); assertEquals(PriceTier.WALK_IN, s.getCustomer(r.customer.id)!!.defaultTier)
    assertEquals(r.customer.id, v.state.value.customerId)
}
@Test fun `a name that already exists ignoring case and accents selects the old customer`() = runTest {
    val s = seeded(); val v = vm(s)
    val r = v.quickAddCustomer("anh ba") as QuickAddResult.Existing
    assertEquals("c1", r.customer.id); assertEquals(1, s.observeCustomers().first().size)
}
@Test fun `blank name creates nothing and matches follow the query`() = runTest {
    val s = seeded(); val v = vm(s)
    assertEquals(QuickAddResult.BlankName, v.quickAddCustomer("   "))
    v.setCustomerQuery("ba"); advanceUntilIdle()
    assertEquals(listOf("c1"), v.state.value.customerMatches.map { it.id }); assertTrue(v.state.value.canQuickAdd)
    v.setCustomerQuery("Anh Ba"); advanceUntilIdle(); assertFalse(v.state.value.canQuickAdd)
}
@Test fun `credit needs a customer, starts at zero paid and resets when the customer is cleared`() = runTest {
    val v = vm(seeded()); v.tap("p1")
    v.setOnCredit(true); assertFalse(v.state.value.onCredit)                                        // chưa có khách
    v.selectCustomer("c1"); v.setOnCredit(true)
    assertEquals(0L, v.state.value.paid); assertEquals(v.state.value.total, v.state.value.debt)
    v.selectCustomer(null)
    assertFalse(v.state.value.onCredit); assertEquals(v.state.value.total, v.state.value.paid)
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*PartyMatcherTest" --tests "*SaleViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `PartyMatcher` và các hàm mới trong `SaleViewModel`.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(sale): quick add customer without duplicates and credit toggle"
```

---

### Task 38: Màn Bán mới (giao diện)

**Files:**
- Create: `feature/sale/TierSegmented.kt`, `feature/sale/CatalogRow.kt`, `feature/sale/CartBar.kt`, `feature/sale/CartSheet.kt`, `feature/sale/CustomerPicker.kt`, `feature/sale/SaleErrorText.kt`
- Modify: `feature/sale/SaleScreen.kt`, `feature/Navigation.kt` (chỉ `AssistantFab(visible = route != "sale" && ...)`), `res/values/strings.xml`
- Test: `feature/sale/SaleErrorTextTest.kt`, `app/src/androidTest/.../SaleUiTest.kt`

**Interfaces:**
- Consumes: `SaleUiState`, `CatalogItemUi`, `SaleError`, `SaleWarning` (Task 36-37, GĐ1), `HitasCard`, `HitasAlertBanner`, `HitasPrimaryButton`, `SearchField`, `VndFormat`, `Quantities`
- Produces:

```kotlin
object SaleErrorText { fun of(e: SaleError, products: Map<String, Product>): String }                  // theo bảng chữ
@Composable fun TierSegmented(selected: PriceTier, onSelect: (PriceTier) -> Unit)                        // testTag("tier_${tier.name}")
@Composable fun CatalogRow(item: CatalogItemUi, onTap: () -> Unit, onStep: (Int) -> Unit, onQtyText: (String) -> Unit,
                           onUnit: (String) -> Unit)                                                      // testTag("row_${id}"), "plus_${id}", "minus_${id}", "qty_${id}"
@Composable fun CartBar(lineCount: Int, totalText: String, onOpen: () -> Unit)                           // testTag("cart_bar"); không vẽ gì khi lineCount == 0
@Composable fun CartSheet(state: SaleUiState, onPrice: (Int, Long?) -> Unit, onStep: (Int, Int) -> Unit, onPaid: (String) -> Unit,
                          onCredit: (Boolean) -> Unit, onSubmit: () -> Unit, onClose: () -> Unit)
```

Chi tiết giao diện (token và component có sẵn, không màu cứng):
- Đầu màn: `TierSegmented` ba mức (Lẻ, Thợ, Vãng lai). Dòng khách: chip tên khách (chạm để đổi, nút ✕ để bỏ) hoặc ô "Khách vãng lai" mở `CustomerPicker`: ô gõ tên, tối đa 5 gợi ý theo `customerMatches`, dòng `customer_add` khi `canQuickAdd`.
- Ô tìm hàng luôn hiện, `sale_search_hint`, biểu tượng quét (nếu có) ở cuối. Dưới ô là hàng chip danh mục (`categories`) và chip lọc kho (Tất cả, Còn hàng, Hết hàng, Tồn âm), cuộn ngang, dùng component chip của `HitasComponents`.
- Danh sách hàng `LazyColumn` có `key = product.id`. Hàng chưa trong giỏ: tên, tồn, giá, nút `+`; chạm cả hàng = `onTap`. Hàng đã trong giỏ: bộ đếm `− {số} +`, số bấm vào gõ trực tiếp (bàn phím số, nhận dấu phẩy), chip đơn vị nhỏ bên cạnh để đổi. Hàng hết kho hiện nhãn "Hết hàng" nhưng vẫn chạm được. Danh sách rỗng: `stock_empty` hoặc `search_empty` kèm nút thêm hàng (mở tờ tạo nhanh của Task 39 khi đã xong, trước đó mở màn sửa hàng như cũ).
- `CartBar` dính đáy, cách mép dưới đúng thanh điều hướng, chỉ hiện khi giỏ có dòng. `AssistantFab` bị ẩn ở route `sale`.
- `CartSheet`: danh sách dòng (tên, bộ đếm, giá bán chạm để sửa kèm chữ "đã sửa" và giá niêm yết), công tắc `sale_credit_toggle` (khóa kèm chữ `err_debt_no_customer` khi `canCredit` sai), ô tiền đã thu chỉ hiện khi `onCredit`, dòng lỗi từ `SaleErrorText` và cảnh báo `warn_below_cost`, nút `HitasPrimaryButton` "Bán · {tiền}" khóa khi `preview` là `Rejected`. Bán xong hiện `sale_saved`, giỏ về trống, giữ mức giá và khách? **Không giữ khách**: về Khách vãng lai và mức giá `RETAIL` cho lần bán sau.

- [ ] **Step 1: Write the failing tests**

```kotlin
class SaleErrorTextTest {
    private val p = mapOf("p1" to Fixtures.wire())
    @Test fun `messages say what to do`() {
        assertEquals("Chỉ còn 2 cuộn 5 m. Giảm số lượng.", SaleErrorText.of(SaleError.InsufficientStock("p1", 2500, 2600), p))
        assertEquals("Dây điện 2.5 chưa có giá cho mức này. Sửa giá hoặc đổi mức giá.", SaleErrorText.of(SaleError.NoPrice("p1", "roll"), p))
        assertEquals("Chọn khách để ghi nợ.", SaleErrorText.of(SaleError.DebtWithoutCustomer, p))
        assertEquals("Tiền thu vượt tổng. Nhập lại số tiền.", SaleErrorText.of(SaleError.PaidExceedsTotal, p))
    }
}
```

```kotlin
class SaleUiTest {
    @get:Rule val rule = createComposeRule()
    private val p = Fixtures.wire()
    private fun item(inCart: Boolean) = CatalogItemUi(p, "25.000đ/m", "2 cuộn 5 m", false, p.units,
        if (inCart) "m" else null, if (inCart) "m" else null, if (inCart) "3" else null, if (inCart) 0 else null)

    @Test fun `a row not in the cart shows plus and tapping the row calls onTap once`() {
        var taps = 0
        rule.setContent { CatalogRow(item(false), { taps++ }, {}, {}, {}) }
        rule.onNodeWithTag("plus_p1").assertIsDisplayed(); rule.onNodeWithTag("row_p1").performClick()
        assertEquals(1, taps)
    }
    @Test fun `a row in the cart shows the stepper and plus calls step by one`() {
        var step = 0
        rule.setContent { CatalogRow(item(true), {}, { step += it }, {}, {}) }
        rule.onNodeWithTag("qty_p1").assertTextContains("3"); rule.onNodeWithTag("plus_p1").performClick(); rule.onNodeWithTag("minus_p1").performClick()
        assertEquals(0, step)                                                                      // +1 rồi -1
    }
    @Test fun `cart bar is hidden when empty and shows count and total otherwise`() {
        var lines by mutableStateOf(0)
        rule.setContent { CartBar(lines, "305.000đ", {}) }
        rule.onNodeWithTag("cart_bar").assertDoesNotExist()
        lines = 3; rule.onNodeWithTag("cart_bar").assertTextContains("3 dòng · 305.000đ")
    }
    @Test fun `tier segmented selects a tier`() {
        var sel = PriceTier.RETAIL
        rule.setContent { TierSegmented(sel) { sel = it } }
        rule.onNodeWithTag("tier_CONTRACTOR").performClick(); assertEquals(PriceTier.CONTRACTOR, sel)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*SaleErrorTextTest"` rồi `./gradlew.bat :app:connectedDebugAndroidTest --tests "*SaleUiTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** các component và dựng lại `SaleScreen` theo chi tiết trên. Số lượng hiển thị bằng `Quantities.format`, tiền bằng `VndFormat.format`. Luồng quét phiếu (Task 34) giữ nguyên, nút "Quét phiếu" đặt trong menu ba chấm của đầu màn.

- [ ] **Step 4: Run tests, then verify by hand**

Run: như Step 2, rồi `./gradlew.bat :app:assembleDebug`
Expected: PASS và build thành công.
Thủ công, trên máy thật:
1. Mở tab Bán: thấy ngay danh sách hàng, không cần bấm gì. Chạm "Dây điện 2.5": hiện bộ đếm, thanh giỏ hiện "1 dòng · 25.000đ".
2. Chạm `+` hai lần: số thành 3, vẫn một dòng.
3. Gõ "ba" vào ô khách, chạm `Thêm khách "ba"`: chọn xong, mức giá theo loại.
4. Bật Ghi nợ khi chưa chọn khách: bị khóa kèm chữ hướng dẫn.
5. Trợ lý nổi không hiện ở tab Bán, hiện ở các tab khác.
6. Bấm giờ: lập hóa đơn 3 dòng, ghi lại số giây.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(sale): single-screen sale flow with live catalog, cart bar and cart sheet"
```

---

### Task 39: Kho là danh sách, tạo hàng nhanh

**Files:**
- Create: `domain/catalog/TierPricing.kt`, `domain/catalog/UnitTemplate.kt`
- Modify: `feature/catalog/ProductListViewModel.kt`, `feature/catalog/ProductListScreen.kt`, `feature/catalog/ProductEditViewModel.kt`, `feature/catalog/ProductEditScreen.kt`
- Test: `domain/catalog/TierPricingTest.kt`, `feature/catalog/ProductListViewModelTest.kt`, `feature/catalog/ProductEditViewModelTest.kt`, `app/src/androidTest/.../ProductQuickAddTest.kt`

**Interfaces:**
- Consumes: `CatalogFilter`, `StockFilter` (Task 35), `PriceResolver.ROUNDING`, `MoneyParser`, `ProductRepository.updateDetails/upsert` (GĐ3 Task 3)
- Produces:

```kotlin
object TierPricing { fun derive(retail: Long, percentBp: Int): Long }          // retail × (10000 + bp) ÷ 10000, làm tròn nửa lên tới PriceResolver.ROUNDING, tối thiểu ROUNDING
enum class UnitTemplate(val label: String, val units: List<UnitDef>, val purchaseUnitId: String, val priceUnitId: String) {
    PIECE("Cái", listOf(UnitDef("u", "cái", 1)), "u", "u"),
    BOX("Hộp", listOf(UnitDef("u", "hộp", 1)), "u", "u"),
    ROLL_METRE("Cuộn + mét", listOf(UnitDef("cm", "cm", 1), UnitDef("m", "m", 100), UnitDef("roll", "cuộn", 1000)), "roll", "m"),
    WEIGHT("Kg", listOf(UnitDef("g", "g", 1), UnitDef("kg", "kg", 1000)), "kg", "kg")
}
data class ProductListState(val query: String, val category: String?, val stock: StockFilter, val categories: List<String>, val rows: List<ProductRow>)
// ProductListViewModel: val state: StateFlow<ProductListState>; fun setQuery(..); fun setCategory(..); fun setStockFilter(..)
// ProductEditViewModel thêm: fun applyTemplate(t: UnitTemplate); fun setRetailPrice(text: String)
//                           fun setTierPercent(tier: PriceTier, percentBp: Int)      // chip: 0, +500, +1000, -500, -1000 so với giá lẻ
```

Quy tắc: `setRetailPrice` đọc bằng `MoneyParser` (sai thì giữ giá cũ và báo lỗi trường) rồi đặt `FIXED` cho **cả 3 mức** trên `priceUnitId` của mẫu, trừ mức đã được chỉnh riêng bằng `setTierPercent` (những mức đó đổi theo giá lẻ mới với đúng phần trăm đã chọn). `setTierPercent(tier, bp)` đặt `FIXED` bằng `TierPricing.derive(giá lẻ, bp)` cho mức đó và nhớ phần trăm. `applyTemplate` đặt `units`, `purchaseUnitId`, xóa giá. `save()` kiểm tra như Task 9 cộng giá lẻ `> 0`. Tạo mới `stockBase = 0`, `stockValue = 0`, `currentCost = null`; sửa hàng có sẵn gọi `updateDetails`. Màn tạo mới là tờ kéo từ dưới (3 ô: Tên, chọn mẫu bằng chip, Giá lẻ theo đơn vị `priceUnitId` kèm nhãn "Giá lẻ / m"), phần "Giá thợ, giá vãng lai" và "Chi tiết khác" (danh mục, thông số, đơn vị tự chọn, giá theo % lời trên giá nhập) gập sẵn. Màn sửa hàng có sẵn mở các phần đó. `ProductListScreen` có ô tìm, chip danh mục, chip lọc kho, nút "Thêm hàng" và "Nhập hàng" ở đầu màn, không dùng nút nổi (tránh trùng nút trợ lý).

- [ ] **Step 1: Write the failing tests**

```kotlin
class TierPricingTest {
    @Test fun `derive rounds to 100 and never goes below it`() {
        assertEquals(22_500L, TierPricing.derive(25_000, -1000))
        assertEquals(24_000L, TierPricing.derive(25_300, -500))                                     // 24.035 → 24.000
        assertEquals(26_300L, TierPricing.derive(25_000, +500))                                      // 26.250 → 26.300 (nửa lên)
        assertEquals(100L, TierPricing.derive(100, -9000))
    }
}
// ProductListViewModelTest
@Test fun `filters and search combine and negative stock is flagged`() = runTest {
    val s = InMemoryStore().also { it.upsert(Fixtures.wire(stockBase = -50, stockValue = 0).copy(category = "Đồ điện")) }
    val vm = ProductListViewModel(s); vm.setStockFilter(StockFilter.NEGATIVE); advanceUntilIdle()
    assertTrue(vm.state.value.rows.single().negativeStock)
    vm.setQuery("zzz"); advanceUntilIdle(); assertTrue(vm.state.value.rows.isEmpty())
}
// ProductEditViewModelTest (thêm)
@Test fun `a quick-added product sells at all three tiers`() = runTest {
    val s = InMemoryStore(); val vm = ProductEditViewModel(s, null)
    vm.setName("Dây mới"); vm.applyTemplate(UnitTemplate.ROLL_METRE); vm.setRetailPrice("25.000")
    val p = s.get((vm.save() as SaveResult.Saved).id)!!
    PriceTier.values().forEach { assertEquals(it.name, 25_000L, PriceResolver.price(p, "m", it)) }
    assertEquals(0L, p.stockBase); assertNull(p.currentCost)
}
@Test fun `a customised tier follows the retail price by its percentage`() = runTest {
    val vm = ProductEditViewModel(InMemoryStore(), null)
    vm.setName("X"); vm.applyTemplate(UnitTemplate.PIECE); vm.setRetailPrice("20.000"); vm.setTierPercent(PriceTier.CONTRACTOR, -1000)
    vm.setRetailPrice("30.000")
    val rules = vm.state.value.prices.associate { it.tier to it.value }
    assertEquals(30_000L, rules[PriceTier.RETAIL]); assertEquals(27_000L, rules[PriceTier.CONTRACTOR]); assertEquals(30_000L, rules[PriceTier.WALK_IN])
}
@Test fun `blank name, zero price and unreadable price are rejected`() = runTest {
    val vm = ProductEditViewModel(InMemoryStore(), null); vm.applyTemplate(UnitTemplate.PIECE)
    assertTrue(vm.save() is SaveResult.Invalid)
    vm.setName("X"); vm.setRetailPrice("0"); assertTrue(vm.save() is SaveResult.Invalid)
    vm.setRetailPrice("abc"); assertTrue(vm.save() is SaveResult.Invalid)
}
// Test sửa hàng gọi updateDetails và không đụng tồn: giữ nguyên test của Phase 3 Task 3.
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*TierPricingTest" --tests "*ProductListViewModelTest" --tests "*ProductEditViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `TierPricing`, `UnitTemplate`, hai ViewModel và các màn hình. Test instrumented `ProductQuickAddTest`: mở tờ tạo nhanh, nhập tên, chạm chip "Cuộn + mét", nhập "25000", bấm Lưu, thấy hàng trong danh sách.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2, rồi `./gradlew.bat :app:connectedDebugAndroidTest --tests "*ProductQuickAddTest"`
Expected: PASS. Thủ công: tạo hàng mới trong dưới 15 giây, bán thử cho thợ và vãng lai, không có lỗi thiếu giá.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(catalog): stock list as home and three-field quick add with tier prices"
```

---

### Task 40: Công nợ là danh sách, thêm khách và thu trả nhanh

**Files:**
- Create: `domain/PayPresets.kt`, `feature/parties/PartyListViewModel.kt`, `feature/parties/PartyQuickAddViewModel.kt`, `feature/parties/DebtsScreen.kt`, `feature/parties/PartyQuickAddSheet.kt`, `feature/parties/PaySheet.kt`
- Modify: `feature/parties/PartiesViewModel.kt` (giữ cho tổng quan, không xóa), `feature/parties/PartyDetailViewModel.kt` (thêm `presets`), `feature/parties/PartyDetailScreen.kt` (SĐT, nhập bảng giá cho nhà cung cấp nằm ở đây)
- Test: `domain/PayPresetsTest.kt`, `feature/parties/PartyListViewModelTest.kt`, `feature/parties/PartyQuickAddViewModelTest.kt`, `PartyDetailViewModel` test giữ xanh

**Interfaces:**
- Consumes: `PartyMatcher`, `TextFold`, `QuickAddResult` (Task 37), `CustomerRepository.updateProfile`, `SupplierRepository.updateProfile` (GĐ3 Task 3), `PaymentRepository.record` với `paymentId` (GĐ3 Task 2), `Ledger`
- Produces:

```kotlin
object PayPresets { fun options(balance: Long): List<Long> }                // [balance] và, nếu có, nửa số nợ làm tròn xuống 1.000 (chỉ khi >= 1.000 và < balance)
enum class PartySegment { CUSTOMERS, SUPPLIERS }
data class PartyRow(val id: String, val name: String, val balance: Long, val tier: PriceTier?)         // tier null với nhà cung cấp
data class PartyListState(val segment: PartySegment, val query: String, val rows: List<PartyRow>, val total: Long)
class PartyListViewModel(customers, suppliers) { val state: StateFlow<PartyListState>; fun setSegment(s: PartySegment); fun setQuery(q: String)
    suspend fun cycleTier(customerId: String) }
class PartyQuickAddViewModel(type: PartyType, customers, suppliers) { fun setName(..); fun setTier(..); fun setPhone(..); suspend fun save(): PartyQuickAddResult }
sealed interface PartyQuickAddResult { data class Created(val id: String); data class Existing(val id: String); object BlankName; data class Invalid(val reason: String) }
```

Quy tắc: danh sách hiện **mọi** khách hoặc nhà cung cấp (không chỉ người còn nợ), xếp `balance` giảm dần rồi tên theo `fold`; có từ khóa thì lọc bằng `PartyMatcher`. `total` = tổng `balance` của danh sách (không tính lọc từ khóa). `cycleTier`: Lẻ → Thợ → Vãng lai → Lẻ, ghi bằng `updateProfile` trên bản **đọc lại ngay trước khi ghi**, không đụng `balance`. `PartyQuickAddViewModel`: tên rỗng → `BlankName`; trùng tên theo `fold` → `Existing`; khách mặc định `RETAIL`; SĐT tùy chọn, bỏ khoảng trắng, có chữ cái thì `Invalid("Số điện thoại chỉ gồm chữ số")`. `PayPresets` hiện trong `PaySheet` thành chip `Hết nợ` và `Một nửa`, cộng ô nhập số; nút xác nhận ghi "Thu {tiền}" cho khách, "Trả {tiền}" cho nhà cung cấp. Lần xác nhận dùng một `paymentId` sinh khi mở tờ và giữ qua lần bấm lại (Task 2 giai đoạn 3).

- [ ] **Step 1: Write the failing tests**

```kotlin
class PayPresetsTest {
    @Test fun `full debt and a rounded half`() {
        assertEquals(listOf(205_000L, 102_000L), PayPresets.options(205_000))
        assertEquals(listOf(1_500L), PayPresets.options(1_500))                                      // nửa < 1.000: bỏ
        assertTrue(PayPresets.options(0).isEmpty())
    }
}
class PartyListViewModelTest {
    private fun store() = InMemoryStore().also { s -> runBlocking {
        s.upsert(Customer("c1", "Anh Ba", balance = 100_000)); s.upsert(Customer("c2", "Chị Tư", balance = 300_000))
        s.upsert(Customer("c3", "Cô Lan", balance = 0)); s.upsert(Supplier("s1", "Cadivi", balance = 50_000)) } }
    @Test fun `lists everyone, debtors first, with the total`() = runTest {
        val vm = PartyListViewModel(store(), store()); advanceUntilIdle()
        assertEquals(listOf("c2", "c1", "c3"), vm.state.value.rows.map { it.id }); assertEquals(400_000L, vm.state.value.total)
    }
    @Test fun `segment and search`() = runTest {
        val s = store(); val vm = PartyListViewModel(s, s)
        vm.setSegment(PartySegment.SUPPLIERS); advanceUntilIdle(); assertEquals(listOf("s1"), vm.state.value.rows.map { it.id })
        vm.setSegment(PartySegment.CUSTOMERS); vm.setQuery("tu"); advanceUntilIdle(); assertEquals(listOf("c2"), vm.state.value.rows.map { it.id })
    }
    @Test fun `cycling the tier keeps the balance even when another write came in between`() = runTest {
        val s = store(); val vm = PartyListViewModel(s, s)
        s.upsert(s.getCustomer("c1")!!.copy(balance = 250_000))                                      // nợ đổi sau khi danh sách đã đọc
        vm.cycleTier("c1"); vm.cycleTier("c1")
        assertEquals(PriceTier.WALK_IN, s.getCustomer("c1")!!.defaultTier); assertEquals(250_000L, s.getCustomer("c1")!!.balance)
        vm.cycleTier("c1"); assertEquals(PriceTier.RETAIL, s.getCustomer("c1")!!.defaultTier)
    }
}
class PartyQuickAddViewModelTest {
    @Test fun `creates a retail customer from a name only`() = runTest {
        val s = InMemoryStore(); val vm = PartyQuickAddViewModel(PartyType.CUSTOMER, s, s); vm.setName(" Anh Tư ")
        val r = vm.save() as PartyQuickAddResult.Created
        assertEquals(PriceTier.RETAIL, s.getCustomer(r.id)!!.defaultTier); assertEquals("Anh Tư", s.getCustomer(r.id)!!.name)
    }
    @Test fun `duplicate, blank and bad phone`() = runTest {
        val s = InMemoryStore().also { it.upsert(Customer("c1", "Anh Ba")) }; val vm = PartyQuickAddViewModel(PartyType.CUSTOMER, s, s)
        vm.setName("anh ba"); assertEquals(PartyQuickAddResult.Existing("c1"), vm.save())
        vm.setName("  "); assertEquals(PartyQuickAddResult.BlankName, vm.save())
        vm.setName("Mới"); vm.setPhone("09a9"); assertTrue(vm.save() is PartyQuickAddResult.Invalid)
    }
    @Test fun `a supplier needs only a name`() = runTest {
        val s = InMemoryStore(); val vm = PartyQuickAddViewModel(PartyType.SUPPLIER, s, s); vm.setName("Cadivi")
        assertEquals("Cadivi", s.getSupplier((vm.save() as PartyQuickAddResult.Created).id)!!.name)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*PayPresetsTest" --tests "*PartyListViewModelTest" --tests "*PartyQuickAddViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** các lớp và màn hình theo chi tiết. `DebtsScreen`: thanh hai đoạn `Khách | Nhà cung cấp`, ô tìm, dòng tổng phải thu hoặc phải trả, danh sách (hàng khách có chip loại chạm để xoay, nút `Thu`; hàng nhà cung cấp có nút `Trả`), nút `Thêm khách` hoặc `Thêm nhà cung cấp` mở `PartyQuickAddSheet` (Tên, ba chip loại giá chỉ cho khách, dòng "Thêm số điện thoại" gập sẵn). Hàng bị vô hiệu nút Thu/Trả khi `balance == 0`. Chạm vào tên mở chi tiết (lịch sử phiếu, SĐT, nhập bảng giá cho nhà cung cấp).

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2 cộng `--tests "*PartyDetailViewModelTest" --tests "*PartiesViewModelTest"`
Expected: PASS. Thủ công: thêm khách "Anh Tư" trong 5 giây, đổi loại sang Thợ bằng một chạm, thu một nửa số nợ bằng hai chạm.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(parties): visible debts list, one-tap tier change, quick add and pay presets"
```

---

### Task 41: Nhập hàng kiểu chọn nhanh

**Files:**
- Modify: `feature/purchase/PurchaseViewModel.kt`, `feature/purchase/PurchaseScreen.kt`
- Test: `feature/purchase/PurchaseViewModelTest.kt`

**Interfaces:**
- Consumes: `CatalogFilter`, `DefaultUnit` không dùng (nhập theo `purchaseUnitId`), `PartyMatcher`, `PartyQuickAddViewModel`-style tạo nhanh, `PriceResolver.costPerUnit`, `PurchaseBuilder` (GĐ1 Task 6)
- Produces: thêm vào `PurchaseViewModel`

```kotlin
fun setQuery(q: String); fun setCategory(c: String?)
fun tap(productId: String)                       // +1 đơn vị nhập, giá nhập điền sẵn
fun step(index: Int, deltaUnits: Int); fun setCost(index: Int, text: String)
suspend fun quickAddSupplier(name: String): QuickAddResult
// PurchaseUiState thêm: catalog: List<CatalogItemUi> (priceText = giá nhập hiện hành hoặc "Chưa có giá nhập"), supplierMatches, canQuickAdd, lineCount
```

Quy tắc: `tap` thêm dòng đơn vị `product.purchaseUnitId` số lượng 1 đơn vị; giá nhập điền sẵn = `PriceResolver.costPerUnit(product, purchaseUnitId)`, chưa có thì 0 và dòng mang lỗi `InvalidCost` hiển thị "Nhập giá nhập" (không chặn thêm dòng, chặn nút Lưu). Chạm lại cộng vào dòng cũ. `step` về `<= 0` bỏ dòng. `quickAddSupplier` giống Task 37 (rỗng → `BlankName`, trùng `fold` → `Existing` và chọn). Số hóa đơn nhập giữ ổn định như giai đoạn 3 Task 2. Màn hình dùng lại `CatalogRow`, `CartBar`, `CartSheet` ở chế độ nhập (nhãn tiền "Tổng nhập", ô giá nhập từng dòng, ô tiền đã trả).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `tap adds one purchase unit with the current cost prefilled and joins on repeat`() = runTest {
    val s = seeded(); val v = vm(s); v.selectSupplier("s1"); v.tap("p1"); v.tap("p1")
    val l = v.state.value.lines.single()
    assertEquals("roll", l.unitId); assertEquals(2000L, l.qtyBase); assertEquals(200_000L, l.unitCost)
}
@Test fun `a product without a known cost adds a line that blocks saving until a cost is typed`() = runTest {
    val s = seeded().also { it.upsert(Fixtures.wire().copy(id = "p2", name = "Mới", currentCost = null)) }
    val v = vm(s); v.selectSupplier("s1"); v.tap("p2")
    assertTrue(v.submit() is SubmitResult.Failed)
    v.setCost(0, "180000"); assertTrue(v.submit() is SubmitResult.Saved)
}
@Test fun `step down to zero removes the line`() = runTest {
    val v = vm(seeded()); v.selectSupplier("s1"); v.tap("p1"); v.step(0, -1)
    assertTrue(v.state.value.lines.isEmpty())
}
@Test fun `quick add supplier creates once and selects`() = runTest {
    val s = seeded(); val v = vm(s)
    val r = v.quickAddSupplier(" Thịnh Phát ") as QuickAddResult.Created
    assertEquals(r.customer.id, v.state.value.supplierId)                                            // dùng kiểu trả phù hợp với Supplier nếu tách riêng, giữ ý: chọn ngay
    assertTrue(v.quickAddSupplier("thinh phat") is QuickAddResult.Existing)
}
```
(`QuickAddResult` ở Task 37 dùng `Customer`. Nếu cần, tách kiểu chung `QuickAddResult<T>` và sửa Task 37 cho khớp, ghi vào Extension Log.)

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*PurchaseViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** theo Interfaces và quy tắc.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS. Thủ công: Kho → Nhập hàng, chọn nhà cung cấp, chạm hai hàng, bấm Lưu, tồn tăng đúng.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(purchase): tap-to-add purchase flow with prefilled cost and quick supplier"
```

---

### Task 42: Bốn tab, đo thời gian, bàn giao

**Files:**
- Modify: `feature/Navigation.kt`, `res/values/strings.xml`
- Create: `app/src/androidTest/.../NavigationTabsTest.kt`, `app/src/androidTest/.../SaleTapBudgetTest.kt`, `docs/ux/phase4-verification.md`
- Test: hai file androidTest ở trên

**Interfaces:**
- Consumes: mọi màn hình Task 38-41, `AssistantFab`
- Produces: thanh dưới bốn tab (Bán, Kho, Công nợ, Tổng quan) với route `sale`, `stock`, `debts`, `overview`. Giữ các route sâu: `product/{id}`, `party/{type}/{id}`, `sale/scan`, `import/...`. Mở app vào tab Bán. `AssistantFab` hiện ở mọi route sau đăng nhập **trừ** `sale`, và nằm cao hơn thanh điều hướng đủ để không che nút nào.

- [ ] **Step 1: Write the failing tests**

```kotlin
class NavigationTabsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()                                    // dùng host có store giả đã đăng nhập như các test màn hình khác
    @Test fun `four tabs and the app opens on sale`() {
        listOf("tab_sale", "tab_stock", "tab_debts", "tab_overview").forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
        rule.onNodeWithTag("sale_search").assertIsDisplayed()
    }
    @Test fun `assistant button is hidden on sale and shown on the other tabs`() {
        rule.onNodeWithTag("assistant_fab").assertDoesNotExist()
        listOf("tab_stock", "tab_debts", "tab_overview").forEach { rule.onNodeWithTag(it).performClick(); rule.onNodeWithTag("assistant_fab").assertIsDisplayed() }
    }
    @Test fun `lists are visible on arrival without pressing a button`() {
        rule.onNodeWithTag("tab_stock").performClick(); rule.onNodeWithTag("product_list").assertIsDisplayed()
        rule.onNodeWithTag("tab_debts").performClick(); rule.onNodeWithTag("party_list").assertIsDisplayed()
    }
}
class SaleTapBudgetTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private var taps = 0
    private fun tap(tag: String) { rule.onNodeWithTag(tag).performClick(); taps++ }
    @Test fun `two products with a quantity change and a sale take at most 8 taps`() {
        tap("row_p1"); tap("plus_p1"); tap("plus_p1")                                                // 3 m dây điện
        tap("row_p2")                                                                                // 1 ổ cắm
        tap("cart_bar"); tap("submit_sale")
        assertTrue("taps=$taps", taps <= 8)
        rule.onNodeWithText("Đã lưu hóa đơn", substring = true).assertIsDisplayed()
    }
}
```
(Cần dữ liệu mẫu p1, p2 trong host test. Dùng `InMemoryStore` qua Hilt test module như các test instrumented trước.)

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:connectedDebugAndroidTest --tests "*NavigationTabsTest" --tests "*SaleTapBudgetTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** thanh điều hướng bốn tab và ẩn nút trợ lý ở route `sale`. Gắn `testTag` đã dùng ở test: `tab_sale`, `tab_stock`, `tab_debts`, `tab_overview`, `sale_search`, `product_list`, `party_list`, `submit_sale`.

- [ ] **Step 4: Run, then measure by hand**

Run: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug` và lệnh ở Step 2.
Expected: toàn bộ PASS, APK build được.
Đo trên máy thật, ghi vào `docs/ux/phase4-verification.md`:
1. **Trước (bản cũ, nếu còn APK):** 5 người (người nhà) mỗi người lập 3 hóa đơn mẫu (1: 3 m dây + 1 ổ cắm; 2: 1 cuộn dây, ghi nợ cho khách có sẵn; 3: khách mới "Anh Tư" mua 2 hàng). Bấm giờ từng hóa đơn và đếm số chạm.
2. **Sau (bản mới):** cùng người, cùng việc, đổi thứ tự hóa đơn.
3. Bảng kết quả: giây trung bình mỗi hóa đơn, số chạm trung bình mỗi dòng, số lần phải quay lại sửa.
4. Mục tiêu: dưới 30 giây cho hóa đơn 3 dòng, thêm khách dưới 5 giây, thêm hàng mới dưới 15 giây, **ít nhất 3 trên 5 người nhanh hơn rõ rệt**. Không đạt thì ghi nhóm lỗi chính và dừng, không tuyên bố xong.
5. Ghi những gì chưa chạy được (ví dụ chưa có bản cũ để so) cho đúng sự thật.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(nav): four-tab navigation, assistant button off the sale tab, ux verification"
```

**Handoff gate:** chỉ bàn giao khi `docs/ux/phase4-verification.md` có số đo trước và sau, kết quả test, và danh sách việc chưa làm.

---

## Ngoài phạm vi

Ngưỡng tồn tối thiểu và bộ lọc "Sắp hết" (cần trường mới), quét mã vạch mới, in hóa đơn, phân quyền, trả hàng, hủy hóa đơn, giao diện tối, sắp xếp lại màn Tổng quan, đổi hệ thống màu hoặc phông chữ.

## Extension Log

| Ngày | Thay đổi | Lý do |
|---|---|---|
| 2026-12-08 | Bản đầu tiên của plan giai đoạn 4 (Task 35-42) | Người dùng báo luồng bán hàng, thêm khách, thêm nhà cung cấp rối; dữ liệu bị giấu sau nút |
| 2026-12-08 | Bộ lọc kho bỏ "Sắp hết" | Model chưa có ngưỡng tồn, thêm là đổi schema |
| 2026-12-08 | Hàng tạo nhanh đặt giá thợ và vãng lai bằng giá lẻ | Tránh lỗi `NoPrice` khi bán cho mức khác mà không đổi `PriceResolver` |
| 2026-12-09 | `CatalogFilter.apply` lọc thêm điều kiện khớp đủ mọi từ khóa sau khi gọi `ProductMatcher.search` | Giữ nguyên hành vi khớp từng phần của `ProductMatcher.search` (`ProductMatcherTest`), đồng thời tránh giữ hàng thừa trong lọc danh mục (`CatalogFilterTest`) |
| 2026-12-09 | `QuickAddResult<out T>` dùng chung với trường `item: T` cho cả `Customer` và `Supplier` | Tránh tách hai interface giống nhau ở Task 37 và Task 41 |

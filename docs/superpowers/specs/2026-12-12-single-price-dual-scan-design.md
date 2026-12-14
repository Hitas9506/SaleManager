# Thiết kế: Đơn giản hóa giá bán (1 giá) & Quét ảnh 2 chế độ (Bán hàng + Nhập hàng)

**Ngày:** 2026-12-12  
**Trạng thái:** Chờ người dùng duyệt  
**Tiêu chuẩn UI/UX:** `ui-ux-5-stack` + Zero-Defect Guardrails

---

## 1. Mục tiêu & Lý do (Intent & Why)

1. **Bán hàng đơn giản, trực tiếp:** Loại bỏ hoàn toàn 3 tab/nhóm giá (**Lẻ / Vãng lai / Thợ**) vì thực tế cửa hàng muốn bán theo 1 giá niêm yết chuẩn và chủ động điều chỉnh trực tiếp giá bán trong giỏ hàng khi cần bớt/tăng cho từng đơn.
2. **Mở rộng Quét ảnh AI thành 2 chế độ:**
   - **(a) Quét phiếu bán hàng:** Chụp/chọn ảnh phiếu viết tay → nhận diện mặt hàng, số lượng, đơn vị, tên khách → duyệt nhanh → nạp vào giỏ `SaleScreen`.
   - **(b) Quét hóa đơn nhập hàng:** Chụp/chọn ảnh hóa đơn/phiếu nhập từ nhà cung cấp → nhận diện nhà cung cấp, mặt hàng, số lượng, đơn vị, **đơn giá nhập** → duyệt nhanh (khớp kho hoặc tạo nhanh mặt hàng mới) → nạp vào `PurchaseScreen` để xác nhận thanh toán/công nợ rồi lưu.
3. **Redesign UI/UX theo `ui-ux-5-stack`:** Nâng cấp đồng bộ trải nghiệm cho các màn bị ảnh hưởng (`SaleScreen`, `CartSheet`, `SlipScanScreen`, `PurchaseScreen`, `ProductEditScreen`, `PartyQuickAddSheet`/`DebtsScreen`) theo phong cách Liquid Glass sạch, rõ ràng, phản hồi tức thì, không cắt chữ hay thừa chi tiết.

---

## 2. Phạm vi, Ràng buộc & Ngoài phạm vi

### Mục tiêu (Goals)
- Gỡ hoàn toàn UI và luồng chọn 3 mức giá (`Lẻ`, `Thợ`, `Vãng lai`) ở:
  - Màn Bán hàng & Giỏ hàng (`CartSheet`, gỡ `TierSegmented`).
  - Màn Thêm/Sửa sản phẩm (`ProductEditScreen`: 1 ô "Giá bán" cho mỗi đơn vị thay vì 3 mức giá).
  - Màn Khách hàng & Công nợ (`PartyQuickAddSheet`, `DebtsScreen`, `PartyListViewModel`: bỏ nhãn/chọn nhóm giá khách).
  - Màn Nhập bảng giá Excel (`PriceImportScreen`: bỏ chọn tier).
  - Trợ lý AI (`AssistantTools`: trả về 1 giá bán chuẩn).
- Nâng cấp chỉnh sửa giá trong giỏ hàng (`CartSheet`):
  - Chạm trực tiếp vào đơn giá từng dòng để sửa nhanh (hỗ trợ format VND tức thì, validation inline, nút "Khôi phục giá gốc" nếu đã sửa).
  - Hiển thị rõ giá gốc bị gạch ngang + nhãn nhỏ "Đã sửa giá" khi người bán điều chỉnh, và cảnh báo màu vàng rõ ràng nếu giá bán thấp hơn giá vốn.
- Quét ảnh 2 chế độ (`SlipMode.SALE` và `SlipMode.PURCHASE`):
  - Chuyển chế độ rõ ràng ngay đầu màn `SlipScanScreen` (segmented pill 2 mục: **Phiếu bán** | **Hóa đơn nhập**).
  - Nút camera giữa thanh điều hướng mở `SlipScanScreen` (mặc định `SALE`, đổi sang `PURCHASE` chỉ 1 chạm). Nút "Quét hóa đơn nhập" đặt thêm trên thanh tiêu đề của `PurchaseScreen` để mở thẳng ở chế độ `PURCHASE`.
  - Ở chế độ `PURCHASE`: duyệt từng dòng với Tên hàng (khớp kho hoặc **+ Tạo nhanh hàng mới**), Đơn vị, Số lượng, **Đơn giá nhập (VND)**; bấm "Nạp vào phiếu nhập" đẩy qua `PendingPurchaseLines` sang `PurchaseScreen`.
- Giữ nguyên toàn bộ ràng buộc cốt lõi của dự án:
  - Số lượng `Long` (đơn vị cơ sở), tiền `Long` (VND), không dùng `Double`/`Float`.
  - Bán hàng, nhập hàng, công nợ vẫn hoạt động offline bình thường (`WriteBatch` + idempotency).
  - Không thay đổi `firestore.rules`.

### Ngoài phạm vi (Non-goals / Anti-goals)
- **Không** tự động lưu phiếu nhập hay cộng tồn kho ngay khi AI quét xong — bắt buộc đi qua bước duyệt và bấm Lưu ở `PurchaseScreen`.
- **Không** thực hiện migration phá vỡ dữ liệu cũ trên Firestore.
- **Không** thêm dependency UI mới ngoài hệ thống hiện có (`Haze`, `Material3`, `HitasComponents`).

---

## 3. Các phương án đã cân nhắc (Approaches)

### A. Cách loại bỏ 3 mức giá (`PriceTier`)
- **Phương án 1 (Được chọn — Tương thích ngược):** Giữ `PriceTier.RETAIL` làm mức giá chuẩn duy nhất ở tầng dữ liệu/serialization (`Mappers.kt` vẫn đọc được dữ liệu cũ có `CONTRACTOR`/`WALK_IN`, ưu tiên rule `RETAIL` rồi fallback rule đầu tiên của đơn vị; mọi thao tác ghi mới chỉ lưu `RETAIL`). Gỡ toàn bộ chọn 3 tier ở UI và đơn giản hóa ViewModel/Domain dùng 1 giá bán mặc định.
  - *Ưu điểm:* Không lỗi dữ liệu đang có trên Firestore, không phải sửa `firestore.rules`, code gọn sạch.
- **Phương án 2 (Loại):** Xóa bỏ hẳn trường `tier` khỏi schema Firestore → cần script migrate toàn bộ dữ liệu sản phẩm/khách hàng/hóa đơn cũ, rủi ro cao.

### B. Luồng Quét hóa đơn nhập hàng (3b)
- **Cách A (Người dùng đã chọn):** Quét → Màn duyệt (`SlipScanScreen` chế độ `PURCHASE`) → Nạp vào `PurchaseScreen` (qua `PendingPurchaseLines`) → Kiểm tra nhà cung cấp, số tiền đã trả/công nợ → Bấm Lưu.
  - *Ưu điểm:* Đảm bảo nhập đúng số lượng, giá vốn, nhà cung cấp và công nợ; tái sử dụng toàn bộ `PurchaseBuilder`, idempotency và hỗ trợ offline.
- **Cách B (Loại):** Lưu phiếu nhập trực tiếp từ màn quét → nhanh hơn 1 bước nhưng thiếu kiểm tra công nợ/nhà cung cấp và dễ nhập nhầm.

---

## 4. Kiến trúc chi tiết

### 4.1. Đơn giản hóa giá bán (1 giá duy nhất)
- **Domain:**
  - `PriceResolver.price(product, unitId, tier = PriceTier.RETAIL)`: giữ mặc định `PriceTier.RETAIL`, fallback rule đầu tiên cùng `unitId` nếu sản phẩm cũ chưa có rule `RETAIL`.
  - `SaleViewModel`: bỏ `setTier(...)` khỏi UI flow, luôn dùng `PriceTier.RETAIL`, không tự đổi tier theo khách hàng. Giữ `overridePrice(index, newPrice)` hoạt động mượt, cho phép reset về `null` (giá gốc).
- **UI:**
  - `CartSheet`: bỏ khối "Loại khách hàng" + `TierSegmented`. Nâng cấp thẻ dòng hàng trong giỏ để chạm vào đơn giá mở hộp thoại/sheet sửa giá gọn theo theme app (validation tức thì, định dạng số phân cách nghìn `VndVisualTransformation`, 2 nút bằng nhau, có nút hoàn tác giá gốc).
  - `ProductEditScreen`: bỏ 3 tab chọn mức giá; mỗi đơn vị hiển thị 1 ô **Giá bán** rõ ràng ngay cạnh thông tin đơn vị.
  - `PartyQuickAddSheet` & `DebtsScreen`: bỏ lựa chọn và badge Lẻ/Thợ/Vãng lai.
  - `PriceImportScreen`: mặc định nhập vào giá bán chuẩn (`PriceTier.RETAIL`), bỏ bộ chọn tier.

### 4.2. Quét ảnh 2 chế độ (`SALE` & `PURCHASE`)
- **Domain (`domain/slip/`):**
  - Thêm `enum class SlipMode { SALE, PURCHASE }`.
  - `RawSlip`: thêm `supplierName: String = ""` (hoặc dùng chung `partyName`), `RawSlipLine`: thêm `unitCost: Long? = null`.
  - `ReviewLine`: thêm `unitCost: Long? = null`, `unitCostText: String = ""`, và `LineIssue.COST_MISSING` (chỉ kiểm tra ở chế độ `PURCHASE`).
  - `SlipExtractor.extract(jpeg: ByteArray, mode: SlipMode = SlipMode.SALE): Result<String>`.
  - `GeminiSlipExtractor`: có 2 system prompt riêng biệt:
    - `SALE`: như hiện tại (chỉ đọc tên hàng, số lượng, đơn vị, tên khách; không đọc giá).
    - `PURCHASE`: đọc thêm `supplierName` và `unitCost` (đơn giá nhập nguyên số VND, bỏ dấu phẩy/chấm; nếu hóa đơn chỉ ghi thành tiền và số lượng thì tính hoặc để rỗng cho người dùng nhập).
  - `SlipParser` & `SlipMatcher` & `SlipScanner`: nhận `mode: SlipMode`, parse và map `unitCost` khi `mode == PURCHASE` (fallback về `product.avgCostBase * unit.factor` nếu có trong kho và hóa đơn không ghi rõ giá, kèm cờ `NEEDS_REVIEW` để người dùng xác nhận).
- **Feature & Navigation:**
  - Tạo `PendingPurchaseLines` (`@Singleton`, tương tự `PendingSaleLines`) chứa `lines: List<PurchaseDraftLine>` và `supplierName: String`.
  - `PurchaseViewModel`: thêm `loadLines(lines: List<PurchaseDraftLine>, supplierName: String)`:
    - Gộp các dòng cùng `(productId, unitId)` (cộng dồn `qtyBase`, giữ `unitCost` mới nhất hợp lệ).
    - Nếu `supplierName` không rỗng, tự động khớp nhà cung cấp bằng `PartyMatcher` và điền sẵn vào ô tìm nhà cung cấp (nếu khớp 1 nhà cung cấp rõ ràng thì chọn sẵn).
  - `SlipScanViewModel`:
    - Giữ `mode: SlipMode` trong state (có thể chuyển đổi trước khi chụp/chọn ảnh).
    - Ở chế độ `PURCHASE`: thêm `setUnitCostText(index, text)` và `createQuickProduct(index, name, unitName, costPerUnit)` để tạo nhanh mặt hàng mới vào `ProductRepository` nếu hóa đơn nhập có hàng chưa từng bán trước đây.
    - Thêm `loadIntoPurchase(): Boolean` đẩy kết quả sang `PendingPurchaseLines`.
  - `Navigation.kt`: route `scan?mode={mode}` (giữ tương thích `sale/scan`), điều hướng sau khi duyệt xong:
    - `SALE` → tab `sale` (nạp vào giỏ hàng).
    - `PURCHASE` → màn `purchase` (nạp vào phiếu nhập).

### 4.3. Thiết kế UI/UX theo `ui-ux-5-stack`
- **Bước 1 (Impeccable):** Bỏ sạch các thành phần thừa (3 tab loại khách, badge tier), tập trung 1 luồng chính mỗi màn: Bán hàng = tìm/chạm thêm → mở giỏ sửa giá nếu cần → thu tiền; Quét = chọn loại phiếu → chụp/chọn ảnh → duyệt gọn → nạp.
- **Bước 2 (Frontend Design):** Chỉ dùng token trong `HitasColors` và `GlassTokens`, không hardcode màu; phân biệt rõ 4 trạng thái Idle / Scanning / Review / Error trên `SlipScanScreen`.
- **Bước 3 (Taste Skill):** Dùng `GlassSurface` cho thanh chuyển chế độ quét (`Phiếu bán | Hóa đơn nhập`), thẻ tóm tắt giỏ và nút nổi; giữ form nhập số tiền/đơn giá trên nền sạch tương phản cao (>= 4.5:1) để dễ nhập nhanh.
- **Bước 4 (UI UX Pro Max):**
  - Nhãn đặt ngay trên ô nhập, khoảng cách nhóm rõ ràng, hint đi thẳng vào định dạng (`250.000`).
  - Inline validation tức thì khi sửa giá bán / giá nhập / số lượng.
  - Trạng thái dòng quét trực quan bằng chấm màu nhỏ: Xanh lá (khớp rõ), Vàng (cần kiểm tra lại giá/đơn vị/hàng), Đỏ (chưa khớp kho — hiện ngay nút "Chọn hàng" / "+ Tạo mới").
- **Bước 5 (Emil's Skills):**
  - Chuyển chế độ `Phiếu bán | Hóa đơn nhập` dùng animation mượt, có thể ngắt (interruptible).
  - Vuốt xóa dòng trong giỏ hàng & danh sách quét dùng `SwipeDeleteRow` (nền đỏ + icon thùng rác kiểu Gmail) kèm xác nhận và snackbar **Hoàn tác 5 giây** đúng màu ngữ nghĩa.

---

## 5. Chiến lược kiểm thử (Verification Plan)

1. **Unit tests (`./gradlew.bat :app:testDebugUnitTest`):**
   - Cập nhật test `SaleViewModelTest`, `ProductEditViewModelTest`, `PartyListViewModelTest`, `PartyQuickAddViewModelTest`, `PriceImportViewModelTest` theo quy tắc 1 giá bán.
   - Bổ sung test cho `SlipParserTest` (parse `supplierName` & `unitCost`), `SlipMatcherTest` & `SlipScannerTest` (chế độ `PURCHASE`), `SlipScanViewModelTest` (đổi mode, sửa giá nhập, tạo nhanh hàng, nạp phiếu nhập), `PurchaseViewModelTest` (`loadLines` gộp dòng & khớp nhà cung cấp).
2. **Build & Compile (`./gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug`):**
   - Xác nhận 0 lỗi biên dịch ở cả main và androidTest, tạo APK debug thành công.

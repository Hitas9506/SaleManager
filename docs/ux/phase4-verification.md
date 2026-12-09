# Phase 4 UX Verification — Luồng thao tác nhanh (M16–M18 / Mốc U)

Ngày cập nhật: 2026-12-09  
Nhánh: `main`

## 1. Các commit giai đoạn 4 (Task 35–42)

- **M16 (Bán hàng 1–2 chạm):**
  - Task 35 (`caf61be`): `TextFold`, `CatalogFilter`, `DefaultUnit`, tái sử dụng ở `ProductMatcher` & `SlipMatcher`.
  - Task 36 (`1fd50d5`): `SaleViewModel` (danh mục hiển thị sẵn, `tap`, `step`, `setLineUnit`, tìm/lọc, giữ `pendingNumber`).
  - Task 37 (`7194a0b`): `PartyMatcher`, `QuickAddResult<T>`, tìm/thêm nhanh khách & bật/tắt ghi nợ trong `SaleViewModel`.
  - Task 38 (`3a69765`): `SaleScreen`, `CatalogRow`, `CartBar`, `CustomerPicker`, `CartSheet`, `TierSegmented`, `SaleErrorText`, ẩn `AssistantFab` tại `sale`.
- **M17 (Kho & Công nợ dạng danh sách):**
  - Task 39 (`f07665f`): `TierPricing`, `UnitTemplate`, `ProductListViewModel`, `ProductListScreen`, `ProductQuickAddSheet`, `ProductEditViewModel` 3 mức giá & `updateDetails`.
  - Task 40 (`ec22423`): `PayPresets`, `PartyListViewModel`, `PartyQuickAddViewModel`, `QuickPayViewModel`, `DebtsScreen`, `PartyQuickAddSheet`, `PaySheet`, `PartyDetailViewModel.presets`, lối vào nhập bảng giá từ NCC.
- **M18 (Nhập hàng nhanh & 4 tab + nút camera giữa):**
  - Task 41 (`41d7ac9`): `PurchaseViewModel` (`tap`, `step`, `setCost`, `quickAddSupplier`), `PurchaseScreen`.
  - Task 42 (commit hiện tại): `FourTabCameraNavBar`, `Navigation.kt` 4 tab (`sale`, `stock`, `debts`, `overview`) + nút camera giữa (`nav_camera_button`), ẩn `AssistantFab` ở `sale`, tag màn import, `NavigationTabsTest`, `SaleTapBudgetTest`, tài liệu kiểm chứng này.

## 2. Kết quả kiểm thử tự động & build

| Hạng mục | Lệnh chạy | Kết quả thực tế |
|---|---|---|
| Unit tests toàn app | `$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot" ; .\gradlew.bat :app:testDebugUnitTest --no-parallel` | **PASS** (`BUILD SUCCESSFUL`): 59 suites, 252 tests, 0 failures, 0 errors, 0 skipped. Không sửa hoặc bỏ qua test cũ (`ProductMatcherTest`, `SlipMatcherTest`, `ProductEditViewModelTest`, `PurchaseViewModelTest`, `PartiesViewModelTest` đều xanh). |
| Biên dịch `androidTest` | `.\gradlew.bat :app:compileDebugAndroidTestKotlin --no-parallel` | **PASS** (`BUILD SUCCESSFUL`), gồm `SaleUiTest`, `ProductQuickAddTest`, `NavigationTabsTest`, `SaleTapBudgetTest`. |
| Build APK debug | `.\gradlew.bat :app:assembleDebug --no-parallel` | **PASS** (`BUILD SUCCESSFUL`): [app-debug.apk](file:///E:/HitasShop/app/build/outputs/apk/debug/app-debug.apk) (`17.604.246` bytes, tạo lúc 2026-12-09 14:26:55). |
| Kiểm tra diff lõi & theme | `git diff --stat caf61be~1` | **ĐẠT**: không sửa `domain/model/Models.kt`, `Money.kt`, `PriceResolver.kt`, `SaleBuilder.kt`, `PurchaseBuilder.kt`, `Quantities.kt`, `Report.kt`, `domain/repo/Repositories.kt`, `data/**`, `firestore.rules`, `firebase.json`, `ui/theme/**`, hay `ui/components/HitasComponents.kt`. |

## 3. Kết quả chạy Compose UI `androidTest` trên thiết bị thật

> [!WARNING]
> **Chưa chạy pass trên thiết bị thật** — không được tính là đạt cho UI instrumentation.

- Lệnh đã chạy cho M18:
  `.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.hitasshop.feature.NavigationTabsTest,com.example.hitasshop.feature.sale.SaleTapBudgetTest" --no-parallel`
- **`CPH2797 - 17` (Android 17):** 6/6 test (`NavigationTabsTest` 5 test + `SaleTapBudgetTest` 1 test) fail ngay tại `androidx.test.espresso.Espresso.onIdle(Espresso.java:18)` với lỗi:
  `java.lang.NoSuchMethodException: android.hardware.input.InputManager.getInstance []`.  
  Cùng nguyên nhân đã ghi nhận ở `SaleUiTest` (4/4 fail) và `ProductQuickAddTest` (1/1 fail): Espresso đóng gói cùng Compose BOM `2024.12.01` dùng reflection gọi `InputManager.getInstance()` vốn bị gỡ/đổi trên Android 17 (ràng buộc giai đoạn 4 không nâng/thêm dependency UI).
- **`23021RAAEG - 15` (Android 15):** lần chạy M18 không cài được APK kiểm thử lên máy (`INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` do chưa bấm xác nhận cài đặt qua USB trên máy).

## 4. Phân tích ngân sách số chạm (tĩnh theo code)

Theo đường dẫn thao tác trong [SaleTapBudgetTest.kt](file:///E:/HitasShop/app/src/androidTest/java/com/example/hitasshop/feature/sale/SaleTapBudgetTest.kt) và [SaleScreen.kt](file:///E:/HitasShop/app/src/main/java/com/example/hitasshop/feature/sale/SaleScreen.kt):
1. Chạm `row_p1` (+1 Dây điện theo đơn vị mặc định `m`) — **1 chạm**
2. Chạm `plus_p1` (+1 → `2 m`) — **2 chạm**
3. Chạm `plus_p1` (+1 → `3 m`) — **3 chạm**
4. Chạm `row_p2` (+1 Ổ cắm đôi) — **4 chạm**
5. Chạm `cart_bar` (mở giỏ hàng) — **5 chạm**
6. Chạm `submit_sale` (lưu hóa đơn tiền mặt) — **6 chạm** (≤ 8 chạm theo mục tiêu).

## 5. Đo thời gian trước / sau trên người dùng thật (5 người × 3 hóa đơn)

- **Trạng thái: Chưa chạy.**
- **Lý do:** chưa có buổi đo tay trực tiếp với 5 người và chưa có APK bản cũ để bấm giờ so sánh song song.
- **Việc cần làm khi chạy đo tay trên thiết bị Android ≤ 15/16 hoặc sau khi cho phép cài APK trên `23021RAAEG`:**
  1. Cài bản cũ (nếu có APK lưu trước) cho 5 người thực hiện 3 hóa đơn mẫu (3 m dây + 1 ổ cắm; 1 cuộn dây ghi nợ khách sẵn; khách mới "Anh Tư" mua 2 hàng), ghi giây trung bình & số chạm.
  2. Cài bản mới ([app-debug.apk](file:///E:/HitasShop/app/build/outputs/apk/debug/app-debug.apk)) với thứ tự hóa đơn đảo ngược, kiểm tra các ngưỡng: hóa đơn 3 dòng `< 30 giây`, thêm khách `< 5 giây`, thêm hàng `< 15 giây`, ít nhất 3/5 người nhanh hơn rõ rệt.
  3. Chạy lại `NavigationTabsTest`, `SaleTapBudgetTest`, `SaleUiTest`, `ProductQuickAddTest` trên thiết bị Android 15 (`23021RAAEG`) sau khi bật/chấp nhận "Install via USB" để xác minh UI instrumentation trực tiếp.

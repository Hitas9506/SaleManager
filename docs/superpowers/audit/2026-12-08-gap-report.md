# Gap Audit Report — Master Completion Plan

**Ngày kiểm kê:** 2026-12-09  
**Nguồn kế hoạch:** `docs/2026-12-08-master-completion.md` (ghi chú: đường dẫn thực tế nằm ở `docs/2026-12-08-master-completion.md`, không nằm trong `docs/superpowers/plans/`).

---

## Step 1: Bảng kiểm kê code so với tài liệu

| Hạng mục | Lệnh đã chạy (tại `e:\HitasShop`) | Kết quả thực tế | ĐÃ CÓ / THIẾU |
|---|---|---|---|
| Commit hóa đơn bằng batch | `git grep -n "runTransaction" -- app/src/main/java/com/example/hitasshop/data/firestore` | 4 dòng tại `FirestoreRepositories.kt:205,207,245,247` (`commit` của Sale và Purchase vẫn dùng `runTransaction`) | **THIẾU** |
| `CommitResult` | `git grep -n "CommitResult" -- app/src/main` | 0 kết quả (`SaleRepository.commit` và `PurchaseRepository.commit` vẫn trả `Unit`) | **THIẾU** |
| Khóa ổn định (`paymentId`) | `git grep -n "paymentId" -- app/src/main` | 0 kết quả (`PaymentRepository.record` chưa có `paymentId`) | **THIẾU** |
| Sửa hồ sơ an toàn (`updateDetails` / `updateProfile`) | `git grep -n -E "updateDetails\|updateProfile" -- app/src/main` | 0 kết quả | **THIẾU** |
| Khoảng ngày (`class DateRange`) | `git grep -n "class DateRange" -- app/src/main` | 0 kết quả | **THIẾU** |
| Cắt báo cáo (`limit(1000)` / `MAX_REPORT_ITEMS`) | `git grep -n -E "limit\(1000\)\|MAX_REPORT_ITEMS" -- app/src/main` | 2 dòng tại `FirestoreRepositories.kt:234,269` (`.limit(1000)` vẫn còn trên `observeSalesBetween` và `observePurchasesBetween`) | **THIẾU** |
| Import (`ImportValidator` / `importId`) | `git grep -n -E "ImportValidator\|importId" -- app/src/main` | 0 kết quả | **THIẾU** |
| Trợ lý (`AssistantFailure` / `fun refund`) | `git grep -n -E "AssistantFailure\|fun refund" -- app/src/main` | 0 kết quả | **THIẾU** |
| Quét phiếu & lọc hàng (`aliases` / `SlipScanner` / `TextFold` / `CatalogFilter`) | `git grep -n -E "aliases\|SlipScanner\|TextFold\|CatalogFilter" -- app/src/main` | 0 kết quả cho cả 4 tên (`aliases`, `SlipScanner`, `TextFold`, `CatalogFilter`) | **THIẾU** |
| Placeholder & tài khoản cứng | `git grep -n -E "Coming Soon\|navigate to reports\|demo123\|test123\|QUICK_EMAIL\|QUICK_PASSWORD" -- app/src/main` | Không có `Coming Soon` / `navigate to reports` / `demo123` / `test123`; nhưng có hằng `QUICK_EMAIL` và `QUICK_PASSWORD` viết cứng tại `LoginScreen.kt:22-23,50` | **THIẾU** |
| Tag camera (`nav_camera_button`) | `git grep -n "nav_camera_button" -- app/src` | Có ở cả `HitasComponents.kt:503` và `FloatingNavBarTest.kt:59` (trong working tree chưa commit) | **ĐÃ CÓ** (chưa commit) |
| Thay đổi chưa commit | `git status --short` | 8 file modified + 5 mục untracked (chi tiết bên dưới) | Đã ghi nhận |

---

## Chi tiết thay đổi chưa commit & worktree hiện có

8 file đang modified trong working tree (bao gồm 4 file sửa tay ban đầu và 4 file hoàn thiện UI/test tiếp nối):
- `app/src/main/java/com/example/hitasshop/feature/catalog/ProductListScreen.kt` (187 dòng đổi — bố cục Liquid Glass với `Haze`, `GlassCircleButton`, `SearchField`, `FilterChip`)
- `app/src/main/java/com/example/hitasshop/feature/dashboard/DashboardScreen.kt` (107 dòng đổi — hero card gradient, `hazeSource`, đã bổ sung `import androidx.compose.ui.graphics.Brush`)
- `app/src/main/java/com/example/hitasshop/feature/sale/SaleScreen.kt` (125 dòng đổi — thanh giỏ & control theo Liquid Glass)
- `app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt` (468 dòng đổi — `HitasCard` dùng `GlassSurface`, `SearchField` hỗ trợ `isGlass`, nút giữa `nav_camera_button`)
- `app/src/main/java/com/example/hitasshop/feature/parties/PartiesScreen.kt` (40 dòng đổi — `SegmentTab` chưa chọn dùng `GlassSurface`)
- `app/src/main/java/com/example/hitasshop/ui/theme/Color.kt` (12 dòng đổi — bảng màu nền kem `#F5F0E6`, `Surface` `#FFFCF5`, `Border` `#D8D0C3`, `GlassFallbackSurface` `#FFFCF5`)
- `app/src/main/java/com/example/hitasshop/ui/theme/GlassTokens.kt` (2 dòng đổi — `NeutralGlassBackground` kem trong suốt)
- `app/src/androidTest/java/com/example/hitasshop/ui/components/FloatingNavBarTest.kt` (16 dòng đổi — test `centerCameraButton_invokesCameraCallback`)

5 mục untracked tại root:
- `docs/2026-12-08-fast-flows-ux.md`
- `docs/2026-12-08-master-completion.md`
- `docs/superpowers/plans/2026-12-08-cream-camera-ui.md`
- `docs/superpowers/plans/2026-12-08-liquid-glass-ui-completion.md`
- `docs/superpowers/specs/`

Lưu ý worktree cũ còn tồn tại trong repo:
- `E:/HitasShop/.worktrees/phase3-hardening` (nhánh `feat/phase3-hardening` ở `3a3e003`)
- `E:/HitasShop-phase3-hardening` (nhánh `phase3-hardening` ở `fd8ccb1`)

---

## Step 2: Kết quả build & unit test nền

- **Lệnh chạy:** `./gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest --no-parallel --console=plain`
- **Kết quả:** `BUILD SUCCESSFUL in 2m` (31 actionable tasks: 13 executed, 18 up-to-date), 0 lỗi compile, 0 test fail.
- **Ghi chú:** Lỗi thiếu `import Brush` ở `DashboardScreen.kt` đã được khắc phục trước đó trong working tree. Còn 2 warning không chặn: `DashboardScreen.kt:169` (`Icons.Filled.List` deprecated) và `SaleScreen.kt:228` (`Condition is always 'true'`).

---

## Môi trường & điểm đang bị chặn bởi đầu vào

1. **Thiết bị Android / Emulator (`adb devices`):** Trống (không có thiết bị kết nối) → các bài test `connectedDebugAndroidTest` hiện chưa thể chạy.
2. **Firebase Emulator / Rules tests:** Máy đang chạy OpenJDK `17.0.20.1` với `firebase-tools` `15.38.0`. Firestore Emulator yêu cầu Java 21+ → lệnh `firebase emulators:exec --only firestore "npm run test:rules"` hiện bị chặn bởi phiên bản JDK.
3. **Bộ phiếu mẫu Gói 5 (`app/src/androidTest/assets/slips/`):** Thư mục chưa tồn tại → chặn Task 5.1–5.3.
4. **Thông tin đăng nhập cứng trong `LoginScreen.kt`:** Cần xóa `QUICK_EMAIL`/`QUICK_PASSWORD` khỏi source và người dùng đổi mật khẩu tài khoản trong Firebase Console ở Task 1.3 Step 5.

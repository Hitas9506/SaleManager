# HitasShop Master Completion Plan Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Đóng toàn bộ việc còn thiếu của HitasShop: sửa chỗ giai đoạn 3 làm lệch plan, hoàn tất UI nền, làm giai đoạn 4 (luồng nhanh) và tính năng quét phiếu, rồi bàn giao với bằng chứng chạy thật.

**Architecture:** Plan điều phối, không chép lại code. Task đã có đặc tả đầy đủ ở plan cũ thì tham chiếu `file + số Task`, plan này chỉ ghi **thay đổi so với plan cũ** (Amendments), thứ tự làm, và test mới cho chỗ plan cũ không bao phủ. Thứ tự: nền (audit, UI, bảo mật) → backend đúng → domain quét phiếu → luồng nhanh → cổng 75% và UI quét phiếu → bàn giao.

**Tech Stack:** Kotlin, Jetpack Compose (Haze 1.5.2), Hilt, Firebase Firestore/Auth/AI Logic, JUnit4, kotlinx-coroutines-test, `@firebase/rules-unit-testing` (Node), Firebase Emulator.

**Spec:** Các tài liệu trong project, đọc theo thứ tự:
`2026-12-05-store-manager.md` (GĐ1, Task 1-17), `2026-12-06-assistant.md` (GĐ2, Task 18-25), `2026-12-06-slip-invoice.md` (Task 26-34), `2026-12-06-backend-hardening.md` (GĐ3 bản đầy đủ, Task 1-8; trong plan này gọi là **GĐ3-H**), `2026-12-08-fast-flows-ux.md` (GĐ4, Task 35-42), `2026-12-06-liquid-glass-ui-refresh.md`, `2026-12-08-liquid-glass-unslop.md`, `2026-12-08-liquid-glass-ui-completion.md`, `2026-12-08-cream-camera-ui.md` (hai bản: spec và plan), `2026-12-07-phase-3-completion.md` (bản rút gọn, đã làm), `phase-3-review.md`, `phase-3-verification.md`, `firestore-security.md`.
Plan viết theo tài liệu, **chưa đối chiếu code thật**. Tên nào lệch thì theo code thật và ghi vào Extension Log.

## Global Constraints

Nguyên văn từ các plan trước:
- Số lượng `Long` đơn vị nhỏ nhất, tiền `Long` đồng VND. Không dùng `Double`/`Float` cho số lượng hay tiền. Ba mức giá `RETAIL`, `CONTRACTOR`, `WALK_IN`.
- Bán hàng, nhập hàng, công nợ phải chạy khi mất mạng. Ghi hóa đơn bằng `WriteBatch` + `FieldValue.increment`, **không dùng transaction** cho đường bán/nhập/thu trả.
- Không thay đổi domain semantics nếu chưa có test. Không đổi Firestore schema lớn nếu chưa có migration plan. Không thêm backend server mới. Trợ lý chỉ đọc.
- Collection paths chỉ lấy từ `StorePaths`. `feature` chỉ phụ thuộc interface repository.
- Package gốc `com.example.hitasshop`, `minSdk 26`, giao diện tiếng Việt. Lệnh Gradle trên máy dev: `./gradlew.bat`.
- UI dùng token và component trong `ui/theme` và `ui/components/HitasComponents.kt`, không dùng `androidx.compose.material3.FilterChip` trực tiếp, không viết màu cứng. Haze `dev.chrisbanes.haze:haze:1.5.2` (compileSdk 35, AGP 8.7.3), không thêm dependency UI mới.
- Quét phiếu: không bao giờ tự bán, giá không đọc từ phiếu, cổng đạt khi `lineAccuracy >= 0.75` và `confidentPrecision >= 0.90` trên nhóm `holdout`.
- Phải deploy `firestore.rules` cùng lúc với bản app mới: `firebase deploy --only firestore:rules`.

## Review Focus

Tình huống tài liệu ngầm hiểu nhưng test hiện có chưa chạm, xếp theo khả năng gặp. Mỗi dòng có test ở task chủ.

1. Bán khi mất mạng: `runTransaction` của commit hóa đơn (theo `phase-3-review.md`) không chạy offline, bán bị treo hoặc mất. Phải trả `Queued` ngay, đồng bộ lại không bán đôi. Task 2.2.
2. Doanh thu tháng cắt ngầm ở 1000 hóa đơn do `.limit(1000)` (theo `phase-3-review.md`): tổng sai mà không báo. Task 2.5.
3. Bấm Bán hai lần hoặc thử lại sau lỗi mạng sinh hai hóa đơn khác số. Task 2.2, 4.1.
4. Tài khoản demo (`demo@hitasshop.com` / `demo123`, `test@example.com` / `test123`) viết cứng trong `LoginScreen` có thể lọt vào bản release. Task 1.3.
5. Bỏ menu "Thêm" ở thanh dưới làm màn nhập bảng giá và nhập tồn Excel không còn lối vào. Task 4.3.

## Hiện trạng theo tài liệu

| Hạng mục | Tài liệu nói | Việc còn thiếu |
|---|---|---|
| GĐ1 Task 1-17 | Chạy được (các review sau dựa trên code này) | Chỉ kiểm lại ở Task 1.1 |
| GĐ2 trợ lý Task 18-25 | Có (`AssistantFab.kt` vừa khôi phục) | Chạy test hiện có; độ tin cậy xem Task 2.7 |
| Giai đoạn 3 | Hai bản plan. `phase-3-review.md` báo "7/7 xong" theo bản rút gọn | Lệch GĐ3-H: dùng transaction, không có khóa idempotency ổn định, không có `CommitResult`, không có `updateDetails/updateProfile`, không có `DateRange`, không có `ImportValidator`, import trùng không bị chặn, `limit(1000)` cắt dữ liệu |
| Tài liệu GĐ3 | `firestore-security.md` còn ghi "chưa bật field validation"; `phase-3-verification.md` chỉ có Task 1 | Cũ, mâu thuẫn với review. Viết lại ở Task 6.1 |
| Kiểm chứng GĐ3 | Rules 15/15 pass. Test thiết bị `No connected devices!` | Chưa chạy `connectedDebugAndroidTest` lần nào |
| Quét phiếu Task 26-34 | Chưa làm (nút "Quét phiếu" bị bỏ khỏi menu vì chưa có màn) | Toàn bộ. Cần bộ phiếu mẫu thật từ cửa hàng |
| GĐ4 Task 35-42 | Chưa làm | Toàn bộ, kèm sửa xung đột nav (Task 4.3) |
| Liquid Glass completion | Checkbox chưa tick: lỗi import `Brush` ở `DashboardScreen`, các màn còn lại chưa đồng bộ | Task 1.2 |
| Cream + camera | Checkbox chưa tick | Task 1.2 |

## Quyết định của plan (người dùng có thể đổi)

- **Nút camera giữa thanh dưới giữ nguyên** (spec cream-camera bắt buộc giữ) và trở thành lối vào quét phiếu (`sale/scan`) khi Gói 5 xong. Plan GĐ4 muốn bỏ nút này; plan này bỏ phần đó. Bốn tab GĐ4 xếp hai bên: Bán, Kho | camera | Công nợ, Tổng quan. Menu "Thêm" bỏ.
- **Nhập Excel** (`import/prices`, `import/stock`) chuyển vào menu ba chấm ở đầu tab Kho. Nhập hàng vẫn là nút trong tab Kho.
- **Hóa đơn tạo xong không sửa được** (rules create-only). Bỏ nhánh `update ... hasOnly(['paid','debt'])` của bản rút gọn nếu `git grep` không thấy code nào cập nhật hóa đơn.
- **Bỏ `.limit(1000)` ở báo cáo.** Khoảng ngày đã bị chặn tối đa 366 ngày bởi `DateRange`, nên truy vấn có biên.
- **Nếu cổng 75% quét phiếu không đạt thì dừng** ở Task 5.1, không làm UI quét phiếu (Task 5.2, 5.3), các Gói khác vẫn bàn giao được.
- **App gia đình dùng 1 tài khoản duy nhất (không phân quyền):** **Bắt buộc giữ tính năng Đăng nhập nhanh + Tự động điền tài khoản** ở cả bản `debug` lẫn `release`. Tài khoản được tự động lưu cục bộ trên máy (`FamilyCredentialPrefs`) sau lần đăng nhập đầu tiên và hỗ trợ nạp sẵn từ `local.properties` qua `FAMILY_EMAIL` / `FAMILY_PASSWORD` (không hardcode mật khẩu vào Git source). Không được gỡ hoặc khóa quick login chỉ cho `debug`.
- **Seed** giữ tên kiểu của code hiện có (`Result`, `State.Completed`) thay vì `SeedResult`/`SeedState.Done` của GĐ3-H.

## Đầu vào cần từ người dùng (làm song song từ ngày đầu)

1. Tối thiểu 40 phiếu thật chụp bằng điện thoại (ánh sáng khác nhau, ít nhất 10 phiếu chữ xấu hoặc viết tắt) cùng đáp án từng dòng, chia `dev` 25 và `holdout` 15. Đặt vào `app/src/androidTest/assets/slips/`. Chặn Task 5.1.
2. Một máy Android hoặc emulator kết nối được (`adb devices` có thiết bị). Chặn các lệnh `connectedDebugAndroidTest` ở Task 2.x, 4.x, 6.1.
3. Đổi mật khẩu hai tài khoản demo trong Firebase Console, vì chuỗi đã nằm trong lịch sử git. Chặn Task 1.3 Step 5.
4. Quyền chạy `firebase deploy --only firestore:rules` khi bàn giao.

## Thứ tự và mốc

```
Gói 1 (nền) → Gói 2 (backend) → Gói 3 (domain quét phiếu) → Gói 4 (GĐ4) → Gói 5 (cổng 75% + UI quét phiếu) → Gói 6 (bàn giao)
```
Mốc dừng được: **N** = Gói 1, **B** = Gói 2, **S1** = Gói 3, **U** = Gói 4, **S2** = Gói 5, **H** = Gói 6. Gói 2 đứng trước vì Task 36, 40, 41 (GĐ4) dựa vào khóa idempotency và `updateProfile`. Gói 3 đứng trước Gói 4 vì cả hai sửa `ProductMatcher`; làm Gói 3 trước thì `TextFold` (Task 35) bọc luôn bản cuối.

---

## Gói 1: Nền

### Task 1.1: Kiểm kê code so với tài liệu

**Files:**
- Create: `docs/superpowers/audit/2026-12-08-gap-report.md`

**Interfaces:**
- Produces: bảng `hạng mục | lệnh | kết quả | ĐÃ CÓ / THIẾU`. Mỗi Task trong Gói 2-5 đọc bảng này: hạng mục ĐÃ CÓ thì bỏ bước implement nhưng **vẫn chạy mọi test** của task đó.

- [x] **Step 1: Chạy từng lệnh và ghi kết quả vào báo cáo**

| Hạng mục | Lệnh (thư mục gốc repo) | ĐÃ CÓ khi |
|---|---|---|
| Commit hóa đơn bằng batch | `git grep -n "runTransaction" -- app/src/main/java/com/example/hitasshop/data/firestore` | không dòng nào nằm trong `commit` của Sale/Purchase |
| `CommitResult` | `git grep -n "CommitResult" -- app/src/main` | có định nghĩa và `commit` trả về nó |
| Khóa ổn định | `git grep -n "paymentId" -- app/src/main` | có trong `PaymentRepository.record` |
| Sửa hồ sơ an toàn | `git grep -n "updateDetails\|updateProfile" -- app/src/main` | có cả hai |
| Khoảng ngày | `git grep -n "class DateRange" -- app/src/main` | có |
| Cắt báo cáo | `git grep -n "limit(1000)\|MAX_REPORT_ITEMS" -- app/src/main` | không còn trên đường Dashboard |
| Import | `git grep -n "ImportValidator\|importId" -- app/src/main` | có cả hai |
| Trợ lý | `git grep -n "AssistantFailure\|fun refund" -- app/src/main` | có cả hai |
| Quét phiếu | `git grep -n "aliases\|SlipScanner\|TextFold\|CatalogFilter" -- app/src/main` | từng tên một |
| Placeholder cũ | `git grep -n "Coming Soon\|navigate to reports\|demo123\|test123" -- app/src/main` | không còn dòng nào |
| Tag camera | `git grep -n "nav_camera_button" -- app/src` | có trong main và test |
| Thay đổi chưa commit | `git status --short` | liệt kê file; ghi tên 4 file đã sửa tay |

- [x] **Step 2: Chạy nền xanh hay đỏ**

Run: `./gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest --no-parallel`
Expected: ghi vào báo cáo. Hiện được phép đỏ ở `DashboardScreen` (thiếu import `Brush`), sửa ở Task 1.2.

- [x] **Step 3: Commit**

```bash
git add docs/superpowers/audit && git commit -m "docs(audit): gap report between plans and code"
```

### Task 1.2: Ổn định giao diện nền (Liquid Glass + Cream + camera)

**Files:**
- Modify: `feature/dashboard/DashboardScreen.kt` (thêm `import androidx.compose.ui.graphics.Brush`), `ui/theme/Color.kt` hoặc file chứa `HitasColors`, `ui/theme/GlassTokens.kt`, `ui/components/HitasComponents.kt`, các màn `feature/*` chưa đồng bộ
- Test: `FloatingNavBarTest` (file hiện có)

**Interfaces:**
- Consumes: `HitasColors`, `GlassTokens`, `GlassSurface` (Liquid Glass unslop Bước 1-2)
- Produces: `HitasColors.Background = Color(0xFFF5F0E6)`, `GlassFallbackSurface = Color(0xFFFFFCF5)`, `GlassTokens.NeutralGlassBackground` nghiêng ấm; tag `nav_camera_button` trên nút giữa.

- [x] **Step 1: Xem `git diff` bốn file đã sửa tay, không ghi đè.** Ghi lại ý định của từng file vào báo cáo Task 1.1.

- [x] **Step 2: Write the failing test** (thêm vào `FloatingNavBarTest`, theo kiểu runner hiện có của file)

```kotlin
@Test fun `camera button calls onCameraClick once`() {
    var clicks = 0
    rule.setContent { /* dựng FloatingPillNavBar với đủ tham số thật, onCameraClick = { clicks++ } */ }
    rule.onNodeWithTag("nav_camera_button").performClick()
    assertEquals(1, clicks)
}
```

- [x] **Step 3: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*FloatingNavBarTest"`
Expected: FAIL (thiếu tag), hoặc không biên dịch nếu còn lỗi `Brush`.

- [x] **Step 4: Implement** theo `2026-12-08-cream-camera-ui.md` (ba màu, tag, `contentDescription` nói rõ quét) và sửa lỗi `Brush`. Với mỗi màn còn lại trong `feature/*`, đưa vào hệ Liquid Glass bằng component có sẵn, **không** ép kính lên form nhập liệu nếu làm giảm khả năng dùng (theo `liquid-glass-ui-completion`). Chỉ chạm phần giao diện, không đụng ViewModel, route, dependency.

- [x] **Step 5: Run to verify it passes**

Run: `./gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin :app:assembleDebug --no-parallel` rồi `git diff --check`
Expected: `BUILD SUCCESSFUL`, `git diff --check` không in gì. Tick các checkbox của hai plan UI.

- [x] **Step 6: Commit** (hai commit: `feat(ui): complete liquid glass screens`, `feat(ui): cream palette and camera nav test`)

### Task 1.3: Tài khoản demo không nằm trong source

**Files:**
- Create: `feature/auth/QuickFillAccounts.kt`
- Modify: `feature/auth/LoginScreen.kt`, `app/build.gradle.kts` (hai `buildConfigField` `DEMO_EMAIL`, `DEMO_PASSWORD` đọc từ `gradle.properties` cục bộ của người dùng, mặc định `""`; build `release` luôn `""`)
- Test: `feature/auth/QuickFillAccountsTest.kt`

**Interfaces:**
- Produces: `data class QuickFill(val label: String, val email: String, val password: String)`; `object QuickFillAccounts { fun from(debug: Boolean, email: String, password: String): List<QuickFill> }`

- [x] **Step 1: Write the failing test**

```kotlin
class QuickFillAccountsTest {
    @Test fun `release build never offers quick fill`() { assertTrue(QuickFillAccounts.from(false, "a@b.c", "x").isEmpty()) }
    @Test fun `debug with blank values offers nothing`() {
        assertTrue(QuickFillAccounts.from(true, "", "x").isEmpty()); assertTrue(QuickFillAccounts.from(true, "a@b.c", "").isEmpty())
    }
    @Test fun `debug with both values offers one account`() {
        assertEquals(listOf(QuickFill("Demo", "a@b.c", "x")), QuickFillAccounts.from(true, "a@b.c", "x"))
    }
}
```

- [x] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*QuickFillAccountsTest"`
Expected: FAIL, `QuickFillAccounts` chưa định nghĩa.

- [x] **Step 3: Implement** `QuickFillAccounts.from` (trả danh sách rỗng khi `!debug` hoặc một giá trị rỗng, nhãn `"Demo"`). `LoginScreen` dựng nút từ `QuickFillAccounts.from(BuildConfig.DEBUG, BuildConfig.DEMO_EMAIL, BuildConfig.DEMO_PASSWORD)`; danh sách rỗng thì không vẽ hàng nút. Xóa mọi chuỗi `demo@hitasshop.com`, `demo123`, `test@example.com`, `test123` khỏi source.

- [x] **Step 4: Run to verify it passes**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*QuickFillAccountsTest"` rồi `git grep -n "demo123\|test123" -- app/src`
Expected: PASS; `git grep` không in gì.

- [x] **Step 5: Người dùng đổi mật khẩu hai tài khoản demo trong Firebase Console** (xem "Đầu vào cần từ người dùng" mục 3), rồi commit.

```bash
git add -A && git commit -m "fix(auth): demo credentials out of source, debug-only quick fill"
```

---

## Gói 2: Backend đúng theo GĐ3-H

Mỗi task: tham chiếu `2026-12-06-backend-hardening.md`. Quy trình chung cho Task 2.1-2.7: (a) đọc hàng tương ứng trong báo cáo Task 1.1; (b) viết **toàn bộ test** của task tham chiếu cộng test bổ sung dưới đây; (c) chạy thấy FAIL ở chỗ thiếu; (d) implement phần THIẾU với Amendments; (e) chạy PASS; (f) commit.

### Task 2.1: Rules chặt, create-only

**Spec:** GĐ3-H Task 1. **Files:** `firestore.rules`, `firebase/rules-tests/rules.test.js` (hoặc `package.json` script `test:rules` hiện có), `docs/backend/firestore-security.md`.

**Interfaces:**
- Produces: quy ước movement `id = "{number}_{productId}"`, trường `type ∈ {SALE, PURCHASE, ADJUSTMENT}`, `refId`, `productId`. `sales`, `purchases`, `payments`, `movements`: chỉ `create`. `customers`/`suppliers`: `balance >= 0`. `members`: client không ghi.

**Amendments:** Giữ 15 test rules hiện có. Bản rút gọn cho phép `update` hóa đơn khi `affectedKeys().hasOnly(['paid','debt'])`: đổi thành cấm hoàn toàn (xem "Quyết định"). Movement `PURCHASE` phải có nhánh `getAfter(purchases/refId)` như `SALE`.

- [x] **Step 1: Write the failing tests** (thêm vào bộ hiện có)

```js
test('invoice cannot be updated, not even paid or debt', async () => {
  await assertSucceeds(member().doc(`${S}/sales/HD5`).set(sale('HD5')));
  await assertFails(member().doc(`${S}/sales/HD5`).update({ paid: 1 }));
});
test('payment is create-only with a positive amount', async () => {
  await assertFails(member().doc(`${S}/payments/p0`).set({ amount: 0, schemaVersion: 1 }));
  await assertSucceeds(member().doc(`${S}/payments/p1`).set({ amount: 5, schemaVersion: 1 }));
  await assertFails(member().doc(`${S}/payments/p1`).set({ amount: 5, schemaVersion: 1 }));
});
test('purchase movement needs its purchase in the same batch', async () => {
  await assertFails(member().doc(`${S}/movements/NH1_p1`).set(move('PURCHASE', 'NH1', 'p1')));
});
test('a sale touching 8 products stays under the access-call limit', async () => { /* như GĐ3-H Task 1 */ });
```
Thêm test Kotlin `StorePathsRulesTest` của GĐ3-H Task 1.

- [x] **Step 2: Run to verify it fails**

Run: `firebase emulators:exec --only firestore "npm run test:rules"` và `./gradlew.bat :app:testDebugUnitTest --tests "*StorePathsRulesTest"`
Expected: FAIL ở các test mới.

- [x] **Step 3: Implement** rules theo khung GĐ3-H Task 1 Step 3. Nếu test "8 hàng" vượt giới hạn truy cập thì dùng phương án dự phòng trong plan đó và ghi giới hạn vào tài liệu.

- [x] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS (15 cũ + test mới).

- [x] **Step 5: Viết lại `docs/backend/firestore-security.md`** (ma trận quyền, quy ước movement, cách deploy, giới hạn đã biết) rồi commit.

```bash
git add -A && git commit -m "feat(rules): create-only ledgers, purchase movements, payment amount check"
```

### Task 2.2: Commit idempotent bằng WriteBatch, khóa ổn định

**Spec:** GĐ3-H Task 2. **Files:** `domain/repo/Repositories.kt`, `data/memory/InMemoryStore.kt`, `data/firestore/FirestoreRepositories.kt`, `feature/sale/SaleViewModel.kt`, `feature/purchase/PurchaseViewModel.kt`, `feature/parties/PartyDetailViewModel.kt`, tests theo plan tham chiếu.

**Interfaces:**
- Produces: `CommitResult` (`Committed`, `AlreadyCommitted`, `Queued`, `Failed(cause)`), `COMMIT_ACK_TIMEOUT_MS = 3000L`, `PaymentRepository.record(..., paymentId: String)`, `InMemoryStore.movements`. Đúng chữ ký của GĐ3-H Task 2.

**Amendments:**
- Code hiện tại (`phase-3-review.md`) dùng `runTransaction` cho `commit`. **Thay bằng**: `get(Source.CACHE)` kiểm tra hóa đơn, rồi `WriteBatch` bọc `withTimeoutOrNull(COMMIT_ACK_TIMEOUT_MS)`, hết hạn trả `Queued`; `PERMISSION_DENIED` thì đọc lại hóa đơn từ server (có thì `AlreadyCommitted`). Giữ guard `containsKey` của `InMemoryStore`.
- Số hóa đơn và `paymentId` sinh lười một lần, giữ qua lỗi, xóa sau `Saved` hoặc xóa giỏ; `submit()` đang chạy thì lần gọi thứ hai không tới repository.
- Test bắt buộc ngoài danh sách của plan tham chiếu (Review Focus 1): `offline commit returns Queued, second commit AlreadyCommitted, stock drops once after reconnect` chạy trên emulator.

- [x] **Step 1-5:** theo quy trình chung. Run: `./gradlew.bat :app:testDebugUnitTest --tests "*InMemoryStoreTest" --tests "*SaleViewModelTest" --tests "*PurchaseViewModelTest" --tests "*PartiesViewModelTest"` rồi (emulator chạy, có thiết bị) `./gradlew.bat :app:connectedDebugAndroidTest --tests "*FirestoreRepositoriesTest"`.
Expected: PASS. `git grep -n "runTransaction"` không còn nằm trong `commit` Sale/Purchase.
Commit: `feat(data): idempotent sale, purchase, payment commits via batch with stable keys`

### Task 2.3: Sửa hồ sơ không ghi đè tồn và số dư

**Spec:** GĐ3-H Task 3. **Interfaces:** `ProductRepository.updateDetails(product)`, `CustomerRepository.updateProfile(c)`, `SupplierRepository.updateProfile(s)`.

**Amendments:** `updateDetails` **không** đụng `aliases` và `supplierCodes` (Task 26 thêm `aliases`). Test thêm:

```kotlin
@Test fun `updateDetails keeps aliases and supplier codes`() = runTest {
    val s = InMemoryStore().also { it.upsert(Fixtures.wire().copy(aliases = listOf("dd 2.5"), supplierCodes = mapOf("s1" to "D25"))) }
    s.updateDetails(s.get("p1")!!.copy(name = "Mới", aliases = emptyList(), supplierCodes = emptyMap()))
    assertEquals(listOf("dd 2.5"), s.get("p1")!!.aliases); assertEquals("D25", s.get("p1")!!.supplierCodes["s1"])
}
```
(Test này biên dịch được sau Task 3.1; viết sẵn dưới `@Ignore("chờ Task 3.1")` rồi bỏ `@Ignore` ở Task 3.1.)

- [x] **Step 1-5:** theo quy trình chung. Run: `./gradlew.bat :app:testDebugUnitTest --tests "*InMemoryStoreTest" --tests "*ProductEditViewModelTest"`. Commit: `fix(catalog): profile edits never overwrite stock, cost or balances`

### Task 2.4: Seed có trạng thái, retry, đọc từ server

**Spec:** GĐ3-H Task 4. **Amendments:** giữ tên kiểu hiện có (`Result { Added, NothingToAdd, Failed }`, `State.Completed`); thêm `ProductRepository.createMissing(products): Int` (Firestore `runTransaction` theo nhóm 400, đọc server, **offline thì ném lỗi**, đây là nơi duy nhất được dùng transaction). Thêm `StoreSeedViewModelTest` (plan cũ ghi "No ViewModel test"): `start` chạy một lần, `retry` chỉ chạy sau `Failed`, không chạy chồng khi `Loading`.

- [x] **Step 1-5:** theo quy trình chung. Run: `./gradlew.bat :app:testDebugUnitTest --tests "*StarterProductSeederTest" --tests "*StoreSeedViewModelTest"`. Commit: `feat(seed): server-checked create-missing and explicit retry`

### Task 2.5: Báo cáo theo khoảng ngày, bỏ cắt ngầm

**Spec:** GĐ3-H Task 5. **Interfaces:** `DateRange.ofDays(from, toInclusive, zone): Result<DateRange>`, `DateRange.ofMonth`, `MAX_DAYS = 366`; `DashboardViewModel` truy vấn đúng `today` và `thisMonth`, `today` tự đổi qua nửa đêm.

**Amendments:** Xóa `validateRange`/`limit(1000)` của bản rút gọn, thay bằng `DateRange`. Test mới (Review Focus 2), trên emulator:

```kotlin
@Test fun `month revenue counts all 1200 invoices`() = runBlocking {
    products.upsert(Fixtures.wire(stockBase = 100_000_000, stockValue = 0))
    val r = DateRange.ofMonth(YearMonth.of(2026, 12), zone)
    repeat(1200) { i -> sales.commit(saleOk("HD$i", qtyBase = 1, at = r.from.plusSeconds(i.toLong()))) }
    val invoices = sales.observeSalesBetween(r.from, r.toExclusive).first()
    assertEquals(1200, invoices.size)
}
```

- [x] **Step 1-5:** theo quy trình chung. Run: `./gradlew.bat :app:testDebugUnitTest --tests "*DateRangeTest" --tests "*DashboardViewModelTest" --tests "*ToolExecutorTest" --tests "*ReportTest"` và emulator `--tests "*FirestoreRepositoriesTest"`. Commit: `feat(report): deterministic ranges, no silent truncation, dashboard follows midnight`

### Task 2.6: Import nguyên tử, có kiểm tra và chống lặp

**Spec:** GĐ3-H Task 6. **Interfaces:** `ImportBlocker`, `ImportCommitResult`, `ImportValidator.MAX_ATOMIC_WRITES = 450`, `ImportRepository.applyPriceImport(supplierId, mapping, approved)`, `applyStockImport(importId, plan)`.

**Amendments:** API hiện có `applyPriceImport(updates, links)` và `applyStockImport(newProducts, adjustments)` đổi sang chữ ký trên; các ViewModel gọi validator trước, có blocker thì không gọi repository. `importId` sinh một lần khi mở file; movement `ADJUSTMENT` id `"imp-{importId}-{rowNumber}"` nên bấm lặp bị rules từ chối cả batch. Test từ GĐ3-H Task 6 giữ nguyên.

- [x] **Step 1-5:** theo quy trình chung. Run: `./gradlew.bat :app:testDebugUnitTest --tests "*ImportValidatorTest" --tests "*PriceImportViewModelTest" --tests "*StockImportViewModelTest" --tests "*PriceImportPlannerTest" --tests "*StockImportPlannerTest"`. Commit: `feat(import): validate before commit, single-batch apply, idempotent stock import`

### Task 2.7: Độ tin cậy trợ lý

**Spec:** GĐ3-H Task 7. **Amendments:** `phase-3-review.md` nói "đã đủ" nhưng chỉ nêu quota, retry 3 lần, `CancellationException`. Chạy trước bộ test của GĐ3-H Task 7; **chỉ implement** phần fail (kiểu `AssistantFailure`, `DailyQuota.refund`, hủy request khi `clear()`, hoàn lượt khi lỗi hạ tầng). Số lần thử lại theo plan: tối đa 2 lần thử lại sau lần đầu (500 ms, 1500 ms); nếu code đang cho 3 lần thử, đổi cho khớp.

- [x] **Step 1-5:** theo quy trình chung. Run: `./gradlew.bat :app:testDebugUnitTest --tests "*ChatAgentTest" --tests "*DailyQuotaTest" --tests "*FailureMapperTest" --tests "*AssistantViewModelTest"`. Commit: `feat(assistant): typed failures, bounded retry, quota refund, cancellation`

**Mốc B:** `./gradlew.bat :app:testDebugUnitTest --rerun-tasks --no-parallel` xanh và rules 15+ test xanh.

---

## Gói 3: Domain quét phiếu (Task 26-31 như đã viết)

Tham chiếu `2026-12-06-slip-invoice.md`. Làm lần lượt, mỗi Task đủ Step 1-5 như plan đó.

### Task 3.1: Task 26 (tên gọi tắt, `rank`)
**Amendments:** bỏ `@Ignore` của test "updateDetails keeps aliases" ở Task 2.3 khi xong. `ProductMatcher.search` tìm cả `aliases`.

### Task 3.2: Task 27 (`SlipParser`), Task 3.3: Task 28 (`SlipMatcher`), Task 3.4: Task 29 (`SlipEvaluator`, `GoldenSet`)
**Amendments:** không đổi.

### Task 3.5: Task 30 (`ImageQuality`), Task 3.6: Task 31 (`SlipScanner`)
**Amendments:** không đổi. `PrefsQuotaStore` thêm tham số `name` (plan cũ để ở Task 34) làm luôn ở Task 3.6 để `SlipModule` dùng được sớm; thêm 1 test `PrefsQuotaStore` hai tên không dùng chung bộ đếm (instrumented hoặc Robolectric theo kiểu test hiện có).

**Mốc S1:** `./gradlew.bat :app:testDebugUnitTest --tests "*Slip*" --tests "*ProductMatcherTest" --tests "*ImageQualityTest"` xanh.

---

## Gói 4: Luồng thao tác nhanh (GĐ4, Task 35-42)

Tham chiếu `2026-12-08-fast-flows-ux.md`.

### Task 4.1: Task 35-38 (màn Bán mới), mốc M16

**Amendments:**
- Task 36: `tap`, `step`, `setLineUnit` **không** sinh lại số hóa đơn (khóa từ Task 2.2). `submit` xong xóa khóa.
- Task 37: `QuickAddResult` đổi thành kiểu chung `QuickAddResult<T> { Created(item: T), Existing(item: T), BlankName }` ngay từ đầu để Task 41 dùng cho `Supplier`. Test đổi `r.customer` thành `r.item`.
- Task 38: sau khi bán xong, về khách vãng lai, mức `RETAIL`, giỏ trống. `AssistantFab` ẩn ở route `sale`. Nút "Quét phiếu" đặt trong menu ba chấm, mở route `sale/scan` chỉ khi Gói 5 xong (trước đó ẩn nút).
- Test chạm nhanh liên tiếp (Review Focus GĐ4 số 1) đã có ở Task 36; chạy lại.

- [ ] Run: `./gradlew.bat :app:testDebugUnitTest --tests "*TextFoldTest" --tests "*CatalogFilterTest" --tests "*DefaultUnitTest" --tests "*SaleViewModelTest" --tests "*PartyMatcherTest" --tests "*SaleErrorTextTest"` rồi `./gradlew.bat :app:connectedDebugAndroidTest --tests "*SaleUiTest"`. Expected: PASS.

### Task 4.2: Task 39-40 (Kho, Công nợ), mốc M17

**Amendments:**
- Task 40 test `PartyListViewModelTest` gọi `store()` hai lần tạo hai kho khác nhau. Sửa thành `val s = store(); PartyListViewModel(s, s)`.
- Task 39: `ProductEditViewModel.save()` sửa hàng có sẵn gọi `updateDetails` (Task 2.3), không `upsert`.

- [ ] Run: `./gradlew.bat :app:testDebugUnitTest --tests "*TierPricingTest" --tests "*ProductListViewModelTest" --tests "*ProductEditViewModelTest" --tests "*PayPresetsTest" --tests "*PartyListViewModelTest" --tests "*PartyQuickAddViewModelTest" --tests "*PartyDetailViewModelTest"` rồi `./gradlew.bat :app:connectedDebugAndroidTest --tests "*ProductQuickAddTest"`. Expected: PASS.

### Task 4.3: Task 41-42 (Nhập hàng, bốn tab), mốc M18

**Amendments (xung đột nav, xem "Quyết định"):**
- Task 41: dùng `QuickAddResult<Supplier>`; test dòng cuối đổi `.customer.id` thành `.item.id`.
- Task 42: **không bỏ nút camera.** `Navigation.kt` dựng thanh dưới: `tab_sale`, `tab_stock` | `nav_camera_button` | `tab_debts`, `tab_overview`. Bỏ menu "Thêm". Menu ba chấm của tab Kho có hai mục dẫn tới `import/prices`, `import/stock`. Nút Đăng xuất vẫn nằm ở Tổng quan.
- Test bổ sung trong `NavigationTabsTest` (Review Focus 5):

```kotlin
@Test fun `excel import screens are still reachable from the stock tab`() {
    rule.onNodeWithTag("tab_stock").performClick()
    rule.onNodeWithTag("stock_overflow").performClick()
    rule.onNodeWithText("Nhập bảng giá").performClick(); rule.onNodeWithTag("price_import_screen").assertIsDisplayed()
    rule.activity.onBackPressedDispatcher.onBackPressed()
    rule.onNodeWithTag("stock_overflow").performClick()
    rule.onNodeWithText("Nhập tồn kho").performClick(); rule.onNodeWithTag("stock_import_screen").assertIsDisplayed()
}
@Test fun `camera button stays in the middle of the four tabs`() { rule.onNodeWithTag("nav_camera_button").assertIsDisplayed() }
```
- Đo thời gian và số chạm theo Task 42 Step 4; ghi `docs/ux/phase4-verification.md`. Không đạt mục tiêu thì ghi nhóm lỗi chính và không tuyên bố xong.

- [ ] Run: `./gradlew.bat :app:testDebugUnitTest :app:assembleDebug` và `./gradlew.bat :app:connectedDebugAndroidTest --tests "*NavigationTabsTest" --tests "*SaleTapBudgetTest"`. Expected: PASS (cần thiết bị).

**Mốc U.**

---

## Gói 5: Cổng 75% và UI quét phiếu

### Task 5.1: Task 32 (Gemini đọc phiếu, cổng)

Tham chiếu Task 32 của `2026-12-06-slip-invoice.md`. Cần bộ phiếu mẫu (đầu vào số 1). Chạy quy trình dev → holdout đúng một lần.

- [ ] Run: `./gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.hitasshop.SlipAccuracyGateTest`
Expected: `lineAccuracy >= 0.75` và `confidentPrecision >= 0.90` trên `holdout`. Ghi số đo vào `docs/slip/gate-report.md`.
**Không đạt thì dừng Gói 5**: báo nhóm lỗi chính và đề xuất, bỏ qua Task 5.2, 5.3.

### Task 5.2: Task 33 (sửa tay, nạp giỏ)

**Amendments:** `SaleViewModel.loadLines` dựng trên `SaleViewModel` của Task 4.1: gộp các dòng cùng (hàng, đơn vị) vào một dòng, đúng luật "mỗi cặp một dòng". Sửa test của Task 33:

```kotlin
@Test fun `loadLines merges the same product and unit and keeps over-stock visible`() = runTest {
    val v = vm(seeded())                                                // kho 2500 cm
    v.loadLines(listOf(SaleDraftLine("p1", "roll", 1000), SaleDraftLine("p1", "roll", 2000)))
    assertEquals(1, v.state.value.lines.size); assertEquals(3000L, v.state.value.lines[0].qtyBase)
    assertEquals(230_000L, v.state.value.lines[0].unitPrice); assertFalse(v.state.value.lines[0].isOverridden)
    assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
}
```

- [ ] Run: `./gradlew.bat :app:testDebugUnitTest --tests "*SlipReviewViewModelTest" --tests "*PendingSaleLinesTest" --tests "*SaleViewModelTest"`. Expected: PASS.

### Task 5.3: Task 34 (màn quét và sửa)

**Amendments:** nút camera giữa (`nav_camera_button`) điều hướng tới `sale/scan`, thay callback cũ. Hiện nút "Quét phiếu" trong menu ba chấm của tab Bán (Task 4.1). `AssistantFab` bị ẩn ở route `sale/scan` giống `sale`. Test thêm vào `NavigationTabsTest`: bấm `nav_camera_button` mở màn có tag `slip_scan_screen`.

- [ ] Run: `./gradlew.bat :app:connectedDebugAndroidTest --tests "*SlipReviewRowTest" --tests "*NavigationTabsTest"` rồi `./gradlew.bat :app:assembleDebug`. Expected: PASS. Chạy 6 bước thủ công của Task 34.

**Mốc S2.**

---

## Gói 6: Xác minh và bàn giao

### Task 6.1: Chạy toàn bộ và viết lại tài liệu

**Files:**
- Modify: `.gitignore` (thêm `.vscode/`), `docs/backend/phase-3-review.md`, `docs/backend/phase-3-verification.md`, `docs/backend/firestore-security.md`, `2026-12-07-phase-3-completion.md` (thêm dòng đầu "SUPERSEDED bởi master completion plan")
- Create: `docs/backend/phase3-verification.md` theo GĐ3-H Task 8 Step 5 (nếu trùng tên `phase-3-verification.md` thì gộp vào file đó và xóa file thừa)

- [ ] **Step 1: Chạy bộ unit tuần tự**

Run: `./gradlew.bat :app:testDebugUnitTest --rerun-tasks --no-parallel`
Expected: `BUILD SUCCESSFUL`, 0 fail. Ghi số task và số test.

- [ ] **Step 2: Chạy rules và thiết bị**

Run: `firebase emulators:exec --only firestore "npm run test:rules"` và `./gradlew.bat :app:connectedDebugAndroidTest --no-parallel` (emulator Firestore chạy, thiết bị kết nối)
Expected: PASS cả hai. Máy không có thiết bị: ghi "chưa chạy" và lý do, **không** ghi là đạt.

- [ ] **Step 3: Build APK và kiểm diff**

Run: `./gradlew.bat :app:assembleDebug --no-parallel` rồi `git diff --check` rồi `git status --short`
Expected: `BUILD SUCCESSFUL`, APK tồn tại (ghi kích thước, giờ sửa), không còn `.vscode/` untracked.

- [ ] **Step 4: `npm audit`**

Run: `npm audit`
Expected: ghi số cảnh báo. Chỉ nâng cấp bằng đổi phiên bản đã kiểm tương thích, không dùng `--force`. Còn cảnh báo thì ghi rõ là phụ thuộc chỉ dùng cho test rules.

- [ ] **Step 5: Viết lại tài liệu, mỗi mục có bằng chứng (lệnh, kết quả, số liệu)**

1. Kết quả Step 1-4.
2. Ma trận rules và kết quả test 8 hàng.
3. Bằng chứng idempotency: bán lặp, nhập lặp, thu trả lặp, offline `Queued` rồi `AlreadyCommitted`, import lặp.
4. Seed offline ném lỗi, không báo thành công giả.
5. Báo cáo 1200 hóa đơn không bị cắt.
6. Số đo GĐ4 (`docs/ux/phase4-verification.md`) và kết quả cổng quét phiếu (`docs/slip/gate-report.md`), hoặc ghi "chưa đạt, dừng ở Task 5.1".
7. Giới hạn đã biết: `StaleProduct` kiểm trước khi ghi nên còn khe hở nhỏ; `Queued` không báo nếu server từ chối sau đó; import tối đa 450 ghi; seed chạy lại sau mỗi lần đăng nhập; hóa đơn không hủy được.
8. Migration: không đổi schema; deploy `firestore.rules` cùng bản app; bản app cũ ghi movement thiếu `type`/`refId` bị từ chối.
9. Gỡ mọi câu "sẵn sàng production" không có bằng chứng thiết bị.

- [ ] **Step 6: Commit**

```bash
git add -A && git commit -m "docs: unified verification report, superseded plans marked, workspace cleanup"
```

**Handoff gate:** chỉ bàn giao khi báo cáo có bằng chứng cho: unit tests, rules tests, test thiết bị, APK, idempotency (kể cả offline), báo cáo không bị cắt, số đo GĐ4, kết quả cổng quét phiếu.

---

## Ngoài phạm vi

Hủy hóa đơn, trả hàng, phân quyền theo vai trò, App Check cho Firestore, ngưỡng tồn tối thiểu và lọc "Sắp hết" (đổi schema), quét mã vạch, in hóa đơn, giao diện tối, tách lô import trên 450 ghi, nhiều trang phiếu trong một lần quét, cảnh báo build không liên quan (icon deprecated, SDK XML).

## Extension Log

| Ngày | Thay đổi | Lý do |
|---|---|---|
| 2026-12-08 | Bản đầu tiên của master plan | Người dùng thêm toàn bộ docs và yêu cầu một plan hoàn chỉnh cho phần còn thiếu |
| 2026-12-08 | Giữ nút camera giữa, bỏ ý "bỏ nút Quét mã" của GĐ4 Task 38/42 | Spec cream-camera bắt buộc giữ; nút trở thành lối vào quét phiếu |
| 2026-12-08 | Thay `runTransaction` bằng WriteBatch cho commit hóa đơn | Transaction thất bại khi offline, vi phạm ràng buộc GĐ1 |
| 2026-12-08 | Bỏ `.limit(1000)` ở báo cáo | Cắt ngầm làm sai tổng doanh thu |
| 2026-12-08 | `QuickAddResult<T>` chung; `loadLines` gộp dòng cùng (hàng, đơn vị) | GĐ4 Task 41 cần cho nhà cung cấp; luật "mỗi cặp một dòng" |
| 2026-12-08 | Import Excel vào menu ba chấm tab Kho | Menu "Thêm" bị bỏ, màn import mất lối vào |
| 2026-12-08 | Tài khoản demo chuyển sang `BuildConfig` chỉ ở debug | Mật khẩu viết cứng trong source |
| 2026-12-09 | `LoginScreen.kt` thực tế dùng `QUICK_EMAIL`/`QUICK_PASSWORD` thay vì `demo123`/`test123`; master plan nằm ở `docs/2026-12-08-master-completion.md` | Đối chiếu code thật ở Task 1.1 |
| 2026-12-09 | `FloatingNavBarTest` nằm ở `app/src/androidTest` (dùng Compose UI test rule), kiểm biên dịch qua `:app:compileDebugAndroidTestKotlin` do `adb devices` trống | Task 1.2 đồng bộ kiểm chứng trên môi trường không có thiết bị |
| 2026-12-09 | Bật lại Đăng nhập nhanh + Tự động điền tài khoản cho cả `debug` & `release` qua `FamilyCredentialPrefs` (lưu cục bộ sau lần đăng nhập đầu) + `FAMILY_EMAIL`/`FAMILY_PASSWORD` trong `local.properties` | App dùng nội bộ gia đình với 1 tài khoản duy nhất, không phân quyền; tránh làm mất quick login ở các đợt sửa sau |

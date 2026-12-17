<div align="center">

<img src="pic/logo_preview.png" width="104" height="104" alt="Sale Manager Logo" />

# Sale Manager

**Ứng dụng Android quản lý bán hàng, kho, công nợ và trợ lý AI dành cho cửa hàng bán lẻ**

<p>
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-2024.12.01-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Android-API%2026%E2%80%9335-3DDC84?style=for-the-badge&logo=android&logoColor=black" alt="Android API 26-35" />
  <img src="https://img.shields.io/badge/Firebase-BOM%2034.11.0-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/Hilt-2.52-2C8EBB?style=for-the-badge" alt="Hilt 2.52" />
  <img src="https://img.shields.io/badge/Unit%20Tests-321%20passing-147A3C?style=for-the-badge" alt="321 Unit Tests Passing" />
</p>

</div>

---

## Tổng quan

**Sale Manager** (`com.example.salemanager`) là ứng dụng quản lý cửa hàng trên Android được xây dựng bằng **Kotlin + Jetpack Compose**, tối ưu cho hoạt động **offline-first** (vẫn bán hàng, nhập kho, thu công nợ bình thường khi mất mạng) và đồng bộ thời gian thực qua **Cloud Firestore**.

Ứng dụng hỗ trợ **đa cửa hàng (multi-tenant)** bằng **Mã cửa hàng (`SM-XXXXXX`)**, giúp chủ tiệm và nhân viên dùng chung dữ liệu kho, hóa đơn và công nợ trên nhiều thiết bị khác nhau, đồng thời nhận thông báo hoạt động cửa hàng theo thời gian thực.

---

## Tính năng nổi bật

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>🛒 Bán hàng & Giỏ hàng</h3>
      <ul>
        <li>Tìm kiếm hàng hóa tức thì theo tên, danh mục, từ đồng nghĩa (alias) và vị trí trong tiệm.</li>
        <li>Chỉnh giá bán, đổi đơn vị tính (<code>1 cuộn = N mét</code>) trực tiếp trong giỏ hàng.</li>
        <li>Thanh toán đa hình thức: <b>Tiền mặt</b>, <b>VietQR tự điền số tiền</b>, hoặc <b>Ghi nợ</b> (hỗ trợ trả trước).</li>
        <li>Vuốt trái để xóa nhanh hoặc chạm để sửa từng dòng hàng.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>📦 Kho hàng & Nhập hàng</h3>
      <ul>
        <li>Hỗ trợ đa đơn vị tính với hệ số quy đổi rõ ràng về đơn vị nhỏ nhất.</li>
        <li>Lưu <b>vị trí hàng trong tiệm</b> kèm ảnh sản phẩm và ảnh vị trí (chụp hoặc chọn từ thư viện).</li>
        <li>Nhập hàng tính chiết khấu %, tự động cập nhật giá vốn bình quân.</li>
        <li>Nhập hàng loạt bằng <b>CSV (UTF-8)</b> có tải file mẫu, kiểm tra lỗi từng dòng và chọn nhiều sản phẩm cùng lúc.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🧾 Hóa đơn, Phiếu nhập & PDF</h3>
      <ul>
        <li>Trang quản lý hóa đơn bán và phiếu nhập riêng biệt, lọc nhanh theo ngày/tháng.</li>
        <li>Xuất và chia sẻ <b>PDF</b> hóa đơn, phiếu nhập, bảng kê thanh toán đính kèm mã VietQR.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>📒 Công nợ khách hàng</h3>
      <ul>
        <li>Theo dõi chi tiết số nợ còn lại theo từng khách và từng hóa đơn ghi nợ.</li>
        <li>Thu nợ linh hoạt: trả từng phần, trả một hóa đơn bất kỳ hoặc gộp toàn bộ hóa đơn nợ để kiểm kê.</li>
        <li>Chia sẻ bảng kê thanh toán PDF trực tiếp cho khách hàng.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🤖 Trợ lý AI & Quét phiếu ảnh</h3>
      <ul>
        <li>Tích hợp <b>Firebase AI Logic (Gemini)</b> hỗ trợ hỏi đáp tồn kho, giá bán, doanh thu, vị trí hàng.</li>
        <li>Chụp/quét ảnh phiếu bán hàng hoặc phiếu nhập hàng để tự nhận diện sản phẩm, đối chiếu alias và đưa vào giỏ.</li>
        <li>Kiểm soát phạm vi trả lời chuyên biệt cho nghiệp vụ cửa hàng.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>🔐 Đa cửa hàng & Đồng bộ thông báo</h3>
      <ul>
        <li>Phân quyền <b>Admin</b> (quản lý toàn bộ tài khoản, khóa/mở, đặt lại mật khẩu) và <b>Member</b>.</li>
        <li>Nhập <b>Mã cửa hàng (<code>SM-XXXXXX</code>)</b> khi đăng ký để dùng chung kho với chủ tiệm.</li>
        <li>Thông báo đẩy thời gian thực giữa các thiết bị cùng cửa hàng khi có đơn bán, ghi nợ, nhập hàng hoặc thu nợ.</li>
      </ul>
    </td>
  </tr>
</table>

### Giao diện & Trải nghiệm
- **2 phong cách giao diện**: **Flat (Phẳng)** mặc định sắc nét, tương phản cao và **Liquid Glass** (kính mờ) có thể chuyển đổi ngay trong **Cài đặt**.
- **Thông báo tức thì (Top Snackbar)**: Hiển thị phản hồi rõ ràng cho mọi thao tác CRUD, hỗ trợ vuốt ngang hoặc vuốt lên để ẩn.

---

## Công nghệ & Kiến trúc

| Thành phần | Công nghệ sử dụng |
| :--- | :--- |
| **Ngôn ngữ & UI** | Kotlin `2.0.21`, Jetpack Compose (`BOM 2024.12.01`), Material 3, Haze `1.5.2` |
| **Kiến trúc** | Clean Architecture (`core` · `domain` · `data` · `feature` · `ui`), MVVM + StateFlow |
| **Dependency Injection** | Hilt `2.52` (`ksp`) |
| **Backend & AI** | Firebase Auth, Cloud Firestore (Offline Persistence), Firebase AI Logic, App Check |
| **Bất đồng bộ & Tối ưu** | Kotlin Coroutines / Flow, R8 Minification & Resource Shrinking |
| **Kiểm thử** | JUnit 4, `kotlinx-coroutines-test` (`69 suites · 321 unit tests passing`) |

### Cấu trúc thư mục chính

```text
├── app/src/main/java/com/example/salemanager/
│   ├── core/            # StoreSession, StorePaths, AppNotificationBus, StoreEventMonitor, StoreSyncService
│   ├── domain/          # Models, Repositories, SaleBuilder, PurchaseBuilder, Costing, PriceResolver, Ledger
│   ├── data/
│   │   ├── firestore/   # Firestore repositories, WriteBatch idempotent commits, Mappers
│   │   ├── ai/          # Firebase AI Logic (ChatAgent, SlipScanner, ToolExecutor)
│   │   └── excel/       # CSV import/export (UTF-8 BOM)
│   ├── di/              # Hilt modules (AppModule, DataModule, AssistantModule, SlipModule)
│   ├── feature/         # Auth, Admin, Dashboard, Sale, Purchase, Catalog, Invoice, Parties, Importer, Settings, Assistant
│   └── ui/              # Theme (Flat / Liquid Glass), HitasComponents, HitasDialogs, SwipeDeleteRow
├── pic/                 # Bộ icon & logo ứng dụng
├── firestore.rules      # Security Rules cô lập dữ liệu từng cửa hàng theo Store Key
└── build.gradle.kts
```

### Nguyên tắc dữ liệu & Bảo mật
- **Chính xác tuyệt đối cho tiền và kho**: Toàn bộ tiền tệ (`VND`) và số lượng đơn vị nhỏ nhất dùng kiểu `Long`, không dùng số thực (`Double`/`Float`).
- **Offline-first Idempotent**: Ghi bán hàng, nhập hàng và thu trả qua `WriteBatch` + `FieldValue.increment` với khóa chống trùng (`SaleInvoice.number`, `PurchaseInvoice.number`, `paymentId`).
- **Firestore Security Rules**: Tách biệt hoàn toàn dữ liệu dưới `stores/{storeId}/...`, hóa đơn và biến động kho chỉ cho phép tạo mới (`create-only`), kiểm tra `existsAfter` và khóa quyền admin ở `config/admin`.

---

## Cài đặt & Build dự án

### 1. Yêu cầu môi trường
- **JDK 17**
- **Android Studio** (AGP `8.13.2`, Android SDK `compileSdk 35`, `minSdk 26`)
- Một dự án **Firebase** đã bật:
  - **Authentication** (Email/Password)
  - **Cloud Firestore**
  - **Firebase AI Logic** (Gemini API)

### 2. Cấu hình Firebase
1. Tải file `google-services.json` từ Firebase Console (package name `com.example.salemanager`) và đặt vào `app/google-services.json`.
2. Cập nhật ID project trong `.firebaserc`, sau đó deploy Security Rules:
   ```bash
   firebase deploy --only firestore:rules
   ```

### 3. Chạy kiểm thử & Build APK
Trên Windows PowerShell (đảm bảo trỏ `JAVA_HOME` về JDK 17):

```powershell
# Chạy toàn bộ unit test
.\gradlew.bat :app:testDebugUnitTest --console=plain

# Build APK Debug (cài trực tiếp để sử dụng/kiểm thử)
.\gradlew.bat :app:assembleDebug --console=plain

# Build APK Release (R8 minify + shrink resources)
.\gradlew.bat :app:assembleRelease --console=plain
```

> **Lưu ý khi sử dụng thực tế trên Android 13–15**:
> - Tài khoản đăng ký đầu tiên trên hệ thống sẽ tự động nhận quyền **Admin** và sinh mã cửa hàng (`SM-XXXXXX`). Các thiết bị khác đăng ký bằng mã này sẽ dùng chung dữ liệu của cửa hàng đó.
> - Trên các máy Xiaomi, OPPO, Vivo, Samsung, hãy cấp quyền **Thông báo** và đặt Pin sang **Không hạn chế (Unrestricted)** cho ứng dụng để dịch vụ đồng bộ `StoreSyncService` nhận thông báo liên thiết bị ổn định khi chạy nền.

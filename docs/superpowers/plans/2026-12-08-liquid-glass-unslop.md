# Liquid Glass Unslop Plan & Extension Log

## Extension Log
- Bước 1: Chọn `dev.chrisbanes.haze:haze:1.5.2` (thay vì 2.2.0 vì 2.2.0 yêu cầu `compileSdk 37` + AGP 9.1.0, không tương thích `compileSdk 35` / AGP 8.7.3 của repo).
- Bước 1: Tạo `GlassTokens` (`ui/theme/GlassTokens.kt`), `GlassSurface` (`ui/components/GlassSurface.kt`), hàm thuần `shouldUseGlassBlur` + `GlassDecisionTest` (`app/src/test/.../GlassDecisionTest.kt`).
- Bước 2: Thay thanh tab trong `HitasComponents.kt` và `Navigation.kt` (4 mục: Tổng quan, Bán, Kho, Thêm + nút Quét mã 56dp kính đỏ ở giữa). Bảng Thêm dùng 5 điểm đến thật (`purchase`, `customer/new`, `supplier/new`, `import/prices`, `import/stock`), bỏ `Quét phiếu` vì chưa có màn riêng. Thêm `FloatingNavBarTest`.

# Firestore Security

Quyền truy cập Firestore của client chỉ mở cho thành viên đã đăng nhập (`request.auth != null`) và có document thành viên tại `stores/{storeId}/members/{uid}`. Mọi collection nằm ngoài danh sách tường minh đều bị từ chối.

## Ma trận phân quyền (`stores/{storeId}/...`)

| Collection | Member Read | Member Create | Member Update | Member Delete | Khác (chưa đăng nhập / ngoài cửa hàng) |
|---|---|---|---|---|---|
| `members/{uid}` | Có (`isMember`) | Không | Không | Không | Từ chối |
| `products/{id}` | Có | Có | Có | Có | Từ chối |
| `customers/{id}` | Có | Có (`balance` là số `>= 0`) | Có (`balance` là số `>= 0`) | Không | Từ chối |
| `suppliers/{id}` | Có | Có (`balance` là số `>= 0`) | Có (`balance` là số `>= 0`) | Không | Từ chối |
| `sales/{n}` | Có | Có (`number == n`) | Không (create-only) | Không | Từ chối |
| `purchases/{n}` | Có | Có (`number == n`) | Không (create-only) | Không | Từ chối |
| `payments/{id}` | Có | Có (`amount` là số `> 0`) | Không (create-only) | Không | Từ chối |
| `movements/{id}` | Có | Có (theo quy ước bên dưới) | Không | Không | Từ chối |

## Quy ước `movements`

- Trường dùng trong rules: `type` (`SALE`, `PURCHASE`, `ADJUSTMENT`), `refId`, `productId`.
- Document ID chuẩn: `{number}_{productId}` cho `SALE`/`PURCHASE`, `imp-{importId}-{rowNumber}` cho `ADJUSTMENT` từ import.
- `SALE` chỉ được tạo trong cùng batch với hóa đơn bán chưa tồn tại trước đó (`!exists(sales/refId) && existsAfter(sales/refId)`).
- `PURCHASE` tương tự với hóa đơn nhập (`!exists(purchases/refId) && existsAfter(purchases/refId)`).
- `ADJUSTMENT` tạo độc lập nhưng không thể sửa hoặc xóa.

## Deploy

Phải deploy `firestore.rules` cùng lúc với bản app mới (do người dùng trực tiếp thực hiện):

```sh
firebase deploy --only firestore:rules
```

Bản app cũ ghi movement thiếu `type`/`refId` hoặc ghi đè hóa đơn/phiếu thu sẽ bị rules mới từ chối.

## Giới hạn & trạng thái kiểm chứng

- Lệnh `firebase emulators:exec --only firestore "npm run test:rules"` **chưa chạy** trên máy phát triển hiện tại vì JDK cài sẵn là OpenJDK `17.0.20.1`, trong khi `firebase-tools` `15.38.0` yêu cầu Java 21+ để khởi chạy Firestore Emulator.
- Bài test batch 8 mặt hàng trong [test-rules.js](file:///e:/HitasShop/test-rules.js) chưa được chạy thực nghiệm qua emulator; khi chạy trên máy có Java 21+, cần xác nhận batch 8 mặt hàng không vượt giới hạn số lần truy cập tài liệu của Security Rules.

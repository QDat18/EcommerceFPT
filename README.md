## Chạy local

Yêu cầu Node.js >=20.9 (khuyến nghị Node 22 hoặc 24 LTS).

```powershell
cd D:\InternFPT\Ecommerce\FE
npm ci
Copy-Item .env.example .env.local
npm run dev
```

Mở http://localhost:3000. Cần backend chạy theo BE_API_URL (mặc định localhost:8080). Auth và danh sách sản phẩm gọi API thật qua BFF, dữ liệu lấy từ database. Đăng nhập ADMIN để vào trang quản trị. Các màn nghiệp vụ khác vẫn là khung chưa hoàn tất.

```powershell
npm run check
npm run build
npm start
```

Development và production đều dùng API thật. Backend lỗi hiển thị lỗi/thử lại, backend rỗng hiển thị danh sách rỗng. Không fallback dữ liệu mẫu. Tích hợp màn mới sau khi đọc contract và tạo report.

## Tech stack và cấu trúc

Next.js 16 App Router, TypeScript strict; antd 6 + registry + icons; Sass/CSS Modules; axios; TanStack Query 5; React Hook Form 7 + Zod 4 + resolvers 5; dayjs UTC/timezone; Zustand 5; lodash. Không có Tailwind, date-fns hoặc MUI.

```text
src/
  app/
    (shop)/orders/new, orders/[id], payment/[id], login, register, account
    api/auth/[action], api/[...path] # BFF cookie và Bearer phía server
    admin/products, customers, dashboard, orders, orders/[id], emails, reports
  features/<module>/api.ts, types.ts, hooks.ts, components/
  lib/                 # axios, providers, format, table URL, theme, UI store
  components/shared/   # layouts, DataTable, StatusTag, ConfirmDialog
../docs/FE_BE_INTEGRATION_PROGRESS.md
```

`api.ts` là nơi biết DTO BE, chuyển sang type FE; `hooks.ts` quản lý query/mutation; component chỉ gọi hook. ESLint cấm prop `style` và cấm import axios/api-client/api trực tiếp vào page/component. SCSS Module đặt cạnh component; theme antd chỉnh trong `lib/theme.ts`.

## Proxy và biến môi trường

`BE_API_URL` chỉ đọc phía Next.js. Browser dùng `/api/*` và `/mock-payment/*`, `/api/*` đi qua BFF để gắn Bearer từ cookie HttpOnly, `/mock-payment/*` vẫn rewrite demo. Không cấu hình browser gọi `localhost:8080`. Khởi động lại server sau đổi env. Không thêm JWT secret, DB password, Cloudinary secret hoặc payment HMAC vào FE.

MSW, worker và fixture nghiệp vụ đã bỏ khỏi ứng dụng. Provider dọn registration mockServiceWorker.js cũ và tải lại trang trước khi bật query. Các bài test logic độc lập không phải nguồn dữ liệu của ứng dụng.

## Quy ước tích hợp

- Dữ liệu nghiệp vụ luôn lấy từ API/backend/database thật; nguyên tắc người dùng này thay yêu cầu mock trong tài liệu PDF cũ.

- Tiền dùng `formatMoney`; số tiền đơn/thanh toán luôn do BE cung cấp.
- `formatDateTime(value, 'utc')` cho paidAt không có Z; `'vietnam'` cho legacy timestamp sau khi xác nhận server timezone. Chuỗi có offset dùng offset có sẵn.
- URL table page bắt đầu 1; adapter query BE bắt đầu 0; size 20. Tìm kiếm 300 ms.
- Trạng thái và hành động admin chỉ định tại `features/orders/status-rules.ts`. REJECTED/RETURNED chỉ hỗ trợ đọc dữ liệu legacy, không bổ sung thao tác ngoài PDF.
- Interceptor chuẩn hoá lỗi object/array/blob. Refresh và guard đã nằm trong auth BFF; checkout idempotency đã tích hợp; download file còn theo module riêng.
- RHF Controller nối input antd; không dùng Form antd làm nguồn state thứ hai. Login/register và biểu mẫu thêm/sửa số lượng dùng validation onChange; các form admin còn theo module riêng.

## Quy ước làm việc từ PDF

Branch `feat/<tên>/<module>`, Conventional Commits, mỗi PR dưới 400 dòng, mentor review trước merge develop. Bootstrap này là bộ source ban đầu, chưa tạo branch/commit/PR. Quy ước phân công A/B/C và mốc N1–N10 trong tài liệu là kế hoạch tham chiếu, không phải hành động gửi tin hoặc giao việc đã thực hiện.

Theo dõi trạng thái, contract, khác biệt FE/BE và tiêu chí nghiệm thu trong [tài liệu tiến độ](../docs/FE_BE_INTEGRATION_PROGRESS.md).

Trước từng đợt tích hợp, tạo report và cập nhật tracker theo [quy trình plans](../plans/README.md). Kết quả hoàn tất có bằng chứng lưu tại `../plans/completes`. [Kế hoạch trước tích hợp hiện tại](../plans/reports/2026-10-09-01-pre-integration.md).

Tham khảo cấu hình chính thức: [Next.js installation](https://nextjs.org/docs/app/getting-started/installation), [Ant Design registry](https://github.com/ant-design/nextjs-registry).

## Auth và nghiệm thu

- Mở `/login` hoặc `/register`; ADMIN vào admin, USER vào shop, PRODUCT_OWNER vào `/account` (chưa có màn riêng). Guard là UX; BE kiểm quyền tài nguyên.
- Đăng ký: email/phone bắt buộc theo backend hiện tại; confirm chỉ phía FE. Kiểm tra username/email trùng khi submit; không có availability endpoint.
- Token không nằm trong localStorage/sessionStorage hoặc response JSON browser. Cookies HttpOnly, Lax, Secure production; chạy production bằng HTTPS. Reverse proxy có thể cấu hình `APP_ORIGIN=https://ten-mien-public` để check CSRF đúng origin. Single-flight refresh chỉ trong một tiến trình Next; nhiều instance cần phối hợp trước khi deploy.
- Logout khi BE lỗi vẫn xóa phiên local và báo chưa xác nhận thu hồi; không giả lập BE thành công. Cache xóa khi đổi identity; tab khác nhận thông báo đổi phiên.
- `npm run test:auth` (Node24): 10 kiểm tra schema/errors/redirect. `npm run build` rồi `npm run test:auth:bff`: 13 kiểm tra với BE stub; cần cổng3001/18081 trống, không ghi database thật.
- `tests/auth-http.mjs` là kiểm tra chủ động BE thật: **tạo một USER test mỗi lần chạy**, không đọc BE/.env hoặc dùng ADMIN. Chỉ chạy trên local dev sau khi người quản lý cho phép; bật `ALLOW_TEST_ACCOUNT=true` cho lần chạy đó. Không chạy tự động trong CI hay production. Tài khoản test không bị tự xóa.
- [Kết quả, giới hạn và phần chưa nghiệm thu](../plans/completes/2026-10-09-03-auth.md). ADMIN thật và UI có đăng nhập/F5/đa tab vẫn chờ kiểm tra; USER HTTP thật đã đạt.

## Luồng mua hàng đã tích hợp

`/products` → `/products/[id]` → `/cart` (alias `/orders/new`) → `/orders/[id]` → `/payment/[id]?orderId=...` → chi tiết kết quả. `/orders` dùng my-orders cho USER. Giỏ lưu ID/qty per-user, dữ liệu sản phẩm tải API; sync/clear snapshot BE từ lifecycle chung. USER dùng profile chính chủ, ADMIN chọn khách ACTIVE, PRODUCT_OWNER chỉ đọc. Total đơn/payment do BE trả, không tính lại; key checkout UUID và receipt lưu trước/sau gửi để retry/F5 an toàn. Biên nhận khác thiết bị cần GET lookup từ BE. Mọi field quantity được chặn1–99/nguyên trước POST vì BE có thể coerce decimal.

`npm run test:purchase`:9 bài logic giỏ/schema/key/receipt/storage độc lập. `tests/purchase-http.mjs` là bài **ghi DB local** bằng đơn demo riêng, tự dọn theo ID/customer trong transaction và hoàn stock; cần BE demo8080, FE3000, Docker ecommerce_db, bộ4 sản phẩm10/20/30/40 và các account đã chuẩn bị. Chỉ chạy khi chủ hệ thống cho phép với `ALLOW_TEST_ORDERS=true` và `TEST_AUTH_PASSWORD` truyền qua môi trường tạm thời; không ghi mật khẩu vào source hay đọc BE/.env. Không chạy CI/production. Không tác động đơn có sẵn; email đã gửi tới Mailpit vẫn có thể còn trong hộp thư demo.

[Bằng chứng và giới hạn BUY-01](../plans/completes/2026-10-09-10-purchase-flow.md). Cổng payment hiện là demo API theo PDF, không thu tiền thật. Ảnh DB chưa có thì hiện thiếu ảnh; không fallback mẫu.

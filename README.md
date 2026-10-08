# BE

Hướng dẫn để frontend tự build/chạy backend trên máy riêng: [BACKEND_SETUP_FOR_FE.md](BACKEND_SETUP_FOR_FE.md). Có Docker Compose bổ sung Mailpit và script tạo môi trường dev với secret riêng; không cần nhận .env của máy tác giả.

## Cấu hình bảo mật và môi trường demo

Sao chép `.env.example` thành `.env` và điền `JWT_SECRET` cùng `DB_PASSWORD` trước khi chạy backend. `JWT_SECRET` phải là khóa ngẫu nhiên Base64 có ít nhất 32 byte; ứng dụng không dùng khóa JWT mặc định và sẽ dừng khởi động nếu chưa cấu hình. Với PostgreSQL local trong Docker Compose, đặt thông tin kết nối theo database local đã tạo. Không commit `.env` hoặc khóa thật.

Khi sử dụng VNPay, đặt `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` qua cấu hình môi trường. Backend không ghi secret hay dữ liệu ký VNPay ra log. Khóa từng nằm trong source hoặc log cần được thay mới ở nơi cấp khóa; cập nhật này không tự thay đổi khóa ở VNPay.

Thanh toán giả lập chỉ hoạt động khi có cả profile `demo` (`SPRING_PROFILES_ACTIVE=demo`) và `DEMO_PAYMENT_ENABLED=true`. Ngoài profile demo, kể cả cờ thanh toán được đặt true, API demo vẫn bị từ chối. Trong profile demo cờ mặc định true, có thể đặt false để tắt. Tài khoản admin chỉ được tự tạo trong profile này, với mật khẩu do `DEMO_ADMIN_PASSWORD` cung cấp; không có mật khẩu seed mặc định và không ghi đè tài khoản admin đã tồn tại. Môi trường bình thường không tự tạo tài khoản admin.

Access token và refresh token có trường `token_type` riêng. Token cũ chưa có trường này không được chấp nhận; người dùng cần đăng nhập lại sau cập nhật. API chỉ chấp nhận access token còn hạn, chưa bị thu hồi và có tài khoản đang hoạt động. Khi không kiểm tra được trạng thái thu hồi/tài khoản vì lỗi kho dữ liệu, request có token bị từ chối với 503. Refresh token chỉ dùng tại `/api/auth/refresh` trong body, không đặt làm Bearer token.

Toàn bộ API `/api/admin/emails` chỉ dành cho ADMIN. Customer/Product truyền danh tính đang đăng nhập vào service; USER chỉ đọc hồ sơ Customer của mình. Quyền CRUD sản phẩm vẫn dành cho ADMIN như trước.

## Retry email và toàn vẹn thanh toán voucher hóa đơn

Email gửi lỗi lần 1–4 được giữ `PENDING` với backoff 1, 2, 4, 8 phút; lần thứ 5 thành `FAILED` và không tự gửi lại. Worker cũng kết thúc dòng `PROCESSING` đã hết lease ở lần thứ 5 để không có lần gửi thứ 6. Changeset `v13-payment-integrity.xml` đưa thư legacy `FAILED` có attempts dưới 5 về `PENDING` và đổi `FAILED_PERMANENTLY` sang `FAILED`; khi bật SMTP sau migration, thư retry đến hạn có thể được gửi lại. Các trạng thái `SENT`, `SKIPPED`, `CANCELLED` được giữ nguyên.

Mỗi URL VNPay mới tạo một `vnpay_payment_attempt` lưu mã tham chiếu, merchant, số tiền chính xác và hạn 15 phút. Callback phải có chữ ký đúng, giao dịch đã phát hành, số tiền khớp cả attempt và đơn, merchant khớp, cả ResponseCode/TransactionStatus thành công và mã giao dịch VNPay hợp lệ/chưa được dùng. Đơn phải còn `CONFIRMED` và chưa thanh toán bằng giao dịch khác. Callback lặp cho cùng giao dịch thành công trả kết quả cũ; khóa Order và unique constraints ngăn ghi thanh toán lặp. URL cũ tạo trước migration không có attempt nên bị từ chối, cần tạo URL mới.

`VNPAY_RETURN_URL` mặc định trỏ backend `http://localhost:8080/api/payment/vnpay-return`; khi triển khai, đặt URL callback public đúng môi trường. Callback tới khi đơn đã hủy hoặc attempt hết hạn bị từ chối và không thay paidAt; nếu VNPay đã thu tiền, cần đối soát/hoàn tiền riêng. Đợt sửa này chưa triển khai IPN, truy vấn VNPay hoặc tự hoàn tiền và vẫn giữ luồng hiện tại duyệt `CONFIRMED` trước thanh toán.

Voucher được khóa theo bản ghi khi kiểm tra và tăng lượt dùng trong cùng transaction đặt hàng; request sau phải đọc quota đã được request trước commit. Nếu transaction đặt hàng rollback, lượt voucher cũng rollback. Version trên Voucher ngăn cập nhật quản trị cũ ghi đè quota vừa thay đổi. Thời điểm dùng voucher vẫn là lúc tạo đơn, chưa tự hoàn quota khi hủy đơn.

Template, font và ảnh con dấu hóa đơn đọc bằng classpath stream; PDF không còn phụ thuộc thư mục `src/main/resources` bên ngoài JAR. Font tiếng Việt được nạp từ bytes cho từng lần render, không đổi cấu hình FontFactory dùng chung giữa các request.

Kiểm thử PostgreSQL bổ sung chỉ chạy khi có `BUSINESS_TEST_DB_URL` trỏ tới **database test dùng riêng**, username `postgres`, password test `review-test-only`. `BusinessIntegrityPostgresTest` xóa dữ liệu test giữa các case, vì vậy không đặt biến này trỏ DB đang sử dụng. Không đặt biến thì suite này được skip, các unit/MVC tests vẫn chạy. Chạy `gradlew.bat test bootJar --offline` sau khi chuẩn bị DB test. `InvoiceJarSmoke` có thể chạy bằng Boot PropertiesLauncher với `loader.main=com.example.ecommerce.service.InvoiceJarSmoke` và `loader.path` trỏ thư mục test classes để kiểm tra tài nguyên nằm trong JAR mà không khởi động Spring/DB.

## Thông báo đơn hàng và email

Khi khách đặt hàng hoặc đơn chuyển sang `CONFIRMED`, `REJECTED`, `CANCELLED`, thông báo trong tài khoản và email chờ gửi được lưu cùng giao dịch của đơn. Email được gửi sau commit bằng worker bất đồng bộ; nếu SMTP tạm lỗi, worker thử lại theo lịch. Địa chỉ email tự sinh `@ecommerce.local` không được gửi đi.

Chạy `docker compose up -d postgres redis mailpit` để dùng SMTP local tại `localhost:1025`. Xem các email thử nghiệm trong Mailpit: [http://localhost:8025](http://localhost:8025). Với SMTP khác, cấu hình `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` qua biến môi trường; không lưu mật khẩu trong repository.

Người dùng đã đăng nhập xem `GET /api/notifications?page=0&size=12`, số chưa đọc qua `GET /api/notifications/unread-count`, và đánh dấu đã đọc bằng `PATCH /api/notifications/{id}/read`. Các API chỉ trả thông báo thuộc tài khoản hiện tại.

## Cấu trúc sau refactor

API đơn hàng nằm trong `OrderController`; API hóa đơn trong `InvoiceController`; API demo/VNPay trong `PaymentController`. Các đường dẫn, tham số, quyền và phản hồi giữ nguyên. `ReportController` gọi `ReportService`, SQL báo cáo nằm trong `ReportRepository`.

`InvoiceServiceImpl` nạp dữ liệu/kiểm quyền; `InvoiceHtmlRenderer` dựng HTML, `InvoicePdfRenderer` tạo PDF. `NotificationEmailComposer` dựng MIME và đính kèm PDF; `EmailOutboxWorker` giữ điều phối gửi và retry. `OrderNotificationContent` và `AbandonedCartEmailTemplate` dựng nội dung. Các renderer nằm trong `service/render`.

Luồng tạo đơn và callback được chia thành helper private, vẫn dùng transaction public method hiện có. Không thay cách tính tiền, rounding, state machine hoặc thời điểm tiêu lượt voucher. Chi tiết và kết quả kiểm thử nằm ở SUMMARY mục20. Bộ PostgreSQL opt-in hiện có14 test; chỉ dùng BUSINESS_TEST_DB_URL với database test riêng vì dữ liệu được xóa giữa các case.

## Nhập sản phẩm từ CSV

`POST /api/products/import` nhận `multipart/form-data` với trường `file` (tối đa 50 MB). Cần Bearer token của `ADMIN` hoặc `PRODUCT_OWNER`.

File UTF-8 có header `name,price,stock,status`. Mỗi bản ghi cần đủ bốn cột; để trống `status` sẽ được gán `ACTIVE`. Có thể dùng dấu ngoặc kép để bao tên chứa dấu phẩy, dấu ngoặc kép hoặc ký tự xuống dòng.

```csv
name,price,stock,status
"Ao, xanh",12.50,3,ACTIVE
Giay,25.00,0,
```

```bash
curl -X POST http://localhost:8080/api/products/import -H "Authorization: Bearer <token>" -F "file=@products.csv"
```

Phản hồi thành công: `{"total":2,"success":2,"failed":0}`. Bản ghi sai dữ liệu được bỏ qua và tính vào `failed`. File rỗng, header sai hoặc cú pháp CSV hỏng trả về 400 và hủy cả lần nhập.



## Getting started

To make it easy for you to get started with GitLab, here's a list of recommended next steps.

Already a pro? Just edit this README.md and make it your own. Want to make it easy? [Use the template at the bottom](#editing-this-readme)!

## Add your files

- [ ] [Create](https://docs.gitlab.com/ee/user/project/repository/web_editor.html#create-a-file) or [upload](https://docs.gitlab.com/ee/user/project/repository/web_editor.html#upload-a-file) files
- [ ] [Add files using the command line](https://docs.gitlab.com/ee/gitlab-basics/add-file.html#add-a-file-using-the-command-line) or push an existing Git repository with the following command:

```
cd existing_repo
git remote add origin https://gitlab.fis.vn/pb8-tts-dev/BE.git
git branch -M main
git push -uf origin main
```

## Integrate with your tools

- [ ] [Set up project integrations](https://gitlab.fis.vn/pb8-tts-dev/BE/-/settings/integrations)

## Collaborate with your team

- [ ] [Invite team members and collaborators](https://docs.gitlab.com/ee/user/project/members/)
- [ ] [Create a new merge request](https://docs.gitlab.com/ee/user/project/merge_requests/creating_merge_requests.html)
- [ ] [Automatically close issues from merge requests](https://docs.gitlab.com/ee/user/project/issues/managing_issues.html#closing-issues-automatically)
- [ ] [Enable merge request approvals](https://docs.gitlab.com/ee/user/project/merge_requests/approvals/)
- [ ] [Set auto-merge](https://docs.gitlab.com/ee/user/project/merge_requests/merge_when_pipeline_succeeds.html)

## Test and Deploy

Use the built-in continuous integration in GitLab.

- [ ] [Get started with GitLab CI/CD](https://docs.gitlab.com/ee/ci/quick_start/)
- [ ] [Analyze your code for known vulnerabilities with Static Application Security Testing (SAST)](https://docs.gitlab.com/ee/user/application_security/sast/)
- [ ] [Deploy to Kubernetes, Amazon EC2, or Amazon ECS using Auto Deploy](https://docs.gitlab.com/ee/topics/autodevops/requirements.html)
- [ ] [Use pull-based deployments for improved Kubernetes management](https://docs.gitlab.com/ee/user/clusters/agent/)
- [ ] [Set up protected environments](https://docs.gitlab.com/ee/ci/environments/protected_environments.html)

***

# Editing this README

When you're ready to make this README your own, just edit this file and use the handy template below (or feel free to structure it however you want - this is just a starting point!). Thanks to [makeareadme.com](https://www.makeareadme.com/) for this template.

## Suggestions for a good README

Every project is different, so consider which of these sections apply to yours. The sections used in the template are suggestions for most open source projects. Also keep in mind that while a README can be too long and detailed, too long is better than too short. If you think your README is too long, consider utilizing another form of documentation rather than cutting out information.

## Name
Choose a self-explaining name for your project.

## Description
Let people know what your project can do specifically. Provide context and add a link to any reference visitors might be unfamiliar with. A list of Features or a Background subsection can also be added here. If there are alternatives to your project, this is a good place to list differentiating factors.

## Badges
On some READMEs, you may see small images that convey metadata, such as whether or not all the tests are passing for the project. You can use Shields to add some to your README. Many services also have instructions for adding a badge.

## Visuals
Depending on what you are making, it can be a good idea to include screenshots or even a video (you'll frequently see GIFs rather than actual videos). Tools like ttygif can help, but check out Asciinema for a more sophisticated method.

## Installation
Within a particular ecosystem, there may be a common way of installing things, such as using Yarn, NuGet, or Homebrew. However, consider the possibility that whoever is reading your README is a novice and would like more guidance. Listing specific steps helps remove ambiguity and gets people to using your project as quickly as possible. If it only runs in a specific context like a particular programming language version or operating system or has dependencies that have to be installed manually, also add a Requirements subsection.

## Usage
Use examples liberally, and show the expected output if you can. It's helpful to have inline the smallest example of usage that you can demonstrate, while providing links to more sophisticated examples if they are too long to reasonably include in the README.

## Support
Tell people where they can go to for help. It can be any combination of an issue tracker, a chat room, an email address, etc.

## Roadmap
If you have ideas for releases in the future, it is a good idea to list them in the README.

## Contributing
State if you are open to contributions and what your requirements are for accepting them.

For people who want to make changes to your project, it's helpful to have some documentation on how to get started. Perhaps there is a script that they should run or some environment variables that they need to set. Make these steps explicit. These instructions could also be useful to your future self.

You can also document commands to lint the code or run tests. These steps help to ensure high code quality and reduce the likelihood that the changes inadvertently break something. Having instructions for running tests is especially helpful if it requires external setup, such as starting a Selenium server for testing in a browser.

## Authors and acknowledgment
Show your appreciation to those who have contributed to the project.

## License
For open source projects, say how it is licensed.

## Project status
If you have run out of energy or time for your project, put a note at the top of the README saying that development has slowed down or stopped completely. Someone may choose to fork your project or volunteer to step in as a maintainer or owner, allowing your project to keep going. You can also make an explicit request for maintainers.


## Requirement workflow (REQ-01 → REQ-05)

Implementation details, compatibility notes and validation: see SUMMARY.md section21.

- Add/update/delete items while PENDING: POST /api/orders/{id}/items; PATCH/DELETE /api/orders/{id}/items/{productId}. Repeated products merge, max99, snapshot price, stock delta and database unique constraint.
- Checkout: POST /api/orders/{id}/checkout with UUID Idempotency-Key. Replay receipt24h. Main flow: PENDING → AWAITING_PAYMENT → PAID → CONFIRMED → COMPLETED. ADMIN confirmation requires payment first.
- Callback: POST /api/payments/callback with paymentId/orderId/amount/result/signature. HMAC-SHA256 canonical payload id|orderId|amount|result (decimal trailing zeros stripped). PAYMENT_HMAC_SECRET is required.
- Demo mock: POST /mock-payment/payments/{paymentId}/complete?result=SUCCESS or FAILED. Only demo profile exposes these routes. Timeout15m, demo1m, sweep60s. Late success on a canceled order requires refund review.
- ORDER_PAID email is transactionally queued once even when SMTP is disabled. Thymeleaf HTML; worker polls10s, batch50;5failed attempts; backoff1m or demo5s. ADMIN resend only FAILED via POST /api/admin/emails/{id}/resend. Old order emails opt-in with app.notification.legacy-order-emails=true.
- ADMIN Jasper: GET /api/reports/RPT_REVENUE_DAILY metadata; POST /api/reports/RPT_REVENUE_DAILY/export with format PDF/XLSX and params fromDate/toDate (yyyy-MM-dd), optional customerId/minAmount. Dates inclusive,max92days, UTC+7 grouping, zero-revenue dates included.
- ADMIN dashboard: GET /api/admin/dashboard?date=2026-10-07, four tasks on dashboardExecutor4/4/queue50, timeout1500ms each, partial200 or busy503. X-Trace-Id correlates request/task logs. Demo mode=sequential and app.demo.dashboard.delay/fail allow comparison/fault injection.

Before migrating an existing database, check the timezone used by legacy paid_at values. Set LEGACY_PAID_AT_ZONE=UTC if already UTC; default Asia/Ho_Chi_Minh migrates old local values to UTC and preserves paid_at_before_utc. Duplicate legacy item lines are merged preserving their historical totals. Migrations were verified only on disposable databases, not applied to your current database by this task.

For a fresh demo database, spring.profiles.active=demo selects Liquibase demo fixtures201..205 and requires DEMO_ADMIN_PASSWORD. Avoid activating demo against production. Mailpit supports demo SMTP with auth/TLS false; configure MAIL_HOST/PORT/ENABLED/FROM. Normal environments retain authenticated TLS SMTP checks. Set JWT_SECRET and PAYMENT_HMAC_SECRET yourself; no built-in production secrets.

To run PostgreSQL integration tests, point BUSINESS_TEST_DB_URL at a dedicated disposable PostgreSQL database (userpostgres,passwordreview-test-only by test configuration). Tests truncate data. Run gradlew.bat test bootJar; without the opt-in database variable, PostgreSQL cases are skipped. Never point the variable at your application database.


## Frontend integration guide and reference cache

Send [API_FRONTEND.md](API_FRONTEND.md) to the frontend team: all58current operations, request/response examples, roles, business flows, errors, timezones, checkout retry and file download examples. It was verified against the running Boot JAR OpenAPI and controller/service contracts.

Report ParamSet metadata is cached locally for5minutes, max128entries per instance. REFERENCE_CACHE_ENABLED=false bypasses it; REFERENCE_CACHE_TTL changes its lifetime. Database metadata edits can take up toTTL to appear; restart clears the cache. Customer lookup and report data remain live queries. Invoice HTML/font/stamp resources are reused per JAR instance; invoice data and PDF documents are never cached/shared between customers. No stock/order/payment/permission/voucher usage cache was added. Measurements and limits are in SUMMARY.md section22.

## Product image upload

Manual Swagger test guide: [SWAGGER_TEST_GUIDE.md](SWAGGER_TEST_GUIDE.md), with 287 cases covering 59 method/path pairs, workflow order, roles, request/response examples, database checks, Cloudinary upload and payment/mail failure scenarios. Supporting CSV fixtures, callback signing helper and results template are in scripts/swagger-tests. The guide is a test plan, not a claim that all cases have been executed.

ADMIN can PUT /api/products/{id} as multipart/form-data with data (application/json UpdateProductRequest) and optional image (JPEG/PNG, max 5 MiB, max 25 million pixels). JSON PUT remains available. New images upload to Cloudinary; ProductResponse.imageUrl contains its HTTPS secure_url. Configure CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET in backend .env, and optionally CLOUDINARY_FOLDER (default ecommerce/products). Credentials are never sent to frontend. Missing credentials return 503 only on upload; provider failures return sanitized 502. Cloudinary timeout is 30 seconds. A failed DB update requests deletion of the newly uploaded asset by public_id; cleanup failure logs its public_id for manual reconciliation. Older assets are retained because their URLs may still be in use. Legacy local image URLs continue to be served from PRODUCT_IMAGE_DIRECTORY (default uploads/products); this task does not migrate existing images. See API_FRONTEND.md section 4.49 for frontend/Postman examples and errors.

Cloudinary SDK setup and upload response: https://cloudinary.com/documentation/java_integration and https://cloudinary.com/documentation/java_image_and_video_upload.

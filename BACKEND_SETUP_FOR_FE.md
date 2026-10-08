# Hướng dẫn setup backend trên máy frontend

Đối chiếu source ngày 08/10/2026. Dành cho người nhận repository/source backend để tự build và chạy trên máy riêng. Hướng dẫn chính dùng Windows + PowerShell; mục cuối có lệnh tương đương macOS/Linux.

## 1. Sau khi setup sẽ có những gì?

```text
Frontend (localhost:3000 hoặc localhost:5173)
                 ↓ HTTP / Bearer accessToken
Spring Boot backend (localhost:8080, chạy trên máy)
       ├── PostgreSQL Docker: localhost:5432
       ├── Redis Docker: localhost:6379
       ├── Mailpit Docker: localhost:1025 → xem mail localhost:8025
       └── Cloudinary HTTPS: tùy chọn cho upload ảnh

pgAdmin Docker (localhost:5050) → PostgreSQL bằng host postgres:5432
```

Database nằm trên máy FE, độc lập database của người viết BE. Frontend chỉ gọi HTTP API của backend, không kết nối PostgreSQL trực tiếp và không cần biết mật khẩu database. Dữ liệu trên máy tác giả không tự xuất hiện sau git clone: Liquibase tạo schema, profile demo tạo dữ liệu mẫu; muốn thêm dữ liệu khác thì dùng API/import CSV hoặc bản backup được bàn giao riêng.

Luồng FE có thể chạy ngay: đăng ký/đăng nhập, catalog, giỏ hàng, tạo đơn, checkout, mock thanh toán, trạng thái đơn, email vào Mailpit, hóa đơn và báo cáo. Upload Cloudinary cần credentials riêng hoặc được cấp cho môi trường dev. VNPay sandbox là tùy chọn, không phải điều kiện bắt buộc để boot backend.

## 2. Phần mềm cần cài

| Công cụ | Yêu cầu | Mục đích |
|---|---|---|
| JDK | **Java 21**, cài JDK chứ không chỉ JRE | Compile/run Spring Boot |
| Docker Desktop | Có Docker Engine và Compose v2; Windows chạy Linux containers | PostgreSQL, Redis, pgAdmin, Mailpit |
| Git | Cần nếu nhận source qua repository | Clone/pull source |
| PowerShell | Windows PowerShell 5.1 hoặc PowerShell 7 | Chạy lệnh và script setup |
| IDE | IntelliJ IDEA/VS Code tùy chọn | Không bắt buộc để build |
| Browser | Chrome/Edge/Firefox | Swagger, Mailpit, pgAdmin |

Cài [Eclipse Temurin JDK 21](https://adoptium.net/temurin/releases/?version=21), chọn đúng Windows/x64 hoặc nền tảng máy mình. Cài [Docker Desktop theo hướng dẫn Windows chính thức](https://docs.docker.com/desktop/setup/install/windows-install/), hoàn tất WSL2/virtualization nếu bộ cài yêu cầu, rồi mở Docker Desktop và chờ Engine sẵn sàng.

Project đã có **Gradle Wrapper 8.14.3** (`gradlew`, `gradlew.bat`, wrapper JAR). Không cần cài Gradle/Maven riêng. Lần đầu wrapper tải Gradle và dependencies, cần Internet tới Gradle/Maven Central và registry Docker; không chạy `--offline` ở lần đầu.

Kiểm tra trong PowerShell mới mở sau khi cài:

```powershell
java -version
javac -version
docker version
docker compose version
git --version
```

java và javac phải là21. `docker version` phải có cả Client/Server; chỉ Client hoặc báo daemon không chạy thì chưa sẵn sàng. Nếu nhiều JDK, đặt JAVA_HOME vào thư mục JDK21, thêm `%JAVA_HOME%\bin` vào PATH và mở terminal mới. Không đặt JAVA_HOME tới thư mục bin.

Các port mặc định cần trống:8080,5432,6379,5050,1025,8025; frontend3000/5173. Máy đã có PostgreSQL/Redis/container khác chiếm port thì xem mục13 thay vì xóa dữ liệu đang dùng.

## 3. Nhận source đầy đủ

### Qua Git

```powershell
git clone "URL_REPOSITORY_BACKEND_DUOC_BAN_GIAO"
Set-Location "DUONG_DAN_THU_MUC_BE_VUA_CLONE"
```

URL/đường dẫn trên là chỗ cần thay, không phải URL repo có sẵn. Nếu nhóm dùng branch riêng, checkout đúng branch/commit người viết BE bàn giao. Không tự giả định nhánh main đã có thay đổi mới nhất.

### Qua ZIP

Giải nén rồi mở PowerShell tại **thư mục chứa build.gradle và gradlew.bat**, không phải thư mục cha. Nên dùng đường dẫn ngắn, ví dụ `C:\Projects\Ecommerce\BE`.

### Các file bắt buộc cần có

```text
build.gradle, settings.gradle
gradlew, gradlew.bat
gradle/wrapper/gradle-wrapper.jar
gradle/wrapper/gradle-wrapper.properties
docker-compose.yml
docker-compose.fe.yml
.env.example
scripts/setup/Initialize-FeEnvironment.ps1
src/main/java/... (toàn bộ source)
src/main/resources/application.yml và application-demo.yml
src/main/resources/db/changelog/... (toàn bộ migrations)
src/main/resources/reports/... và templates/... cùng font/ảnh resource liên quan
```

Người gửi cần đưa cả các file mới/untracked vào source bàn giao và commit/push nếu FE nhận bằng Git. `git clone` chỉ lấy nội dung đã push, không lấy thay đổi đang nằm riêng trên máy tác giả. Không cần gửi `.env`, `.gradle`, `build`, `.idea` hoặc uploads chứa ảnh cũ; nếu database cần ảnh local cũ thì bàn giao ảnh riêng theo thỏa thuận. Cloudinary credentials không tự đi theo source.

## 4. Tạo .env riêng cho máy FE

Tại thư mục BE, chạy:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\setup\Initialize-FeEnvironment.ps1
```

Script chỉ tạo `.env` nếu chưa có, không ghi đè file hiện có. Nó đọc `.env.example`, tự sinh JWT_SECRET512bit dạng Base64, PAYMENT_HMAC_SECRET riêng, mật khẩu admin demo ngẫu nhiên và cấu hình Mailpit local. Script không in giá trị secret. `ExecutionPolicy Bypass` chỉ áp dụng cho tiến trình đang chạy, không đổi policy toàn máy.

Mở `.env` để xem mật khẩu `DEMO_ADMIN_PASSWORD` khi đăng nhập Swagger. ADMIN username là `admin`. File `.env` đã được ignore Git, không đưa file này vào repository hoặc bundle frontend.

### Cấu hình chính do script tạo

```properties
JWT_SECRET=KHOA_BASE64_NGAU_NHIEN_DO_SCRIPT_TAO
PAYMENT_HMAC_SECRET=KHOA_RIENG_DO_SCRIPT_TAO
DB_USERNAME=root
DB_PASSWORD=password
SPRING_PROFILES_ACTIVE=demo
spring.profiles.active=demo
DEMO_PAYMENT_ENABLED=true
DEMO_ADMIN_PASSWORD=MAT_KHAU_NGAU_NHIEN_DO_SCRIPT_TAO
PAYMENT_BASE_URL=http://localhost:8080
MAIL_ENABLED=true
MAIL_HOST=localhost
MAIL_PORT=1025
MAIL_FROM=fe.test@ecommerce.local
MAIL_USERNAME=
MAIL_PASSWORD=
MAIL_SMTP_AUTH=false
MAIL_SMTP_STARTTLS=false
MAIL_SMTP_STARTTLS_REQUIRED=false
app.cors.allowed-origins=http://localhost:3000,http://127.0.0.1:3000,http://localhost:5173,http://127.0.0.1:5173
```

Block trên giải thích cấu hình, **không dùng literal KHOA_.../MAT_KHAU_... để chạy**. DB_PASSWORD=password là mật khẩu PostgreSQL dev đang định nghĩa trong docker-compose.yml; không phải mật khẩu admin Spring/pgAdmin. Backend không đọc DB_PASSWORD để đổi mật khẩu container PostgreSQL.

`.env` được import như file properties nên viết `KEY=value`, không thêm `export`, không bọc giá trị trong dấu nháy. Chạy backend từ thư mục BE để tìm đúng file. Biến môi trường/arguments của IDE có thể override giá trị trong file; nếu sửa file vẫn không có tác dụng, kiểm cả environment/Run Configuration.

JWT_SECRET dùng ký JWT; PAYMENT_HMAC_SECRET dùng mock callback; VNPAY_HASH_SECRET là khóa merchant VNPay. Ba khóa có mục đích riêng. JWT cần ngẫu nhiên Base64 ít nhất32byte; khóa do script sinh64byte là hợp lệ. Đổi JWT key khiến token cũ không dùng được, cần login lại.

### Nếu đã có .env

Script sẽ dừng và giữ nguyên cấu hình. Mở file hiện có, đối chiếu bảng/mẫu trên, đặc biệt DB_PASSWORD, profile demo, MAIL_HOST/PORT và CORS. Không tự chạy script ghi đè chỉ để sửa một dòng.

## 5. Chạy các dịch vụ Docker

Khởi động Docker Desktop trước, sau đó tại BE:

```powershell
docker compose -f docker-compose.yml -f docker-compose.fe.yml up -d
docker compose -f docker-compose.yml -f docker-compose.fe.yml ps
```

File chính cung cấp PostgreSQL15/Redis7/pgAdmin; file bổ sung FE cung cấp Mailpit. Docker hỗ trợ ghép nhiều file theo thứ tự `-f`, theo [hướng dẫn Compose chính thức](https://docs.docker.com/compose/how-tos/multiple-compose-files/merge/). Dùng **cùng hai file** cho các lệnh up/ps/logs/stop sau này.

Kiểm tra database và Redis:

```powershell
docker compose -f docker-compose.yml -f docker-compose.fe.yml exec postgres pg_isready -U root -d ecommerce_db
docker compose -f docker-compose.yml -f docker-compose.fe.yml exec redis redis-cli ping
```

PostgreSQL cần `accepting connections`; Redis cần `PONG`. Compose hiện không khai báo healthcheck/readiness dependency cho backend, nên đợi kết quả kiểm tra này trước bootRun. Database ecommerce_db được image PostgreSQL tạo ở lần đầu; chưa cần tự tạo bảng hoặc chạy SQL migration bằng tay.

| Dịch vụ | Địa chỉ khi backend/FE chạy trên máy |
|---|---|
| PostgreSQL | localhost:5432; DB ecommerce_db; user root; password password |
| Redis | localhost:6379 |
| pgAdmin | http://localhost:5050; admin@admin.com / admin |
| Mailpit SMTP | localhost:1025; không auth/TLS trong demo |
| Mailpit UI | http://localhost:8025 |

Docker Compose này **chưa chạy backend Java**; muốn có API8080 phải làm bước6. Thiết lập này dành cho máy dev riêng, không phải cấu hình deploy public.

## 6. Chạy backend lần đầu

### Cách A: Gradle bootRun

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=demo"
```

Giữ terminal này mở. Lần đầu tải dependencies và chạy Liquibase nên có thể lâu. Chờ log `Started EcommerceApplication` và thông báo web server port8080; không dừng terminal khi build đang tải dependency.

Liquibase tạo schema và migrations gồm image_url/payment/history/report/outbox. Demo seed tạo dữ liệu mẫu và tài khoản ADMIN nếu chưa có. Không đổi `spring.jpa.hibernate.ddl-auto` sang create/update và không tắt Liquibase để vượt lỗi schema.

Nếu admin đã tồn tại, seed không thay password; DEMO_ADMIN_PASSWORD mới không reset mật khẩu cũ. Không đăng ký public username admin trước khi demo seed chạy, vì public register chỉ cấp USER.

### Cách B: build JAR rồi chạy

```powershell
.\gradlew.bat clean test bootJar
java -jar .\build\libs\ecommerce-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

Chạy lệnh java từ **thư mục BE**, không cd vào build/libs, để `.env` được đọc. Nếu có thay đổi version/tên artifact, dùng file Boot JAR thật trong build/libs; không chạy file `-plain.jar`. Không cần chạy bootRun và JAR cùng lúc trên8080.

`test` chạy unit/MVC tests; integration PostgreSQL có điều kiện và được skip nếu chưa bật biến test. Build xanh không chứng minh mọi integration case đã chạy. Không đặt BUSINESS_TEST_DB_URL tới ecommerce_db dùng FE: các integration tests opt-in có thể xóa dữ liệu database được chỉ định.

### Cách C: IntelliJ IDEA

1. Open thư mục BE, import Gradle project.
2. Project SDK và Gradle JVM chọn JDK21.
3. Run class `com.example.ecommerce.EcommerceApplication`.
4. Working directory: thư mục BE; Active profiles: demo (hoặc program argument `--spring.profiles.active=demo`).
5. Kiểm không còn environment cũ override DB_PASSWORD/JWT/profile/SMTP.

IntelliJ không cần Lombok plugin để Gradle compile, nhưng plugin/annotation processing giúp editor không báo sai getter/setter. MapStruct classes được annotation processor sinh khi build; không tự viết lại generated mapper.

## 7. Kiểm tra setup thành công trong khoảng 10 phút

### 7.1. Swagger và catalog

Mở:

- Swagger: `http://localhost:8080/swagger-ui/index.html`.
- OpenAPI: `http://localhost:8080/v3/api-docs`.

GET `/api/products?page=0&size=20` →200 Page. Nếu demo seed chạy, có iPhone16/ốp/AirPods/iPhone13 mẫu. ID10/20/30/40 chỉ đáng tin trên DB demo mới không xung đột ID; nếu có dữ liệu trước, dùng id thực từ GET.

### 7.2. Đăng nhập ADMIN

POST `/api/auth/login`:

```json
{"username":"admin","password":"THAY_BANG_DEMO_ADMIN_PASSWORD_TRONG_ENV"}
```

Response200 có accessToken/refreshToken/role ADMIN. Trong Swagger Authorize, dán accessToken; GET `/api/admin/dashboard` →200. Không dùng mật khẩu pgAdmin `admin` hoặc PostgreSQL `password` làm mật khẩu Spring ADMIN.

### 7.3. Tạo tài khoản khách

Clear Authorization rồi POST `/api/auth/register`:

```json
{"username":"feuser20261008","password":"FrontendTest123!","fullName":"Khách test frontend","email":"feuser20261008@example.com","phone":"0901234567"}
```

201 trả text, chưa có token. Username chỉ chữ/số, không underscore/khoảng trắng. Đổi username/email nếu đã có. Login cùng tài khoản →200; ghi accessToken và **customerId**. Không dùng userId làm customerId.

### 7.4. Một đơn thanh toán demo

Authorize USER vừa tạo. Chọn product ACTIVE có stock>0 từ GET. POST `/api/orders`:

```json
{"customerId":123,"items":[{"productId":20,"quantity":1}]}
```

Thay123 và20 bằng ID thật. Ghi order.id. POST `/api/orders/{id}/checkout`, header Idempotency-Key là UUID mới (PowerShell `[guid]::NewGuid().ToString()`), không body. Response200 AWAITING_PAYMENT, ghi paymentId. Ngay sau đó POST `/mock-payment/payments/{paymentId}/complete?result=SUCCESS` →200; GET order →PAID và paidAt có giá trị.

Demo timeout1phút nên không dừng quá lâu giữa checkout và complete. Checkout phải có UUID; click thử nhiều lần thì reuse cùng key để không tạo thanh toán khác. Nếu ngoài demo thì mock route không có; đây là lý do hướng dẫn FE chọn profile demo.

### 7.5. Email và PDF

Mở `http://localhost:8025`, chờ worker gửi ORDER_PAID của đơn vừa thanh toán. Mailpit giữ mail trong môi trường local, không gửi đến hộp thư thật của khách.

GET `/api/orders/{id}/invoice` với USER chính chủ →200 PDF, tải mở được tiếng Việt. ADMIN có thể PATCH status PAID→CONFIRMED→COMPLETED; không duyệt PENDING→CONFIRMED trực tiếp.

Tài liệu kiểm thử đầy đủ: [SWAGGER_TEST_GUIDE.md](SWAGGER_TEST_GUIDE.md). Hợp đồng request/response cho FE: [API_FRONTEND.md](API_FRONTEND.md).

## 8. Nối frontend vào backend local

### Vite

Trong **project frontend**, tạo .env.local:

```properties
VITE_API_BASE_URL=http://localhost:8080
```

```javascript
const API_BASE = import.meta.env.VITE_API_BASE_URL;
const response = await fetch(`${API_BASE}/api/products?page=0&size=20`);
const products = await response.json();
```

### Next.js

```properties
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
```

```javascript
const API_BASE = process.env.NEXT_PUBLIC_API_BASE_URL;
```

Vite/Next examples tùy framework thực tế của nhóm; API_BASE ở đây là **origin không có /api cuối**. Khi dùng config baseURL đã có /api thì routes phải đổi tương ứng, tránh `/api/api/products`. Restart FE dev server sau khi đổi .env.local.

API bảo vệ:

```javascript
await fetch(`${API_BASE}/api/orders/my-orders?page=0&size=20`, {
  headers: { Authorization: `Bearer ${accessToken}` }
});
```

CORS mặc định trong code chỉ3000; script setup đã thêm3000/5173 và127.0.0.1. Nếu dùng port/hostname khác, sửa **backend .env**:

```properties
app.cors.allowed-origins=http://localhost:3000,http://localhost:5173,http://localhost:4200
```

Restart backend. Origin phải đúng scheme/host/port, không có path hoặc dấu `/` cuối. Không cần `mode:no-cors`. Giữ cả127.0.0.1 nếu FE đang mở bằng địa chỉ đó. Project chưa ánh xạ CORS_ALLOWED_ORIGINS riêng, nên dùng key `app.cors.allowed-origins` như trên.

Refresh token chỉ gửi trong body POST refresh, không làm Bearer. Dùng response error codes để xử lý401/403, không tự tính lại số tiền thanh toán. Invoice/report trả binary Blob; không `.json()` response PDF/XLSX. JSON response không có wrapper data chung.

## 9. Cloudinary: bật khi FE cần test upload ảnh

Điền vào **backend .env**, không đặt trong VITE_/NEXT_PUBLIC_:

```properties
CLOUDINARY_CLOUD_NAME=TEN_CLOUD_DEV
CLOUDINARY_API_KEY=API_KEY_DEV
CLOUDINARY_API_SECRET=API_SECRET_DEV
CLOUDINARY_FOLDER=ecommerce/products
```

Nhận credentials dev qua kênh riêng hoặc dùng tài khoản Cloudinary dev của mình. Lấy thông tin theo [tài liệu cấu hình Java của Cloudinary](https://cloudinary.com/documentation/java_integration). Restart backend sau khi điền. Không cần unsigned upload preset vì BE upload có ký bằng credentials.

PUT `/api/products/{id}` hỗ trợ multipart: data là JSON application/json, image là JPEG/PNG≤5MiB. Cần ADMIN. Response imageUrl là HTTPS Cloudinary, frontend dùng trực tiếp `<img src={imageUrl}>`. Backend không tải ảnh mới vào uploads local. API product JSON vẫn chạy khi chưa cấu hình Cloudinary; upload lúc thiếu key trả503 IMAGE_STORAGE_NOT_CONFIGURED, provider lỗi trả502 IMAGE_STORAGE_ERROR.

Frontend chỉ gửi file về BE, không gửi API secret. Chỉ multipart file được BE kiểm5MB; việc gửi imageUrl trong JSON không làm backend tự tải file URL để đo kích thước.

## 10. VNPay và SMTP thật là cấu hình tùy chọn

Mock payment đã đủ để FE phát triển luồng checkout/PAID. PAYMENT_HMAC_SECRET tự sinh không phải khóa VNPay. Muốn test VNPay sandbox điền VNPAY_TMN_CODE/VNPAY_HASH_SECRET/VNPAY_RETURN_URL vào backend .env, dùng merchant/card test được cấp. Cần checkout trước lấy URL; callback return controller hiện redirect cố định `http://localhost:3000/orders?payment=success|failed`. FE5173 vẫn dùng mock bình thường; nếu test VNPay ở5173 phải thống nhất redirect với người viết BE.

SMTP thật không bắt buộc để setup local. Nếu thay Mailpit bằng Gmail/SMTP, cần MAIL_ENABLED=true, host/port, username/password phù hợp, MAIL_FROM trùng MAIL_USERNAME và auth/starttls/starttls.required=true theo validation hiện tại. Giữ profile demo cho Mailpit không auth/TLS; bỏ demo nhưng vẫn MAIL_ENABLED=true với Mailpit hiện sẽ bị validation credentials chặn. Khi không test mail, đặt MAIL_ENABLED=false và restart; thanh toán vẫn ghi outbox nhưng worker không gửi.

## 11. pgAdmin: xem database trên máy FE

1. Mở `http://localhost:5050`, đăng nhập `admin@admin.com` / `admin`.
2. Add New Server → General Name=`Ecommerce local`.
3. Connection: Host=`postgres`, Port=`5432`, Maintenance database=`ecommerce_db`, Username=`root`, Password=`password`.
4. Save → Servers → Ecommerce local → Databases → ecommerce_db → Schemas → public → Tables.
5. Chuột phải **ecommerce_db** → Query Tool để chạy SQL. Tab SQL cạnh Dashboard chỉ hiển thị SQL của object, không phải query editor.

pgAdmin chạy trong Docker nên host postgres, không localhost. Backend chạy trên máy nên DB host localhost. Nếu pgAdmin không có server, phải đăng ký như trên; không đồng nghĩa database bị mất. Compose hiện chưa mount volume dữ liệu pgAdmin nên khi recreate container danh sách server có thể mất, PostgreSQL vẫn giữ dữ liệu trong postgres_data.

Ví dụ SQL chỉ đọc:

```sql
SELECT id,name,price,stock,status,image_url FROM product ORDER BY id ASC;
SELECT id,customer_id,status,total_amount,paid_at FROM orders ORDER BY id DESC;
```

Nếu query báo current transaction is aborted, chạy riêng `ROLLBACK;` rồi tìm lỗi đầu tiên. Không cần chạy script seed Word trên database demo mới vì demo migrations đã có sản phẩm mẫu; source guide có script thêm riêng khi cần.

## 12. Làm việc hằng ngày và cập nhật source

Mỗi ngày mở Docker Desktop, start services nếu đã stop:

```powershell
docker compose -f docker-compose.yml -f docker-compose.fe.yml up -d
.\gradlew.bat bootRun --args="--spring.profiles.active=demo"
```

Dừng backend: Ctrl+C ở terminal Java. Dừng services và giữ dữ liệu:

```powershell
docker compose -f docker-compose.yml -f docker-compose.fe.yml stop
```

PostgreSQL lưu trong named volume postgres_data. Redis và Mailpit hiện không mount volume; dữ liệu token/mail có thể mất khi recreate containers, cần login lại. Không dùng `down -v` để cập nhật source vì lệnh đó xóa volume/database.

Khi người viết BE cập nhật repository: dừng backend, `git pull` đúng branch, đọc thay đổi .env.example/migrations, bổ sung key mới vào .env, build/run lại. Không chép .env.example đè .env đang dùng. Liquibase tự chạy changeset mới; không sửa checksum của migration đã chạy để vượt lỗi mà không hỏi tác giả.

Không cần xóa database để thêm image_url hoặc nhận migrations mới. Nếu cần reset toàn bộ dữ liệu test, thống nhất trước và dùng môi trường mới; tài liệu này không yêu cầu reset DB.

## 13. Lỗi thường gặp và cách xử lý

| Dấu hiệu | Nguyên nhân thường gặp | Cách xử lý |
|---|---|---|
| Could not find Java21 / Unsupported class file | JDK sai/Gradle JVM sai | Cài JDK21, kiểm java/javac/JAVA_HOME/IDE Gradle JVM |
| gradlew bị thiếu/JAR wrapper lỗi | Source ZIP/commit thiếu wrapper | Bàn giao đủ gradle/wrapper, dùng wrapper dự án |
| Gradle không tải distribution/dependency | Proxy/firewall/Internet | Kiểm kết nối Gradle/Maven Central; cấu hình proxy tại máy dev, không commit credentials |
| Docker cannot connect to daemon | Docker Desktop chưa chạy | Mở app, chờ Engine, kiểm docker version có Server |
| Ports are not available 5432/6379/5050 | Dịch vụ khác chiếm port | Kiểm port/process; đổi host port trên bản cấu hình local theo mục13.1 |
| JWT_SECRET must be configured | .env thiếu/không được đọc | Tạo key bằng setup script, chạy đúng working directory |
| WeakKeyException/Base64 decode error | JWT key ngắn/không Base64 | Dùng key ít nhất32byte Base64, không dùng literal placeholder |
| PAYMENT_HMAC_SECRET must be configured | Chưa có key riêng | Script tạo key; bắt buộc cả khi không dùng VNPay |
| SCRAM authentication no password provided | DB_PASSWORD rỗng | Điền password của DB thật; dev compose mới là password |
| password authentication failed | .env khác password volume PostgreSQL | Credential chỉ init lần đầu; đổi compose env không đổi password trong volume cũ |
| Connection refused localhost5432 | DB chưa ready/port khác | pg_isready, ps/logs; cấu hình đúng JDBC URL nếu đổi port |
| Redis connection refused / auth503 | Redis chưa chạy/port sai | redis-cli ping; đặt REDIS_HOST/REDIS_PORT đúng |
| DEMO_ADMIN_PASSWORD must be configured | Demo chưa có admin nhưng mật khẩu rỗng | Chạy helper trên source mới hoặc điền mật khẩu riêng và restart |
| Admin login401 sau đổi DEMO_ADMIN_PASSWORD | Admin đã tồn tại từ seed lần trước | Dùng mật khẩu tạo lần đầu; env mới không reset row |
| Login admin được nhưng role USER | Đã register admin trước seed | Không có public API đổi role; nhờ người quản lý database dev xử lý account đúng |
| MAIL_HOST/FROM/USERNAME required | Đã bật SMTP nhưng cấu hình chưa đủ | Dùng trọn Mailpit+profile demo hoặc MAIL_ENABLED=false |
| MAIL_SMTP_STARTTLS_REQUIRED must be true | Đang dùng SMTP thật/cấu hình ngoài demo | Điền3flags SMTP theo mục10; không trộn Mailpit và Gmail config |
| Mock payment404 | Chưa bật profile demo | bootRun explicit --spring.profiles.active=demo |
| Demo pay403 | Ngoài demo/flagfalse/sai chủ đơn | Chọn demo, flagtrue và đúng buyer |
| Order đã CANCELLED trước complete | Quá1phút timeoutdemo | Tạo checkout mới và complete ngay; SUCCESS muộn không hồi sinh order |
| Cloudinary upload503 | Chưa điền đủ3credentials | Điền backend.env và restart; catalog vẫn chạy |
| Cloudinary upload502 | Key sai/quota/network/provider | Kiểm dashboard credentials/network; không đưa secret vào FE |
| Upload ảnh413 | File>5MiB hoặc request>50MB | JPEG/PNG≤5242880bytes; CSV có giới hạn riêng50MB |
| Upload multipart415/500 | part data không application/json | Gửi BlobJSON typeapplication/json; xem mẫu trong API_FRONTEND |
| FE báo CORS | Origin không nằm allowlist | Sửa app.cors.allowed-origins, restart BE; không dùng no-cors |
| Frontend gọi sai URL | /api lặp hoặc localhost sai nơi chạy | API_BASE chỉ origin; browser localhost là máy đang mở browser |
| Port8080 already in use | bootRun/JAR/IDE đang chạy cùng lúc | Dừng backend cũ hoặc đổi server.port và FE baseURL |
| Liquibase table/constraint/checksum lỗi | Source thiếu migrations/DB có schema cũ thủ công | Giữ log lỗi đầu, xác nhận đúngbranch/schema; không tắt Liquibase hoặc xóavolume ngay |
| PDF font/template not found | Source bàn giao thiếu resources hoặc chạy code cũ | Pull đủresource, buildJAR mới; code dùng classpath |
| Swagger cache không thấy API mới | Process cũ/browser cũ | Restart đúngBEbuild và hard-refresh Swagger |

### 13.1. Đổi port có kiểm soát

Nếu PostgreSQL máy đã chiếm5432, đổi mapping trên **bản compose local** thành `5433:5432`; bên trong container vẫn5432. Đồng thời thêm backend.env:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5433/ecommerce_db
```

Nếu Redis đổi mapping thành6380:6379, thêm `REDIS_PORT=6380`. pgAdmin trong Docker vẫn dùng postgres:5432, không dùng host5433. Nếu backend đổiport:

```properties
server.port=8081
PAYMENT_BASE_URL=http://localhost:8081
VNPAY_RETURN_URL=http://localhost:8081/api/payment/vnpay-return
```

FE_API_BASE đổi8081, Swagger đổi8081; restart backend. Env upper-case tùy key: source đã dùng placeholder REDIS_PORT/PAYMENT_BASE_URL, còn JDBC URL/CORS/serverport dùng properties key như trên.

## 14. macOS/Linux

Cài JDK21, Docker/Compose, Git tương ứng. Clone/giải nén và vào BE. Nếu có PowerShell7 thì chạy helper bằng `pwsh -File ./scripts/setup/Initialize-FeEnvironment.ps1` như Windows.

Nếu không dùng PowerShell, tạo `.env` thủ công từ template:

```bash
cp .env.example .env
openssl rand -base64 64 | tr -d '\n'
```

Lệnh random in key ra terminal riêng của mình: dán vào JWT_SECRET. Sinh một key khác cho PAYMENT_HMAC_SECRET; đặt DEMO_ADMIN_PASSWORD riêng. Điền các giá trị DB/demo/mail/CORS theo mục4, thêm `spring.profiles.active=demo`. Không đưa output key vào issue/chat/README.

```bash
docker compose -f docker-compose.yml -f docker-compose.fe.yml up -d
chmod +x gradlew
./gradlew bootRun --args='--spring.profiles.active=demo'
```

Build/JAR:

```bash
./gradlew clean test bootJar
java -jar build/libs/ecommerce-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

cp ở trên chỉ dùng khi chưa có.env; nếu.env đã tồn tại thì sửa thủ công. Linux chạy Docker Engine thay Desktop cũng được nếu Composeplugin sẵn sàng; GUI pgAdmin/Mailpit vẫn truy cập qua browser.

## 15. Checklist bàn giao và hoàn tất

### Người viết backend bàn giao

- Source/branch/commit mới nhất, gồm migrations/resources và các file setup mới.
- Hướng dẫn này, API_FRONTEND.md, SWAGGER_TEST_GUIDE.md.
- Xác nhận dùng DB riêng trên máy FE, không tự nối database của người viết BE.
- Cloudinary/VNPay credentials dev qua kênh riêng nếu FE cần test các tích hợp đó; không gửi .env chứa mọi secret thật.
- Nếu FE cần dữ liệu ngoài seed, thống nhất CSV/backup riêng và phiên bản schema; không mặc định git có database.

### Máy FE đã setup xong khi

- java/javac21, DockerServer/Compose chạy được.
- PostgreSQL accepting connections, Redis PONG, .env đã sinh key riêng.
- Backend log Started, Swagger mở được và GET products200.
- Login admin roleADMIN, register/loginUSER được và nhận customerId.
- Tạo đơn→checkout→mockSUCCESS→PAID; Mailpit có mail và invoicePDF mở được.
- FE3000/5173 gọi catalog/API cóBearer không lỗiCORS.
- Nếu dùng Cloudinary: upload thật≤5MB, responseHTTPS và ảnh mở được.

Tài liệu được đối chiếu source hiện tại. Đã kiểm tra script trên file tạm (JWT512bit, HMAC256bit, demo/Mailpit/CORS và từ chối ghi đè), xác nhận compose ghép có4dịch vụ và chạy bootJar thành công. Chưa khởi động một database mới để chạy toàn bộ hướng dẫn trong lần viết tài liệu này; việc chạy hoàn chỉnh trên máy FE còn phụ thuộc JDK/Docker/port/network tại máy đó. Hướng dẫn không tự thay đổi database hay môi trường hiện có của người viết BE.

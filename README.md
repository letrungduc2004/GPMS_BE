# TLU GPMS - Hệ thống quản lý đồ án tốt nghiệp

Hướng dẫn cài đặt và chạy hệ thống trên máy cá nhân (local).

| Thành phần | Công nghệ | Địa chỉ local |
|---|---|---|
| Backend | Spring Boot 3.3.3, Java 17 | http://localhost:8080 |
| Frontend cán bộ (`Lecturer`) | React 19, Vite | http://localhost:5173 |
| Frontend sinh viên (`Student`) | React 19, Vite | http://localhost:5174 |
| Cơ sở dữ liệu | MySQL 8 | localhost:3306 |

Các lệnh bên dưới dùng PowerShell trên Windows.

## 1. Yêu cầu cài đặt

- JDK 17
- MySQL 8
- Node.js 22.12 trở lên
- Git

Không cần cài Maven vì dự án có sẵn Maven Wrapper (`mvnw.cmd`).

## 2. Tải mã nguồn

Backend và frontend nằm ở hai repo riêng:

```powershell
git clone https://github.com/letrungduc2004/GPMS_BE.git BE
git clone https://github.com/maithipham/Graduation-Project-Management-System FE
```

Nếu nhánh mặc định chưa phải bản cần chạy, chuyển sang nhánh nhóm đang dùng bằng `git switch <tên-nhánh>`.

```
├── BE/tlu_gpms_system/          # backend
│   ├── db_update/               # dữ liệu khởi tạo
│   └── src/main/resources/      # nơi đặt application.properties
└── FE/Frontend/
    ├── Lecturer/                # frontend cán bộ
    └── Student/                 # frontend sinh viên
```

## 3. Tạo cơ sở dữ liệu

Chạy trong MySQL Workbench hoặc MySQL CLI:

```sql
CREATE DATABASE tlu_gpms_system CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Chỉ cần tạo database rỗng. Backend tự tạo bảng trong lần chạy đầu tiên.

## 4. Chuẩn bị tài khoản dịch vụ

| Dịch vụ | Dùng để | Cần lấy |
|---|---|---|
| [Google Cloud Console](https://console.cloud.google.com/apis/credentials) | Đăng nhập | Client ID, Client secret |
| [Cloudinary](https://console.cloudinary.com) | Lưu file tải lên | Cloud name, API key, API secret |
| [SendGrid](https://app.sendgrid.com) | Gửi email | API key, email người gửi đã xác minh |
| [Google AI Studio](https://aistudio.google.com/apikey) | Tính năng AI (Gemini) | API key |

Với Google, tạo OAuth client loại **Web application** rồi khai báo:

- **Authorized JavaScript origins**: `http://localhost:5173`, `http://localhost:5174`
- **Authorized redirect URIs**: `http://localhost:5173/authenticate`, `http://localhost:5174/authenticate`

Nếu ứng dụng OAuth đang ở chế độ Testing, thêm email dùng để đăng nhập vào danh sách **Test users**.

## 5. Cấu hình backend

Tạo file `BE/tlu_gpms_system/src/main/resources/application.properties`, dán nội dung sau rồi thay các giá trị trong `<...>`:

```properties
spring.application.name=tlu_gpms_system

# MySQL
spring.datasource.url=jdbc:mysql://localhost:3306/tlu_gpms_system
spring.datasource.username=<tài khoản MySQL>
spring.datasource.password=<mật khẩu MySQL>
spring.jpa.open-in-view=false

# Google OAuth2
oauth2.client_id=<Google Client ID>
oauth2.client_secret=<Google Client secret>
oauth2.allowed-redirect-urls=http://localhost:5173/authenticate,http://localhost:5174/authenticate
oauth2.grant_type=authorization_code

# JWT (thời gian tính bằng mili giây)
jwt.sign-key=<chuỗi ngẫu nhiên 64 ký tự>
jwt.time-expiration=900000
jwt.time-refresh=3600000

# Hibernate / JPA
spring.jpa.hibernate.ddl-auto=update
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect
spring.jpa.properties.hibernate.default_batch_fetch_size=20
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true
spring.jpa.properties.hibernate.format_sql=true

# Log
logging.level.org.hibernate.SQL=WARN
logging.level.org.hibernate.orm.jdbc.bind=WARN
logging.file.name=logs/gpms.log

# Giới hạn file tải lên
spring.servlet.multipart.max-file-size=50MB
spring.servlet.multipart.max-request-size=50MB

# Cloudinary
cloudinary.cloud_name=<cloud name>
cloudinary.api_key=<API key>
cloudinary.api_secret=<API secret>

# Email: để false khi không muốn gửi email thông báo từ máy local
gpms.mail.enabled=false
sendgrid.api-key=<SendGrid API key>
sendgrid.from=<email người gửi đã xác minh>

# AI (Gemini qua API tương thích OpenAI)
spring.ai.openai.api-key=<Gemini API key>
spring.ai.openai.base-url=https://generativelanguage.googleapis.com
spring.ai.openai.chat.completions-path=/v1beta/openai/v1/chat/completions
spring.ai.openai.chat.options.model=gemini-3.5-flash-lite
spring.ai.chat.memory.repository.jdbc.initialize-schema=never
```

Tạo giá trị cho `jwt.sign-key`:

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

> File này chứa mật khẩu và API key, đã có trong `.gitignore`. Không commit file này.

### Tài khoản quản trị đầu tiên

Hệ thống chỉ cho đăng nhập bằng email Google đã có trong cơ sở dữ liệu. Trước lần chạy đầu tiên, đổi giá trị `adminEmail` thành email Google của bạn trong file:

`BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/security/ApplicationInitConfig.java`

Đây là thay đổi riêng trên máy bạn, không nên commit.

## 6. Chạy backend

```powershell
cd BE/tlu_gpms_system
.\mvnw.cmd spring-boot:run
```

Lần chạy đầu tiên, backend tự tạo bảng, các role, tài khoản quản trị và danh mục học hàm, học vị. Mở http://localhost:8080, thấy JSON có `"code":2000` (chưa đăng nhập) là backend đã chạy.

## 7. Nạp dữ liệu khởi tạo

Chỉ làm **một lần**, sau khi backend đã chạy thành công lần đầu. Mở các file trong `BE/tlu_gpms_system/db_update/` bằng MySQL Workbench, chọn database `tlu_gpms_system` rồi chạy theo thứ tự:

1. `data_role_permissions.txt`
   - **Bắt buộc**: từ đầu file đến hết mục 3 (khoa, ngành, quyền và gán quyền cho role).
   - **Tùy chọn**: mục 5 (trưởng ngành giả để test). Đổi các email trong mục 5.1 thành email Google thật nếu muốn đăng nhập bằng những tài khoản này.
   - **Bỏ qua**: mục 4 và mục 6, chỉ dành cho cơ sở dữ liệu cũ.
2. `create_deadline_tables.sql`: chạy toàn bộ để tạo các mốc thời hạn mẫu.

Nếu đã đăng nhập trước khi nạp dữ liệu, hãy đăng xuất rồi đăng nhập lại để nhận quyền mới.

## 8. Cấu hình frontend

Tạo file `.env.local` trong từng thư mục frontend.

`FE/Frontend/Lecturer/.env.local`:

```properties
VITE_API_BASE_URL=http://localhost:8080
VITE_GOOGLE_CLIENT_ID=<Google Client ID>
VITE_GOOGLE_REDIRECT_URI=http://localhost:5173/authenticate
```

`FE/Frontend/Student/.env.local`:

```properties
VITE_API_BASE_URL=http://localhost:8080
VITE_GOOGLE_CLIENT_ID=<Google Client ID>
VITE_GOOGLE_REDIRECT_URI=http://localhost:5174/authenticate
```

- `VITE_GOOGLE_CLIENT_ID` phải giống `oauth2.client_id` của backend. Nếu để trống, frontend dùng Client ID mặc định trong code và đăng nhập sẽ lỗi khi backend dùng Client ID khác.
- Không đặt Client secret trong frontend.
- Sau khi sửa `.env.local`, khởi động lại frontend.

## 9. Chạy frontend

Mở hai cửa sổ PowerShell tại thư mục chứa `BE` và `FE`.

Frontend cán bộ:

```powershell
cd FE/Frontend/Lecturer
npm ci
npm run dev
```

Frontend sinh viên:

```powershell
cd FE/Frontend/Student
npm ci
npm run dev
```

`npm ci` chỉ cần chạy lần đầu hoặc khi thư viện thay đổi. Mở http://localhost:5173 và đăng nhập bằng email quản trị ở bước 5. Trang sinh viên cần tài khoản sinh viên đã được thêm vào hệ thống.

## 10. Lỗi thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| `Access denied for user` | Kiểm tra tài khoản, mật khẩu MySQL trong `application.properties` |
| `Unknown database 'tlu_gpms_system'` | Tạo database theo bước 3 |
| Backend không khởi động, báo lỗi về `jwt.sign-key` hoặc OpenAI API key | Điền đủ `jwt.sign-key` và `spring.ai.openai.api-key` |
| Google báo `redirect_uri_mismatch` | Kiểm tra redirect URI ở bước 4, phải trùng từng ký tự với `.env.local` |
| Chọn tài khoản Google xong vẫn không đăng nhập được | Kiểm tra email đã có trong hệ thống và đang hoạt động; Client ID của frontend và backend phải giống nhau |
| Đăng nhập được nhưng API trả 403 | Nạp dữ liệu theo bước 7 rồi đăng nhập lại |
| Báo cổng 8080, 5173 hoặc 5174 đang được sử dụng | Tắt chương trình đang chiếm cổng. Không đổi cổng frontend vì CORS và Google OAuth2 đang dùng các cổng này |

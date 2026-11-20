---
name: integration-test-report-5-2
description: >-
  Sử dụng skill này khi viết integration test (MockMvc, @SpringBootTest, MySQL thật) cho API của GPMS,
  chạy integration test theo vòng (round) hoặc lấy kết quả cho báo cáo 5.2 Integration Test (kèm sheet SecurityTest).
  Ví dụ: "viết integration test cho API import sinh viên", "viết security test cho /teacher",
  "chạy integration test round 2", "xuất báo cáo 5.2".
  Mỗi @Test gắn @IntegrationTestCase hoặc @SecurityTestCase; extension tự xuất file mapping .xlsx đúng cột báo cáo.
---

# Integration test GPMS → file mapping báo cáo 5.2

Quy trình giống 5.1: AI viết test kèm annotation → user chạy `mvnw` → `ItcReportExtension` lấy kết quả **thật** từ JUnit và ghi file mapping `.xlsx` → user tự dán vào báo cáo. **Không bao giờ sửa trực tiếp file báo cáo Excel của user hay file template.**

## Nguyên tắc bắt buộc

1. **Kết quả lấy từ lần chạy thật.** Không tự ghi Passed/Failed. Test fail là kết quả hợp lệ: KHÔNG sửa assertion, thêm `@Disabled` hay sửa code production cho test xanh khi user chưa đồng ý.
2. **Tách 2 loại case:**
   - Case chức năng (thành công, lỗi nhập liệu, vi phạm nghiệp vụ, 404...) → `@IntegrationTestCase`, mã `ITC###`, vào sheet Feature.
   - **Mọi case 401/403** (chưa đăng nhập, sai role, token đã đăng xuất, token sửa/hết hạn, xem dữ liệu người khác) → `@SecurityTestCase`, mã `TC-SEC-###`, vào sheet SecurityTest. Không đưa các case này vào sheet Feature.
3. **Bám vào code thật.** URL, HTTP method, role, message lấy từ Controller, ServiceImpl (`@PreAuthorize`), DTO và `ErrorCode.java`. Nghiệp vụ chưa rõ → hỏi user, không bịa.
4. **Annotation là đặc tả, khớp 1-1 với code.** Mọi ý trong `expected`/`then` phải có `andExpect`/assert tương ứng; mọi `andExpect` chính phải được mô tả trong annotation. Dữ liệu ghi trong `procedure` phải đúng dữ liệu gửi trong request.
5. **Annotation viết bằng lời nghiệp vụ, không chép code.** Không ghi tên method Java, repository, `jsonPath`, `ErrorCode.X`, kiểu Java. Được ghi URL + HTTP method (Procedure theo API), HTTP status, `code` và message tiếng Việt chép đúng từng chữ trong `ErrorCode`/Controller.
6. **An toàn:** không hard-code email/mật khẩu thật, không đọc `application.properties` hay `oauth2GpmsConfig.json`. Dữ liệu test tự tạo trong test và rollback bằng `@Transactional`.

## Bước 0 — Hạ tầng (đã cài sẵn, KHÔNG sửa)

Trong `src/test/java/com/example/tlu_gpms_system/testreport/`:

| File | Vai trò |
|---|---|
| `IntegrationTestFeature` | Gắn trên class: `sheet` là tên sheet trong file `_round<N>`. Các thuộc tính còn lại chỉ để ghi chú trong code, không được xuất ra file |
| `IntegrationTestCase` | Gắn trên method case chức năng: `id`, `function` (dòng nhóm), `description`, `procedure`, `expected`, `precondition` |
| `SecurityTestCase` | Gắn trên method case bảo mật: `id`, `scenario`, `roleSession`, `technique`, `given`, `when`, `then` |
| `ItcReportExtension` | Lấy kết quả JUnit, xuất file `.xlsx` sau khi class chạy xong |
| `ReportXlsx` | Ghi xlsx (dùng chung với 5.1) |

`technique` chỉ nhận enum `SecurityTestCase.Technique` (khớp danh sách của template): `EP`, `BVA`, `DECISION_TABLE`, `STATE_TRANSITION`, `USE_CASE`, `ERROR_GUESSING`, `BRANCH_CONDITION`, `INPUT_DOMAIN`.

## Bước 1 — Thiết kế case trước khi viết code

Đọc Controller, DTO request, ServiceImpl, `ErrorCode.java`, `configuration/security/SecurityConfiguration.java` (endpoint public: `/login`, `/login-postman`, `/refresh-token`, `/log-out`). Liệt kê case cho user xem nếu số lượng lớn.

**Mỗi Function (sheet Feature) nên có:**
- Luồng thành công: HTTP 200, `code = 1000`, message thành công (POST/PUT/DELETE) hoặc dữ liệu trả về (GET). Nếu ghi DB thì kiểm tra lại bằng một lần gọi GET hoặc đọc repository trong test.
- Lỗi nhập liệu: bỏ trống, sai định dạng, quá độ dài, body hỏng → mã/HTTP status theo `ErrorCode` (`INVALID_REQUEST` 1006/400, lỗi validate 4000...).
- Vi phạm nghiệp vụ: trùng, sai trạng thái, vượt giới hạn, không tìm thấy (`<ENTITY>_NOT_FOUND`, 404).
- Import Excel: file rỗng, sai đuôi, sai cột, dòng lỗi lẫn dòng hợp lệ (kết quả từng dòng trong `data`).
- Danh sách: tìm kiếm, phân trang (mặc định `size = 10`, sort `id DESC`).

**SecurityTest (theo cơ chế của GPMS):**
- Đăng nhập chỉ qua Google OAuth2, không có mật khẩu → không có case "sai mật khẩu".
- Chưa đăng nhập (không có cookie `access_token`) → 401, `code = 2000`, message "Phiên đăng nhập của bạn đã hết hạn".
- Sai role → 403, `code = 2001`, message "Bạn không có quyền truy cập (access denied)". Role lấy đúng tên trong `common/enums/Role.java`.
- Sau `POST /log-out`, dùng lại token cũ → 401.
- Token bị sửa → 401.
- Đổi `publicId` để xem dữ liệu người khác → 403/404, không lộ dữ liệu (chỉ khi ServiceImpl có kiểm tra sở hữu).
- Mỗi role bị chặn nên là 1 case riêng nếu API giới hạn ít role; nếu nhiều role bị chặn, chọn đại diện và nói rõ trong `scenario`.

**Mã case** tiếp nối số lớn nhất đã dùng trong `src/test/java` (Grep `id = "ITC[0-9]+"`, `id = "TC-SEC-[0-9]+"`), không trùng giữa các class. Dãy `TC-SEC-###` dùng chung với sheet Security của báo cáo 5.4 (skill `system-test-report-5-4`): nếu đã có thư mục Playwright thì Grep thêm `TC-SEC-[0-9]{3}` trong đó để không trùng số.

## Bước 2 — Viết test

### Khung class
```java
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(name = "Quản lý mẫu phiếu chấm", sheet = "MauPhieuCham")
class EvaluationTemplateControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AccountRepository accountRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private AuthenticationService authenticationService;

    // Tạo account test theo role (dữ liệu bị rollback nhờ @Transactional trên method test)
    private Account createAccount(String roleName) { /* roleRepository.findById + accountRepository.save */ }

    // Cookie đăng nhập cho account test
    private Cookie loginAs(Account account) {
        return new Cookie("access_token", authenticationService.createToken(account));
    }
}
```
- `@Transactional` đặt trên **từng method test**, không đặt ở class.
- Không dùng `@WithMockUser` (dự án chưa có `spring-security-test`).
- Mỗi test cần MySQL đang chạy. Nếu không kết nối được → báo user, không đánh dấu Failed giả.

### Case chức năng
```java
@Test
@Transactional
@IntegrationTestCase(
        id = "ITC001",
        function = "Tạo mẫu phiếu chấm",
        description = "Kiểm tra tạo mẫu phiếu chấm khi nhập đủ thông tin hợp lệ",
        procedure = "1. Đăng nhập vai trò Trưởng bộ môn.\n"
                + "2. Gửi POST /evaluation-template với tên = \"Phiếu chấm GVHD\", thang điểm = 10, 2 tiêu chí (60% và 40%).\n"
                + "3. Gửi GET /evaluation-template để xem danh sách.",
        expected = "HTTP 200, code = 1000, message \"Thêm mới thành công\".\n"
                + "Danh sách mẫu phiếu có \"Phiếu chấm GVHD\".",
        precondition = "Có tài khoản Trưởng bộ môn; chưa có mẫu phiếu tên \"Phiếu chấm GVHD\"")
void ITC001_create_validRequest_success() throws Exception { ... }
```

### Case bảo mật
```java
@Test
@Transactional
@SecurityTestCase(
        id = "TC-SEC-001",
        scenario = "Sinh viên gọi API tạo mẫu phiếu chấm",
        roleSession = "Sinh viên (STUDENT), đã đăng nhập",
        technique = SecurityTestCase.Technique.EP,
        given = "Đăng nhập bằng tài khoản Sinh viên",
        when = "Gửi POST /evaluation-template với dữ liệu hợp lệ",
        then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; không tạo mẫu phiếu mới")
void SEC001_create_studentRole_forbidden() throws Exception { ... }
```

### Cách điền từng trường
- `function`: tên chức năng theo nghiệp vụ ("Tạo mẫu phiếu chấm", "Import sinh viên"). Các case cùng `function` được gom dưới 1 dòng nhóm.
- `description`: 1 dòng, "Kiểm tra <hành động> khi <điều kiện>".
- `procedure`: các bước đánh số, ngăn bằng `\n`. Bước 1 là đăng nhập vai trò gì (tên tiếng Việt). Các bước sau là `<METHOD> <URL>` kèm dữ liệu cụ thể bằng lời ("tên = \"Phiếu chấm GVHD\"", "file `students_valid.xlsx` có 3 dòng hợp lệ"). UUID ghi bằng tên đối tượng ("học kỳ = Học kỳ 1 2026-2027"), không ghi `<uuid>`.
- `expected`: HTTP status, `code`, message chép đúng từng chữ, và dữ liệu quan sát được (số dòng, tên, trạng thái). Không ghi `jsonPath(...)`, tên repository.
- `precondition`: tài khoản theo role, trạng thái dữ liệu, ví dụ "Học kỳ 1 2026-2027 đang mở". Không có thì `N/A`.
- `roleSession`: "Chưa đăng nhập", "Sinh viên (STUDENT), đã đăng nhập", "Trưởng bộ môn, token đã đăng xuất".
- `given` / `when` / `then`: trạng thái trước, hành động (method + URL), kết quả (status, code, message, dữ liệu có bị lộ/bị ghi hay không).

### Assert bắt buộc
- Luôn kiểm tra cả `status()` và `jsonPath("$.code")`; có message trong annotation thì assert `jsonPath("$.message").value("...")`.
- Annotation ghi "không tạo mới", "không lộ dữ liệu" → phải có assert tương ứng (đếm lại bằng repository, hoặc `jsonPath("$.data").doesNotExist()`).
- Dữ liệu gửi trong request phải trùng với dữ liệu ghi trong `procedure`.

## Bước 2b — Tự đối chiếu annotation với code (BẮT BUỘC trước khi chạy)

Với từng test, trả lời đủ:

| # | Câu hỏi | Nếu "không" |
|---|---|---|
| 1 | Mỗi ý trong `expected`/`then` có `andExpect`/assert tương ứng? | Thêm assert hoặc bỏ ý đó |
| 2 | Mỗi `andExpect` chính đã được mô tả trong annotation? | Bổ sung annotation |
| 3 | Dữ liệu trong `procedure`/`when` trùng dữ liệu thật gửi đi (URL, method, body, file)? | Sửa cho khớp |
| 4 | Role đăng nhập trong `procedure`/`roleSession` trùng role của account trong test? | Sửa cho khớp |
| 5 | Message chép đúng từng chữ trong `ErrorCode`/Controller? | Chép lại |
| 6 | Case 401/403 đã dùng `@SecurityTestCase` (không phải `@IntegrationTestCase`)? | Chuyển sang SecurityTest |
| 7 | Annotation còn sót tên method, repository, `ErrorCode.X`, `jsonPath`, kiểu Java, `<uuid>`? | Viết lại bằng lời nghiệp vụ |

## Bước 3 — Chạy test

Cần MySQL đang chạy. Round 1–3, tester là tên người chạy:
```powershell
.\mvnw.cmd test "-Dtest=<ClassName>IntegrationTest" "-Dutc.round=1" "-Dutc.tester=<Tên>"
```
Thư mục xuất mặc định `doc/test_report/Integration_Test_Report/<feature>/`, với `<feature>` là package ngay sau `features` của test class (ví dụ `score_config`); `-Ditc.outDir=...` chỉ đổi thư mục gốc. File trong thư mục này đã `.gitignore`, không commit.

Extension in ra:
```
[ITC-REPORT] <Sheet> | round 1 | 10 Passed, 1 Failed, 0 Pending | ...\<Module>_round1.xlsx
[ITC-REPORT] SecurityTest (<Sheet>) | round 1 | 4 Pass, 0 Fail, 0 Blocked/Skip | ...\<Module>_SecurityTest_round1.xlsx
```

File xuất ra (`<Module>` = tên class bỏ hậu tố `IntegrationTest`):

| File | Nội dung |
|---|---|
| `<Module>_round<N>.xlsx` | Sheet Feature, cột A–P. Dòng nhóm Function chỉ có cột A. Round 1 thì Round 2, 3 để `Pending` |
| `<Module>_SecurityTest_round<N>.xlsx` | Sheet SecurityTest, cột A–J. Status = kết quả round này (`Pass`/`Fail`/`Blocked`/`Skip`), Notes ghi "Round N - ngày - tester" và lỗi nếu có |

**Không xuất** file thông tin cho sheet Cover / Test case list (Function Name, Sheet Name, Description, Pre-Condition) hay ô B2 (Feature), B3 (Test requirement) của sheet Feature. Các phần này do user điền thủ công; AI không tạo file hay script sinh ra chúng.

Dòng 1 của mỗi file là tiêu đề, không dán. Note có `[CẢNH BÁO]` (thiếu annotation, sai tiền tố ID, trùng ID) → sửa test rồi chạy lại.

## Bước 4 — Báo lại cho user

1. Kết quả thật: số Passed/Failed của từng sheet, case Failed kèm lý do ngắn. Không ghi "đã pass" nếu chưa chạy.
2. Đường dẫn các file đã xuất.
3. Xác nhận đã làm Bước 2b.
4. Dữ liệu cần có trước khi chạy (MySQL, role trong bảng `role`...).
5. Cách dán vào `doc/test_template/G14_Report-5.2_Integration Test.xlsx` (bản copy của user), luôn *Paste Special → Values* (Ctrl+Alt+V) để giữ định dạng template:
   - Sheet Feature: xóa dòng mẫu cũ, chọn ô **A11** rồi dán từ dòng 2 của file `_round<N>`. Ô B2, B3 user tự điền.
   - Round 2, 3: chỉ dán 3 cột của vòng đó (Round 2: I–K, Round 3: L–N).
   - SecurityTest: dán vào ô **A2**. Nhiều module thì dán nối tiếp nhau; mỗi round mới dán đè cột Status và Notes.
   - Sheet Cover / Test case list: user điền thủ công.
6. Lưu ý template gốc: ô Number of TCs (A4) đếm cả dòng nhóm nên ra số lớn hơn thực tế; các dòng thống kê Round 2, Round 3 ở đầu sheet đang đếm nhầm cột Round 1 (cột F).

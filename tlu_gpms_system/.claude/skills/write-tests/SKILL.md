---
name: write-tests
description: >-
  Sử dụng skill này khi user yêu cầu viết test cho một feature hoặc service trong GPMS.
  Ví dụ: "viết unit test cho TopicService", "test API endpoint", "tạo integration test",
  "write unit test", "test phân quyền API".
  Skill điều phối: unit test theo chuẩn UTC (skill unit-test-report-5-1),
  integration test tự động bằng MockMvc (hướng dẫn ngay trong skill này).
---

# Hướng dẫn viết Test cho TLU GPMS

| Loại test | Theo skill |
|---|---|
| Unit test service/helper/util (Mockito, không Spring context) | **`unit-test-report-5-1`** — BẮT BUỘC chuẩn UTC (`@UnitTestCase`, không `@Nested`) |
| System test (FRs) theo luồng nghiệp vụ trên giao diện (MCP Playwright + Playwright Test) + báo cáo 5.3 | **`system-test-report-5-3`** — BẮT BUỘC đối chiếu tài liệu với code và để user chốt điểm lệch trước khi viết Expected |
| System test (NFRs): Security, Performance (Playwright, Chrome DevTools MCP, k6) + báo cáo 5.4 | **`system-test-report-5-4`** — BẮT BUỘC user chốt danh sách case và Target trước khi viết script; mã `TC-SEC` đánh nối tiếp chung với 5.2 |
| Integration test tự động Controller (MockMvc, cần MySQL) + báo cáo 5.2 / SecurityTest | **`integration-test-report-5-2`** — BẮT BUỘC chuẩn ITC (`@IntegrationTestCase` / `@SecurityTestCase`). Mục **Integration Test** bên dưới là phần kỹ thuật chung |

> Mẫu tham khảo trong dự án:
> - Unit test: `src/test/java/.../features/account/service/impl/StudentServiceImplTest.java`
> - Integration test: `src/test/java/.../AuthenticationFlowTest.java`

## Tổng quan 5 loại test trong báo cáo (5.1 → 5.5)
Đi từ trong ra ngoài: phạm vi mỗi lần test rộng dần, góc nhìn gần người dùng dần. Làm theo thứ tự từ dưới lên (5.1 → 5.5).

### 5.1 Unit test: test từng method
- **Đối tượng test**: một method của một class, được tách riêng khỏi mọi thứ khác. Các phần phụ thuộc như Repository hay service khác đều được thay bằng đồ giả (mock, dùng Mockito). Không có DB và không gọi HTTP.
- **Ví dụ**: test method kiểm tra một dòng Excel của `StudentRowValidator`:
  1. Email `abc@` → trả lỗi sai định dạng email (Abnormal).
  2. Mã SV trùng với dòng khác trong file → trả lỗi trùng (Abnormal).
  3. Dòng đủ thông tin hợp lệ → không có lỗi (Normal).

### 5.2 Integration test: test các phần ghép lại với nhau
- **Đối tượng test**: một API chạy thật qua đủ các tầng Controller, Service, Repository và MySQL, kèm Security (JWT, phân quyền).
- **Ví dụ**: API `POST /student/import`:
  1. Đăng nhập `HEAD_OF_MAJOR`, gửi file `.xlsx` hợp lệ → HTTP 200, `code = 1000`, DB có thêm sinh viên.
  2. Gửi file `.docx` → trả `FILE_INVALID_FORMAT`.
  3. Đăng nhập `STUDENT` gọi API → HTTP 403, `code = 2001` (case này ghi vào sheet SecurityTest).

### 5.3 System test (FRs): test cả luồng nghiệp vụ
- **Đối tượng test**: một quy trình hoàn chỉnh, kéo dài qua nhiều API và nhiều role, xem từ phía người dùng. FRs là các yêu cầu chức năng.
- **Ví dụ** luồng "Chuẩn bị học kỳ đồ án":
  1. ADMIN tạo học kỳ.
  2. TBM import giáo viên.
  3. TBM import sinh viên.
  4. Sinh viên đăng nhập và thấy mình nằm trong học kỳ.
  5. GVHD nhận sinh viên.
- **Cách làm**: theo skill `system-test-report-5-3` (MCP Playwright đọc giao diện, Playwright Test chạy và xuất báo cáo).

### 5.4 System test (NFRs): test chất lượng chứ không test chức năng
- **Đối tượng test**: những yêu cầu không phải chức năng (NFRs), tức là không phải "hệ thống làm được gì" mà là "làm có an toàn và đủ nhanh không".
- **Ví dụ**:
  1. Security: đăng xuất xong, dùng lại token cũ gọi `GET /student` → HTTP 401, không trả dữ liệu.
  2. Performance: import file 500 sinh viên → hoàn tất dưới 10 giây (đo thời gian thật).
- **Cách làm**: theo skill `system-test-report-5-4` (Security bằng Playwright, tải trang bằng Chrome DevTools MCP + Playwright, upload/N user đồng thời bằng k6; xuất vào `NFR_Test_Report`).

### 5.5 Acceptance test: người dùng nghiệm thu
- **Đối tượng test**: không phải lập trình viên tự test, mà là người dùng hoặc giảng viên hướng dẫn xác nhận "hệ thống làm đúng thứ tôi cần".
- **Ví dụ** (viết bằng ngôn ngữ nghiệp vụ, không nhắc API/HTTP): TBM tải file danh sách sinh viên lên → hệ thống thêm các sinh viên hợp lệ và chỉ rõ dòng nào lỗi, lỗi gì để TBM sửa rồi tải lại. Người dùng đánh giá: Đạt / Không đạt + góp ý.

## Cấu trúc thư mục Test
```
src/test/java/com/example/tlu_gpms_system/
├── features/
│   └── <feature>/
│       ├── service/
│       │   ├── impl/
│       │   │   └── <Entity>ServiceImplTest.java       # Unit Test
│       │   └── helper/
│       │       └── <Helper>Test.java                  # Test helper (không cần mock)
│       └── controller/
│           └── <Entity>ControllerIntegrationTest.java  # Integration Test
```

Hạ tầng báo cáo nằm ở `src/test/java/com/example/tlu_gpms_system/testreport/`:
- 5.1 Unit test: `UnitTestCase`, `UtcReportExtension`
- 5.2 Integration test: `IntegrationTestFeature`, `IntegrationTestCase`, `SecurityTestCase`, `ItcReportExtension`
- Dùng chung: `ReportXlsx`

## Unit Test

Toàn bộ quy ước (thiết kế case Normal/Abnormal/Boundary, mã UTC, annotation, cách chạy theo round, xuất file mapping) nằm trong skill **`unit-test-report-5-1`**. Không viết unit test theo style `@Nested` / `method_condition_expected` cũ nữa.

Ba lỗi AI hay mắc khi viết unit test, phải tránh (chi tiết ở Bước 2 và Bước 2b của skill `unit-test-report-5-1`):
- **Annotation và code lệch nhau.** Annotation mô tả một điều nhưng `assert`/`verify` lại kiểm tra điều khác. Test vẫn xanh nhưng báo cáo mô tả sai cái thực sự được test. Trước khi chạy test, phải đối chiếu từng `@UnitTestCase` với `assert`/`verify` của nó.
- **Input có ghi nhưng không được kiểm tra.** Ví dụ `input` ghi `pageable = page 0, size 15` nhưng `verify` lại dùng `any()` cho pageable. Tham số có giá trị ghi trong annotation thì dùng `eq(...)`, `isNull()` hoặc `ArgumentCaptor` + assert. Nếu service biến đổi giá trị trước khi truyền xuống thì assert giá trị sau biến đổi.
- **Annotation chép lại code thay vì viết bằng lời nghiệp vụ.** Báo cáo 5.1 dành cho người không đọc code, nên annotation không ghi tên method/repository, `ErrorCode` hay kiểu Java.
  - Pre-conditions: `Sinh viên Lê Trung Đức, khóa K63 đã tồn tại trong hệ thống`, không ghi `studentRepository.findAllStudents(...) trả về 1 sinh viên`.
  - Return: `Danh sách trả về có 1 sinh viên tên "Lê Trung Đức"`, không ghi `Page có 1 sinh viên...`.
  - Exception / Log Message: chỉ ghi câu thông báo người dùng thấy, ví dụ `Trường sắp xếp không hợp lệ`, không ghi `AppException: INVALID_SORT_FIELD (...)`.

## Integration Test - Controller Layer

Quy ước báo cáo (annotation, mã ITC / TC-SEC, cách viết Procedure theo API, bước đối chiếu, chạy theo round, cách dán) nằm trong skill **`integration-test-report-5-2`**. Mọi case 401/403 dùng `@SecurityTestCase` và vào sheet SecurityTest. Phần dưới đây là kỹ thuật MockMvc chung; ví dụ rút gọn chưa gắn annotation báo cáo.

### Lưu ý trước khi viết
- `@SpringBootTest` khởi động toàn bộ context → **cần MySQL đang chạy** với cấu hình trong `application.properties`. Báo user nếu không chạy được.
- Dự án **chưa có** `spring-security-test` trong `pom.xml` → **không dùng được** `@WithMockUser` / `jwt()`. Mặc định dùng Cách 1.
- Test cần rollback dữ liệu → thêm `@Transactional` trên **từng method test** (TUYỆT ĐỐI KHÔNG đặt `@Transactional` ở cấp class).
- KHÔNG hard-code email/mật khẩu thật trong test mới; lấy tài khoản test qua repository theo role hoặc tạo dữ liệu test trong `@BeforeEach`.

### Cách 1 (mặc định): Token thật + cookie `access_token`
```java
@SpringBootTest
@AutoConfigureMockMvc
class <Entity>ControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AuthenticationService authenticationService;

    // Tạo cookie đăng nhập cho một account test
    private Cookie loginAs(Account account) {
        String token = authenticationService.createToken(account);
        return new Cookie("access_token", token);
    }

    @Test
    @Transactional
    @DisplayName("Trả về 200 khi có quyền lấy danh sách")
    void getAll_success() throws Exception {
        Account headOfMajor = /* account test có role HEAD_OF_MAJOR */;

        mockMvc.perform(get("/<endpoint>").cookie(loginAs(headOfMajor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").exists());
    }

    @Test
    @Transactional
    @DisplayName("Trả về 403 khi không có quyền")
    void getAll_forbidden_return403() throws Exception {
        Account student = /* account test có role STUDENT */;

        mockMvc.perform(get("/<endpoint>").cookie(loginAs(student)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @Transactional
    @DisplayName("Trả về 401 khi chưa đăng nhập")
    void getAll_noToken_return401() throws Exception {
        mockMvc.perform(get("/<endpoint>"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }
}
```

### Cách 2 (chỉ khi user đồng ý thêm dependency): `@WithMockUser`
- Hỏi user trước khi thêm `org.springframework.security:spring-security-test` (scope `test`) vào `pom.xml`.
- Sau đó có thể dùng `@WithMockUser(roles = "HEAD_OF_MAJOR")`. Lưu ý: service gọi `getAccountInfo()` sẽ parse `authentication.getName()` thành `Long`, nên cần `@WithMockUser(username = "<accountId>", roles = "...")` với account id có thật trong DB.

### Quy tắc Integration Test
1. Dùng `@SpringBootTest` + `@AutoConfigureMockMvc`
2. Kiểm tra cả HTTP status và `$.code` trong body:
   - 200 / `1000` thành công
   - 401 / `2000` chưa đăng nhập hoặc token đã bị vô hiệu hóa
   - 403 / `2001` sai role/permission
   - 404 / `<ENTITY>_NOT_FOUND`
   - 400 hoặc 422 / lỗi validate (`4000`, hoặc `1003` nếu key validate chưa có trong `ErrorCode`)
3. Role dùng đúng tên trong `common/enums/Role.java`
4. Test cả happy path và error path

## Chạy test
```powershell
# Unit test kèm file mapping báo cáo 5.1 (xem skill unit-test-report-5-1)
.\mvnw.cmd test "-Dtest=<Entity>ServiceImplTest" "-Dutc.round=1" "-Dutc.tester=<Tên>" "-Dutc.outDir=doc/test_report/Unit_Test_Report"

# Integration test kèm file mapping báo cáo 5.2 (xem skill integration-test-report-5-2, cần MySQL)
.\mvnw.cmd test "-Dtest=<Entity>ControllerIntegrationTest" "-Dutc.round=1" "-Dutc.tester=<Tên>"

# Một method
.\mvnw.cmd test "-Dtest=<Entity>ServiceImplTest#UTC001_create_validRequest_saveEntity"

# Toàn bộ
.\mvnw.cmd test
```
Báo lại user kết quả thật (số test pass/fail, lỗi cụ thể); không ghi "đã pass" nếu chưa chạy.

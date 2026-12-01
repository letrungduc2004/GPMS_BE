---
name: write-tests
description: >-
  Sử dụng skill này khi user yêu cầu viết test cho một feature hoặc service trong GPMS.
  Ví dụ: "viết unit test cho TopicService", "test chức năng trên giao diện", "tạo integration test",
  "write unit test", "test phân quyền".
  Skill điều phối: chọn đúng skill theo loại test (5.1 unit test, 5.2 integration test FE + BE qua giao diện,
  5.3 system test FRs, 5.4 system test NFRs).
---

# Hướng dẫn viết Test cho TLU GPMS

| Loại test | Theo skill |
|---|---|
| Unit test lớp `service/impl` (`<X>ServiceImpl`) hoặc `controller` (`<X>Controller`, MockMvc standalone), Mockito, không Spring context. KHÔNG test helper / util / validator / file khác | **`unit-test-report-5-1`** — BẮT BUỘC chuẩn UTC (`@UnitTestCase`, không `@Nested`) |
| Integration test FE + BE: thao tác 1 chức năng trên giao diện thật (MCP Playwright + Playwright Test) + báo cáo 5.2 (sheet Feature + SecurityTest) | **`integration-test-report-5-2`** — BẮT BUỘC thao tác qua giao diện, kiểm tra đủ request → response → hiển thị → dữ liệu; mã `ITC###` / `TC-SEC-###` |
| System test (FRs) theo luồng nghiệp vụ trên giao diện (MCP Playwright + Playwright Test) + báo cáo 5.3 | **`system-test-report-5-3`** — BẮT BUỘC đối chiếu tài liệu với code và để user chốt điểm lệch trước khi viết Expected |
| System test (NFRs): Security, Performance (Playwright, Chrome DevTools MCP, k6) + báo cáo 5.4 | **`system-test-report-5-4`** — BẮT BUỘC user chốt danh sách case và Target trước khi viết script; mã `TC-SEC` đánh nối tiếp chung với 5.2 |

> Mẫu tham khảo trong dự án:
> - Unit test: `src/test/java/.../features/account/service/impl/StudentServiceImplTest.java`
> - Integration test, system test: project Playwright chung `FE/Frontend/e2e/` (tính từ thư mục chứa `BE/` và `FE/`)

## Tổng quan 5 loại test trong báo cáo (5.1 → 5.5)
Đi từ trong ra ngoài: phạm vi mỗi lần test rộng dần, góc nhìn gần người dùng dần. Làm theo thứ tự từ dưới lên (5.1 → 5.5).

### 5.1 Unit test: test từng method
- **Đối tượng test**: một method public của lớp `<X>ServiceImpl` trong `service/impl` hoặc `<X>Controller` trong `controller`, được tách riêng khỏi mọi thứ khác. Chỉ test file trong `service/impl` và `controller`, không test helper / util / validator hay file khác. Các phần phụ thuộc như Repository hay service khác đều được thay bằng đồ giả (mock, dùng Mockito); helper / util static chạy thật bên trong. Không có DB và không gọi HTTP thật.
- **Controller**: chỉ test tầng web (URL, đọc tham số, `@Valid`, chuyển đúng tham số xuống service, response `APIResponse` và lỗi qua `GlobalException`) bằng `MockMvcBuilders.standaloneSetup`, service được mock. Không có Spring Security nên không test phân quyền ở đây (thuộc 5.2). Chi tiết ở Bước 2c của skill `unit-test-report-5-1`.
- **Ví dụ**: test method `importStudents` của `StudentServiceImpl` (kiểm tra từng dòng Excel do `StudentRowValidator` thực hiện được phủ qua đây):
  1. Dòng có email `abc@` → dòng đó báo lỗi sai định dạng email (Abnormal).
  2. Mã SV trùng với dòng khác trong file → cả hai dòng báo lỗi trùng (Abnormal).
  3. Dòng đủ thông tin hợp lệ → sinh viên được lưu, dòng báo thành công (Normal).

### 5.2 Integration test: test chỗ nối giữa frontend và backend
- **Đối tượng test**: một chức năng trên một màn hình, thao tác qua giao diện thật. Frontend gọi backend thật (Controller, Service, Repository, MySQL, JWT, phân quyền). Mỗi case kiểm tra: thao tác gọi đúng API → backend trả đúng status, `code` → giao diện hiển thị đúng → dữ liệu được ghi đúng.
- **Ví dụ**: chức năng Import trên màn hình Sinh viên:
  1. Đăng nhập `HEAD_OF_MAJOR`, chọn file `.xlsx` hợp lệ, bấm Tải lên → gọi `POST /student/import`, HTTP 200, `code = 1000` → hiện "Xử lý file import hoàn tất", bảng kết quả từng dòng → danh sách có thêm sinh viên.
  2. Chọn file `.docx` → hiện đúng thông báo "File import phải có định dạng .xlsx".
  3. Đăng nhập `STUDENT` mở thẳng màn hình quản lý sinh viên → không hiện dữ liệu, API trả 403, `code = 2001` (case này ghi vào sheet SecurityTest).
- **Cách làm**: theo skill `integration-test-report-5-2` (MCP Playwright khám phá giao diện, Playwright Test chạy và xuất báo cáo).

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
Unit test (5.1) trong BE:
```
src/test/java/com/example/tlu_gpms_system/
└── features/
    └── <feature>/
        ├── controller/
        │   ├── <Entity>ControllerTest.java        # Unit Test controller (5.1)
        │   └── <...>IntegrationTest.java          # integration test MockMvc cũ, giữ nguyên
        └── service/
            └── impl/
                └── <Entity>ServiceImplTest.java   # Unit Test service (5.1)
```
Không tạo test class riêng cho helper / util / validator: chúng chạy thật bên trong test của `<X>ServiceImpl` (xem nguyên tắc 5 của skill `unit-test-report-5-1`).

Integration test (5.2) và system test (5.3, 5.4) trong project Playwright chung `FE/Frontend/e2e/`:
```
FE/Frontend/e2e/
├── support/        # global-setup (đăng nhập qua /login-postman), defineItc / defineCase / defineSecCase, api.ts
├── reporters/      # reporter xuất file mapping 5.2, 5.3, 5.4
└── tests/
    ├── integration/<feature>/<module>.spec.ts     # 5.2
    ├── <workflow>/                                # 5.3
    └── nfr/                                       # 5.4
```

Hạ tầng báo cáo trong BE nằm ở `src/test/java/com/example/tlu_gpms_system/testreport/`:
- 5.1 Unit test: `UnitTestCase`, `UtcReportExtension`
- Dùng chung: `ReportXlsx` (các reporter Playwright gọi để đổi TSV → xlsx)
- `IntegrationTestFeature`, `IntegrationTestCase`, `SecurityTestCase`, `ItcReportExtension`: hạ tầng MockMvc cũ, chỉ còn cho các test cũ, KHÔNG dùng cho báo cáo 5.2

## Unit Test

Toàn bộ quy ước (thiết kế case Normal/Abnormal/Boundary, mã UTC, annotation, cách chạy theo round, xuất file mapping) nằm trong skill **`unit-test-report-5-1`**. Không viết unit test theo style `@Nested` / `method_condition_expected` cũ nữa.

Bốn lỗi AI hay mắc khi viết unit test, phải tránh (chi tiết ở Bước 2 và Bước 2b của skill `unit-test-report-5-1`):
- **Annotation và code lệch nhau.** Annotation mô tả một điều nhưng `assert`/`verify` lại kiểm tra điều khác. Test vẫn xanh nhưng báo cáo mô tả sai cái thực sự được test. Trước khi chạy test, phải đối chiếu từng `@UnitTestCase` với `assert`/`verify` của nó.
- **Input có ghi nhưng không được kiểm tra.** Ví dụ `input` ghi `pageable = page 0, size 15` nhưng `verify` lại dùng `any()` cho pageable. Tham số có giá trị ghi trong annotation thì dùng `eq(...)`, `isNull()` hoặc `ArgumentCaptor` + assert. Nếu service biến đổi giá trị trước khi truyền xuống thì assert giá trị sau biến đổi.
- **Annotation chép lại code thay vì viết bằng lời nghiệp vụ.** Báo cáo 5.1 dành cho người không đọc code, nên annotation không ghi tên method/repository, `ErrorCode` hay kiểu Java.
  - Pre-conditions: `Student Lê Trung Đức, batch K63, already exists in the system`, không ghi `studentRepository.findAllStudents(...) returns 1 student`.
  - Return: `The returned list contains 1 student named "Lê Trung Đức"`, không ghi `Page contains 1 student...`.
  - Exception / Log Message: chỉ ghi câu thông báo người dùng thấy, chép đúng từng chữ tiếng Việt trong `ErrorCode`, ví dụ `Trường sắp xếp không hợp lệ`, không ghi `AppException: INVALID_SORT_FIELD (...)` và không tự dịch sang tiếng Anh.
- **Annotation viết bằng tiếng Việt.** Chữ trong `precondition`, `input`, `returns`, `exception`, `log` phải viết tiếng Anh. Tiếng Việt chỉ giữ cho dữ liệu đặc thù (tên người, ngành, học kỳ, lớp, giá trị chuỗi thật) và message hệ thống chép đúng từng chữ. `input` nhiều tham số thì mỗi tham số một chuỗi kết thúc bằng `\n`, nối bằng `+`. Ví dụ:
  ```java
  precondition = "Student Lê Trung Đức, batch K64, majoring in Kỹ thuật phần mềm, has confirmed the thesis topic in Học kỳ 1 năm học 2025-2026",
  input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
          "keyword = \"  Lê   Trung Đức \"\n" +
          "pageable = page 0, size 15, sorted by name in ascending order",
  returns = "The returned list contains 1 student named \"Lê Trung Đức\""
  ```
  Không viết `"Sinh viên Lê Trung Đức, khóa K64 ... đã chốt tên đề tài"` hay `"sắp xếp theo name tăng dần"`.

## Integration Test (5.2) - FE + BE qua giao diện

Báo cáo 5.2 bắt buộc thao tác qua giao diện. Toàn bộ quy ước (phân biệt với 5.3/5.4, thiết kế case, mã ITC / TC-SEC, đăng nhập qua `/login-postman`, khung script Playwright, bước tự đối chiếu, reporter, cách chạy theo round, cách dán) nằm trong skill **`integration-test-report-5-2`**.

Những điểm hay sai, phải tránh:
- **Chỉ nhìn giao diện.** Mỗi case phải kiểm tra đủ chỗ nối FE ↔ BE: thao tác gọi đúng API → status và `code` đúng → giao diện hiển thị đúng message/dữ liệu → dữ liệu được ghi đúng.
- **Gọi thẳng API thay cho thao tác.** API chỉ dùng để chuẩn bị, dọn và kiểm tra dữ liệu; bước chính của case phải là thao tác trên giao diện.
- **Quên dọn dữ liệu.** Test chạy qua trình duyệt nên không rollback được bằng `@Transactional`; dữ liệu test phải có mã riêng và được dọn bằng API sau mỗi test.
- **Tự chọn bên đúng khi FE và BE lệch nhau** (FE gọi sai URL, hiện khác message BE trả). Phải liệt kê và hỏi user.
- KHÔNG viết integration test MockMvc mới cho báo cáo 5.2.

## Chạy test
```powershell
# Unit test kèm file mapping báo cáo 5.1 (xem skill unit-test-report-5-1)
.\mvnw.cmd test "-Dtest=<Entity>ServiceImplTest" "-Dutc.round=1" "-Dutc.tester=<Tên>" "-Dutc.outDir=doc/test_report/Unit_Test_Report"

# Một method
.\mvnw.cmd test "-Dtest=<Entity>ServiceImplTest#UTC001_create_validRequest_saveEntity"

# Toàn bộ
.\mvnw.cmd test
```

Integration test 5.2 (cần BE, FE, DB test đang chạy; chạy trong `FE/Frontend/e2e/`, xem skill `integration-test-report-5-2`):
```powershell
$env:ITC_ROUND = "1"; $env:ITC_TESTER = "<Tên>"; npx playwright test tests/integration/<feature>
```
Báo lại user kết quả thật (số test pass/fail, lỗi cụ thể); không ghi "đã pass" nếu chưa chạy.

---
name: unit-test-report-5-1
description: >-
  Sử dụng skill này khi viết unit test (JUnit 5 + Mockito) cho lớp service/impl (<X>ServiceImpl) hoặc controller (<X>Controller) trong GPMS,
  chạy test theo vòng (round) hoặc lấy kết quả cho báo cáo 5.1 Unit Test.
  Ví dụ: "viết unit test cho TopicServiceImpl", "viết unit test cho StudentController", "chạy unit test round 2", "xuất báo cáo 5.1".
  Mọi unit test mới đều theo chuẩn UTC của skill này; extension tự xuất file mapping .xlsx đúng cột A–P.
---

# Unit test GPMS → file mapping báo cáo 5.1

Mọi unit test trong dự án viết theo chuẩn này: mỗi `@Test` gắn `@UnitTestCase` (thông tin cột A–E), extension `UtcReportExtension` lấy kết quả Passed/Failed **thật** từ JUnit và ghi file mapping `.xlsx` sau khi test class chạy xong. Người dùng tự dán vào báo cáo. **Không bao giờ sửa trực tiếp file báo cáo Excel của người dùng.**

> Mẫu tham khảo: `src/test/java/com/example/tlu_gpms_system/features/account/service/impl/StudentServiceImplTest.java`
> Integration test (FE + BE qua giao diện, báo cáo 5.2) KHÔNG thuộc skill này → xem skill `integration-test-report-5-2`.

## Nguyên tắc bắt buộc

1. **Kết quả chỉ lấy từ lần chạy thật.** Không tự viết "Passed"/"Failed", không báo test đạt khi chưa chạy.
2. **Expected lấy từ nghiệp vụ, không chép lại từ code đang chạy.** Nguồn: `doc/` (Project_Context, work_flow, case_execution), mô tả của user, skill `gpms-domain-knowledge`, annotation validation trên DTO (`@NotBlank`, `@Size`...), `ErrorCode`. Quy tắc nào chưa rõ → liệt kê giả định và HỎI user trước khi viết test.
3. **Test fail là kết quả hợp lệ của báo cáo.** Không sửa expected/assertion, không thêm `@Disabled`, không sửa code production để test xanh, trừ khi user đồng ý. Báo lại case fail kèm phân tích nguyên nhân.
4. **Annotation là đặc tả và phải khớp 1-1 với code test.** Báo cáo 5.1 lấy chữ từ annotation, nên annotation mô tả sai thì báo cáo nộp lên cũng sai so với cái thực sự được test, dù test vẫn xanh. Cụ thể:
   - Mọi điều ghi trong `returns` / `exception` / `log` đều phải có `assert` hoặc `verify` tương ứng.
   - Mọi `assert`/`verify` chính đều phải được mô tả trong annotation (bằng lời nghiệp vụ, xem nguyên tắc 6). Riêng test controller chỉ mô tả kết quả cốt lõi (xem Bước 2c).
   - Mọi giá trị ghi trong `input` đều phải được kiểm tra kết quả (xem quy tắc matcher ở Bước 2).
   - Sửa bên này thì sửa luôn bên kia. Trước khi chạy test, BẮT BUỘC làm bước tự đối chiếu (Bước 2b).
6. **Annotation viết bằng ngôn ngữ nghiệp vụ, không chép lại code.** Báo cáo dành cho người đọc không cần mở code (giảng viên, người chấm). Vì vậy annotation mô tả **tình huống và kết quả người dùng thấy**, không mô tả method/repository nào được gọi, với tham số gì. Chi tiết kỹ thuật chỉ nằm trong code test. Cách viết từng trường xem ở Bước 2.
7. **Annotation viết bằng tiếng Anh, chỉ giữ tiếng Việt cho dữ liệu đặc thù.** Mọi chữ trong `precondition`, `input`, `returns`, `exception`, `log` của test trong `src/test/java/com/example/tlu_gpms_system` đều viết bằng tiếng Anh, áp dụng như nhau cho cả `<X>ServiceImplTest` và `<X>ControllerTest` (để file mapping xuất ra báo cáo 5.1 thống nhất một ngôn ngữ). Chỉ giữ nguyên tiếng Việt có dấu cho **dữ liệu đặc thù**:
   - Tên riêng và giá trị dữ liệu: họ tên (`Lê Trung Đức`), ngành (`Kỹ thuật phần mềm`), học kỳ (`Học kỳ 1 năm học 2025-2026`), lớp, khóa, tên đề tài, tên trường/cột hiển thị (`Mã sinh viên`, `Số điện thoại`).
   - Giá trị chuỗi truyền vào đúng như thật (ví dụ `keyword = "  Lê   Trung Đức "`).
   - Câu thông báo hệ thống trả về cho người dùng (message trong `ErrorCode`, message thành công / từng dòng import): chép **đúng từng chữ** tiếng Việt trong dấu nháy kép, vì code test assert đúng chuỗi đó.
   - Phần còn lại (động từ, mô tả tình huống, mô tả kết quả, phân trang, sắp xếp...) viết tiếng Anh: `sorted by name in ascending order`, `other fields valid`, `the first page is displayed with 15 records per page`.
   - Comment trong code test vẫn viết tiếng Việt theo quy ước chung của dự án; quy tắc này chỉ áp cho chữ trong `@UnitTestCase`.
5. **Đúng phạm vi unit test: BẮT BUỘC chỉ test file trong `service/impl` hoặc `controller`** (`features/<feature>/service/impl/<X>ServiceImpl.java`, `features/<feature>/controller/<X>Controller.java`). Không viết unit test cho file nào ngoài phạm vi này: helper (`service/helper`), util (`common/utils`), validator, mapper, entity, repository, scope resolver... Nếu user yêu cầu test một file ngoài phạm vi thì báo lại quy tắc này và đề xuất test qua method của `<X>ServiceImpl` (hoặc `<X>Controller`) đang dùng file đó.
   - Controller test chỉ kiểm tra **tầng web** của controller: đúng URL + HTTP method, đọc tham số (path variable, query param, `Pageable`, body JSON, file multipart), `@Valid` trên Request DTO, gọi đúng method service với đúng tham số, và response trả về (HTTP status, `code`, `message`, `data` của `APIResponse`), kể cả lỗi được `GlobalException` chuyển thành response. Không test lại logic nghiệp vụ của service (đã có ở `<X>ServiceImplTest`). Cách viết xem mục **Bước 2c**.
   - Helper / util / validator dạng `static` mà service gọi tới thì **chạy thật** bên trong test của service (không mock được và không cần mock), nên logic của chúng vẫn được kiểm tra gián tiếp qua case của service. Thiết kế case của service sao cho phủ được các nhánh quan trọng của chúng (ví dụ email sai đuôi, trùng trong file, sai định dạng khóa).
   - Mọi dependency được inject vào service/controller (Repository, Service khác, `MajorScopeResolver`, `AuthenticationService`...) đều mock. Không dùng `@SpringBootTest`, `@WebMvcTest`, `@DataJpaTest`, không chạm DB/mạng. Controller test dùng `MockMvcBuilders.standaloneSetup(...)` (không cần Spring context, không qua Spring Security). Phân quyền `@PreAuthorize`, bộ lọc JWT/cookie và query Repository được kiểm tra qua giao diện ở báo cáo 5.2 (skill `integration-test-report-5-2`).

## Bước 0 — Hạ tầng (đã cài sẵn)

3 file trong `src/test/java/com/example/tlu_gpms_system/testreport/`:
- `UnitTestCase.java` — annotation (id, method, type, precondition, input, returns, exception, log).
- `UtcReportExtension.java` — ghi `<Module>_round<N>.xlsx` vào `doc/test_report/Unit_Test_Report/<feature>/` (mặc định trong code; `-Dutc.outDir` chỉ đổi thư mục gốc). `<feature>` là package ngay sau `features` của test class (ví dụ `account`), test class ngoài `features` vào `common/`.
- `ReportXlsx.java` — ghi xlsx không cần thư viện ngoài; cũng chạy được từ dòng lệnh để đổi TSV → xlsx (skill 5.2/5.3 dùng lại).

KHÔNG sửa 3 file này trừ khi user yêu cầu. Không thêm thư viện test nào ngoài `spring-boot-starter-test`.

## Bước 1 — Thiết kế test case trước khi viết code

1. Module = lớp `<X>ServiceImpl` hoặc `<X>Controller` được test (vd `TopicServiceImpl`, `TopicController`). Mỗi module là một sheet trong báo cáo. Không tạo module cho helper / util / validator.
2. Với mỗi method public có logic, liệt kê case theo 3 loại:
   - **Normal**: đầu vào hợp lệ, luồng chính. Mỗi nhánh xử lý chính có ít nhất 1 case.
   - **Abnormal**: đầu vào không hợp lệ hoặc vi phạm nghiệp vụ → `AppException` (không tìm thấy, trùng, sai trạng thái, sai định dạng, quá hạn…).
   - **Boundary**: giá trị đúng tại biên (min, max, độ dài tối đa, danh sách rỗng, đúng hạn chót). Vượt biên (max + 1) xếp vào Abnormal.
3. Đánh mã UTC **riêng cho từng test class**, dạng `UTC` + 3 chữ số:
   - Mỗi class bắt đầu từ `UTC001` và đánh liên tục đến `UTCN` theo thứ tự method. Không nối tiếp số của class khác.
   - Các case của cùng một method mang số liền nhau, method sau đánh tiếp số của method trước. Ví dụ `getAllStudents` có 4 case là `UTC001`–`UTC004` thì method tiếp theo bắt đầu từ `UTC005`.
   - Sang class tiếp theo thì mã lại bắt đầu từ `UTC001`. Ví dụ `StudentServiceImplTest` có `UTC001`–`UTC082` thì `TeacherServiceImplTest` vẫn đánh từ `UTC001`, không đánh tiếp `UTC083`.
   - Trong một class không được trùng mã. Các class khác nhau được phép trùng, vì mỗi module là một sheet riêng trong báo cáo.
   - Thêm case vào class đã có: đánh tiếp số lớn nhất của chính class đó (nếu muốn chèn giữa thì đánh lại cả class và báo user, vì thứ tự dòng trong báo cáo thay đổi).
4. Trình bày bảng case ngắn gọn (ID | method | Type | Input | Expected) cho user TRƯỚC khi viết code, nêu rõ giả định nghiệp vụ.

## Bước 2 — Viết test

Quy ước:
- Một module = một test class `<LớpĐượcTest>Test`, đặt mirror package (vd `features/topic/service/impl/TopicServiceImplTest.java`, `features/topic/controller/TopicControllerTest.java`). Tên module trong file mapping = tên class bỏ hậu tố `Test`.
  - Thư mục `controller/` trong `src/test` đã có integration test cũ (`*IntegrationTest`, báo cáo 5.2). Unit test controller đặt cùng thư mục, phân biệt bằng hậu tố `ControllerTest`. KHÔNG đổi tên, di chuyển hay sửa các file `*IntegrationTest` đó.
- Class gắn `@ExtendWith({MockitoExtension.class, UtcReportExtension.class})`.
- Một `@Test` = một mã UTC. **Không** dùng `@Nested`, `@ParameterizedTest`, `@RepeatedTest`. Không cần `@DisplayName` (thông tin nằm trong annotation).
- Tên method test: `UTC004_<method>_<tình huống>_<kết quả>` (vd `UTC012_createTeachers_emailExist_throwAppException`).
- Test sắp theo thứ tự mã UTC; các test của cùng một method đứng liền nhau, có thể ngăn bằng comment `// ===== <method> =====`.
- Cách điền annotation (file UTF-8, **tiếng Anh** theo nguyên tắc 7, **ngôn ngữ nghiệp vụ** theo nguyên tắc 6):
  - `precondition`: trạng thái dữ liệu của hệ thống trước khi thao tác, mô tả như người dùng nhìn thấy. Dữ liệu mock (`given`/`when`) được dịch sang lời nghiệp vụ.
    - ĐÚNG: `"Student Lê Trung Đức, batch K63, already exists in the system"`, `"Email gv01@tlu.edu.vn is already used by another account"`, `"Topic \"Hệ thống quản lý thư viện\" already has 3/3 students"`.
    - SAI (chép code): `"studentRepository.findAllStudents(\"Lê Trung Đức\", \"K63\") returns 1 student"`, `"accountRepository.existsByEmail returns true"`.
    - SAI (viết tiếng Việt): `"Sinh viên Lê Trung Đức, khóa K63 đã tồn tại trong hệ thống"`.
    - Không có thì bỏ qua (mặc định N/A).
  - `input`: liệt kê **đúng các tham số trong chữ ký của method được test**, đúng tên, đúng thứ tự, mỗi tham số một dòng dạng `tên = giá trị`.
    - Trong code, mỗi tham số viết thành một chuỗi riêng kết thúc bằng `
` và nối bằng `+` (dòng cuối không có `
`) để dễ đọc, xem ví dụ đầy đủ bên dưới.
    - Mở file service để chép tên tham số, không viết theo trí nhớ. Không thêm dòng cho thứ không phải tham số (file Excel, học kỳ hiện tại... thuộc `precondition` hoặc giá trị của tham số).
    - Ví dụ `public List<String> getBatches(UUID semesterId, UUID majorId)` có 2 tham số thì viết:
      ```java
      input = "semesterId = Học kỳ 1 năm học 2025-2026
" +
              "majorId = null"
      ```
    - Mọi tham số đều phải có dòng, kể cả tham số `null` (ghi `= null`). Method không có tham số thì ghi `input = "N/A"`.
    - Giữ **đúng giá trị thật** truyền vào, kể cả khoảng trắng thừa hay chữ thường, vì đó thường là điều case đang test (ví dụ `keyword = "  Lê   Trung Đức "`).
    - ID/UUID ghi bằng tên nghiệp vụ, không ghi `<uuid ngành>`: ví dụ `majorId = Kỹ thuật phần mềm`, `publicId = student Lê Trung Đức`, `publicId = "abc"` (khi chính chuỗi sai định dạng là điều case test), `publicId = non-existent student identifier`.
    - `Pageable` / `Sort`: `pageable = page 0, size 15, sorted by name in ascending order`; không sort thì `sort = unsorted`.
    - Tham số là object (Request DTO): ghi `{tên field: giá trị}` với tên field đúng như trong class DTO, chỉ liệt kê field quan trọng với case, còn lại ghi `other fields valid` (hoặc `other fields unchanged` với form sửa). Ví dụ với `public StudentCreationResult updateStudentAccount(String publicId, StudentAccountUpdateRequest request)`:
      ```java
      input = "publicId = student Lê Trung Đức
" +
              "request = {studentCode: \"2251172489\", phone: \"0987654321\", other fields valid}"
      ```
    - Tham số là file upload (`MultipartFile`): mô tả nội dung file bằng tiếng Anh, dữ liệu giữ nguyên, ví dụ `file = .xlsx file with 2 rows: row 2 student code 2251172345 valid; row 3 email = "abc@"`.
  - `returns` / `exception` / `log` → 3 dòng `Return / Exception / Log Message` trong cột Expected:
    - `returns`: kết quả người dùng nhận được, viết tiếng Anh, không nhắc tên method/repository/kiểu dữ liệu Java.
      - ĐÚNG: `"The returned list contains 1 student named \"Lê Trung Đức\""`, `"A lecturer account is created with the role Giáo viên hướng dẫn"`, `"The list is sorted by most recently added students, 15 records per page"`.
      - SAI (chép code): `"Page contains 1 student ... (keyword trimmed + spaces collapsed, batch uppercased)"`, `"void; calls accountRepository.save once with role SUPERVISOR"`, `"Calls studentRepository.findAllStudents(...)"`.
      - SAI (viết tiếng Việt): `"Danh sách trả về có 1 sinh viên tên \"Lê Trung Đức\""`.
      - Giải thích cơ chế xử lý bên trong (trim, gộp khoảng trắng, viết hoa...) đã thể hiện qua `input` và tên case, không ghi lại vào `returns`.    - `exception`: chỉ ghi **câu thông báo lỗi người dùng nhìn thấy**, tức message tiếng Việt trong `ErrorCode`, chép đúng từng chữ. Đây là dữ liệu đặc thù (nguyên tắc 7) nên giữ tiếng Việt, không dịch.
      - ĐÚNG: `"Trường sắp xếp không hợp lệ"`.
      - SAI: `"AppException: INVALID_SORT_FIELD (\"Trường sắp xếp không hợp lệ\"); studentRepository not called"`, `"Invalid sort field"` (tự dịch message).
      - Code test vẫn assert đúng `ErrorCode` như cũ; chỉ phần chữ trong annotation là đổi.
      - Kiểm tra phụ ở nhánh lỗi kiểu `verify(repo, never()).save(any())` không cần ghi vào annotation.
    - `log`: câu thông báo hệ thống trả về/hiển thị cho người dùng mà test có kiểm tra, chép đúng từng chữ tiếng Việt (ví dụ message từng dòng trong kết quả import: `"Email không đúng định dạng"`). Có nhiều dòng thì phần dẫn viết tiếng Anh: `Row 2: "Thêm sinh viên thành công"; Row 3: "Email không đúng định dạng"`. Không kiểm tra thì bỏ qua (N/A).
  - Ví dụ đầy đủ một case:
    ```java
    // getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllStudents", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức, batch K64, majoring in Kỹ thuật phần mềm, has confirmed the thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026
" +
                    "keyword = \"  Lê   Trung Đức \"
" +
                    "batch = \" k64 \"
" +
                    "majorId = Kỹ thuật phần mềm
" +
                    "status = \"STAGE_2_TOPIC_CONFIRMED\"
" +
                    "pageable = page 0, size 15, sorted by name in ascending order",
            returns = "The returned list contains 1 student named \"Lê Trung Đức\". The first page is displayed with 15 records per page, sorted by First Name and Last Name in ascending order")
    ```
    Bản SAI của cùng case (viết tiếng Việt, gộp `input` thành 1 dòng):
    ```java
    @UnitTestCase(id = "UTC001", method = "getAllStudents", type = Type.NORMAL,
            precondition = "Sinh viên Lê Trung Đức, khóa K64, ngành Kỹ thuật phần mềm đã chốt tên đề tài trong Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026
keyword = \"  Lê   Trung Đức \"
batch = \" k64 \"
majorId = Kỹ thuật phần mềm
status = \"STAGE_2_TOPIC_CONFIRMED\"
pageable = page 0, size 15, sắp xếp theo name tăng dần",
            returns = "Danh sách trả về có 1 sinh viên tên \"Lê Trung Đức\", hiển thị trang đầu, mỗi trang 15 dòng, sắp xếp theo Tên rồi Họ tăng dần")
    ```
- Kỹ thuật dùng chung (giữ từ style cũ):
  - Given → When → Then; assert bằng AssertJ.
  - Lỗi nghiệp vụ: `assertThatThrownBy(...).isInstanceOf(AppException.class).extracting("errorCode").isEqualTo(ErrorCode.X)` — luôn kiểm tra đúng `ErrorCode`.
  - Chỉ stub những gì method thực sự gọi (strict stubs báo `UnnecessaryStubbingException` nếu thừa).
  - Side effect: `verify(repo).save(...)`, `ArgumentCaptor`, và `verify(repo, never()).save(any())` cho nhánh lỗi.
  - **Quy tắc matcher trong `verify`** (để `verify` kiểm tra đúng cái annotation đã ghi):
    - Tham số có giá trị ghi trong `input` / `returns` → dùng `eq(...)`, `isNull()` hoặc `ArgumentCaptor` rồi assert. KHÔNG dùng `any()`.
    - Service biến đổi giá trị trước khi truyền xuống (ví dụ thêm sort mặc định vào `Pageable`, trim chuỗi rỗng thành `null`) → dùng `ArgumentCaptor` và assert **giá trị sau biến đổi**. Dùng `eq(<giá trị đầu vào>)` lúc này là sai. `returns` mô tả kết quả đó bằng lời nghiệp vụ (ví dụ "15 records per page, most recently added students first").
    - Vì `input` liệt kê mọi tham số của method, tham số nào được service chuyển xuống dependency (kể cả giá trị `null`) thì `verify` phải dùng `eq(...)` / `isNull()` / `ArgumentCaptor` tương ứng.
    - `any()` chỉ dùng cho đối số do service tự tạo ra mà case này không quan tâm (ví dụ tập mã SV gom từ file khi case không test bước tra cứu), hoặc trong stub `given(...)` khi `verify` bên dưới đã kiểm tra lại bằng matcher cụ thể.
    - Mọi tham số trong `verify`/stub phải khớp đúng **số lượng và thứ tự** của chữ ký method thật. Mở file Repository/Service để đếm, không viết theo trí nhớ. (Annotation không ghi chữ ký method, nhưng code test phải đúng.)
  - Helper dùng chung trong class test (ví dụ helper stub + capture) có `verify(...any()...)` bên trong: không coi `verify` trong helper là đã kiểm tra tham số. Test nào ghi giá trị trong annotation thì phải tự assert giá trị đó.
  - Service gọi `authenticationService.getAccountInfo()` → mock `AuthenticationService`, stub trả `Account` test.
  - `@PreAuthorize` KHÔNG chạy trong unit test → không viết case phân quyền ở đây.
  - Test import Excel: tạo file bằng `XSSFWorkbook` bọc trong `MockMultipartFile` (xem helper `buildStudentExcel` / `toFile` trong `StudentServiceImplTest`).
  - Helper/util static mà service gọi tới: không mock, không viết test class riêng; để chúng chạy thật trong test của service (nguyên tắc 5).

Mẫu (tên lớp, method, ErrorCode chỉ là ví dụ — phải dùng đúng tên có trong project):
```java
@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TopicServiceImplTest {

    @Mock TopicRepository topicRepository;
    @InjectMocks TopicServiceImpl topicService;

    // ===== registerTopic =====

    // registerTopic(UUID topicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "registerTopic", type = UnitTestCase.Type.ABNORMAL,
            precondition = "Topic \"Hệ thống quản lý thư viện\" already has 3/3 students",
            input = "topicId = topic \"Hệ thống quản lý thư viện\"",
            exception = "Đề tài đã đủ số lượng sinh viên")
    void UTC010_registerTopic_topicFull_throwAppException() {
        given(topicRepository.findByPublicId(topicId)).willReturn(Optional.of(fullTopic));

        assertThatThrownBy(() -> topicService.registerTopic(topicId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_FULL);
        verify(topicRepository, never()).save(any());
    }
}
```

## Bước 2b — Tự đối chiếu annotation với code (BẮT BUỘC trước khi chạy)

AI viết cả annotation lẫn code test nên rất dễ lệch nhau mà không ai thấy: test vẫn xanh nhưng báo cáo mô tả sai. Với **từng** `@Test`, đọc lại annotation cạnh thân method và kiểm tra:

| # | Câu hỏi | Nếu sai |
|---|---|---|
| 1 | Mỗi ý trong `returns` / `exception` / `log` có `assert`/`verify` tương ứng không? | Thêm assert, hoặc bỏ ý đó khỏi annotation |
| 2 | Mỗi `assert`/`verify` chính đã được mô tả (bằng lời nghiệp vụ) trong annotation chưa? (Test controller: chỉ cần kết quả cốt lõi, và `returns` phải ngắn gọn theo Bước 2c) | Bổ sung vào `returns` (test controller: cắt bớt phần không phải cốt lõi) |
| 3 | Mỗi giá trị trong `input` có được kiểm tra không? Có tham số nào ghi giá trị trong annotation mà `verify`/stub lại dùng `any()` không? | Đổi sang `eq(...)` / `isNull()` / `ArgumentCaptor`, hoặc bỏ giá trị đó khỏi annotation |
| 4 | `verify`/stub có đúng số lượng, thứ tự tham số như chữ ký method thật không? | Sửa code test theo chữ ký thật |
| 5 | `exception` có đúng từng chữ message của `ErrorCode` mà `assertThatThrownBy` đang kiểm tra không? | Chép lại message từ `ErrorCode.java` |
| 6 | `precondition` có cùng ý với các `given`/`when` đang stub không? | Sửa cho khớp |
| 7 | Annotation còn sót tên method, repository, `ErrorCode`, kiểu Java (`Page`, `void`, `Optional`), `<uuid ...>` không? | Viết lại bằng lời nghiệp vụ (nguyên tắc 6). Riêng tên tham số trong `input` và tên field DTO là ngoại lệ, phải giữ đúng như code |
| 8 | `input` có đủ và đúng tên, đúng thứ tự các tham số trong chữ ký method, mỗi tham số một dòng (kể cả tham số `null`) không? | Chép lại tên tham số từ file service / controller |
| 9 | Mã UTC trong class có bắt đầu từ `UTC001`, liên tục, không trùng, các case cùng method đứng liền nhau không? | Đánh lại mã cả class |
| 10 | (Cả test service lẫn test controller) Chữ trong `precondition` / `input` / `returns` / `log` đã là tiếng Anh chưa? Tiếng Việt chỉ còn ở dữ liệu đặc thù (tên người, ngành, học kỳ, lớp, giá trị chuỗi thật) và message hệ thống (`ErrorCode`, message thành công của `APIResponse`) chép đúng từng chữ? `exception` có bị tự dịch sang tiếng Anh không? | Viết lại phần mô tả bằng tiếng Anh, giữ nguyên dữ liệu và message (nguyên tắc 7) |

Ví dụ lệch thường gặp:
```java
// SAI: annotation chép lại code (tên repository, chữ ký method);
//      input ghi "page 0, size 15" nhưng verify dùng any() cho pageable → không hề kiểm tra
@UnitTestCase(id = "UTC002", method = "getAllStudents", type = Type.BOUNDARY,
        input = "keyword = \"   \"; batch = \"\"; majorId = null; pageable = page 0, size 15",
        returns = "Calls studentRepository.findAllStudents(null, null, null, pageable)")
void UTC002_...() {
    ...
    verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(), isNull(), isNull(), any());
}

// ĐÚNG: annotation viết bằng lời nghiệp vụ; code kiểm tra đủ mọi điều annotation ghi.
//       pageable được capture và assert giá trị SAU khi service xử lý
//       (service có thể thêm sort mặc định nên không dùng eq(PageRequest.of(0, 15)))
@UnitTestCase(id = "UTC002", method = "getAllStudents", type = Type.BOUNDARY,
        input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                "keyword = \"   \"\n" +
                "batch = \"\"\n" +
                "majorId = null\n" +
                "status = null\n" +
                "pageable = page 0, size 15",
        returns = "No filtering by keyword or batch (a search box containing only spaces is treated as empty). The first page is displayed with 15 records per page")
void UTC002_...() {
    ...
    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(), isNull(), isNull(), captor.capture());
    assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
    assertThat(captor.getValue().getPageSize()).isEqualTo(15);
}
```

Khi trình bày kết quả cho user (Bước 4), ghi một dòng xác nhận đã đối chiếu xong, kèm danh sách case đã sửa annotation hoặc sửa matcher (nếu có).

## Bước 2c — Unit test cho Controller

Mọi quy tắc ở Bước 1, 2, 2b vẫn áp dụng (mã UTC riêng từng class bắt đầu `UTC001`, annotation tiếng Anh + ngôn ngữ nghiệp vụ, khớp 1-1 với assert). Khác biệt so với test service:

- **Hạ tầng**: class gắn `@ExtendWith({MockitoExtension.class, UtcReportExtension.class})`, `@Mock` service, `@InjectMocks` controller, dựng `MockMvc` bằng `MockMvcBuilders.standaloneSetup(controller)` trong `@BeforeEach`:
  - `.setControllerAdvice(new GlobalException())` để lỗi (`AppException`, `@Valid`, request sai) trả về đúng `APIResponse` lỗi như thật.
  - Controller có tham số `Pageable` → thêm `.setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())`.
  - Không dùng `@WebMvcTest` / `@SpringBootTest` / `@MockBean`, không bật Spring Security, không cần token.
- **Gửi request** bằng `mockMvc.perform(get/post/put/patch/delete/multipart(...))` đúng URL và HTTP method trong controller; body JSON tạo từ `ObjectMapper` (đăng ký `JavaTimeModule` nếu DTO có ngày giờ).
- **Phân loại case**:
  - Normal: request hợp lệ → service được gọi đúng tham số, response HTTP 200, `code` 1000, `message` / `data` đúng.
  - Abnormal: body vi phạm `@Valid` (service KHÔNG được gọi), service ném `AppException` (stub `willThrow`) → response đúng HTTP status, `code`, `message` của `ErrorCode`; path variable sai kiểu UUID, thiếu body / JSON hỏng → `INVALID_REQUEST`.
  - Boundary: giá trị đúng tại biên của annotation validate trên DTO (`@Size(max = 50)` → đúng 50 ký tự), `Pageable` mặc định khi không truyền `page`/`size` (giá trị trong `@PageableDefault`).
- **Annotation**:
  - `method`: tên method trong controller (vd `createStudent`).
  - `input`: các tham số trong chữ ký method của **controller**, đúng tên, đúng thứ tự, mỗi tham số một dòng (quy tắc như Bước 2). Không ghi URL / HTTP method vào `input` (đã nằm trong code test).
  - `precondition`: kết quả service trả về hoặc lỗi service báo, viết bằng lời nghiệp vụ (vd `"The system already has a student with student code 2251172489"`). Không nhắc tới mock / service.
  - `returns` — **ngắn gọn, chỉ ghi kết quả cốt lõi (BẮT BUỘC, chỉ áp dụng cho test controller)**: một câu ngắn (khoảng ≤ 20 từ) gồm HTTP status, mã `code` và kết quả chính người dùng nhận được (message thành công hoặc dữ liệu chính). Không liệt kê từng field trong `data`, phân trang, sắp xếp, tham số chuyển xuống service hay giải thích lý do.
    - Các kiểm tra phụ (`verify` tham số service, `jsonPath` của field phụ, phân trang) vẫn assert trong code nhưng không cần ghi vào `returns` (ngoại lệ của nguyên tắc 4 cho test controller). Điều gì đã ghi trong `returns` thì vẫn phải có assert.
    - ĐÚNG: `"HTTP 200, code 1000, message \"Thêm mới thành công\""`, `"HTTP 200, code 1000, returns 1 student named \"Lê Trung Đức\""`.
    - SAI (quá dài): `"HTTP 200, code 1000, the returned page contains 1 student named \"Lê Trung Đức\" with student code 2251172489, batch K64, 15 records per page sorted by name; the search keyword is passed to the system unchanged"`.
  - `exception`: message tiếng Việt của `ErrorCode` trong response lỗi, chép đúng từng chữ (vd `"Email đã tồn tại"`). Trong code assert cả HTTP status, `$.code` và `$.message` theo `ErrorCode`.
  - **Ngôn ngữ (BẮT BUỘC, nguyên tắc 7)**: mọi chữ trong `precondition`, `input`, `returns`, `exception`, `log` của test controller viết **tiếng Anh**, để file mapping xuất ra báo cáo 5.1 cùng ngôn ngữ với test service. Chỉ giữ tiếng Việt, chép đúng từng chữ, cho:
    - dữ liệu đặc thù (họ tên, ngành, học kỳ, lớp, tên đề tài, giá trị chuỗi gửi lên thật);
    - message của `ErrorCode` trong response lỗi;
    - message thành công trong `APIResponse` (vd `"Thêm mới thành công"`, `"Cập nhật thành công"`, `"Xử lý file import hoàn tất"`).
    - ĐÚNG: `returns = "HTTP 200, code 1000, message \"Thêm mới thành công\""`.
    - SAI (viết tiếng Việt): `returns = "HTTP 200, code 1000, trả về thông báo \"Thêm mới thành công\""`.
    - SAI (tự dịch message hệ thống): `exception = "Topic title must not be blank"` thay vì `"Tên đề tài không được để trống"`.
- **Kiểm tra**: `andExpect(status()...)`, `jsonPath("$.code")`, `jsonPath("$.message")`, `jsonPath("$.data...")`; `verify(service).<method>(eq(...))` hoặc `ArgumentCaptor` để kiểm tra controller chuyển đúng tham số xuống service (quy tắc matcher ở Bước 2 vẫn áp dụng); case lỗi `@Valid` thêm `verifyNoInteractions(service)`.
- KHÔNG viết case phân quyền 401/403 trong controller test (không có Spring Security), các case này thuộc báo cáo 5.2.

Mẫu (tên lớp, method, URL, ErrorCode chỉ là ví dụ — phải dùng đúng tên có trong project):
```java
@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TopicControllerTest {

    @Mock TopicService topicService;
    @InjectMocks TopicController topicController;

    MockMvc mockMvc;
    final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(topicController)
                .setControllerAdvice(new GlobalException())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    // ===== createTopic =====

    // createTopic(TopicCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC001", method = "createTopic", type = UnitTestCase.Type.ABNORMAL,
            input = "request = {title: \"\", other fields valid}",
            exception = "Tên đề tài không được để trống")
    void UTC001_createTopic_titleBlank_returnValidationError() throws Exception {
        TopicCreationRequest request = validRequest();
        request.setTitle("");

        mockMvc.perform(post("/topic")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is(ErrorCode.TOPIC_TITLE_EMPTY.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(ErrorCode.TOPIC_TITLE_EMPTY.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.TOPIC_TITLE_EMPTY.getMessage()));
        verifyNoInteractions(topicService);
    }
}
```
Mở `ErrorCode.java` để dùng đúng tên getter (`getCode`, `getMessage`, `getHttpStatus`...) và `APIResponse` để dùng đúng tên field trong `jsonPath`.

## Bước 3 — Chạy test

Hỏi user một lần: vòng test (1/2/3, mặc định 1) và tên người test (vd `HanhNH`) nếu chưa biết.

PowerShell (mỗi tham số `-D...` phải nằm trong nháy kép):
```powershell
.\mvnw.cmd test "-Dtest=TopicServiceImplTest" "-Dutc.round=1" "-Dutc.tester=HanhNH" "-Dutc.outDir=doc/test_report/Unit_Test_Report"
```
Bash: `./mvnw test -Dtest=TopicServiceImplTest -Dutc.round=1 -Dutc.tester=HanhNH -Dutc.outDir=doc/test_report/Unit_Test_Report`. Nhiều class: `-Dtest=AServiceImplTest,BServiceImplTest,AControllerTest`.

Sau khi chạy:
- Tìm dòng `[UTC-REPORT] <Module> | round N | x Passed, y Failed, z Pending | <đường dẫn>`. File mapping: `doc/test_report/Unit_Test_Report/<feature>/<Module>_round<N>.xlsx` (file trong thư mục đã `.gitignore`, không commit). Đây là mặc định trong code nên không truyền `-Dutc.outDir` vẫn ghi đúng chỗ; tham số trong lệnh chỉ để ghi rõ đường dẫn.
- `BUILD FAILURE` vì có test fail là bình thường, file mapping vẫn được ghi. Lỗi biên dịch → sửa code test (không sửa code production) rồi chạy lại.
- Cột Note có `[CẢNH BÁO]` (thiếu annotation, trùng mã, mã không bắt đầu bằng UTC) → sửa test và chạy lại trước khi báo user.

## Bước 4 — Báo lại cho user

1. Đường dẫn file mapping.
2. Bảng tóm tắt: ID | Method | Type | Kết quả | Ghi chú.
3. Mỗi case Failed: nguyên nhân có thể (lỗi code nghiệp vụ hay giả định sai) và đề xuất cách sửa, KHÔNG tự sửa. Nhắc user đặt Defect ID nếu cần, không tự bịa.
4. Nếu là module mới: thông tin cho sheet **Test Cases** (Module Name, Sheet Name, Description, Pre-Condition).
5. Cách dán vào báo cáo 5.1 (luôn *Paste Special → Values*, Ctrl+Alt+V, để giữ định dạng template):
   - **Round 1**: trong file mapping chọn từ ô A2 đến hết cột P, sang sheet module của báo cáo (đã xoá các dòng mẫu cũ), chọn ô **A12** rồi dán. Ô B2 của sheet ghi tên module.
   - **Round 2/3**: chỉ copy 3 cột của vòng đó (Round 2: I–K, Round 3: L–N) dán vào đúng các cột đó. Thứ tự dòng giống vòng trước nếu không thêm/bớt test; nếu có thay đổi thì liệt kê các mã UTC mới/bị xoá để user chèn dòng.
   - Lưu ý template gốc: danh sách chọn ở cột Round chưa có "Failed" (dán Values vẫn được); sheet Test Statistics đang lấy số liệu Round 3.

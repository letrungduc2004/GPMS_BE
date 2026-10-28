package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.AccountStatusFilter;
import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportRowResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class UserServiceImplTest {

    private static final String[] HEADER = {"Mã sinh viên", "Họ", "Tên", "Email", "Số điện thoại", "Khóa", "Lớp", "Ngành"};

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private MajorService majorService;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private MajorScopeResolver majorScopeResolver;

    @InjectMocks
    private UserServiceImpl userService;

    private final UUID majorId = UUID.randomUUID();
    private final UUID publicId = UUID.randomUUID();

    private Major major;
    private Role studentRole;

    @BeforeEach
    void setUp() {
        major = Major.builder().id(1L).code("7480103").name("Kỹ thuật phần mềm").build();
        studentRole = new Role();
        studentRole.setName("STUDENT");
        lenient().when(majorService.getAllMajorEntities()).thenReturn(List.of(major));
        lenient().when(roleRepository.findById("STUDENT")).thenReturn(Optional.of(studentRole));
        // Mặc định người gọi là Admin (mọi ngành); case phạm vi ngành tự stub lại
        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.allMajors());
    }

    // ===================== Helper chung =====================

    private static void writeRow(Sheet sheet, int rowIndex, String... values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i]);
        }
    }

    private static MockMultipartFile toFile(XSSFWorkbook workbook, String fileName) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.write(out);
            return new MockMultipartFile("file", fileName,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", out.toByteArray());
        }
    }


    @SuppressWarnings("unchecked")
    private List<Account> capturedAccounts() {
        ArgumentCaptor<List<Account>> captor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    // ===================== Helper sinh viên =====================

    // Gọi service rồi lấy Pageable thực sự truyền xuống repository
    private Pageable capturedPageable(String keyword, String batch, UUID major, AccountStatusFilter status,
                                      Pageable pageable) {
        when(studentRepository.findAllStudents(any(), any(), any(), any(), eq(true), any(), any())).thenReturn(Page.empty());
        userService.getAllStudents(keyword, batch, major, status, pageable);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(any(), any(), any(), any(), eq(true), any(), captor.capture());
        return captor.getValue();
    }

    private StudentCreationRequest.StudentCreationRequestBuilder validRequest() {
        return StudentCreationRequest.builder()
                .studentCode("2251172489")
                .firstName("Lê Trung")
                .lastName("Đức")
                .email("duc@gmail.com")
                .phone("0987654321")
                .batch("K64")
                .className("64KTPM1")
                .major("Kỹ thuật phần mềm");
    }

    private Student existingStudent(boolean accountActive, boolean studentActive) {
        Account account = Account.builder()
                .id(10L).email("duc@gmail.com").firstName("Lê Trung").lastName("Đức")
                .phone("0911111111").status(accountActive).build();
        return Student.builder()
                .id(20L).studentCode("2251172489").batch("K64").className("63KTPM1")
                .status(studentActive).major(major).account(account).build();
    }

    // Khớp y hệt existingStudent (lớp 63KTPM1, SĐT 0911111111)
    private StudentCreationRequest.StudentCreationRequestBuilder sameAsExistingRequest() {
        return validRequest().className("63KTPM1").phone("0911111111");
    }

    private void assertResult(StudentCreationResult result, int code, String message) {
        assertThat(result.getCode()).isEqualTo(code);
        assertThat(result.getMessage()).isEqualTo(message);
    }

    private void givenExisting(Student student) {
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(student));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(student.getAccount()));
    }

    private void givenNothingInDb() {
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of());
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of());
    }

    private void assertError(StudentCreationRequest request, ErrorCode expected) {
        assertThatThrownBy(() -> userService.createStudent(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }

    // Lỗi ROW_INFO_INVALID (sai từ 2 trường trở lên): message liệt kê các trường sai
    private void assertInvalid(StudentCreationRequest request, String expectedMessage) {
        assertThatThrownBy(() -> userService.createStudent(request))
                .isInstanceOf(AppException.class)
                .hasMessage(expectedMessage)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ROW_INFO_INVALID);
    }

    // Lỗi ACCOUNT_DUPLICATED: message liệt kê các trường bị trùng
    private void assertDuplicated(StudentCreationRequest request, String expectedMessage) {
        assertThatThrownBy(() -> userService.createStudent(request))
                .isInstanceOf(AppException.class)
                .hasMessage(expectedMessage)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
    }

    @SuppressWarnings("unchecked")
    private List<Student> capturedStudents() {
        ArgumentCaptor<List<Student>> captor = ArgumentCaptor.forClass(List.class);
        verify(studentRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    private MockMultipartFile buildStudentExcel(Consumer<Sheet> filler) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADER.length; i++) {
                header.createCell(i).setCellValue(HEADER[i]);
            }
            filler.accept(sheet);
            return toFile(workbook, "students.xlsx");
        }
    }

    private String[] validRow(String code, String email) {
        return validRow(code, email, "0987654321");
    }

    // Mỗi SĐT chỉ thuộc 1 tài khoản: file nhiều dòng hợp lệ phải dùng SĐT khác nhau
    private String[] validRow(String code, String email, String phone) {
        return new String[]{code, "Lê Trung", "Đức", email, phone, "K64", "64KTPM1", "Kỹ thuật phần mềm"};
    }

    // ===== getAllStudents =====

    @Test
    @UnitTestCase(id = "UTC001", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents(\"Lê Trung Đức\", \"K63\", majorId, true, pageable) trả về 1 sinh viên",
            input = "keyword = \"  Lê   Trung Đức \"; batch = \" k63 \"; majorId = <uuid ngành>; status = ACTIVE; pageable = page 0, size 15",
            returns = "Page có 1 sinh viên tên \"Lê Trung Đức\" (keyword được trim + gộp khoảng trắng, khóa viết hoa, ACTIVE -> true)")
    void UTC001_getAllStudents_messyFilters_normalizedBeforeQuery() {
        StudentResponse student = StudentResponse.builder()
                .studentCode("2251172489").name("Lê Trung Đức").majorName("Kỹ thuật phần mềm")
                .className("63KTPM1").status(true).build();
        when(studentRepository.findAllStudents(eq("Lê Trung Đức"), eq("K63"), eq(majorId),
                eq(true), eq(true), any(), any())).thenReturn(new PageImpl<>(List.of(student)));

        Page<StudentResponse> result = userService.getAllStudents("  Lê   Trung Đức ", " k63 ", majorId,
                AccountStatusFilter.ACTIVE, PageRequest.of(0, 15));

        assertThat(result.getContent()).singleElement()
                .satisfies(s -> assertThat(s.getName()).isEqualTo("Lê Trung Đức"));
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "keyword = \"   \"; batch = \"\"; majorId = null; status = ACTIVE; pageable = page 0, size 15",
            returns = "Gọi studentRepository.findAllStudents(null, null, null, true, pageable) - chuỗi rỗng/toàn khoảng trắng không lọc")
    void UTC002_getAllStudents_blankFilters_passNullToRepository() {
        capturedPageable("   ", "", null, AccountStatusFilter.ACTIVE, PageRequest.of(0, 15));

        verify(studentRepository).findAllStudents(isNull(), isNull(), isNull(), eq(true), eq(true), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "Gọi 3 lần với status = INACTIVE; status = ALL; status = null",
            returns = "Tham số status truyền xuống repository lần lượt: false; null; true (mặc định ACTIVE)")
    void UTC003_getAllStudents_statusFilters_mappedToBoolean() {
        when(studentRepository.findAllStudents(any(), any(), any(), any(), eq(true), any(), any())).thenReturn(Page.empty());

        userService.getAllStudents(null, null, null, AccountStatusFilter.INACTIVE, PageRequest.of(0, 15));
        userService.getAllStudents(null, null, null, AccountStatusFilter.ALL, PageRequest.of(0, 15));
        userService.getAllStudents(null, null, null, null, PageRequest.of(0, 15));

        verify(studentRepository).findAllStudents(isNull(), isNull(), isNull(), eq(false), eq(true), any(), any());
        verify(studentRepository).findAllStudents(isNull(), isNull(), isNull(), isNull(), eq(true), any(), any());
        verify(studentRepository).findAllStudents(isNull(), isNull(), isNull(), eq(true), eq(true), any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "status = ALL; pageable = page 2, size 15, không có sort",
            returns = "Pageable truyền xuống: page 2, size 15, sort s.status DESC, s.id DESC")
    void UTC004_getAllStudents_noSort_defaultActiveFirstNewestFirst() {
        Pageable result = capturedPageable(null, null, null, AccountStatusFilter.ALL, PageRequest.of(2, 15));

        assertThat(result.getPageNumber()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(15);
        assertThat(result.getSort()).containsExactly(Sort.Order.desc("s.status"), Sort.Order.desc("s.id"));
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "status = ACTIVE; pageable = page 0, size 15, sort = name ASC",
            returns = "Sort truyền xuống: a.lastName ASC, a.firstName ASC, s.id DESC")
    void UTC005_getAllStudents_sortByName_sortLastNameThenFirstName() {
        Pageable result = capturedPageable(null, null, null, AccountStatusFilter.ACTIVE,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(result.getSort()).containsExactly(
                Sort.Order.asc("a.lastName"), Sort.Order.asc("a.firstName"), Sort.Order.desc("s.id"));
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "status = ACTIVE; pageable = page 0, size 15, sort = className DESC, studentCode ASC",
            returns = "Sort truyền xuống: s.className DESC, s.studentCode ASC, s.id DESC")
    void UTC006_getAllStudents_multipleSortFields_mappedInOrder() {
        Pageable result = capturedPageable(null, null, null, AccountStatusFilter.ACTIVE,
                PageRequest.of(0, 15, Sort.by(Sort.Order.desc("className"), Sort.Order.asc("studentCode"))));

        assertThat(result.getSort()).containsExactly(
                Sort.Order.desc("s.className"), Sort.Order.asc("s.studentCode"), Sort.Order.desc("s.id"));
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "status = ACTIVE; pageable = page 0, size 15, sort = majorName DESC",
            returns = "Sort truyền xuống: m.name DESC, s.id DESC")
    void UTC007_getAllStudents_sortByMajorName_mappedToMajorTable() {
        Pageable result = capturedPageable(null, null, null, AccountStatusFilter.ACTIVE,
                PageRequest.of(0, 15, Sort.by(Sort.Order.desc("majorName"))));

        assertThat(result.getSort()).containsExactly(Sort.Order.desc("m.name"), Sort.Order.desc("s.id"));
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getAllStudents", type = Type.ABNORMAL,
            input = "status = ACTIVE; sort lần lượt = id, password, a.status, status, email, batch",
            exception = "AppException: INVALID_SORT_FIELD (\"Trường sắp xếp không hợp lệ\"); không gọi studentRepository")
    void UTC008_getAllStudents_sortFieldNotWhitelisted_throwAppException() {
        for (String field : List.of("id", "password", "a.status", "status", "email", "batch")) {
            assertThatThrownBy(() -> userService.getAllStudents(null, null, null, AccountStatusFilter.ACTIVE,
                    PageRequest.of(0, 15, Sort.by(field))))
                    .isInstanceOf(AppException.class)
                    .extracting("errorCode")
                    .isEqualTo(ErrorCode.INVALID_SORT_FIELD);
        }
        verifyNoInteractions(studentRepository);
    }

    // ===== getStudentDetail =====

    @Test
    @UnitTestCase(id = "UTC009", method = "getStudentDetail", type = Type.NORMAL,
            precondition = "studentRepository.findStudentDetail(publicId) trả về sinh viên 2251172489",
            input = "publicId = <uuid sinh viên>",
            returns = "StudentDetailResponse có email = \"2251172489@gmail.com\", phone = \"0911111111\", batch = \"K63\"")
    void UTC009_getStudentDetail_found_returnFullDetail() {
        StudentDetailResponse detail = StudentDetailResponse.builder()
                .publicId(publicId).studentCode("2251172489").name("Lê Trung Đức")
                .email("2251172489@gmail.com").phone("0911111111").majorName("Kỹ thuật phần mềm")
                .className("63KTPM1").batch("K63").status(true).build();
        when(studentRepository.findStudentDetail(eq(publicId), eq(true), any())).thenReturn(Optional.of(detail));

        StudentDetailResponse result = userService.getStudentDetail(publicId.toString());

        assertThat(result.getPhone()).isEqualTo("0911111111");
        assertThat(result.getEmail()).isEqualTo("2251172489@gmail.com");
        assertThat(result.getBatch()).isEqualTo("K63");
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "getStudentDetail", type = Type.ABNORMAL,
            precondition = "studentRepository.findStudentDetail(publicId) trả về Optional.empty()",
            input = "publicId = <uuid không có trong DB>",
            exception = "AppException: STUDENT_NOT_FOUND (\"Sinh viên không tồn tại\")")
    void UTC010_getStudentDetail_notFound_throwAppException() {
        when(studentRepository.findStudentDetail(eq(publicId), eq(true), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getStudentDetail(publicId.toString()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "getStudentDetail", type = Type.ABNORMAL,
            input = "publicId = \"abc-123\"",
            exception = "AppException: STUDENT_NOT_FOUND (\"Sinh viên không tồn tại\"); không gọi studentRepository")
    void UTC011_getStudentDetail_malformedPublicId_throwAppException() {
        assertThatThrownBy(() -> userService.getStudentDetail("abc-123"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verifyNoInteractions(studentRepository);
    }

    // ===== createStudent =====

    @Test
    @UnitTestCase(id = "UTC013", method = "createStudent", type = Type.ABNORMAL,
            input = "request = {studentCode: \"2251172489\", phone: \"987654321\", các trường khác hợp lệ}",
            exception = "AppException: PHONE_INVALID (\"Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0\"); không truy vấn DB")
    void UTC013_createStudent_oneFormatError_throwSpecificError() {
        assertError(validRequest().phone("987654321").build(), ErrorCode.PHONE_INVALID);
        verify(studentRepository, never()).findAllByStudentCodeIn(any());
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "createStudent", type = Type.ABNORMAL,
            input = "request = {phone: \"123\", batch: \"64\", các trường khác hợp lệ}",
            exception = "AppException: ROW_INFO_INVALID (\"Số điện thoại và Khóa không hợp lệ, vui lòng kiểm tra lại\")")
    void UTC014_createStudent_twoFormatErrors_listInvalidFields() {
        assertInvalid(validRequest().phone("123").batch("64").build(),
                "Số điện thoại và Khóa không hợp lệ, vui lòng kiểm tra lại");
    }

    @Test
    @UnitTestCase(id = "UTC120", method = "createStudent", type = Type.ABNORMAL,
            input = "request = {lastName: \"Đức2\", phone: \"123\", batch: \"64\", các trường khác hợp lệ}",
            exception = "AppException: ROW_INFO_INVALID (\"Tên, Số điện thoại và Khóa không hợp lệ, vui lòng kiểm tra lại\"); các trường xếp theo thứ tự cột")
    void UTC120_createStudent_threeFormatErrors_listInvalidFieldsInColumnOrder() {
        assertInvalid(validRequest().batch("64").phone("123").lastName("Đức2").build(),
                "Tên, Số điện thoại và Khóa không hợp lệ, vui lòng kiểm tra lại");
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "createStudent", type = Type.ABNORMAL,
            input = "request = {studentCode: \"   \", các trường khác hợp lệ}",
            exception = "AppException: STUDENT_CODE_EMPTY (\"Mã sinh viên không được để trống\") - chỉ 1 lỗi trống, không sinh thêm lỗi định dạng")
    void UTC015_createStudent_blankStudentCode_throwEmptyError() {
        assertError(validRequest().studentCode("   ").build(), ErrorCode.STUDENT_CODE_EMPTY);
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "createStudent", type = Type.ABNORMAL,
            input = "request = {lastName: \"Đức2\", các trường khác hợp lệ}",
            exception = "AppException: LAST_NAME_INVALID (\"Tên chỉ được chứa chữ cái\")")
    void UTC016_createStudent_lastNameHasDigit_throwAppException() {
        assertError(validRequest().lastName("Đức2").build(), ErrorCode.LAST_NAME_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "createStudent", type = Type.ABNORMAL,
            precondition = "majorService.getAllMajorEntities trả về 1 ngành \"Kỹ thuật phần mềm\" (7480103)",
            input = "request = {major: \"Ngành không tồn tại\", các trường khác hợp lệ}",
            exception = "AppException: MAJOR_INVALID (\"Ngành học không tồn tại trong hệ thống\")")
    void UTC017_createStudent_majorUnknown_throwAppException() {
        assertError(validRequest().major("Ngành không tồn tại").build(), ErrorCode.MAJOR_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "createStudent", type = Type.ABNORMAL,
            input = "request.email lần lượt = \"duc@e.tlu.edu.vn\", \"duc@tlu.edu.vn\", \"duc@sub.gmail.com\", \"duc@gmail.com.vn\"",
            exception = "AppException: STUDENT_EMAIL_DOMAIN_INVALID (\"Email sinh viên phải có đuôi @gmail.com\"); không truy vấn DB")
    void UTC018_createStudent_emailNotGmail_throwDomainError() {
        for (String email : List.of("duc@e.tlu.edu.vn", "duc@tlu.edu.vn", "duc@sub.gmail.com", "duc@gmail.com.vn")) {
            assertError(validRequest().email(email).build(), ErrorCode.STUDENT_EMAIL_DOMAIN_INVALID);
        }
        verify(studentRepository, never()).findAllByStudentCodeIn(any());
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "createStudent", type = Type.ABNORMAL,
            input = "request = {email: \"duc@gmail\", các trường khác hợp lệ}",
            exception = "AppException: EMAIL_INVALID (\"Email không đúng định dạng\") - không báo thêm lỗi đuôi email")
    void UTC019_createStudent_emailMalformed_throwFormatErrorOnly() {
        assertError(validRequest().email("duc@gmail").build(), ErrorCode.EMAIL_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "createStudent", type = Type.NORMAL,
            precondition = "Chưa có mã SV và email trong DB; roleRepository.findById(\"STUDENT\") trả về role STUDENT",
            input = "request = {studentCode: \"2251172489\", firstName: \"Lê Trung\", lastName: \"Đức\", email: \"duc@gmail.com\", phone: \"0987654321\", batch: \"K64\", className: \"64KTPM1\", major: \"Kỹ thuật phần mềm\"}",
            returns = "code = 1000; lưu Account (status = true, role STUDENT) và Student (status = true, đúng ngành, gắn Account vừa tạo)",
            log = "Thêm sinh viên thành công")
    void UTC020_createStudent_newStudent_createAccountAndStudent() {
        givenNothingInDb();

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Thêm sinh viên thành công");
        Account account = capturedAccounts().get(0);
        assertThat(account.getStatus()).isTrue();
        assertThat(account.getRoles()).containsExactly(studentRole);
        Student student = capturedStudents().get(0);
        assertThat(student.getStatus()).isTrue();
        assertThat(student.getMajor()).isSameAs(major);
        assertThat(student.getAccount()).isSameAs(account);
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "createStudent", type = Type.NORMAL,
            precondition = "Chưa có mã SV và email trong DB",
            input = "request = {firstName: \"  Lê<zero-width>   Trung \", email: \" DUC@GMAIL.COM \", batch: \"k64\", major: \"7480103\", các trường khác hợp lệ}",
            returns = "Account lưu firstName = \"Lê Trung\", email = \"duc@gmail.com\"; Student lưu batch = \"K64\" (ngành tra theo mã)")
    void UTC021_createStudent_messyInput_normalizedBeforeSave() {
        givenNothingInDb();

        userService.createStudent(validRequest()
                .firstName("  Lê​   Trung ")
                .email(" DUC@GMAIL.COM ")
                .batch("k64")
                .major("7480103")
                .build());

        Account account = capturedAccounts().get(0);
        assertThat(account.getFirstName()).isEqualTo("Lê Trung");
        assertThat(account.getEmail()).isEqualTo("duc@gmail.com");
        assertThat(capturedStudents().get(0).getBatch()).isEqualTo("K64");
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Không có mã SV 2251172489 trong DB; accountRepository.findAllByEmailIn trả về tài khoản khác (id 99) có email duc@gmail.com",
            input = "request = {studentCode: \"2251172489\", email: \"duc@gmail.com\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Email trùng với tài khoản đã tồn tại trong hệ thống\"); không lưu Account")
    void UTC022_createStudent_emailBelongsToOtherAccount_throwDuplicated() {
        Account other = Account.builder().id(99L).email("duc@gmail.com").build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of());
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(other));

        assertDuplicated(validRequest().build(), "Email trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Mã SV 2251172489 đã có trong DB với email duc@gmail.com; không có email khac@gmail.com",
            input = "request = {studentCode: \"2251172489\", email: \"khac@gmail.com\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống\"); không lưu Account")
    void UTC023_createStudent_codeExistsWithOtherEmail_throwDuplicated() {
        when(studentRepository.findAllByStudentCodeIn(anyCollection()))
                .thenReturn(List.of(existingStudent(false, false)));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of());

        assertDuplicated(validRequest().email("khac@gmail.com").build(),
                "Mã sinh viên trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC084", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Mã SV 2251172489 đã có trong DB, thuộc tài khoản id 10 (duc@gmail.com); email lan@gmail.com thuộc tài khoản khác (id 99)",
            input = "request = {studentCode: \"2251172489\", email: \"lan@gmail.com\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống\"); không lưu Account")
    void UTC084_createStudent_codeAndEmailBelongToDifferentAccounts_throwDuplicated() {
        Account other = Account.builder().id(99L).email("lan@gmail.com").build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection()))
                .thenReturn(List.of(existingStudent(true, true)));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(other));

        assertDuplicated(validRequest().email("lan@gmail.com").build(),
                "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "createStudent", type = Type.ABNORMAL,
            precondition = "DB có sinh viên 2251172489 / duc@gmail.com, khóa K64, đang bị tắt",
            input = "request = {studentCode: \"2251172489\", email: \"duc@gmail.com\", batch: \"K65\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống\")")
    void UTC024_createStudent_batchMismatch_throwDuplicated() {
        givenExisting(existingStudent(false, false));

        assertDuplicated(validRequest().batch("K65").build(),
                "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống");
    }

    @Test
    @UnitTestCase(id = "UTC116", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Mã SV 2251172489 đã có trong DB với email duc@gmail.com; accountRepository.findAllByPhoneIn trả về tài khoản id 99 giữ SĐT 0987654321",
            input = "request = {studentCode: \"2251172489\", email: \"khac@gmail.com\", phone: \"0987654321\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Mã sinh viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\"); không lưu Account")
    void UTC116_createStudent_codeAndPhoneDuplicated_throwDuplicated() {
        Account phoneOwner = Account.builder().id(99L).phone("0987654321").build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection()))
                .thenReturn(List.of(existingStudent(false, false)));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(List.of(phoneOwner));

        assertDuplicated(validRequest().email("khac@gmail.com").build(),
                "Mã sinh viên, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC117", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Không có mã SV 2251172489 trong DB; tài khoản id 99 có email duc@gmail.com và SĐT 0987654321",
            input = "request = {studentCode: \"2251172489\", email: \"duc@gmail.com\", phone: \"0987654321\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\"); không lưu Account")
    void UTC117_createStudent_emailAndPhoneDuplicated_throwDuplicated() {
        Account other = Account.builder().id(99L).email("duc@gmail.com").phone("0987654321").build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of());
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(other));
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(List.of(other));

        assertDuplicated(validRequest().build(),
                "Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC118", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Mã SV 2251172489 thuộc tài khoản id 10 (duc@gmail.com); email lan@gmail.com thuộc tài khoản id 99; SĐT 0987654321 thuộc tài khoản id 99",
            input = "request = {studentCode: \"2251172489\", email: \"lan@gmail.com\", phone: \"0987654321\", các trường khác hợp lệ}",
            exception = "AppException: ACCOUNT_DUPLICATED (\"Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống\"); không lưu Account")
    void UTC118_createStudent_codeEmailAndPhoneDuplicated_throwDuplicated() {
        Account other = Account.builder().id(99L).email("lan@gmail.com").phone("0987654321").build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection()))
                .thenReturn(List.of(existingStudent(true, true)));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(other));
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(List.of(other));

        assertDuplicated(validRequest().email("lan@gmail.com").build(),
                "Mã sinh viên, Email, Số điện thoại trùng với tài khoản đã tồn tại trong hệ thống");
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489 đang hoạt động, lớp 63KTPM1, SĐT 0911111111",
            input = "request = {studentCode: \"2251172489\", email: \"duc@gmail.com\", className: \"63KTPM1\", phone: \"0911111111\", khớp hết DB}",
            returns = "code = 1101; không gọi accountRepository.saveAll và studentRepository.saveAll",
            log = "Sinh viên đã có trong hệ thống, thông tin không thay đổi")
    void UTC025_createStudent_activeAndSameData_warnNoChange() {
        givenExisting(existingStudent(true, true));

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1101, ErrorCode.STUDENT_NO_CHANGE.getMessage());
        verify(accountRepository, never()).saveAll(any());
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "createStudent", type = Type.BOUNDARY,
            precondition = "DB có sinh viên 2251172489 đang hoạt động, lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"63ktpm1\" (chỉ khác hoa/thường), các trường khác khớp DB}",
            returns = "code = 1101; không gọi studentRepository.saveAll",
            log = "Sinh viên đã có trong hệ thống, thông tin không thay đổi")
    void UTC026_createStudent_classDiffersOnlyInCase_warnNoChange() {
        givenExisting(existingStudent(true, true));

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().className("63ktpm1").build());

        assertResult(result, 1101, ErrorCode.STUDENT_NO_CHANGE.getMessage());
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489 đang hoạt động, lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"64KTPM1\", các trường khác khớp DB}",
            returns = "code = 1000; Student được lưu với lớp 64KTPM1, SĐT giữ nguyên 0911111111",
            log = "Đã cập nhật: Lớp")
    void UTC027_createStudent_activeAndClassChanged_updateClass() {
        Student student = existingStudent(true, true);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().className("64KTPM1").build());

        assertResult(result, 1000, "Đã cập nhật: Lớp");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        assertThat(student.getAccount().getPhone()).isEqualTo("0911111111");
        assertThat(capturedStudents()).containsExactly(student);
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489 đang hoạt động, lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"64KTPM1\", phone: \"0987654321\", các trường khác khớp DB}",
            returns = "code = 1000; lưu lớp 64KTPM1 và SĐT 0987654321",
            log = "Đã cập nhật: Lớp, Số điện thoại")
    void UTC028_createStudent_activeAndClassPhoneChanged_listBothFields() {
        Student student = existingStudent(true, true);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Đã cập nhật: Lớp, Số điện thoại");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        assertThat(student.getAccount().getPhone()).isEqualTo("0987654321");
        assertThat(capturedAccounts()).containsExactly(student.getAccount());
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489 đã thôi học (Student status = false) và tài khoản bị khóa (Account status = false), lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"63KTPM1\", phone: \"0911111111\", khớp hết DB}",
            returns = "code = 1000; Student chuyển status = true, Account vẫn bị khóa (status = false), lưu Student",
            log = "Đã kích hoạt lại sinh viên")
    void UTC029_createStudent_inactiveAndSameData_reactivate() {
        Student student = existingStudent(false, false);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1000, "Đã kích hoạt lại sinh viên");
        assertThat(student.getAccount().getStatus()).isFalse();
        assertThat(student.getStatus()).isTrue();
        assertThat(capturedStudents()).containsExactly(student);
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489 đã thôi học (Student status = false), Account đang hoạt động, lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"64KTPM1\", phone: \"0987654321\", các trường khác khớp DB}",
            returns = "code = 1000; Student status = true, Account vẫn status = true, lớp 64KTPM1, SĐT 0987654321",
            log = "Đã kích hoạt lại sinh viên và cập nhật: Lớp, Số điện thoại")
    void UTC030_createStudent_inactiveAndChanged_reactivateAndUpdate() {
        Student student = existingStudent(true, false);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Đã kích hoạt lại sinh viên và cập nhật: Lớp, Số điện thoại");
        assertThat(student.getAccount().getStatus()).isTrue();
        assertThat(student.getStatus()).isTrue();
        assertThat(student.getAccount().getPhone()).isEqualTo("0987654321");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        assertThat(capturedStudents()).containsExactly(student);
    }

    // ===== activateStudent =====

    @Test
    @UnitTestCase(id = "UTC031", method = "activateStudent", type = Type.NORMAL,
            precondition = "studentRepository.findByPublicId trả về sinh viên đã thôi học (Student status = false) và tài khoản bị khóa (Account status = false), lớp 63KTPM1, SĐT 0911111111",
            input = "publicId = <uuid sinh viên>",
            returns = "true; Student status = true, Account vẫn bị khóa, lớp/SĐT giữ nguyên; chỉ gọi studentRepository.save")
    void UTC031_activateStudent_inactive_activateAndReturnTrue() {
        Student student = existingStudent(false, false);
        when(studentRepository.findByPublicId(publicId)).thenReturn(Optional.of(student));

        boolean activated = userService.activateStudent(publicId.toString());

        assertThat(activated).isTrue();
        assertThat(student.getStatus()).isTrue();
        assertThat(student.getAccount().getStatus()).isFalse();
        assertThat(student.getClassName()).isEqualTo("63KTPM1");
        assertThat(student.getAccount().getPhone()).isEqualTo("0911111111");
        verify(accountRepository, never()).save(any());
        verify(studentRepository).save(student);
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "activateStudent", type = Type.NORMAL,
            precondition = "studentRepository.findByPublicId trả về sinh viên đang theo học (Student status = true) nhưng tài khoản bị khóa",
            input = "publicId = <uuid sinh viên>",
            returns = "false; Account vẫn status = false; không gọi accountRepository.save và studentRepository.save")
    void UTC032_activateStudent_onlyAccountLocked_returnFalseKeepLocked() {
        Student student = existingStudent(false, true);
        when(studentRepository.findByPublicId(publicId)).thenReturn(Optional.of(student));

        assertThat(userService.activateStudent(publicId.toString())).isFalse();
        assertThat(student.getAccount().getStatus()).isFalse();
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "activateStudent", type = Type.NORMAL,
            precondition = "studentRepository.findByPublicId trả về sinh viên đang hoạt động",
            input = "publicId = <uuid sinh viên>",
            returns = "false; không gọi accountRepository.save và studentRepository.save")
    void UTC033_activateStudent_alreadyActive_returnFalse() {
        when(studentRepository.findByPublicId(publicId)).thenReturn(Optional.of(existingStudent(true, true)));

        assertThat(userService.activateStudent(publicId.toString())).isFalse();
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "activateStudent", type = Type.ABNORMAL,
            precondition = "studentRepository.findByPublicId trả về Optional.empty()",
            input = "publicId = <uuid không có trong DB>",
            exception = "AppException: STUDENT_NOT_FOUND (\"Sinh viên không tồn tại\")")
    void UTC034_activateStudent_notFound_throwAppException() {
        when(studentRepository.findByPublicId(publicId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.activateStudent(publicId.toString()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "activateStudent", type = Type.ABNORMAL,
            input = "publicId = \"khong-phai-uuid\"",
            exception = "AppException: STUDENT_NOT_FOUND (\"Sinh viên không tồn tại\"); không gọi studentRepository")
    void UTC035_activateStudent_malformedPublicId_throwAppException() {
        assertThatThrownBy(() -> userService.activateStudent("khong-phai-uuid"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verifyNoInteractions(studentRepository);
    }

    // ===== importStudents =====

    @Test
    @UnitTestCase(id = "UTC036", method = "importStudents", type = Type.NORMAL,
            precondition = "DB chưa có mã SV và email nào trong file",
            input = "file students.xlsx: dòng 2 hợp lệ (2251172489); dòng 3, 4 trùng mã 2251172518; dòng 5 trống; dòng 6 email \"sai-email\"",
            returns = "totalRows = 4, successCount = 1, errorCount = 3; kết quả các dòng 2, 3, 4, 6; chỉ lưu 1 sinh viên",
            log = "Dòng 2: Thêm sinh viên thành công; dòng 3, 4: Mã sinh viên bị trùng với dòng khác trong file; dòng 6: Email không đúng định dạng")
    void UTC036_importStudents_mixedRows_savePartially() throws IOException {
        givenNothingInDb();
        MockMultipartFile file = buildStudentExcel(sheet -> {
            writeRow(sheet, 1, validRow("2251172489", "a@gmail.com", "0987654321"));
            writeRow(sheet, 2, validRow("2251172518", "b@gmail.com", "0987654322"));
            writeRow(sheet, 3, validRow("2251172518", "c@gmail.com", "0987654323"));
            writeRow(sheet, 4, "", " ", "", "", "", "", "", "");
            writeRow(sheet, 5, "1951060660", "Nguyễn", "Hạnh", "sai-email", "0987654324", "K64", "64KTPM1", "Kỹ thuật phần mềm");
        });

        StudentImportResponse response = userService.importStudents(file);

        assertThat(response.getTotalRows()).isEqualTo(4);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getErrorCount()).isEqualTo(3);
        List<StudentImportRowResult> results = response.getRowResults();
        assertThat(results).extracting(StudentImportRowResult::getRowNumber).containsExactly(2, 3, 4, 6);
        assertThat(results.get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(results.get(0).getMessage()).isEqualTo("Thêm sinh viên thành công");
        // Cả 2 dòng trùng mã SV đều bị gắn lỗi
        assertThat(results.get(1).getMessage()).isEqualTo(ErrorCode.STUDENT_CODE_DUPLICATED_IN_FILE.getMessage());
        assertThat(results.get(2).getMessage()).isEqualTo(ErrorCode.STUDENT_CODE_DUPLICATED_IN_FILE.getMessage());
        assertThat(results.get(3).getMessage()).isEqualTo(ErrorCode.EMAIL_INVALID.getMessage());
        assertThat(capturedStudents()).hasSize(1);
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "importStudents", type = Type.NORMAL,
            precondition = "DB có 2 sinh viên đang hoạt động: 2251172489 (lớp 63KTPM1) và 2251172518 (lớp 63KTPM2)",
            input = "file students.xlsx: dòng 2 khớp y hệt 2251172489; dòng 3 là 2251172518 đổi lớp sang 64KTPM1",
            returns = "Dòng 2 WARNING, dòng 3 SUCCESS; chỉ lưu sinh viên 2251172518 với lớp 64KTPM1",
            log = "Dòng 2: Sinh viên đã có trong hệ thống, thông tin không thay đổi; dòng 3: Đã cập nhật: Lớp")
    void UTC037_importStudents_activeSameAndChanged_behaveLikeManual() throws IOException {
        Student duc = existingStudent(true, true);
        Account anAccount = Account.builder()
                .id(11L).email("an@gmail.com").firstName("Nguyễn Văn").lastName("An")
                .phone("0922222222").status(true).build();
        Student an = Student.builder()
                .id(21L).studentCode("2251172518").batch("K64").className("63KTPM2")
                .status(true).major(major).account(anAccount).build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(duc, an));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(duc.getAccount(), anAccount));
        MockMultipartFile file = buildStudentExcel(sheet -> {
            writeRow(sheet, 1, "2251172489", "Lê Trung", "Đức", "duc@gmail.com", "0911111111", "K64", "63KTPM1", "Kỹ thuật phần mềm");
            writeRow(sheet, 2, "2251172518", "Nguyễn Văn", "An", "an@gmail.com", "0922222222", "K64", "64KTPM1", "Kỹ thuật phần mềm");
        });

        StudentImportResponse response = userService.importStudents(file);

        List<StudentImportRowResult> results = response.getRowResults();
        assertThat(results.get(0).getStatus()).isEqualTo(RowImportStatus.WARNING);
        assertThat(results.get(0).getMessage()).isEqualTo(ErrorCode.STUDENT_NO_CHANGE.getMessage());
        assertThat(results.get(1).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(results.get(1).getMessage()).isEqualTo("Đã cập nhật: Lớp");
        assertThat(capturedStudents()).containsExactly(an);
        assertThat(an.getClassName()).isEqualTo("64KTPM1");
        assertThat(duc.getClassName()).isEqualTo("63KTPM1");
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "importStudents", type = Type.BOUNDARY,
            input = "file students.xlsx: ô Mã SV kiểu số 2251172489; ô Email là công thức lỗi =1/0",
            returns = "studentCode = \"2251172489\" (không thành 2.251172489E9); dòng có status ERROR",
            log = "Email không đúng định dạng")
    void UTC038_importStudents_numericAndFormulaErrorCells_readAsText() throws IOException {
        MockMultipartFile file = buildStudentExcel(sheet -> {
            writeRow(sheet, 1, validRow("", "a@gmail.com"));
            sheet.getRow(1).getCell(0).setCellValue(2251172489d);
            Cell email = sheet.getRow(1).getCell(3);
            email.setCellFormula("1/0");
            sheet.getWorkbook().getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(email);
        });

        StudentImportRowResult result = userService.importStudents(file).getRowResults().get(0);

        assertThat(result.getStudentCode()).isEqualTo("2251172489");
        assertThat(result.getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(result.getMessage()).isEqualTo(ErrorCode.EMAIL_INVALID.getMessage());
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "importStudents", type = Type.ABNORMAL,
            input = "file students.xlsx: cột C tiêu đề \"Tên gọi\" thay vì \"Tên\"",
            exception = "AppException: FILE_HEADER_INVALID (\"Dòng tiêu đề không đúng với file mẫu\")")
    void UTC039_importStudents_wrongHeader_throwAppException() throws IOException {
        MockMultipartFile file = buildStudentExcel(sheet -> {
            sheet.getRow(0).getCell(2).setCellValue("Tên gọi");
            writeRow(sheet, 1, validRow("2251172489", "a@gmail.com"));
        });

        assertThatThrownBy(() -> userService.importStudents(file))

                .isInstanceOf(AppException.class)

                .extracting("errorCode")

                .isEqualTo(ErrorCode.FILE_HEADER_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "importStudents", type = Type.ABNORMAL,
            input = "file students.xlsx: 2 dòng dữ liệu, cột Lớp của dòng 2-3 bị gộp ô",
            exception = "AppException: FILE_MERGED_CELLS (\"File import không được chứa ô bị gộp\")")
    void UTC040_importStudents_mergedCells_throwAppException() throws IOException {
        MockMultipartFile file = buildStudentExcel(sheet -> {
            writeRow(sheet, 1, validRow("2251172489", "a@gmail.com"));
            writeRow(sheet, 2, validRow("2251172518", "b@gmail.com"));
            sheet.addMergedRegion(new CellRangeAddress(1, 2, 6, 6));
        });

        assertThatThrownBy(() -> userService.importStudents(file))

                .isInstanceOf(AppException.class)

                .extracting("errorCode")

                .isEqualTo(ErrorCode.FILE_MERGED_CELLS);
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "importStudents", type = Type.ABNORMAL,
            input = "file students.xlsx chỉ có dòng tiêu đề",
            exception = "AppException: FILE_NO_DATA (\"File import không có dòng dữ liệu nào\")")
    void UTC041_importStudents_headerOnly_throwAppException() throws IOException {
        MockMultipartFile file = buildStudentExcel(sheet -> { });

        assertThatThrownBy(() -> userService.importStudents(file))

                .isInstanceOf(AppException.class)

                .extracting("errorCode")

                .isEqualTo(ErrorCode.FILE_NO_DATA);
    }

    @Test
    @UnitTestCase(id = "UTC042", method = "importStudents", type = Type.ABNORMAL,
            input = "file students.xlsx có nội dung text \"không phải excel\"",
            exception = "AppException: FILE_INVALID_FORMAT (\"File import phải có định dạng .xlsx\")")
    void UTC042_importStudents_fakeXlsx_throwAppException() {
        MockMultipartFile file = new MockMultipartFile("file", "students.xlsx", "text/plain",
                "không phải excel".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> userService.importStudents(file))

                .isInstanceOf(AppException.class)

                .extracting("errorCode")

                .isEqualTo(ErrorCode.FILE_INVALID_FORMAT);
    }

    // ===================== Phạm vi ngành (Trưởng ngành) =====================

    // Ngành ngoài phạm vi của Trưởng ngành Kỹ thuật phần mềm (id 1)
    private Major otherMajor() {
        return Major.builder().id(2L).code("7480104").name("Hệ thống thông tin").build();
    }

    // Người gọi là Trưởng ngành phụ trách các ngành có id truyền vào (không truyền id = đã bị gỡ khỏi ngành)
    private void givenHeadOfMajor(Long... majorIds) {
        when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(majorIds)));
    }

    // ===== Phạm vi ngành: createStudent / importStudents =====

    @Test
    @UnitTestCase(id = "UTC121", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Người gọi là Trưởng ngành Kỹ thuật phần mềm; danh mục có 2 ngành (Kỹ thuật phần mềm, Hệ thống thông tin)",
            input = "request = {major: \"Hệ thống thông tin\", các trường khác hợp lệ}",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\"); không đối chiếu DB, không lưu")
    void UTC121_createStudent_majorOutOfScope_throwAppException() {
        givenHeadOfMajor(1L);
        when(majorService.getAllMajorEntities()).thenReturn(List.of(major, otherMajor()));

        assertError(validRequest().major("Hệ thống thông tin").build(), ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(studentRepository, never()).findAllByStudentCodeIn(anyCollection());
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC122", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Người gọi là Trưởng ngành nhưng đã bị gỡ khỏi ngành (phạm vi rỗng)",
            input = "request = {các trường hợp lệ}",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\"); không đọc danh mục ngành")
    void UTC122_createStudent_emptyScope_throwAppException() {
        givenHeadOfMajor();

        assertError(validRequest().build(), ErrorCode.MAJOR_NOT_IN_SCOPE);
        verify(majorService, never()).getAllMajorEntities();
    }

    @Test
    @UnitTestCase(id = "UTC123", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Người gọi là Trưởng ngành Kỹ thuật phần mềm",
            input = "request = {major: \"Ngành không tồn tại\", các trường khác hợp lệ}",
            exception = "AppException: MAJOR_INVALID (\"Ngành học không tồn tại trong hệ thống\"); ngành sai danh mục báo trước, không báo phạm vi")
    void UTC123_createStudent_unknownMajorForHead_throwMajorInvalid() {
        givenHeadOfMajor(1L);

        assertError(validRequest().major("Ngành không tồn tại").build(), ErrorCode.MAJOR_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC124", method = "importStudents", type = Type.NORMAL,
            precondition = "Người gọi là Trưởng ngành Kỹ thuật phần mềm; danh mục có 2 ngành; DB chưa có mã SV, email nào trong file",
            input = "file students.xlsx: dòng 2 hợp lệ ngành Kỹ thuật phần mềm (2251172489); dòng 3 hợp lệ nhưng ngành Hệ thống thông tin (2251172518)",
            returns = "totalRows = 2, successCount = 1, errorCount = 1; chỉ lưu sinh viên 2251172489",
            log = "Dòng 2: Thêm sinh viên thành công; dòng 3: Bạn không có quyền thao tác trên ngành này")
    void UTC124_importStudents_rowOutOfScope_rejectOnlyThatRow() throws IOException {
        givenHeadOfMajor(1L);
        when(majorService.getAllMajorEntities()).thenReturn(List.of(major, otherMajor()));
        givenNothingInDb();
        MockMultipartFile file = buildStudentExcel(sheet -> {
            writeRow(sheet, 1, validRow("2251172489", "a@gmail.com", "0987654321"));
            writeRow(sheet, 2, "2251172518", "Nguyễn", "Hạnh", "b@gmail.com", "0987654322", "K64", "64HTTT1", "Hệ thống thông tin");
        });

        StudentImportResponse response = userService.importStudents(file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getErrorCount()).isEqualTo(1);
        List<StudentImportRowResult> results = response.getRowResults();
        assertThat(results.get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(results.get(1).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(results.get(1).getMessage()).isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE.getMessage());
        assertThat(capturedStudents()).extracting(Student::getStudentCode).containsExactly("2251172489");
    }

    // ===== Phạm vi ngành: danh sách / chi tiết =====

    @Test
    @UnitTestCase(id = "UTC130", method = "getAllStudents", type = Type.NORMAL,
            precondition = "Người gọi là Trưởng ngành Kỹ thuật phần mềm (id 1); studentRepository.findAllStudents trả về trang rỗng",
            input = "keyword = null; batch = null; majorId = null; status = ACTIVE; pageable = page 0, size 10",
            returns = "Gọi studentRepository.findAllStudents(..., allMajors = false, majorIds = [1], pageable) - chỉ lấy sinh viên ngành mình")
    void UTC130_getAllStudents_headOfMajor_filterByOwnMajor() {
        givenHeadOfMajor(1L);
        when(studentRepository.findAllStudents(any(), any(), any(), any(), anyBoolean(), any(), any())).thenReturn(Page.empty());

        userService.getAllStudents(null, null, null, AccountStatusFilter.ACTIVE, PageRequest.of(0, 10));

        verify(studentRepository).findAllStudents(isNull(), isNull(), isNull(), eq(true), eq(false), eq(Set.of(1L)), any());
    }

    @Test
    @UnitTestCase(id = "UTC132", method = "getStudentDetail", type = Type.ABNORMAL,
            precondition = "Người gọi là Trưởng ngành Kỹ thuật phần mềm; studentRepository.findStudentDetail(publicId, false, [1]) trả về Optional.empty() (sinh viên thuộc ngành khác)",
            input = "publicId = <uuid sinh viên ngành Hệ thống thông tin>",
            exception = "AppException: STUDENT_NOT_FOUND (\"Sinh viên không tồn tại\"); không lộ dữ liệu ngành khác")
    void UTC132_getStudentDetail_otherMajor_throwNotFound() {
        givenHeadOfMajor(1L);
        when(studentRepository.findStudentDetail(eq(publicId), eq(false), eq(Set.of(1L)))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getStudentDetail(publicId.toString()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
    }

    // ===== Phạm vi ngành: activateStudent (chặn IDOR) =====

    @Test
    @UnitTestCase(id = "UTC134", method = "activateStudent", type = Type.ABNORMAL,
            precondition = "studentRepository.findByPublicId trả về sinh viên đã tắt thuộc ngành Hệ thống thông tin; majorScopeResolver.requireAllows(ngành đó) ném MAJOR_NOT_IN_SCOPE",
            input = "publicId = <uuid sinh viên ngành khác>",
            exception = "AppException: MAJOR_NOT_IN_SCOPE (\"Bạn không có quyền thao tác trên ngành này\"); sinh viên vẫn tắt, không lưu")
    void UTC134_activateStudent_otherMajor_throwAppException() {
        Major otherMajor = otherMajor();
        Student student = existingStudent(false, false);
        student.setMajor(otherMajor);
        when(studentRepository.findByPublicId(publicId)).thenReturn(Optional.of(student));
        doThrow(new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE)).when(majorScopeResolver).requireAllows(otherMajor);

        assertThatThrownBy(() -> userService.activateStudent(publicId.toString()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE);
        assertThat(student.getStatus()).isFalse();
        verify(studentRepository, never()).save(any());
    }
}

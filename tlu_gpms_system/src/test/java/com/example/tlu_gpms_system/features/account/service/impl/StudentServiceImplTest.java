package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.StudentAccountUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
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
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisStage;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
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
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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
class StudentServiceImplTest {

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

    @Mock
    private SemesterService semesterService;

    @Mock
    private ThesisTopicService thesisTopicService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private StudentServiceImpl userService;

    private final UUID majorId = UUID.randomUUID();
    private final UUID publicId = UUID.randomUUID();
    private final UUID semesterId = UUID.randomUUID();

    private Major major;
    private Role studentRole;
    private Semester semester;

    @BeforeEach
    void setUp() {
        major = Major.builder().id(1L).code("7480103").name("Kỹ thuật phần mềm").build();
        studentRole = new Role();
        studentRole.setName("STUDENT");
        // Học kỳ hiện tại (BE tự xác định): đang diễn ra
        semester = Semester.builder().id(5L).publicId(semesterId).name("HK1 2026-2027")
                .startDate(LocalDate.now().minusDays(30)).endDate(LocalDate.now().plusDays(60)).build();
        lenient().when(majorService.getAllMajorEntities()).thenReturn(List.of(major));
        lenient().when(roleRepository.findById("STUDENT")).thenReturn(Optional.of(studentRole));
        lenient().when(semesterService.getSemesterEntity(semesterId)).thenReturn(semester);
        lenient().when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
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
    private Pageable capturedPageable(String keyword, String batch, UUID major, Pageable pageable) {
        when(studentRepository.findAllStudents(any(), any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());
        userService.getAllStudents(semesterId, keyword, batch, major, null, pageable);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(any(), any(), any(), any(), any(), any(), captor.capture());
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

    private Student existingStudent(boolean accountActive) {
        Account account = Account.builder()
                .id(10L).email("duc@gmail.com").firstName("Lê Trung").lastName("Đức")
                .phone("0911111111").status(accountActive).build();
        return Student.builder()
                .id(20L).studentCode("2251172489").batch("K64").className("63KTPM1")
                .major(major).account(account).build();
    }

    // Khớp y hệt existingStudent (lớp 63KTPM1, SĐT 0911111111)
    private StudentCreationRequest.StudentCreationRequestBuilder sameAsExistingRequest() {
        return validRequest().className("63KTPM1").phone("0911111111");
    }

    private void assertResult(StudentCreationResult result, int code, String message) {
        assertThat(result.getCode()).isEqualTo(code);
        assertThat(result.getMessage()).isEqualTo(message);
    }

    // Sinh viên đã có và đang làm đồ án trong học kỳ được chọn (case TH4 giữ nguyên đề tài)
    private void givenExisting(Student student) {
        givenExisting(student, topic(student, semester, TopicStatus.IN_PROGRESS));
    }

    // Sinh viên đã có, kèm danh sách đề tài các kỳ (rỗng = chưa từng làm đồ án)
    private void givenExisting(Student student, ThesisTopic... topics) {
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(student));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(student.getAccount()));
        lenient().when(thesisTopicService.getTopicsByStudentIds(anyCollection()))
                .thenReturn(Map.of(student.getId(), List.of(topics)));
    }

    private ThesisTopic topic(Student student, Semester topicSemester, TopicStatus status) {
        return ThesisTopic.builder().id(100L).student(student).semester(topicSemester)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED).status(status).build();
    }

    private Semester otherSemester() {
        return Semester.builder().id(6L).name("HK2 2025-2026")
                .startDate(LocalDate.now().minusDays(200)).endDate(LocalDate.now().minusDays(100)).build();
    }

    @SuppressWarnings("unchecked")
    private List<ThesisTopic> capturedTopics() {
        ArgumentCaptor<Collection<ThesisTopic>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(thesisTopicService).saveAll(captor.capture());
        return List.copyOf(captor.getValue());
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
            precondition = "studentRepository.findAllStudents(\"Lê Trung Đức\", \"K63\", majorId, pageable) trả về 1 sinh viên",
            input = "keyword = \"  Lê   Trung Đức \"; batch = \" k63 \"; majorId = <uuid ngành>; pageable = page 0, size 15",
            returns = "Page có 1 sinh viên tên \"Lê Trung Đức\" (keyword được trim + gộp khoảng trắng, khóa viết hoa)")
    void UTC001_getAllStudents_messyFilters_normalizedBeforeQuery() {
        StudentResponse student = StudentResponse.builder()
                .studentCode("2251172489").name("Lê Trung Đức").majorName("Kỹ thuật phần mềm")
                .className("63KTPM1").accountStatus(true).build();
        when(studentRepository.findAllStudents(eq(semesterId), eq("Lê Trung Đức"), eq("K63"), eq(majorId), isNull(), isNull(), any())).thenReturn(new PageImpl<>(List.of(student)));

        Page<StudentResponse> result = userService.getAllStudents(semesterId, "  Lê   Trung Đức ", " k63 ", majorId, null,
                PageRequest.of(0, 15));

        assertThat(result.getContent()).singleElement()
                .satisfies(s -> assertThat(s.getName()).isEqualTo("Lê Trung Đức"));
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "keyword = \"   \"; batch = \"\"; majorId = null; pageable = page 0, size 15",
            returns = "Gọi studentRepository.findAllStudents(null, null, null, pageable) - chuỗi rỗng/toàn khoảng trắng không lọc")
    void UTC002_getAllStudents_blankFilters_passNullToRepository() {
        capturedPageable("   ", "", null, PageRequest.of(0, 15));

        verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(), isNull(), isNull(), any());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "pageable = page 2, size 15, không có sort",
            returns = "Pageable truyền xuống: page 2, size 15, sort t.id DESC")
    void UTC004_getAllStudents_noSort_defaultNewestFirst() {
        Pageable result = capturedPageable(null, null, null, PageRequest.of(2, 15));

        assertThat(result.getPageNumber()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(15);
        assertThat(result.getSort()).containsExactly(Sort.Order.desc("t.id"));
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "pageable = page 0, size 15, sort = name ASC",
            returns = "Sort truyền xuống: a.lastName ASC, a.firstName ASC, t.id DESC")
    void UTC005_getAllStudents_sortByName_sortLastNameThenFirstName() {
        Pageable result = capturedPageable(null, null, null,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(result.getSort()).containsExactly(
                Sort.Order.asc("a.lastName"), Sort.Order.asc("a.firstName"), Sort.Order.desc("t.id"));
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "pageable = page 0, size 15, sort = className DESC, studentCode ASC",
            returns = "Sort truyền xuống: s.className DESC, s.studentCode ASC, t.id DESC")
    void UTC006_getAllStudents_multipleSortFields_mappedInOrder() {
        Pageable result = capturedPageable(null, null, null,
                PageRequest.of(0, 15, Sort.by(Sort.Order.desc("className"), Sort.Order.asc("studentCode"))));

        assertThat(result.getSort()).containsExactly(
                Sort.Order.desc("s.className"), Sort.Order.asc("s.studentCode"), Sort.Order.desc("t.id"));
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "pageable = page 0, size 15, sort = majorName DESC",
            returns = "Sort truyền xuống: m.name DESC, t.id DESC")
    void UTC007_getAllStudents_sortByMajorName_mappedToMajorTable() {
        Pageable result = capturedPageable(null, null, null,
                PageRequest.of(0, 15, Sort.by(Sort.Order.desc("majorName"))));

        assertThat(result.getSort()).containsExactly(Sort.Order.desc("m.name"), Sort.Order.desc("t.id"));
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "getAllStudents", type = Type.ABNORMAL,
            input = "sort lần lượt = id, password, a.status, status, email",
            exception = "AppException: INVALID_SORT_FIELD (\"Trường sắp xếp không hợp lệ\"); không gọi studentRepository")
    void UTC008_getAllStudents_sortFieldNotWhitelisted_throwAppException() {
        for (String field : List.of("id", "password", "a.status", "status", "email")) {
            assertThatThrownBy(() -> userService.getAllStudents(semesterId, null, null, null, null,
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
                .className("63KTPM1").batch("K63").accountStatus(true).build();
        when(studentRepository.findStudentDetail(eq(publicId))).thenReturn(Optional.of(detail));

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
        when(studentRepository.findStudentDetail(eq(publicId))).thenReturn(Optional.empty());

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
            returns = "code = 1000; lưu Account (status = true, role STUDENT) và Student (đúng ngành, gắn Account vừa tạo)",
            log = "Thêm sinh viên thành công")
    void UTC020_createStudent_newStudent_createAccountAndStudent() {
        givenNothingInDb();

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Thêm sinh viên thành công");
        Account account = capturedAccounts().get(0);
        assertThat(account.getStatus()).isTrue();
        assertThat(account.getRoles()).containsExactly(studentRole);
        Student student = capturedStudents().get(0);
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
                .thenReturn(List.of(existingStudent(false)));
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
                .thenReturn(List.of(existingStudent(true)));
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
        givenExisting(existingStudent(false));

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
                .thenReturn(List.of(existingStudent(false)));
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
                .thenReturn(List.of(existingStudent(true)));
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
        givenExisting(existingStudent(true));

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
        givenExisting(existingStudent(true));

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
        Student student = existingStudent(true);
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
        Student student = existingStudent(true);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Đã cập nhật: Lớp, Số điện thoại");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        assertThat(student.getAccount().getPhone()).isEqualTo("0987654321");
        assertThat(capturedAccounts()).containsExactly(student.getAccount());
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489, tài khoản bị khóa (Account status = false), lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"63KTPM1\", phone: \"0911111111\", khớp hết DB}",
            returns = "code = 1101; Account vẫn bị khóa; không gọi accountRepository.saveAll và studentRepository.saveAll",
            log = "Sinh viên đã có trong hệ thống, thông tin không thay đổi")
    void UTC029_createStudent_lockedAccountAndSameData_warnNoChange() {
        Student student = existingStudent(false);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1101, ErrorCode.STUDENT_NO_CHANGE.getMessage());
        assertThat(student.getAccount().getStatus()).isFalse();
        verify(accountRepository, never()).saveAll(any());
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489, tài khoản bị khóa (Account status = false), lớp 63KTPM1, SĐT 0911111111",
            input = "request = {className: \"64KTPM1\", phone: \"0987654321\", các trường khác khớp DB}",
            returns = "code = 1000; lớp 64KTPM1, SĐT 0987654321; Account vẫn bị khóa (không tự mở đăng nhập)",
            log = "Đã cập nhật: Lớp, Số điện thoại")
    void UTC030_createStudent_lockedAccountAndChanged_updateKeepLocked() {
        Student student = existingStudent(false);
        givenExisting(student);

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Đã cập nhật: Lớp, Số điện thoại");
        assertThat(student.getAccount().getStatus()).isFalse();
        assertThat(student.getAccount().getPhone()).isEqualTo("0987654321");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        assertThat(capturedStudents()).containsExactly(student);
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
        Student duc = existingStudent(true);
        Account anAccount = Account.builder()
                .id(11L).email("an@gmail.com").firstName("Nguyễn Văn").lastName("An")
                .phone("0922222222").status(true).build();
        Student an = Student.builder()
                .id(21L).studentCode("2251172518").batch("K64").className("63KTPM2")
                .major(major).account(anAccount).build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(duc, an));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(duc.getAccount(), anAccount));
        // Cả 2 đang làm đồ án trong học kỳ được chọn
        when(thesisTopicService.getTopicsByStudentIds(anyCollection())).thenReturn(Map.of(
                duc.getId(), List.of(topic(duc, semester, TopicStatus.IN_PROGRESS)),
                an.getId(), List.of(topic(an, semester, TopicStatus.IN_PROGRESS))));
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
            input = "keyword = null; batch = null; majorId = null; pageable = page 0, size 10",
            returns = "Gọi studentRepository.findAllStudents(semesterId, null..., pageable) không kèm phạm vi ngành - xem được sinh viên mọi ngành")
    void UTC130_getAllStudents_headOfMajor_viewAllMajors() {
        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(studentRepository.findAllStudents(any(), any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());

        userService.getAllStudents(semesterId, null, null, null, null, PageRequest.of(0, 10));

        verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(), isNull(), isNull(), any());
    }

    @Test
    @UnitTestCase(id = "UTC132", method = "getStudentDetail", type = Type.NORMAL,
            precondition = "Người gọi là Trưởng ngành Kỹ thuật phần mềm (id 1); studentRepository.findStudentDetail(publicId) trả về sinh viên ngành Hệ thống thông tin",
            input = "publicId = <uuid sinh viên ngành Hệ thống thông tin>",
            returns = "StudentDetailResponse của sinh viên ngành khác (majorName = \"Hệ thống thông tin\"); repository không kèm phạm vi ngành")
    void UTC132_getStudentDetail_otherMajor_returnDetail() {
        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        StudentDetailResponse detail = StudentDetailResponse.builder()
                .publicId(publicId).studentCode("2251170001").name("Phạm Minh Đức")
                .majorName("Hệ thống thông tin").className("64HTTT1").batch("K64").accountStatus(true).build();
        when(studentRepository.findStudentDetail(eq(publicId))).thenReturn(Optional.of(detail));

        StudentDetailResponse result = userService.getStudentDetail(publicId.toString());

        assertThat(result.getMajorName()).isEqualTo("Hệ thống thông tin");
        assertThat(result.getStudentCode()).isEqualTo("2251170001");
    }

    // ===== Học kỳ / thesis_topic =====

    @Test
    @UnitTestCase(id = "UTC200", method = "getAllStudents", type = Type.NORMAL,
            precondition = "semesterService.findCurrentSemesterEntity() trả về học kỳ hiện tại; studentRepository.findAllStudents trả về trang rỗng",
            input = "semesterId = null; các bộ lọc khác null; pageable = page 0, size 15",
            returns = "Gọi studentRepository.findAllStudents với semesterId = publicId học kỳ hiện tại")
    void UTC200_getAllStudents_noSemester_useCurrentSemester() {
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));
        when(studentRepository.findAllStudents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Page.empty());

        userService.getAllStudents(null, null, null, null, null, PageRequest.of(0, 15));

        verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(), isNull(), isNull(), any());
    }

    @Test
    @UnitTestCase(id = "UTC201", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "Chưa có học kỳ hiện tại (semesterService.findCurrentSemesterEntity() trả về Optional.empty())",
            input = "semesterId = null; pageable = page 0, size 15",
            returns = "Trang rỗng; không gọi studentRepository")
    void UTC201_getAllStudents_noCurrentSemester_returnEmptyPage() {
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.empty());

        Page<StudentResponse> result = userService.getAllStudents(null, null, null, null, null, PageRequest.of(0, 15));

        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(studentRepository);
    }

    @Test
    @UnitTestCase(id = "UTC202", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "semesterId = <uuid học kỳ>; status = \" stage_2_topic_confirmed \"",
            returns = "Gọi studentRepository.findAllStudents với stage = STAGE_2_TOPIC_CONFIRMED, topicStatus = null")
    void UTC202_getAllStudents_stageStatus_filterByStage() {
        when(studentRepository.findAllStudents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Page.empty());

        userService.getAllStudents(semesterId, null, null, null, " stage_2_topic_confirmed ", PageRequest.of(0, 15));

        verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(),
                eq(ThesisStage.STAGE_2_TOPIC_CONFIRMED), isNull(), any());
    }

    @Test
    @UnitTestCase(id = "UTC203", method = "getAllStudents", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudents trả về trang rỗng",
            input = "semesterId = <uuid học kỳ>; status = \"DISQUALIFIED\"",
            returns = "Gọi studentRepository.findAllStudents với stage = null, topicStatus = DISQUALIFIED")
    void UTC203_getAllStudents_disqualifiedStatus_filterByTopicStatus() {
        when(studentRepository.findAllStudents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Page.empty());

        userService.getAllStudents(semesterId, null, null, null, "DISQUALIFIED", PageRequest.of(0, 15));

        verify(studentRepository).findAllStudents(eq(semesterId), isNull(), isNull(), isNull(),
                isNull(), eq(TopicStatus.DISQUALIFIED), any());
    }

    @Test
    @UnitTestCase(id = "UTC204", method = "getAllStudents", type = Type.ABNORMAL,
            input = "status lần lượt = IN_PROGRESS, COMPLETED, abc",
            exception = "AppException: STUDENT_STATUS_FILTER_INVALID; không gọi studentRepository")
    void UTC204_getAllStudents_invalidStatus_throwAppException() {
        for (String status : List.of("IN_PROGRESS", "COMPLETED", "abc")) {
            assertThatThrownBy(() -> userService.getAllStudents(semesterId, null, null, null, status,
                    PageRequest.of(0, 15)))
                    .isInstanceOf(AppException.class)
                    .extracting("errorCode")
                    .isEqualTo(ErrorCode.STUDENT_STATUS_FILTER_INVALID);
        }
        verifyNoInteractions(studentRepository);
    }

    @Test
    @UnitTestCase(id = "UTC205", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Hiện không có học kỳ nào đang diễn ra",
            input = "request hợp lệ",
            exception = "AppException: CURRENT_SEMESTER_NOT_FOUND; không lưu gì")
    void UTC205_createStudent_noCurrentSemester_throwAppException() {
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.empty());

        assertError(validRequest().build(), ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        verify(studentRepository, never()).saveAll(any());
        verifyNoInteractions(thesisTopicService);
    }

    @Test
    @UnitTestCase(id = "UTC206", method = "createStudent", type = Type.ABNORMAL,
            precondition = "Học kỳ hiện tại (trạng thái ONGOING trong DB) thực tế đã qua endDate",
            input = "request hợp lệ",
            exception = "AppException: SEMESTER_ALREADY_COMPLETED; không lưu gì")
    void UTC206_createStudent_completedSemester_throwAppException() {
        semester.setStartDate(LocalDate.now().minusDays(200));
        semester.setEndDate(LocalDate.now().minusDays(1));

        assertError(validRequest().build(), ErrorCode.SEMESTER_ALREADY_COMPLETED);
        verify(studentRepository, never()).saveAll(any());
        verifyNoInteractions(thesisTopicService);
    }

    @Test
    @UnitTestCase(id = "UTC207", method = "createStudent", type = Type.NORMAL,
            precondition = "DB chưa có mã SV, email, SĐT trong request",
            input = "request hợp lệ (2251172489) (học kỳ hiện tại đang diễn ra)",
            returns = "code = 1000; lưu 1 đề tài cho sinh viên mới trong học kỳ, IN_PROGRESS, Giai đoạn 1",
            log = "Thêm sinh viên thành công")
    void UTC207_createStudent_newStudent_createTopicInSemester() {
        givenNothingInDb();

        StudentCreationResult result = userService.createStudent(validRequest().build());

        assertResult(result, 1000, "Thêm sinh viên thành công");
        assertThat(capturedTopics()).singleElement().satisfies(topic -> {
            assertThat(topic.getSemester()).isSameAs(semester);
            assertThat(topic.getStudent().getStudentCode()).isEqualTo("2251172489");
            assertThat(topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
            assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        });
    }

    @Test
    @UnitTestCase(id = "UTC208", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489 (lớp 63KTPM1, SĐT 0911111111), chưa có đề tài ở kỳ nào",
            input = "request khớp y hệt DB (học kỳ hiện tại)",
            returns = "code = 1000; thêm 1 đề tài mới trong học kỳ; không cập nhật hồ sơ",
            log = "Đã thêm sinh viên vào học kỳ")
    void UTC208_createStudent_existingWithoutTopic_addToSemester() {
        Student student = existingStudent(true);
        givenExisting(student, new ThesisTopic[0]);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1000, "Đã thêm sinh viên vào học kỳ");
        assertThat(capturedTopics()).singleElement()
                .satisfies(topic -> assertThat(topic.getStudent()).isSameAs(student));
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC209", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489; đề tài trong cùng học kỳ bị DISQUALIFIED (có lý do), Giai đoạn 2",
            input = "request khớp y hệt DB (học kỳ hiện tại)",
            returns = "code = 1000; đề tài cũ chuyển IN_PROGRESS, xóa lý do, giữ Giai đoạn 2",
            log = "Đã khôi phục đồ án của sinh viên trong học kỳ")
    void UTC209_createStudent_disqualifiedSameSemester_restoreTopic() {
        Student student = existingStudent(true);
        ThesisTopic stopped = topic(student, semester, TopicStatus.DISQUALIFIED);
        stopped.setDisqualificationReason("Không đạt đề cương");
        givenExisting(student, stopped);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1000, "Đã khôi phục đồ án của sinh viên trong học kỳ");
        assertThat(stopped.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(stopped.getDisqualificationReason()).isNull();
        assertThat(stopped.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(capturedTopics()).containsExactly(stopped);
    }

    @Test
    @UnitTestCase(id = "UTC210", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489; đề tài trong cùng học kỳ đã COMPLETED",
            input = "request đổi lớp sang 64KTPM1 (học kỳ hiện tại)",
            returns = "code = 1102 (cảnh báo); không cập nhật hồ sơ, không lưu đề tài",
            log = "Sinh viên đã hoàn thành đồ án trong học kỳ này")
    void UTC210_createStudent_completedSameSemester_warn() {
        Student student = existingStudent(true);
        givenExisting(student, topic(student, semester, TopicStatus.COMPLETED));

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().className("64KTPM1").build());

        assertResult(result, 1102, ErrorCode.STUDENT_THESIS_COMPLETED_IN_SEMESTER.getMessage());
        assertThat(student.getClassName()).isEqualTo("63KTPM1");
        verify(studentRepository, never()).saveAll(any());
        assertThat(capturedTopics()).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC211", method = "createStudent", type = Type.ABNORMAL,
            precondition = "DB có sinh viên 2251172489; đã COMPLETED đồ án ở học kỳ trước",
            input = "request khớp y hệt DB (học kỳ hiện tại, khác kỳ của đề tài cũ)",
            exception = "AppException: STUDENT_THESIS_ALREADY_COMPLETED")
    void UTC211_createStudent_completedOtherSemester_throwAppException() {
        Student student = existingStudent(true);
        givenExisting(student, topic(student, otherSemester(), TopicStatus.COMPLETED));

        assertError(sameAsExistingRequest().build(), ErrorCode.STUDENT_THESIS_ALREADY_COMPLETED);
    }

    @Test
    @UnitTestCase(id = "UTC212", method = "createStudent", type = Type.ABNORMAL,
            precondition = "DB có sinh viên 2251172489; đang IN_PROGRESS đồ án ở học kỳ khác",
            input = "request khớp y hệt DB (học kỳ hiện tại, khác kỳ của đề tài cũ)",
            exception = "AppException: STUDENT_THESIS_IN_OTHER_SEMESTER")
    void UTC212_createStudent_inProgressOtherSemester_throwAppException() {
        Student student = existingStudent(true);
        givenExisting(student, topic(student, otherSemester(), TopicStatus.IN_PROGRESS));

        assertError(sameAsExistingRequest().build(), ErrorCode.STUDENT_THESIS_IN_OTHER_SEMESTER);
    }

    @Test
    @UnitTestCase(id = "UTC213", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489; đề tài ở học kỳ trước bị DISQUALIFIED",
            input = "request khớp y hệt DB (học kỳ hiện tại, khác kỳ của đề tài cũ)",
            returns = "code = 1000; thêm đề tài MỚI ở học kỳ mới (Giai đoạn 1); đề tài cũ giữ nguyên DISQUALIFIED",
            log = "Đã thêm sinh viên vào học kỳ")
    void UTC213_createStudent_disqualifiedOtherSemester_createNewTopic() {
        Student student = existingStudent(true);
        ThesisTopic old = topic(student, otherSemester(), TopicStatus.DISQUALIFIED);
        givenExisting(student, old);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1000, "Đã thêm sinh viên vào học kỳ");
        assertThat(old.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(capturedTopics()).singleElement().satisfies(topic -> {
            assertThat(topic).isNotSameAs(old);
            assertThat(topic.getSemester()).isSameAs(semester);
            assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        });
    }

    @Test
    @UnitTestCase(id = "UTC235", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489, tài khoản bị khóa (Account status = false) do bị gỡ khỏi kỳ; đề tài ở học kỳ trước bị DISQUALIFIED",
            input = "request khớp y hệt DB (học kỳ hiện tại)",
            returns = "code = 1000; thêm đề tài mới trong học kỳ; Account mở khóa (status = true) và được lưu",
            log = "Đã thêm sinh viên vào học kỳ")
    void UTC235_createStudent_lockedAddToSemester_unlockAccount() {
        Student student = existingStudent(false);
        givenExisting(student, topic(student, otherSemester(), TopicStatus.DISQUALIFIED));

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1000, "Đã thêm sinh viên vào học kỳ");
        assertThat(student.getAccount().getStatus()).isTrue();
        assertThat(capturedAccounts()).containsExactly(student.getAccount());
        assertThat(capturedTopics()).singleElement()
                .satisfies(topic -> assertThat(topic.getSemester()).isSameAs(semester));
    }

    @Test
    @UnitTestCase(id = "UTC236", method = "createStudent", type = Type.NORMAL,
            precondition = "DB có sinh viên 2251172489, tài khoản bị khóa (Account status = false); đề tài trong cùng học kỳ bị DISQUALIFIED",
            input = "request khớp y hệt DB (học kỳ hiện tại)",
            returns = "code = 1000; đề tài chuyển IN_PROGRESS; Account mở khóa (status = true) và được lưu",
            log = "Đã khôi phục đồ án của sinh viên trong học kỳ")
    void UTC236_createStudent_lockedRestoreTopic_unlockAccount() {
        Student student = existingStudent(false);
        ThesisTopic stopped = topic(student, semester, TopicStatus.DISQUALIFIED);
        givenExisting(student, stopped);

        StudentCreationResult result = userService.createStudent(sameAsExistingRequest().build());

        assertResult(result, 1000, "Đã khôi phục đồ án của sinh viên trong học kỳ");
        assertThat(student.getAccount().getStatus()).isTrue();
        assertThat(capturedAccounts()).containsExactly(student.getAccount());
        assertThat(stopped.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
    }

    @Test
    @UnitTestCase(id = "UTC214", method = "StudentResponse", type = Type.NORMAL,
            input = "Constructor JPQL lần lượt với (CANCELLED, STAGE_3_OUTLINE_APPROVED) và (IN_PROGRESS, STAGE_1_ADVISOR_ASSIGNED); tên GV = \"  \"",
            returns = "status = CANCELLED / \"Đã hủy\"; status = STAGE_1_ADVISOR_ASSIGNED / \"Đã phân công GVHD\"; lecturerName = null")
    void UTC214_studentResponse_statusCombinedFromTopicAndStage() {
        StudentResponse cancelled = new StudentResponse(publicId, "2251172489", "Lê Trung Đức", "63KTPM1", "K64",
                "Kỹ thuật phần mềm", null, "  ", "", TopicStatus.CANCELLED, ThesisStage.STAGE_3_OUTLINE_APPROVED, true);
        StudentResponse running = new StudentResponse(publicId, "2251172489", "Lê Trung Đức", "63KTPM1", "K64",
                "Kỹ thuật phần mềm", null, "ThS. Nguyễn Văn A", null, TopicStatus.IN_PROGRESS,
                ThesisStage.STAGE_1_ADVISOR_ASSIGNED, true);

        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
        assertThat(cancelled.getStatusLabel()).isEqualTo("Đã hủy");
        assertThat(cancelled.getLecturerName()).isNull();
        assertThat(cancelled.getCoLecturerName()).isNull();
        assertThat(running.getStatus()).isEqualTo("STAGE_1_ADVISOR_ASSIGNED");
        assertThat(running.getStatusLabel()).isEqualTo("Đã phân công GVHD");
        assertThat(running.getLecturerName()).isEqualTo("ThS. Nguyễn Văn A");
    }

    // ===================== Danh sách khóa / Sửa / Xóa sinh viên =====================

    // Sinh viên tìm được theo publicId (kèm account + major)
    private void givenStudentById(Student student) {
        when(studentRepository.findWithAccountByPublicId(publicId)).thenReturn(Optional.of(student));
    }

    // Khớp y hệt existingStudent
    private StudentUpdateRequest.StudentUpdateRequestBuilder sameAsExistingUpdate() {
        return StudentUpdateRequest.builder()
                .studentCode("2251172489").firstName("Lê Trung").lastName("Đức").email("duc@gmail.com")
                .phone("0911111111").batch("K64").className("63KTPM1");
    }

    // Đề tài lúc vừa thêm vào kỳ: Giai đoạn 1, đang làm, chưa có GVHD / đề tài / đơn
    private ThesisTopic untouchedTopic(Student student, Semester topicSemester) {
        return ThesisTopic.builder().id(101L).student(student).semester(topicSemester).build();
    }

    private void givenTopics(Student student, ThesisTopic... topics) {
        when(thesisTopicService.getTopicsByStudentIds(anyCollection()))
                .thenReturn(Map.of(student.getId(), List.of(topics)));
    }

    private void assertAppError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(expected);
    }

    @Test
    @UnitTestCase(id = "UTC215", method = "getBatches", type = Type.NORMAL,
            precondition = "Người gọi là Admin; studentRepository.findBatchesInSemester trả về [K63, K64]",
            input = "semesterId = <uuid học kỳ>, majorId = <uuid ngành>",
            returns = "[K63, K64]; repository được gọi với đúng semesterId, majorId (không kèm phạm vi ngành)")
    void UTC215_getBatches_withSemester_returnBatches() {
        when(studentRepository.findBatchesInSemester(eq(semesterId), eq(majorId)))
                .thenReturn(List.of("K63", "K64"));

        assertThat(userService.getBatches(semesterId, majorId)).containsExactly("K63", "K64");
    }

    @Test
    @UnitTestCase(id = "UTC216", method = "getBatches", type = Type.BOUNDARY,
            precondition = "Chưa có học kỳ hiện tại",
            input = "semesterId = null, majorId = null",
            returns = "Danh sách rỗng; không gọi studentRepository")
    void UTC216_getBatches_noCurrentSemester_returnEmpty() {
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.empty());

        assertThat(userService.getBatches(null, null)).isEmpty();
        verifyNoInteractions(studentRepository);
    }

    @Test
    @UnitTestCase(id = "UTC237", method = "getAllBatches", type = Type.NORMAL,
            precondition = "studentRepository.findAllBatches trả về [K62, K63, K64]",
            input = "Không có tham số",
            returns = "[K62, K63, K64]; không gọi semesterService / majorScopeResolver (không theo học kỳ, không lọc phạm vi)")
    void UTC237_getAllBatches_hasStudents_returnAllBatches() {
        when(studentRepository.findAllBatches()).thenReturn(List.of("K62", "K63", "K64"));

        assertThat(userService.getAllBatches()).containsExactly("K62", "K63", "K64");
        verifyNoInteractions(semesterService, majorScopeResolver);
    }

    @Test
    @UnitTestCase(id = "UTC238", method = "getAllBatches", type = Type.BOUNDARY,
            precondition = "Hệ thống chưa có sinh viên nào (findAllBatches trả về rỗng)",
            input = "Không có tham số",
            returns = "Danh sách rỗng")
    void UTC238_getAllBatches_noStudent_returnEmpty() {
        when(studentRepository.findAllBatches()).thenReturn(List.of());

        assertThat(userService.getAllBatches()).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC217", method = "updateStudent", type = Type.ABNORMAL,
            input = "publicId = \"abc\" (sai định dạng UUID), request hợp lệ",
            exception = "AppException: STUDENT_NOT_FOUND; không lưu")
    void UTC217_updateStudent_invalidPublicId_throwNotFound() {
        assertAppError(() -> userService.updateStudent("abc", sameAsExistingUpdate().build()),
                ErrorCode.STUDENT_NOT_FOUND);
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC218", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "Người gọi là Trưởng ngành Hệ thống thông tin (id 2); sinh viên thuộc ngành Kỹ thuật phần mềm (id 1)",
            input = "publicId = <uuid sinh viên>, request hợp lệ",
            exception = "AppException: STUDENT_NOT_IN_MAJOR_SCOPE; không lưu")
    void UTC218_updateStudent_studentOutOfScope_throwForbidden() {
        givenHeadOfMajor(2L);
        givenStudentById(existingStudent(true));

        assertAppError(() -> userService.updateStudent(publicId.toString(), sameAsExistingUpdate().build()),
                ErrorCode.STUDENT_NOT_IN_MAJOR_SCOPE);
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC220", method = "updateStudent", type = Type.ABNORMAL,
            precondition = "Mã SV và email mới đã thuộc sinh viên / tài khoản khác; SĐT chưa ai dùng",
            input = "request đổi studentCode = \"2251170000\", email = \"khac@gmail.com\"",
            exception = "AppException: ACCOUNT_DUPLICATED, message \"Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống\"")
    void UTC220_updateStudent_duplicatedWithOthers_throwAppException() {
        Student student = existingStudent(true);
        givenStudentById(student);
        Account otherAccount = Account.builder().id(11L).email("khac@gmail.com").build();
        Student otherStudent = Student.builder().id(21L).studentCode("2251170000").account(otherAccount).build();
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(otherStudent));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(otherAccount));
        when(accountRepository.findAllByPhoneIn(any())).thenReturn(List.of(student.getAccount()));

        assertThatThrownBy(() -> userService.updateStudent(publicId.toString(),
                sameAsExistingUpdate().studentCode("2251170000").email("khac@gmail.com").build()))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống");
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC221", method = "updateStudent", type = Type.NORMAL,
            precondition = "Sinh viên tồn tại; mã SV / email / SĐT chỉ thuộc chính sinh viên này",
            input = "request y hệt thông tin hiện tại (khác khoảng trắng thừa ở Họ)",
            returns = "code 1103, message \"Thông tin sinh viên không thay đổi\"; không lưu")
    void UTC221_updateStudent_noChange_returnWarning() {
        Student student = existingStudent(true);
        givenStudentById(student);
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(student));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(student.getAccount()));
        when(accountRepository.findAllByPhoneIn(any())).thenReturn(List.of(student.getAccount()));

        StudentCreationResult result = userService.updateStudent(publicId.toString(),
                sameAsExistingUpdate().firstName("  Lê   Trung ").build());

        assertResult(result, 1103, "Thông tin sinh viên không thay đổi");
        verify(studentRepository, never()).save(any());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC222", method = "updateStudent", type = Type.NORMAL,
            precondition = "Sinh viên tồn tại (SĐT 0911111111, lớp 63KTPM1); SĐT mới chưa ai dùng",
            input = "request đổi phone = \"0987654321\", className = \"64KTPM1\", lastName = \"Đạt\"",
            returns = "code 1000, message \"Đã cập nhật: Tên, Số điện thoại, Lớp\"; account + student được lưu với giá trị mới")
    void UTC222_updateStudent_changedFields_saveAndListChanges() {
        Student student = existingStudent(false);
        givenStudentById(student);
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(student));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(student.getAccount()));
        when(accountRepository.findAllByPhoneIn(any())).thenReturn(List.of());

        StudentCreationResult result = userService.updateStudent(publicId.toString(),
                sameAsExistingUpdate().phone("0987654321").className("64KTPM1").lastName("Đạt").build());

        assertResult(result, 1000, "Đã cập nhật: Tên, Số điện thoại, Lớp");
        verify(accountRepository).save(student.getAccount());
        verify(studentRepository).save(student);
        assertThat(student.getAccount().getPhone()).isEqualTo("0987654321");
        assertThat(student.getAccount().getLastName()).isEqualTo("Đạt");
        assertThat(student.getClassName()).isEqualTo("64KTPM1");
        // Không đụng trạng thái khóa tài khoản
        assertThat(student.getAccount().getStatus()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC239", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Người gọi là Trưởng ngành Hệ thống thông tin (id 2); sinh viên thuộc ngành Kỹ thuật phần mềm (id 1)",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ>",
            exception = "AppException: STUDENT_NOT_IN_MAJOR_SCOPE; không xóa gì")
    void UTC239_deleteStudent_studentOutOfScope_throwForbidden() {
        givenHeadOfMajor(2L);
        givenStudentById(existingStudent(true));

        assertAppError(() -> userService.deleteStudent(publicId.toString(), semesterId),
                ErrorCode.STUDENT_NOT_IN_MAJOR_SCOPE);
        verify(thesisTopicService, never()).delete(any());
        verify(studentRepository, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC223", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Sinh viên tồn tại",
            input = "publicId = <uuid sinh viên>, semesterId = null",
            exception = "AppException: SEMESTER_REQUIRED; không xóa gì")
    void UTC223_deleteStudent_noSemester_throwSemesterRequired() {
        givenStudentById(existingStudent(true));

        assertAppError(() -> userService.deleteStudent(publicId.toString(), null), ErrorCode.SEMESTER_REQUIRED);
        verify(thesisTopicService, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC224", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Học kỳ semesterId đã kết thúc (endDate trước hôm nay)",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ đã kết thúc>",
            exception = "AppException: SEMESTER_COMPLETED_CANNOT_DELETE; không xóa gì")
    void UTC224_deleteStudent_completedSemester_throwAppException() {
        givenStudentById(existingStudent(true));
        semester.setStartDate(LocalDate.now().minusDays(200));
        semester.setEndDate(LocalDate.now().minusDays(1));

        assertAppError(() -> userService.deleteStudent(publicId.toString(), semesterId),
                ErrorCode.SEMESTER_COMPLETED_CANNOT_DELETE);
        verify(thesisTopicService, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC225", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Sinh viên chỉ có đề tài ở học kỳ khác",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ đang diễn ra>",
            exception = "AppException: STUDENT_NOT_IN_SEMESTER; không xóa gì")
    void UTC225_deleteStudent_notInSemester_throwAppException() {
        Student student = existingStudent(true);
        givenStudentById(student);
        givenTopics(student, untouchedTopic(student, otherSemester()));

        assertAppError(() -> userService.deleteStudent(publicId.toString(), semesterId),
                ErrorCode.STUDENT_NOT_IN_SEMESTER);
        verify(thesisTopicService, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC226", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Đề tài trong kỳ đã sang Giai đoạn 2 (STAGE_2_TOPIC_CONFIRMED)",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ>",
            exception = "AppException: STUDENT_CANNOT_BE_DELETED; không xóa gì")
    void UTC226_deleteStudent_topicStarted_throwAppException() {
        Student student = existingStudent(true);
        givenStudentById(student);
        givenTopics(student, topic(student, semester, TopicStatus.IN_PROGRESS));

        assertAppError(() -> userService.deleteStudent(publicId.toString(), semesterId),
                ErrorCode.STUDENT_CANNOT_BE_DELETED);
        verify(thesisTopicService, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC227", method = "deleteStudent", type = Type.ABNORMAL,
            precondition = "Đề tài trong kỳ chưa có gì nhưng sinh viên đã có đơn đăng ký GVHD trong kỳ (kể cả bị từ chối)",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ>",
            exception = "AppException: STUDENT_CANNOT_BE_DELETED; không xóa gì")
    void UTC227_deleteStudent_hasAdvisorRegistration_throwAppException() {
        Student student = existingStudent(true);
        givenStudentById(student);
        givenTopics(student, untouchedTopic(student, semester));
        when(thesisTopicService.hasAdvisorRegistration(20L, 5L)).thenReturn(true);

        assertAppError(() -> userService.deleteStudent(publicId.toString(), semesterId),
                ErrorCode.STUDENT_CANNOT_BE_DELETED);
        verify(thesisTopicService, never()).delete(any());
    }

    @Test
    @UnitTestCase(id = "UTC228", method = "deleteStudent", type = Type.NORMAL,
            precondition = "Sinh viên chỉ có 1 đề tài (ở kỳ này), chưa có GVHD / đề tài / đơn đăng ký",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ>",
            returns = "\"Xóa sinh viên thành công\"; xóa đề tài, thông báo, hồ sơ sinh viên và tài khoản")
    void UTC228_deleteStudent_onlySemester_deleteStudentAndAccount() {
        Student student = existingStudent(true);
        givenStudentById(student);
        ThesisTopic topic = untouchedTopic(student, semester);
        givenTopics(student, topic);

        String message = userService.deleteStudent(publicId.toString(), semesterId);

        assertThat(message).isEqualTo("Xóa sinh viên thành công");
        verify(thesisTopicService).delete(topic);
        verify(notificationService).deleteAllOfAccount(10L);
        verify(studentRepository).delete(student);
        verify(accountRepository).delete(student.getAccount());
    }

    @Test
    @UnitTestCase(id = "UTC229", method = "deleteStudent", type = Type.NORMAL,
            precondition = "Sinh viên có đề tài ở kỳ trước (đã bị đình chỉ) và đề tài chưa có gì ở kỳ này",
            input = "publicId = <uuid sinh viên>, semesterId = <uuid học kỳ>",
            returns = "\"Đã xóa sinh viên khỏi học kỳ, tài khoản bị khóa đăng nhập\"; chỉ xóa đề tài kỳ này, "
                    + "giữ hồ sơ và tài khoản, tài khoản chuyển status = false")
    void UTC229_deleteStudent_hasHistory_lockAccount() {
        Student student = existingStudent(true);
        givenStudentById(student);
        ThesisTopic topic = untouchedTopic(student, semester);
        givenTopics(student, topic(student, otherSemester(), TopicStatus.DISQUALIFIED), topic);

        String message = userService.deleteStudent(publicId.toString(), semesterId);

        assertThat(message).isEqualTo("Đã xóa sinh viên khỏi học kỳ, tài khoản bị khóa đăng nhập");
        assertThat(student.getAccount().getStatus()).isFalse();
        verify(accountRepository).save(student.getAccount());
        verify(thesisTopicService).delete(topic);
        verifyNoInteractions(notificationService);
        verify(studentRepository, never()).delete(any());
        verify(accountRepository, never()).delete(any());
    }

    // ===================== Xuất Excel danh sách sinh viên =====================

    private Sheet readExportedSheet(byte[] file) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new java.io.ByteArrayInputStream(file))) {
            return workbook.getSheetAt(0);
        }
    }

    private List<String> rowValues(Row row) {
        List<String> values = new java.util.ArrayList<>();
        row.forEach(cell -> values.add(cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC
                ? String.valueOf((int) cell.getNumericCellValue()) : cell.getStringCellValue()));
        return values;
    }

    @Test
    @UnitTestCase(id = "UTC232", method = "exportStudents", type = Type.NORMAL,
            precondition = "Người gọi là Trưởng ngành Hệ thống thông tin (id 2); studentRepository.findAllStudents trả về 2 sinh viên "
                    + "(1 sinh viên chưa có đề tài / GVHD, tài khoản bị khóa)",
            input = "semesterId = <uuid học kỳ>, keyword = \"  đức \", batch = \"k64\", majorId = null, status = null, sort = name,asc",
            returns = "File .xlsx có dòng tiêu đề 11 cột + 2 dòng dữ liệu đúng thứ tự; repository được gọi với bộ lọc đã chuẩn hóa, "
                    + "không kèm phạm vi ngành (không giới hạn ngành), không phân trang, sort lastName, firstName, t.id")
    void UTC232_exportStudents_headOfMajor_exportAllMajorsWithFilters() throws IOException {
        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(2L)));
        StudentResponse first = StudentResponse.builder().studentCode("2251172489").name("Lê Trung Đức")
                .className("64KTPM1").batch("K64").majorName("Kỹ thuật phần mềm").topicName("Hệ thống quản lý đồ án")
                .lecturerName("TS. Nguyễn Văn A").coLecturerName("ThS. Trần Thị B")
                .statusLabel("Giai đoạn 2").accountStatus(true).build();
        StudentResponse second = StudentResponse.builder().studentCode("2251170001").name("Phạm Minh Đức")
                .className("64HTTT1").batch("K64").majorName("Hệ thống thông tin")
                .statusLabel("Giai đoạn 1").accountStatus(false).build();
        when(studentRepository.findAllStudents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(first, second)));

        byte[] file = userService.exportStudents(semesterId, "  đức ", "k64", null, null, Sort.by("name"));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudents(eq(semesterId), eq("đức"), eq("K64"), isNull(), isNull(), isNull(), pageable.capture());
        assertThat(pageable.getValue().isUnpaged()).isTrue();
        assertThat(pageable.getValue().getSort().stream().map(Sort.Order::getProperty))
                .containsExactly("a.lastName", "a.firstName", "t.id");

        Sheet sheet = readExportedSheet(file);
        assertThat(sheet.getLastRowNum()).isEqualTo(2);
        assertThat(rowValues(sheet.getRow(0))).containsExactly("STT", "Mã sinh viên", "Họ tên", "Lớp", "Khóa",
                "Ngành", "Tên đề tài", "Giáo viên hướng dẫn", "Giáo viên đồng hướng dẫn", "Trạng thái",
                "Trạng thái tài khoản");
        assertThat(rowValues(sheet.getRow(1))).containsExactly("1", "2251172489", "Lê Trung Đức", "64KTPM1", "K64",
                "Kỹ thuật phần mềm", "Hệ thống quản lý đồ án", "TS. Nguyễn Văn A", "ThS. Trần Thị B", "Giai đoạn 2",
                "Đang hoạt động");
        assertThat(rowValues(sheet.getRow(2))).containsExactly("2", "2251170001", "Phạm Minh Đức", "64HTTT1", "K64",
                "Hệ thống thông tin", "", "", "", "Giai đoạn 1", "Bị khóa");
    }

    @Test
    @UnitTestCase(id = "UTC233", method = "exportStudents", type = Type.BOUNDARY,
            precondition = "Chưa có học kỳ hiện tại",
            input = "semesterId = null, các bộ lọc null, sort = unsorted",
            returns = "File .xlsx chỉ có dòng tiêu đề; không gọi studentRepository")
    void UTC233_exportStudents_noCurrentSemester_headerOnly() throws IOException {
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.empty());

        byte[] file = userService.exportStudents(null, null, null, null, null, Sort.unsorted());

        Sheet sheet = readExportedSheet(file);
        assertThat(sheet.getLastRowNum()).isZero();
        assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Mã sinh viên");
        verifyNoInteractions(studentRepository);
    }

    @Test
    @UnitTestCase(id = "UTC234", method = "exportStudents", type = Type.ABNORMAL,
            input = "semesterId = <uuid học kỳ>, sort = email,asc (không có trong whitelist)",
            exception = "AppException: INVALID_SORT_FIELD; không gọi studentRepository")
    void UTC234_exportStudents_sortFieldNotWhitelisted_throwAppException() {
        assertAppError(() -> userService.exportStudents(semesterId, null, null, null, null, Sort.by("email")),
                ErrorCode.INVALID_SORT_FIELD);
        verifyNoInteractions(studentRepository);
    }

    // ===================== Admin: xuất / thêm / import / sửa tài khoản sinh viên =====================

    // Khớp y hệt existingStudent, kèm ngành hiện tại; accountStatus null = giữ nguyên
    private StudentAccountUpdateRequest.StudentAccountUpdateRequestBuilder sameAsExistingAccountUpdate() {
        return StudentAccountUpdateRequest.builder()
                .studentCode("2251172489").firstName("Lê Trung").lastName("Đức").email("duc@gmail.com")
                .phone("0911111111").batch("K64").className("63KTPM1").major("Kỹ thuật phần mềm");
    }

    @Test
    @UnitTestCase(id = "UTC240", method = "exportStudentAccounts", type = Type.NORMAL,
            precondition = "studentRepository.findAllStudentAccounts trả về 2 tài khoản (1 đang hoạt động, 1 bị khóa)",
            input = "keyword = \"  đức \", batch = \"k64\", majorId = <uuid ngành>, status = null, sort = email,asc",
            returns = "File .xlsx có dòng tiêu đề 8 cột + 2 dòng dữ liệu đúng thứ tự; repository được gọi với bộ lọc đã chuẩn hóa, "
                    + "không phân trang, sort a.email, s.id")
    void UTC240_exportStudentAccounts_withFilters_exportAllMatching() throws IOException {
        StudentAccountResponse first = StudentAccountResponse.builder().studentCode("2251172489").name("Lê Trung Đức")
                .email("duc@gmail.com").className("64KTPM1").batch("K64").majorName("Kỹ thuật phần mềm")
                .accountStatus(true).build();
        StudentAccountResponse second = StudentAccountResponse.builder().studentCode("2251170001").name("Phạm Minh Đức")
                .email("minhduc@gmail.com").className("64KTPM2").batch("K64").majorName("Kỹ thuật phần mềm")
                .accountStatus(false).build();
        when(studentRepository.findAllStudentAccounts(any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(first, second)));

        byte[] file = userService.exportStudentAccounts("  đức ", "k64", majorId, null, Sort.by("email"));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(studentRepository).findAllStudentAccounts(eq("đức"), eq("K64"), eq(majorId), isNull(), pageable.capture());
        assertThat(pageable.getValue().isUnpaged()).isTrue();
        assertThat(pageable.getValue().getSort().stream().map(Sort.Order::getProperty))
                .containsExactly("a.email", "s.id");

        Sheet sheet = readExportedSheet(file);
        assertThat(sheet.getLastRowNum()).isEqualTo(2);
        assertThat(rowValues(sheet.getRow(0))).containsExactly("STT", "Mã sinh viên", "Họ tên", "Email", "Lớp", "Khóa",
                "Ngành", "Trạng thái tài khoản");
        assertThat(rowValues(sheet.getRow(1))).containsExactly("1", "2251172489", "Lê Trung Đức", "duc@gmail.com",
                "64KTPM1", "K64", "Kỹ thuật phần mềm", "Hoạt động");
        assertThat(rowValues(sheet.getRow(2))).containsExactly("2", "2251170001", "Phạm Minh Đức", "minhduc@gmail.com",
                "64KTPM2", "K64", "Kỹ thuật phần mềm", "Không hoạt động");
    }

    @Test
    @UnitTestCase(id = "UTC241", method = "exportStudentAccounts", type = Type.ABNORMAL,
            input = "Các bộ lọc null, sort = phone,asc (không có trong whitelist)",
            exception = "AppException: INVALID_SORT_FIELD; không gọi studentRepository")
    void UTC241_exportStudentAccounts_sortFieldNotWhitelisted_throwAppException() {
        assertAppError(() -> userService.exportStudentAccounts(null, null, null, null, Sort.by("phone")),
                ErrorCode.INVALID_SORT_FIELD);
        verifyNoInteractions(studentRepository);
    }

    @Test
    @UnitTestCase(id = "UTC242", method = "createStudentAccount", type = Type.NORMAL,
            precondition = "Mã SV, email, SĐT chưa có trong DB",
            input = "request hợp lệ (2251172489, duc@gmail.com, 0987654321, ngành Kỹ thuật phần mềm)",
            returns = "\"Tạo tài khoản sinh viên thành công\"; lưu 1 tài khoản đang hoạt động (role STUDENT) + 1 hồ sơ sinh viên; "
                    + "không tạo đề tài, không truy vấn học kỳ")
    void UTC242_createStudentAccount_newStudent_createAccountOnly() {
        givenNothingInDb();

        String message = userService.createStudentAccount(validRequest().build());

        assertThat(message).isEqualTo("Tạo tài khoản sinh viên thành công");
        Account account = capturedAccounts().get(0);
        assertThat(account.getEmail()).isEqualTo("duc@gmail.com");
        assertThat(account.getStatus()).isTrue();
        assertThat(account.getRoles()).containsExactly(studentRole);
        Student student = capturedStudents().get(0);
        assertThat(student.getStudentCode()).isEqualTo("2251172489");
        assertThat(student.getMajor()).isEqualTo(major);
        assertThat(student.getAccount()).isSameAs(account);
        verifyNoInteractions(thesisTopicService, semesterService, majorScopeResolver);
    }

    @Test
    @UnitTestCase(id = "UTC243", method = "createStudentAccount", type = Type.ABNORMAL,
            precondition = "Sinh viên 2251172489 (duc@gmail.com) đã có trong DB",
            input = "request trùng mã SV và email với sinh viên đã có",
            exception = "AppException: ACCOUNT_DUPLICATED, message \"Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống\"; "
                    + "không lưu gì")
    void UTC243_createStudentAccount_existingStudent_throwDuplicated() {
        Student existing = existingStudent(true);
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of(existing));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(existing.getAccount()));

        assertThatThrownBy(() -> userService.createStudentAccount(validRequest().build()))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).saveAll(any());
        verify(studentRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC244", method = "createStudentAccount", type = Type.ABNORMAL,
            input = "request hợp lệ nhưng major = \"Ngành không tồn tại\"",
            exception = "AppException: MAJOR_INVALID; không truy vấn trùng, không lưu gì")
    void UTC244_createStudentAccount_majorInvalid_throwAppException() {
        assertAppError(() -> userService.createStudentAccount(validRequest().major("Ngành không tồn tại").build()),
                ErrorCode.MAJOR_INVALID);
        verify(studentRepository, never()).findAllByStudentCodeIn(anyCollection());
        verify(accountRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC245", method = "importStudentAccounts", type = Type.NORMAL,
            precondition = "Email duc@gmail.com đã có trong DB",
            input = "File 3 dòng: dòng 2 hợp lệ (minh@gmail.com), dòng 3 trùng email duc@gmail.com với DB, dòng 4 bỏ trống email",
            returns = "totalRows = 3, successCount = 1, warningCount = 0, errorCount = 2; chỉ lưu tài khoản của dòng 2; "
                    + "không tạo đề tài, không truy vấn học kỳ")
    void UTC245_importStudentAccounts_mixedRows_saveValidRowsOnly() throws IOException {
        Student existing = existingStudent(true);
        when(studentRepository.findAllByStudentCodeIn(anyCollection())).thenReturn(List.of());
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(existing.getAccount()));
        MockMultipartFile file = buildStudentExcel(sheet -> {
            writeRow(sheet, 1, validRow("2251170001", "minh@gmail.com", "0900000001"));
            writeRow(sheet, 2, validRow("2251170002", "duc@gmail.com", "0900000002"));
            writeRow(sheet, 3, validRow("2251170003", "", "0900000003"));
        });

        StudentImportResponse response = userService.importStudentAccounts(file);

        assertThat(response.getTotalRows()).isEqualTo(3);
        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getWarningCount()).isZero();
        assertThat(response.getErrorCount()).isEqualTo(2);
        List<StudentImportRowResult> results = response.getRowResults();
        assertThat(results.get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(results.get(0).getMessage()).isEqualTo("Tạo tài khoản sinh viên thành công");
        assertThat(results.get(1).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(results.get(1).getMessage()).isEqualTo("Email trùng với tài khoản đã tồn tại trong hệ thống");
        assertThat(results.get(2).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(capturedAccounts()).extracting(Account::getEmail).containsExactly("minh@gmail.com");
        assertThat(capturedStudents()).extracting(Student::getStudentCode).containsExactly("2251170001");
        verifyNoInteractions(thesisTopicService, semesterService, majorScopeResolver);
    }

    @Test
    @UnitTestCase(id = "UTC246", method = "updateStudentAccount", type = Type.NORMAL,
            precondition = "Sinh viên đang hoạt động, ngành Kỹ thuật phần mềm, đề tài kỳ trước đã COMPLETED",
            input = "publicId = <uuid sinh viên>, request giữ nguyên 7 trường, major = \"Hệ thống thông tin\", accountStatus = false",
            returns = "code 1000, \"Đã cập nhật: Ngành, Trạng thái tài khoản\"; sinh viên chuyển ngành, tài khoản bị khóa, đã lưu")
    void UTC246_updateStudentAccount_changeMajorAndLock_updateSuccess() {
        Student student = existingStudent(true);
        givenStudentById(student);
        when(majorService.getAllMajorEntities()).thenReturn(List.of(major, otherMajor()));
        givenTopics(student, topic(student, otherSemester(), TopicStatus.COMPLETED));

        StudentCreationResult result = userService.updateStudentAccount(publicId.toString(),
                sameAsExistingAccountUpdate().major("Hệ thống thông tin").accountStatus(false).build());

        assertResult(result, 1000, "Đã cập nhật: Ngành, Trạng thái tài khoản");
        assertThat(student.getMajor().getId()).isEqualTo(2L);
        assertThat(student.getAccount().getStatus()).isFalse();
        verify(accountRepository).save(student.getAccount());
        verify(studentRepository).save(student);
    }

    @Test
    @UnitTestCase(id = "UTC247", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Sinh viên đang có đề tài IN_PROGRESS trong học kỳ hiện tại",
            input = "publicId = <uuid sinh viên>, request giữ nguyên 7 trường, major = \"Hệ thống thông tin\"",
            exception = "AppException: STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR (3033); không đổi ngành, không lưu")
    void UTC247_updateStudentAccount_changeMajorWhileDoingThesis_throwAppException() {
        Student student = existingStudent(true);
        givenStudentById(student);
        when(majorService.getAllMajorEntities()).thenReturn(List.of(major, otherMajor()));
        givenTopics(student, topic(student, semester, TopicStatus.IN_PROGRESS));

        assertAppError(() -> userService.updateStudentAccount(publicId.toString(),
                        sameAsExistingAccountUpdate().major("Hệ thống thông tin").build()),
                ErrorCode.STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR);
        assertThat(student.getMajor()).isEqualTo(major);
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC248", method = "updateStudentAccount", type = Type.NORMAL,
            precondition = "Tài khoản sinh viên đang bị khóa",
            input = "publicId = <uuid sinh viên>, request giữ nguyên 8 trường, accountStatus = true",
            returns = "code 1000, \"Đã cập nhật: Trạng thái tài khoản\"; tài khoản được mở khóa, không kiểm tra học kỳ / đề tài")
    void UTC248_updateStudentAccount_unlockOnly_updateSuccess() {
        Student student = existingStudent(false);
        givenStudentById(student);

        StudentCreationResult result = userService.updateStudentAccount(publicId.toString(),
                sameAsExistingAccountUpdate().accountStatus(true).build());

        assertResult(result, 1000, "Đã cập nhật: Trạng thái tài khoản");
        assertThat(student.getAccount().getStatus()).isTrue();
        verify(accountRepository).save(student.getAccount());
        verifyNoInteractions(thesisTopicService, semesterService);
    }

    @Test
    @UnitTestCase(id = "UTC249", method = "updateStudentAccount", type = Type.BOUNDARY,
            precondition = "Sinh viên đang hoạt động",
            input = "publicId = <uuid sinh viên>, request giữ nguyên 8 trường, accountStatus = null",
            returns = "code 1103, \"Thông tin sinh viên không thay đổi\"; không lưu gì")
    void UTC249_updateStudentAccount_noChange_returnWarning() {
        Student student = existingStudent(true);
        givenStudentById(student);

        StudentCreationResult result = userService.updateStudentAccount(publicId.toString(),
                sameAsExistingAccountUpdate().build());

        assertResult(result, 1103, "Thông tin sinh viên không thay đổi");
        verify(accountRepository, never()).save(any());
        verify(studentRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC250", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Không có sinh viên với publicId này",
            input = "publicId = <uuid không có trong DB>, request hợp lệ",
            exception = "AppException: STUDENT_NOT_FOUND")
    void UTC250_updateStudentAccount_notFound_throwAppException() {
        when(studentRepository.findWithAccountByPublicId(publicId)).thenReturn(Optional.empty());

        assertAppError(() -> userService.updateStudentAccount(publicId.toString(),
                sameAsExistingAccountUpdate().build()), ErrorCode.STUDENT_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC251", method = "updateStudentAccount", type = Type.ABNORMAL,
            precondition = "Email khac@gmail.com đang thuộc tài khoản khác",
            input = "publicId = <uuid sinh viên>, request đổi email = \"khac@gmail.com\"",
            exception = "AppException: ACCOUNT_DUPLICATED, message \"Email trùng với tài khoản đã tồn tại trong hệ thống\"; không lưu")
    void UTC251_updateStudentAccount_emailTakenByOther_throwDuplicated() {
        Student student = existingStudent(true);
        givenStudentById(student);
        Account other = Account.builder().id(99L).email("khac@gmail.com").build();
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(other));

        assertThatThrownBy(() -> userService.updateStudentAccount(publicId.toString(),
                sameAsExistingAccountUpdate().email("khac@gmail.com").build()))
                .isInstanceOf(AppException.class)
                .hasMessage("Email trùng với tài khoản đã tồn tại trong hệ thống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ACCOUNT_DUPLICATED);
        verify(accountRepository, never()).save(any());
    }
}

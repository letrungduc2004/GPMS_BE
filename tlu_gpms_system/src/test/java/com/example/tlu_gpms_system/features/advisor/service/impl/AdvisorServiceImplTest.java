package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorServiceImplTest {

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private SemesterAdvisorRepository semesterAdvisorRepository;

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private RoleRepository roleRepository;

    @InjectMocks
    private AdvisorServiceImpl advisorService;

    private Account currentAccount;
    private Semester ongoingSemester;
    private Role supervisorRole;

    @BeforeEach
    void setUp() {
        supervisorRole = new Role();
        supervisorRole.setName("SUPERVISOR");

        Role adminRole = new Role();
        adminRole.setName("ADMIN");

        currentAccount = Account.builder()
                .id(1L)
                .email("admin@tlu.edu.vn")
                .firstName("Admin")
                .lastName("System")
                .status(true)
                .roles(new HashSet<>(Set.of(adminRole)))
                .build();

        ongoingSemester = Semester.builder()
                .id(1L)
                .name("Học kỳ 1 năm học 2026-2027")
                .academicYear("2026-2027")
                .term("Học kỳ 1")
                .startDate(LocalDate.of(2026, 8, 1))
                .endDate(LocalDate.of(2027, 1, 31))
                .status(SemesterStatus.ONGOING)
                .build();

        lenient().when(authenticationService.getAccountInfo()).thenReturn(currentAccount);
        lenient().when(roleRepository.findById("SUPERVISOR")).thenReturn(Optional.of(supervisorRole));
    }

    private Teacher createTeacher(Long id, String email, String teacherCode, boolean active) {
        Account account = Account.builder()
                .id(id + 100)
                .email(email)
                .firstName("Nguyen Van")
                .lastName("Teacher" + id)
                .status(active)
                .roles(new HashSet<>(Set.of(supervisorRole)))
                .build();

        return Teacher.builder()
                .id(id)
                .teacherCode(teacherCode)
                .organization("Trường Đại học Thủy lợi")
                .account(account)
                .build();
    }

    private MockMultipartFile createExcelFile(String fileName, List<List<String>> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Advisors");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("STT");
            header.createCell(1).setCellValue("Mã GV");
            header.createCell(2).setCellValue("Họ và tên");
            header.createCell(3).setCellValue("Email");
            header.createCell(4).setCellValue("Số lượng SV tối đa");

            for (int i = 0; i < rows.size(); i++) {
                Row r = sheet.createRow(i + 1);
                List<String> data = rows.get(i);
                for (int j = 0; j < data.size(); j++) {
                    r.createCell(j).setCellValue(data.get(j));
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return new MockMultipartFile(
                    "file",
                    fileName,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    out.toByteArray()
            );
        }
    }

    // =========================================================================
    // 1. assignAdvisors_manual_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC001", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Học kỳ tồn tại, trạng thái ONGOING; danh sách ID giáo viên hợp lệ và tài khoản active",
            input = "semesterId = 1L, teacherIds = [10L, 20L], maxStudentsPerTeacher = 15",
            returns = "Lưu thành công 2 bản ghi vào bảng SemesterAdvisor và gửi thông báo")
    void assignAdvisors_manual_success() {
        Teacher teacher1 = createTeacher(10L, "teacher1@tlu.edu.vn", "GV01", true);
        Teacher teacher2 = createTeacher(20L, "teacher2@tlu.edu.vn", "GV02", true);

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(teacherRepository.findAllById(List.of(10L, 20L))).thenReturn(List.of(teacher1, teacher2));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherIdIn(eq(1L), anyCollection()))
                .thenReturn(Collections.emptyList());

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L, 20L))
                .maxStudentsPerTeacher(15)
                .build();

        advisorService.assignAdvisors(1L, request);

        ArgumentCaptor<List<SemesterAdvisor>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterAdvisorRepository).saveAll(captor.capture());

        List<SemesterAdvisor> saved = captor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved).allMatch(sa -> sa.getMaxStudents() == 15);
        assertThat(saved).allMatch(sa -> sa.getStatus() == ActiveStatus.ACTIVE);
        assertThat(saved).allMatch(sa -> sa.getAssignedBy().equals(currentAccount));

        verify(notificationService, times(2)).pushNotification(anyString(), any(Account.class));
    }

    // =========================================================================
    // 2. assignAdvisors_manual_semesterNotFound_throwException
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC002", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Database không tìm thấy học kỳ với semesterId tương ứng",
            input = "semesterId = 999L",
            exception = "AppException: SEMESTER_NOT_FOUND")
    void assignAdvisors_manual_semesterNotFound_throwException() {
        when(semesterRepository.findById(999L)).thenReturn(Optional.empty());

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L))
                .build();

        assertThatThrownBy(() -> advisorService.assignAdvisors(999L, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);

        verify(teacherRepository, never()).findAllById(any());
        verify(semesterAdvisorRepository, never()).saveAll(any());
    }

    // =========================================================================
    // 3. assignAdvisors_manual_teacherNotFound_throwException
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC003", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Một hoặc nhiều ID giảng viên trong teacherIds không tồn tại trong hệ thống",
            input = "teacherIds = [10L, 999L] nhưng DB chỉ tìm thấy 10L",
            exception = "AppException: TEACHER_NOT_FOUND")
    void assignAdvisors_manual_teacherNotFound_throwException() {
        Teacher teacher1 = createTeacher(10L, "teacher1@tlu.edu.vn", "GV01", true);

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(teacherRepository.findAllById(List.of(10L, 999L))).thenReturn(List.of(teacher1));

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L, 999L))
                .build();

        assertThatThrownBy(() -> advisorService.assignAdvisors(1L, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);

        verify(semesterAdvisorRepository, never()).saveAll(any());
    }

    // =========================================================================
    // 4. importAdvisors_excel_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC004", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "File Excel chuẩn .xlsx, tìm thấy email khớp các giảng viên trong DB, chưa có trong kì",
            input = "File Excel có 2 dòng giảng viên hợp lệ",
            returns = "totalRows = 2, successCount = 2, skippedCount = 0, failedCount = 0, errors rỗng")
    void importAdvisors_excel_success() throws IOException {
        Teacher teacher1 = createTeacher(10L, "gv1@tlu.edu.vn", "GV01", true);
        Teacher teacher2 = createTeacher(20L, "gv2@tlu.edu.vn", "GV02", true);

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(teacherRepository.findByEmail("gv1@tlu.edu.vn")).thenReturn(Optional.of(teacher1));
        when(teacherRepository.findByEmail("gv2@tlu.edu.vn")).thenReturn(Optional.of(teacher2));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(eq(1L), anyLong()))
                .thenReturn(Optional.empty());

        List<List<String>> rows = List.of(
                List.of("1", "GV01", "Nguyễn Văn A", "gv1@tlu.edu.vn", "12"),
                List.of("2", "GV02", "Trần Thị B", "gv2@tlu.edu.vn", "8")
        );
        MockMultipartFile file = createExcelFile("danh_sach_gvhd.xlsx", rows);

        TeacherImportResponse response = advisorService.importAdvisorsExcel(1L, file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getSuccessCount()).isEqualTo(2);
        assertThat(response.getSkippedCount()).isEqualTo(0);
        assertThat(response.getFailedCount()).isEqualTo(0);
        assertThat(response.getErrors()).isEmpty();

        verify(semesterAdvisorRepository, times(2)).save(any(SemesterAdvisor.class));
        verify(notificationService, times(2)).pushNotification(anyString(), any(Account.class));
    }

    // =========================================================================
    // 5. importAdvisors_excel_wrongFormat_throwException
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC005", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "File tải lên không có định dạng đuôi .xlsx",
            input = "File advisors.csv",
            exception = "AppException: INVALID_EXCEL_FORMAT")
    void importAdvisors_excel_wrongFormat_throwException() {
        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));

        MockMultipartFile invalidFile = new MockMultipartFile(
                "file",
                "advisors.csv",
                "text/csv",
                "1,GV01,Nguyen Van A,gv1@tlu.edu.vn,10".getBytes()
        );

        assertThatThrownBy(() -> advisorService.importAdvisorsExcel(1L, invalidFile))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_EXCEL_FORMAT);

        verify(semesterAdvisorRepository, never()).save(any());
    }

    // =========================================================================
    // 6. importAdvisors_excel_autoCreateNewTeacher_and_skipExisting
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC006", method = "importAdvisorsExcel", type = Type.NORMAL,
            precondition = "File có GV chưa có trong hệ thống (sẽ tạo mới), GV đã có nhưng chưa có trong kì (thêm mới), GV đã có trong kì (bỏ qua), và dòng email lỗi (báo lỗi)",
            input = "File Excel 4 dòng",
            returns = "totalRows = 4, successCount = 2, skippedCount = 1, failedCount = 1")
    void importAdvisors_excel_autoCreateNewTeacher_and_skipExisting() throws IOException {
        // GV 1: Đã có trong hệ thống, chưa có trong kì này -> thêm vào kì này (success)
        Teacher existingTeacher = createTeacher(10L, "gv1@tlu.edu.vn", "GV01", true);
        when(teacherRepository.findByEmail("gv1@tlu.edu.vn")).thenReturn(Optional.of(existingTeacher));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, 10L)).thenReturn(Optional.empty());

        // GV 2: Chưa có trong hệ thống -> tạo mới Account + Teacher và thêm vào kì này (success)
        when(teacherRepository.findByEmail("newgv@tlu.edu.vn")).thenReturn(Optional.empty());
        when(accountRepository.findByEmail("newgv@tlu.edu.vn")).thenReturn(Optional.empty());
        when(teacherRepository.existsByTeacherCode("GV99")).thenReturn(false);

        Account newAcc = Account.builder().id(99L).email("newgv@tlu.edu.vn").status(true).build();
        Teacher newTeacher = Teacher.builder().id(99L).account(newAcc).teacherCode("GV99").build();
        when(accountRepository.save(any(Account.class))).thenReturn(newAcc);
        when(teacherRepository.save(any(Teacher.class))).thenReturn(newTeacher);
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, 99L)).thenReturn(Optional.empty());

        // GV 3: Đã có trong kì này -> BỎ QUA (skipped)
        Teacher alreadyInSemesterTeacher = createTeacher(20L, "gv2@tlu.edu.vn", "GV02", true);
        when(teacherRepository.findByEmail("gv2@tlu.edu.vn")).thenReturn(Optional.of(alreadyInSemesterTeacher));
        SemesterAdvisor existingAdvisor = SemesterAdvisor.builder().id(50L).teacher(alreadyInSemesterTeacher).build();
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, 20L)).thenReturn(Optional.of(existingAdvisor));

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));

        List<List<String>> rows = List.of(
                List.of("1", "GV01", "Nguyễn Văn A", "gv1@tlu.edu.vn", "10"),
                List.of("2", "GV99", "TS. Trần Văn Mới", "newgv@tlu.edu.vn", "15"),
                List.of("3", "GV02", "Lê Thị C", "gv2@tlu.edu.vn", "10"),
                List.of("4", "GV03", "Lỗi Email", "email-sai-dinh-dang", "10")
        );
        MockMultipartFile file = createExcelFile("danh_sach_mixed.xlsx", rows);

        TeacherImportResponse response = advisorService.importAdvisorsExcel(1L, file);

        assertThat(response.getTotalRows()).isEqualTo(4);
        assertThat(response.getSuccessCount()).isEqualTo(2); // gv1 + newgv
        assertThat(response.getSkippedCount()).isEqualTo(1); // gv2
        assertThat(response.getFailedCount()).isEqualTo(1);  // email sai
        assertThat(response.getErrors()).hasSize(1);
        assertThat(response.getErrors().get(0).getRowNumber()).isEqualTo(5); // row 5 in sheet
        assertThat(response.getErrors().get(0).getEmail()).isEqualTo("email-sai-dinh-dang");

        // Verify that semesterAdvisorRepository.save was called 2 times (for gv1 and newgv)
        verify(semesterAdvisorRepository, times(2)).save(any(SemesterAdvisor.class));
        // Verify that new teacher and account were saved
        verify(accountRepository).save(any(Account.class));
        verify(teacherRepository).save(any(Teacher.class));
    }
}

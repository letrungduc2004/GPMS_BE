package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.repository.AdvisorTitleQuotaRepository;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;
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
import org.mockito.Spy;
import org.mapstruct.factory.Mappers;
import com.example.tlu_gpms_system.features.advisor.mapper.AdvisorMapping;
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

    @Mock
    private AdvisorTitleQuotaRepository advisorTitleQuotaRepository;

    @Mock
    private AcademicTitleRepository academicTitleRepository;

    @Mock
    private MajorRepository majorRepository;

    @Mock
    private MajorScopeResolver majorScopeResolver;

    @Mock
    private ThesisTopicService thesisTopicService;

    @Mock
    private AdvisorRegistrationService advisorRegistrationService;

    @Spy
    private AdvisorMapping advisorMapping = Mappers.getMapper(AdvisorMapping.class);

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

        lenient().when(thesisTopicService.getTopicsInSemesterWithDetails(any())).thenReturn(Collections.emptyList());
        lenient().when(advisorRegistrationService.countActiveRegistrationsByLecturer(any(), any())).thenReturn(0L);
        lenient().when(advisorRegistrationService.countUsedQuotaByLecturer(any(), any())).thenReturn(0L);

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
        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.allMajors());
        lenient().when(roleRepository.findById("SUPERVISOR")).thenReturn(Optional.of(supervisorRole));
        lenient().when(teacherRepository.findByEmail("admin@tlu.edu.vn")).thenReturn(Optional.empty());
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
            header.createCell(5).setCellValue("Học hàm / Học vị");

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

        advisorService.assignAdvisors("1", request);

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

        assertThatThrownBy(() -> advisorService.assignAdvisors("999", request))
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

        assertThatThrownBy(() -> advisorService.assignAdvisors("1", request))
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
        AcademicTitle importTitle = AcademicTitle.builder().id(1L).code("MASTER").name("Thạc sĩ").abbreviation("ThS.").build();
        when(academicTitleRepository.findByText(anyString())).thenReturn(Optional.of(importTitle));
        Teacher teacher1 = createTeacher(10L, "gv1@tlu.edu.vn", "GV01", true);
        Teacher teacher2 = createTeacher(20L, "gv2@tlu.edu.vn", "GV02", true);

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(teacherRepository.findByEmail("gv1@tlu.edu.vn")).thenReturn(Optional.of(teacher1));
        when(teacherRepository.findByEmail("gv2@tlu.edu.vn")).thenReturn(Optional.of(teacher2));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(eq(1L), anyLong()))
                .thenReturn(Optional.empty());

        List<List<String>> rows = List.of(
                List.of("1", "GV01", "Nguyễn Văn A", "gv1@tlu.edu.vn", "12", "ThS."),
                List.of("2", "GV02", "Trần Thị B", "gv2@tlu.edu.vn", "8", "ThS.")
        );
        MockMultipartFile file = createExcelFile("danh_sach_gvhd.xlsx", rows);

        TeacherImportResponse response = advisorService.importAdvisorsExcel("1", file);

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

        assertThatThrownBy(() -> advisorService.importAdvisorsExcel("1", invalidFile))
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
        AcademicTitle importTitle = AcademicTitle.builder().id(1L).code("MASTER").name("Thạc sĩ").abbreviation("ThS.").build();
        when(academicTitleRepository.findByText(anyString())).thenReturn(Optional.of(importTitle));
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
                List.of("1", "GV01", "Nguyễn Văn A", "gv1@tlu.edu.vn", "10", "ThS."),
                List.of("2", "GV99", "TS. Trần Văn Mới", "newgv@tlu.edu.vn", "15", "ThS."),
                List.of("3", "GV02", "Lê Thị C", "gv2@tlu.edu.vn", "10", "ThS."),
                List.of("4", "GV03", "Lỗi Email", "email-sai-dinh-dang", "10", "ThS.")
        );
        MockMultipartFile file = createExcelFile("danh_sach_mixed.xlsx", rows);

        TeacherImportResponse response = advisorService.importAdvisorsExcel("1", file);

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
        verify(teacherRepository).save(argThat((Teacher t) -> "GV99".equals(t.getTeacherCode())));
    }

    // =========================================================================
    // 9. getAdvisorTitleQuotas_default_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC009", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "DB chưa có cấu hình hạn mức",
            input = "semesterId = null",
            returns = "4 cấu hình mặc định (ThS 5-3, TS 7-4, PGS.TS 8-5, GS.TS 10-6)")
    void getAdvisorTitleQuotas_default_success() {
        when(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).thenReturn(Collections.emptyList());

        List<AdvisorTitleQuotaDTO> quotas = advisorService.getAdvisorTitleQuotas((String) null);

        assertThat(quotas).hasSize(4);
        assertThat(quotas.get(0).getAcademicTitle()).isEqualTo("ThS.");
        assertThat(quotas.get(0).getInternalQuota()).isNull();
        assertThat(quotas.get(0).getExternalQuota()).isNull();

        assertThat(quotas.get(1).getAcademicTitle()).isEqualTo("TS.");
        assertThat(quotas.get(1).getInternalQuota()).isNull();
        assertThat(quotas.get(1).getExternalQuota()).isNull();

        assertThat(quotas.get(2).getAcademicTitle()).isEqualTo("PGS.TS.");
        assertThat(quotas.get(2).getInternalQuota()).isNull();
        assertThat(quotas.get(2).getExternalQuota()).isNull();

        assertThat(quotas.get(3).getAcademicTitle()).isEqualTo("GS.TS.");
        assertThat(quotas.get(3).getInternalQuota()).isNull();
        assertThat(quotas.get(3).getExternalQuota()).isNull();
    }

    // =========================================================================
    // 10. saveAdvisorTitleQuotas_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC010", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Cập nhật hạn mức mới",
            input = "Danh sách hạn mức mới cho ThS (6-4)",
            returns = "Lưu thành công vào DB và trả về danh sách cập nhật")
    void saveAdvisorTitleQuotas_success() {
        List<AdvisorTitleQuotaDTO> input = List.of(
                AdvisorTitleQuotaDTO.builder().titleCode("MASTER").titleName("Thạc sĩ").academicTitle("ThS.").internalQuota(6).externalQuota(4).build()
        );

        when(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).thenReturn(Collections.emptyList());

        List<AdvisorTitleQuotaDTO> saved = advisorService.saveAdvisorTitleQuotas((String) null, input);

        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getInternalQuota()).isEqualTo(6);
        assertThat(saved.get(0).getExternalQuota()).isEqualTo(4);
        verify(advisorTitleQuotaRepository).saveAll(any());
    }

    // =========================================================================
    // 11. assignAdvisors_automaticQuotaByTitle_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC011", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Không truyền maxStudentsPerTeacher -> hệ thống tự tính theo chức danh (PGS.TS -> 8)",
            input = "maxStudentsPerTeacher = null, teacher có academicTitle = 'PGS.TS.'",
            returns = "SemesterAdvisor có maxStudents = 8")
    void assignAdvisors_automaticQuotaByTitle_success() {
        Teacher teacher1 = createTeacher(10L, "teacher1@tlu.edu.vn", "GV01", true);
        AcademicTitle pgs = AcademicTitle.builder().id(3L).code("ASSOCIATE_PROFESSOR").name("Phó Giáo sư").abbreviation("PGS.TS.").build();
        teacher1.setAcademicTitle(pgs);

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(teacherRepository.findAllById(List.of(10L))).thenReturn(List.of(teacher1));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherIdIn(eq(1L), anyCollection()))
                .thenReturn(Collections.emptyList());
        AdvisorTitleQuota quotaPgs = AdvisorTitleQuota.builder()
                .id(1L)
                .semester(ongoingSemester)
                .academicTitleRef(pgs)
                .titleCode("ASSOCIATE_PROFESSOR")
                .titleName("PhÃ³ GiÃ¡o sÆ°")
                .academicTitle("PGS.TS.")
                .internalQuota(8)
                .externalQuota(5)
                .build();
        when(advisorTitleQuotaRepository.findBySemesterId(1L)).thenReturn(List.of(quotaPgs));

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L))
                .build();

        advisorService.assignAdvisors("1", request);

        ArgumentCaptor<List<SemesterAdvisor>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterAdvisorRepository).saveAll(captor.capture());

        List<SemesterAdvisor> saved = captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getMaxStudents()).isEqualTo(8); // PGS.TS trong trường = 8
    }

    // =========================================================================
    // 12. assignAdvisors_upcomingSemester_throwsAppException
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC012", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Học kỳ ở trạng thái UPCOMING (chưa diễn ra)",
            input = "semesterId = 2L (UPCOMING)",
            exception = "AppException: SEMESTER_NOT_EDITABLE")
    void assignAdvisors_upcomingSemester_throwsAppException() {
        Semester upcomingSemester = Semester.builder()
                .id(2L)
                .name("Học kỳ 2 năm học 2026-2027")
                .status(SemesterStatus.UPCOMING)
                .build();
        when(semesterRepository.findById(2L)).thenReturn(Optional.of(upcomingSemester));

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L))
                .build();

        assertThatThrownBy(() -> advisorService.assignAdvisors("2", request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).saveAll(any());
    }

    // =========================================================================
    // 13. assignAdvisors_completedSemester_throwsAppException
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC013", method = "assignAdvisors", type = Type.ABNORMAL,
            precondition = "Học kỳ ở trạng thái COMPLETED (đã kết thúc)",
            input = "semesterId = 3L (COMPLETED)",
            exception = "AppException: SEMESTER_NOT_EDITABLE")
    void assignAdvisors_completedSemester_throwsAppException() {
        Semester completedSemester = Semester.builder()
                .id(3L)
                .name("Học kỳ cũ")
                .status(SemesterStatus.COMPLETED)
                .build();
        when(semesterRepository.findById(3L)).thenReturn(Optional.of(completedSemester));

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L))
                .build();

        assertThatThrownBy(() -> advisorService.assignAdvisors("3", request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).saveAll(any());
    }

    // =========================================================================
    // 14. importAdvisorsExcel_upcomingSemester_throwsAppException
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC014", method = "importAdvisorsExcel", type = Type.ABNORMAL,
            precondition = "Import GVHD nhưng học kỳ chưa diễn ra (UPCOMING)",
            input = "semesterId = 2L (UPCOMING)",
            exception = "AppException: SEMESTER_NOT_EDITABLE")
    void importAdvisorsExcel_upcomingSemester_throwsAppException() {
        Semester upcomingSemester = Semester.builder()
                .id(2L)
                .name("Học kỳ 2 năm học 2026-2027")
                .status(SemesterStatus.UPCOMING)
                .build();
        when(semesterRepository.findById(2L)).thenReturn(Optional.of(upcomingSemester));

        MockMultipartFile file = new MockMultipartFile(
                "file", "test.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "dummy".getBytes()
        );

        assertThatThrownBy(() -> advisorService.importAdvisorsExcel("2", file))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SEMESTER_NOT_EDITABLE);

        verify(semesterAdvisorRepository, never()).save(any());
    }
    
    // =========================================================================
    // 15. saveAdvisorTitleQuotas_syncsQuotasToSemesterAdvisors
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC015", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Thiet lap han muc chuc danh cho hoc ky dang dien ra co san GVHD",
            input = "semesterId = '1', quotas = [TS. internal=9], ky 1 co GVHD la TS",
            returns = "Han muc cua GVHD trong ky duoc tu dong cap nhat len 9")
    void saveAdvisorTitleQuotas_syncsQuotasToSemesterAdvisors() {
        AcademicTitle tsTitle = AcademicTitle.builder().id(2L).code("DOCTOR").name("Tiáº¿n sÄ©").abbreviation("TS.").build();
        Teacher teacher = createTeacher(20L, "doctor@tlu.edu.vn", "GV20", true);
        teacher.setAcademicTitle(tsTitle);

        SemesterAdvisor existingAdvisor = SemesterAdvisor.builder()
                .id(100L)
                .semester(ongoingSemester)
                .teacher(teacher)
                .maxStudents(7)
                .build();

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(semesterAdvisorRepository.findAllBySemesterId(1L)).thenReturn(List.of(existingAdvisor));
        when(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(1L)).thenReturn(Collections.emptyList());

        List<AdvisorTitleQuotaDTO> input = List.of(
                AdvisorTitleQuotaDTO.builder()
                        .academicTitleId(2L)
                        .titleCode("DOCTOR")
                        .titleName("Tiáº¿n sÄ©")
                        .academicTitle("TS.")
                        .internalQuota(9)
                        .externalQuota(5)
                        .build()
        );

        List<AdvisorTitleQuotaDTO> result = advisorService.saveAdvisorTitleQuotas("1", input);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInternalQuota()).isEqualTo(9);

        // Kiem tra dong bo han muc vao bang semester_advisor
        ArgumentCaptor<List<SemesterAdvisor>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterAdvisorRepository).saveAll(captor.capture());
        List<SemesterAdvisor> syncedAdvisors = captor.getValue();
        assertThat(syncedAdvisors).hasSize(1);
        assertThat(syncedAdvisors.get(0).getMaxStudents()).isEqualTo(9);
    }

    // =========================================================================
    // 16. getAssignedAdvisors_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC016", method = "getAssignedAdvisors", type = Type.NORMAL,
            precondition = "Lay danh sach GVHD trong ky",
            input = "semesterId = '1', keyword = null",
            returns = "Danh sach SemesterAdvisorResponse")
    void getAssignedAdvisors_success() {
        AcademicTitle pgs = AcademicTitle.builder().id(3L).code("ASSOCIATE_PROFESSOR").name("PhÃ³ GiÃ¡o sÆ°").abbreviation("PGS.TS.").build();
        Teacher teacher = createTeacher(10L, "advisor@tlu.edu.vn", "GV10", true);
        teacher.setAcademicTitle(pgs);

        SemesterAdvisor sa = SemesterAdvisor.builder()
                .id(1L)
                .semester(ongoingSemester)
                .teacher(teacher)
                .maxStudents(8)
                .build();

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(semesterAdvisorRepository.findAllBySemesterId(1L)).thenReturn(List.of(sa));

        List<com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse> result = advisorService.getAssignedAdvisors("1", null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTeacherCode()).isEqualTo("GV10");
        assertThat(result.get(0).getMaxStudents()).isEqualTo(8);
        assertThat(result.get(0).getFullNameWithTitle()).contains("PGS.TS.");
    }

    // =========================================================================
    // 17. assignAdvisors_whenNoQuotaConfigured_leavesMaxStudentsNull
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC017", method = "assignAdvisors", type = Type.NORMAL,
            precondition = "Chua thiet lap han muc chuc danh cho ky",
            input = "maxStudentsPerTeacher = null, ky chua co quota",
            returns = "SemesterAdvisor co maxStudents = han muc mac dinh theo chuc danh (PGS.TS. trong truong = 8)")
    void assignAdvisors_whenNoQuotaConfigured_usesDefaultQuotaByTitle() {
        Teacher teacher1 = createTeacher(10L, "teacher1@tlu.edu.vn", "GV01", true);
        AcademicTitle pgs = AcademicTitle.builder().id(3L).code("ASSOCIATE_PROFESSOR").name("Phó Giáo sư").abbreviation("PGS.TS.").build();
        teacher1.setAcademicTitle(pgs);

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(teacherRepository.findAllById(List.of(10L))).thenReturn(List.of(teacher1));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherIdIn(eq(1L), anyCollection()))
                .thenReturn(Collections.emptyList());
        when(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(1L)).thenReturn(Collections.emptyList());
        when(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).thenReturn(Collections.emptyList());

        AssignAdvisorsRequest request = AssignAdvisorsRequest.builder()
                .teacherIds(List.of(10L))
                .build();

        advisorService.assignAdvisors("1", request);

        ArgumentCaptor<List<SemesterAdvisor>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterAdvisorRepository).saveAll(captor.capture());

        List<SemesterAdvisor> saved = captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getMaxStudents()).isEqualTo(8);
    }

    // =========================================================================
    // 18. getAdvisorTitleQuotas_whenNoQuotasConfigured_returnsNullQuotas
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC018", method = "getAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "Ky chua thiet lap han muc theo chuc danh",
            input = "semesterId = '1'",
            returns = "Danh sach chuc danh voi internalQuota va externalQuota deu la null")
    void getAdvisorTitleQuotas_whenNoQuotasConfigured_returnsNullQuotas() {
        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(advisorTitleQuotaRepository.findBySemesterIdAndMajorIsNull(1L)).thenReturn(Collections.emptyList());
        when(advisorTitleQuotaRepository.findBySemesterIsNullAndMajorIsNull()).thenReturn(Collections.emptyList());

        List<AdvisorTitleQuotaDTO> result = advisorService.getAdvisorTitleQuotas("1");

        assertThat(result).isNotEmpty();
        assertThat(result).allMatch(q -> q.getInternalQuota() == null && q.getExternalQuota() == null);
    }

    // =========================================================================
    // 19. updateAdvisorQuota_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC019", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "Giang vien da co trong danh sach GVHD hoc ky",
            input = "semesterId = '1', teacherId = '10', maxStudents = 12",
            returns = "Cap nhat thanh cong maxStudents = 12")
    void updateAdvisorQuota_success() {
        Teacher teacher = createTeacher(10L, "advisor10@tlu.edu.vn", "GV10", true);
        SemesterAdvisor sa = SemesterAdvisor.builder()
                .id(50L)
                .semester(ongoingSemester)
                .teacher(teacher)
                .maxStudents(8)
                .build();

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(semesterAdvisorRepository.findById(10L)).thenReturn(Optional.empty());
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, 10L)).thenReturn(Optional.of(sa));
        when(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse result =
                advisorService.updateAdvisorQuota("1", "10", 12);

        assertThat(result).isNotNull();
        assertThat(result.getMaxStudents()).isEqualTo(12);
        assertThat(sa.getMaxStudents()).isEqualTo(12);
        verify(semesterAdvisorRepository).save(sa);
    }

    // =========================================================================
    // 20. saveAdvisorTitleQuotas_hodScope_syncsOnlyAdvisorsOfThatMajor
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC020", method = "saveAdvisorTitleQuotas", type = Type.NORMAL,
            precondition = "TBM nganh 1 luu han muc chuc danh, trong ky co GV nganh 1 va GV nganh 2",
            input = "TBM scope nganh 1, quotas = [TS. internal=10]",
            returns = "Chi dong bo han muc cho GV thuoc nganh 1, GV nganh 2 khong doi")
    void saveAdvisorTitleQuotas_hodScope_syncsOnlyAdvisorsOfThatMajor() {
        Major major1 = Major.builder().id(1L).code("KTPM").name("Kỹ thuật phần mềm").build();
        Major major2 = Major.builder().id(2L).code("HTTT").name("Hệ thống thông tin").build();

        AcademicTitle tsTitle = AcademicTitle.builder().id(2L).code("DOCTOR").name("Tiến sĩ").abbreviation("TS.").build();

        Teacher teacher1 = createTeacher(21L, "gv1@tlu.edu.vn", "GV21", true);
        teacher1.setMajor(major1);
        teacher1.setAcademicTitle(tsTitle);

        Teacher teacher2 = createTeacher(22L, "gv2@tlu.edu.vn", "GV22", true);
        teacher2.setMajor(major2);
        teacher2.setAcademicTitle(tsTitle);

        SemesterAdvisor sa1 = SemesterAdvisor.builder()
                .id(101L)
                .semester(ongoingSemester)
                .teacher(teacher1)
                .maxStudents(5)
                .build();

        SemesterAdvisor sa2 = SemesterAdvisor.builder()
                .id(102L)
                .semester(ongoingSemester)
                .teacher(teacher2)
                .maxStudents(5)
                .build();

        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(majorRepository.findById(1L)).thenReturn(Optional.of(major1));
        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(semesterAdvisorRepository.findAllBySemesterId(1L)).thenReturn(List.of(sa1, sa2));
        when(academicTitleRepository.findAll()).thenReturn(List.of(tsTitle));
        when(advisorTitleQuotaRepository.findBySemesterIdAndMajorId(1L, 1L)).thenReturn(Collections.emptyList());

        List<AdvisorTitleQuotaDTO> input = List.of(
                AdvisorTitleQuotaDTO.builder()
                        .academicTitleId(2L)
                        .titleCode("DOCTOR")
                        .titleName("Tiến sĩ")
                        .academicTitle("TS.")
                        .internalQuota(10)
                        .externalQuota(5)
                        .build()
        );

        List<AdvisorTitleQuotaDTO> result = advisorService.saveAdvisorTitleQuotas("1", input);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInternalQuota()).isEqualTo(10);

        ArgumentCaptor<List<SemesterAdvisor>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterAdvisorRepository).saveAll(captor.capture());
        List<SemesterAdvisor> synced = captor.getValue();
        // Chỉ đồng bộ cho giáo viên thuộc ngành 1 (sa1)
        assertThat(synced).hasSize(1);
        assertThat(synced.get(0).getId()).isEqualTo(101L);
        assertThat(synced.get(0).getMaxStudents()).isEqualTo(10);
        // Giáo viên ngành 2 (sa2) giữ nguyên
        assertThat(sa2.getMaxStudents()).isEqualTo(5);
    }

    // =========================================================================
    // 21. updateAdvisorQuota_otherMajorTeacher_success
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC021", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "TBM nganh 1 sua han muc cho GV thuoc nganh 2",
            input = "TBM scope nganh 1, teacher thuoc nganh 2",
            returns = "Cho phep cap nhat han muc cho GV khac nganh thanh cong")
    void updateAdvisorQuota_otherMajorTeacher_success() {
        Major major2 = Major.builder().id(2L).code("HTTT").name("Hệ thống thông tin").build();
        Teacher teacher2 = createTeacher(30L, "other@tlu.edu.vn", "GV30", true);
        teacher2.setMajor(major2);

        SemesterAdvisor sa2 = SemesterAdvisor.builder()
                .id(200L)
                .semester(ongoingSemester)
                .teacher(teacher2)
                .maxStudents(5)
                .build();

        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(semesterAdvisorRepository.findById(30L)).thenReturn(Optional.empty());
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, 30L)).thenReturn(Optional.of(sa2));
        when(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = advisorService.updateAdvisorQuota("1", "30", 15);
        assertThat(response).isNotNull();
        assertThat(sa2.getMaxStudents()).isEqualTo(15);
    }

    // =========================================================================
    // 22. updateAdvisorQuota_quotaFull_triggersAutoReject
    // =========================================================================

    @Test
    @UnitTestCase(id = "UTC022", method = "updateAdvisorQuota", type = Type.NORMAL,
            precondition = "TBM giam han muc maxStudents xuong bang so luong SV giang vien dang huong dan",
            input = "semesterId = '1', teacherId = '10', maxStudents = 5 (bang currentStudents = 5)",
            returns = "Cap nhat thanh cong va tu dong kich hoat autoRejectPendingForLecturerWhenQuotaFull")
    void updateAdvisorQuota_quotaFull_triggersAutoReject() {
        Teacher teacher = createTeacher(10L, "advisor10@tlu.edu.vn", "GV10", true);
        SemesterAdvisor sa = SemesterAdvisor.builder()
                .id(50L)
                .semester(ongoingSemester)
                .teacher(teacher)
                .maxStudents(8)
                .build();

        when(semesterRepository.findById(1L)).thenReturn(Optional.of(ongoingSemester));
        when(semesterAdvisorRepository.findById(10L)).thenReturn(Optional.empty());
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, 10L)).thenReturn(Optional.of(sa));
        when(semesterAdvisorRepository.save(any(SemesterAdvisor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(advisorRegistrationService.countUsedQuotaByLecturer(1L, 10L)).thenReturn(5L);

        var result = advisorService.updateAdvisorQuota("1", "10", 5);

        assertThat(result).isNotNull();
        assertThat(result.getMaxStudents()).isEqualTo(5);
        verify(advisorRegistrationService).autoRejectPendingForLecturerWhenQuotaFull(1L, 10L);
    }
}

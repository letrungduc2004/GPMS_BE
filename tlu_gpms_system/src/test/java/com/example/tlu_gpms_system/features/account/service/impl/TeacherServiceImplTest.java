package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeacherServiceImplTest {

    private static final String[] HEADER = {"Mã giảng viên", "Họ và tên đệm", "Tên", "Email", "Số điện thoại", "Đơn vị công tác", "Ngành", "Học vị / Học hàm"};

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private MajorService majorService;

    @Mock
    private SemesterService semesterService;

    @Mock
    private MajorScopeResolver majorScopeResolver;

    @Mock
    private SemesterAdvisorRepository semesterAdvisorRepository;

    @Mock
    private AcademicTitleRepository academicTitleRepository;

    @InjectMocks
    private TeacherServiceImpl teacherService;

    private Major ktpmMajor;
    private Major cnthMajor;
    private Role lecturerRole;
    private AcademicTitle ths;
    private AcademicTitle ts;
    private AcademicTitle pgs;
    private AcademicTitle gs;

    @BeforeEach
    void setUp() {
        ktpmMajor = Major.builder().id(1L).code("7480103").name("Kỹ thuật phần mềm").build();
        cnthMajor = Major.builder().id(2L).code("7480201").name("Công nghệ thông tin").build();
        lecturerRole = new Role();
        lecturerRole.setName("LECTURER");

        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.allMajors());

        ths = AcademicTitle.builder().id(1L).code("MASTER").name("Thạc sĩ").abbreviation("ThS.").sortOrder(1).build();
        ts = AcademicTitle.builder().id(2L).code("DOCTOR").name("Tiến sĩ").abbreviation("TS.").sortOrder(2).build();
        pgs = AcademicTitle.builder().id(3L).code("ASSOCIATE_PROFESSOR").name("Phó Giáo sư").abbreviation("PGS.TS.").sortOrder(3).build();
        gs = AcademicTitle.builder().id(4L).code("PROFESSOR").name("Giáo sư").abbreviation("GS.TS.").sortOrder(4).build();
        lenient().when(academicTitleRepository.findAll()).thenReturn(List.of(ths, ts, pgs, gs));
    }

    private MockMultipartFile buildExcel(List<String[]> dataRows) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Giáo viên");
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADER.length; i++) {
                headerRow.createCell(i).setCellValue(HEADER[i]);
            }
            int rowIdx = 1;
            for (String[] data : dataRows) {
                Row row = sheet.createRow(rowIdx++);
                for (int i = 0; i < data.length; i++) {
                    row.createCell(i).setCellValue(data[i]);
                }
            }
            workbook.write(out);
            return new MockMultipartFile(
                    "file", "teachers.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    out.toByteArray()
            );
        }
    }

    // ================================= THÊM THỦ CÔNG =================================
    @Test
    @DisplayName("Thêm thủ công GV trong trường thành công: tạo mới Account (LECTURER, status=true) và Teacher")
    void createTeacher_internal_success() {
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(Collections.emptyList());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(Collections.emptyList());
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .academicTitle("ThS.")
                .email("an.nv@tlu.edu.vn")
                .phone("0987654321")
                .organization("Trường Đại học Thủy lợi")
                .major("Kỹ thuật phần mềm")
                .build();

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm giáo viên thành công");

        ArgumentCaptor<List<Account>> accCaptor = ArgumentCaptor.forClass(List.class);
        verify(accountRepository).saveAll(accCaptor.capture());
        Account savedAccount = accCaptor.getValue().get(0);
        assertThat(savedAccount.getEmail()).isEqualTo("an.nv@tlu.edu.vn");
        assertThat(savedAccount.getFirstName()).isEqualTo("Nguyễn Văn");
        assertThat(savedAccount.getLastName()).isEqualTo("An");
        assertThat(savedAccount.getPhone()).isEqualTo("0987654321");
        assertThat(savedAccount.getStatus()).isTrue();

        ArgumentCaptor<List<Teacher>> teacherCaptor = ArgumentCaptor.forClass(List.class);
        verify(teacherRepository).saveAll(teacherCaptor.capture());
        Teacher savedTeacher = teacherCaptor.getValue().get(0);
        assertThat(savedTeacher.getOrganization()).isEqualTo("Trường Đại học Thủy lợi");
        assertThat(savedTeacher.getMajor()).isEqualTo(ktpmMajor);
        assertThat(savedTeacher.getAcademicTitle()).isEqualTo(ths);
    }

    @Test
    @DisplayName("Thêm thủ công GV ngoài trường thành công: organization là cơ quan ngoài, major là null")
    void createTeacher_external_success() {
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(Collections.emptyList());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(Collections.emptyList());
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Trần")
                .lastName("Bình")
                .academicTitle("TS.")
                .email("binh.tran@gmail.com")
                .phone("0912345678")
                .organization("Công ty FPT Software")
                .major(null)
                .build();

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).isEqualTo("Thêm giáo viên thành công");

        ArgumentCaptor<List<Teacher>> teacherCaptor = ArgumentCaptor.forClass(List.class);
        verify(teacherRepository).saveAll(teacherCaptor.capture());
        Teacher savedTeacher = teacherCaptor.getValue().get(0);
        assertThat(savedTeacher.getOrganization()).isEqualTo("Công ty FPT Software");
        assertThat(savedTeacher.getMajor()).isNull();
        assertThat(savedTeacher.getAcademicTitle()).isEqualTo(ts);
    }

    @Test
    @DisplayName("TBM thêm thủ công GV ngoài ngành phụ trách: ném MAJOR_NOT_IN_SCOPE")
    void createTeacher_tbm_outOfScope_throwsAppException() {
        // TBM chỉ phụ trách ngành KTPM (id = 1)
        when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));

        // Request tạo GV ngành CNTH (id = 2)
        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Lê")
                .lastName("Cúc")
                .academicTitle("TS.")
                .email("cuc.le@tlu.edu.vn")
                .phone("0988888888")
                .organization("Trường Đại học Thủy lợi")
                .major("Công nghệ thông tin")
                .build();

        assertThatThrownBy(() -> teacherService.createTeacher(request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MAJOR_NOT_IN_SCOPE);
    }

    @Test
    @DisplayName("TBM thêm thủ công GV ngoài trường: thành công")
    void createTeacher_tbm_externalTeacher_success() {
        when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Dương")
                .lastName("Hà")
                .academicTitle("TS.")
                .email("hhduong2305@gmail.com")
                .phone("0975770282")
                .organization("Trường đại học FPT")
                .major("")
                .build();

        TeacherCreationResult result = teacherService.createTeacher(request);
        assertThat(result.getCode()).isEqualTo(1000);
    }

    @Test
    @DisplayName("Lấy ngành phụ trách của TBM: trả về đúng ngành trong scope")
    void getManagedMajor_tbm_returnsMajor() {
        when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));

        var res = teacherService.getManagedMajor();
        assertThat(res).isNotNull();
        assertThat(res.getName()).isEqualTo(ktpmMajor.getName());
    }

    @Test
    @DisplayName("Lấy ngành phụ trách của Admin: trả về null vì Admin quản lý tất cả")
    void getManagedMajor_admin_returnsNull() {
        when(majorScopeResolver.current()).thenReturn(MajorScope.allMajors());

        var res = teacherService.getManagedMajor();
        assertThat(res).isNull();
    }

    @Test
    @DisplayName("Thêm thủ công nhưng giáo viên đang hoạt động sẵn: trả mã 1100 báo vàng")
    void createTeacher_alreadyActive_warning() {
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        Account existingAccount = Account.builder()
                .id(10L)
                .email("an.nv@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .phone("0987654321")
                .status(true)
                .build();
        Teacher existingTeacher = Teacher.builder()
                .id(100L)
                .account(existingAccount)
                .organization("Trường Đại học Thủy lợi")
                .major(ktpmMajor)
                .academicTitle(ths)
                .build();

        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(existingAccount));
        when(teacherRepository.findAllByAccountIdIn(anyCollection())).thenReturn(List.of(existingTeacher));
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(List.of(existingAccount));
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .academicTitle("ThS.")
                .email("an.nv@tlu.edu.vn")
                .phone("0987654321")
                .organization("Trường Đại học Thủy lợi")
                .major("Kỹ thuật phần mềm")
                .build();

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(ErrorCode.TEACHER_ALREADY_ACTIVE.getCode());
        assertThat(result.getMessage()).isEqualTo(ErrorCode.TEACHER_ALREADY_ACTIVE.getMessage());
        verify(accountRepository, never()).saveAll(any());
        verify(teacherRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Thêm thủ công GV đã bị tắt: kích hoạt lại và cập nhật thông tin mềm")
    void createTeacher_inactive_reactivatedAndUpdated() {
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        Account existingAccount = Account.builder()
                .id(10L)
                .email("an.nv@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .phone("0987654321")
                .status(false) // Bị tắt
                .build();
        Teacher existingTeacher = Teacher.builder()
                .id(100L)
                .account(existingAccount)
                .organization("Trường Đại học Thủy lợi")
                .major(ktpmMajor)
                .academicTitle(ths)
                .build();

        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(List.of(existingAccount));
        when(teacherRepository.findAllByAccountIdIn(anyCollection())).thenReturn(List.of(existingTeacher));
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(List.of(existingAccount));
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationRequest request = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .academicTitle("ThS.")
                .email("an.nv@tlu.edu.vn")
                .phone("0988888888") // Đổi SĐT mới
                .organization("Trường Đại học Thủy lợi")
                .major("Kỹ thuật phần mềm")
                .build();

        TeacherCreationResult result = teacherService.createTeacher(request);

        assertThat(result.getCode()).isEqualTo(1000);
        assertThat(result.getMessage()).contains("Đã kích hoạt lại");
        assertThat(result.getMessage()).contains("Số điện thoại");
        assertThat(existingAccount.getStatus()).isTrue();
        assertThat(existingAccount.getPhone()).isEqualTo("0988888888");
        verify(accountRepository).saveAll(any());
        verify(teacherRepository).saveAll(any());
    }

    // ================================= IMPORT EXCEL =================================
    @Test
    @DisplayName("Import Excel thành công danh sách giáo viên: partial import và thống kê chính xác")
    void importTeachers_success() throws IOException {
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(Collections.emptyList());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(Collections.emptyList());
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        List<String[]> dataRows = List.of(
                new String[]{"GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0987654321", "Trường Đại học Thủy lợi", "Kỹ thuật phần mềm", "ThS."},
                new String[]{"GV002", "Trần", "Bình", "binh.tran@gmail.com", "0912345678", "FPT Software", "", "TS."}
        );
        MockMultipartFile file = buildExcel(dataRows);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getSuccessCount()).isEqualTo(2);
        assertThat(response.getErrorCount()).isEqualTo(0);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(1).getStatus()).isEqualTo(RowImportStatus.SUCCESS);

        verify(accountRepository).saveAll(any());
        verify(teacherRepository).saveAll(any());
    }

    @Test
    @DisplayName("TBM import file Excel: dòng thuộc ngành phụ trách hoặc ngoài trường SUCCESS, dòng ngoài ngành ERROR")
    void importTeachers_tbm_scopeCheck() throws IOException {
        // TBM chỉ phụ trách ngành KTPM (id = 1)
        when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(Collections.emptyList());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(Collections.emptyList());
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        List<String[]> dataRows = List.of(
                // Dòng 1: Ngành KTPM (thuộc scope TBM) -> Hợp lệ
                new String[]{"GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0987654321", "Trường Đại học Thủy lợi", "Kỹ thuật phần mềm", "ThS."},
                // Dòng 2: Ngành CNTH (ngoài scope TBM) -> Bị chặn
                new String[]{"GV002", "Lê Thị", "Cúc", "cuc.lt@tlu.edu.vn", "0988888888", "Trường Đại học Thủy lợi", "Công nghệ thông tin", "TS."},
                // Dòng 3: GV ngoài trường -> TBM được phép import
                new String[]{"GV003", "Hoàng", "Dũng", "dung.h@gmail.com", "0977777777", "FPT Software", "", "TS."}
        );
        MockMultipartFile file = buildExcel(dataRows);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getTotalRows()).isEqualTo(3);
        assertThat(response.getSuccessCount()).isEqualTo(2);
        assertThat(response.getErrorCount()).isEqualTo(1);

        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
        assertThat(response.getRowResults().get(1).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(1).getMessage()).isEqualTo(ErrorCode.MAJOR_NOT_IN_SCOPE.getMessage());
        assertThat(response.getRowResults().get(2).getStatus()).isEqualTo(RowImportStatus.SUCCESS);
    }

    @Test
    @DisplayName("Import Excel trùng email trong chính file: báo lỗi EMAIL_DUPLICATED_IN_FILE")
    void importTeachers_duplicateEmailInFile() throws IOException {
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));

        List<String[]> dataRows = List.of(
                new String[]{"GV001", "Nguyễn Văn", "An", "an.nv@tlu.edu.vn", "0987654321", "Trường Đại học Thủy lợi", "Kỹ thuật phần mềm", "ThS."},
                new String[]{"GV002", "Lê Văn", "An", "an.nv@tlu.edu.vn", "0987654322", "Trường Đại học Thủy lợi", "Kỹ thuật phần mềm", "ThS."}
        );
        MockMultipartFile file = buildExcel(dataRows);

        TeacherImportResponse response = teacherService.importTeachers(file);

        assertThat(response.getTotalRows()).isEqualTo(2);
        assertThat(response.getErrorCount()).isEqualTo(2);
        assertThat(response.getRowResults().get(0).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(0).getMessage()).isEqualTo(ErrorCode.EMAIL_DUPLICATED_IN_FILE.getMessage());
        assertThat(response.getRowResults().get(1).getStatus()).isEqualTo(RowImportStatus.ERROR);
        assertThat(response.getRowResults().get(1).getMessage()).isEqualTo(ErrorCode.EMAIL_DUPLICATED_IN_FILE.getMessage());
    }

    // ================================= QUẢN LÝ DANH SÁCH GIẢNG VIÊN (GET ALL TEACHERS) =================================
    @Test
    @DisplayName("Lấy danh sách giảng viên quản lý (getAllTeachers) có phân trang và lọc theo đơn vị/ngành")
    void getAllTeachers_success() {
        UUID semesterUuid = UUID.randomUUID();
        Semester semester = Semester.builder().id(10L).publicId(semesterUuid).build();
        when(semesterService.getSemesterEntity(semesterUuid)).thenReturn(semester);

        Account acc1 = Account.builder().id(1L).email("gv1@tlu.edu.vn").firstName("Trần Quốc").lastName("Bảo").status(true).build();
        Teacher t1 = Teacher.builder().id(101L).account(acc1).organization("Trường Đại học Thủy lợi").major(ktpmMajor).build();

        Account acc2 = Account.builder().id(2L).email("gv2@tlu.edu.vn").firstName("Vũ Thị").lastName("Lan").status(true).build();
        Teacher t2 = Teacher.builder().id(102L).account(acc2).organization("Trường Đại học Thủy lợi").major(ktpmMajor).build();

        Pageable pageable = PageRequest.of(0, 15);
        Page<Teacher> mockPage = new PageImpl<>(List.of(t1, t2), pageable, 2);

        when(teacherRepository.findAllTeachers(eq(10L), eq("Bảo"), isNull(), eq("INTERNAL"), isNull(), eq(true), anyCollection(), any(Pageable.class)))
                .thenReturn(mockPage);

        // Giả sử GV 101 đã là GVHD trong kỳ 10, GV 102 chưa
        com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor sa =
                com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor.builder()
                        .teacher(t1)
                        .semester(semester)
                        .build();
        when(semesterAdvisorRepository.findAllBySemesterId(10L)).thenReturn(List.of(sa));

        Page<TeacherResponse> result = teacherService.getAllTeachers(semesterUuid, "Bảo", null, "Trong trường", null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Trần Quốc Bảo");
        assertThat(result.getContent().get(0).getIsAssigned()).isTrue();
        assertThat(result.getContent().get(0).getAssignmentStatus()).isEqualTo("Đã phân công");

        assertThat(result.getContent().get(1).getName()).isEqualTo("Vũ Thị Lan");
        assertThat(result.getContent().get(1).getIsAssigned()).isFalse();
        assertThat(result.getContent().get(1).getAssignmentStatus()).isEqualTo("Chưa phân công");
    }

    // ================================= LẤY GV KHẢ DỤNG (AVAILABLE TEACHERS) =================================
    @Test
    @DisplayName("Lấy danh sách GV khả dụng truyền semesterId: lọc đúng giảng viên")
    void getAvailableTeachers_withSemesterId_success() {
        UUID semesterUuid = UUID.randomUUID();
        Semester semester = Semester.builder().id(10L).publicId(semesterUuid).build();
        when(semesterService.getSemesterEntity(semesterUuid)).thenReturn(semester);

        Account acc = Account.builder()
                .id(1L)
                .email("gv1@tlu.edu.vn")
                .firstName("Lê Văn")
                .lastName("C")
                .status(true)
                .build();
        Teacher teacher = Teacher.builder()
                .id(100L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV100")
                .organization("Trường Đại học Thủy lợi")
                .major(ktpmMajor)
                .account(acc)
                .build();

        when(teacherRepository.findAvailableTeachersForSemester(10L)).thenReturn(List.of(teacher));

        List<TeacherResponse> result = teacherService.getAvailableTeachers(semesterUuid, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(100L);
        assertThat(result.get(0).getName()).isEqualTo("Lê Văn C");
        assertThat(result.get(0).getEmail()).isEqualTo("gv1@tlu.edu.vn");
    }

    @Test
    @DisplayName("Lấy danh sách GV khả dụng không truyền semesterId: tự động lấy học kỳ hiện tại")
    void getAvailableTeachers_withoutSemesterId_success() {
        Semester semester = Semester.builder().id(15L).publicId(UUID.randomUUID()).build();
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.of(semester));

        Account acc = Account.builder()
                .id(1L)
                .email("gv1@tlu.edu.vn")
                .firstName("Lê Văn")
                .lastName("C")
                .status(true)
                .build();
        Teacher teacher = Teacher.builder()
                .id(100L)
                .publicId(UUID.randomUUID())
                .teacherCode("GV100")
                .organization("Trường Đại học Thủy lợi")
                .account(acc)
                .build();

        when(teacherRepository.findAvailableTeachersForSemester(15L)).thenReturn(List.of(teacher));

        List<TeacherResponse> result = teacherService.getAvailableTeachers((UUID) null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Lê Văn C");
        verify(teacherRepository).findAvailableTeachersForSemester(15L);
    }

    @Test
    @DisplayName("Lấy danh sách GV khả dụng nhưng không có học kỳ hiện tại: ném SEMESTER_NOT_FOUND")
    void getAvailableTeachers_currentSemesterNotFound_throwsException() {
        when(semesterService.findCurrentSemesterEntity()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getAvailableTeachers((UUID) null, null))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.SEMESTER_NOT_FOUND);
    }

    @Test
    @DisplayName("Thêm giáo viên thủ công kèm học vị/học hàm -> lưu thành công academicTitle")
    void createTeacher_withAcademicTitle_savesTitle() {
        TeacherCreationRequest req = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Trần Quốc")
                .lastName("Bảo")
                .academicTitle("PGS.TS.")
                .email("bao.tq@tlu.edu.vn")
                .phone("0912345678")
                .organization("Trường Đại học Thủy lợi")
                .major("Kỹ thuật phần mềm")
                .build();

        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor));
        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(Collections.emptyList());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(Collections.emptyList());
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationResult result = teacherService.createTeacher(req);

        assertThat(result.getCode()).isEqualTo(1000);

        ArgumentCaptor<List<Teacher>> captor = ArgumentCaptor.forClass(List.class);
        verify(teacherRepository).saveAll(captor.capture());
        Teacher saved = captor.getValue().get(0);
        assertThat(saved.getAcademicTitleString()).isEqualTo("PGS.TS.");
    }

    @Test
    @DisplayName("TBM thêm giảng viên nhưng để trống ngành -> tự động gán ngành của TBM")
    void createTeacher_tbmRole_autoAssignsTbmMajor() {
        when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        when(majorService.getAllMajorEntities()).thenReturn(List.of(ktpmMajor, cnthMajor));

        TeacherCreationRequest req = TeacherCreationRequest.builder()
                .teacherCode("GV001")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .academicTitle("TS.")
                .email("an.nv@tlu.edu.vn")
                .phone("0912345679")
                .organization("Trường Đại học Thủy lợi")
                .major(null)
                .build();

        when(accountRepository.findAllByEmailIn(anyCollection())).thenReturn(Collections.emptyList());
        when(accountRepository.findAllByPhoneIn(anyCollection())).thenReturn(Collections.emptyList());
        when(roleRepository.findById("LECTURER")).thenReturn(Optional.of(lecturerRole));

        TeacherCreationResult result = teacherService.createTeacher(req);

        assertThat(result.getCode()).isEqualTo(1000);

        ArgumentCaptor<List<Teacher>> captor = ArgumentCaptor.forClass(List.class);
        verify(teacherRepository).saveAll(captor.capture());
        Teacher saved = captor.getValue().get(0);
        assertThat(saved.getMajor()).isEqualTo(ktpmMajor);
        assertThat(saved.getAcademicTitleString()).isEqualTo("TS.");
    }
}

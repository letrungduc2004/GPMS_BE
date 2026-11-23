package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Sinh viên đăng ký giảng viên hướng dẫn",
        sheet = "DangKyGVHD",
        requirement = "Kiểm tra tính năng sinh viên đăng ký và cập nhật đơn đăng ký giảng viên hướng dẫn (vai trò Sinh viên)",
        description = "Kiểm tra xem tổng quan, lịch sử, danh sách giảng viên còn chỉ tiêu, tạo đơn, cập nhật đơn đăng ký GVHD và phân quyền truy cập",
        precondition = "Có học kỳ đang diễn ra; sinh viên có đề tài ở giai đoạn đăng ký GVHD; các giảng viên hướng dẫn đã được phân công chỉ tiêu trong kỳ"
)
class DangKyGVHDIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private MajorRepository majorRepository;

    @Autowired
    private AcademicTitleRepository academicTitleRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterAdvisorRepository semesterAdvisorRepository;

    @Autowired
    private DeadlineTemplateRepository deadlineTemplateRepository;

    @Autowired
    private SemesterDeadlineRepository semesterDeadlineRepository;

    @Autowired
    private ThesisTopicRepository thesisTopicRepository;

    @Autowired
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    private Semester ongoingSemester;
    private SemesterDeadline openDeadline;
    private Student student;
    private ThesisTopic studentTopic;
    private Teacher teacher1;
    private Teacher teacher2;
    private Teacher teacher3Full;
    private SemesterAdvisor advisor1;
    private SemesterAdvisor advisor2;
    private SemesterAdvisor advisor3Full;

    private Cookie studentCookie;
    private Cookie supervisorCookie;
    private Cookie hodCookie;

    @BeforeEach
    void setUp() {
        List<Semester> ongoingList = semesterRepository.findAll().stream()
                .filter(s -> s.calculateStatus() == SemesterStatus.ONGOING)
                .toList();

        if (ongoingList.size() == 1) {
            ongoingSemester = ongoingList.get(0);
            ongoingSemester.setIsAdvisorAssignmentLocked(false);
            ongoingSemester = semesterRepository.save(ongoingSemester);
        } else {
            // Đảm bảo chỉ có đúng 1 học kỳ đang diễn ra trong transaction test
            for (Semester s : ongoingList) {
                s.setStartDate(LocalDate.now().minusYears(2));
                s.setEndDate(LocalDate.now().minusYears(1));
                s.setStatus(SemesterStatus.COMPLETED);
                semesterRepository.save(s);
            }
            ongoingSemester = Semester.builder()
                    .name("Học kỳ Kiểm thử ITC 2026-2027")
                    .academicYear("2026-2027")
                    .term("Học kỳ 1")
                    .startDate(LocalDate.now().minusMonths(1))
                    .endDate(LocalDate.now().plusMonths(3))
                    .status(SemesterStatus.ONGOING)
                    .isAdvisorAssignmentLocked(false)
                    .build();
            ongoingSemester = semesterRepository.save(ongoingSemester);
        }

        DeadlineTemplate dkGvhdTemplate = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.DANG_KY_GVHD)
                .orElseGet(() -> deadlineTemplateRepository.save(
                        DeadlineTemplate.builder()
                                .code(DeadlineCodeConstants.DANG_KY_GVHD)
                                .name("Đăng kí giáo viên hướng dẫn")
                                .stage(DeadlineStage.GIAO_NHAN)
                                .orderIndex(1)
                                .build()
                ));

        List<SemesterDeadline> existingDeadlines = semesterDeadlineRepository
                .findBySemesterIdAndTemplateCode(ongoingSemester.getId(), DeadlineCodeConstants.DANG_KY_GVHD);
        if (!existingDeadlines.isEmpty()) {
            openDeadline = existingDeadlines.get(0);
        } else {
            openDeadline = SemesterDeadline.builder()
                    .semester(ongoingSemester)
                    .template(dkGvhdTemplate)
                    .build();
        }
        openDeadline.setStartDate(LocalDateTime.now().minusDays(2));
        openDeadline.setEndDate(LocalDateTime.now().plusDays(3));
        openDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        openDeadline = semesterDeadlineRepository.save(openDeadline);

        Major major = majorRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Chưa có ngành học trong hệ thống"));

        AcademicTitle tsTitle = academicTitleRepository.findByAbbreviation("TS.").orElse(null);
        AcademicTitle thsTitle = academicTitleRepository.findByAbbreviation("ThS.").orElse(null);

        Role studentRole = roleRepository.findById("STUDENT").orElseThrow();
        Role supervisorRole = roleRepository.findById("SUPERVISOR").orElseThrow();
        Role hodRole = roleRepository.findById("HEAD_OF_MAJOR").orElseThrow();

        // Xóa dữ liệu test cũ (nếu còn sót từ lần chạy E2E trước) để luôn khởi tạo sạch trong transaction
        for (String code : List.of("9990000101")) {
            studentRepository.findAllByStudentCodeIn(Set.of(code)).forEach(existingStudent -> {
                advisorRegistrationRepository.findHistoryForStudentAndSemester(existingStudent.getId(), ongoingSemester.getId())
                        .forEach(advisorRegistrationRepository::delete);
                thesisTopicRepository.findByStudentIdAndSemesterId(existingStudent.getId(), ongoingSemester.getId())
                        .ifPresent(thesisTopicRepository::delete);
            });
        }
        advisorRegistrationRepository.flush();
        thesisTopicRepository.flush();

        Account studentAccount = accountRepository.findByEmail("itc.mock.sv.9990000101@gmail.com")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email("itc.mock.sv.9990000101@gmail.com")
                        .firstName("Nguyễn Minh")
                        .lastName("Khoa")
                        .phone("0989910101")
                        .status(true)
                        .roles(new HashSet<>(Set.of(studentRole)))
                        .build()));
        studentAccount.setStatus(true);
        studentAccount.setRoles(new HashSet<>(Set.of(studentRole)));
        studentAccount = accountRepository.save(studentAccount);

        Account finalStudentAccount = studentAccount;
        student = studentRepository.findAllByStudentCodeIn(Set.of("9990000101")).stream()
                .findFirst()
                .orElseGet(() -> studentRepository.save(Student.builder()
                        .studentCode("9990000101")
                        .batch("K64")
                        .className("64KTPM99")
                        .major(major)
                        .account(finalStudentAccount)
                        .build()));

        studentTopic = thesisTopicRepository.findByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId())
                .orElseGet(() -> thesisTopicRepository.save(ThesisTopic.builder()
                        .student(student)
                        .semester(ongoingSemester)
                        .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                        .status(TopicStatus.IN_PROGRESS)
                        .build()));
        studentTopic.setCurrentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        studentTopic.setStatus(TopicStatus.IN_PROGRESS);
        studentTopic.setLecturer(null);
        studentTopic.setAdvisorRegistration(null);
        studentTopic = thesisTopicRepository.save(studentTopic);

        teacher1 = upsertTestTeacher("GV999101", "itc.mock.gv.999101@tlu.edu.vn", "Nguyễn Văn", "An", "0989910201", tsTitle, major, supervisorRole);
        advisor1 = upsertSemesterAdvisor(ongoingSemester, teacher1, 5);

        teacher2 = upsertTestTeacher("GV999102", "itc.mock.gv.999102@tlu.edu.vn", "Trần Thị", "Bình", "0989910202", thsTitle, major, supervisorRole);
        advisor2 = upsertSemesterAdvisor(ongoingSemester, teacher2, 5);

        teacher3Full = upsertTestTeacher("GV999103", "itc.mock.gv.999103@tlu.edu.vn", "Lê Hoàng", "Cường", "0989910203", thsTitle, major, supervisorRole);
        advisor3Full = upsertSemesterAdvisor(ongoingSemester, teacher3Full, 0);

        Account hodAccount = accountRepository.findByEmail("itc.mock.hod.999104@tlu.edu.vn")
                .orElseGet(() -> accountRepository.save(Account.builder()
                        .email("itc.mock.hod.999104@tlu.edu.vn")
                        .firstName("Phạm Quốc")
                        .lastName("Hùng")
                        .phone("0989910204")
                        .status(true)
                        .roles(new HashSet<>(Set.of(hodRole)))
                        .build()));

        studentCookie = new Cookie("access_token", authenticationService.createToken(student.getAccount()));
        supervisorCookie = new Cookie("access_token", authenticationService.createToken(teacher1.getAccount()));
        hodCookie = new Cookie("access_token", authenticationService.createToken(hodAccount));
    }

    private Teacher upsertTestTeacher(
            String teacherCode,
            String email,
            String firstName,
            String lastName,
            String phone,
            AcademicTitle title,
            Major major,
            Role supervisorRole
    ) {
        return teacherRepository.findByTeacherCode(teacherCode)
                .map(existing -> {
                    Account acc = existing.getAccount();
                    acc.setFirstName(firstName);
                    acc.setLastName(lastName);
                    acc.setStatus(true);
                    acc.setRoles(new HashSet<>(Set.of(supervisorRole)));
                    accountRepository.save(acc);
                    existing.setAcademicTitle(title);
                    existing.setMajor(major);
                    existing.setOrganization("Trường Đại học Thủy lợi");
                    return teacherRepository.save(existing);
                })
                .orElseGet(() -> {
                    Account acc = accountRepository.findByEmail(email)
                            .orElseGet(() -> accountRepository.save(Account.builder()
                                    .email(email)
                                    .firstName(firstName)
                                    .lastName(lastName)
                                    .phone(phone)
                                    .status(true)
                                    .roles(new HashSet<>(Set.of(supervisorRole)))
                                    .build()));
                    return teacherRepository.save(Teacher.builder()
                            .teacherCode(teacherCode)
                            .academicTitle(title)
                            .organization("Trường Đại học Thủy lợi")
                            .major(major)
                            .account(acc)
                            .build());
                });
    }

    private SemesterAdvisor upsertSemesterAdvisor(Semester semester, Teacher teacher, int maxStudents) {
        // Giải phóng các đơn cũ đang chiếm chỉ tiêu của giảng viên test trong transaction để chỉ tiêu đúng như thiết lập
        advisorRegistrationRepository.findAllWithDetailsBySemesterId(semester.getId()).stream()
                .filter(r -> r.getLecturer() != null && teacher.getId().equals(r.getLecturer().getId()))
                .forEach(advisorRegistrationRepository::delete);
        advisorRegistrationRepository.flush();

        SemesterAdvisor sa = semesterAdvisorRepository
                .findBySemesterIdAndTeacherId(semester.getId(), teacher.getId())
                .orElseGet(() -> SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .build());
        sa.setMaxStudents(maxStudents);
        sa.setStatus(ActiveStatus.ACTIVE);
        return semesterAdvisorRepository.save(sa);
    }

    // =========================================================================
    // FUNCTION 1: Xem tổng quan và lịch sử đăng ký GVHD
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "Xem tổng quan và lịch sử đăng ký GVHD",
            description = "Kiểm tra hiển thị tổng quan và lịch sử khi sinh viên chưa có đơn đăng ký trong học kỳ hiện tại đang mở hạn",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Mở màn hình \"Đăng ký GVHD\".",
            expected = "Gọi GET /api/student/advisor-registrations/overview, HTTP 200, code = 1000 (trạng thái hạn OPEN).\n"
                    + "Gọi GET /api/student/advisor-registrations/current, HTTP 200, code = 1000.\n"
                    + "Gọi GET /api/student/advisor-registrations, HTTP 200, code = 1000.\n"
                    + "Thẻ tổng quan hiển thị Giảng viên hướng dẫn \"Chưa có\", Đề tài đăng ký \"Chưa có\", nút \"Tạo đơn đăng ký GVHD\" đang bật.\n"
                    + "Bảng lịch sử hiển thị \"Chưa có đơn đăng ký nào trong học kỳ này.\".\n"
                    + "Sinh viên 9990000101 có đề tài đồ án ở giai đoạn đăng ký GVHD và chưa có đơn đăng ký nào trong học kỳ hiện tại.",
            precondition = "Học kỳ hiện tại đang diễn ra, chưa khóa phân công GVHD, hạn đăng ký GVHD đang mở; sinh viên 9990000101 có đề tài ở giai đoạn đăng ký GVHD và chưa có đơn đăng ký"
    )
    void ITC001_viewOverviewAndHistory_whenOpenAndNoRegistration() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.mentorName").value(nullValue()))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()))
                .andExpect(jsonPath("$.data.isAssignmentLocked").value(false));

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").doesNotExist());

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", empty()));

        assertThat(studentTopic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "Xem tổng quan và lịch sử đăng ký GVHD",
            description = "Kiểm tra nút đăng ký bị khóa khi đợt đăng ký GVHD của học kỳ hiện tại đã hết hạn",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Mở màn hình \"Đăng ký GVHD\" khi thời hạn đăng ký GVHD đã kết thúc.",
            expected = "Gọi GET /api/student/advisor-registrations/overview, HTTP 200, code = 1000 (trạng thái hạn CLOSED).\n"
                    + "Thẻ tổng quan hiển thị trạng thái hạn \"Đã hết hạn\", nút \"Tạo đơn đăng ký GVHD\" bị vô hiệu hóa kèm lý do \"Đã hết thời hạn đăng ký GVHD\".",
            precondition = "Học kỳ hiện tại đang diễn ra, thời hạn đăng ký GVHD đã kết thúc; sinh viên 9990000101 chưa có đơn đăng ký"
    )
    void ITC002_viewOverview_whenDeadlineClosed() throws Exception {
        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        openDeadline.setStatus(DeadlineStatus.COMPLETED);
        semesterDeadlineRepository.save(openDeadline);

        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.deadlineStatus").value("CLOSED"));
    }

    // =========================================================================
    // FUNCTION 2: Xem danh sách giảng viên có thể đăng ký
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "Xem danh sách giảng viên có thể đăng ký",
            description = "Kiểm tra mở hộp thoại đăng ký hiển thị danh sách giảng viên còn chỉ tiêu và tìm kiếm giảng viên theo mã/tên",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Tạo đơn đăng ký GVHD\".\n"
                    + "3. Bấm vào ô \"Chọn giảng viên hướng dẫn\" để mở danh sách và nhập mã giảng viên \"GV999101\" vào ô tìm kiếm.",
            expected = "Gọi GET /api/student/advisor-registrations/advisors, HTTP 200, code = 1000.\n"
                    + "Danh sách hiển thị giảng viên còn chỉ tiêu \"Nguyễn Văn An (GV999101)\" kèm số chỉ tiêu còn lại và số đơn chờ duyệt, không hiển thị giảng viên đã hết chỉ tiêu.",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; giảng viên Nguyễn Văn An (GV999101) còn chỉ tiêu hướng dẫn; giảng viên Lê Hoàng Cường (GV999103) đã hết chỉ tiêu"
    )
    void ITC003_getAvailableAdvisors_returnsOnlyAdvisorsWithRemainingQuota() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[*].teacherCode", hasItem("GV999101")))
                .andExpect(jsonPath("$.data[*].teacherCode", not(hasItem("GV999103"))));
    }

    // =========================================================================
    // FUNCTION 3: Tạo đơn đăng ký GVHD
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra tạo đơn đăng ký GVHD thành công khi chọn giảng viên còn chỉ tiêu và nhập tên đề tài dự kiến",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Tạo đơn đăng ký GVHD\".\n"
                    + "3. Chọn giảng viên \"Nguyễn Văn An (GV999101)\".\n"
                    + "4. Nhập tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp thông minh\" và bấm \"Gửi đăng ký\".",
            expected = "Gọi POST /api/student/advisor-registrations, HTTP 200, code = 1000.\n"
                    + "Hiện thông báo \"Đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Bảng lịch sử có dòng đơn đăng ký giảng viên \"Nguyễn Văn An\", đề tài \"Hệ thống quản lý đồ án tốt nghiệp thông minh\", trạng thái \"Chờ duyệt\" và nút \"Sửa đơn\".\n"
                    + "Nút chính trên thẻ tổng quan đổi thành \"Chỉnh sửa đơn đăng ký\".\n"
                    + "Đơn đăng ký của sinh viên 9990000101 trong học kỳ hiện tại được lưu ở trạng thái PENDING với giảng viên GV999101 và tên đề tài đã nhập.",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; sinh viên 9990000101 đủ điều kiện và chưa có đơn đăng ký; giảng viên Nguyễn Văn An (GV999101) còn chỉ tiêu"
    )
    void ITC004_submitRegistration_withValidLecturerAndTopic_savesPendingRegistration() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Hệ thống quản lý đồ án tốt nghiệp thông minh")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherCode").value("GV999101"))
                .andExpect(jsonPath("$.data.teacherName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống quản lý đồ án tốt nghiệp thông minh"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.statusDescription").value("Chờ duyệt"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(history.get(0).getLecturer().getTeacherCode()).isEqualTo("GV999101");
        assertThat(history.get(0).getTopicName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp thông minh");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra tạo đơn đăng ký GVHD thành công khi sinh viên để trống tên đề tài dự kiến",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Tạo đơn đăng ký GVHD\".\n"
                    + "3. Chọn giảng viên \"Nguyễn Văn An (GV999101)\", để trống ô Tên đề tài và bấm \"Gửi đăng ký\".",
            expected = "Gọi POST /api/student/advisor-registrations với topicName = null, HTTP 200, code = 1000.\n"
                    + "Hiện thông báo \"Đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Bảng lịch sử hiển thị dòng đơn của giảng viên \"Nguyễn Văn An\" với cột Tên đề tài dự kiến là \"Chưa có tên đề tài\" và trạng thái \"Chờ duyệt\".\n"
                    + "Đơn đăng ký của sinh viên 9990000101 trong học kỳ hiện tại được lưu ở trạng thái PENDING với tên đề tài để trống (null).",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; sinh viên 9990000101 đủ điều kiện và chưa có đơn đăng ký; giảng viên Nguyễn Văn An (GV999101) còn chỉ tiêu"
    )
    void ITC005_submitRegistration_withNullTopicName_savesPendingWithNullTopic() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName(null)
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(history.get(0).getTopicName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra giao diện chặn gửi form khi sinh viên chưa chọn giảng viên hướng dẫn",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Tạo đơn đăng ký GVHD\".\n"
                    + "3. Không chọn giảng viên hướng dẫn, nhập tên đề tài \"Đề tài thử nghiệm\" và bấm \"Gửi đăng ký\".",
            expected = "Không gọi POST /api/student/advisor-registrations.\n"
                    + "Hộp thoại hiển thị thông báo lỗi \"Vui lòng chọn một giảng viên hướng dẫn từ danh sách.\".\n"
                    + "Sinh viên 9990000101 vẫn chưa có đơn đăng ký nào trong học kỳ hiện tại.",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; sinh viên 9990000101 chưa có đơn đăng ký"
    )
    void ITC006_submitRegistration_withoutTeacher_rejectedWithValidationMessage() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(null)
                .topicName("Đề tài thử nghiệm")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3046))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn giảng viên hướng dẫn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra chặn tạo đơn mới khi giảng viên vừa hết chỉ tiêu hướng dẫn trước thời điểm bấm gửi",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\" và bấm \"Tạo đơn đăng ký GVHD\".\n"
                    + "2. Chọn giảng viên \"Lê Hoàng Cường (GV999103)\" khi giảng viên còn 1 chỉ tiêu (ngay sau đó chỉ tiêu của giảng viên giảm về 0).\n"
                    + "3. Nhập tên đề tài \"Đề tài kiểm thử hết chỉ tiêu\" và bấm \"Gửi đăng ký\".",
            expected = "Gọi POST /api/student/advisor-registrations, HTTP 400, code = 4000.\n"
                    + "Hộp thoại hiển thị thông báo lỗi \"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này\".\n"
                    + "Sinh viên 9990000101 không có đơn đăng ký mới được tạo trong học kỳ hiện tại.",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; giảng viên Lê Hoàng Cường (GV999103) đạt đủ chỉ tiêu ngay trước khi sinh viên bấm gửi đơn"
    )
    void ITC007_submitRegistration_whenAdvisorQuotaFull_returnsQuotaExceeded() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher3Full.getPublicId())
                .topicName("Đề tài kiểm thử hết chỉ tiêu")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra chặn tạo đơn mới khi đợt đăng ký GVHD vừa hết hạn trước thời điểm bấm gửi",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\" và bấm \"Tạo đơn đăng ký GVHD\".\n"
                    + "2. Chọn giảng viên \"Nguyễn Văn An (GV999101)\" và nhập tên đề tài \"Đề tài kiểm thử hết hạn\" (ngay sau đó thời hạn đăng ký kết thúc).\n"
                    + "3. Bấm \"Gửi đăng ký\".",
            expected = "Gọi POST /api/student/advisor-registrations, HTTP 403, code = 2001.\n"
                    + "Hộp thoại hiển thị thông báo lỗi \"Đợt đăng ký GVHD chưa mở hoặc đã hết hạn\".\n"
                    + "Sinh viên 9990000101 không có đơn đăng ký mới được tạo trong học kỳ hiện tại.",
            precondition = "Sinh viên mở hộp thoại khi còn hạn, nhưng thời hạn đăng ký GVHD kết thúc trước khi bấm gửi"
    )
    void ITC008_submitRegistration_whenDeadlineExpired_returnsForbidden() throws Exception {
        openDeadline.setStartDate(LocalDateTime.now().minusDays(5));
        openDeadline.setEndDate(LocalDateTime.now().minusMinutes(5));
        semesterDeadlineRepository.save(openDeadline);

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đề tài kiểm thử hết hạn")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra chặn tạo đơn mới khi sinh viên đã có đơn đăng ký chưa bị từ chối trong học kỳ",
            procedure = "1. Đăng nhập vai trò Sinh viên, mở màn hình \"Đăng ký GVHD\" khi chưa có đơn và mở hộp thoại \"Tạo đơn đăng ký GVHD\".\n"
                    + "2. Chọn giảng viên \"Nguyễn Văn An (GV999101)\" (đồng thời ở phiên khác sinh viên đã gửi 1 đơn đang chờ duyệt).\n"
                    + "3. Bấm \"Gửi đăng ký\".",
            expected = "Gọi POST /api/student/advisor-registrations, HTTP 409, code = 1004.\n"
                    + "Hộp thoại hiển thị thông báo lỗi \"Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới\".\n"
                    + "Sinh viên 9990000101 vẫn chỉ có duy nhất 1 đơn đăng ký trong học kỳ hiện tại.",
            precondition = "Sinh viên 9990000101 đã có 1 đơn đăng ký ở trạng thái PENDING trong học kỳ hiện tại trước thời điểm gửi"
    )
    void ITC009_submitRegistration_whenActiveRegistrationAlreadyExists_returnsConflict() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đơn đã tạo trước đó")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(10))
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Đơn gửi trùng")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1004))
                .andExpect(jsonPath("$.message").value("Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId())).hasSize(1);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Tạo đơn đăng ký GVHD",
            description = "Kiểm tra sinh viên tạo lại đơn đăng ký mới thành công sau khi đơn trước đó bị giảng viên từ chối",
            procedure = "1. Đăng nhập vai trò Sinh viên (đơn gần nhất đã bị giảng viên Nguyễn Văn An từ chối), mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Tạo đơn đăng ký mới\".\n"
                    + "3. Chọn giảng viên \"Trần Thị Bình (GV999102)\", nhập tên đề tài \"Ứng dụng AI phân tích dữ liệu học tập\" và bấm \"Gửi đăng ký\".",
            expected = "Gọi POST /api/student/advisor-registrations, HTTP 200, code = 1000.\n"
                    + "Hiện thông báo \"Đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Bảng lịch sử hiển thị 2 dòng: dòng mới nhất của giảng viên \"Trần Thị Bình\" ở trạng thái \"Chờ duyệt\" và dòng cũ của giảng viên \"Nguyễn Văn An\" ở trạng thái \"Đã từ chối\".\n"
                    + "Sinh viên 9990000101 có 2 bản ghi lịch sử đơn đăng ký trong học kỳ hiện tại (1 đơn REJECTED và 1 đơn PENDING mới).",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; đơn đăng ký trước đó của sinh viên 9990000101 đã ở trạng thái REJECTED; giảng viên Trần Thị Bình (GV999102) còn chỉ tiêu"
    )
    void ITC010_submitRegistration_afterPreviousRejected_createsNewPendingRegistration() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài lần 1 bị từ chối")
                .status(RegistrationStatus.REJECTED)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .processedAt(LocalDateTime.now().minusHours(1))
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Ứng dụng AI phân tích dữ liệu học tập")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].teacherName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data[1].teacherName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data[1].status").value("REJECTED"));
    }

    // =========================================================================
    // FUNCTION 4: Cập nhật đơn đăng ký GVHD
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra cập nhật đơn đăng ký đang chờ duyệt thành công khi đổi giảng viên hướng dẫn và sửa tên đề tài",
            procedure = "1. Đăng nhập vai trò Sinh viên đang có đơn ở trạng thái \"Chờ duyệt\" với giảng viên Nguyễn Văn An, mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Sửa đơn\" trên dòng đơn đang chờ duyệt.\n"
                    + "3. Đổi giảng viên sang \"Trần Thị Bình (GV999102)\", sửa tên đề tài thành \"Hệ thống gợi ý lộ trình học tập cá nhân hóa\" và bấm \"Cập nhật đăng ký\".",
            expected = "Gọi PUT /api/student/advisor-registrations, HTTP 200, code = 1000.\n"
                    + "Hiện thông báo \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Bảng lịch sử cập nhật dòng đơn sang giảng viên \"Trần Thị Bình\", tên đề tài \"Hệ thống gợi ý lộ trình học tập cá nhân hóa\", trạng thái \"Chờ duyệt\".\n"
                    + "Đơn đăng ký PENDING của sinh viên 9990000101 trong học kỳ hiện tại được cập nhật sang giảng viên GV999102 và tên đề tài mới (không tạo thêm bản ghi mới).",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; sinh viên 9990000101 đang có 1 đơn ở trạng thái PENDING; giảng viên Trần Thị Bình (GV999102) còn chỉ tiêu"
    )
    void ITC011_updateRegistration_whenPending_updatesLecturerAndTopicInPlace() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài ban đầu trước khi sửa")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher2.getPublicId())
                .topicName("Hệ thống gợi ý lộ trình học tập cá nhân hóa")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherCode").value("GV999102"))
                .andExpect(jsonPath("$.data.teacherName").value("Trần Thị Bình"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống gợi ý lộ trình học tập cá nhân hóa"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getLecturer().getTeacherCode()).isEqualTo("GV999102");
        assertThat(history.get(0).getTopicName()).isEqualTo("Hệ thống gợi ý lộ trình học tập cá nhân hóa");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra cập nhật đơn đăng ký đang chờ duyệt thành công khi xóa trắng tên đề tài dự kiến",
            procedure = "1. Đăng nhập vai trò Sinh viên đang có đơn ở trạng thái \"Chờ duyệt\" kèm tên đề tài, mở màn hình \"Đăng ký GVHD\".\n"
                    + "2. Bấm nút \"Chỉnh sửa đơn đăng ký\" trên thẻ tổng quan.\n"
                    + "3. Giữ nguyên giảng viên, xóa trắng ô Tên đề tài và bấm \"Cập nhật đăng ký\".",
            expected = "Gọi PUT /api/student/advisor-registrations với topicName = null, HTTP 200, code = 1000.\n"
                    + "Hiện thông báo \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Bảng lịch sử hiển thị dòng đơn với cột Tên đề tài dự kiến là \"Chưa có tên đề tài\".\n"
                    + "Đơn đăng ký PENDING của sinh viên 9990000101 trong học kỳ hiện tại có tên đề tài được cập nhật về null.",
            precondition = "Học kỳ hiện tại đang mở hạn đăng ký GVHD; sinh viên 9990000101 đang có đơn PENDING có tên đề tài"
    )
    void ITC012_updateRegistration_clearTopicName_setsTopicNameToNull() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài sẽ bị xóa trắng")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName(null)
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getTopicName()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra chặn cập nhật đơn khi đơn vừa được giảng viên duyệt sơ bộ trước thời điểm sinh viên bấm lưu",
            procedure = "1. Đăng nhập vai trò Sinh viên đang có đơn ở trạng thái \"Chờ duyệt\", mở màn hình \"Đăng ký GVHD\" và bấm \"Sửa đơn\".\n"
                    + "2. Trong khi hộp thoại cập nhật đang mở, giảng viên duyệt chấp thuận đơn của sinh viên.\n"
                    + "3. Sinh viên sửa tên đề tài thành \"Tên đề tài sửa muộn\" và bấm \"Cập nhật đăng ký\".",
            expected = "Gọi PUT /api/student/advisor-registrations, HTTP 400, code = 4000.\n"
                    + "Hộp thoại hiển thị thông báo lỗi \"Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt\".\n"
                    + "Đơn đăng ký của sinh viên 9990000101 trong học kỳ hiện tại giữ nguyên trạng thái TEACHER_APPROVED và tên đề tài ban đầu.",
            precondition = "Sinh viên mở hộp thoại sửa đơn khi đơn đang PENDING, nhưng giảng viên duyệt đơn sang TEACHER_APPROVED trước khi sinh viên bấm lưu"
    )
    void ITC013_updateRegistration_whenAlreadyApprovedByTeacher_returnsInvalidStatus() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài trước khi giảng viên duyệt")
                .status(RegistrationStatus.TEACHER_APPROVED)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .processedAt(LocalDateTime.now().minusMinutes(5))
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(ongoingSemester.getPublicId())
                .teacherPublicId(teacher1.getPublicId())
                .topicName("Tên đề tài sửa muộn")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(studentCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt"));

        List<AdvisorRegistration> history = advisorRegistrationRepository
                .findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED);
        assertThat(history.get(0).getTopicName()).isEqualTo("Đề tài trước khi giảng viên duyệt");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra trạng thái hiển thị khi đơn đã được giảng viên chấp thuận sơ bộ và đang chờ Trưởng bộ môn chốt danh sách",
            procedure = "1. Đăng nhập vai trò Sinh viên có đơn đã được giảng viên duyệt sơ bộ (TEACHER_APPROVED) khi Trưởng bộ môn chưa chốt danh sách.\n"
                    + "2. Mở màn hình \"Đăng ký GVHD\".",
            expected = "Gọi GET /api/student/advisor-registrations/current và GET /api/student/advisor-registrations, HTTP 200, code = 1000.\n"
                    + "Thẻ tổng quan hiển thị nút bị khóa \"Đang chờ TBM chốt danh sách\" kèm lý do \"GVHD đã duyệt, chờ Trưởng bộ môn thẩm định\".\n"
                    + "Bảng lịch sử hiển thị dòng đơn với trạng thái \"GVHD đã duyệt\" và không có nút \"Sửa đơn\".",
            precondition = "Học kỳ hiện tại chưa khóa phân công GVHD; sinh viên 9990000101 có đơn ở trạng thái TEACHER_APPROVED"
    )
    void ITC014_viewCurrentAndHistory_whenTeacherApprovedAndUnlocked() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .lecturer(teacher1)
                .topicName("Đề tài đã được GV duyệt sơ bộ")
                .status(RegistrationStatus.TEACHER_APPROVED)
                .submittedAt(LocalDateTime.now().minusMinutes(30))
                .processedAt(LocalDateTime.now().minusMinutes(5))
                .build());

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("TEACHER_APPROVED"))
                .andExpect(jsonPath("$.data.statusDescription").value("GV đã chấp thuận"));

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", ongoingSemester.getPublicId().toString())
                        .cookie(studentCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].status").value("TEACHER_APPROVED"));
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-001 .. TC-SEC-004)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-001",
            scenario = "Người dùng chưa đăng nhập mở thẳng màn hình Đăng ký GVHD của sinh viên",
            roleSession = "Chưa đăng nhập (Anonymous)",
            technique = Technique.EP,
            given = "Trình duyệt không có phiên đăng nhập (không có cookie access_token)",
            when = "Mở thẳng đường dẫn \"/student/registration\" của cổng Sinh viên",
            then = "GET /my-info trả HTTP 401, code = 2000; giao diện tự động chuyển hướng về trang \"/login\", không hiển thị màn hình Đăng ký GVHD"
    )
    void TC_SEC_001_unauthenticatedAccess_returns401() throws Exception {
        mockMvc.perform(get("/my-info"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));

        mockMvc.perform(get("/api/student/advisor-registrations/current"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-002",
            scenario = "Giảng viên hướng dẫn mở thẳng màn hình Đăng ký GVHD của cổng Sinh viên và gọi API đăng ký GVHD",
            roleSession = "Giảng viên hướng dẫn (SUPERVISOR), đã đăng nhập",
            technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Giảng viên hướng dẫn (không có vai trò STUDENT)",
            when = "Mở thẳng đường dẫn \"/student/registration\" trên cổng Sinh viên và gửi yêu cầu GET /api/student/advisor-registrations/current",
            then = "Giao diện chặn truy cập với thông báo \"Tài khoản của bạn không có quyền truy cập cổng sinh viên.\"; API trả HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_002_supervisorRoleCallsStudentRegistrationApi_returns403() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(supervisorCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-003",
            scenario = "Trưởng bộ môn gọi các API đăng ký và cập nhật đơn đăng ký GVHD dành riêng cho sinh viên",
            roleSession = "Trưởng bộ môn (HEAD_OF_MAJOR), đã đăng nhập",
            technique = Technique.EP,
            given = "Đăng nhập bằng tài khoản Trưởng bộ môn (không có vai trò STUDENT)",
            when = "Mở thẳng đường dẫn \"/student/registration\" trên cổng Sinh viên và gọi POST /api/student/advisor-registrations",
            then = "Giao diện chặn truy cập cổng sinh viên; POST /api/student/advisor-registrations trả HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\""
    )
    void TC_SEC_003_hodRoleCallsStudentSubmitApi_returns403() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(teacher1.getPublicId())
                .topicName("TBM thử gửi đơn đăng ký như sinh viên")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(hodCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-004",
            scenario = "Phiên đăng nhập sinh viên có token đã đăng xuất mở màn hình Đăng ký GVHD",
            roleSession = "Sinh viên (STUDENT), token đã đăng xuất",
            technique = Technique.STATE_TRANSITION,
            given = "Sinh viên đã đăng xuất khiến token nằm trong danh sách vô hiệu hóa, nhưng trình duyệt vẫn gửi lại cookie access_token cũ",
            when = "Mở đường dẫn \"/student/registration\" và gọi GET /api/student/advisor-registrations/current bằng token đã đăng xuất",
            then = "API trả HTTP 401, code = 2000; giao diện chuyển về trang \"/login\" và không hiển thị dữ liệu đăng ký GVHD"
    )
    void TC_SEC_004_loggedOutStudentToken_returns401() throws Exception {
        String rawToken = authenticationService.createToken(student.getAccount());
        Cookie loggedOutCookie = new Cookie("access_token", rawToken);

        mockMvc.perform(post("/log-out").cookie(loggedOutCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(loggedOutCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000));
    }
}

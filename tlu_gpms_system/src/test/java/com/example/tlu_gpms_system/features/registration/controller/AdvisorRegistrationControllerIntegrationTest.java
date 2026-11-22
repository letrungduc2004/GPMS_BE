package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test các API Sinh viên đăng ký Giảng viên hướng dẫn (AdvisorRegistrationController).
 * Mỗi test tự tạo dữ liệu trong transaction và rollback khi kết thúc.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Sinh viên đăng ký GVHD",
        sheet = "DangKyGVHD",
        requirement = "Sinh viên xem tổng quan, danh sách GVHD khả dụng, lịch sử đăng ký, nộp và cập nhật đơn đăng ký GVHD",
        description = "Kiểm tra các API /api/student/advisor-registrations chạy qua Controller, Service, MySQL và phân quyền",
        precondition = "MySQL đang chạy; bảng role, role_permission có đủ STUDENT, SUPERVISOR, HEAD_OF_MAJOR. Mỗi test tự tạo dữ liệu và rollback khi xong")
class AdvisorRegistrationControllerIntegrationTest {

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
    private StudentRepository studentRepository;
    @Autowired
    private TeacherRepository teacherRepository;
    @Autowired
    private MajorRepository majorRepository;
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

    private Semester currentSemester;
    private Semester pastSemester;
    private SemesterDeadline registrationDeadline;
    private Major testMajor;
    private Student testStudent;
    private Account studentAccount;
    private Teacher advisor1;
    private Teacher advisor2;
    private SemesterAdvisor semesterAdvisor1;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        testMajor = majorRepository.save(Major.builder()
                .code("ITC_REG_" + suffix)
                .name("Ngành Đăng Ký ITC " + suffix)
                .status(ActiveStatus.ACTIVE)
                .build());

        currentSemester = semesterRepository.findAll().stream()
                .filter(s -> s.getStatus() == SemesterStatus.ONGOING)
                .findFirst()
                .orElseGet(() -> semesterRepository.save(Semester.builder()
                        .name("Học kỳ ITC " + suffix)
                        .academicYear("2026-2027")
                        .term("Học kỳ 1")
                        .startDate(LocalDate.now().minusMonths(1))
                        .endDate(LocalDate.now().plusMonths(4))
                        .status(SemesterStatus.ONGOING)
                        .isAdvisorAssignmentLocked(false)
                        .build()));
        currentSemester.setIsAdvisorAssignmentLocked(false);
        currentSemester = semesterRepository.save(currentSemester);

        pastSemester = semesterRepository.save(Semester.builder()
                .name("Học kỳ cũ ITC " + suffix)
                .academicYear("2025-2026")
                .term("Học kỳ 2")
                .startDate(LocalDate.now().minusMonths(8))
                .endDate(LocalDate.now().minusMonths(4))
                .status(SemesterStatus.COMPLETED)
                .isAdvisorAssignmentLocked(true)
                .build());

        DeadlineTemplate template = deadlineTemplateRepository
                .findByCode(DeadlineCodeConstants.DANG_KY_GVHD)
                .orElseGet(() -> deadlineTemplateRepository.save(DeadlineTemplate.builder()
                        .name("Đăng ký GVHD")
                        .code(DeadlineCodeConstants.DANG_KY_GVHD)
                        .stage(DeadlineStage.GIAO_NHAN)
                        .scope(DeadlineScope.GLOBAL)
                        .orderIndex(1)
                        .build()));

        LocalDateTime now = LocalDateTime.now();
        registrationDeadline = semesterDeadlineRepository
                .findBySemesterIdAndTemplateIdAndMajorIsNull(currentSemester.getId(), template.getId())
                .orElseGet(() -> SemesterDeadline.builder()
                        .semester(currentSemester)
                        .template(template)
                        .major(null)
                        .build());
        registrationDeadline.setStartDate(now.minusDays(1));
        registrationDeadline.setEndDate(now.plusDays(7));
        registrationDeadline.setStatus(DeadlineStatus.IN_PROGRESS);
        registrationDeadline = semesterDeadlineRepository.save(registrationDeadline);

        studentAccount = createAccount("STUDENT", "sv.reg." + suffix + "@tlu.edu.vn", "098" + suffix.substring(0, 7));
        testStudent = studentRepository.save(Student.builder()
                .studentCode("999" + suffix.substring(0, 7))
                .batch("K65")
                .className("65CNTT1")
                .major(testMajor)
                .account(studentAccount)
                .build());

        thesisTopicRepository.save(ThesisTopic.builder()
                .student(testStudent)
                .semester(currentSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build());

        Account gvAcc1 = createAccount("SUPERVISOR", "gv1.reg." + suffix + "@tlu.edu.vn", "097" + suffix.substring(0, 7));
        advisor1 = teacherRepository.save(Teacher.builder()
                .teacherCode("GV_REG1_" + suffix)
                .organization("Trường Đại học Thủy lợi")
                .major(testMajor)
                .account(gvAcc1)
                .build());
        semesterAdvisor1 = semesterAdvisorRepository.save(SemesterAdvisor.builder()
                .semester(currentSemester)
                .teacher(advisor1)
                .maxStudents(2)
                .status(ActiveStatus.ACTIVE)
                .build());

        Account gvAcc2 = createAccount("SUPERVISOR", "gv2.reg." + suffix + "@tlu.edu.vn", "096" + suffix.substring(0, 7));
        advisor2 = teacherRepository.save(Teacher.builder()
                .teacherCode("GV_REG2_" + suffix)
                .organization("Trường Đại học Thủy lợi")
                .major(testMajor)
                .account(gvAcc2)
                .build());
        semesterAdvisorRepository.save(SemesterAdvisor.builder()
                .semester(currentSemester)
                .teacher(advisor2)
                .maxStudents(3)
                .status(ActiveStatus.ACTIVE)
                .build());
    }

    private Account createAccount(String roleName, String email, String phone) {
        Role role = roleRepository.findById(roleName)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy role: " + roleName));
        return accountRepository.save(Account.builder()
                .email(email)
                .firstName("Nguyễn")
                .lastName("Thử Nghiệm")
                .phone(phone)
                .status(true)
                .roles(new HashSet<>(Set.of(role)))
                .build());
    }

    private Cookie loginAs(Account account) {
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    // ==================== CASE CHỨC NĂNG ====================

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC078",
            function = "Xem tổng quan đăng ký GVHD",
            description = "Kiểm tra lấy tổng quan đăng ký GVHD của học kỳ hiện tại khi hạn đăng ký đang mở",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi GET /api/student/advisor-registrations/overview với học kỳ hiện tại.",
            expected = "HTTP 200, code = 1000.\n"
                    + "Trạng thái hạn đăng ký là OPEN và danh sách phân công chưa bị khóa.",
            precondition = "Có học kỳ đang diễn ra với hạn đăng ký GVHD đang mở; sinh viên nằm trong danh sách làm đồ án")
    void ITC078_getOverview_openDeadline_success() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", currentSemester.getPublicId().toString())
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.semesterPublicId").value(currentSemester.getPublicId().toString()))
                .andExpect(jsonPath("$.data.deadlineStatus").value("OPEN"))
                .andExpect(jsonPath("$.data.isAssignmentLocked").value(false));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC079",
            function = "Xem tổng quan đăng ký GVHD",
            description = "Kiểm tra lấy tổng quan đăng ký GVHD khi truyền mã học kỳ không tồn tại",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi GET /api/student/advisor-registrations/overview với mã học kỳ không tồn tại.",
            expected = "HTTP 404, code = 4041, message \"Không tìm thấy học kỳ yêu cầu\".",
            precondition = "Có tài khoản Sinh viên")
    void ITC079_getOverview_semesterNotFound_return404() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", UUID.randomUUID().toString())
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(4041))
                .andExpect(jsonPath("$.message").value("Không tìm thấy học kỳ yêu cầu"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC080",
            function = "Xem danh sách GVHD khả dụng",
            description = "Kiểm tra lấy danh sách GVHD còn chỉ tiêu trong học kỳ hiện tại",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi GET /api/student/advisor-registrations/advisors với học kỳ hiện tại.",
            expected = "HTTP 200, code = 1000.\n"
                    + "Danh sách trả về có giảng viên được phân công hướng dẫn với chỉ tiêu còn lại > 0.",
            precondition = "Học kỳ hiện tại có giảng viên hướng dẫn đang hoạt động và còn chỉ tiêu")
    void ITC080_getAvailableAdvisors_currentSemester_success() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", currentSemester.getPublicId().toString())
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[*].teacherPublicId", hasItem(advisor1.getPublicId().toString())));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC081",
            function = "Xem danh sách GVHD khả dụng",
            description = "Kiểm tra lấy danh sách GVHD khả dụng khi truyền học kỳ cũ không phải học kỳ hiện tại",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi GET /api/student/advisor-registrations/advisors với mã học kỳ đã kết thúc.",
            expected = "HTTP 400, code = 1006, message \"Chỉ được xem danh sách giảng viên của học kỳ hiện tại\".",
            precondition = "Có một học kỳ đã kết thúc khác với học kỳ hiện tại")
    void ITC081_getAvailableAdvisors_pastSemester_badRequest() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/advisors")
                        .param("semesterPublicId", pastSemester.getPublicId().toString())
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1006))
                .andExpect(jsonPath("$.message").value("Chỉ được xem danh sách giảng viên của học kỳ hiện tại"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC082",
            function = "Nộp đơn đăng ký GVHD",
            description = "Kiểm tra sinh viên nộp đơn đăng ký GVHD hợp lệ kèm tên đề tài dự kiến",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi POST /api/student/advisor-registrations chọn giảng viên 1 và tên đề tài \"Hệ thống gợi ý đề tài\".\n"
                    + "3. Gửi GET /api/student/advisor-registrations/current để kiểm tra đơn hiện tại.",
            expected = "HTTP 200, code = 1000, message \"Đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Đơn hiện tại có trạng thái PENDING và tên đề tài \"Hệ thống gợi ý đề tài\".",
            precondition = "Sinh viên chưa có đơn đăng ký trong học kỳ; hạn đăng ký đang mở; giảng viên còn chỉ tiêu")
    void ITC082_submit_validWithTopic_success() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Hệ thống gợi ý đề tài")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống gợi ý đề tài"));

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.topicName").value("Hệ thống gợi ý đề tài"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC083",
            function = "Nộp đơn đăng ký GVHD",
            description = "Kiểm tra sinh viên nộp đơn đăng ký GVHD hợp lệ khi bỏ trống tên đề tài",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi POST /api/student/advisor-registrations chọn giảng viên 1 và để trống tên đề tài.",
            expected = "HTTP 200, code = 1000, message \"Đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Đơn được tạo ở trạng thái PENDING với tên đề tài trống.",
            precondition = "Sinh viên chưa có đơn đăng ký trong học kỳ; hạn đăng ký đang mở")
    void ITC083_submit_validWithoutTopic_success() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("   ")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.topicName").value(nullValue()));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC084",
            function = "Nộp đơn đăng ký GVHD",
            description = "Kiểm tra nộp đơn đăng ký GVHD khi bỏ trống giảng viên hướng dẫn",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi POST /api/student/advisor-registrations với giảng viên = rỗng, tên đề tài = \"Đề tài test\".",
            expected = "HTTP 400, code = 3046, message \"Vui lòng chọn giảng viên hướng dẫn\"; không tạo đơn mới.",
            precondition = "Có tài khoản Sinh viên")
    void ITC084_submit_missingTeacher_validationError() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(null)
                .topicName("Đề tài test")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3046))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn giảng viên hướng dẫn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(
                testStudent.getId(), currentSemester.getId())).isEmpty();
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC085",
            function = "Nộp đơn đăng ký GVHD",
            description = "Kiểm tra nộp đơn đăng ký GVHD khi tên đề tài vượt quá 500 ký tự",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi POST /api/student/advisor-registrations với tên đề tài dài 501 ký tự.",
            expected = "HTTP 400, code = 3048, message \"Tên đề tài không được vượt quá 500 ký tự\"; không tạo đơn mới.",
            precondition = "Có tài khoản Sinh viên")
    void ITC085_submit_topicTooLong_validationError() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("A".repeat(501))
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3048))
                .andExpect(jsonPath("$.message").value("Tên đề tài không được vượt quá 500 ký tự"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(
                testStudent.getId(), currentSemester.getId())).isEmpty();
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC086",
            function = "Nộp đơn đăng ký GVHD",
            description = "Kiểm tra nộp đơn mới khi sinh viên đã có đơn đang chờ duyệt (PENDING)",
            procedure = "1. Đăng nhập vai trò Sinh viên đang có đơn PENDING.\n"
                    + "2. Gửi POST /api/student/advisor-registrations đăng ký giảng viên 2.",
            expected = "HTTP 409, code = 1004, message \"Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới\".",
            precondition = "Sinh viên đã có đơn đăng ký ở trạng thái PENDING trong học kỳ hiện tại")
    void ITC086_submit_alreadyHasPending_conflict() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(testStudent)
                .semester(currentSemester)
                .deadline(registrationDeadline)
                .lecturer(advisor1)
                .topicName("Đơn cũ")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor2.getPublicId())
                .topicName("Đơn mới")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1004))
                .andExpect(jsonPath("$.message").value("Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC087",
            function = "Nộp đơn đăng ký GVHD",
            description = "Kiểm tra nộp đơn đăng ký khi giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ",
            procedure = "1. Đăng nhập vai trò Sinh viên.\n"
                    + "2. Gửi POST /api/student/advisor-registrations chọn giảng viên có chỉ tiêu tối đa 1 và đã có 1 sinh viên được duyệt.",
            expected = "HTTP 400, code = 4000, message \"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này\".",
            precondition = "Giảng viên được chọn đã đủ chỉ tiêu hướng dẫn trong học kỳ hiện tại")
    void ITC087_submit_advisorQuotaExceeded_badRequest() throws Exception {
        semesterAdvisor1.setMaxStudents(1);
        semesterAdvisorRepository.save(semesterAdvisor1);

        Account otherAcc = createAccount("STUDENT", "sv.other." + UUID.randomUUID().toString().substring(0, 6) + "@tlu.edu.vn",
                "095" + UUID.randomUUID().toString().substring(0, 7));
        Student otherStudent = studentRepository.save(Student.builder()
                .studentCode("998" + UUID.randomUUID().toString().substring(0, 7))
                .batch("K65")
                .className("65CNTT2")
                .major(testMajor)
                .account(otherAcc)
                .build());
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(otherStudent)
                .semester(currentSemester)
                .deadline(registrationDeadline)
                .lecturer(advisor1)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .submittedAt(LocalDateTime.now())
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Đề tài vượt chỉ tiêu")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC088",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra sinh viên cập nhật đơn đang PENDING sang giảng viên và tên đề tài mới",
            procedure = "1. Đăng nhập vai trò Sinh viên đang có đơn PENDING với giảng viên 1.\n"
                    + "2. Gửi PUT /api/student/advisor-registrations đổi sang giảng viên 2 và tên đề tài \"Tên đề tài cập nhật\".\n"
                    + "3. Gửi GET /api/student/advisor-registrations kiểm tra lịch sử.",
            expected = "HTTP 200, code = 1000, message \"Cập nhật đơn đăng ký giảng viên hướng dẫn thành công\".\n"
                    + "Lịch sử đăng ký hiển thị giảng viên 2 và tên đề tài \"Tên đề tài cập nhật\".",
            precondition = "Sinh viên đang có đơn ở trạng thái PENDING và còn hạn đăng ký")
    void ITC088_update_pendingRegistration_success() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(testStudent)
                .semester(currentSemester)
                .deadline(registrationDeadline)
                .lecturer(advisor1)
                .topicName("Tên ban đầu")
                .status(RegistrationStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(currentSemester.getPublicId())
                .teacherPublicId(advisor2.getPublicId())
                .topicName("Tên đề tài cập nhật")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật đơn đăng ký giảng viên hướng dẫn thành công"))
                .andExpect(jsonPath("$.data.teacherPublicId").value(advisor2.getPublicId().toString()))
                .andExpect(jsonPath("$.data.topicName").value("Tên đề tài cập nhật"));

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", currentSemester.getPublicId().toString())
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data[0].teacherPublicId").value(advisor2.getPublicId().toString()))
                .andExpect(jsonPath("$.data[0].topicName").value("Tên đề tài cập nhật"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC089",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra cập nhật đơn khi đơn đã được giảng viên duyệt (TEACHER_APPROVED)",
            procedure = "1. Đăng nhập vai trò Sinh viên đang có đơn ở trạng thái TEACHER_APPROVED.\n"
                    + "2. Gửi PUT /api/student/advisor-registrations để đổi sang giảng viên 2.",
            expected = "HTTP 400, code = 4000, message \"Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt\".",
            precondition = "Sinh viên có đơn mới nhất ở trạng thái TEACHER_APPROVED")
    void ITC089_update_teacherApprovedStatus_badRequest() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(testStudent)
                .semester(currentSemester)
                .deadline(registrationDeadline)
                .lecturer(advisor1)
                .topicName("Đơn đã duyệt")
                .status(RegistrationStatus.TEACHER_APPROVED)
                .submittedAt(LocalDateTime.now())
                .build());

        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(currentSemester.getPublicId())
                .teacherPublicId(advisor2.getPublicId())
                .topicName("Cố sửa")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC090",
            function = "Cập nhật đơn đăng ký GVHD",
            description = "Kiểm tra cập nhật đơn khi sinh viên chưa có đơn đăng ký nào trong học kỳ hiện tại",
            procedure = "1. Đăng nhập vai trò Sinh viên chưa nộp đơn.\n"
                    + "2. Gửi PUT /api/student/advisor-registrations với giảng viên 1.",
            expected = "HTTP 404, code = 3022, message \"Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại\".",
            precondition = "Sinh viên chưa có đơn đăng ký nào trong học kỳ hiện tại")
    void ITC090_update_noExistingRegistration_notFound() throws Exception {
        UpdateAdvisorRegistrationRequest req = UpdateAdvisorRegistrationRequest.builder()
                .semesterPublicId(currentSemester.getPublicId())
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Đề tài")
                .build();

        mockMvc.perform(put("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3022))
                .andExpect(jsonPath("$.message").value("Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại"));
    }

    @Test
    @Transactional
    @IntegrationTestCase(
            id = "ITC091",
            function = "Xem lịch sử đăng ký GVHD",
            description = "Kiểm tra lịch sử đăng ký khi TBM chưa chốt danh sách: ẩn đơn TBM gán và hiển thị đơn HOD_APPROVED thành TEACHER_APPROVED",
            procedure = "1. Đăng nhập vai trò Sinh viên có 1 đơn HOD_APPROVED và 1 đơn ASSIGNED_BY_HOD khi học kỳ chưa khóa phân công.\n"
                    + "2. Gửi GET /api/student/advisor-registrations với học kỳ hiện tại.",
            expected = "HTTP 200, code = 1000.\n"
                    + "Chỉ trả về 1 bản ghi với trạng thái TEACHER_APPROVED (ẩn đơn ASSIGNED_BY_HOD).",
            precondition = "Học kỳ hiện tại chưa khóa phân công GVHD")
    void ITC091_getHistory_beforeLock_hidesAssignedAndMasksHodApproved() throws Exception {
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(testStudent)
                .semester(currentSemester)
                .deadline(registrationDeadline)
                .lecturer(advisor1)
                .topicName("Đề tài 1")
                .status(RegistrationStatus.HOD_APPROVED)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build());
        advisorRegistrationRepository.save(AdvisorRegistration.builder()
                .student(testStudent)
                .semester(currentSemester)
                .deadline(registrationDeadline)
                .lecturer(advisor2)
                .topicName("Đề tài 2")
                .status(RegistrationStatus.ASSIGNED_BY_HOD)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .build());

        mockMvc.perform(get("/api/student/advisor-registrations")
                        .param("semesterPublicId", currentSemester.getPublicId().toString())
                        .cookie(loginAs(studentAccount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("TEACHER_APPROVED"));
    }

    // ==================== CASE BẢO MẬT ====================

    @Test
    @Transactional
    @SecurityTestCase(
            id = "TC-SEC-019",
            scenario = "Xem tổng quan đăng ký GVHD khi chưa đăng nhập",
            roleSession = "Chưa đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Người dùng chưa đăng nhập (không có cookie phiên đăng nhập)",
            when = "Gửi GET /api/student/advisor-registrations/overview với học kỳ hiện tại",
            then = "HTTP 401, code = 2000, message \"Phiên đăng nhập của bạn đã hết hạn\"")
    void SEC019_getOverview_unauthenticated_unauthorized() throws Exception {
        mockMvc.perform(get("/api/student/advisor-registrations/overview")
                        .param("semesterPublicId", currentSemester.getPublicId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập của bạn đã hết hạn"));
    }

    @Test
    @Transactional
    @SecurityTestCase(
            id = "TC-SEC-020",
            scenario = "Nộp đơn đăng ký GVHD khi chưa đăng nhập",
            roleSession = "Chưa đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Người dùng chưa đăng nhập",
            when = "Gửi POST /api/student/advisor-registrations với dữ liệu hợp lệ",
            then = "HTTP 401, code = 2000, message \"Phiên đăng nhập của bạn đã hết hạn\"; không tạo đơn mới")
    void SEC020_submit_unauthenticated_unauthorized() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Đề tài test")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập của bạn đã hết hạn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(
                testStudent.getId(), currentSemester.getId())).isEmpty();
    }

    @Test
    @Transactional
    @SecurityTestCase(
            id = "TC-SEC-021",
            scenario = "Giảng viên hướng dẫn gọi API nộp đơn đăng ký GVHD của sinh viên",
            roleSession = "Giảng viên hướng dẫn (SUPERVISOR), đã đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Đăng nhập bằng tài khoản Giảng viên hướng dẫn",
            when = "Gửi POST /api/student/advisor-registrations",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; không tạo đơn mới")
    void SEC021_submit_supervisorRole_forbidden() throws Exception {
        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Đề tài test")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(advisor1.getAccount()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @Transactional
    @SecurityTestCase(
            id = "TC-SEC-022",
            scenario = "Trưởng bộ môn gọi API xem đơn đăng ký hiện tại của sinh viên",
            roleSession = "Trưởng bộ môn (HEAD_OF_MAJOR), đã đăng nhập",
            technique = SecurityTestCase.Technique.EP,
            given = "Đăng nhập bằng tài khoản Trưởng bộ môn",
            when = "Gửi GET /api/student/advisor-registrations/current",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"")
    void SEC022_getCurrent_headOfMajorRole_forbidden() throws Exception {
        Account hodAcc = createAccount("HEAD_OF_MAJOR",
                "hod.reg." + UUID.randomUUID().toString().substring(0, 6) + "@tlu.edu.vn",
                "094" + UUID.randomUUID().toString().substring(0, 7));

        mockMvc.perform(get("/api/student/advisor-registrations/current")
                        .cookie(loginAs(hodAcc)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
    }

    @Test
    @Transactional
    @SecurityTestCase(
            id = "TC-SEC-023",
            scenario = "Sinh viên không nằm trong danh sách làm đồ án kỳ hiện tại gọi API nộp đơn đăng ký GVHD",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập",
            technique = SecurityTestCase.Technique.DECISION_TABLE,
            given = "Đăng nhập bằng tài khoản Sinh viên chưa có đề tài đồ án trong học kỳ hiện tại",
            when = "Gửi POST /api/student/advisor-registrations với giảng viên hợp lệ",
            then = "HTTP 403, code = 2001, message \"Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này\"; không tạo đơn mới")
    void SEC023_submit_studentWithoutTopic_forbidden() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 7);
        Account noTopicAcc = createAccount("STUDENT", "sv.notopic." + sfx + "@tlu.edu.vn", "093" + sfx);
        Student noTopicStudent = studentRepository.save(Student.builder()
                .studentCode("997" + sfx)
                .batch("K65")
                .className("65CNTT3")
                .major(testMajor)
                .account(noTopicAcc)
                .build());

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Đề tài test")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(noTopicAcc))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(
                noTopicStudent.getId(), currentSemester.getId())).isEmpty();
    }

    @Test
    @Transactional
    @SecurityTestCase(
            id = "TC-SEC-024",
            scenario = "Sinh viên nộp đơn đăng ký GVHD khi đã hết hạn đăng ký",
            roleSession = "Sinh viên (STUDENT), đã đăng nhập",
            technique = SecurityTestCase.Technique.BVA,
            given = "Đăng nhập bằng tài khoản Sinh viên hợp lệ nhưng hạn đăng ký GVHD của học kỳ đã kết thúc",
            when = "Gửi POST /api/student/advisor-registrations với giảng viên hợp lệ",
            then = "HTTP 403, code = 2001, message \"Đợt đăng ký GVHD chưa mở hoặc đã hết hạn\"; không tạo đơn mới")
    void SEC024_submit_expiredDeadline_forbidden() throws Exception {
        registrationDeadline.setStartDate(LocalDateTime.now().minusDays(10));
        registrationDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        semesterDeadlineRepository.save(registrationDeadline);

        SubmitAdvisorRegistrationRequest req = SubmitAdvisorRegistrationRequest.builder()
                .teacherPublicId(advisor1.getPublicId())
                .topicName("Đề tài quá hạn")
                .build();

        mockMvc.perform(post("/api/student/advisor-registrations")
                        .cookie(loginAs(studentAccount))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Đợt đăng ký GVHD chưa mở hoặc đã hết hạn"));

        assertThat(advisorRegistrationRepository.findHistoryForStudentAndSemester(
                testStudent.getId(), currentSemester.getId())).isEmpty();
    }
}

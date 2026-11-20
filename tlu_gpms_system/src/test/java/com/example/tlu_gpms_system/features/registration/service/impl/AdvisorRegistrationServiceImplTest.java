package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.repository.StudentRegistrationRepository;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class AdvisorRegistrationServiceImplTest {

    @Mock
    private AdvisorRegistrationRepository registrationRepository;

    @Mock
    private StudentRegistrationRepository studentRepository;

    @Mock
    private AuthenticationService authenticationService;

    @Spy
    private AdvisorRegistrationMapper mapper = new AdvisorRegistrationMapper();

    @Mock
    private ThesisTopicService thesisTopicService;

    @Mock
    private AdvisorService advisorService;

    @Mock
    private SemesterService semesterService;

    @Mock
    private DeadlineCheckService deadlineCheckService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private AdvisorRegistrationServiceImpl advisorRegistrationService;

    private Account studentAccount;
    private Student student;
    private Semester ongoingSemester;
    private Teacher teacher;
    private SemesterAdvisor semesterAdvisor;
    private SemesterDeadline openDeadline;
    private ThesisTopic eligibleTopic;

    @BeforeEach
    void setUp() {
        studentAccount = Account.builder()
                .id(100L)
                .email("sv01@gmail.com")
                .firstName("An")
                .lastName("Nguyễn Văn")
                .status(true)
                .build();

        student = Student.builder()
                .id(10L)
                .publicId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .studentCode("2251172001")
                .account(studentAccount)
                .build();

        ongoingSemester = Semester.builder()
                .id(1L)
                .publicId(UUID.fromString("22222222-2222-2222-2222-222222222222"))
                .name("Học kỳ 2 2025-2026")
                .status(SemesterStatus.ONGOING)
                .build();

        Account teacherAccount = Account.builder()
                .id(200L)
                .email("gv01@tlu.edu.vn")
                .firstName("Trần")
                .lastName("Bình")
                .status(true)
                .build();

        teacher = Teacher.builder()
                .id(20L)
                .publicId(UUID.fromString("33333333-3333-3333-3333-333333333333"))
                .teacherCode("GV001")
                .account(teacherAccount)
                .organization("Trường Đại học Thủy lợi")
                .build();

        semesterAdvisor = SemesterAdvisor.builder()
                .id(30L)
                .semester(ongoingSemester)
                .teacher(teacher)
                .maxStudents(5)
                .status(ActiveStatus.ACTIVE)
                .build();

        DeadlineTemplate template = DeadlineTemplate.builder()
                .id(1L)
                .code(DeadlineCodeConstants.DANG_KY_GVHD)
                .name("Đăng ký GVHD")
                .build();

        openDeadline = SemesterDeadline.builder()
                .id(40L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(LocalDateTime.now().minusDays(2))
                .endDate(LocalDateTime.now().plusDays(5))
                .build();

        eligibleTopic = ThesisTopic.builder()
                .id(50L)
                .student(student)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR)
                .status(TopicStatus.IN_PROGRESS)
                .build();
    }

    // ===== getCurrentRegistration =====

    @Test
    @UnitTestCase(id = "UTC252", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "Sinh viên đang đăng nhập hợp lệ, có học kỳ ONGOING và có đơn đăng ký trong kỳ",
            input = "Không có tham số",
            returns = "AdvisorRegistrationResponse của đơn đăng ký mới nhất")
    void UTC252_getCurrentRegistration_hasRegistration_returnResponse() {
        AdvisorRegistration reg = AdvisorRegistration.builder()
                .id(1L)
                .student(student)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .topicName("Hệ thống quản lý đồ án")
                .status(RegistrationStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(reg));

        AdvisorRegistrationResponse response = advisorRegistrationService.getCurrentRegistration();

        assertThat(response).isNotNull();
        assertThat(response.getRegistrationPublicId()).isEqualTo(reg.getPublicId());
        assertThat(response.getTopicName()).isEqualTo("Hệ thống quản lý đồ án");
        assertThat(response.getStatus()).isEqualTo("PENDING");
    }

    @Test
    @UnitTestCase(id = "UTC253", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "Sinh viên đang đăng nhập hợp lệ nhưng chưa có đơn đăng ký nào trong học kỳ hiện tại",
            input = "Không có tham số",
            returns = "null")
    void UTC253_getCurrentRegistration_noRegistration_returnNull() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());

        AdvisorRegistrationResponse response = advisorRegistrationService.getCurrentRegistration();

        assertThat(response).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC254", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "authenticationService.getAccountInfo trả về null",
            input = "Không có tham số",
            exception = "AppException: UNAUTHORIZED (\"Không xác định được tài khoản đăng nhập\")")
    void UTC254_getCurrentRegistration_unauthenticated_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @UnitTestCase(id = "UTC255", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "Tài khoản đăng nhập không gắn với bản ghi Student nào",
            input = "Không có tham số",
            exception = "AppException: FORBIDDEN (\"Tài khoản hiện tại không thuộc sinh viên\")")
    void UTC255_getCurrentRegistration_accountNotStudent_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC256", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "semesterService.findOngoingSemesterEntities trả về danh sách rỗng",
            input = "Không có tham số",
            exception = "AppException: CURRENT_SEMESTER_NOT_FOUND (\"Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên\")")
    void UTC256_getCurrentRegistration_noOngoingSemester_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(Collections.emptyList());

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC257", method = "getCurrentRegistration", type = Type.ABNORMAL,
            precondition = "semesterService.findOngoingSemesterEntities trả về 2 học kỳ đang diễn ra",
            input = "Không có tham số",
            exception = "AppException: SEMESTER_CONFIG_INVALID (\"Có nhiều hơn một học kỳ đang diễn ra\")")
    void UTC257_getCurrentRegistration_multipleOngoingSemesters_throwAppException() {
        Semester secondSemester = Semester.builder().id(2L).status(SemesterStatus.ONGOING).build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester, secondSemester));

        assertThatThrownBy(() -> advisorRegistrationService.getCurrentRegistration())
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_CONFIG_INVALID);
    }

    // ===== getRegistrationHistory =====

    @Test
    @UnitTestCase(id = "UTC258", method = "getRegistrationHistory", type = Type.NORMAL,
            precondition = "Sinh viên có 2 đơn đăng ký trong lịch sử của học kỳ được chọn",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Danh sách 2 phần tử AdvisorRegistrationResponse")
    void UTC258_getRegistrationHistory_hasHistory_returnList() {
        AdvisorRegistration reg1 = AdvisorRegistration.builder()
                .id(2L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.PENDING).build();
        AdvisorRegistration reg2 = AdvisorRegistration.builder()
                .id(1L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.REJECTED).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(reg1, reg2));

        List<AdvisorRegistrationResponse> history =
                advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getStatus()).isEqualTo("PENDING");
        assertThat(history.get(1).getStatus()).isEqualTo("REJECTED");
    }

    @Test
    @UnitTestCase(id = "UTC259", method = "getRegistrationHistory", type = Type.BOUNDARY,
            precondition = "Sinh viên chưa từng nộp đơn đăng ký nào trong học kỳ",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Danh sách rỗng []")
    void UTC259_getRegistrationHistory_emptyHistory_returnEmptyList() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());

        List<AdvisorRegistrationResponse> history =
                advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(history).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC260", method = "getRegistrationHistory", type = Type.ABNORMAL,
            precondition = "semesterService.getSemesterEntity ném AppException(SEMESTER_NOT_FOUND)",
            input = "semesterPublicId = 99999999-9999-9999-9999-999999999999",
            exception = "AppException: SEMESTER_NOT_FOUND (\"Không tìm thấy học kỳ yêu cầu\")")
    void UTC260_getRegistrationHistory_semesterNotFound_throwAppException() {
        UUID unknownId = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(unknownId))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        assertThatThrownBy(() -> advisorRegistrationService.getRegistrationHistory(unknownId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
    }

    // ===== getAvailableAdvisors =====

    @Test
    @UnitTestCase(id = "UTC261", method = "getAvailableAdvisors", type = Type.NORMAL,
            precondition = "Học kỳ hiện tại có giảng viên active, maxStudents = 5, occupied = 2, pending = 1",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Danh sách 1 AvailableAdvisorResponse với remainingSlots = 3, pendingCount = 1")
    void UTC261_getAvailableAdvisors_validAdvisorWithRemainingQuota_returnList() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(advisorService.getActiveSemesterAdvisors(ongoingSemester.getId())).willReturn(List.of(semesterAdvisor));
        given(registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.singletonList(new Object[]{teacher.getId(), 1L}));
        given(registrationRepository.countOccupiedSlots(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(2L);

        List<AvailableAdvisorResponse> result =
                advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTeacherPublicId()).isEqualTo(teacher.getPublicId());
        assertThat(result.get(0).getOccupiedStudents()).isEqualTo(2L);
        assertThat(result.get(0).getRemainingSlots()).isEqualTo(3L);
        assertThat(result.get(0).getPendingCount()).isEqualTo(1L);
    }

    @Test
    @UnitTestCase(id = "UTC262", method = "getAvailableAdvisors", type = Type.BOUNDARY,
            precondition = "Danh sách phân công gồm GV đã đủ chỉ tiêu (occupied = 5/5), GV có maxStudents = null và GV bị khóa tài khoản",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Danh sách rỗng [] (loại bỏ toàn bộ giảng viên không còn chỉ tiêu hoặc bị khóa)")
    void UTC262_getAvailableAdvisors_fullQuotaOrInactiveOrNullMax_returnEmptyList() {
        Account lockedAcc = Account.builder().id(201L).status(false).build();
        Teacher lockedTeacher = Teacher.builder().id(21L).account(lockedAcc).build();
        SemesterAdvisor lockedSa = SemesterAdvisor.builder()
                .teacher(lockedTeacher).maxStudents(5).status(ActiveStatus.ACTIVE).build();

        Account nullMaxAcc = Account.builder().id(202L).status(true).build();
        Teacher nullMaxTeacher = Teacher.builder().id(22L).account(nullMaxAcc).build();
        SemesterAdvisor nullMaxSa = SemesterAdvisor.builder()
                .teacher(nullMaxTeacher).maxStudents(null).status(ActiveStatus.ACTIVE).build();

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(advisorService.getActiveSemesterAdvisors(ongoingSemester.getId()))
                .willReturn(List.of(semesterAdvisor, lockedSa, nullMaxSa));
        given(registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());
        given(registrationRepository.countOccupiedSlots(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(5L);
        given(registrationRepository.countOccupiedSlots(
                eq(ongoingSemester.getId()), eq(nullMaxTeacher.getId()), any()))
                .willReturn(0L);

        List<AvailableAdvisorResponse> result =
                advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId());

        assertThat(result).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC263", method = "getAvailableAdvisors", type = Type.BOUNDARY,
            precondition = "Giảng viên có maxStudents = 5 và occupied = 4 (còn đúng 1 chỉ tiêu tại biên)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Danh sách 1 AvailableAdvisorResponse với remainingSlots = 1")
    void UTC263_getAvailableAdvisors_oneSlotRemainingAtBoundary_returnAdvisor() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(advisorService.getActiveSemesterAdvisors(ongoingSemester.getId())).willReturn(List.of(semesterAdvisor));
        given(registrationRepository.countRegistrationsGroupedByLecturerAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());
        given(registrationRepository.countOccupiedSlots(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(4L);

        List<AvailableAdvisorResponse> result =
                advisorRegistrationService.getAvailableAdvisors(ongoingSemester.getPublicId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getRemainingSlots()).isEqualTo(1L);
    }

    @Test
    @UnitTestCase(id = "UTC264", method = "getAvailableAdvisors", type = Type.ABNORMAL,
            precondition = "Học kỳ truyền vào là null hoặc khác với học kỳ đang diễn ra",
            input = "semesterPublicId = 99999999-9999-9999-9999-999999999999",
            exception = "AppException: INVALID_REQUEST (\"Chỉ được xem danh sách giảng viên của học kỳ hiện tại\")")
    void UTC264_getAvailableAdvisors_semesterMismatch_throwAppException() {
        UUID otherSemesterId = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));

        assertThatThrownBy(() -> advisorRegistrationService.getAvailableAdvisors(otherSemesterId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    // ===== submit =====

    @Test
    @UnitTestCase(id = "UTC265", method = "submit", type = Type.NORMAL,
            precondition = "Sinh viên đủ điều kiện làm đồ án ở GĐ1, chưa có đơn, deadline đang mở, GV còn chỉ tiêu",
            input = "request = {teacherPublicId: 33333333-..., topicName: \"  Ứng dụng AI trong giáo dục  \"}",
            returns = "AdvisorRegistrationResponse với status = PENDING và topicName đã được trim")
    void UTC265_submit_validFirstRegistration_saveAndReturnResponse() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());
        request.setTopicName("  Ứng dụng AI trong giáo dục  ");

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlots(eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(2L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response = advisorRegistrationService.submit(request);

        ArgumentCaptor<AdvisorRegistration> captor = ArgumentCaptor.forClass(AdvisorRegistration.class);
        verify(registrationRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(RegistrationStatus.PENDING);
        assertThat(captor.getValue().getTopicName()).isEqualTo("Ứng dụng AI trong giáo dục");
        assertThat(response.getStatus()).isEqualTo("PENDING");
        assertThat(response.getTopicName()).isEqualTo("Ứng dụng AI trong giáo dục");
    }

    @Test
    @UnitTestCase(id = "UTC266", method = "submit", type = Type.NORMAL,
            precondition = "Đơn đăng ký gần nhất của sinh viên trong kỳ có trạng thái REJECTED, deadline vẫn đang mở",
            input = "request = {teacherPublicId: 33333333-..., topicName: \"Đề tài mới\"}",
            returns = "AdvisorRegistrationResponse của đơn mới với status = PENDING")
    void UTC266_submit_previousRegistrationRejected_allowNewSubmission() {
        AdvisorRegistration rejectedReg = AdvisorRegistration.builder()
                .id(1L).student(student).semester(ongoingSemester).status(RegistrationStatus.REJECTED).build();

        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());
        request.setTopicName("Đề tài mới");

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(rejectedReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlots(eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(1L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response = advisorRegistrationService.submit(request);

        assertThat(response.getStatus()).isEqualTo("PENDING");
        assertThat(response.getTopicName()).isEqualTo("Đề tài mới");
    }

    @Test
    @UnitTestCase(id = "UTC267", method = "submit", type = Type.BOUNDARY,
            precondition = "Sinh viên nộp đơn với topicName đúng 500 ký tự (biên trên hợp lệ)",
            input = "request = {teacherPublicId: 33333333-..., topicName: <chuỗi 500 ký tự 'a'>}",
            returns = "AdvisorRegistrationResponse lưu thành công với topicName dài 500 ký tự")
    void UTC267_submit_topicNameExactly500Chars_saveSuccessfully() {
        String topic500 = "a".repeat(500);
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());
        request.setTopicName(topic500);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlots(eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(0L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response = advisorRegistrationService.submit(request);

        assertThat(response.getTopicName()).hasSize(500);
    }

    @Test
    @UnitTestCase(id = "UTC268", method = "submit", type = Type.ABNORMAL,
            precondition = "Tài khoản sinh viên đang bị khóa (student.account.status = false)",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: FORBIDDEN (\"Tài khoản sinh viên đang bị khóa hoặc không hoạt động\")")
    void UTC268_submit_studentAccountLocked_throwAppException() {
        studentAccount.setStatus(false);
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC269", method = "submit", type = Type.ABNORMAL,
            precondition = "Sinh viên không có bản ghi ThesisTopic trong học kỳ đang diễn ra",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: FORBIDDEN (\"Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này\")")
    void UTC269_submit_noThesisTopicInSemester_throwAppException() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC270", method = "submit", type = Type.ABNORMAL,
            precondition = "ThesisTopic của sinh viên đang ở mốc STAGE_1_ADVISOR_ASSIGNED (không còn ở giai đoạn đăng ký GVHD)",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: FORBIDDEN (\"Bạn không ở giai đoạn đăng ký giảng viên hướng dẫn\")")
    void UTC270_submit_wrongThesisStage_throwAppException() {
        eligibleTopic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC271", method = "submit", type = Type.ABNORMAL,
            precondition = "ThesisTopic của sinh viên có status = DISQUALIFIED",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: FORBIDDEN (\"Đồ án của bạn không ở trạng thái được phép đăng ký GVHD\")")
    void UTC271_submit_topicNotInProgress_throwAppException() {
        eligibleTopic.setStatus(TopicStatus.DISQUALIFIED);
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC272", method = "submit", type = Type.ABNORMAL,
            precondition = "Học kỳ chưa cấu hình Deadline ADVISOR_REGISTRATION nào đang active",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: RESOURCE_NOT_FOUND (\"Chưa cấu hình thời hạn đăng ký GVHD cho học kỳ này\")")
    void UTC272_submit_noActiveDeadline_throwAppException() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC273", method = "submit", type = Type.ABNORMAL,
            precondition = "Deadline ADVISOR_REGISTRATION đã quá hạn (endDate < now)",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: FORBIDDEN (\"Đợt đăng ký GVHD chưa mở hoặc đã hết hạn\")")
    void UTC273_submit_deadlineExpired_throwAppException() {
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC274", method = "submit", type = Type.ABNORMAL,
            precondition = "Có 2 học kỳ cùng ở trạng thái ONGOING",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: SEMESTER_CONFIG_INVALID (\"Có nhiều hơn một học kỳ đang diễn ra\")")
    void UTC274_submit_multipleOpenDeadlines_throwAppException() {
        Semester secondOngoing = Semester.builder()
                .id(2L).status(SemesterStatus.ONGOING).build();
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester, secondOngoing));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_CONFIG_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC275", method = "submit", type = Type.ABNORMAL,
            precondition = "Sinh viên đã có đơn đăng ký đang ở trạng thái PENDING (chưa bị từ chối)",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: RESOURCE_ALREADY_EXISTS (\"Bạn đã có đơn đăng ký GVHD chưa bị từ chối, không thể tạo đơn mới\")")
    void UTC275_submit_alreadyHasActiveRegistration_throwAppException() {
        AdvisorRegistration pendingReg = AdvisorRegistration.builder()
                .id(1L).student(student).semester(ongoingSemester).status(RegistrationStatus.PENDING).build();
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(pendingReg));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RESOURCE_ALREADY_EXISTS);
    }

    @Test
    @UnitTestCase(id = "UTC276", method = "submit", type = Type.ABNORMAL,
            precondition = "Sinh viên đủ điều kiện nộp đơn nhưng request.teacherPublicId = null",
            input = "request = {teacherPublicId: null, topicName: \"Đề tài\"}",
            exception = "AppException: INVALID_REQUEST (\"Chưa chọn giảng viên hướng dẫn\")")
    void UTC276_submit_teacherPublicIdNull_throwAppException() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(null);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC277", method = "submit", type = Type.ABNORMAL,
            precondition = "advisorService.findSemesterAdvisorByTeacherPublicId trả về Optional.empty()",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: TEACHER_NOT_ASSIGNED_IN_SEMESTER (\"Giảng viên chưa được phân công hướng dẫn trong học kỳ này\")")
    void UTC277_submit_teacherNotAssignedInSemester_throwAppException() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
    }

    @Test
    @UnitTestCase(id = "UTC278", method = "submit", type = Type.ABNORMAL,
            precondition = "SemesterAdvisor của giảng viên có status = INACTIVE",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: INVALID_REQUEST (\"Giảng viên hiện không được phép nhận đăng ký trong học kỳ này\")")
    void UTC278_submit_semesterAdvisorInactive_throwAppException() {
        semesterAdvisor.setStatus(ActiveStatus.INACTIVE);
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC279", method = "submit", type = Type.ABNORMAL,
            precondition = "Tài khoản giảng viên hướng dẫn đang bị khóa (teacher.account.status = false)",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: TEACHER_ACCOUNT_INACTIVE (\"Tài khoản giảng viên đang bị khóa hoặc ngưng hoạt động\")")
    void UTC279_submit_teacherAccountInactive_throwAppException() {
        teacher.getAccount().setStatus(false);
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
    }

    @Test
    @UnitTestCase(id = "UTC280", method = "submit", type = Type.ABNORMAL,
            precondition = "Giảng viên đã đủ chỉ tiêu hướng dẫn (occupied = 5, maxStudents = 5)",
            input = "request = {teacherPublicId: 33333333-...}",
            exception = "AppException: ADVISOR_QUOTA_EXCEEDED (\"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này\")")
    void UTC280_submit_advisorQuotaExceeded_throwAppException() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlots(eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(5L);

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_QUOTA_EXCEEDED);
    }

    @Test
    @UnitTestCase(id = "UTC281", method = "submit", type = Type.ABNORMAL,
            precondition = "Sinh viên nhập tên đề tài dài 501 ký tự (vượt quá giới hạn 500 ký tự)",
            input = "request = {teacherPublicId: 33333333-..., topicName: <chuỗi 501 ký tự 'a'>}",
            exception = "AppException: INVALID_REQUEST (\"Tên đề tài không được vượt quá 500 ký tự\")")
    void UTC281_submit_topicNameTooLong_throwAppException() {
        SubmitAdvisorRegistrationRequest request = new SubmitAdvisorRegistrationRequest();
        request.setTeacherPublicId(teacher.getPublicId());
        request.setTopicName("a".repeat(501));

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlots(eq(ongoingSemester.getId()), eq(teacher.getId()), any()))
                .willReturn(1L);

        assertThatThrownBy(() -> advisorRegistrationService.submit(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    // ===== update =====

    @Test
    @UnitTestCase(id = "UTC282", method = "update", type = Type.NORMAL,
            precondition = "Sinh viên có đơn đang PENDING, deadline còn mở, giảng viên mới còn chỉ tiêu",
            input = "request = {semesterPublicId: 22222222-..., teacherPublicId: 33333333-..., topicName: \"Đề tài cập nhật\"}",
            returns = "AdvisorRegistrationResponse với thông tin giảng viên và tên đề tài đã cập nhật")
    void UTC282_update_validPendingRegistration_updateAndReturnResponse() {
        AdvisorRegistration existingReg = AdvisorRegistration.builder()
                .id(15L)
                .student(student)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .status(RegistrationStatus.PENDING)
                .topicName("Đề tài cũ")
                .build();

        UpdateAdvisorRegistrationRequest request = new UpdateAdvisorRegistrationRequest();
        request.setSemesterPublicId(ongoingSemester.getPublicId());
        request.setTeacherPublicId(teacher.getPublicId());
        request.setTopicName("Đề tài cập nhật");

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any(), eq(15L)))
                .willReturn(2L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response = advisorRegistrationService.update(request);

        assertThat(response.getTopicName()).isEqualTo("Đề tài cập nhật");
        assertThat(response.getTeacherPublicId()).isEqualTo(teacher.getPublicId());
        verify(registrationRepository).save(existingReg);
    }

    @Test
    @UnitTestCase(id = "UTC283", method = "update", type = Type.ABNORMAL,
            precondition = "request.semesterPublicId không khớp với học kỳ đang diễn ra",
            input = "request = {semesterPublicId: 99999999-..., teacherPublicId: 33333333-...}",
            exception = "AppException: INVALID_REQUEST (\"Học kỳ đăng ký không hợp lệ hoặc không còn là học kỳ hiện tại\")")
    void UTC283_update_semesterMismatch_throwAppException() {
        UpdateAdvisorRegistrationRequest request = new UpdateAdvisorRegistrationRequest();
        request.setSemesterPublicId(UUID.fromString("99999999-9999-9999-9999-999999999999"));
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC284", method = "update", type = Type.ABNORMAL,
            precondition = "Sinh viên chưa có đơn đăng ký nào trong học kỳ hiện tại",
            input = "request = {semesterPublicId: 22222222-..., teacherPublicId: 33333333-...}",
            exception = "AppException: REGISTRATION_NOT_FOUND (\"Bạn chưa có đơn đăng ký GVHD trong học kỳ hiện tại\")")
    void UTC284_update_registrationNotFound_throwAppException() {
        UpdateAdvisorRegistrationRequest request = new UpdateAdvisorRegistrationRequest();
        request.setSemesterPublicId(ongoingSemester.getPublicId());
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(Collections.emptyList());

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC285", method = "update", type = Type.ABNORMAL,
            precondition = "Đơn đăng ký hiện tại của sinh viên đang ở trạng thái TEACHER_APPROVED (không phải PENDING)",
            input = "request = {semesterPublicId: 22222222-..., teacherPublicId: 33333333-...}",
            exception = "AppException: REGISTRATION_STATUS_INVALID (\"Chỉ được cập nhật đơn khi trạng thái là Chờ duyệt\")")
    void UTC285_update_statusNotPending_throwAppException() {
        AdvisorRegistration approvedReg = AdvisorRegistration.builder()
                .id(15L).student(student).semester(ongoingSemester)
                .status(RegistrationStatus.TEACHER_APPROVED).build();

        UpdateAdvisorRegistrationRequest request = new UpdateAdvisorRegistrationRequest();
        request.setSemesterPublicId(ongoingSemester.getPublicId());
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(approvedReg));

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_STATUS_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC286", method = "update", type = Type.ABNORMAL,
            precondition = "Đơn đang PENDING nhưng Deadline gắn với đơn đã hết hạn",
            input = "request = {semesterPublicId: 22222222-..., teacherPublicId: 33333333-...}",
            exception = "AppException: FORBIDDEN (\"Đợt đăng ký GVHD chưa mở hoặc đã hết hạn\")")
    void UTC286_update_deadlineClosed_throwAppException() {
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        AdvisorRegistration existingReg = AdvisorRegistration.builder()
                .id(15L).student(student).semester(ongoingSemester)
                .deadline(openDeadline).status(RegistrationStatus.PENDING).build();

        UpdateAdvisorRegistrationRequest request = new UpdateAdvisorRegistrationRequest();
        request.setSemesterPublicId(ongoingSemester.getPublicId());
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC287", method = "update", type = Type.ABNORMAL,
            precondition = "Đơn đang PENDING, deadline còn mở nhưng giảng viên mới được chọn đã đủ chỉ tiêu (occupied = 5/5)",
            input = "request = {semesterPublicId: 22222222-..., teacherPublicId: 33333333-...}",
            exception = "AppException: ADVISOR_QUOTA_EXCEEDED (\"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này\")")
    void UTC287_update_newAdvisorQuotaFull_throwAppException() {
        AdvisorRegistration existingReg = AdvisorRegistration.builder()
                .id(15L).student(student).semester(ongoingSemester)
                .deadline(openDeadline).status(RegistrationStatus.PENDING).build();

        UpdateAdvisorRegistrationRequest request = new UpdateAdvisorRegistrationRequest();
        request.setSemesterPublicId(ongoingSemester.getPublicId());
        request.setTeacherPublicId(teacher.getPublicId());

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(existingReg));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any(), eq(15L)))
                .willReturn(5L);

        assertThatThrownBy(() -> advisorRegistrationService.update(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_QUOTA_EXCEEDED);
    }

    // ===== getRegistrationOverview =====

    @Test
    @UnitTestCase(id = "UTC288", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Sinh viên có ThesisTopic đã gán GVHD & tên đề tài chính thức; học kỳ có 1 Deadline đang mở",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với mentorName = \"Trần Bình\", topicName chính thức và deadlineStatus = \"OPEN\"")
    void UTC288_getRegistrationOverview_hasTopicAndOpenDeadline_returnOpenOverview() {
        ongoingSemester.setIsAdvisorAssignmentLocked(true);
        eligibleTopic.setLecturer(teacher);
        eligibleTopic.setName("Hệ thống quản lý đồ án TLU");

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.mentorName()).isEqualTo("Trần Bình");
        assertThat(overview.topicName()).isEqualTo("Hệ thống quản lý đồ án TLU");
        assertThat(overview.deadlineStatus()).isEqualTo("OPEN");
        assertThat(overview.isAssignmentLocked()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC289", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Học kỳ chưa cấu hình bất kỳ Deadline ADVISOR_REGISTRATION nào",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với deadlineStatus = \"NOT_CONFIGURED\"")
    void UTC289_getRegistrationOverview_noDeadlineConfigured_returnNotConfigured() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.empty());

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.deadlineStatus()).isEqualTo("NOT_CONFIGURED");
        assertThat(overview.deadlineName()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC290", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Học kỳ có Deadline ADVISOR_REGISTRATION đã quá endDate",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với deadlineStatus = \"CLOSED\"")
    void UTC290_getRegistrationOverview_deadlineClosed_returnClosedStatus() {
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.deadlineStatus()).isEqualTo("CLOSED");
    }

    @Test
    @UnitTestCase(id = "UTC291", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "Học kỳ có SemesterDeadline DANG_KY_GVHD chưa tới thời gian mở (startDate > now)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với deadlineStatus = \"NOT_STARTED\"")
    void UTC291_getRegistrationOverview_multipleOpenDeadlines_throwAppException() {
        openDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        openDeadline.setEndDate(LocalDateTime.now().plusDays(5));

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.deadlineStatus()).isEqualTo("NOT_STARTED");
    }

    // ===== countActiveRegistrationsByLecturer =====

    @Test
    @UnitTestCase(id = "UTC292", method = "countActiveRegistrationsByLecturer", type = Type.NORMAL,
            precondition = "registrationRepository.countAssignedByLecturer trả về 3",
            input = "semesterId = 1L; lecturerId = 20L",
            returns = "3L")
    void UTC292_countActiveRegistrationsByLecturer_validIds_returnCount() {
        given(registrationRepository.countAssignedByLecturer(eq(1L), eq(20L), any()))
                .willReturn(3L);

        long count = advisorRegistrationService.countActiveRegistrationsByLecturer(1L, 20L);

        assertThat(count).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC293", method = "countActiveRegistrationsByLecturer", type = Type.BOUNDARY,
            precondition = "Không cần dữ liệu trong DB",
            input = "semesterId = null; lecturerId = 20L",
            returns = "0L (không truy vấn repository khi tham số null)")
    void UTC293_countActiveRegistrationsByLecturer_nullParam_returnZero() {
        long count = advisorRegistrationService.countActiveRegistrationsByLecturer(null, 20L);

        assertThat(count).isZero();
        verify(registrationRepository, never()).countAssignedByLecturer(any(), any(), any());
    }

    // ===== getRegistrationOverview (bổ sung fallback topicName) =====

    @Test
    @UnitTestCase(id = "UTC381", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "ThesisTopic đã gán GVHD và advisorRegistration (HOD_APPROVED có topicName), nhưng ThesisTopic.name đang null (chưa qua GĐ2)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với mentorName = \"Trần Bình\" và topicName fallback từ advisorRegistration")
    void UTC381_getRegistrationOverview_topicNameNullWithLinkedRegistration_fallbackToLinkedTopicName() {
        AdvisorRegistration approvedReg = AdvisorRegistration.builder()
                .id(50L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher)
                .topicName("Nghiên cứu xây dựng hệ thống quản lý đồ án tốt nghiệp TLU")
                .status(RegistrationStatus.HOD_APPROVED)
                .build();

        eligibleTopic.setLecturer(teacher);
        eligibleTopic.setName(null);
        eligibleTopic.setAdvisorRegistration(approvedReg);
        ongoingSemester.setIsAdvisorAssignmentLocked(true);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.mentorName()).isEqualTo("Trần Bình");
        assertThat(overview.topicName())
                .isEqualTo("Nghiên cứu xây dựng hệ thống quản lý đồ án tốt nghiệp TLU");
        assertThat(overview.deadlineStatus()).isEqualTo("OPEN");
        assertThat(overview.isAssignmentLocked()).isTrue();
        verify(registrationRepository, never()).findHistoryForStudentAndSemester(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC382", method = "getRegistrationOverview", type = Type.NORMAL,
            precondition = "ThesisTopic đã gán GVHD nhưng name = null và advisorRegistration = null; lịch sử có đơn ASSIGNED_BY_HOD kèm topicName",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với mentorName = \"Trần Bình\" và topicName fallback từ đơn ASSIGNED_BY_HOD")
    void UTC382_getRegistrationOverview_topicNameAndLinkedRegNull_fallbackToApprovedHistory() {
        AdvisorRegistration pendingOld = AdvisorRegistration.builder()
                .id(51L)
                .student(student)
                .semester(ongoingSemester)
                .topicName("Đề tài cũ bị từ chối")
                .status(RegistrationStatus.REJECTED)
                .build();
        AdvisorRegistration assignedByHod = AdvisorRegistration.builder()
                .id(52L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher)
                .topicName("Hệ thống theo dõi tiến độ đồ án")
                .status(RegistrationStatus.ASSIGNED_BY_HOD)
                .build();

        eligibleTopic.setLecturer(teacher);
        eligibleTopic.setName(null);
        eligibleTopic.setAdvisorRegistration(null);
        ongoingSemester.setIsAdvisorAssignmentLocked(true);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedByHod, pendingOld));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.mentorName()).isEqualTo("Trần Bình");
        assertThat(overview.topicName()).isEqualTo("Hệ thống theo dõi tiến độ đồ án");
        assertThat(overview.deadlineStatus()).isEqualTo("OPEN");
        assertThat(overview.isAssignmentLocked()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC383", method = "getRegistrationOverview", type = Type.BOUNDARY,
            precondition = "ThesisTopic có name = null, advisorRegistration = null; lịch sử chỉ có đơn PENDING (chưa được TBM duyệt)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với topicName = null")
    void UTC383_getRegistrationOverview_onlyPendingHistory_topicNameRemainsNull() {
        AdvisorRegistration pendingReg = AdvisorRegistration.builder()
                .id(53L)
                .student(student)
                .semester(ongoingSemester)
                .lecturer(teacher)
                .topicName("Đề tài đang chờ duyệt")
                .status(RegistrationStatus.PENDING)
                .build();

        eligibleTopic.setName(null);
        eligibleTopic.setAdvisorRegistration(null);
        ongoingSemester.setIsAdvisorAssignmentLocked(true);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(pendingReg));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.mentorName()).isNull();
        assertThat(overview.topicName()).isNull();
        assertThat(overview.deadlineStatus()).isEqualTo("OPEN");
        assertThat(overview.isAssignmentLocked()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC384", method = "getRegistrationOverview", type = Type.BOUNDARY,
            precondition = "ThesisTopic đã gán GVHD & tên đề tài nhưng TBM chưa chốt danh sách (isAdvisorAssignmentLocked = false)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "RegistrationOverviewResponse với mentorName = null, topicName = null và isAssignmentLocked = false")
    void UTC384_getRegistrationOverview_assignmentNotLocked_mentorAndTopicNull() {
        ongoingSemester.setIsAdvisorAssignmentLocked(false);
        eligibleTopic.setLecturer(teacher);
        eligibleTopic.setName("Hệ thống quản lý đồ án TLU");

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicService.getTopicByStudentIdAndSemesterId(student.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(eligibleTopic));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        RegistrationOverviewResponse overview =
                advisorRegistrationService.getRegistrationOverview(ongoingSemester.getPublicId());

        assertThat(overview.mentorName()).isNull();
        assertThat(overview.topicName()).isNull();
        assertThat(overview.isAssignmentLocked()).isFalse();
        assertThat(overview.deadlineStatus()).isEqualTo("OPEN");
    }

    @Test
    @UnitTestCase(id = "UTC385", method = "autoRejectPendingForLecturerWhenQuotaFull", type = Type.NORMAL,
            precondition = "Giảng viên có đơn đăng ký PENDING trong học kỳ khi đạt chỉ tiêu tối đa",
            input = "semesterId = 1, lecturerId = 10",
            returns = "Chuyển đơn PENDING sang REJECTED và gửi thông báo cho sinh viên")
    void UTC385_autoRejectPendingForLecturerWhenQuotaFull_hasPending_rejectAndNotify() {
        AdvisorRegistration pendingReg = AdvisorRegistration.builder()
                .id(99L)
                .semester(ongoingSemester)
                .student(student)
                .lecturer(teacher)
                .status(RegistrationStatus.PENDING)
                .build();

        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                ongoingSemester.getId(), teacher.getId(), RegistrationStatus.PENDING))
                .willReturn(List.of(pendingReg));

        advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(ongoingSemester.getId(), teacher.getId());

        assertThat(pendingReg.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(pendingReg.getProcessedAt()).isNotNull();
        verify(registrationRepository).saveAll(List.of(pendingReg));
        verify(notificationService).pushNotification(any(String.class), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC386", method = "autoRejectPendingForLecturerWhenQuotaFull", type = Type.BOUNDARY,
            precondition = "Không có đơn đăng ký PENDING nào gửi đến giảng viên trong học kỳ",
            input = "semesterId = 1, lecturerId = 10",
            returns = "Không thực hiện cập nhật hay gửi thông báo")
    void UTC386_autoRejectPendingForLecturerWhenQuotaFull_noPending_doNothing() {
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                ongoingSemester.getId(), teacher.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());

        advisorRegistrationService.autoRejectPendingForLecturerWhenQuotaFull(ongoingSemester.getId(), teacher.getId());

        verify(registrationRepository, never()).saveAll(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC387", method = "getRegistrationHistory", type = Type.NORMAL,
            precondition = "TBM chưa chốt danh sách (isAdvisorAssignmentLocked = false), sinh viên có đơn HOD_APPROVED",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Đơn HOD_APPROVED được mask thành TEACHER_APPROVED với mô tả 'GV đã chấp thuận'")
    void UTC387_getRegistrationHistory_assignmentNotLocked_masksHodApprovedToTeacherApproved() {
        ongoingSemester.setIsAdvisorAssignmentLocked(false);
        AdvisorRegistration hodApprovedReg = AdvisorRegistration.builder()
                .id(10L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.HOD_APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(hodApprovedReg));

        List<AdvisorRegistrationResponse> history =
                advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED.name());
        assertThat(history.get(0).getStatusDescription()).isEqualTo(RegistrationStatus.TEACHER_APPROVED.getDescription());
    }

    @Test
    @UnitTestCase(id = "UTC388", method = "getRegistrationHistory", type = Type.NORMAL,
            precondition = "TBM chưa chốt danh sách (isAdvisorAssignmentLocked = false), sinh viên có đơn do TBM gán ASSIGNED_BY_HOD",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Ẩn hoàn toàn đơn ASSIGNED_BY_HOD khỏi danh sách lịch sử trả về")
    void UTC388_getRegistrationHistory_assignmentNotLocked_filtersAssignedByHod() {
        ongoingSemester.setIsAdvisorAssignmentLocked(false);
        AdvisorRegistration assignedReg = AdvisorRegistration.builder()
                .id(11L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.ASSIGNED_BY_HOD).build();
        AdvisorRegistration oldRejectedReg = AdvisorRegistration.builder()
                .id(9L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.REJECTED).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg, oldRejectedReg));

        List<AdvisorRegistrationResponse> history =
                advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(history).hasSize(1);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.REJECTED.name());
    }

    @Test
    @UnitTestCase(id = "UTC389", method = "getCurrentRegistration", type = Type.NORMAL,
            precondition = "TBM chưa chốt danh sách (isAdvisorAssignmentLocked = false), đơn mới nhất là ASSIGNED_BY_HOD và đơn cũ là HOD_APPROVED",
            input = "Không có tham số",
            returns = "Bỏ qua ASSIGNED_BY_HOD, trả về đơn HOD_APPROVED được mask thành TEACHER_APPROVED")
    void UTC389_getCurrentRegistration_assignmentNotLocked_skipsAssignedByHodAndMasksHodApproved() {
        ongoingSemester.setIsAdvisorAssignmentLocked(false);
        AdvisorRegistration assignedReg = AdvisorRegistration.builder()
                .id(12L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.ASSIGNED_BY_HOD).build();
        AdvisorRegistration hodApprovedReg = AdvisorRegistration.builder()
                .id(10L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.HOD_APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg, hodApprovedReg));

        AdvisorRegistrationResponse response = advisorRegistrationService.getCurrentRegistration();

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(RegistrationStatus.TEACHER_APPROVED.name());
        assertThat(response.getStatusDescription()).isEqualTo(RegistrationStatus.TEACHER_APPROVED.getDescription());
    }

    @Test
    @UnitTestCase(id = "UTC390", method = "getRegistrationHistory", type = Type.NORMAL,
            precondition = "TBM đã chốt danh sách (isAdvisorAssignmentLocked = true), sinh viên có đơn HOD_APPROVED và ASSIGNED_BY_HOD",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "Hiển thị đầy đủ tất cả đơn đúng trạng thái thực tế HOD_APPROVED và ASSIGNED_BY_HOD")
    void UTC390_getRegistrationHistory_assignmentLocked_returnsAllWithRealStatus() {
        ongoingSemester.setIsAdvisorAssignmentLocked(true);
        AdvisorRegistration hodApprovedReg = AdvisorRegistration.builder()
                .id(10L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.HOD_APPROVED).build();
        AdvisorRegistration assignedReg = AdvisorRegistration.builder()
                .id(11L).student(student).lecturer(teacher).semester(ongoingSemester)
                .status(RegistrationStatus.ASSIGNED_BY_HOD).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(studentRepository.findByAccountId(studentAccount.getId())).willReturn(Optional.of(student));
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(registrationRepository.findHistoryForStudentAndSemester(student.getId(), ongoingSemester.getId()))
                .willReturn(List.of(assignedReg, hodApprovedReg));

        List<AdvisorRegistrationResponse> history =
                advisorRegistrationService.getRegistrationHistory(ongoingSemester.getPublicId());

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD.name());
        assertThat(history.get(1).getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED.name());
    }
}


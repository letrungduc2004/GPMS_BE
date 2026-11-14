package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorRegistrationMapper;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
class TeacherAdvisorRegistrationServiceImplTest {

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private TeacherService teacherService;

    @Mock
    private AdvisorRegistrationRepository registrationRepository;

    @Mock
    private AdvisorService advisorService;

    @Spy
    private AdvisorRegistrationMapper mapper = new AdvisorRegistrationMapper();

    @Mock
    private NotificationService notificationService;

    @Mock
    private DeadlineCheckService deadlineCheckService;

    @Mock
    private SemesterService semesterService;

    @Mock
    private ThesisTopicService thesisTopicService;

    @InjectMocks
    private TeacherAdvisorRegistrationServiceImpl teacherRegistrationService;

    private Account teacherAccount;
    private Teacher teacher;
    private Account studentAccount;
    private Student student;
    private Semester ongoingSemester;
    private SemesterAdvisor semesterAdvisor;
    private SemesterDeadline openDeadline;
    private AdvisorRegistration pendingRegistration;

    @BeforeEach
    void setUp() {
        teacherAccount = Account.builder()
                .id(200L)
                .email("gv01@tlu.edu.vn")
                .firstName("Bình")
                .lastName("Trần")
                .status(true)
                .build();

        teacher = Teacher.builder()
                .id(20L)
                .publicId(UUID.fromString("33333333-3333-3333-3333-333333333333"))
                .teacherCode("GV001")
                .account(teacherAccount)
                .build();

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

        pendingRegistration = AdvisorRegistration.builder()
                .id(50L)
                .publicId(UUID.fromString("44444444-4444-4444-4444-444444444444"))
                .student(student)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .deadline(openDeadline)
                .topicName("Hệ thống quản lý đồ án")
                .status(RegistrationStatus.PENDING)
                .build();
    }

    // ===== getAllRegistrations =====

    @Test
    @UnitTestCase(id = "UTC294", method = "getAllRegistrations", type = Type.NORMAL,
            precondition = "Giảng viên đang đăng nhập hợp lệ, có 1 đơn PENDING trong kỳ, tổng cộng 3 đơn",
            input = "semesterPublicId = 22222222-...; status = PENDING; keyword = \"An\"",
            returns = "TeacherAdvisorRegistrationListResponse với registrations.size = 1, pendingCount = 1, approvedCount = 1, rejectedCount = 1, totalCount = 3")
    void UTC294_getAllRegistrations_validFilter_returnListAndCounts() {
        UUID semPublicId = ongoingSemester.getPublicId();
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByTeacherAndSemesterAndStatus(
                teacher.getId(), semPublicId, RegistrationStatus.PENDING, "An"))
                .willReturn(List.of(pendingRegistration));
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                teacher.getId(), semPublicId, RegistrationStatus.PENDING)).willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                teacher.getId(),
                semPublicId,
                List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED))).willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                teacher.getId(),
                semPublicId,
                List.of(RegistrationStatus.REJECTED, RegistrationStatus.HOD_REJECTED))).willReturn(1L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicId(
                teacher.getId(), semPublicId)).willReturn(3L);

        TeacherAdvisorRegistrationListResponse result =
                teacherRegistrationService.getAllRegistrations(semPublicId, RegistrationStatus.PENDING, "An");

        assertThat(result.getRegistrations()).hasSize(1);
        assertThat(result.getPendingCount()).isEqualTo(1L);
        assertThat(result.getApprovedCount()).isEqualTo(1L);
        assertThat(result.getRejectedCount()).isEqualTo(1L);
        assertThat(result.getTotalCount()).isEqualTo(3L);
    }

    @Test
    @UnitTestCase(id = "UTC295", method = "getAllRegistrations", type = Type.BOUNDARY,
            precondition = "Giảng viên chưa có đơn đăng ký nào được gửi đến trong học kỳ",
            input = "semesterPublicId = 22222222-...; status = null; keyword = null",
            returns = "TeacherAdvisorRegistrationListResponse với registrations rỗng [] và mọi bộ đếm = 0")
    void UTC295_getAllRegistrations_noRegistrations_returnEmptyAndZeroCounts() {
        UUID semPublicId = ongoingSemester.getPublicId();
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByTeacherAndSemesterAndStatus(
                teacher.getId(), semPublicId, null, null))
                .willReturn(Collections.emptyList());
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                teacher.getId(), semPublicId, RegistrationStatus.PENDING)).willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                teacher.getId(),
                semPublicId,
                List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED))).willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatusIn(
                teacher.getId(),
                semPublicId,
                List.of(RegistrationStatus.REJECTED, RegistrationStatus.HOD_REJECTED))).willReturn(0L);
        given(registrationRepository.countByLecturer_IdAndSemester_PublicId(
                teacher.getId(), semPublicId)).willReturn(0L);

        TeacherAdvisorRegistrationListResponse result =
                teacherRegistrationService.getAllRegistrations(semPublicId, null, null);

        assertThat(result.getRegistrations()).isEmpty();
        assertThat(result.getTotalCount()).isZero();
    }

    @Test
    @UnitTestCase(id = "UTC296", method = "getAllRegistrations", type = Type.ABNORMAL,
            precondition = "authenticationService.getAccountInfo trả về null",
            input = "semesterPublicId = 22222222-...; status = null; keyword = null",
            exception = "AppException: UNAUTHORIZED (\"Không tìm thấy thông tin tài khoản đăng nhập\")")
    void UTC296_getAllRegistrations_unauthenticated_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> teacherRegistrationService.getAllRegistrations(
                ongoingSemester.getPublicId(), null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @UnitTestCase(id = "UTC297", method = "getAllRegistrations", type = Type.ABNORMAL,
            precondition = "Tài khoản đang đăng nhập không có hồ sơ Teacher (findTeacherByEmail trả về Optional.empty())",
            input = "semesterPublicId = 22222222-...; status = null; keyword = null",
            exception = "AppException: FORBIDDEN (\"Tài khoản hiện tại không phải là giảng viên\")")
    void UTC297_getAllRegistrations_accountNotTeacher_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherRegistrationService.getAllRegistrations(
                ongoingSemester.getPublicId(), null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // ===== getRegistrationDetail =====

    @Test
    @UnitTestCase(id = "UTC298", method = "getRegistrationDetail", type = Type.NORMAL,
            precondition = "Đơn đăng ký tồn tại và thuộc về giảng viên đang đăng nhập",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            returns = "AdvisorRegistrationResponse của đơn đăng ký")
    void UTC298_getRegistrationDetail_found_returnResponse() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));

        AdvisorRegistrationResponse response =
                teacherRegistrationService.getRegistrationDetail(pendingRegistration.getPublicId());

        assertThat(response.getRegistrationPublicId()).isEqualTo(pendingRegistration.getPublicId());
        assertThat(response.getStudentCode()).isEqualTo("2251172001");
    }

    @Test
    @UnitTestCase(id = "UTC299", method = "getRegistrationDetail", type = Type.ABNORMAL,
            precondition = "Đơn không tồn tại hoặc không thuộc giảng viên đang đăng nhập",
            input = "publicId = 99999999-9999-9999-9999-999999999999",
            exception = "AppException: REGISTRATION_NOT_FOUND (\"Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập\")")
    void UTC299_getRegistrationDetail_notFoundOrNotOwned_throwAppException() {
        UUID unknownId = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(unknownId, teacher.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherRegistrationService.getRegistrationDetail(unknownId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
    }

    // ===== approveRegistration =====

    @Test
    @UnitTestCase(id = "UTC300", method = "approveRegistration", type = Type.NORMAL,
            precondition = "Đơn đang PENDING, học kỳ ONGOING, deadline mở, giảng viên còn quota (occupied = 2/5)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            returns = "AdvisorRegistrationResponse với status = TEACHER_APPROVED và processedAt khác null")
    void UTC300_approveRegistration_validPendingAndAvailableQuota_approveSuccessfully() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any(), eq(pendingRegistration.getId())))
                .willReturn(2L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response =
                teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId());

        assertThat(response.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(response.getProcessedAt()).isNotNull();
        verify(registrationRepository).save(pendingRegistration);
        verify(notificationService).pushNotification(any(), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC301", method = "approveRegistration", type = Type.BOUNDARY,
            precondition = "Giảng viên còn đúng 1 suất cuối cùng (occupiedSlots = 4, maxStudents = 5)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            returns = "AdvisorRegistrationResponse với status = TEACHER_APPROVED")
    void UTC301_approveRegistration_lastRemainingQuotaSlot_approveSuccessfully() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any(), eq(pendingRegistration.getId())))
                .willReturn(4L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response =
                teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId());

        assertThat(response.getStatus()).isEqualTo("TEACHER_APPROVED");
        verify(notificationService).pushNotification(any(), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC302", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Đơn đăng ký đã ở trạng thái TEACHER_APPROVED (không phải PENDING)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: REGISTRATION_STATUS_INVALID (\"Đơn đăng ký này đã được xử lý trước đó\")")
    void UTC302_approveRegistration_notPending_throwAppException() {
        pendingRegistration.setStatus(RegistrationStatus.TEACHER_APPROVED);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_STATUS_INVALID);
        verify(registrationRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC303", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Học kỳ của đơn đăng ký đã kết thúc (status = COMPLETED)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: FORBIDDEN (\"Học kỳ không còn trong thời gian xử lý đơn đăng ký GVHD\")")
    void UTC303_approveRegistration_semesterNotOngoing_throwAppException() {
        ongoingSemester.setStatus(SemesterStatus.COMPLETED);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC304", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Deadline ADVISOR_REGISTRATION của học kỳ đã hết hạn",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: FORBIDDEN (\"Đã hết thời hạn xử lý đơn đăng ký GVHD\")")
    void UTC304_approveRegistration_deadlineExpired_throwAppException() {
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC305", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "advisorService.findSemesterAdvisorByTeacherPublicId trả về Optional.empty()",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: TEACHER_NOT_ASSIGNED_IN_SEMESTER (\"Giảng viên chưa được phân bổ quota trong học kỳ này\")")
    void UTC305_approveRegistration_teacherNotAssignedInSemester_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
    }

    @Test
    @UnitTestCase(id = "UTC306", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "SemesterAdvisor của giảng viên có status = INACTIVE",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: INVALID_REQUEST (\"Quota hướng dẫn của giảng viên hiện không hoạt động\")")
    void UTC306_approveRegistration_quotaInactive_throwAppException() {
        semesterAdvisor.setStatus(ActiveStatus.INACTIVE);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC307", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "SemesterAdvisor có maxStudents = 0 (chưa cấu hình hợp lệ)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: INVALID_REQUEST (\"Quota hướng dẫn của giảng viên chưa được cấu hình hợp lệ\")")
    void UTC307_approveRegistration_maxStudentsZeroOrNull_throwAppException() {
        semesterAdvisor.setMaxStudents(0);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @UnitTestCase(id = "UTC308", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Giảng viên đã đủ số lượng sinh viên hướng dẫn (occupiedSlots = 5, maxStudents = 5)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: ADVISOR_QUOTA_EXCEEDED (\"Giảng viên đã đủ số lượng sinh viên hướng dẫn, không thể duyệt đơn\")")
    void UTC308_approveRegistration_quotaFull_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any(), eq(pendingRegistration.getId())))
                .willReturn(5L);

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_QUOTA_EXCEEDED);
        verify(registrationRepository, never()).save(any());
    }

    // ===== rejectRegistration =====

    @Test
    @UnitTestCase(id = "UTC309", method = "rejectRegistration", type = Type.NORMAL,
            precondition = "Đơn đang PENDING, còn hạn xử lý, sinh viên có tài khoản hợp lệ",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            returns = "AdvisorRegistrationResponse với status = REJECTED; gọi notificationService.pushNotification 1 lần tới tài khoản sinh viên")
    void UTC309_rejectRegistration_validPending_rejectAndPushNotification() {
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        AdvisorRegistrationResponse response =
                teacherRegistrationService.rejectRegistration(pendingRegistration.getPublicId());

        assertThat(response.getStatus()).isEqualTo("REJECTED");
        assertThat(response.getProcessedAt()).isNotNull();
        verify(registrationRepository).save(pendingRegistration);
        verify(notificationService).pushNotification(any(), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC310", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Đơn không tồn tại hoặc không thuộc giảng viên hiện tại",
            input = "publicId = 99999999-9999-9999-9999-999999999999",
            exception = "AppException: REGISTRATION_NOT_FOUND (\"Không tìm thấy đơn đăng ký hoặc bạn không có quyền truy cập\")")
    void UTC310_rejectRegistration_notFound_throwAppException() {
        UUID unknownId = UUID.fromString("99999999-9999-9999-9999-999999999999");
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(unknownId, teacher.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> teacherRegistrationService.rejectRegistration(unknownId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC311", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Đơn đăng ký đã ở trạng thái REJECTED trước đó",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: REGISTRATION_STATUS_INVALID (\"Đơn đăng ký này đã được xử lý trước đó\")")
    void UTC311_rejectRegistration_alreadyProcessed_throwAppException() {
        pendingRegistration.setStatus(RegistrationStatus.REJECTED);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));

        assertThatThrownBy(() -> teacherRegistrationService.rejectRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REGISTRATION_STATUS_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC312", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Đã hết thời hạn xử lý đơn đăng ký GVHD (deadline đã đóng)",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: FORBIDDEN (\"Đã hết thời hạn xử lý đơn đăng ký GVHD\")")
    void UTC312_rejectRegistration_deadlineClosed_throwAppException() {
        openDeadline.setEndDate(LocalDateTime.now().minusDays(1));
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> teacherRegistrationService.rejectRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    @UnitTestCase(id = "UTC313", method = "rejectRegistration", type = Type.ABNORMAL,
            precondition = "Đơn đăng ký có student.account = null",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: STUDENT_NOT_FOUND (\"Không tìm thấy tài khoản sinh viên để gửi thông báo\")")
    void UTC313_rejectRegistration_studentAccountMissing_throwAppException() {
        student.setAccount(null);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> teacherRegistrationService.rejectRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(notificationService, never()).pushNotification(any(), any());
    }

    // ===== getRegistrationDeadline =====

    @Test
    @UnitTestCase(id = "UTC314", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ có 1 Deadline ADVISOR_REGISTRATION đang mở",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "AdvisorRegistrationDeadlineResponse với status = \"OPEN\"")
    void UTC314_getRegistrationDeadline_openDeadline_returnOpenStatus() {
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        AdvisorRegistrationDeadlineResponse response =
                teacherRegistrationService.getRegistrationDeadline(ongoingSemester.getPublicId());

        assertThat(response.getStatus()).isEqualTo("OPEN");
        assertThat(response.getName()).isEqualTo("Đăng ký GVHD");
    }

    @Test
    @UnitTestCase(id = "UTC315", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ chưa có Deadline ADVISOR_REGISTRATION nào",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "AdvisorRegistrationDeadlineResponse với status = \"NOT_CONFIGURED\"")
    void UTC315_getRegistrationDeadline_noDeadline_returnNotConfigured() {
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.empty());

        AdvisorRegistrationDeadlineResponse response =
                teacherRegistrationService.getRegistrationDeadline(ongoingSemester.getPublicId());

        assertThat(response.getStatus()).isEqualTo("NOT_CONFIGURED");
        assertThat(response.getName()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC316", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ có SemesterDeadline DANG_KY_GVHD chưa điền ngày bắt đầu/kết thúc (startDate = null, endDate = null)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "AdvisorRegistrationDeadlineResponse với status = \"INACTIVE\"")
    void UTC316_getRegistrationDeadline_inactiveDeadline_returnInactiveStatus() {
        openDeadline.setStartDate(null);
        openDeadline.setEndDate(null);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        AdvisorRegistrationDeadlineResponse response =
                teacherRegistrationService.getRegistrationDeadline(ongoingSemester.getPublicId());

        assertThat(response.getStatus()).isEqualTo("INACTIVE");
    }

    @Test
    @UnitTestCase(id = "UTC317", method = "getRegistrationDeadline", type = Type.NORMAL,
            precondition = "Học kỳ có SemesterDeadline DANG_KY_GVHD chưa tới thời gian mở (startDate > now)",
            input = "semesterPublicId = 22222222-2222-2222-2222-222222222222",
            returns = "AdvisorRegistrationDeadlineResponse với status = \"NOT_STARTED\"")
    void UTC317_getRegistrationDeadline_multipleOpenDeadlines_throwAppException() {
        openDeadline.setStartDate(LocalDateTime.now().plusDays(1));
        openDeadline.setEndDate(LocalDateTime.now().plusDays(5));

        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        AdvisorRegistrationDeadlineResponse response =
                teacherRegistrationService.getRegistrationDeadline(ongoingSemester.getPublicId());

        assertThat(response.getStatus()).isEqualTo("NOT_STARTED");
    }

    // ===== auto-reject khi đủ chỉ tiêu & hết hạn DANG_KY_GVHD (UTC352 - UTC355) =====

    @Test
    @UnitTestCase(id = "UTC352", method = "approveRegistration", type = Type.NORMAL,
            precondition = "Giảng viên còn đúng 1 suất cuối (occupiedSlots = 4, maxStudents = 5) và còn 2 đơn PENDING khác gửi tới giảng viên này",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            returns = "AdvisorRegistrationResponse với status = TEACHER_APPROVED; 2 đơn PENDING còn lại chuyển sang REJECTED, gọi saveAll và pushNotification tới từng sinh viên đó")
    void UTC352_approveRegistration_reachesMaxQuota_autoRejectRemainingPendingAndNotify() {
        Account otherStudentAcc1 = Account.builder().id(101L).email("sv02@gmail.com").status(true).build();
        Student otherStudent1 = Student.builder().id(11L).studentCode("2251172002").account(otherStudentAcc1).build();
        AdvisorRegistration otherPending1 = AdvisorRegistration.builder()
                .id(51L)
                .publicId(UUID.fromString("55555555-5555-5555-5555-555555555551"))
                .student(otherStudent1)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .status(RegistrationStatus.PENDING)
                .build();

        Account otherStudentAcc2 = Account.builder().id(102L).email("sv03@gmail.com").status(true).build();
        Student otherStudent2 = Student.builder().id(12L).studentCode("2251172003").account(otherStudentAcc2).build();
        AdvisorRegistration otherPending2 = AdvisorRegistration.builder()
                .id(52L)
                .publicId(UUID.fromString("55555555-5555-5555-5555-555555555552"))
                .student(otherStudent2)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .status(RegistrationStatus.PENDING)
                .build();

        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(advisorService.findSemesterAdvisorByTeacherPublicId(ongoingSemester.getId(), teacher.getPublicId()))
                .willReturn(Optional.of(semesterAdvisor));
        given(registrationRepository.countOccupiedSlotsExcludingRegistration(
                eq(ongoingSemester.getId()), eq(teacher.getId()), any(), eq(pendingRegistration.getId())))
                .willReturn(4L);
        given(registrationRepository.save(any(AdvisorRegistration.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(registrationRepository.findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(
                ongoingSemester.getId(), teacher.getId(), RegistrationStatus.PENDING))
                .willReturn(List.of(otherPending1, otherPending2));

        AdvisorRegistrationResponse response =
                teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId());

        assertThat(response.getStatus()).isEqualTo("TEACHER_APPROVED");
        assertThat(otherPending1.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(otherPending1.getProcessedAt()).isNotNull();
        assertThat(otherPending2.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(otherPending2.getProcessedAt()).isNotNull();
        verify(registrationRepository).saveAll(List.of(otherPending1, otherPending2));
        verify(notificationService).pushNotification(any(), eq(studentAccount));
        verify(notificationService).pushNotification(any(), eq(otherStudentAcc1));
        verify(notificationService).pushNotification(any(), eq(otherStudentAcc2));
    }

    @Test
    @UnitTestCase(id = "UTC353", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.NORMAL,
            precondition = "Có học kỳ ONGOING, mốc DANG_KY_GVHD đã hết hạn (endDate < now), còn 2 đơn PENDING trong kỳ",
            input = "Không có",
            returns = "void; chuyển 2 đơn PENDING sang REJECTED, gọi saveAll và pushNotification tới từng sinh viên")
    void UTC353_processExpiredAdvisorRegistrationDeadlines_deadlineExpired_rejectAllPendingAndNotify() {
        openDeadline.setEndDate(LocalDateTime.now().minusHours(1));

        Account secondStudentAcc = Account.builder().id(103L).email("sv04@gmail.com").status(true).build();
        Student secondStudent = Student.builder().id(13L).studentCode("2251172004").account(secondStudentAcc).build();
        AdvisorRegistration secondPending = AdvisorRegistration.builder()
                .id(53L)
                .publicId(UUID.fromString("66666666-6666-6666-6666-666666666663"))
                .student(secondStudent)
                .lecturer(teacher)
                .semester(ongoingSemester)
                .status(RegistrationStatus.PENDING)
                .build();

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(List.of(pendingRegistration, secondPending));

        teacherRegistrationService.processExpiredAdvisorRegistrationDeadlines();

        assertThat(pendingRegistration.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(pendingRegistration.getProcessedAt()).isNotNull();
        assertThat(secondPending.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(secondPending.getProcessedAt()).isNotNull();
        verify(registrationRepository).saveAll(List.of(pendingRegistration, secondPending));
        verify(notificationService).pushNotification(any(), eq(studentAccount));
        verify(notificationService).pushNotification(any(), eq(secondStudentAcc));
    }

    @Test
    @UnitTestCase(id = "UTC354", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.BOUNDARY,
            precondition = "Có học kỳ ONGOING nhưng mốc DANG_KY_GVHD vẫn đang mở (endDate > now)",
            input = "Không có",
            returns = "void; không truy vấn đơn PENDING, không gọi saveAll hoặc pushNotification")
    void UTC354_processExpiredAdvisorRegistrationDeadlines_deadlineStillOpen_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        teacherRegistrationService.processExpiredAdvisorRegistrationDeadlines();

        verify(registrationRepository, never()).findAllWithDetailsBySemesterIdAndStatus(any(), any());
        verify(registrationRepository, never()).saveAll(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC355", method = "processExpiredAdvisorRegistrationDeadlines", type = Type.BOUNDARY,
            precondition = "Mốc DANG_KY_GVHD đã hết hạn nhưng không còn đơn PENDING nào trong kỳ",
            input = "Không có",
            returns = "void; không gọi saveAll và không gửi thông báo")
    void UTC355_processExpiredAdvisorRegistrationDeadlines_noPendingRegistrations_noSave() {
        openDeadline.setEndDate(LocalDateTime.now().minusHours(1));

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(registrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                ongoingSemester.getId(), RegistrationStatus.PENDING))
                .willReturn(Collections.emptyList());

        teacherRegistrationService.processExpiredAdvisorRegistrationDeadlines();

        verify(registrationRepository, never()).saveAll(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(id = "UTC356", method = "approveRegistration", type = Type.ABNORMAL,
            precondition = "Đơn đăng ký có student.account = null",
            input = "publicId = 44444444-4444-4444-4444-444444444444",
            exception = "AppException: STUDENT_NOT_FOUND (\"Không tìm thấy tài khoản sinh viên để gửi thông báo\")")
    void UTC356_approveRegistration_studentAccountMissing_throwAppException() {
        student.setAccount(null);
        given(authenticationService.getAccountInfo()).willReturn(teacherAccount);
        given(teacherService.findTeacherByEmail(teacherAccount.getEmail())).willReturn(Optional.of(teacher));
        given(registrationRepository.findByPublicIdAndLecturerId(
                pendingRegistration.getPublicId(), teacher.getId()))
                .willReturn(Optional.of(pendingRegistration));
        given(deadlineCheckService.getDangKyGvhdDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> teacherRegistrationService.approveRegistration(pendingRegistration.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDENT_NOT_FOUND);
        verify(notificationService, never()).pushNotification(any(), any());
    }
}


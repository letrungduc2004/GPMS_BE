package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.*;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorAssignmentWorkspaceResponse;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorAssignmentMapping;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdvisorAssignmentServiceImplTest {

    @Mock
    private AdvisorRegistrationRepository advisorRegistrationRepository;

    @Mock
    private ThesisTopicService thesisTopicService;

    @Mock
    private AdvisorService advisorService;

    @Mock
    private SemesterService semesterService;

    @Mock
    private TeacherService teacherService;

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private MajorScopeResolver majorScopeResolver;

    @Spy
    private AdvisorAssignmentMapping advisorAssignmentMapping = Mappers.getMapper(AdvisorAssignmentMapping.class);

    @Mock
    private DeadlineCheckService deadlineCheckService;

    @Mock
    private SemesterAdvisorRepository semesterAdvisorRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private AdvisorAssignmentServiceImpl advisorAssignmentService;

    private Semester semester;
    private Major major;
    private Account hodAccount;
    private Teacher teacher1;
    private Teacher teacher2;
    private SemesterAdvisor sa1;
    private SemesterAdvisor sa2;
    private Student student1;
    private ThesisTopic topic1;
    private SemesterDeadline expiredDeadline;
    private SemesterDeadline activeDeadline;

    @BeforeEach
    void setUp() {
        major = Major.builder().id(1L).publicId(UUID.randomUUID()).code("7480103").name("Kỹ thuật phần mềm").build();

        semester = Semester.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .name("Học kỳ 1 năm học 2026-2027")
                .status(SemesterStatus.ONGOING)
                .isAdvisorAssignmentLocked(false)
                .build();

        Role hodRole = new Role();
        hodRole.setName("HEAD_OF_MAJOR");

        hodAccount = Account.builder()
                .id(99L)
                .email("hod@tlu.edu.vn")
                .firstName("Trưởng")
                .lastName("Bộ Môn")
                .roles(Set.of(hodRole))
                .build();

        Account acc1 = Account.builder().id(11L).email("gv1@tlu.edu.vn").firstName("Nguyễn Văn").lastName("A").build();
        teacher1 = Teacher.builder().id(101L).publicId(UUID.randomUUID()).teacherCode("GV101").organization("Trường Đại học Thủy lợi").major(major).account(acc1).build();

        Account acc2 = Account.builder().id(12L).email("gv2@tlu.edu.vn").firstName("Trần Thị").lastName("B").build();
        teacher2 = Teacher.builder().id(102L).publicId(UUID.randomUUID()).teacherCode("GV102").organization("Trường Đại học Thủy lợi").major(major).account(acc2).build();

        sa1 = SemesterAdvisor.builder().id(1L).semester(semester).teacher(teacher1).maxStudents(5).status(ActiveStatus.ACTIVE).build();
        sa2 = SemesterAdvisor.builder().id(2L).semester(semester).teacher(teacher2).maxStudents(5).status(ActiveStatus.ACTIVE).build();

        Account stuAcc1 = Account.builder().id(21L).email("sv1@tlu.edu.vn").firstName("Lê").lastName("Văn C").build();
        student1 = Student.builder().id(201L).publicId(UUID.randomUUID()).studentCode("SV201").major(major).account(stuAcc1).build();

        topic1 = ThesisTopic.builder()
                .id(301L)
                .publicId(UUID.randomUUID())
                .name("Nghiên cứu ứng dụng AI trong quản lý đề tài")
                .student(student1)
                .semester(semester)
                .build();

        expiredDeadline = SemesterDeadline.builder()
                .id(1L)
                .semester(semester)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusDays(1)) // Đã kết thúc
                .build();

        activeDeadline = SemesterDeadline.builder()
                .id(2L)
                .semester(semester)
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusDays(5)) // Đang mở
                .build();

        lenient().when(semesterService.resolveSemesterEntity("1")).thenReturn(semester);
        lenient().when(majorScopeResolver.current()).thenReturn(MajorScope.of(Set.of(1L)));
        lenient().when(deadlineCheckService.isDangKyGvhdOpen(any(Semester.class))).thenReturn(false);
        lenient().when(deadlineCheckService.isDangKyGvhdOpen(any(Long.class))).thenReturn(false);
        lenient().when(deadlineCheckService.getDangKyGvhdDeadline(any(Long.class)))
                .thenReturn(Optional.of(expiredDeadline));
    }

    // ================================= 1. GÁN GVHD (assignAdvisor) =================================

    @Test
    @DisplayName("Gán GVHD thành công: SV chưa có đơn -> tạo đơn ASSIGNED_BY_HOD, chuyển PENDING sang REJECTED, giữ nguyên tên đề tài")
    void assignAdvisor_success() {
        when(advisorService.ensureSemesterAdvisor(1L, teacher1.getPublicId())).thenReturn(sa1);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration oldPendingReg = AdvisorRegistration.builder()
                .id(401L)
                .student(student1)
                .lecturer(teacher2)
                .semester(semester)
                .topicName("Tên đề tài SV đã đăng ký ban đầu")
                .status(RegistrationStatus.PENDING)
                .build();

        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(List.of(oldPendingReg));
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher1.getId()), any()))
                .thenReturn(0L);

        AssignAdvisorRequest request = AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(student1.getPublicId()))
                .teacherPublicId(teacher1.getPublicId())
                .build();

        advisorAssignmentService.assignAdvisor("1", request);

        // Kiểm tra đơn PENDING cũ chuyển thành REJECTED
        assertThat(oldPendingReg.getStatus()).isEqualTo(RegistrationStatus.REJECTED);

        // Kiểm tra tạo đơn mới ASSIGNED_BY_HOD
        ArgumentCaptor<List<AdvisorRegistration>> saveCaptor = ArgumentCaptor.forClass(List.class);
        verify(advisorRegistrationRepository, atLeastOnce()).saveAll(saveCaptor.capture());

        List<AdvisorRegistration> allSaved = saveCaptor.getAllValues().stream().flatMap(List::stream).toList();
        AdvisorRegistration newReg = allSaved.stream()
                .filter(r -> r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                .findFirst()
                .orElse(null);

        assertThat(newReg).isNotNull();
        assertThat(newReg.getLecturer()).isEqualTo(teacher1);
        assertThat(newReg.getStudent()).isEqualTo(student1);
        assertThat(newReg.getTopicName()).isEqualTo("Tên đề tài SV đã đăng ký ban đầu");
    }

    @Test
    @DisplayName("Gán GVHD thất bại: Thời hạn đăng ký của sinh viên chưa kết thúc -> ném ADVISOR_REGISTRATION_PERIOD_ACTIVE")
    void assignAdvisor_periodActive_throwsException() {
        when(deadlineCheckService.isDangKyGvhdOpen(semester)).thenReturn(true);

        AssignAdvisorRequest request = AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(student1.getPublicId()))
                .teacherPublicId(teacher1.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.assignAdvisor("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ADVISOR_REGISTRATION_PERIOD_ACTIVE);
    }

    @Test
    @DisplayName("Gán GVHD thất bại: Danh sách phân công của kỳ đã bị khóa -> ném ASSIGNMENT_ALREADY_LOCKED")
    void assignAdvisor_whenLocked_throwsException() {
        semester.setIsAdvisorAssignmentLocked(true);

        AssignAdvisorRequest request = AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(student1.getPublicId()))
                .teacherPublicId(teacher1.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.assignAdvisor("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
    }

    @Test
    @DisplayName("Gán GVHD thất bại: Vượt quá chỉ tiêu quota của GV -> ném ADVISOR_QUOTA_EXCEEDED")
    void assignAdvisor_quotaExceeded_throwsException() {
        sa1.setMaxStudents(2);
        when(advisorService.ensureSemesterAdvisor(1L, teacher1.getPublicId())).thenReturn(sa1);
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher1.getId()), any()))
                .thenReturn(2L); // Đã nhận 2/2 suất

        AssignAdvisorRequest request = AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(student1.getPublicId()))
                .teacherPublicId(teacher1.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.assignAdvisor("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ADVISOR_QUOTA_EXCEEDED);
    }

    @Test
    @DisplayName("Gán GVHD thất bại: Sinh viên đã có GVHD được duyệt -> ném REGISTRATION_STATUS_INVALID")
    void assignAdvisor_alreadyApproved_throwsException() {
        when(advisorService.ensureSemesterAdvisor(1L, teacher1.getPublicId())).thenReturn(sa1);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration approvedReg = AdvisorRegistration.builder()
                .id(401L)
                .student(student1)
                .lecturer(teacher2)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .build();

        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(List.of(approvedReg));

        AssignAdvisorRequest request = AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(student1.getPublicId()))
                .teacherPublicId(teacher1.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.assignAdvisor("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.REGISTRATION_STATUS_INVALID);
    }

    // ================================= 2. ĐỔI GVHD (changeSupervisor) =================================

    @Test
    @DisplayName("Đổi GVHD thành công: Cập nhật trực tiếp trên đơn hiện tại sang ASSIGNED_BY_HOD, bảo toàn đề tài")
    void changeSupervisor_success() {
        when(advisorService.ensureSemesterAdvisor(1L, teacher2.getPublicId())).thenReturn(sa2);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration currentReg = AdvisorRegistration.builder()
                .id(501L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .topicName("Đề tài nghiên cứu ban đầu")
                .status(RegistrationStatus.ASSIGNED_BY_HOD)
                .build();

        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(List.of(currentReg));
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher2.getId()), any()))
                .thenReturn(1L); // GV 2 mới nhận 1/5

        ChangeSupervisorRequest request = ChangeSupervisorRequest.builder()
                .newTeacherPublicId(teacher2.getPublicId())
                .build();

        advisorAssignmentService.changeSupervisor("1", student1.getPublicId(), request);

        assertThat(currentReg.getLecturer()).isEqualTo(teacher2);
        assertThat(currentReg.getStatus()).isEqualTo(RegistrationStatus.ASSIGNED_BY_HOD);
        assertThat(currentReg.getTopicName()).isEqualTo("Đề tài nghiên cứu ban đầu");
        verify(advisorRegistrationRepository).save(currentReg);
    }

    @Test
    @DisplayName("Đổi GVHD khi đơn là HOD_APPROVED: Chuyển đơn cũ sang HOD_REJECTED và tạo đơn mới ASSIGNED_BY_HOD")
    void changeSupervisor_hodApproved_createsNewReg() {
        when(advisorService.ensureSemesterAdvisor(1L, teacher2.getPublicId())).thenReturn(sa2);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration currentReg = AdvisorRegistration.builder()
                .id(501L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .topicName("Đề tài nghiên cứu ban đầu")
                .status(RegistrationStatus.HOD_APPROVED)
                .build();

        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(List.of(currentReg));
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher2.getId()), any()))
                .thenReturn(1L);

        ChangeSupervisorRequest request = ChangeSupervisorRequest.builder()
                .newTeacherPublicId(teacher2.getPublicId())
                .build();

        advisorAssignmentService.changeSupervisor("1", student1.getPublicId(), request);

        assertThat(currentReg.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        verify(advisorRegistrationRepository).save(argThat(reg ->
                reg.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
                        && reg.getLecturer().equals(teacher2)
                        && reg.getStudent().equals(student1)
        ));
    }

    @Test
    @DisplayName("Đổi GVHD thất bại: Hết chỉ tiêu GV mới -> ném ADVISOR_QUOTA_EXCEEDED")
    void changeSupervisor_quotaExceeded_throwsException() {
        sa2.setMaxStudents(3);
        when(advisorService.ensureSemesterAdvisor(1L, teacher2.getPublicId())).thenReturn(sa2);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration currentReg = AdvisorRegistration.builder()
                .id(501L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .build();

        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(List.of(currentReg));
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher2.getId()), any()))
                .thenReturn(3L); // GV 2 đã nhận 3/3

        ChangeSupervisorRequest request = ChangeSupervisorRequest.builder()
                .newTeacherPublicId(teacher2.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.changeSupervisor("1", student1.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ADVISOR_QUOTA_EXCEEDED);
    }

    // ================================= 3. GÁN GV PHỤ (changeCoSupervisor) =================================

    @Test
    @DisplayName("Gán GVHD 2 thành công: SV đã có GVHD 1, GV phụ thuộc kỳ và còn chỉ tiêu (tính 1 suất)")
    void changeCoSupervisor_success() {
        topic1.setLecturer(teacher1); // Đã có GVHD chính
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));
        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(Collections.emptyList());
        when(teacherService.getTeacherEntity(teacher2.getPublicId())).thenReturn(teacher2);
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(1L, teacher2.getPublicId()))
                .thenReturn(Optional.of(sa2));
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher2.getId()), any()))
                .thenReturn(0L);

        ChangeCoSupervisorRequest request = ChangeCoSupervisorRequest.builder()
                .coTeacherPublicId(teacher2.getPublicId())
                .build();

        advisorAssignmentService.changeCoSupervisor("1", student1.getPublicId(), request);

        assertThat(topic1.getCoLecturer()).isEqualTo(teacher2);
        verify(thesisTopicService).save(topic1);
    }

    @Test
    @DisplayName("Gán GVHD 2 thất bại: Chưa có GVHD chính -> ném CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR")
    void changeCoSupervisor_noMain_throwsException() {
        topic1.setLecturer(null);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));
        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(Collections.emptyList());

        ChangeCoSupervisorRequest request = ChangeCoSupervisorRequest.builder()
                .coTeacherPublicId(teacher2.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.changeCoSupervisor("1", student1.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR);
    }

    @Test
    @DisplayName("Gán GVHD 2 thất bại: Trùng với GVHD chính -> ném CO_SUPERVISOR_SAME_AS_MAIN")
    void changeCoSupervisor_sameAsMain_throwsException() {
        topic1.setLecturer(teacher1);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));
        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(Collections.emptyList());
        when(teacherService.getTeacherEntity(teacher1.getPublicId())).thenReturn(teacher1);

        ChangeCoSupervisorRequest request = ChangeCoSupervisorRequest.builder()
                .coTeacherPublicId(teacher1.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.changeCoSupervisor("1", student1.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN);
    }

    @Test
    @DisplayName("Gán GVHD 2 thất bại: GV phụ chưa nằm trong danh sách kỳ -> ném TEACHER_NOT_ASSIGNED_IN_SEMESTER")
    void changeCoSupervisor_notAssignedInSemester_throwsException() {
        topic1.setLecturer(teacher1);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));
        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(Collections.emptyList());
        when(teacherService.getTeacherEntity(teacher2.getPublicId())).thenReturn(teacher2);
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(1L, teacher2.getPublicId()))
                .thenReturn(Optional.empty());

        ChangeCoSupervisorRequest request = ChangeCoSupervisorRequest.builder()
                .coTeacherPublicId(teacher2.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.changeCoSupervisor("1", student1.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
    }

    @Test
    @DisplayName("Gỡ GVHD 2 thành công khi truyền coTeacherPublicId = null")
    void changeCoSupervisor_remove_success() {
        topic1.setLecturer(teacher1);
        topic1.setCoLecturer(teacher2);
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        ChangeCoSupervisorRequest request = ChangeCoSupervisorRequest.builder()
                .coTeacherPublicId(null)
                .build();

        advisorAssignmentService.changeCoSupervisor("1", student1.getPublicId(), request);

        assertThat(topic1.getCoLecturer()).isNull();
        verify(thesisTopicService).save(topic1);
    }

    // ================================= 4. KHÓA DANH SÁCH (toggleLockAssignment) =================================

    @Test
    @DisplayName("Khóa danh sách thành công: Hết hạn ĐK, không còn đơn PENDING, 100% SV có GVHD -> TEACHER_APPROVED chuyển HOD_APPROVED, gán thesis_topic và gửi thông báo")
    void toggleLockAssignment_lock_success() {
        when(authenticationService.getAccountInfo()).thenReturn(hodAccount);

        AdvisorRegistration reg = AdvisorRegistration.builder()
                .id(601L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsBySemesterId(1L)).thenReturn(List.of(reg));
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        ToggleLockAssignmentRequest request = ToggleLockAssignmentRequest.builder().isLocked(true).build();

        advisorAssignmentService.toggleLockAssignment("1", request);

        // Chuyển TEACHER_APPROVED -> HOD_APPROVED
        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED);

        // Cập nhật thesis_topic
        assertThat(topic1.getLecturer()).isEqualTo(teacher1);
        assertThat(topic1.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);

        // Khóa kỳ
        assertThat(semester.getIsAdvisorAssignmentLocked()).isTrue();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isEqualTo(hodAccount);

        // Gửi thông báo
        verify(notificationService, atLeastOnce()).pushNotification(any(), any());
        verify(semesterService).saveSemesterEntity(semester);
    }

    @Test
    @DisplayName("Khóa danh sách thất bại: Vẫn còn đơn ở trạng thái PENDING -> ném PENDING_REGISTRATIONS_REMAIN")
    void toggleLockAssignment_hasPending_throwsException() {
        when(authenticationService.getAccountInfo()).thenReturn(hodAccount);

        AdvisorRegistration pendingReg = AdvisorRegistration.builder()
                .id(601L)
                .student(student1)
                .semester(semester)
                .status(RegistrationStatus.PENDING)
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsBySemesterId(1L)).thenReturn(List.of(pendingReg));

        ToggleLockAssignmentRequest request = ToggleLockAssignmentRequest.builder().isLocked(true).build();

        assertThatThrownBy(() -> advisorAssignmentService.toggleLockAssignment("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.PENDING_REGISTRATIONS_REMAIN);
    }

    @Test
    @DisplayName("Khóa danh sách thất bại: Có sinh viên chưa được phân công GVHD -> ném UNASSIGNED_STUDENTS_REMAIN")
    void toggleLockAssignment_unassignedStudents_throwsException() {
        when(authenticationService.getAccountInfo()).thenReturn(hodAccount);

        when(advisorRegistrationRepository.findAllWithDetailsBySemesterId(1L)).thenReturn(Collections.emptyList());
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        ToggleLockAssignmentRequest request = ToggleLockAssignmentRequest.builder().isLocked(true).build();

        assertThatThrownBy(() -> advisorAssignmentService.toggleLockAssignment("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.UNASSIGNED_STUDENTS_REMAIN);
    }

    @Test
    @DisplayName("Mở khóa danh sách thành công")
    void toggleLockAssignment_unlock_success() {
        when(authenticationService.getAccountInfo()).thenReturn(hodAccount);
        semester.setIsAdvisorAssignmentLocked(true);
        semester.setAdvisorAssignmentLockedAt(LocalDateTime.now());
        semester.setAdvisorAssignmentLockedBy(hodAccount);

        ToggleLockAssignmentRequest request = ToggleLockAssignmentRequest.builder().isLocked(false).build();

        advisorAssignmentService.toggleLockAssignment("1", request);

        assertThat(semester.getIsAdvisorAssignmentLocked()).isFalse();
        assertThat(semester.getAdvisorAssignmentLockedAt()).isNull();
        assertThat(semester.getAdvisorAssignmentLockedBy()).isNull();
        verify(semesterService).saveSemesterEntity(semester);
    }

    // ================================= 5. LẤY WORKSPACE =================================

    @Test
    @DisplayName("Lấy không gian làm việc phân công GVHD thành công và phân loại sinh viên chính xác")
    void getWorkspace_success() {
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration approvedReg = AdvisorRegistration.builder()
                .id(701L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.HOD_APPROVED)
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsBySemesterId(1L)).thenReturn(List.of(approvedReg));
        when(teacherService.getAllActiveTeacherEntities()).thenReturn(List.of(teacher1, teacher2));
        when(advisorService.getActiveSemesterAdvisors(1L)).thenReturn(List.of(sa1, sa2));
        when(advisorRegistrationRepository.countAssignedGroupedByLecturer(eq(1L), any())).thenReturn(Collections.emptyList());

        AdvisorAssignmentWorkspaceResponse workspace = advisorAssignmentService.getWorkspace("1", null, null, null, null);

        assertThat(workspace).isNotNull();
        assertThat(workspace.getSemesterName()).isEqualTo(semester.getName());
        assertThat(workspace.getCounts().getApproved()).isEqualTo(1);
        assertThat(workspace.getStudents()).hasSize(1);
        assertThat(workspace.getStudents().get(0).getStatus()).isEqualTo("APPROVED");
        assertThat(workspace.getLecturers()).hasSize(2);
    }

    @Test
    @DisplayName("Lấy Workspace: Đơn ở trạng thái TEACHER_APPROVED -> hiển thị ở tab Đã nhận giảng viên (RECEIVED), có supervisor và registrationPublicId")
    void getWorkspace_teacherApproved_showsInReceivedTab() {
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration teacherApprovedReg = AdvisorRegistration.builder()
                .id(702L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .topicName("Hệ thống quản lý điểm danh")
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsBySemesterId(1L)).thenReturn(List.of(teacherApprovedReg));
        when(teacherService.getAllActiveTeacherEntities()).thenReturn(List.of(teacher1, teacher2));
        when(advisorService.getActiveSemesterAdvisors(1L)).thenReturn(List.of(sa1, sa2));
        when(advisorRegistrationRepository.countAssignedGroupedByLecturer(eq(1L), any())).thenReturn(Collections.emptyList());

        AdvisorAssignmentWorkspaceResponse workspace = advisorAssignmentService.getWorkspace("1", null, null, null, null);

        assertThat(workspace).isNotNull();
        assertThat(workspace.getCounts().getReceived()).isEqualTo(1);
        assertThat(workspace.getCounts().getApproved()).isEqualTo(0);
        assertThat(workspace.getCounts().getUnassigned()).isEqualTo(0);
        assertThat(workspace.getStudents()).hasSize(1);
        var studentItem = workspace.getStudents().get(0);
        assertThat(studentItem.getStatus()).isEqualTo("RECEIVED");
        assertThat(studentItem.getRegistrationPublicId()).isEqualTo(teacherApprovedReg.getPublicId());
        assertThat(studentItem.getSupervisor()).isNotNull();
        assertThat(studentItem.getSupervisor().getFullName()).contains("Nguyễn Văn A");
    }

    @Test
    @DisplayName("Lấy Workspace: Đơn bị REJECTED -> hiển thị ở tab Chưa nhận giảng viên (UNASSIGNED), supervisor là null")
    void getWorkspace_rejected_showsInUnassignedTab() {
        when(thesisTopicService.getTopicsInSemesterWithDetails(1L)).thenReturn(List.of(topic1));

        AdvisorRegistration rejectedReg = AdvisorRegistration.builder()
                .id(703L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.REJECTED)
                .topicName("Đề tài bị từ chối")
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsBySemesterId(1L)).thenReturn(List.of(rejectedReg));
        when(teacherService.getAllActiveTeacherEntities()).thenReturn(List.of(teacher1, teacher2));
        when(advisorService.getActiveSemesterAdvisors(1L)).thenReturn(List.of(sa1, sa2));
        when(advisorRegistrationRepository.countAssignedGroupedByLecturer(eq(1L), any())).thenReturn(Collections.emptyList());

        AdvisorAssignmentWorkspaceResponse workspace = advisorAssignmentService.getWorkspace("1", null, null, null, null);

        assertThat(workspace).isNotNull();
        assertThat(workspace.getCounts().getUnassigned()).isEqualTo(1);
        assertThat(workspace.getCounts().getReceived()).isEqualTo(0);
        assertThat(workspace.getCounts().getApproved()).isEqualTo(0);
        assertThat(workspace.getStudents()).hasSize(1);
        var studentItem = workspace.getStudents().get(0);
        assertThat(studentItem.getStatus()).isEqualTo("UNASSIGNED");
    }

    // ================================= 6. TBM PHÊ DUYỆT & TỪ CHỐI (approve / reject) =================================

    @Test
    @DisplayName("TBM phê duyệt đơn TEACHER_APPROVED thành công: chuyển sang HOD_APPROVED, gán vào thesis_topic và từ chối các đơn PENDING khác")
    void approveRegistrations_success() {
        AdvisorRegistration teacherApprovedReg = AdvisorRegistration.builder()
                .id(801L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .topicName("Đề tài đã GV đồng ý")
                .build();

        AdvisorRegistration pendingReg = AdvisorRegistration.builder()
                .id(802L)
                .student(student1)
                .lecturer(teacher2)
                .semester(semester)
                .status(RegistrationStatus.PENDING)
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(teacherApprovedReg.getPublicId())))
                .thenReturn(List.of(teacherApprovedReg));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, teacher1.getId()))
                .thenReturn(Optional.of(sa1));
        when(thesisTopicService.getTopicBySemesterAndStudent(1L, student1.getId()))
                .thenReturn(Optional.of(topic1));
        when(advisorRegistrationRepository.findAllBySemesterIdAndStudentId(1L, student1.getId()))
                .thenReturn(List.of(teacherApprovedReg, pendingReg));

        ApproveRegistrationsRequest request = ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(teacherApprovedReg.getPublicId()))
                .build();

        advisorAssignmentService.approveRegistrations("1", request);

        assertThat(teacherApprovedReg.getStatus()).isEqualTo(RegistrationStatus.HOD_APPROVED);
        assertThat(teacherApprovedReg.getProcessedAt()).isNotNull();
        assertThat(pendingReg.getStatus()).isEqualTo(RegistrationStatus.REJECTED);
        assertThat(topic1.getLecturer()).isEqualTo(teacher1);
        assertThat(topic1.getAdvisorRegistration()).isEqualTo(teacherApprovedReg);
        verify(advisorRegistrationRepository, atLeastOnce()).saveAll(any());
        verify(thesisTopicService).saveAll(any());
    }

    @Test
    @DisplayName("TBM phê duyệt thất bại: Đơn ở trạng thái PENDING -> ném REGISTRATION_STATUS_INVALID")
    void approveRegistrations_invalidStatus_throwsException() {
        AdvisorRegistration pendingReg = AdvisorRegistration.builder()
                .id(803L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.PENDING)
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(pendingReg.getPublicId())))
                .thenReturn(List.of(pendingReg));

        ApproveRegistrationsRequest request = ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(pendingReg.getPublicId()))
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.approveRegistrations("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.REGISTRATION_STATUS_INVALID);
    }

    @Test
    @DisplayName("TBM phê duyệt thất bại: Vượt quá quota của giảng viên -> ném ADVISOR_QUOTA_EXCEEDED")
    void approveRegistrations_quotaExceeded_throwsException() {
        sa1.setMaxStudents(1);
        AdvisorRegistration teacherApprovedReg = AdvisorRegistration.builder()
                .id(805L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .build();

        when(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(teacherApprovedReg.getPublicId())))
                .thenReturn(List.of(teacherApprovedReg));
        when(semesterAdvisorRepository.findBySemesterIdAndTeacherId(1L, teacher1.getId()))
                .thenReturn(Optional.of(sa1));
        when(advisorRegistrationRepository.countAssignedByLecturer(eq(1L), eq(teacher1.getId()), any()))
                .thenReturn(1L); // Đã có 1 SV được phê duyệt chính thức

        ApproveRegistrationsRequest request = ApproveRegistrationsRequest.builder()
                .registrationPublicIds(List.of(teacherApprovedReg.getPublicId()))
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.approveRegistrations("1", request))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ADVISOR_QUOTA_EXCEEDED);
    }

    @Test
    @DisplayName("TBM từ chối đơn thành công: chuyển sang REJECTED, xóa lecturer khỏi thesis_topic")
    void rejectRegistrations_success() {
        AdvisorRegistration teacherApprovedReg = AdvisorRegistration.builder()
                .id(804L)
                .student(student1)
                .lecturer(teacher1)
                .semester(semester)
                .status(RegistrationStatus.TEACHER_APPROVED)
                .build();

        topic1.setLecturer(teacher1);
        topic1.setAdvisorRegistration(teacherApprovedReg);

        when(advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(List.of(teacherApprovedReg.getPublicId())))
                .thenReturn(List.of(teacherApprovedReg));
        when(thesisTopicService.getTopicBySemesterAndStudent(1L, student1.getId()))
                .thenReturn(Optional.of(topic1));

        RejectRegistrationsRequest request = RejectRegistrationsRequest.builder()
                .registrationPublicIds(List.of(teacherApprovedReg.getPublicId()))
                .build();

        advisorAssignmentService.rejectRegistrations("1", request);

        assertThat(teacherApprovedReg.getStatus()).isEqualTo(RegistrationStatus.HOD_REJECTED);
        assertThat(teacherApprovedReg.getProcessedAt()).isNotNull();
        assertThat(topic1.getLecturer()).isNull();
        assertThat(topic1.getAdvisorRegistration()).isNull();
        verify(advisorRegistrationRepository).saveAll(any());
        verify(thesisTopicService).save(any());
    }

    // ================================= 7. KIỂM TRA THỜI HẠN & DEADLINE =================================

    @Test
    @DisplayName("Chưa set deadline đăng ký GVHD -> Chặn thao tác phân công với lỗi DEADLINE_NOT_CONFIGURED")
    void assignAdvisor_registrationDeadlineNotConfigured_throwsException() {
        when(deadlineCheckService.getDangKyGvhdDeadline(1L)).thenReturn(Optional.empty());

        AssignAdvisorRequest request = AssignAdvisorRequest.builder()
                .studentPublicIds(List.of(student1.getPublicId()))
                .teacherPublicId(teacher1.getPublicId())
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.assignAdvisor("1", request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.DEADLINE_NOT_CONFIGURED));
    }

    @Test
    @DisplayName("Chưa set deadline khóa/chốt danh sách TBM -> Chặn toggleLock với lỗi DEADLINE_NOT_CONFIGURED")
    void toggleLockAssignment_tbmDeadlineNotConfigured_throwsException() {
        doThrow(new AppException(ErrorCode.DEADLINE_NOT_CONFIGURED))
                .when(deadlineCheckService).checkTbmChotDsGvhd(1L);

        ToggleLockAssignmentRequest request = ToggleLockAssignmentRequest.builder()
                .isLocked(true)
                .build();

        assertThatThrownBy(() -> advisorAssignmentService.toggleLockAssignment("1", request))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.DEADLINE_NOT_CONFIGURED));
    }
}


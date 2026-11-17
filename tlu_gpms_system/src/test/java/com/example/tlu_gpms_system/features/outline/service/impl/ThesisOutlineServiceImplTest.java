package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineAdvisorFeedbackRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.OutlineReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.OutlineStatus;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.mapper.ThesisOutlineMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineHistoryRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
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
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisOutlineServiceImplTest {

    @Mock
    private ThesisOutlineRepository thesisOutlineRepository;

    @Mock
    private ThesisOutlineHistoryRepository thesisOutlineHistoryRepository;

    @Mock
    private ThesisTopicRepository thesisTopicRepository;

    @Mock
    private TopicTitleHistoryRepository topicTitleHistoryRepository;

    @Spy
    private ThesisOutlineMapping thesisOutlineMapping = new ThesisOutlineMapping() {};

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private TeacherService teacherService;

    @Mock
    private SemesterService semesterService;

    @Mock
    private DeadlineCheckService deadlineCheckService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private CloudinaryFunction cloudinaryFunction;

    @InjectMocks
    private ThesisOutlineServiceImpl thesisOutlineService;

    private Account studentAccount;
    private Student student;
    private Account mainTeacherAccount;
    private Teacher mainTeacher;
    private Account coTeacherAccount;
    private Teacher coTeacher;
    private Account reviewerAccount;
    private Teacher reviewerTeacher;
    private Semester ongoingSemester;
    private SemesterDeadline openDeadline;
    private SemesterDeadline extendedDeadline;
    private SemesterDeadline expiredDeadline;
    private ThesisTopic stage2Topic;
    private ThesisOutline assignedOutline;
    private MockMultipartFile validFile;

    @BeforeEach
    void setUp() {
        studentAccount = Account.builder()
                .id(100L)
                .email("sv01@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("An")
                .status(true)
                .build();

        student = Student.builder()
                .id(10L)
                .studentCode("2051060001")
                .account(studentAccount)
                .build();

        mainTeacherAccount = Account.builder()
                .id(200L)
                .email("gvhd@tlu.edu.vn")
                .firstName("Trần Văn")
                .lastName("Bình")
                .status(true)
                .build();

        mainTeacher = Teacher.builder()
                .id(20L)
                .teacherCode("GV001")
                .account(mainTeacherAccount)
                .build();

        coTeacherAccount = Account.builder()
                .id(300L)
                .email("cogvhd@tlu.edu.vn")
                .firstName("Lê Văn")
                .lastName("Cường")
                .status(true)
                .build();

        coTeacher = Teacher.builder()
                .id(30L)
                .teacherCode("GV002")
                .account(coTeacherAccount)
                .build();

        reviewerAccount = Account.builder()
                .id(400L)
                .email("gvnx@tlu.edu.vn")
                .firstName("Phạm Thị")
                .lastName("Dung")
                .status(true)
                .build();

        reviewerTeacher = Teacher.builder()
                .id(40L)
                .teacherCode("GV003")
                .account(reviewerAccount)
                .build();

        ongoingSemester = Semester.builder()
                .id(1L)
                .name("Học kỳ 1 năm 2026")
                .academicYear("2025-2026")
                .term("Học kỳ 1")
                .status(SemesterStatus.ONGOING)
                .build();

        DeadlineTemplate template = DeadlineTemplate.builder()
                .id(1L)
                .code(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)
                .name("Hạn sinh viên chỉnh sửa & nộp lại đề cương")
                .build();

        openDeadline = SemesterDeadline.builder()
                .id(101L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(LocalDateTime.now().minusDays(3))
                .endDate(LocalDateTime.now().plusDays(4))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();

        extendedDeadline = SemesterDeadline.builder()
                .id(102L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(LocalDateTime.now().minusDays(7))
                .endDate(LocalDateTime.now().plusDays(2))
                .status(DeadlineStatus.EXTENDED)
                .build();

        expiredDeadline = SemesterDeadline.builder()
                .id(103L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(LocalDateTime.now().minusDays(1))
                .status(DeadlineStatus.COMPLETED)
                .build();

        stage2Topic = ThesisTopic.builder()
                .id(501L)
                .semester(ongoingSemester)
                .student(student)
                .lecturer(mainTeacher)
                .coLecturer(coTeacher)
                .name("Hệ thống quản lý đồ án GPMS")
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        assignedOutline = ThesisOutline.builder()
                .id(601L)
                .thesisTopic(stage2Topic)
                .reviewer(reviewerTeacher)
                .deadline(openDeadline)
                .status(null)
                .build();

        validFile = new MockMultipartFile(
                "file",
                "de_cuong_gpms.pdf",
                "application/pdf",
                "outline-content".getBytes(StandardCharsets.UTF_8)
        );
    }

    // ===== submitOutline =====

    @Test
    @UnitTestCase(id = "UTC356", method = "submitOutline", type = Type.NORMAL,
            precondition = "SV có đề tài ở STAGE_2_TOPIC_CONFIRMED, đã gán GVNX, outline status=null, deadline đang mở",
            input = "file = de_cuong_gpms.pdf; submissionNote = \"Bản nộp lần 1\"; title = null",
            returns = "void; upload Cloudinary, lưu history PENDING, cập nhật ThesisOutline PENDING và gửi thông báo GVNX")
    void UTC356_submitOutline_firstSubmitValid_saveHistoryAndOutline() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(cloudinaryFunction.uploadFile(validFile))
                .willReturn("https://res.cloudinary.com/demo/de_cuong_gpms.pdf");

        thesisOutlineService.submitOutline(validFile, "  Bản nộp lần 1  ", null);

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getOutlineHistoryFile())
                .isEqualTo("https://res.cloudinary.com/demo/de_cuong_gpms.pdf");
        assertThat(historyCaptor.getValue().getSubmissionNote()).isEqualTo("Bản nộp lần 1");
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(OutlineStatus.PENDING);

        assertThat(assignedOutline.getOutlineFile()).isEqualTo("https://res.cloudinary.com/demo/de_cuong_gpms.pdf");
        assertThat(assignedOutline.getTitle()).isEqualTo("Hệ thống quản lý đồ án GPMS");
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        verify(thesisOutlineRepository).save(assignedOutline);
        verify(notificationService).pushNotification(contains("đã nộp đề cương"), eq(reviewerAccount));
    }

    @Test
    @UnitTestCase(id = "UTC396", method = "submitOutline", type = Type.NORMAL,
            precondition = "TBM đã phân công GVNX lưu tại ThesisOutline.reviewer, deadline đang mở",
            input = "file = de_cuong_gpms.pdf; submissionNote = null; title = null",
            returns = "void; cập nhật PENDING cho ThesisOutline và gửi thông báo GVNX")
    void UTC396_submitOutline_hasOutlineFromAssignment_updateAndNotify() {
        ThesisOutline outlineWithReviewer = ThesisOutline.builder()
                .thesisTopic(stage2Topic)
                .reviewer(reviewerTeacher)
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId())).willReturn(Optional.of(outlineWithReviewer));
        given(thesisOutlineRepository.save(any(ThesisOutline.class))).willAnswer(inv -> inv.getArgument(0));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(validFile))
                .willReturn("https://res.cloudinary.com/demo/de_cuong_gpms.pdf");

        thesisOutlineService.submitOutline(validFile, null, null);

        ArgumentCaptor<ThesisOutline> outlineCaptor = ArgumentCaptor.forClass(ThesisOutline.class);
        verify(thesisOutlineRepository, org.mockito.Mockito.atLeastOnce()).save(outlineCaptor.capture());
        ThesisOutline updated = outlineCaptor.getValue();
        assertThat(updated.getThesisTopic()).isEqualTo(stage2Topic);
        assertThat(updated.getReviewer()).isEqualTo(reviewerTeacher);
        assertThat(updated.getDeadline()).isEqualTo(openDeadline);
        assertThat(updated.getStatus()).isEqualTo(OutlineStatus.PENDING);
        verify(notificationService).pushNotification(contains("đã nộp đề cương"), eq(reviewerAccount));
    }

    @Test
    @UnitTestCase(id = "UTC357", method = "submitOutline", type = Type.NORMAL,
            precondition = "Đề cương đang REQUEST_CHANGES, còn hạn nộp bài",
            input = "file = de_cuong_gpms.pdf; submissionNote = \"Đã sửa\"; title = \"Đề cương v2\"",
            returns = "void; lưu thêm bản ghi history PENDING mới và chuyển ThesisOutline về PENDING")
    void UTC357_submitOutline_resubmitAfterRequestChanges_updateToPending() {
        assignedOutline.setStatus(OutlineStatus.REQUEST_CHANGES);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/old.pdf");

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(cloudinaryFunction.uploadFile(validFile))
                .willReturn("https://res.cloudinary.com/demo/v2.pdf");

        thesisOutlineService.submitOutline(validFile, "Đã sửa", "Đề cương v2");

        verify(thesisOutlineHistoryRepository).save(any(ThesisOutlineHistory.class));
        assertThat(assignedOutline.getTitle()).isEqualTo("Đề cương v2");
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(assignedOutline.getOutlineFile()).isEqualTo("https://res.cloudinary.com/demo/v2.pdf");
    }

    @Test
    @UnitTestCase(id = "UTC446", method = "submitOutline", type = Type.NORMAL,
            precondition = "Đề cương đang PENDING (chưa chấm), còn hạn nộp bài",
            input = "file = de_cuong_gpms.pdf; submissionNote = \"Bản nộp đè\"; title = \"Đề cương nộp lại\"",
            returns = "void; cập nhật đè vào bản ghi history PENDING hiện tại thay vì tạo mới")
    void UTC446_submitOutline_resubmitWhilePending_updatesExistingPendingHistory() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/initial.pdf");

        ThesisOutlineHistory existingPendingHistory = ThesisOutlineHistory.builder()
                .id(101L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/initial.pdf")
                .submissionNote("Bản nộp đầu")
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(cloudinaryFunction.uploadFile(validFile))
                .willReturn("https://res.cloudinary.com/demo/overwrite.pdf");
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                assignedOutline.getId(),
                OutlineStatus.PENDING
        )).willReturn(Optional.of(existingPendingHistory));

        thesisOutlineService.submitOutline(validFile, "Bản nộp đè", "Đề cương nộp lại");

        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        ThesisOutlineHistory savedHistory = historyCaptor.getValue();
        assertThat(savedHistory.getId()).isEqualTo(101L);
        assertThat(savedHistory.getOutlineHistoryFile()).isEqualTo("https://res.cloudinary.com/demo/overwrite.pdf");
        assertThat(savedHistory.getSubmissionNote()).isEqualTo("Bản nộp đè");
        assertThat(savedHistory.getStatus()).isEqualTo(OutlineStatus.PENDING);

        assertThat(assignedOutline.getTitle()).isEqualTo("Đề cương nộp lại");
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(assignedOutline.getOutlineFile()).isEqualTo("https://res.cloudinary.com/demo/overwrite.pdf");
    }

    @Test
    @UnitTestCase(id = "UTC358", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "File truyền lên rỗng (0 byte)",
            input = "file = empty MockMultipartFile; submissionNote = null; title = null",
            exception = "AppException: OUTLINE_FILE_EMPTY (\"File đề cương tải lên không được để trống\")")
    void UTC358_submitOutline_emptyFile_throwAppException() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(emptyFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_EMPTY);
        verify(thesisOutlineRepository, never()).save(any());
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC359", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Tiêu đề đề cương dài quá 500 ký tự",
            input = "file = de_cuong_gpms.pdf; title = <chuỗi 501 ký tự>",
            exception = "AppException: OUTLINE_TITLE_TOO_LONG (\"Tiêu đề đề cương không được vượt quá 500 ký tự\")")
    void UTC359_submitOutline_titleTooLong_throwAppException() {
        String longTitle = "A".repeat(501);

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, longTitle))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TITLE_TOO_LONG);
        verify(thesisOutlineRepository, never()).save(any());
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC360", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Đề tài chưa được phân công GVHD (đang ở STAGE_1_REGISTERING_ADVISOR)",
            input = "file = de_cuong_gpms.pdf",
            exception = "AppException: OUTLINE_STAGE_INVALID (\"Đề tài không ở giai đoạn nộp hoặc thẩm định đề cương\")")
    void UTC360_submitOutline_wrongStage_throwAppException() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_1_REGISTERING_ADVISOR);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_STAGE_INVALID);
        verify(thesisOutlineRepository, never()).save(any());
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC361", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Đề cương chưa được TBM phân công GV nhận xét (reviewer == null)",
            input = "file = de_cuong_gpms.pdf",
            exception = "AppException: OUTLINE_REVIEWER_NOT_ASSIGNED (\"Đề tài chưa được phân công giảng viên nhận xét đề cương\")")
    void UTC361_submitOutline_noReviewer_throwAppException() {
        assignedOutline.setReviewer(null);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_REVIEWER_NOT_ASSIGNED);
        verify(thesisOutlineRepository, never()).save(any());
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC362", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Đề cương đã được phê duyệt (APPROVED)",
            input = "file = de_cuong_gpms.pdf",
            exception = "AppException: OUTLINE_ALREADY_FINALIZED (\"Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại\")")
    void UTC362_submitOutline_alreadyApproved_throwAppException() {
        assignedOutline.setStatus(OutlineStatus.APPROVED);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_ALREADY_FINALIZED);
    }

    @Test
    @UnitTestCase(id = "UTC363", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "Deadline ở trạng thái EXTENDED (gia hạn riêng cho giảng viên chấm)",
            input = "file = de_cuong_gpms.pdf",
            exception = "AppException: OUTLINE_SUBMISSION_DEADLINE_CLOSED (\"Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc\")")
    void UTC363_submitOutline_deadlineExtended_throwAppException() {
        assignedOutline.setDeadline(extendedDeadline);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_SUBMISSION_DEADLINE_CLOSED);
        verify(thesisOutlineRepository, never()).save(any());
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC397", method = "submitOutline", type = Type.NORMAL,
            precondition = "SV nộp file định dạng .DOCX (hoa/thường) nhỏ hơn 10 MB khi deadline mở",
            input = "file = de_cuong_gpms.DOCX (kích thước < 10 MB)",
            returns = "void; upload Cloudinary, lưu history PENDING và ThesisOutline PENDING")
    void UTC397_submitOutline_validDocxUpperCaseExtension_succeeds() {
        MockMultipartFile docxFile = new MockMultipartFile(
                "file",
                "de_cuong_gpms.DOCX",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "docx-content".getBytes(StandardCharsets.UTF_8)
        );
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(cloudinaryFunction.uploadFile(docxFile))
                .willReturn("https://res.cloudinary.com/demo/de_cuong_gpms.DOCX");

        thesisOutlineService.submitOutline(docxFile, null, null);

        verify(cloudinaryFunction).uploadFile(docxFile);
        verify(thesisOutlineHistoryRepository).save(any(ThesisOutlineHistory.class));
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
    }

    @Test
    @UnitTestCase(id = "UTC398", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "File không rỗng nhưng tên file gốc bị rỗng/khoảng trắng",
            input = "file = MockMultipartFile với originalFilename = \"   \"",
            exception = "AppException: OUTLINE_FILE_EMPTY (\"File đề cương tải lên không được để trống\")")
    void UTC398_submitOutline_blankFilename_throwAppException() {
        MockMultipartFile blankNameFile = new MockMultipartFile(
                "file",
                "   ",
                "application/pdf",
                "outline-content".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(blankNameFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_EMPTY);
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC399", method = "submitOutline", type = Type.ABNORMAL,
            precondition = "File sai định dạng không phải .doc, .docx, .pdf (ví dụ .xlsx)",
            input = "file = de_cuong.xlsx",
            exception = "AppException: OUTLINE_FILE_INVALID_FORMAT (\"File đề cương chỉ hỗ trợ định dạng .doc, .docx hoặc .pdf\")")
    void UTC399_submitOutline_invalidExtension_throwAppException() {
        MockMultipartFile xlsxFile = new MockMultipartFile(
                "file",
                "de_cuong.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "excel-content".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(xlsxFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_INVALID_FORMAT);
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC400", method = "submitOutline", type = Type.BOUNDARY,
            precondition = "File đúng định dạng .pdf nhưng dung lượng đúng bằng 10 MB (10 * 1024 * 1024 bytes)",
            input = "file = de_cuong_10mb.pdf (size = 10485760 bytes)",
            exception = "AppException: OUTLINE_FILE_TOO_LARGE (\"Dung lượng file đề cương phải nhỏ hơn 10 MB\")")
    void UTC400_submitOutline_fileAtExact10MbLimit_throwAppException() {
        byte[] content = new byte[10 * 1024 * 1024];
        MockMultipartFile largeFile = new MockMultipartFile(
                "file",
                "de_cuong_10mb.pdf",
                "application/pdf",
                content
        );

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(largeFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_FILE_TOO_LARGE);
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC401", method = "submitOutline", type = Type.BOUNDARY,
            precondition = "Đề tài đã lên STAGE_3_OUTLINE_APPROVED và đề cương đã APPROVED",
            input = "file = de_cuong_gpms.pdf",
            exception = "AppException: OUTLINE_ALREADY_FINALIZED")
    void UTC401_submitOutline_stage3AndAlreadyApproved_throwFinalizedException() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assignedOutline.setStatus(OutlineStatus.APPROVED);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_ALREADY_FINALIZED);
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    @Test
    @UnitTestCase(id = "UTC444", method = "submitOutline", type = Type.NORMAL,
            precondition = "Đề tài ở STAGE_1_ADVISOR_ASSIGNED, có tên dự kiến từ đơn đăng ký GVHD (chưa chốt tên), đã gán GVNX, deadline đang mở",
            input = "file = de_cuong_gpms.pdf; submissionNote = null; title = null",
            returns = "void; lưu history PENDING, ThesisOutline PENDING, title = null (không lấy tên dự kiến), gửi thông báo GVNX")
    void UTC444_submitOutline_stage1ProvisionalName_succeedsWithoutInheritingTitle() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        stage2Topic.setName("Tên đề tài dự kiến");
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(cloudinaryFunction.uploadFile(validFile))
                .willReturn("https://res.cloudinary.com/demo/de_cuong_gpms.pdf");

        thesisOutlineService.submitOutline(validFile, null, null);

        verify(thesisOutlineHistoryRepository).save(any(ThesisOutlineHistory.class));
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(assignedOutline.getOutlineFile()).isEqualTo("https://res.cloudinary.com/demo/de_cuong_gpms.pdf");
        assertThat(assignedOutline.getTitle()).isNull();
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        verify(thesisOutlineRepository).save(assignedOutline);
        verify(notificationService).pushNotification(contains("đã nộp đề cương"), eq(reviewerAccount));
    }

    @Test
    @UnitTestCase(id = "UTC445", method = "submitOutline", type = Type.BOUNDARY,
            precondition = "Đề tài đã ở STAGE_3_OUTLINE_APPROVED nhưng đề cương chưa có kết quả cuối (status = REQUEST_CHANGES, dữ liệu lệch)",
            input = "file = de_cuong_gpms.pdf",
            exception = "AppException: OUTLINE_STAGE_INVALID (\"Đề tài không ở giai đoạn nộp hoặc thẩm định đề cương\")")
    void UTC445_submitOutline_stage3NotFinalized_throwStageInvalid() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assignedOutline.setStatus(OutlineStatus.REQUEST_CHANGES);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.submitOutline(validFile, null, null))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_STAGE_INVALID);
        verify(thesisOutlineRepository, never()).save(any());
        verify(cloudinaryFunction, never()).uploadFile(any());
    }

    // ===== reviewOutline =====

    @Test
    @UnitTestCase(id = "UTC364", method = "reviewOutline", type = Type.NORMAL,
            precondition = "GV nhận xét chấm đề cương PENDING trong hạn nộp, chọn APPROVED",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"Đề cương đạt yêu cầu\"}",
            returns = "void; history & outline -> APPROVED, nâng topic lên STAGE_3_OUTLINE_APPROVED, gửi thông báo SV")
    void UTC364_reviewOutline_approveInSubmissionPeriod_advanceToStage3() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        ThesisOutlineHistory pendingHistory = ThesisOutlineHistory.builder()
                .id(701L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/v1.pdf")
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(2))
                .build();

        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("  Đề cương đạt yêu cầu  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                assignedOutline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));
        // Tên đề tài đã được GVHD xác nhận: không còn yêu cầu chốt/đổi tên PENDING
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(
                stage2Topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request);

        assertThat(pendingHistory.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(pendingHistory.getReviewer()).isEqualTo(reviewerTeacher);
        assertThat(pendingHistory.getReviewFeedback()).isEqualTo("Đề cương đạt yêu cầu");
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.APPROVED);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        verify(thesisTopicRepository).save(stage2Topic);
        verify(notificationService).pushNotification(contains("ĐẠT"), eq(studentAccount));
        verify(notificationService).pushNotification(contains("Đề cương đạt yêu cầu"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC365", method = "reviewOutline", type = Type.NORMAL,
            precondition = "GV nhận xét chấm đề cương PENDING trong hạn nộp, chọn REQUEST_CHANGES",
            input = "outlinePublicId = <uuid>; request = {decision: REQUEST_CHANGES, feedback: \"Cần bổ sung sơ đồ\"}",
            returns = "void; history & outline -> REQUEST_CHANGES, giữ nguyên STAGE_2_TOPIC_CONFIRMED")
    void UTC365_reviewOutline_requestChangesInSubmissionPeriod_keepStage2() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Cần bổ sung sơ đồ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                assignedOutline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.empty());

        thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request);

        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        assertThat(stage2Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService).pushNotification(contains("chỉnh sửa"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC366", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Deadline ở trạng thái EXTENDED, GV nhận xét chọn REJECTED",
            input = "outlinePublicId = <uuid>; request = {decision: REJECTED, feedback: \"Không đạt yêu cầu\"}",
            returns = "void; outline -> REJECTED, topic.status -> DISQUALIFIED")
    void UTC366_reviewOutline_rejectInExtendedPeriod_disqualifyTopic() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setDeadline(extendedDeadline);

        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REJECTED)
                .feedback("Không đạt yêu cầu")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                assignedOutline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.empty());

        thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request);

        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(stage2Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(stage2Topic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt đề cương đúng hạn");
        verify(thesisTopicRepository).save(stage2Topic);
    }

    @Test
    @UnitTestCase(id = "UTC367", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Người gọi không phải giảng viên nhận xét được phân công (GVHD chính gọi)",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"OK\"}",
            exception = "AppException: FORBIDDEN (\"Bạn không phải giảng viên nhận xét được phân công cho đề cương này\")")
    void UTC367_reviewOutline_notAssignedReviewer_throwForbidden() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("OK")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(thesisOutlineRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC368", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Đề cương không ở trạng thái PENDING (đang REQUEST_CHANGES)",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"OK\"}",
            exception = "AppException: OUTLINE_NOT_PENDING (\"Đề cương không ở trạng thái chờ thẩm định\")")
    void UTC368_reviewOutline_notPending_throwAppException() {
        assignedOutline.setStatus(OutlineStatus.REQUEST_CHANGES);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("OK")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_NOT_PENDING);
    }

    @Test
    @UnitTestCase(id = "UTC369", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Đang trong thời gian nhận bài (status != EXTENDED) nhưng GV chọn REJECTED",
            input = "outlinePublicId = <uuid>; request = {decision: REJECTED, feedback: \"Không đạt\"}",
            exception = "AppException: OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD")
    void UTC369_reviewOutline_rejectInSubmissionPeriod_throwAppException() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REJECTED)
                .feedback("Không đạt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD);
    }

    @Test
    @UnitTestCase(id = "UTC370", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Deadline ở trạng thái EXTENDED nhưng GV chọn REQUEST_CHANGES",
            input = "outlinePublicId = <uuid>; request = {decision: REQUEST_CHANGES, feedback: \"Sửa lại\"}",
            exception = "AppException: OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD")
    void UTC370_reviewOutline_requestChangesInExtendedPeriod_throwAppException() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setDeadline(extendedDeadline);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Sửa lại")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD);
    }

    @Test
    @UnitTestCase(id = "UTC371", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Đã quá hạn endDate của Deadline đề cương",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"Đạt\"}",
            exception = "AppException: OUTLINE_GRADING_CLOSED")
    void UTC371_reviewOutline_pastDeadline_throwAppException() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setDeadline(expiredDeadline);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_GRADING_CLOSED);
    }

    @Test
    @UnitTestCase(id = "UTC440", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Đề tài ở STAGE_1_ADVISOR_ASSIGNED, chưa có tên (name = null), đề cương PENDING, deadline đang mở",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"Đạt\"}",
            exception = "AppException: OUTLINE_TOPIC_TITLE_NOT_CONFIRMED (\"Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương\")")
    void UTC440_reviewOutline_approveStage1NoName_throwTitleNotConfirmed() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        stage2Topic.setName(null);
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED);
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC441", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Đề tài ở STAGE_1_ADVISOR_ASSIGNED, đã có tên dự kiến từ đơn đăng ký GVHD nhưng GVHD chưa xác nhận, đề cương PENDING",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"Đạt\"}",
            exception = "AppException: OUTLINE_TOPIC_TITLE_NOT_CONFIRMED (\"Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương\")")
    void UTC441_reviewOutline_approveStage1ProvisionalName_throwTitleNotConfirmed() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        stage2Topic.setName("Tên đề tài dự kiến");
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC442", method = "reviewOutline", type = Type.ABNORMAL,
            precondition = "Đề tài ở STAGE_2_TOPIC_CONFIRMED, có tên chính thức nhưng còn yêu cầu đổi tên PENDING chờ GVHD xác nhận",
            input = "outlinePublicId = <uuid>; request = {decision: APPROVED, feedback: \"Đạt\"}",
            exception = "AppException: OUTLINE_TOPIC_TITLE_NOT_CONFIRMED (\"Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương\")")
    void UTC442_reviewOutline_approveWithPendingTitleChange_throwTitleNotConfirmed() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.APPROVED)
                .feedback("Đạt")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(
                stage2Topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(true);

        assertThatThrownBy(() -> thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_TOPIC_TITLE_NOT_CONFIRMED);
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        verify(thesisOutlineRepository, never()).save(any());
        verify(thesisTopicRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC443", method = "reviewOutline", type = Type.NORMAL,
            precondition = "Đề tài ở STAGE_1_ADVISOR_ASSIGNED (chưa chốt tên), đề cương PENDING trong hạn nộp, GV chọn REQUEST_CHANGES",
            input = "outlinePublicId = <uuid>; request = {decision: REQUEST_CHANGES, feedback: \"Cần bổ sung sơ đồ\"}",
            returns = "void; outline -> REQUEST_CHANGES, giữ nguyên STAGE_1_ADVISOR_ASSIGNED, gửi thông báo SV")
    void UTC443_reviewOutline_requestChangesAtStage1_keepStage1() {
        stage2Topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        stage2Topic.setName(null);
        assignedOutline.setStatus(OutlineStatus.PENDING);
        OutlineReviewRequest request = OutlineReviewRequest.builder()
                .decision(OutlineStatus.REQUEST_CHANGES)
                .feedback("Cần bổ sung sơ đồ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(reviewerAccount);
        given(teacherService.findTeacherByEmail(reviewerAccount.getEmail())).willReturn(Optional.of(reviewerTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(
                assignedOutline.getId(), OutlineStatus.PENDING))
                .willReturn(Optional.empty());

        thesisOutlineService.reviewOutline(assignedOutline.getPublicId(), request);

        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.REQUEST_CHANGES);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        assertThat(stage2Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicRepository, never()).save(any());
        verify(notificationService).pushNotification(contains("chỉnh sửa"), eq(studentAccount));
    }

    // ===== writeAdvisorFeedback =====

    @Test
    @UnitTestCase(id = "UTC372", method = "writeAdvisorFeedback", type = Type.NORMAL,
            precondition = "GVHD chính góp ý khi SV đã nộp đề cương và deadline đang ở EXTENDED",
            input = "outlinePublicId = <uuid>; request = {feedback: \"Bổ sung tài liệu tham khảo\"}",
            returns = "void; cập nhật advisorFeedback, không đổi outline.status hay topic.currentStage, gửi thông báo SV")
    void UTC372_writeAdvisorFeedback_mainSupervisorValid_saveFeedbackOnly() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/v1.pdf");
        assignedOutline.setDeadline(extendedDeadline);

        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("  Bổ sung tài liệu tham khảo  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        thesisOutlineService.writeAdvisorFeedback(assignedOutline.getPublicId(), request);

        assertThat(assignedOutline.getAdvisorFeedback()).isEqualTo("Bổ sung tài liệu tham khảo");
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(stage2Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        verify(thesisOutlineRepository).save(assignedOutline);
        verify(notificationService).pushNotification(contains("GVHD đã nhận xét đề cương"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(id = "UTC373", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Giảng viên đồng hướng dẫn (coLecturer) cố gắng ghi nhận xét góp ý",
            input = "outlinePublicId = <uuid>; request = {feedback: \"Góp ý\"}",
            exception = "AppException: FORBIDDEN")
    void UTC373_writeAdvisorFeedback_coSupervisor_throwForbidden() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/v1.pdf");

        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(coTeacherAccount);
        given(teacherService.findTeacherByEmail(coTeacherAccount.getEmail())).willReturn(Optional.of(coTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(thesisOutlineRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC374", method = "writeAdvisorFeedback", type = Type.ABNORMAL,
            precondition = "Sinh viên chưa nộp file đề cương (status == null)",
            input = "outlinePublicId = <uuid>; request = {feedback: \"Góp ý\"}",
            exception = "AppException: OUTLINE_NOT_SUBMITTED")
    void UTC374_writeAdvisorFeedback_outlineNotSubmitted_throwAppException() {
        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Góp ý")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));

        assertThatThrownBy(() -> thesisOutlineService.writeAdvisorFeedback(assignedOutline.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OUTLINE_NOT_SUBMITTED);
    }

    // ===== getMyOutline / getOutlinesForReviewer / getOutlinesForSupervisor / getOutlineDetail =====

    @Test
    @UnitTestCase(id = "UTC375", method = "getMyOutline", type = Type.NORMAL,
            precondition = "SV có đề cương và 1 bản ghi lịch sử nộp",
            input = "semesterPublicId = <uuid học kỳ>",
            returns = "ThesisOutlineResponse chứa đầy đủ thông tin đề cương và lịch sử nộp")
    void UTC375_getMyOutline_exists_returnResponseWithHistories() {
        UUID semUuid = ongoingSemester.getPublicId();
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/v1.pdf");
        ThesisOutlineHistory h1 = ThesisOutlineHistory.builder()
                .id(701L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/v1.pdf")
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(semUuid)).willReturn(ongoingSemester);
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(assignedOutline.getId()))
                .willReturn(List.of(h1));

        ThesisOutlineResponse response = thesisOutlineService.getMyOutline(semUuid);

        assertThat(response).isNotNull();
        assertThat(response.getPublicId()).isEqualTo(assignedOutline.getPublicId());
        assertThat(response.getStudentName()).isEqualTo("Nguyễn Văn An");
        assertThat(response.getHistories()).hasSize(1);
        assertThat(response.isCanReview()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC386", method = "getMyOutline", type = Type.NORMAL,
            precondition = "SV đã có đề tài nhưng chưa có bản ghi ThesisOutline (chưa phân công GVNX); học kỳ có deadline đang OPEN",
            input = "semesterPublicId = <uuid học kỳ>",
            returns = "ThesisOutlineResponse với publicId = null nhưng có đủ thông tin đề tài và deadlineStatus = OPEN")
    void UTC386_getMyOutline_noOutlineEntity_returnTopicAndDeadlineInfo() {
        UUID semUuid = ongoingSemester.getPublicId();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(semUuid)).willReturn(ongoingSemester);
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.empty());

        ThesisOutlineResponse response = thesisOutlineService.getMyOutline(semUuid);

        assertThat(response).isNotNull();
        assertThat(response.getPublicId()).isNull();
        assertThat(response.getTopicPublicId()).isEqualTo(stage2Topic.getPublicId());
        assertThat(response.getTopicName()).isEqualTo(stage2Topic.getName());
        assertThat(response.getHistories()).isEmpty();
        assertThat(response.getDeadlineName()).isEqualTo("Hạn sinh viên chỉnh sửa & nộp lại đề cương");
        assertThat(response.getDeadlineStartDate()).isEqualTo(openDeadline.getStartDate());
        assertThat(response.getDeadlineEndDate()).isEqualTo(openDeadline.getEndDate());
        assertThat(response.getDeadlineActive()).isTrue();
        assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
    }

    @Test
    @UnitTestCase(id = "UTC387", method = "getMyOutline", type = Type.BOUNDARY,
            precondition = "SV đã có đề cương và deadline nộp đang ở trạng thái EXTENDED",
            input = "semesterPublicId = <uuid học kỳ>",
            returns = "ThesisOutlineResponse chứa deadlineStatus = EXTENDED")
    void UTC387_getMyOutline_extendedDeadline_returnExtendedStatus() {
        UUID semUuid = ongoingSemester.getPublicId();
        assignedOutline.setStatus(OutlineStatus.PENDING);

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(semUuid)).willReturn(ongoingSemester);
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(assignedOutline.getId()))
                .willReturn(List.of());

        ThesisOutlineResponse response = thesisOutlineService.getMyOutline(semUuid);

        assertThat(response).isNotNull();
        assertThat(response.getDeadlineName()).isEqualTo("Hạn sinh viên chỉnh sửa & nộp lại đề cương");
        assertThat(response.getDeadlineActive()).isTrue();
        assertThat(response.getDeadlineStatus()).isEqualTo("EXTENDED");
    }

    @Test
    @UnitTestCase(id = "UTC376", method = "getOutlinesForSupervisor", type = Type.NORMAL,
            precondition = "Giảng viên là đồng GVHD của đề tài",
            input = "semesterPublicId = <uuid>; status = null",
            returns = "Danh sách ThesisOutlineResponse với canWriteAdvisorFeedback = false")
    void UTC376_getOutlinesForSupervisor_coSupervisor_canWriteFeedbackFalse() {
        UUID semUuid = ongoingSemester.getPublicId();
        given(authenticationService.getAccountInfo()).willReturn(coTeacherAccount);
        given(teacherService.findTeacherByEmail(coTeacherAccount.getEmail())).willReturn(Optional.of(coTeacher));
        given(semesterService.getSemesterEntity(semUuid)).willReturn(ongoingSemester);
        given(thesisOutlineRepository.findForSupervisorView(coTeacher.getId(), semUuid, null))
                .willReturn(List.of(assignedOutline));

        List<ThesisOutlineResponse> result = thesisOutlineService.getOutlinesForSupervisor(semUuid, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).isCanWriteAdvisorFeedback()).isFalse();
        assertThat(result.get(0).isCanReview()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC377", method = "getOutlineDetail", type = Type.ABNORMAL,
            precondition = "Giảng viên không liên quan (không phải GVHD, đồng GVHD hay GVNX) truy cập chi tiết đề cương",
            input = "outlinePublicId = <uuid>",
            exception = "AppException: FORBIDDEN")
    void UTC377_getOutlineDetail_unrelatedTeacher_throwForbidden() {
        Account strangerAccount = Account.builder().id(999L).email("other@tlu.edu.vn").status(true).build();
        Teacher strangerTeacher = Teacher.builder().id(99L).account(strangerAccount).build();

        given(authenticationService.getAccountInfo()).willReturn(strangerAccount);
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(teacherService.findTeacherByEmail(strangerAccount.getEmail())).willReturn(Optional.of(strangerTeacher));

        assertThatThrownBy(() -> thesisOutlineService.getOutlineDetail(assignedOutline.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // ===== processExpiredOutlineSubmissionDeadlines =====

    @Test
    @UnitTestCase(id = "UTC378", method = "processExpiredOutlineSubmissionDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ ONGOING đã hết endDate; có 1 đề tài chưa nộp và 1 đề tài đang REQUEST_CHANGES",
            input = "Không có (Scheduled Job)",
            returns = "void; đề cương REQUEST_CHANGES -> REJECTED; cả 2 đề tài -> DISQUALIFIED")
    void UTC378_processExpiredOutlineSubmissionDeadlines_unsubmittedAndRequestChanges_disqualified() {
        Student student2 = Student.builder()
                .id(11L)
                .studentCode("2051060002")
                .account(Account.builder().id(101L).email("sv02@tlu.edu.vn").status(true).build())
                .build();
        ThesisTopic topicUnsubmitted = ThesisTopic.builder()
                .id(502L)
                .semester(ongoingSemester)
                .student(student2)
                .currentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        assignedOutline.setStatus(OutlineStatus.REQUEST_CHANGES);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(expiredDeadline));
        given(thesisTopicRepository.findTopicsForOutlineScan(ongoingSemester.getId()))
                .willReturn(List.of(stage2Topic, topicUnsubmitted));
        given(thesisOutlineRepository.findAllByThesisTopicIdIn(anyList()))
                .willReturn(List.of(assignedOutline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.REJECTED);
        assertThat(stage2Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(stage2Topic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt đề cương đúng hạn");
        assertThat(topicUnsubmitted.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        verify(thesisOutlineRepository).save(assignedOutline);
        verify(thesisTopicRepository).save(stage2Topic);
        verify(thesisTopicRepository).save(topicUnsubmitted);
    }

    @Test
    @UnitTestCase(id = "UTC379", method = "processExpiredOutlineSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "Deadline đã EXTENDED (khép thời gian nộp của SV), đề cương đang ở PENDING chờ GVNX chấm",
            input = "Không có (Scheduled Job)",
            returns = "void; bỏ qua hoàn toàn đề tài có đề cương PENDING, không bị DISQUALIFIED")
    void UTC379_processExpiredOutlineSubmissionDeadlines_pendingOutline_skipped() {
        assignedOutline.setStatus(OutlineStatus.PENDING);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicRepository.findTopicsForOutlineScan(ongoingSemester.getId()))
                .willReturn(List.of(stage2Topic));
        given(thesisOutlineRepository.findAllByThesisTopicIdIn(anyList()))
                .willReturn(List.of(assignedOutline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(stage2Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicRepository, never()).save(any());
        verify(thesisOutlineRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(id = "UTC380", method = "processExpiredOutlineSubmissionDeadlines", type = Type.BOUNDARY,
            precondition = "Deadline nộp đề cương vẫn đang mở (IN_PROGRESS và chưa quá endDate)",
            input = "Không có (Scheduled Job)",
            returns = "void; bỏ qua học kỳ, không quét danh sách đề tài")
    void UTC380_processExpiredOutlineSubmissionDeadlines_stillOpen_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        thesisOutlineService.processExpiredOutlineSubmissionDeadlines();

        verify(thesisTopicRepository, never()).findTopicsForOutlineScan(any());
    }

    // ===== advisorFeedback in outline history (BUG_Outline_History_Advisor_Feedback_Misplaced) =====

    @Test
    @UnitTestCase(id = "UTC447", method = "submitOutline", type = Type.NORMAL,
            precondition = "Đề cương đang REQUEST_CHANGES có advisorFeedback và reviewFeedback cũ",
            input = "file = de_cuong_v2.pdf; submissionNote = \"Đã sửa theo góp ý\"; title = \"Đề cương v2\"",
            returns = "void; targetOutline được reset advisorFeedback và reviewFeedback về null, lưu history PENDING mới")
    void UTC447_submitOutline_resubmitAfterRequestChanges_preservesOldFeedbackAndResetsOutline() {
        assignedOutline.setStatus(OutlineStatus.REQUEST_CHANGES);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/v1.pdf");
        assignedOutline.setAdvisorFeedback("Góp ý của GVHD lần 1");
        assignedOutline.setReviewFeedback("Yêu cầu sửa của TBM lần 1");
        assignedOutline.setReviewedAt(LocalDateTime.now().minusDays(1));

        ThesisOutlineHistory previousHistory = ThesisOutlineHistory.builder()
                .id(201L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/v1.pdf")
                .submissionNote("Lần nộp 1")
                .status(OutlineStatus.REQUEST_CHANGES)
                .reviewFeedback("Yêu cầu sửa của TBM lần 1")
                .advisorFeedback("Góp ý của GVHD lần 1")
                .submittedAt(LocalDateTime.now().minusDays(2))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage2Topic));
        given(thesisOutlineRepository.findByThesisTopicId(stage2Topic.getId()))
                .willReturn(Optional.of(assignedOutline));
        given(cloudinaryFunction.uploadFile(validFile))
                .willReturn("https://res.cloudinary.com/demo/v2.pdf");
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdOrderBySubmittedAtDesc(assignedOutline.getId()))
                .willReturn(Optional.of(previousHistory));

        thesisOutlineService.submitOutline(validFile, "Đã sửa theo góp ý", "Đề cương v2");

        // targetOutline đã được reset feedback cho lần nộp mới
        assertThat(assignedOutline.getAdvisorFeedback()).isNull();
        assertThat(assignedOutline.getReviewFeedback()).isNull();
        assertThat(assignedOutline.getReviewedAt()).isNull();
        assertThat(assignedOutline.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(assignedOutline.getOutlineFile()).isEqualTo("https://res.cloudinary.com/demo/v2.pdf");

        // Bản ghi history mới được tạo cho lần nộp 2
        ArgumentCaptor<ThesisOutlineHistory> historyCaptor = ArgumentCaptor.forClass(ThesisOutlineHistory.class);
        verify(thesisOutlineHistoryRepository).save(historyCaptor.capture());
        ThesisOutlineHistory newHistory = historyCaptor.getValue();
        assertThat(newHistory.getOutlineHistoryFile()).isEqualTo("https://res.cloudinary.com/demo/v2.pdf");
        assertThat(newHistory.getSubmissionNote()).isEqualTo("Đã sửa theo góp ý");
        assertThat(newHistory.getStatus()).isEqualTo(OutlineStatus.PENDING);
        assertThat(newHistory.getAdvisorFeedback()).isNull();
        assertThat(newHistory.getReviewFeedback()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC448", method = "writeAdvisorFeedback", type = Type.NORMAL,
            precondition = "GVHD chính góp ý đề cương có bản ghi lịch sử nộp",
            input = "outlinePublicId = <uuid>; request = {feedback: \"Cần làm rõ chương 3\"}",
            returns = "void; lưu advisorFeedback vào cả ThesisOutline và ThesisOutlineHistory gần nhất")
    void UTC448_writeAdvisorFeedback_mainSupervisorValid_updatesLatestHistoryAdvisorFeedback() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/v1.pdf");
        assignedOutline.setDeadline(extendedDeadline);

        ThesisOutlineHistory latestHistory = ThesisOutlineHistory.builder()
                .id(301L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/v1.pdf")
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(1))
                .build();

        OutlineAdvisorFeedbackRequest request = OutlineAdvisorFeedbackRequest.builder()
                .feedback("Cần làm rõ chương 3")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findFirstByThesisOutlineIdOrderBySubmittedAtDesc(assignedOutline.getId()))
                .willReturn(Optional.of(latestHistory));

        thesisOutlineService.writeAdvisorFeedback(assignedOutline.getPublicId(), request);

        assertThat(assignedOutline.getAdvisorFeedback()).isEqualTo("Cần làm rõ chương 3");
        assertThat(latestHistory.getAdvisorFeedback()).isEqualTo("Cần làm rõ chương 3");
        verify(thesisOutlineRepository).save(assignedOutline);
        verify(thesisOutlineHistoryRepository).save(latestHistory);
    }

    @Test
    @UnitTestCase(id = "UTC449", method = "getOutlineDetail", type = Type.NORMAL,
            precondition = "Sinh viên xem chi tiết đề cương có lịch sử chứa advisorFeedback",
            input = "outlinePublicId = <uuid>",
            returns = "ThesisOutlineResponse chứa histories với advisorFeedback được ánh xạ đầy đủ")
    void UTC449_getOutlineDetail_includesAdvisorFeedbackInHistories() {
        assignedOutline.setStatus(OutlineStatus.PENDING);
        assignedOutline.setOutlineFile("https://res.cloudinary.com/demo/v2.pdf");

        ThesisOutlineHistory h1 = ThesisOutlineHistory.builder()
                .id(1L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/v1.pdf")
                .status(OutlineStatus.REQUEST_CHANGES)
                .reviewFeedback("Sửa lại mục tiêu")
                .advisorFeedback("Cần chi tiết hơn")
                .submittedAt(LocalDateTime.now().minusDays(3))
                .build();

        ThesisOutlineHistory h2 = ThesisOutlineHistory.builder()
                .id(2L)
                .thesisOutline(assignedOutline)
                .outlineHistoryFile("https://res.cloudinary.com/demo/v2.pdf")
                .status(OutlineStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusDays(1))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(thesisOutlineRepository.findByPublicId(assignedOutline.getPublicId()))
                .willReturn(Optional.of(assignedOutline));
        given(thesisOutlineHistoryRepository.findAllByThesisOutlineIdOrderBySubmittedAtDesc(assignedOutline.getId()))
                .willReturn(List.of(h2, h1));

        ThesisOutlineResponse response = thesisOutlineService.getOutlineDetail(assignedOutline.getPublicId());

        assertThat(response).isNotNull();
        assertThat(response.getHistories()).hasSize(2);
        assertThat(response.getHistories().get(0).getAdvisorFeedback()).isNull();
        assertThat(response.getHistories().get(1).getAdvisorFeedback()).isEqualTo("Cần chi tiết hơn");
        assertThat(response.getHistories().get(1).getReviewFeedback()).isEqualTo("Sửa lại mục tiêu");
    }
}


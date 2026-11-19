package com.example.tlu_gpms_system.features.report.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.pdf_scanner.PlagiarismReportExtractorService;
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
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisFinalReportResponse;
import com.example.tlu_gpms_system.features.report.dto.response.ThesisProgressReportResponse;
import com.example.tlu_gpms_system.features.report.entity.FinalReportStatus;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReport;
import com.example.tlu_gpms_system.features.report.entity.ThesisFinalReportHistory;
import com.example.tlu_gpms_system.features.report.entity.ThesisProgressReport;
import com.example.tlu_gpms_system.features.report.mapper.ThesisReportMapping;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportHistoryRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisFinalReportRepository;
import com.example.tlu_gpms_system.features.report.repository.ThesisProgressReportRepository;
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

import java.io.IOException;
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
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisReportServiceImplTest {

    @Mock
    private ThesisProgressReportRepository thesisProgressReportRepository;

    @Mock
    private ThesisFinalReportRepository thesisFinalReportRepository;

    @Mock
    private ThesisFinalReportHistoryRepository thesisFinalReportHistoryRepository;

    @Spy
    private ThesisReportMapping thesisReportMapping = new ThesisReportMapping() {};

    @Mock
    private ThesisTopicService thesisTopicService;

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

    @Mock
    private PlagiarismReportExtractorService plagiarismReportExtractorService;

    @InjectMocks
    private ThesisReportServiceImpl thesisReportService;

    private Account studentAccount;
    private Student student;
    private Account mainTeacherAccount;
    private Teacher mainTeacher;
    private Account coTeacherAccount;
    private Teacher coTeacher;
    private Account otherAccount;
    private Teacher otherTeacher;
    private Semester ongoingSemester;
    private SemesterDeadline openDeadline;
    private SemesterDeadline extendedDeadline;
    private SemesterDeadline expiredDeadline;
    private ThesisTopic stage3Topic;
    private ThesisTopic coSupervisedTopic;
    private ThesisFinalReport pendingFinalReport;
    private ThesisFinalReportHistory pendingHistory;
    private ThesisProgressReport existingProgressReport;
    private MockMultipartFile validPdfFile;
    private MockMultipartFile validDocxFile;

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
                .publicId(UUID.randomUUID())
                .studentCode("2151060001")
                .account(studentAccount)
                .build();

        mainTeacherAccount = Account.builder()
                .id(200L)
                .email("gvhd@tlu.edu.vn")
                .firstName("Trần Thị")
                .lastName("Bình")
                .status(true)
                .build();
        mainTeacher = Teacher.builder()
                .id(20L)
                .publicId(UUID.randomUUID())
                .account(mainTeacherAccount)
                .build();

        coTeacherAccount = Account.builder()
                .id(201L)
                .email("cogvhd@tlu.edu.vn")
                .firstName("Lê Văn")
                .lastName("Cường")
                .status(true)
                .build();
        coTeacher = Teacher.builder()
                .id(21L)
                .publicId(UUID.randomUUID())
                .account(coTeacherAccount)
                .build();

        otherAccount = Account.builder()
                .id(300L)
                .email("other@tlu.edu.vn")
                .firstName("Phạm Minh")
                .lastName("Đức")
                .status(true)
                .build();
        otherTeacher = Teacher.builder()
                .id(30L)
                .publicId(UUID.randomUUID())
                .account(otherAccount)
                .build();

        ongoingSemester = Semester.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .name("2025-2026-2")
                .status(SemesterStatus.ONGOING)
                .build();

        DeadlineTemplate template = DeadlineTemplate.builder()
                .id(4L)
                .code(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
                .name("Hạn nộp báo cáo ĐATN và phiếu theo dõi tiến độ")
                .build();

        LocalDateTime now = LocalDateTime.now();
        openDeadline = SemesterDeadline.builder()
                .id(11L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(now.minusDays(2))
                .endDate(now.plusDays(5))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();

        extendedDeadline = SemesterDeadline.builder()
                .id(12L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(now.minusDays(5))
                .endDate(now.plusDays(2))
                .status(DeadlineStatus.EXTENDED)
                .build();

        expiredDeadline = SemesterDeadline.builder()
                .id(13L)
                .semester(ongoingSemester)
                .template(template)
                .startDate(now.minusDays(10))
                .endDate(now.minusMinutes(10))
                .status(DeadlineStatus.IN_PROGRESS)
                .build();

        stage3Topic = ThesisTopic.builder()
                .id(50L)
                .publicId(UUID.randomUUID())
                .name("Xây dựng hệ thống quản lý đồ án tốt nghiệp")
                .student(student)
                .semester(ongoingSemester)
                .lecturer(mainTeacher)
                .coLecturer(coTeacher)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        coSupervisedTopic = ThesisTopic.builder()
                .id(51L)
                .publicId(UUID.randomUUID())
                .name("Đề tài đồng hướng dẫn")
                .student(student)
                .semester(ongoingSemester)
                .lecturer(otherTeacher)
                .coLecturer(mainTeacher)
                .currentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)
                .status(TopicStatus.IN_PROGRESS)
                .build();

        pendingFinalReport = ThesisFinalReport.builder()
                .id(70L)
                .publicId(UUID.randomUUID())
                .thesisTopic(stage3Topic)
                .supervisor(mainTeacher)
                .deadline(openDeadline)
                .finalReportFile("https://res.cloudinary.com/demo/final_report.pdf")
                .status(FinalReportStatus.PENDING)
                .submittedAt(now.minusHours(3))
                .build();

        pendingHistory = ThesisFinalReportHistory.builder()
                .id(80L)
                .publicId(UUID.randomUUID())
                .finalReport(pendingFinalReport)
                .finalHistoryFile("https://res.cloudinary.com/demo/final_report.pdf")
                .status(FinalReportStatus.PENDING)
                .submittedAt(now.minusHours(3))
                .build();

        existingProgressReport = ThesisProgressReport.builder()
                .id(90L)
                .publicId(UUID.randomUUID())
                .thesisTopic(stage3Topic)
                .supervisor(mainTeacher)
                .progressFile("https://res.cloudinary.com/demo/progress.pdf")
                .supervisorNote("Hoàn thành đúng tiến độ")
                .submittedAt(now.minusDays(1))
                .build();

        validPdfFile = new MockMultipartFile(
                "file",
                "DHKTPM17A_2151060001_NguyenVanAn.pdf",
                "application/pdf",
                "noi-dung-bao-cao".getBytes(StandardCharsets.UTF_8)
        );
        validDocxFile = new MockMultipartFile(
                "file",
                "DHKTPM17A_2151060001_NguyenVanAn.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "noi-dung-bao-cao-docx".getBytes(StandardCharsets.UTF_8)
        );
    }

    // ===== submitProgressReport =====

    @Test
    @UnitTestCase(
            id = "UTC402",
            method = "submitProgressReport",
            type = Type.NORMAL,
            precondition = "GVHD chính đăng nhập; đề tài ở STAGE_3_OUTLINE_APPROVED & IN_PROGRESS; mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đang mở; chưa có ThesisProgressReport",
            input = "topicPublicId = <uuid đề tài>; file = report.pdf; supervisorNote = \"Đạt tiến độ\"",
            returns = "void; lưu ThesisProgressReport mới và gửi thông báo SSE cho sinh viên"
    )
    void UTC402_submitProgressReport_validNew_saveAndNotify() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/progress_new.pdf");
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "  Đạt tiến độ  ");

        ArgumentCaptor<ThesisProgressReport> captor = ArgumentCaptor.forClass(ThesisProgressReport.class);
        verify(thesisProgressReportRepository).save(captor.capture());
        ThesisProgressReport saved = captor.getValue();
        assertThat(saved.getThesisTopic()).isEqualTo(stage3Topic);
        assertThat(saved.getSupervisor()).isEqualTo(mainTeacher);
        assertThat(saved.getProgressFile()).isEqualTo("https://res.cloudinary.com/demo/progress_new.pdf");
        assertThat(saved.getSupervisorNote()).isEqualTo("Đạt tiến độ");
        assertThat(saved.getSubmittedAt()).isNotNull();
        verify(notificationService).pushNotification(contains("phiếu theo dõi tiến độ"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC403",
            method = "submitProgressReport",
            type = Type.NORMAL,
            precondition = "Đã có ThesisProgressReport của đề tài; mốc đang EXTENDED (thời gian gia hạn chấm) nhưng chưa hết endDate",
            input = "topicPublicId = <uuid đề tài>; file = report.pdf; supervisorNote = \"Cập nhật lần 2\"",
            returns = "void; cập nhật file và ghi chú mới trên bản ghi ThesisProgressReport hiện có"
    )
    void UTC403_submitProgressReport_extendedDeadlineUpdate_overwriteExisting() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/progress_v2.pdf");
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(existingProgressReport));

        thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "Cập nhật lần 2");

        verify(thesisProgressReportRepository).save(existingProgressReport);
        assertThat(existingProgressReport.getProgressFile()).isEqualTo("https://res.cloudinary.com/demo/progress_v2.pdf");
        assertThat(existingProgressReport.getSupervisorNote()).isEqualTo("Cập nhật lần 2");
        verify(notificationService).pushNotification(contains("phiếu theo dõi tiến độ"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC404",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "thesisTopicService.getTopicByPublicId trả về Optional.empty()",
            input = "topicPublicId = <uuid không tồn tại>; file = report.pdf",
            exception = "AppException: THESIS_TOPIC_NOT_FOUND (\"Không tìm thấy đề tài đồ án\")"
    )
    void UTC404_submitProgressReport_topicNotFound_throwAppException() {
        UUID missingTopicId = UUID.randomUUID();
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(missingTopicId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(missingTopicId, validPdfFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_TOPIC_NOT_FOUND);
        verify(thesisProgressReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC405",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "Giảng viên đăng nhập là GVHD đồng hướng dẫn (coLecturer) của đề tài",
            input = "topicPublicId = <uuid đề tài>; file = report.pdf",
            exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập\")"
    )
    void UTC405_submitProgressReport_coSupervisorOnly_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(coTeacherAccount);
        given(teacherService.findTeacherByEmail(coTeacherAccount.getEmail())).willReturn(Optional.of(coTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(thesisProgressReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC406",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "Đề tài có status = DISQUALIFIED",
            input = "topicPublicId = <uuid đề tài bị đình chỉ>; file = report.pdf",
            exception = "AppException: TOPIC_NOT_IN_PROGRESS (\"Đề tài không ở trạng thái đang thực hiện\")"
    )
    void UTC406_submitProgressReport_topicDisqualified_throwAppException() {
        stage3Topic.setStatus(TopicStatus.DISQUALIFIED);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        verify(thesisProgressReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC407",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "Đề tài đang ở STAGE_2_TOPIC_CONFIRMED (chưa duyệt đề cương)",
            input = "topicPublicId = <uuid đề tài>; file = report.pdf",
            exception = "AppException: REPORT_STAGE_INVALID (\"Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo\")"
    )
    void UTC407_submitProgressReport_stageInvalid_throwAppException() {
        stage3Topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_STAGE_INVALID);
        verify(thesisProgressReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC408",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "Chưa cấu hình mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI trong học kỳ",
            input = "topicPublicId = <uuid đề tài>; file = report.pdf",
            exception = "AppException: REPORT_DEADLINE_NOT_FOUND (\"Chưa cấu hình thời hạn nộp báo cáo cho học kỳ này\")"
    )
    void UTC408_submitProgressReport_deadlineNotFound_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_DEADLINE_NOT_FOUND);
        verify(thesisProgressReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC409",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "Mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đã quá endDate",
            input = "topicPublicId = <uuid đề tài>; file = report.pdf",
            exception = "AppException: PROGRESS_REPORT_DEADLINE_CLOSED (\"Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc\")"
    )
    void UTC409_submitProgressReport_deadlineClosed_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), validPdfFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PROGRESS_REPORT_DEADLINE_CLOSED);
        verify(thesisProgressReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC410",
            method = "submitProgressReport",
            type = Type.ABNORMAL,
            precondition = "Mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đang mở; file tải lên có đuôi .xlsx không hợp lệ",
            input = "topicPublicId = <uuid đề tài>; file = invalid.xlsx",
            exception = "AppException: REPORT_FILE_INVALID_FORMAT (\"File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf\")"
    )
    void UTC410_submitProgressReport_invalidFileFormat_throwAppException() {
        MockMultipartFile invalidFile = new MockMultipartFile(
                "file",
                "invalid.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "data".getBytes(StandardCharsets.UTF_8)
        );
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisTopicService.getTopicByPublicId(stage3Topic.getPublicId())).willReturn(Optional.of(stage3Topic));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));

        assertThatThrownBy(() -> thesisReportService.submitProgressReport(stage3Topic.getPublicId(), invalidFile, "Ghi chú"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisProgressReportRepository, never()).save(any());
    }

    // ===== submitFinalReport =====

    @Test
    @UnitTestCase(
            id = "UTC411",
            method = "submitFinalReport",
            type = Type.NORMAL,
            precondition = "Sinh viên sở hữu đề tài STAGE_3_OUTLINE_APPROVED & IN_PROGRESS; chưa từng nộp báo cáo; mốc đang mở",
            input = "file = report.docx",
            returns = "void; tạo mới ThesisFinalReport (PENDING, gắn deadline) + ThesisFinalReportHistory và gửi SSE cho GVHD chính"
    )
    void UTC411_submitFinalReport_firstSubmission_createReportHistoryAndNotify() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(validDocxFile)).willReturn("https://res.cloudinary.com/demo/final_v1.docx");
        given(thesisFinalReportRepository.save(any(ThesisFinalReport.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        thesisReportService.submitFinalReport(validDocxFile);

        ArgumentCaptor<ThesisFinalReport> reportCaptor = ArgumentCaptor.forClass(ThesisFinalReport.class);
        verify(thesisFinalReportRepository).save(reportCaptor.capture());
        ThesisFinalReport savedReport = reportCaptor.getValue();
        assertThat(savedReport.getThesisTopic()).isEqualTo(stage3Topic);
        assertThat(savedReport.getSupervisor()).isEqualTo(mainTeacher);
        assertThat(savedReport.getDeadline()).isEqualTo(openDeadline);
        assertThat(savedReport.getFinalReportFile()).isEqualTo("https://res.cloudinary.com/demo/final_v1.docx");
        assertThat(savedReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);

        ArgumentCaptor<ThesisFinalReportHistory> historyCaptor = ArgumentCaptor.forClass(ThesisFinalReportHistory.class);
        verify(thesisFinalReportHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getFinalHistoryFile()).isEqualTo("https://res.cloudinary.com/demo/final_v1.docx");
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(FinalReportStatus.PENDING);

        verify(notificationService).pushNotification(contains("đã nộp báo cáo hoàn thiện"), eq(mainTeacherAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC412",
            method = "submitFinalReport",
            type = Type.NORMAL,
            precondition = "Sinh viên đã có ThesisFinalReport ở trạng thái REQUEST_CHANGES; mốc nộp đang mở",
            input = "file = report.pdf",
            returns = "void; cập nhật ThesisFinalReport sang PENDING, reset kết quả thẩm định cũ, lưu thêm bản ghi ThesisFinalReportHistory mới"
    )
    void UTC412_submitFinalReport_resubmitAfterRequestChanges_updateAndAddHistory() {
        pendingFinalReport.setStatus(FinalReportStatus.REQUEST_CHANGES);
        pendingFinalReport.setPlagiarismRate(20.0);
        pendingFinalReport.setPlagiarismFile("https://res.cloudinary.com/demo/old_plagiarism.pdf");
        pendingFinalReport.setSupervisorFeedback("Cần sửa lại chương 2");
        pendingFinalReport.setReviewedAt(LocalDateTime.now().minusDays(1));

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/final_v2.pdf");
        given(thesisFinalReportRepository.save(pendingFinalReport)).willReturn(pendingFinalReport);

        thesisReportService.submitFinalReport(validPdfFile);

        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(pendingFinalReport.getFinalReportFile()).isEqualTo("https://res.cloudinary.com/demo/final_v2.pdf");
        assertThat(pendingFinalReport.getPlagiarismRate()).isNull();
        assertThat(pendingFinalReport.getPlagiarismFile()).isNull();
        assertThat(pendingFinalReport.getSupervisorFeedback()).isNull();
        assertThat(pendingFinalReport.getReviewedAt()).isNull();
        verify(thesisFinalReportRepository).save(pendingFinalReport);
        verify(thesisFinalReportHistoryRepository).save(any(ThesisFinalReportHistory.class));
        verify(notificationService).pushNotification(contains("đã nộp báo cáo hoàn thiện"), eq(mainTeacherAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC450",
            method = "submitFinalReport",
            type = Type.NORMAL,
            precondition = "Sinh viên đã có ThesisFinalReport đang ở trạng thái PENDING; nộp lại file mới khi mốc mở",
            input = "file = report_overwrite.pdf",
            returns = "void; cập nhật đè file và submittedAt vào bản ghi ThesisFinalReportHistory PENDING hiện tại thay vì tạo mới"
    )
    void UTC450_submitFinalReport_resubmitWhilePending_updatesExistingPendingHistory() {
        pendingFinalReport.setStatus(FinalReportStatus.PENDING);
        pendingFinalReport.setFinalReportFile("https://res.cloudinary.com/demo/initial.pdf");

        ThesisFinalReportHistory existingPendingHistory = ThesisFinalReportHistory.builder()
                .id(999L)
                .finalReport(pendingFinalReport)
                .finalHistoryFile("https://res.cloudinary.com/demo/initial.pdf")
                .status(FinalReportStatus.PENDING)
                .submittedAt(LocalDateTime.now().minusHours(3))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(cloudinaryFunction.uploadFile(validPdfFile))
                .willReturn("https://res.cloudinary.com/demo/overwrite.pdf");
        given(thesisFinalReportRepository.save(pendingFinalReport)).willReturn(pendingFinalReport);
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                pendingFinalReport.getId(),
                FinalReportStatus.PENDING
        )).willReturn(Optional.of(existingPendingHistory));

        thesisReportService.submitFinalReport(validPdfFile);

        ArgumentCaptor<ThesisFinalReportHistory> historyCaptor = ArgumentCaptor.forClass(ThesisFinalReportHistory.class);
        verify(thesisFinalReportHistoryRepository).save(historyCaptor.capture());
        ThesisFinalReportHistory savedHistory = historyCaptor.getValue();
        assertThat(savedHistory.getId()).isEqualTo(999L);
        assertThat(savedHistory.getFinalHistoryFile()).isEqualTo("https://res.cloudinary.com/demo/overwrite.pdf");
        assertThat(savedHistory.getStatus()).isEqualTo(FinalReportStatus.PENDING);

        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(pendingFinalReport.getFinalReportFile()).isEqualTo("https://res.cloudinary.com/demo/overwrite.pdf");
        verify(notificationService).pushNotification(contains("đã nộp báo cáo hoàn thiện"), eq(mainTeacherAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC413",
            method = "submitFinalReport",
            type = Type.BOUNDARY,
            precondition = "Sinh viên hợp lệ; mốc nộp đang mở",
            input = "file = boundary.pdf (dung lượng đúng 10MB - 1 byte)",
            returns = "void; chấp nhận file sát biên dưới 10MB và lưu ThesisFinalReport"
    )
    void UTC413_submitFinalReport_fileSizeJustBelow10Mb_succeed() {
        byte[] boundaryBytes = new byte[10 * 1024 * 1024 - 1];
        MockMultipartFile boundaryFile = new MockMultipartFile(
                "file",
                "DHKTPM17A_2151060001_NguyenVanAn.pdf",
                "application/pdf",
                boundaryBytes
        );
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(cloudinaryFunction.uploadFile(boundaryFile)).willReturn("https://res.cloudinary.com/demo/boundary.pdf");
        given(thesisFinalReportRepository.save(any(ThesisFinalReport.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        thesisReportService.submitFinalReport(boundaryFile);

        verify(cloudinaryFunction).uploadFile(boundaryFile);
        verify(thesisFinalReportRepository).save(any(ThesisFinalReport.class));
    }

    @Test
    @UnitTestCase(
            id = "UTC414",
            method = "submitFinalReport",
            type = Type.ABNORMAL,
            precondition = "N/A",
            input = "file = oversized.pdf (dung lượng đúng 10MB = 10 * 1024 * 1024 bytes)",
            exception = "AppException: REPORT_FILE_TOO_LARGE (\"File tải lên phải nhỏ hơn 10MB\")"
    )
    void UTC414_submitFinalReport_fileSizeExactly10Mb_throwAppException() {
        byte[] oversizedBytes = new byte[10 * 1024 * 1024];
        MockMultipartFile oversizedFile = new MockMultipartFile("file", "oversized.pdf", "application/pdf", oversizedBytes);

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(oversizedFile))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_TOO_LARGE);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC415",
            method = "submitFinalReport",
            type = Type.ABNORMAL,
            precondition = "Đề tài của sinh viên có status = DISQUALIFIED",
            input = "file = report.pdf",
            exception = "AppException: TOPIC_NOT_IN_PROGRESS (\"Đề tài không ở trạng thái đang thực hiện\")"
    )
    void UTC415_submitFinalReport_topicDisqualified_throwAppException() {
        stage3Topic.setStatus(TopicStatus.DISQUALIFIED);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(validPdfFile))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC416",
            method = "submitFinalReport",
            type = Type.ABNORMAL,
            precondition = "Đề tài của sinh viên đang ở STAGE_2_TOPIC_CONFIRMED (chưa duyệt đề cương)",
            input = "file = report.pdf",
            exception = "AppException: REPORT_STAGE_INVALID (\"Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo\")"
    )
    void UTC416_submitFinalReport_stageInvalid_throwAppException() {
        stage3Topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(validPdfFile))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_STAGE_INVALID);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC417",
            method = "submitFinalReport",
            type = Type.ABNORMAL,
            precondition = "ThesisFinalReport hiện tại đã ở trạng thái APPROVED",
            input = "file = report.pdf",
            exception = "AppException: FINAL_REPORT_ALREADY_FINALIZED (\"Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại\")"
    )
    void UTC417_submitFinalReport_alreadyApproved_throwAppException() {
        pendingFinalReport.setStatus(FinalReportStatus.APPROVED);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(validPdfFile))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_ALREADY_FINALIZED);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC418",
            method = "submitFinalReport",
            type = Type.ABNORMAL,
            precondition = "Mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đã chuyển sang EXTENDED (chỉ dành cho GV chấm)",
            input = "file = report.pdf",
            exception = "AppException: FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED (\"Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc\")"
    )
    void UTC418_submitFinalReport_deadlineExtended_throwAppException() {
        pendingFinalReport.setDeadline(extendedDeadline);
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.submitFinalReport(validPdfFile))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    // ===== reviewFinalReport =====

    @Test
    @UnitTestCase(
            id = "UTC419",
            method = "reviewFinalReport",
            type = Type.NORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING trong thời gian nộp; đã nộp ThesisProgressReport",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 12.5; plagiarismFile = turnitin.pdf; decision = APPROVED; feedback = \"Đạt yêu cầu\"",
            returns = "void; cập nhật Report & History thành APPROVED, nâng topic.currentStage = STAGE_4_REPORT_APPROVED và gửi SSE"
    )
    void UTC419_reviewFinalReport_approvedInSubmissionWindow_upgradeStageAndNotify() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/plagiarism.pdf");
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                pendingFinalReport.getId(), FinalReportStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                12.5,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "Đạt yêu cầu"
        );

        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(pendingFinalReport.getPlagiarismRate()).isEqualTo(12.5);
        assertThat(pendingFinalReport.getPlagiarismFile()).isEqualTo("https://res.cloudinary.com/demo/plagiarism.pdf");
        assertThat(pendingFinalReport.getSupervisorFeedback()).isEqualTo("Đạt yêu cầu");
        assertThat(pendingHistory.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        assertThat(pendingHistory.getPlagiarismRate()).isEqualTo(12.5);
        assertThat(stage3Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_4_REPORT_APPROVED);

        verify(thesisFinalReportHistoryRepository).save(pendingHistory);
        verify(thesisFinalReportRepository).save(pendingFinalReport);
        verify(thesisTopicService).save(stage3Topic);
        verify(notificationService).pushNotification(contains("phê duyệt ĐẠT"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC420",
            method = "reviewFinalReport",
            type = Type.NORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING trong thời gian nộp; đã nộp ThesisProgressReport",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 32.0; plagiarismFile = turnitin.pdf; decision = REQUEST_CHANGES; feedback = \"Giảm tỷ lệ trùng lặp\"",
            returns = "void; cập nhật Report & History thành REQUEST_CHANGES, giữ STAGE_3_OUTLINE_APPROVED và gửi SSE"
    )
    void UTC420_reviewFinalReport_requestChangesInSubmissionWindow_keepStageAndNotify() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/plagiarism.pdf");
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                pendingFinalReport.getId(), FinalReportStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                32.0,
                validPdfFile,
                FinalReportStatus.REQUEST_CHANGES,
                "Giảm tỷ lệ trùng lặp"
        );

        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(pendingHistory.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
        assertThat(stage3Topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_3_OUTLINE_APPROVED);
        assertThat(stage3Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        verify(thesisTopicService, never()).save(any());
        verify(notificationService).pushNotification(contains("cần chỉnh sửa"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC421",
            method = "reviewFinalReport",
            type = Type.NORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; mốc ở trạng thái EXTENDED (gia hạn chấm); đã nộp phiếu tiến độ",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 45.0; plagiarismFile = turnitin.pdf; decision = REJECTED; feedback = \"Đạo văn vượt ngưỡng\"",
            returns = "void; cập nhật Report & History thành REJECTED, chuyển topic.status = DISQUALIFIED và gửi SSE"
    )
    void UTC421_reviewFinalReport_rejectedInExtendedWindow_disqualifyTopicAndNotify() {
        pendingFinalReport.setDeadline(extendedDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/plagiarism.pdf");
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                pendingFinalReport.getId(), FinalReportStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                45.0,
                validPdfFile,
                FinalReportStatus.REJECTED,
                "Đạo văn vượt ngưỡng"
        );

        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.REJECTED);
        assertThat(stage3Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(stage3Topic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");
        verify(thesisTopicService).save(stage3Topic);
        verify(notificationService).pushNotification(contains("đã bị đình chỉ"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC422",
            method = "reviewFinalReport",
            type = Type.BOUNDARY,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đã nộp phiếu tiến độ",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 0.0 (biên dưới); plagiarismFile = turnitin.pdf; decision = APPROVED",
            returns = "void; chấp nhận tỷ lệ đạo văn 0.0% và phê duyệt báo cáo"
    )
    void UTC422_reviewFinalReport_plagiarismRateZeroBoundary_succeed() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/plagiarism.pdf");
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                pendingFinalReport.getId(), FinalReportStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                0.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                null
        );

        assertThat(pendingFinalReport.getPlagiarismRate()).isEqualTo(0.0);
        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.APPROVED);
        verify(thesisTopicService).save(stage3Topic);
    }

    @Test
    @UnitTestCase(
            id = "UTC423",
            method = "reviewFinalReport",
            type = Type.BOUNDARY,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đã nộp phiếu tiến độ",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 100.0 (biên trên); plagiarismFile = turnitin.pdf; decision = REQUEST_CHANGES",
            returns = "void; chấp nhận tỷ lệ đạo văn 100.0% và yêu cầu chỉnh sửa"
    )
    void UTC423_reviewFinalReport_plagiarismRateHundredBoundary_succeed() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        given(cloudinaryFunction.uploadFile(validPdfFile)).willReturn("https://res.cloudinary.com/demo/plagiarism.pdf");
        given(thesisFinalReportHistoryRepository.findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                pendingFinalReport.getId(), FinalReportStatus.PENDING))
                .willReturn(Optional.of(pendingHistory));

        thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                100.0,
                validPdfFile,
                FinalReportStatus.REQUEST_CHANGES,
                "Cần chỉnh sửa lại toàn bộ"
        );

        assertThat(pendingFinalReport.getPlagiarismRate()).isEqualTo(100.0);
        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.REQUEST_CHANGES);
    }

    @Test
    @UnitTestCase(
            id = "UTC424",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "N/A",
            input = "finalReportPublicId = <uuid>; plagiarismRate = null; plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: PLAGIARISM_RATE_REQUIRED (\"Vui lòng nhập tỷ lệ đạo văn\")"
    )
    void UTC424_reviewFinalReport_plagiarismRateNull_throwAppException() {
        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                null,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "OK"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_REQUIRED);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC425",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "N/A",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 100.1; plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: PLAGIARISM_RATE_INVALID (\"Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%\")"
    )
    void UTC425_reviewFinalReport_plagiarismRateOutOfRange_throwAppException() {
        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                100.1,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "OK"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_INVALID);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC426",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "Giảng viên đăng nhập là GVHD đồng hướng dẫn (coLecturer) của đề tài",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 10.0; plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập\")"
    )
    void UTC426_reviewFinalReport_coSupervisorOnly_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(coTeacherAccount);
        given(teacherService.findTeacherByEmail(coTeacherAccount.getEmail())).willReturn(Optional.of(coTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                10.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "OK"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC427",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "GVHD chính chưa nộp Phiếu theo dõi tiến độ (ThesisProgressReport) cho đề tài",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 10.0; plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: PROGRESS_REPORT_NOT_SUBMITTED (\"GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này\")"
    )
    void UTC427_reviewFinalReport_progressReportNotSubmitted_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(false);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                10.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "OK"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PROGRESS_REPORT_NOT_SUBMITTED);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC428",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "Báo cáo đang ở trạng thái REQUEST_CHANGES (không phải PENDING)",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 10.0; plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: FINAL_REPORT_NOT_PENDING (\"Báo cáo không ở trạng thái chờ thẩm định\")"
    )
    void UTC428_reviewFinalReport_reportNotPending_throwAppException() {
        pendingFinalReport.setStatus(FinalReportStatus.REQUEST_CHANGES);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                10.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "OK"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_NOT_PENDING);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC429",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "Mốc đang trong thời gian nộp (IN_PROGRESS), GVHD gửi decision = REJECTED",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 60.0; plagiarismFile = turnitin.pdf; decision = REJECTED",
            exception = "AppException: FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD (\"Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)\")"
    )
    void UTC429_reviewFinalReport_rejectedDuringSubmissionWindow_throwAppException() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                60.0,
                validPdfFile,
                FinalReportStatus.REJECTED,
                "Không đạt"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC430",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "Mốc đang trong thời gian gia hạn chấm (EXTENDED), GVHD gửi decision = REQUEST_CHANGES",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 25.0; plagiarismFile = turnitin.pdf; decision = REQUEST_CHANGES",
            exception = "AppException: FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD (\"Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)\")"
    )
    void UTC430_reviewFinalReport_requestChangesDuringExtendedWindow_throwAppException() {
        pendingFinalReport.setDeadline(extendedDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                25.0,
                validPdfFile,
                FinalReportStatus.REQUEST_CHANGES,
                "Sửa lại"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC431",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "Đã quá endDate của mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 10.0; plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: FINAL_REPORT_GRADING_CLOSED (\"Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn\")"
    )
    void UTC431_reviewFinalReport_gradingDeadlineClosed_throwAppException() {
        pendingFinalReport.setDeadline(expiredDeadline);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                10.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "OK"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FINAL_REPORT_GRADING_CLOSED);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    // ===== getMyFinalReport =====

    @Test
    @UnitTestCase(
            id = "UTC432",
            method = "getMyFinalReport",
            type = Type.NORMAL,
            precondition = "Sinh viên đã nộp báo cáo Final và GVHD đã nộp phiếu theo dõi tiến độ",
            input = "semesterPublicId = null",
            returns = "ThesisFinalReportResponse chứa thông tin báo cáo, progressReport và histories"
    )
    void UTC432_getMyFinalReport_hasReportAndProgress_returnFullResponse() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(existingProgressReport));
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisFinalReportHistoryRepository.findAllByFinalReportIdOrderBySubmittedAtDescIdDesc(pendingFinalReport.getId()))
                .willReturn(List.of(pendingHistory));

        ThesisFinalReportResponse response = thesisReportService.getMyFinalReport(null);

        assertThat(response).isNotNull();
        assertThat(response.getPublicId()).isEqualTo(pendingFinalReport.getPublicId());
        assertThat(response.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        assertThat(response.getProgressReport()).isNotNull();
        assertThat(response.getProgressReport().getPublicId()).isEqualTo(existingProgressReport.getPublicId());
        assertThat(response.getHistories()).hasSize(1);
        assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
    }

    @Test
    @UnitTestCase(
            id = "UTC433",
            method = "getMyFinalReport",
            type = Type.BOUNDARY,
            precondition = "Sinh viên có đề tài nhưng chưa nộp báo cáo Final và chưa có phiếu tiến độ",
            input = "semesterPublicId = null",
            returns = "ThesisFinalReportResponse không báo lỗi với publicId = null, progressReport = null, histories rỗng"
    )
    void UTC433_getMyFinalReport_noReportSubmittedYet_returnTopicAndEmptyHistories() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());
        given(thesisFinalReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        ThesisFinalReportResponse response = thesisReportService.getMyFinalReport(null);

        assertThat(response).isNotNull();
        assertThat(response.getPublicId()).isNull();
        assertThat(response.getTopicPublicId()).isEqualTo(stage3Topic.getPublicId());
        assertThat(response.getProgressReport()).isNull();
        assertThat(response.getHistories()).isEmpty();
        assertThat(response.getDeadlineStatus()).isEqualTo("OPEN");
    }

    // ===== getMyProgressReport =====

    @Test
    @UnitTestCase(
            id = "UTC434",
            method = "getMyProgressReport",
            type = Type.BOUNDARY,
            precondition = "Sinh viên có đề tài trong học kỳ nhưng GVHD chưa nộp phiếu theo dõi tiến độ",
            input = "semesterPublicId = null",
            returns = "null (không báo lỗi)"
    )
    void UTC434_getMyProgressReport_notSubmittedYet_returnNull() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicService.getTopicByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(stage3Topic));
        given(thesisProgressReportRepository.findByThesisTopicId(stage3Topic.getId())).willReturn(Optional.empty());

        ThesisProgressReportResponse response = thesisReportService.getMyProgressReport(null);

        assertThat(response).isNull();
    }

    // ===== getFinalReportsForSupervisor =====

    @Test
    @UnitTestCase(
            id = "UTC435",
            method = "getFinalReportsForSupervisor",
            type = Type.NORMAL,
            precondition = "Giảng viên hướng dẫn chính 1 đề tài (đã nộp báo cáo) và đồng hướng dẫn 1 đề tài (chưa nộp báo cáo)",
            input = "semesterPublicId = null; status = null",
            returns = "Danh sách 2 phần tử: đề tài chính có canReview = true, đề tài đồng hướng dẫn có canReview = false"
    )
    void UTC435_getFinalReportsForSupervisor_mainAndCoSupervisor_returnWithCorrectPermissions() {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline));
        given(thesisTopicService.getTopicsForSupervisorInSemester(mainTeacher.getId(), ongoingSemester.getPublicId()))
                .willReturn(List.of(stage3Topic, coSupervisedTopic));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(anyList()))
                .willReturn(List.of(pendingFinalReport));
        given(thesisProgressReportRepository.findAllByThesisTopicIdIn(anyList()))
                .willReturn(List.of(existingProgressReport));

        List<ThesisFinalReportResponse> responses = thesisReportService.getFinalReportsForSupervisor(null, null);

        assertThat(responses).hasSize(2);
        ThesisFinalReportResponse mainItem = responses.stream()
                .filter(r -> stage3Topic.getPublicId().equals(r.getTopicPublicId()))
                .findFirst()
                .orElseThrow();
        ThesisFinalReportResponse coItem = responses.stream()
                .filter(r -> coSupervisedTopic.getPublicId().equals(r.getTopicPublicId()))
                .findFirst()
                .orElseThrow();

        assertThat(mainItem.isCanReview()).isTrue();
        assertThat(mainItem.isCanSubmitProgressReport()).isTrue();
        assertThat(mainItem.getProgressReport()).isNotNull();

        assertThat(coItem.isCanReview()).isFalse();
        assertThat(coItem.isCanSubmitProgressReport()).isFalse();
        assertThat(coItem.getPublicId()).isNull();
    }

    // ===== getFinalReportDetail =====

    @Test
    @UnitTestCase(
            id = "UTC436",
            method = "getFinalReportDetail",
            type = Type.ABNORMAL,
            precondition = "Người dùng đăng nhập là giảng viên khác (không phải SV sở hữu, không phải GVHD chính hoặc phụ)",
            input = "finalReportPublicId = <uuid>",
            exception = "AppException: FORBIDDEN (\"Bạn không có quyền truy cập\")"
    )
    void UTC436_getFinalReportDetail_unrelatedTeacher_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(otherAccount);
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(teacherService.findTeacherByEmail(otherAccount.getEmail())).willReturn(Optional.of(otherTeacher));

        assertThatThrownBy(() -> thesisReportService.getFinalReportDetail(pendingFinalReport.getPublicId()))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    // ===== processExpiredReportSubmissionDeadlines =====

    @Test
    @UnitTestCase(
            id = "UTC437",
            method = "processExpiredReportSubmissionDeadlines",
            type = Type.NORMAL,
            precondition = "Học kỳ ONGOING có mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đã hết hạn; đề tài ở STAGE_3 có báo cáo PENDING (kể cả chưa có phiếu tiến độ)",
            input = "N/A",
            returns = "void; Ưu tiên 1 bỏ qua hoàn toàn đề tài có báo cáo PENDING, không đổi trạng thái hay gửi thông báo"
    )
    void UTC437_processExpiredReportSubmissionDeadlines_pendingReport_skipDisqualification() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(expiredDeadline));
        given(thesisTopicService.getStage3TopicsForReportScan(ongoingSemester.getId()))
                .willReturn(List.of(stage3Topic));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(stage3Topic.getId())))
                .willReturn(List.of(pendingFinalReport));

        thesisReportService.processExpiredReportSubmissionDeadlines();

        assertThat(stage3Topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.PENDING);
        verify(thesisFinalReportRepository, never()).save(any());
        verify(thesisTopicService, never()).save(any());
        verify(notificationService, never()).pushNotification(any(), any());
    }

    @Test
    @UnitTestCase(
            id = "UTC438",
            method = "processExpiredReportSubmissionDeadlines",
            type = Type.NORMAL,
            precondition = "Học kỳ ONGOING có mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đã hết hạn; sinh viên chưa nộp báo cáo Final",
            input = "N/A",
            returns = "void; chuyển topic.status = DISQUALIFIED với lý do quá hạn báo cáo và gửi SSE cho sinh viên"
    )
    void UTC438_processExpiredReportSubmissionDeadlines_notSubmitted_disqualifyAndNotify() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(expiredDeadline));
        given(thesisTopicService.getStage3TopicsForReportScan(ongoingSemester.getId()))
                .willReturn(List.of(stage3Topic));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(stage3Topic.getId())))
                .willReturn(List.of());

        thesisReportService.processExpiredReportSubmissionDeadlines();

        assertThat(stage3Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(stage3Topic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");
        verify(thesisTopicService).save(stage3Topic);
        verify(notificationService).pushNotification(contains("đã bị đình chỉ"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC439",
            method = "processExpiredReportSubmissionDeadlines",
            type = Type.NORMAL,
            precondition = "Mốc đã chuyển sang EXTENDED (đóng nộp với SV); báo cáo đang ở REQUEST_CHANGES",
            input = "N/A",
            returns = "void; chuyển report.status = REJECTED, topic.status = DISQUALIFIED và gửi SSE cho sinh viên"
    )
    void UTC439_processExpiredReportSubmissionDeadlines_requestChangesOnExtended_rejectAndDisqualify() {
        pendingFinalReport.setStatus(FinalReportStatus.REQUEST_CHANGES);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(extendedDeadline));
        given(thesisTopicService.getStage3TopicsForReportScan(ongoingSemester.getId()))
                .willReturn(List.of(stage3Topic));
        given(thesisFinalReportRepository.findAllByThesisTopicIdIn(List.of(stage3Topic.getId())))
                .willReturn(List.of(pendingFinalReport));

        thesisReportService.processExpiredReportSubmissionDeadlines();

        assertThat(pendingFinalReport.getStatus()).isEqualTo(FinalReportStatus.REJECTED);
        assertThat(stage3Topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(stage3Topic.getDisqualificationReason()).isEqualTo("Không hoàn thành phê duyệt báo cáo đúng hạn");
        verify(thesisFinalReportRepository).save(pendingFinalReport);
        verify(thesisTopicService).save(stage3Topic);
        verify(notificationService).pushNotification(contains("đã bị đình chỉ"), eq(studentAccount));
    }

    @Test
    @UnitTestCase(
            id = "UTC440",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đã nộp phiếu tiến độ",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 35.1 (vượt quá 35%); plagiarismFile = turnitin.pdf; decision = APPROVED",
            exception = "AppException: PLAGIARISM_RATE_EXCEEDED (\"Tỷ lệ đạo văn vượt quá 35%, không đủ điều kiện phê duyệt Đạt\")"
    )
    void UTC440_reviewFinalReport_approvedWithPlagiarismRateExceeded_throwAppException() {
        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                35.1,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "Đạt"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_RATE_EXCEEDED);
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC441",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đã nộp phiếu tiến độ; file PDF quét trùng lặp có điểm lệch với số GVHD nhập",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 15.0; plagiarismFile = turnitin.pdf (bên trong PDF ghi 25.0); decision = APPROVED",
            exception = "AppException: PLAGIARISM_SCORE_MISMATCH (\"Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF\")"
    )
    void UTC441_reviewFinalReport_plagiarismScoreMismatch_throwAppException() throws Exception {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        willThrow(new AppException(ErrorCode.PLAGIARISM_SCORE_MISMATCH))
                .given(plagiarismReportExtractorService)
                .verifyAndValidateStrict(validPdfFile, 15.0, "2151060001");

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                15.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "Đạt"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_SCORE_MISMATCH);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC442",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đã nộp phiếu tiến độ; file PDF có mã sinh viên khác với đề tài",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 12.0; plagiarismFile = turnitin.pdf (chứa MSV khác); decision = APPROVED",
            exception = "AppException: PLAGIARISM_REPORT_STUDENT_ID_MISMATCH (\"Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt\")"
    )
    void UTC442_reviewFinalReport_studentIdMismatch_throwAppException() throws Exception {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        willThrow(new AppException(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH))
                .given(plagiarismReportExtractorService)
                .verifyAndValidateStrict(validPdfFile, 12.0, "2151060001");

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                12.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "Đạt"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC443",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đã nộp phiếu tiến độ; extractor ném IOException khi đọc file PDF hỏng",
            input = "finalReportPublicId = <uuid>; plagiarismRate = 10.0; plagiarismFile = corrupt.pdf; decision = APPROVED",
            exception = "AppException: REPORT_FILE_INVALID_FORMAT (\"Định dạng file không hợp lệ\")"
    )
    void UTC443_reviewFinalReport_extractorIoException_throwAppException() throws Exception {
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);
        willThrow(new IOException("PDF corrupted"))
                .given(plagiarismReportExtractorService)
                .verifyAndValidateStrict(validPdfFile, 10.0, "2151060001");

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                10.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "Đạt"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REPORT_FILE_INVALID_FORMAT);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisFinalReportRepository, never()).save(any());
    }

    @Test
    @UnitTestCase(
            id = "UTC444",
            method = "reviewFinalReport",
            type = Type.ABNORMAL,
            precondition = "GVHD chính đăng nhập; báo cáo PENDING; đề tài không có mã sinh viên hợp lệ",
            input = "finalReportPublicId = <uuid>; topic.student.studentCode = null; decision = APPROVED",
            exception = "AppException: EXPECTED_STUDENT_ID_REQUIRED (\"Mã sinh viên cần đối chiếu không được để trống\")"
    )
    void UTC444_reviewFinalReport_studentCodeMissing_throwAppException() {
        student.setStudentCode(null);
        given(authenticationService.getAccountInfo()).willReturn(mainTeacherAccount);
        given(teacherService.findTeacherByEmail(mainTeacherAccount.getEmail())).willReturn(Optional.of(mainTeacher));
        given(thesisFinalReportRepository.findByPublicId(pendingFinalReport.getPublicId()))
                .willReturn(Optional.of(pendingFinalReport));
        given(thesisProgressReportRepository.existsByThesisTopicId(stage3Topic.getId())).willReturn(true);

        assertThatThrownBy(() -> thesisReportService.reviewFinalReport(
                pendingFinalReport.getPublicId(),
                10.0,
                validPdfFile,
                FinalReportStatus.APPROVED,
                "Đạt"
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EXPECTED_STUDENT_ID_REQUIRED);
        verify(cloudinaryFunction, never()).uploadFile(any());
        verify(thesisFinalReportRepository, never()).save(any());
    }
}


package com.example.tlu_gpms_system.features.notification.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget;
import com.example.tlu_gpms_system.features.notification.entity.DeadlineReminderLog;
import com.example.tlu_gpms_system.features.notification.enums.DeadlineReminderType;
import com.example.tlu_gpms_system.features.notification.repository.DeadlineReminderLogRepository;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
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
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DeadlineReminderServiceImplTest {

    static final Long SEMESTER_ID = 1L;
    static final Long OUTLINE_DEADLINE_ID = 11L;
    static final Long REPORT_DEADLINE_ID = 12L;

    @Mock DeadlineReminderLogRepository deadlineReminderLogRepository;
    @Mock DeadlineCheckService deadlineCheckService;
    @Mock SemesterService semesterService;
    @Mock NotificationService notificationService;
    @Mock NotificationMailSender notificationMailSender;

    @InjectMocks DeadlineReminderServiceImpl service;

    @BeforeEach
    void setUp() {
        Semester semester = new Semester();
        semester.setId(SEMESTER_ID);
        lenient().when(semesterService.findOngoingSemesterEntities()).thenReturn(List.of(semester));
        lenient().when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID)).thenReturn(Optional.empty());
        lenient().when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID)).thenReturn(Optional.empty());
        lenient().when(deadlineReminderLogRepository.findRemindedAccountIds(anyLong(), any()))
                .thenReturn(new HashSet<>());
        lenient().when(deadlineReminderLogRepository.findRemindedAccountIdsForEndDate(anyLong(), any(), any()))
                .thenReturn(new HashSet<>());
    }

    // ---------------------------------------------------------------- helpers

    private static Account account(Long id, String firstName, String lastName) {
        return Account.builder().id(id).firstName(firstName).lastName(lastName).build();
    }

    private static SemesterDeadline deadline(Long id, LocalDateTime endDate, DeadlineStatus status) {
        return SemesterDeadline.builder().id(id)
                .startDate(LocalDateTime.now().minusDays(10))
                .endDate(endDate).status(status).build();
    }

    private static DeadlineReminderTarget studentTarget(Account student, String code, String topic) {
        return new DeadlineReminderTarget(student, code, student.getFirstName(), student.getLastName(), topic);
    }

    private static DeadlineReminderTarget lecturerTarget(Account lecturer, String code, String first, String last, String topic) {
        return new DeadlineReminderTarget(lecturer, code, first, last, topic);
    }

    @SuppressWarnings("unchecked")
    private List<DeadlineReminderLog> capturedLogs() {
        ArgumentCaptor<List<DeadlineReminderLog>> captor = ArgumentCaptor.forClass(List.class);
        verify(deadlineReminderLogRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    // ---------------------------------------------------------------- tests

    @Test
    @UnitTestCase(id = "UTC001", method = "sendDeadlineReminders", type = Type.NORMAL,
            precondition = "Outline submission deadline (IN_PROGRESS) ends in 47 hours; student Lê Trung Đức (2151060001) has not submitted the outline and has not been reminded yet",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Lê Trung Đức receives 1 email \"Nhắc hạn nộp đề cương\" and 1 notification; 1 reminder log OUTLINE_SUBMISSION is saved")
    void UTC001_sendDeadlineReminders_studentMissingOutlineWithin48h_sendReminderOnce() {
        Account duc = account(100L, "Lê Trung", "Đức");
        SemesterDeadline outline = deadline(OUTLINE_DEADLINE_ID, LocalDateTime.now().plusHours(47), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID)).thenReturn(Optional.of(outline));
        when(deadlineReminderLogRepository.findStudentsMissingOutline(SEMESTER_ID))
                .thenReturn(List.of(studentTarget(duc, "2151060001", "Hệ thống quản lý đồ án")));

        service.sendDeadlineReminders();

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(notificationMailSender).sendToStudent(eq(duc), eq("Nhắc hạn nộp đề cương"), body.capture());
        assertThat(body.getValue()).contains("Hệ thống quản lý đồ án").contains("đình chỉ");
        verify(notificationService).pushNotification(anyString(), eq(duc));
        List<DeadlineReminderLog> logs = capturedLogs();
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getReminderType()).isEqualTo(DeadlineReminderType.OUTLINE_SUBMISSION);
        assertThat(logs.get(0).getAccount()).isSameAs(duc);
        assertThat(logs.get(0).getDeadlineEndDate()).isEqualTo(outline.getEndDate());
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "sendDeadlineReminders", type = Type.NORMAL,
            precondition = "Outline submission deadline ends in 40 hours; student Lê Trung Đức has not submitted but was already reminded for this deadline",
            input = "Scheduler runs sendDeadlineReminders() again",
            returns = "No email or notification is sent again and no new reminder log is saved")
    void UTC002_sendDeadlineReminders_studentAlreadyReminded_skip() {
        Account duc = account(100L, "Lê Trung", "Đức");
        SemesterDeadline outline = deadline(OUTLINE_DEADLINE_ID, LocalDateTime.now().plusHours(40), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID)).thenReturn(Optional.of(outline));
        when(deadlineReminderLogRepository.findRemindedAccountIds(OUTLINE_DEADLINE_ID, DeadlineReminderType.OUTLINE_SUBMISSION))
                .thenReturn(new HashSet<>(Set.of(100L)));
        when(deadlineReminderLogRepository.findStudentsMissingOutline(SEMESTER_ID))
                .thenReturn(List.of(studentTarget(duc, "2151060001", "Hệ thống quản lý đồ án")));

        service.sendDeadlineReminders();

        verify(notificationMailSender, never()).sendToStudent(any(), anyString(), anyString());
        verify(notificationService, never()).pushNotification(anyString(), any());
        verify(deadlineReminderLogRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "sendDeadlineReminders", type = Type.BOUNDARY,
            precondition = "Final report submission deadline (IN_PROGRESS) ends in 49 hours; student Lê Trung Đức has not submitted the final report",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Not yet inside the 48-hour window: no student is queried, no email is sent")
    void UTC003_sendDeadlineReminders_reportDeadlineMoreThan48h_noReminder() {
        SemesterDeadline report = deadline(REPORT_DEADLINE_ID, LocalDateTime.now().plusHours(49), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID)).thenReturn(Optional.of(report));

        service.sendDeadlineReminders();

        verify(deadlineReminderLogRepository, never()).findStudentsMissingFinalReport(anyLong());
        verify(deadlineReminderLogRepository, never()).findPendingFinalReportsBySupervisor(anyLong());
        verify(notificationMailSender, never()).sendToStudent(any(), anyString(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "sendDeadlineReminders", type = Type.NORMAL,
            precondition = "Final report submission deadline ends in 30 hours; student Lê Trung Đức is in REQUEST_CHANGES (must resubmit)",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Lê Trung Đức receives the email \"Nhắc hạn nộp báo cáo final\"; GVHD is not reminded because the deadline is still more than 24 hours away")
    void UTC004_sendDeadlineReminders_studentRequestChangesReport_sendReminder() {
        Account duc = account(100L, "Lê Trung", "Đức");
        SemesterDeadline report = deadline(REPORT_DEADLINE_ID, LocalDateTime.now().plusHours(30), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID)).thenReturn(Optional.of(report));
        when(deadlineReminderLogRepository.findStudentsMissingFinalReport(SEMESTER_ID))
                .thenReturn(List.of(studentTarget(duc, "2151060001", "Hệ thống quản lý đồ án")));

        service.sendDeadlineReminders();

        verify(notificationMailSender).sendToStudent(eq(duc), eq("Nhắc hạn nộp báo cáo final"), anyString());
        verify(deadlineReminderLogRepository, never()).findPendingFinalReportsBySupervisor(anyLong());
        verify(notificationMailSender, never()).sendToTeacher(any(), anyString(), anyString());
        assertThat(capturedLogs().get(0).getReminderType()).isEqualTo(DeadlineReminderType.FINAL_REPORT_SUBMISSION);
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "sendDeadlineReminders", type = Type.ABNORMAL,
            precondition = "Outline deadline is EXTENDED (grading extension for lecturers), endDate in 40 hours; student Lê Trung Đức has not submitted",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Students can no longer submit during an extension, so no student reminder is sent")
    void UTC005_sendDeadlineReminders_deadlineExtended_noStudentReminder() {
        SemesterDeadline outline = deadline(OUTLINE_DEADLINE_ID, LocalDateTime.now().plusHours(40), DeadlineStatus.EXTENDED);
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID)).thenReturn(Optional.of(outline));

        service.sendDeadlineReminders();

        verify(deadlineReminderLogRepository, never()).findStudentsMissingOutline(anyLong());
        verify(notificationMailSender, never()).sendToStudent(any(), anyString(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC006", method = "sendDeadlineReminders", type = Type.ABNORMAL,
            precondition = "Outline and final report deadlines exist but have no endDate",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "No reminder is sent to students or lecturers")
    void UTC006_sendDeadlineReminders_noEndDate_noReminder() {
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID))
                .thenReturn(Optional.of(deadline(OUTLINE_DEADLINE_ID, null, DeadlineStatus.IN_PROGRESS)));
        when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID))
                .thenReturn(Optional.of(deadline(REPORT_DEADLINE_ID, null, DeadlineStatus.IN_PROGRESS)));

        service.sendDeadlineReminders();

        verify(notificationMailSender, never()).sendToStudent(any(), anyString(), anyString());
        verify(notificationMailSender, never()).sendToTeacher(any(), anyString(), anyString());
        verify(deadlineReminderLogRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "sendDeadlineReminders", type = Type.ABNORMAL,
            precondition = "Outline submission deadline already ended 1 hour ago (IN_PROGRESS)",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Deadline is over: no reminder is sent")
    void UTC007_sendDeadlineReminders_deadlinePassed_noReminder() {
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID))
                .thenReturn(Optional.of(deadline(OUTLINE_DEADLINE_ID, LocalDateTime.now().minusHours(1), DeadlineStatus.IN_PROGRESS)));

        service.sendDeadlineReminders();

        verify(deadlineReminderLogRepository, never()).findStudentsMissingOutline(anyLong());
        verify(deadlineReminderLogRepository, never()).findPendingOutlinesByCommentingLecturer(anyLong());
        verify(notificationMailSender, never()).sendToStudent(any(), anyString(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "sendDeadlineReminders", type = Type.NORMAL,
            precondition = "Outline deadline ends in 20 hours; commenting lecturer Nguyễn Văn Nam has 2 pending outlines (2151060001 Lê Trung Đức, 2151060002 Trần Thị Mai)",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Nguyễn Văn Nam receives exactly 1 email \"Nhắc hạn nhận xét đề cương\" listing both students; 1 reminder log OUTLINE_REVIEW with the current endDate is saved")
    void UTC008_sendDeadlineReminders_commentingLecturerPendingOutlines_sendOneGroupedEmail() {
        Account nam = account(200L, "Nguyễn Văn", "Nam");
        SemesterDeadline outline = deadline(OUTLINE_DEADLINE_ID, LocalDateTime.now().plusHours(20), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID)).thenReturn(Optional.of(outline));
        when(deadlineReminderLogRepository.findStudentsMissingOutline(SEMESTER_ID)).thenReturn(List.of());
        when(deadlineReminderLogRepository.findPendingOutlinesByCommentingLecturer(SEMESTER_ID)).thenReturn(List.of(
                lecturerTarget(nam, "2151060001", "Lê Trung", "Đức", "Hệ thống quản lý đồ án"),
                lecturerTarget(nam, "2151060002", "Trần Thị", "Mai", "Ứng dụng đặt lịch khám")));

        service.sendDeadlineReminders();

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(notificationMailSender, times(1)).sendToTeacher(eq(nam), eq("Nhắc hạn nhận xét đề cương"), body.capture());
        assertThat(body.getValue())
                .contains("2151060001 - Lê Trung Đức")
                .contains("2151060002 - Trần Thị Mai")
                .contains("còn 2 đề cương");
        verify(notificationService, times(1)).pushNotification(anyString(), eq(nam));
        List<DeadlineReminderLog> logs = capturedLogs();
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getReminderType()).isEqualTo(DeadlineReminderType.OUTLINE_REVIEW);
        assertThat(logs.get(0).getDeadlineEndDate()).isEqualTo(outline.getEndDate());
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "sendDeadlineReminders", type = Type.NORMAL,
            precondition = "Final report deadline is EXTENDED with a new endDate in 10 hours; GVHD chính Nguyễn Văn Nam was reminded for the old endDate only and still has 1 pending report",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Nam is reminded once more (\"Nhắc hạn thẩm định báo cáo final\") for the new endDate; students are not reminded during the extension")
    void UTC009_sendDeadlineReminders_extendedNewEndDate_remindSupervisorAgain() {
        Account nam = account(200L, "Nguyễn Văn", "Nam");
        SemesterDeadline report = deadline(REPORT_DEADLINE_ID, LocalDateTime.now().plusHours(10), DeadlineStatus.EXTENDED);
        when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID)).thenReturn(Optional.of(report));
        // Log cũ thuộc endDate cũ, truy vấn theo endDate mới trả rỗng
        when(deadlineReminderLogRepository.findRemindedAccountIdsForEndDate(
                REPORT_DEADLINE_ID, DeadlineReminderType.FINAL_REPORT_REVIEW, report.getEndDate()))
                .thenReturn(new HashSet<>());
        when(deadlineReminderLogRepository.findPendingFinalReportsBySupervisor(SEMESTER_ID)).thenReturn(List.of(
                lecturerTarget(nam, "2151060001", "Lê Trung", "Đức", "Hệ thống quản lý đồ án")));

        service.sendDeadlineReminders();

        verify(notificationMailSender).sendToTeacher(eq(nam), eq("Nhắc hạn thẩm định báo cáo final"), anyString());
        verify(notificationMailSender, never()).sendToStudent(any(), anyString(), anyString());
        assertThat(capturedLogs().get(0).getReminderType()).isEqualTo(DeadlineReminderType.FINAL_REPORT_REVIEW);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "sendDeadlineReminders", type = Type.NORMAL,
            precondition = "Final report deadline ends in 10 hours; GVHD chính Nguyễn Văn Nam was already reminded for this same endDate",
            input = "Scheduler runs sendDeadlineReminders() again",
            returns = "Nam is not reminded again")
    void UTC010_sendDeadlineReminders_supervisorAlreadyRemindedSameEndDate_skip() {
        Account nam = account(200L, "Nguyễn Văn", "Nam");
        SemesterDeadline report = deadline(REPORT_DEADLINE_ID, LocalDateTime.now().plusHours(10), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID)).thenReturn(Optional.of(report));
        when(deadlineReminderLogRepository.findRemindedAccountIdsForEndDate(
                REPORT_DEADLINE_ID, DeadlineReminderType.FINAL_REPORT_REVIEW, report.getEndDate()))
                .thenReturn(new HashSet<>(Set.of(200L)));
        when(deadlineReminderLogRepository.findStudentsMissingFinalReport(SEMESTER_ID)).thenReturn(List.of());
        when(deadlineReminderLogRepository.findPendingFinalReportsBySupervisor(SEMESTER_ID)).thenReturn(List.of(
                lecturerTarget(nam, "2151060001", "Lê Trung", "Đức", "Hệ thống quản lý đồ án")));

        service.sendDeadlineReminders();

        verify(notificationMailSender, never()).sendToTeacher(any(), anyString(), anyString());
        verify(deadlineReminderLogRepository, never()).saveAll(anyList());
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "sendDeadlineReminders", type = Type.BOUNDARY,
            precondition = "Outline deadline ends in 25 hours (outside 24h lecturer window, inside 48h student window); commenting lecturer Nguyễn Văn Nam has 1 pending outline",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Students are checked but the lecturer is not reminded yet")
    void UTC011_sendDeadlineReminders_outlineDeadline25h_noLecturerReminder() {
        SemesterDeadline outline = deadline(OUTLINE_DEADLINE_ID, LocalDateTime.now().plusHours(25), DeadlineStatus.IN_PROGRESS);
        when(deadlineCheckService.getSvNopDeCuongDeadline(SEMESTER_ID)).thenReturn(Optional.of(outline));
        when(deadlineReminderLogRepository.findStudentsMissingOutline(SEMESTER_ID)).thenReturn(List.of());

        service.sendDeadlineReminders();

        verify(deadlineReminderLogRepository).findStudentsMissingOutline(SEMESTER_ID);
        verify(deadlineReminderLogRepository, never()).findPendingOutlinesByCommentingLecturer(anyLong());
        verify(notificationMailSender, never()).sendToTeacher(any(), anyString(), anyString());
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "sendDeadlineReminders", type = Type.ABNORMAL,
            precondition = "Final report deadline is COMPLETED although endDate is still 10 hours away",
            input = "Scheduler runs sendDeadlineReminders()",
            returns = "Deadline is closed: neither students nor GVHD are reminded")
    void UTC012_sendDeadlineReminders_deadlineCompleted_noReminder() {
        when(deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(SEMESTER_ID))
                .thenReturn(Optional.of(deadline(REPORT_DEADLINE_ID, LocalDateTime.now().plusHours(10), DeadlineStatus.COMPLETED)));

        service.sendDeadlineReminders();

        verify(deadlineReminderLogRepository, never()).findStudentsMissingFinalReport(anyLong());
        verify(deadlineReminderLogRepository, never()).findPendingFinalReportsBySupervisor(anyLong());
    }
}

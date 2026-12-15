package com.example.tlu_gpms_system.features.notification.service.impl;

import com.example.tlu_gpms_system.common.utils.mail.NotificationMailSender;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.dto.response.DeadlineReminderTarget;
import com.example.tlu_gpms_system.features.notification.entity.DeadlineReminderLog;
import com.example.tlu_gpms_system.features.notification.enums.DeadlineReminderType;
import com.example.tlu_gpms_system.features.notification.repository.DeadlineReminderLogRepository;
import com.example.tlu_gpms_system.features.notification.service.DeadlineReminderService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class DeadlineReminderServiceImpl implements DeadlineReminderService {

    // Nhắc sinh viên khi còn <= 48 giờ, nhắc giảng viên khi còn <= 24 giờ tới giờ kết thúc mốc
    static final long STUDENT_REMIND_BEFORE_HOURS = 48;
    static final long LECTURER_REMIND_BEFORE_HOURS = 24;

    static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");

    DeadlineReminderLogRepository deadlineReminderLogRepository;
    DeadlineCheckService deadlineCheckService;
    SemesterService semesterService;
    NotificationService notificationService;
    NotificationMailSender notificationMailSender;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendDeadlineReminders() {
        LocalDateTime now = LocalDateTime.now();
        for (Semester semester : semesterService.findOngoingSemesterEntities()) {
            Long semesterId = semester.getId();

            // Đề cương: sinh viên nộp và giáo viên nhận xét duyệt dùng chung mốc SV_NOP_DE_CUONG
            Optional<SemesterDeadline> outlineDeadline = deadlineCheckService.getSvNopDeCuongDeadline(semesterId);
            outlineDeadline.ifPresent(deadline -> {
                remindStudents(deadline, now, DeadlineReminderType.OUTLINE_SUBMISSION,
                        () -> deadlineReminderLogRepository.findStudentsMissingOutline(semesterId));
                remindLecturers(deadline, now, DeadlineReminderType.OUTLINE_REVIEW,
                        () -> deadlineReminderLogRepository.findPendingOutlinesByCommentingLecturer(semesterId));
            });

            // Báo cáo final: sinh viên nộp và GVHD chính thẩm định dùng chung mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI
            Optional<SemesterDeadline> reportDeadline = deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(semesterId);
            reportDeadline.ifPresent(deadline -> {
                remindStudents(deadline, now, DeadlineReminderType.FINAL_REPORT_SUBMISSION,
                        () -> deadlineReminderLogRepository.findStudentsMissingFinalReport(semesterId));
                remindLecturers(deadline, now, DeadlineReminderType.FINAL_REPORT_REVIEW,
                        () -> deadlineReminderLogRepository.findPendingFinalReportsBySupervisor(semesterId));
            });
        }
    }

    // =========================================================================
    // ĐIỀU KIỆN NHẮC
    // =========================================================================

    // Sinh viên chỉ còn nộp được khi mốc chưa gia hạn / chưa kết thúc (EXTENDED là thời gian chấm của giảng viên)
    static boolean isStudentReminderDue(SemesterDeadline deadline, LocalDateTime now) {
        if (deadline.getStatus() == DeadlineStatus.EXTENDED || deadline.getStatus() == DeadlineStatus.COMPLETED) {
            return false;
        }
        return isWithinHoursBeforeEnd(deadline.getEndDate(), now, STUDENT_REMIND_BEFORE_HOURS);
    }

    // Giảng viên vẫn thao tác được khi mốc đang gia hạn, chỉ dừng khi mốc kết thúc
    static boolean isLecturerReminderDue(SemesterDeadline deadline, LocalDateTime now) {
        if (deadline.getStatus() == DeadlineStatus.COMPLETED) {
            return false;
        }
        return isWithinHoursBeforeEnd(deadline.getEndDate(), now, LECTURER_REMIND_BEFORE_HOURS);
    }

    // Còn chưa tới giờ kết thúc và khoảng cách tới giờ kết thúc <= số giờ nhắc; mốc không có giờ kết thúc thì không nhắc
    static boolean isWithinHoursBeforeEnd(LocalDateTime endDate, LocalDateTime now, long hours) {
        return endDate != null && now.isBefore(endDate) && !endDate.isAfter(now.plusHours(hours));
    }

    // =========================================================================
    // NHẮC SINH VIÊN: mỗi sinh viên 1 lần cho mỗi mốc
    // =========================================================================

    private void remindStudents(SemesterDeadline deadline, LocalDateTime now, DeadlineReminderType type,
                                Supplier<List<DeadlineReminderTarget>> targetLoader) {
        if (!isStudentReminderDue(deadline, now)) {
            return;
        }
        Set<Long> remindedIds = deadlineReminderLogRepository.findRemindedAccountIds(deadline.getId(), type);
        List<DeadlineReminderLog> logs = new ArrayList<>();
        for (DeadlineReminderTarget target : targetLoader.get()) {
            Account student = target.getRecipient();
            if (student == null || remindedIds.contains(student.getId())) {
                continue;
            }
            String title = studentTitle(type);
            String body = studentBody(type, target, deadline.getEndDate());
            notificationService.pushNotification(title + ": " + studentNotificationText(type, deadline.getEndDate()), student);
            notificationMailSender.sendToStudent(student, title, body);
            remindedIds.add(student.getId());
            logs.add(buildLog(deadline, student, type, now));
        }
        saveLogs(logs, type);
    }

    // =========================================================================
    // NHẮC GIẢNG VIÊN: mỗi giảng viên 1 lần cho mỗi giờ kết thúc của mốc, gộp danh sách sinh viên trong 1 email
    // =========================================================================

    private void remindLecturers(SemesterDeadline deadline, LocalDateTime now, DeadlineReminderType type,
                                 Supplier<List<DeadlineReminderTarget>> targetLoader) {
        if (!isLecturerReminderDue(deadline, now)) {
            return;
        }
        Set<Long> remindedIds = deadlineReminderLogRepository
                .findRemindedAccountIdsForEndDate(deadline.getId(), type, deadline.getEndDate());

        // Gộp theo giảng viên, giữ thứ tự mã sinh viên từ truy vấn
        Map<Long, List<DeadlineReminderTarget>> byLecturer = new LinkedHashMap<>();
        Map<Long, Account> lecturers = new LinkedHashMap<>();
        for (DeadlineReminderTarget target : targetLoader.get()) {
            Account lecturer = target.getRecipient();
            if (lecturer == null || remindedIds.contains(lecturer.getId())) {
                continue;
            }
            lecturers.putIfAbsent(lecturer.getId(), lecturer);
            byLecturer.computeIfAbsent(lecturer.getId(), id -> new ArrayList<>()).add(target);
        }

        List<DeadlineReminderLog> logs = new ArrayList<>();
        byLecturer.forEach((lecturerId, targets) -> {
            Account lecturer = lecturers.get(lecturerId);
            String title = lecturerTitle(type);
            String body = lecturerBody(type, targets, deadline.getEndDate());
            notificationService.pushNotification(
                    title + ": " + lecturerNotificationText(type, targets.size(), deadline.getEndDate()), lecturer);
            notificationMailSender.sendToTeacher(lecturer, title, body);
            logs.add(buildLog(deadline, lecturer, type, now));
        });
        saveLogs(logs, type);
    }

    // =========================================================================
    // NỘI DUNG
    // =========================================================================

    static String studentTitle(DeadlineReminderType type) {
        return type == DeadlineReminderType.OUTLINE_SUBMISSION
                ? "Nhắc hạn nộp đề cương"
                : "Nhắc hạn nộp báo cáo final";
    }

    static String lecturerTitle(DeadlineReminderType type) {
        return type == DeadlineReminderType.OUTLINE_REVIEW
                ? "Nhắc hạn nhận xét đề cương"
                : "Nhắc hạn thẩm định báo cáo final";
    }

    private static String documentName(DeadlineReminderType type) {
        return (type == DeadlineReminderType.OUTLINE_SUBMISSION || type == DeadlineReminderType.OUTLINE_REVIEW)
                ? "đề cương"
                : "báo cáo final";
    }

    static String studentNotificationText(DeadlineReminderType type, LocalDateTime endDate) {
        return "Hạn nộp " + documentName(type) + " kết thúc lúc " + endDate.format(DATE_TIME_FORMAT)
                + ". Bạn chưa nộp (hoặc chưa nộp lại bản chỉnh sửa), vui lòng nộp trước hạn.";
    }

    static String studentBody(DeadlineReminderType type, DeadlineReminderTarget target, LocalDateTime endDate) {
        String doc = documentName(type);
        StringBuilder body = new StringBuilder();
        if (target.getTopicName() != null && !target.getTopicName().isBlank()) {
            body.append("Đề tài: ").append(target.getTopicName()).append("\n\n");
        }
        body.append("Hạn nộp ").append(doc).append(" sẽ kết thúc lúc ").append(endDate.format(DATE_TIME_FORMAT))
                .append(".\n")
                .append("Hệ thống ghi nhận bạn chưa nộp ").append(doc)
                .append(" hoặc chưa nộp lại bản chỉnh sửa theo yêu cầu của giảng viên.\n")
                .append("Vui lòng hoàn thành trước hạn. Quá hạn mà chưa nộp, đồ án sẽ bị đình chỉ.");
        return body.toString();
    }

    static String lecturerNotificationText(DeadlineReminderType type, int count, LocalDateTime endDate) {
        String action = type == DeadlineReminderType.OUTLINE_REVIEW ? "chờ nhận xét" : "chờ thẩm định";
        return "Còn " + count + " " + documentName(type) + " " + action
                + ", hạn kết thúc lúc " + endDate.format(DATE_TIME_FORMAT) + ".";
    }

    static String lecturerBody(DeadlineReminderType type, List<DeadlineReminderTarget> targets, LocalDateTime endDate) {
        String doc = documentName(type);
        String action = type == DeadlineReminderType.OUTLINE_REVIEW ? "nhận xét" : "thẩm định";
        StringBuilder body = new StringBuilder();
        body.append("Hạn ").append(action).append(" ").append(doc).append(" sẽ kết thúc lúc ")
                .append(endDate.format(DATE_TIME_FORMAT)).append(".\n")
                .append("Thầy/Cô còn ").append(targets.size()).append(" ").append(doc)
                .append(" sinh viên đã nộp nhưng chưa được ").append(action).append(":\n");
        for (DeadlineReminderTarget target : targets) {
            body.append("- ").append(nullToEmpty(target.getStudentCode())).append(" - ")
                    .append(fullName(target));
            if (target.getTopicName() != null && !target.getTopicName().isBlank()) {
                body.append(" - Đề tài: ").append(target.getTopicName());
            }
            body.append("\n");
        }
        body.append("Kính mong Thầy/Cô hoàn thành trước hạn.");
        return body.toString();
    }

    private static String fullName(DeadlineReminderTarget target) {
        return (nullToEmpty(target.getStudentFirstName()) + " " + nullToEmpty(target.getStudentLastName())).trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    // =========================================================================
    // LỊCH SỬ NHẮC
    // =========================================================================

    private static DeadlineReminderLog buildLog(SemesterDeadline deadline, Account account,
                                                DeadlineReminderType type, LocalDateTime now) {
        return DeadlineReminderLog.builder()
                .semesterDeadline(deadline)
                .account(account)
                .reminderType(type)
                .deadlineEndDate(deadline.getEndDate())
                .sentAt(now)
                .build();
    }

    private void saveLogs(List<DeadlineReminderLog> logs, DeadlineReminderType type) {
        if (logs.isEmpty()) {
            return;
        }
        deadlineReminderLogRepository.saveAll(logs);
        log.info("Đã gửi nhắc hạn {} cho {} người nhận", type, logs.size());
    }
}

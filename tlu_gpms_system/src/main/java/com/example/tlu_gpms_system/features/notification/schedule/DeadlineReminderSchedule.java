package com.example.tlu_gpms_system.features.notification.schedule;

import com.example.tlu_gpms_system.features.notification.service.DeadlineReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeadlineReminderSchedule {

    private final DeadlineReminderService deadlineReminderService;

    /**
     * Nhắc hạn đề cương và báo cáo final (mỗi 15 phút):
     *   - Sinh viên chưa nộp / chưa nộp lại: nhắc 1 lần khi còn <= 48 giờ tới giờ kết thúc mốc nộp;
     *   - Giáo viên nhận xét (đề cương), GVHD chính (báo cáo final) chưa thao tác: nhắc 1 lần khi còn <= 24 giờ,
     *     nhắc lại 1 lần nếu giờ kết thúc mốc bị dời.
     * Mỗi lần nhắc được ghi vào deadline_reminder_log để không gửi trùng.
     */
    //@Scheduled(cron = "0 */15 * * * ?")
    @Scheduled(cron = "0 */2 * * * ?") // Đổi thành: 2 phút/lần
    public void scheduleDeadlineReminders() {
        try {
            deadlineReminderService.sendDeadlineReminders();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task nhắc hạn đề cương / báo cáo final: {}", e.getMessage(), e);
        }
    }
}

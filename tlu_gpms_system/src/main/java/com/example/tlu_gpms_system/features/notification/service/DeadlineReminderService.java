package com.example.tlu_gpms_system.features.notification.service;

public interface DeadlineReminderService {

    /**
     * Quét các học kỳ đang diễn ra và gửi nhắc hạn (email + thông báo trên hệ thống):
     *   - Sinh viên chưa nộp / chưa nộp lại đề cương, báo cáo final: nhắc 1 lần khi còn <= 48 giờ tới giờ kết thúc mốc nộp;
     *   - Giáo viên nhận xét chưa duyệt đề cương, GVHD chính chưa thẩm định báo cáo final:
     *     nhắc 1 lần khi còn <= 24 giờ tới giờ kết thúc; mốc bị dời giờ kết thúc (gia hạn) thì nhắc thêm 1 lần theo giờ mới.
     * Được gọi bởi scheduler, không qua phân quyền người dùng.
     */
    void sendDeadlineReminders();
}

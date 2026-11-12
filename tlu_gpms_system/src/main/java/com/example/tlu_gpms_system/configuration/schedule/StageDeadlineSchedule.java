package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.outline.service.ThesisOutlineService;
import com.example.tlu_gpms_system.features.outline.service.TopicTitleService;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;
import com.example.tlu_gpms_system.features.report.service.ThesisReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StageDeadlineSchedule {

    private final TopicTitleService topicTitleService;
    private final ThesisOutlineService thesisOutlineService;
    private final TeacherAdvisorRegistrationService teacherAdvisorRegistrationService;
    private final ThesisReportService thesisReportService;

    /**
     * Tự động quét và từ chối các đơn đăng ký GVHD đang PENDING khi hết hạn DANG_KY_GVHD
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleAdvisorRegistrationDeadlineScan() {
        try {
            teacherAdvisorRegistrationService.processExpiredAdvisorRegistrationDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn đăng ký GVHD: {}", e.getMessage(), e);
        }
    }

    /**
     * Tự động quét và xử lý các đề tài khi hết hạn nộp chốt tên đề tài chính thức (mốc CHOT_TEN_DE_TAI)
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleTopicConfirmationDeadlineScan() {
        try {
            topicTitleService.processExpiredTopicConfirmationDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn chốt tên đề tài: {}", e.getMessage(), e);
        }
    }

    /**
     * Tự động quét và xử lý các đề tài khi hết hạn nộp đề cương (SV_CHINH_SUA_NOP_LAI_DE_CUONG)
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleOutlineSubmissionDeadlineScan() {
        try {
            thesisOutlineService.processExpiredOutlineSubmissionDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn nộp đề cương: {}", e.getMessage(), e);
        }
    }

    /**
     * Tự động quét và xử lý các đề tài khi hết hạn nộp báo cáo Final (NOP_BAO_CAO_VA_PHIEU_THEO_DOI)
     * Chạy định kỳ mỗi 5 phút
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduleReportSubmissionDeadlineScan() {
        try {
            thesisReportService.processExpiredReportSubmissionDeadlines();
        } catch (Exception e) {
            log.error("Lỗi khi chạy scheduled task quét hạn nộp báo cáo Final: {}", e.getMessage(), e);
        }
    }
}


package com.example.tlu_gpms_system.configuration.schedule;

import com.example.tlu_gpms_system.features.outline.service.TopicTitleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StageDeadlineSchedule {

    private final TopicTitleService topicTitleService;

    /**
     * Tự động quét và xử lý các đề tài khi hết hạn nộp chốt tên đề tài chính thức (TOPIC_CONFIRMATION)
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
}


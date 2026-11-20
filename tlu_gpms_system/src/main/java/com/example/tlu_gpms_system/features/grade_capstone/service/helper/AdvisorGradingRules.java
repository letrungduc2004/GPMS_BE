package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;

import java.time.LocalDateTime;

/**
 * Quy tắc được chấm / được sửa phiếu hướng dẫn.
 * Lý do chỉ xem xét theo thứ tự ưu tiên: phiếu đã nộp -> trạng thái đề tài -> hạn chấm -> rubric của học kỳ.
 */
public final class AdvisorGradingRules {

    private AdvisorGradingRules() {
    }

    /**
     * Đề tài đủ điều kiện chấm hướng dẫn: đang thực hiện và báo cáo đã được GVHD duyệt (STAGE_4_REPORT_APPROVED).
     */
    public static boolean isTopicEligible(ThesisTopic topic) {
        return topicReason(topic) == null;
    }

    /**
     * Lý do theo trạng thái đề tài; null nếu đề tài đủ điều kiện.
     */
    public static GradingReadonlyReason topicReason(ThesisTopic topic) {
        TopicStatus status = topic.getStatus();
        if (status == TopicStatus.DISQUALIFIED) {
            return GradingReadonlyReason.TOPIC_DISQUALIFIED;
        }
        if (status == TopicStatus.CANCELLED) {
            return GradingReadonlyReason.TOPIC_CANCELLED;
        }
        if (status != TopicStatus.IN_PROGRESS || topic.getCurrentStage() != ThesisStage.STAGE_4_REPORT_APPROVED) {
            return GradingReadonlyReason.TOPIC_NOT_READY;
        }
        return null;
    }

    /**
     * Lý do theo hạn chấm (mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI); null nếu đang trong hạn.
     * Biên giống DeadlineCheckService: đúng startDate / endDate vẫn tính là trong hạn.
     */
    public static GradingReadonlyReason deadlineReason(SemesterDeadline deadline, LocalDateTime now) {
        if (!isConfigured(deadline)) {
            return GradingReadonlyReason.DEADLINE_NOT_CONFIGURED;
        }
        if (now.isBefore(deadline.getStartDate())) {
            return GradingReadonlyReason.DEADLINE_NOT_OPEN;
        }
        if (now.isAfter(deadline.getEndDate())) {
            return GradingReadonlyReason.DEADLINE_EXPIRED;
        }
        return null;
    }

    /**
     * Lý do tổng hợp theo thứ tự ưu tiên; null = được chấm / được sửa.
     *
     * @param sheetStatus       trạng thái phiếu, null nếu chưa có phiếu
     * @param templateAvailable đã có rubric để chấm (rubric của phiếu, hoặc rubric hướng dẫn của học kỳ khi chưa có phiếu)
     */
    public static GradingReadonlyReason resolve(EvaluationSheetStatus sheetStatus, ThesisTopic topic,
                                                SemesterDeadline deadline, boolean templateAvailable,
                                                LocalDateTime now) {
        if (sheetStatus == EvaluationSheetStatus.SUBMITTED) {
            return GradingReadonlyReason.SUBMITTED;
        }
        GradingReadonlyReason reason = topicReason(topic);
        if (reason != null) {
            return reason;
        }
        reason = deadlineReason(deadline, now);
        if (reason != null) {
            return reason;
        }
        return templateAvailable ? null : GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED;
    }

    /**
     * Mốc đã được thiết lập đủ ngày bắt đầu và kết thúc.
     */
    public static boolean isConfigured(SemesterDeadline deadline) {
        return deadline != null && deadline.getStartDate() != null && deadline.getEndDate() != null;
    }
}

package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Quy tắc được chấm / được sửa phiếu hướng dẫn.
 * - Chỉ GVHD chính chấm phiếu hướng dẫn; GV đồng hướng dẫn không chấm. Điểm Hướng dẫn = điểm phiếu của GVHD chính.
 * - Được chấm từ khi sinh viên nộp báo cáo final lần đầu (không cần chờ duyệt đạt), kể cả khi đề tài đã đạt phản biện.
 * - Nộp phiếu với điểm < PASS_SCORE thì đề tài bị đình chỉ (trượt), không được phản biện.
 * - Phiếu đã nộp vẫn sửa và nộp lại được cho đến khi khóa, kể cả khi đề tài bị đình chỉ do chính điểm hướng dẫn;
 *   nộp lại đạt PASS_SCORE thì đề tài trở lại đang thực hiện. Đình chỉ vì lý do khác thì phiếu chỉ còn xem.
 * - Sinh viên đã vào phản biện (đã được gán Hội đồng / phân GVPB) hoặc đã đạt phản biện thì GVHD vẫn sửa được phiếu
 *   nhưng điểm hướng dẫn phải đạt PASS_SCORE (không cho trượt khi sinh viên đã được ra Hội đồng).
 * - Khóa sau endDate của mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ (chung cả khoa); học kỳ chưa có mốc thì chưa khóa.
 * Lý do chỉ xem xét theo thứ tự ưu tiên: trạng thái đề tài -> khóa theo mốc hội đồng -> rubric của học kỳ.
 */
public final class AdvisorGradingRules {

    /**
     * Lý do đình chỉ khi điểm hướng dẫn dưới ngưỡng đạt (dùng để nhận biết đề tài bị đình chỉ do điểm hướng dẫn).
     */
    public static final String DISQUALIFY_REASON_ADVISOR_SCORE =
            "Điểm hướng dẫn dưới " + ScoreConstants.PASS_SCORE + ", không đủ điều kiện tham gia phản biện";

    private AdvisorGradingRules() {
    }

    /**
     * Đề tài bị đình chỉ do điểm hướng dẫn dưới ngưỡng đạt (GVHD vẫn được sửa / nộp lại phiếu).
     */
    public static boolean isDisqualifiedByAdvisorScore(ThesisTopic topic) {
        return topic.getStatus() == TopicStatus.DISQUALIFIED
                && DISQUALIFY_REASON_ADVISOR_SCORE.equals(topic.getDisqualificationReason());
    }

    /**
     * GVHD chấm phiếu hướng dẫn của đề tài: chỉ GVHD chính (GV đồng hướng dẫn không chấm).
     */
    public static List<Teacher> advisorsOf(ThesisTopic topic) {
        List<Teacher> result = new ArrayList<>();
        if (topic.getLecturer() != null) {
            result.add(topic.getLecturer());
        }
        return result;
    }

    /**
     * Giảng viên là GVHD chính của đề tài (người duy nhất được chấm phiếu hướng dẫn).
     */
    public static boolean isAdvisor(ThesisTopic topic, Teacher teacher) {
        return teacher != null && advisorsOf(topic).stream().anyMatch(t -> t.getId().equals(teacher.getId()));
    }

    /**
     * Điểm Hướng dẫn = round1(tổng điểm phiếu ADVISOR đã nộp của GVHD chính), HALF_UP.
     * GVHD chính chưa nộp phiếu -> null (chưa có điểm). Phiếu của người không phải GVHD chính bị bỏ qua.
     */
    public static BigDecimal advisorScore(ThesisTopic topic, Collection<EvaluationSheet> advisorSheets) {
        List<Teacher> advisors = advisorsOf(topic);
        if (advisors.isEmpty()) {
            return null;
        }
        Map<Long, EvaluationSheet> byEvaluator = advisorSheets.stream()
                .filter(s -> s.getEvaluator() != null)
                .collect(Collectors.toMap(s -> s.getEvaluator().getId(), Function.identity(), (a, b) -> a));
        BigDecimal sum = BigDecimal.ZERO;
        for (Teacher t : advisors) {
            EvaluationSheet sheet = byEvaluator.get(t.getId());
            if (sheet == null || sheet.getStatus() != EvaluationSheetStatus.SUBMITTED || sheet.getTotalScore() == null) {
                return null;
            }
            sum = sum.add(sheet.getTotalScore());
        }
        return sum.divide(BigDecimal.valueOf(advisors.size()), 1, RoundingMode.HALF_UP);
    }

    /**
     * Đề tài đủ điều kiện chấm hướng dẫn: đang thực hiện, từ STAGE_3_OUTLINE_APPROVED đến STAGE_5_REVIEW_PASSED
     * và sinh viên đã nộp báo cáo final (lần đầu trở đi, báo cáo ở trạng thái nào cũng được).
     *
     * @param finalReportSubmitted sinh viên đã nộp báo cáo final ít nhất một lần
     */
    public static boolean isTopicEligible(ThesisTopic topic, boolean finalReportSubmitted) {
        return topicReason(topic, finalReportSubmitted) == null;
    }

    /**
     * Lý do theo trạng thái đề tài; null nếu đề tài đủ điều kiện.
     * Đề tài bị đình chỉ do điểm hướng dẫn được xét như đang thực hiện (vẫn kiểm tra stage và báo cáo final).
     */
    public static GradingReadonlyReason topicReason(ThesisTopic topic, boolean finalReportSubmitted) {
        TopicStatus status = isDisqualifiedByAdvisorScore(topic) ? TopicStatus.IN_PROGRESS : topic.getStatus();
        if (status == TopicStatus.DISQUALIFIED) {
            return GradingReadonlyReason.TOPIC_DISQUALIFIED;
        }
        if (status == TopicStatus.CANCELLED) {
            return GradingReadonlyReason.TOPIC_CANCELLED;
        }
        ThesisStage stage = topic.getCurrentStage();
        boolean stageAllowed = stage == ThesisStage.STAGE_3_OUTLINE_APPROVED
                || stage == ThesisStage.STAGE_4_REPORT_APPROVED
                || stage == ThesisStage.STAGE_5_REVIEW_PASSED;
        if (status != TopicStatus.IN_PROGRESS || !stageAllowed || !finalReportSubmitted) {
            return GradingReadonlyReason.TOPIC_NOT_READY;
        }
        return null;
    }

    /**
     * Lý do khóa theo mốc TO_CHUC_HOI_DONG_BAO_VE; null nếu chưa khóa.
     * Chưa có mốc hoặc mốc chưa có endDate thì chưa khóa. Đúng endDate vẫn được sửa.
     */
    public static GradingReadonlyReason lockReason(SemesterDeadline councilDeadline, LocalDateTime now) {
        if (isLockConfigured(councilDeadline) && now.isAfter(councilDeadline.getEndDate())) {
            return GradingReadonlyReason.GRADING_LOCKED;
        }
        return null;
    }

    /**
     * Lý do tổng hợp theo thứ tự ưu tiên; null = được chấm / được sửa.
     *
     * @param finalReportSubmitted sinh viên đã nộp báo cáo final ít nhất một lần
     * @param councilDeadline   mốc TO_CHUC_HOI_DONG_BAO_VE của học kỳ, null nếu chưa có
     * @param templateAvailable đã có rubric để chấm (rubric của phiếu, hoặc rubric hướng dẫn của học kỳ khi chưa có phiếu)
     */
    public static GradingReadonlyReason resolve(ThesisTopic topic, boolean finalReportSubmitted,
                                                SemesterDeadline councilDeadline,
                                                boolean templateAvailable, LocalDateTime now) {
        GradingReadonlyReason reason = topicReason(topic, finalReportSubmitted);
        if (reason != null) {
            return reason;
        }
        reason = lockReason(councilDeadline, now);
        if (reason != null) {
            return reason;
        }
        return templateAvailable ? null : GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED;
    }

    /**
     * Sinh viên đã vào phản biện / ra Hội đồng: đã được gán Hội đồng (có DefenseAssignment) hoặc đã đạt phản biện.
     * Khi đó điểm hướng dẫn nộp lên không được dưới PASS_SCORE.
     */
    public static boolean isScoreFloorLocked(ThesisTopic topic, boolean hasDefenseAssignment) {
        return hasDefenseAssignment || topic.getCurrentStage() == ThesisStage.STAGE_5_REVIEW_PASSED;
    }

    /**
     * Mốc đã có endDate (đủ để xác định thời điểm khóa).
     */
    public static boolean isLockConfigured(SemesterDeadline councilDeadline) {
        return councilDeadline != null && councilDeadline.getEndDate() != null;
    }
}

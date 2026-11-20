package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.grade_capstone.enums.GradingReadonlyReason;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(UtcReportExtension.class)
class AdvisorGradingRulesTest {

    // Mốc tổ chức hội đồng bảo vệ mẫu: 01/06/2027 08:00 -> 15/06/2027 23:59:59
    private static final LocalDateTime START = LocalDateTime.of(2027, 6, 1, 8, 0, 0);
    private static final LocalDateTime END = LocalDateTime.of(2027, 6, 15, 23, 59, 59);
    private static final LocalDateTime BEFORE_LOCK = LocalDateTime.of(2027, 6, 10, 9, 0, 0);

    // ===== Hàm dựng dữ liệu test =====

    private static ThesisTopic topic(TopicStatus status, ThesisStage stage) {
        return ThesisTopic.builder().id(1L).name("Đề tài A").status(status).currentStage(stage).build();
    }

    private static ThesisTopic eligibleTopic() {
        return topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_4_REPORT_APPROVED);
    }

    private static SemesterDeadline deadline(LocalDateTime start, LocalDateTime end) {
        return SemesterDeadline.builder().id(1L).startDate(start).endDate(end).build();
    }

    // ===== resolve =====

    @Test
    @UnitTestCase(id = "UTC559", method = "resolve", type = Type.NORMAL,
            input = "topic = {IN_PROGRESS, STAGE_4_REPORT_APPROVED}; councilDeadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; "
                    + "templateAvailable = true; now = 10/06/2027 09:00",
            returns = "null (được chấm / được sửa)")
    void UTC559_resolve_allConditionsMet_returnNull() {
        assertThat(AdvisorGradingRules.resolve(eligibleTopic(), deadline(START, END), true, BEFORE_LOCK)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC560", method = "resolve", type = Type.ABNORMAL,
            input = "topic = {IN_PROGRESS, STAGE_4_REPORT_APPROVED}; councilDeadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; "
                    + "templateAvailable = false; now = 16/06/2027 00:00:00",
            returns = "GRADING_LOCKED (khóa theo mốc hội đồng ưu tiên hơn thiếu rubric)")
    void UTC560_resolve_lockedAndNoTemplate_returnGradingLocked() {
        assertThat(AdvisorGradingRules.resolve(eligibleTopic(), deadline(START, END), false, END.plusSeconds(1)))
                .isEqualTo(GradingReadonlyReason.GRADING_LOCKED);
    }

    // ===== topicReason =====

    @Test
    @UnitTestCase(id = "UTC561", method = "topicReason", type = Type.ABNORMAL,
            input = "topic = {status: DISQUALIFIED, currentStage: STAGE_4_REPORT_APPROVED}",
            returns = "TOPIC_DISQUALIFIED")
    void UTC561_topicReason_disqualified_returnTopicDisqualified() {
        assertThat(AdvisorGradingRules.topicReason(
                topic(TopicStatus.DISQUALIFIED, ThesisStage.STAGE_4_REPORT_APPROVED)))
                .isEqualTo(GradingReadonlyReason.TOPIC_DISQUALIFIED);
    }

    @Test
    @UnitTestCase(id = "UTC562", method = "topicReason", type = Type.ABNORMAL,
            input = "topic = {status: CANCELLED, currentStage: STAGE_4_REPORT_APPROVED}",
            returns = "TOPIC_CANCELLED")
    void UTC562_topicReason_cancelled_returnTopicCancelled() {
        assertThat(AdvisorGradingRules.topicReason(
                topic(TopicStatus.CANCELLED, ThesisStage.STAGE_4_REPORT_APPROVED)))
                .isEqualTo(GradingReadonlyReason.TOPIC_CANCELLED);
    }

    @Test
    @UnitTestCase(id = "UTC563", method = "topicReason", type = Type.ABNORMAL,
            input = "topic = {status: IN_PROGRESS, currentStage: STAGE_3_OUTLINE_APPROVED} (chưa duyệt báo cáo)",
            returns = "TOPIC_NOT_READY")
    void UTC563_topicReason_reportNotApproved_returnTopicNotReady() {
        assertThat(AdvisorGradingRules.topicReason(
                topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_3_OUTLINE_APPROVED)))
                .isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
    }

    @Test
    @UnitTestCase(id = "UTC564", method = "topicReason", type = Type.NORMAL,
            input = "topic = {status: IN_PROGRESS, currentStage: STAGE_5_REVIEW_PASSED} (đã đạt phản biện, chưa bảo vệ)",
            returns = "null (vẫn được chấm / sửa điểm hướng dẫn)")
    void UTC564_topicReason_reviewPassed_returnNull() {
        assertThat(AdvisorGradingRules.topicReason(
                topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_5_REVIEW_PASSED)))
                .isNull();
    }

    // ===== lockReason =====

    @Test
    @UnitTestCase(id = "UTC565", method = "lockReason", type = Type.NORMAL,
            input = "councilDeadline = null (ngành chưa có mốc TO_CHUC_HOI_DONG_BAO_VE); now = 10/06/2027 09:00",
            returns = "null (chưa khóa)")
    void UTC565_lockReason_noDeadline_returnNull() {
        assertThat(AdvisorGradingRules.lockReason(null, BEFORE_LOCK)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC566", method = "lockReason", type = Type.NORMAL,
            input = "councilDeadline = {startDate: 01/06/2027 08:00, endDate: null}; now = 10/06/2027 09:00",
            returns = "null (mốc chưa có endDate thì chưa khóa)")
    void UTC566_lockReason_endDateNull_returnNull() {
        assertThat(AdvisorGradingRules.lockReason(deadline(START, null), BEFORE_LOCK)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC567", method = "lockReason", type = Type.NORMAL,
            input = "councilDeadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 01/06/2027 07:59:59 (trước startDate)",
            returns = "null (chưa tới mốc hội đồng vẫn được chấm)")
    void UTC567_lockReason_beforeStart_returnNull() {
        assertThat(AdvisorGradingRules.lockReason(deadline(START, END), START.minusSeconds(1))).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC568", method = "isLockConfigured", type = Type.NORMAL,
            input = "councilDeadline = {startDate: null, endDate: 15/06/2027 23:59:59}",
            returns = "true (chỉ cần endDate để xác định thời điểm khóa)")
    void UTC568_isLockConfigured_onlyEndDate_returnTrue() {
        assertThat(AdvisorGradingRules.isLockConfigured(deadline(null, END))).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC569", method = "lockReason", type = Type.BOUNDARY,
            input = "councilDeadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 15/06/2027 23:59:59 (đúng endDate)",
            returns = "null (đúng endDate vẫn được sửa)")
    void UTC569_lockReason_exactlyEnd_returnNull() {
        assertThat(AdvisorGradingRules.lockReason(deadline(START, END), END)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC570", method = "lockReason", type = Type.BOUNDARY,
            input = "councilDeadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 16/06/2027 00:00:00 (endDate + 1 giây)",
            returns = "GRADING_LOCKED")
    void UTC570_lockReason_afterEnd_returnGradingLocked() {
        assertThat(AdvisorGradingRules.lockReason(deadline(START, END), END.plusSeconds(1)))
                .isEqualTo(GradingReadonlyReason.GRADING_LOCKED);
    }

    // ===== resolve (tiếp) =====

    @Test
    @UnitTestCase(id = "UTC571", method = "resolve", type = Type.ABNORMAL,
            input = "topic = {IN_PROGRESS, STAGE_4_REPORT_APPROVED}; councilDeadline chưa khóa; templateAvailable = false",
            returns = "TEMPLATE_NOT_ASSIGNED")
    void UTC571_resolve_noTemplate_returnTemplateNotAssigned() {
        assertThat(AdvisorGradingRules.resolve(eligibleTopic(), deadline(START, END), false, BEFORE_LOCK))
                .isEqualTo(GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED);
    }

    @Test
    @UnitTestCase(id = "UTC572", method = "resolve", type = Type.ABNORMAL,
            input = "topic = {IN_PROGRESS, STAGE_3_OUTLINE_APPROVED}; councilDeadline đã khóa; templateAvailable = false",
            returns = "TOPIC_NOT_READY (lý do đề tài ưu tiên hơn khóa chấm và rubric)")
    void UTC572_resolve_manyReasons_returnTopicReasonFirst() {
        assertThat(AdvisorGradingRules.resolve(
                topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_3_OUTLINE_APPROVED),
                deadline(START, END), false, END.plusDays(1)))
                .isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
    }

    // ===== isTopicEligible =====

    @Test
    @UnitTestCase(id = "UTC573", method = "isTopicEligible", type = Type.NORMAL,
            input = "topic = {status: IN_PROGRESS, currentStage: STAGE_4_REPORT_APPROVED}",
            returns = "true")
    void UTC573_isTopicEligible_reportApproved_returnTrue() {
        assertThat(AdvisorGradingRules.isTopicEligible(eligibleTopic())).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC621", method = "topicReason", type = Type.ABNORMAL,
            input = "topic = {status: IN_PROGRESS, currentStage: STAGE_6_DEFENSE_COMPLETED} (đã bảo vệ xong)",
            returns = "TOPIC_NOT_READY")
    void UTC621_topicReason_defenseCompleted_returnTopicNotReady() {
        assertThat(AdvisorGradingRules.topicReason(
                topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_6_DEFENSE_COMPLETED)))
                .isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
    }

    @Test
    @UnitTestCase(id = "UTC622", method = "resolve", type = Type.NORMAL,
            input = "topic = {IN_PROGRESS, STAGE_5_REVIEW_PASSED}; councilDeadline = null (ngành chưa có mốc); "
                    + "templateAvailable = true; now = 10/06/2027 09:00",
            returns = "null (ngành chưa có mốc vẫn được chấm)")
    void UTC622_resolve_noCouncilDeadline_returnNull() {
        assertThat(AdvisorGradingRules.resolve(
                topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_5_REVIEW_PASSED), null, true, BEFORE_LOCK))
                .isNull();
    }
}

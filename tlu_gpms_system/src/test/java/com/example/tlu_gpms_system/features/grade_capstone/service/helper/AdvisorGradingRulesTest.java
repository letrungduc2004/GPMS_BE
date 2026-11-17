package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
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

    // Hạn chấm mẫu: 01/06/2027 08:00 -> 15/06/2027 23:59:59
    private static final LocalDateTime START = LocalDateTime.of(2027, 6, 1, 8, 0, 0);
    private static final LocalDateTime END = LocalDateTime.of(2027, 6, 15, 23, 59, 59);
    private static final LocalDateTime IN_DEADLINE = LocalDateTime.of(2027, 6, 10, 9, 0, 0);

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
            input = "sheetStatus = DRAFT; topic = {IN_PROGRESS, STAGE_4_REPORT_APPROVED}; deadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; "
                    + "templateAvailable = true; now = 10/06/2027 09:00",
            returns = "null (được chấm / được sửa)")
    void UTC559_resolve_allConditionsMet_returnNull() {
        assertThat(AdvisorGradingRules.resolve(EvaluationSheetStatus.DRAFT, eligibleTopic(),
                deadline(START, END), true, IN_DEADLINE)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC560", method = "resolve", type = Type.NORMAL,
            input = "sheetStatus = SUBMITTED; topic = {CANCELLED}; deadline = null; templateAvailable = false; now = 10/06/2027 09:00",
            returns = "SUBMITTED (phiếu đã nộp được ưu tiên cao nhất)")
    void UTC560_resolve_submittedWithOtherReasons_returnSubmitted() {
        assertThat(AdvisorGradingRules.resolve(EvaluationSheetStatus.SUBMITTED,
                topic(TopicStatus.CANCELLED, ThesisStage.STAGE_4_REPORT_APPROVED), null, false, IN_DEADLINE))
                .isEqualTo(GradingReadonlyReason.SUBMITTED);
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
    @UnitTestCase(id = "UTC564", method = "topicReason", type = Type.ABNORMAL,
            input = "topic = {status: IN_PROGRESS, currentStage: STAGE_5_REVIEW_PASSED} (đã qua giai đoạn chấm hướng dẫn)",
            returns = "TOPIC_NOT_READY")
    void UTC564_topicReason_stagePassed_returnTopicNotReady() {
        assertThat(AdvisorGradingRules.topicReason(
                topic(TopicStatus.IN_PROGRESS, ThesisStage.STAGE_5_REVIEW_PASSED)))
                .isEqualTo(GradingReadonlyReason.TOPIC_NOT_READY);
    }

    // ===== deadlineReason =====

    @Test
    @UnitTestCase(id = "UTC565", method = "deadlineReason", type = Type.ABNORMAL,
            input = "deadline = null (học kỳ chưa có mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI); now = 10/06/2027 09:00",
            returns = "DEADLINE_NOT_CONFIGURED")
    void UTC565_deadlineReason_noDeadline_returnNotConfigured() {
        assertThat(AdvisorGradingRules.deadlineReason(null, IN_DEADLINE))
                .isEqualTo(GradingReadonlyReason.DEADLINE_NOT_CONFIGURED);
    }

    @Test
    @UnitTestCase(id = "UTC566", method = "deadlineReason", type = Type.ABNORMAL,
            input = "deadline = {startDate: 01/06/2027 08:00, endDate: null}; now = 10/06/2027 09:00",
            returns = "DEADLINE_NOT_CONFIGURED (mốc chưa thiết lập đủ ngày)")
    void UTC566_deadlineReason_endDateNull_returnNotConfigured() {
        assertThat(AdvisorGradingRules.deadlineReason(deadline(START, null), IN_DEADLINE))
                .isEqualTo(GradingReadonlyReason.DEADLINE_NOT_CONFIGURED);
    }

    @Test
    @UnitTestCase(id = "UTC567", method = "deadlineReason", type = Type.ABNORMAL,
            input = "deadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 01/06/2027 07:59:59",
            returns = "DEADLINE_NOT_OPEN")
    void UTC567_deadlineReason_beforeStart_returnNotOpen() {
        assertThat(AdvisorGradingRules.deadlineReason(deadline(START, END), START.minusSeconds(1)))
                .isEqualTo(GradingReadonlyReason.DEADLINE_NOT_OPEN);
    }

    @Test
    @UnitTestCase(id = "UTC568", method = "deadlineReason", type = Type.BOUNDARY,
            input = "deadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 01/06/2027 08:00:00 (đúng startDate)",
            returns = "null (vẫn trong hạn)")
    void UTC568_deadlineReason_exactlyStart_returnNull() {
        assertThat(AdvisorGradingRules.deadlineReason(deadline(START, END), START)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC569", method = "deadlineReason", type = Type.BOUNDARY,
            input = "deadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 15/06/2027 23:59:59 (đúng endDate)",
            returns = "null (vẫn trong hạn)")
    void UTC569_deadlineReason_exactlyEnd_returnNull() {
        assertThat(AdvisorGradingRules.deadlineReason(deadline(START, END), END)).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC570", method = "deadlineReason", type = Type.ABNORMAL,
            input = "deadline = 01/06/2027 08:00 - 15/06/2027 23:59:59; now = 16/06/2027 00:00:00 (endDate + 1 giây)",
            returns = "DEADLINE_EXPIRED")
    void UTC570_deadlineReason_afterEnd_returnExpired() {
        assertThat(AdvisorGradingRules.deadlineReason(deadline(START, END), END.plusSeconds(1)))
                .isEqualTo(GradingReadonlyReason.DEADLINE_EXPIRED);
    }

    // ===== resolve (tiếp) =====

    @Test
    @UnitTestCase(id = "UTC571", method = "resolve", type = Type.ABNORMAL,
            input = "sheetStatus = null (chưa có phiếu); topic = {IN_PROGRESS, STAGE_4_REPORT_APPROVED}; deadline đang mở; "
                    + "templateAvailable = false",
            returns = "TEMPLATE_NOT_ASSIGNED")
    void UTC571_resolve_noTemplate_returnTemplateNotAssigned() {
        assertThat(AdvisorGradingRules.resolve(null, eligibleTopic(), deadline(START, END), false, IN_DEADLINE))
                .isEqualTo(GradingReadonlyReason.TEMPLATE_NOT_ASSIGNED);
    }

    @Test
    @UnitTestCase(id = "UTC572", method = "resolve", type = Type.ABNORMAL,
            input = "sheetStatus = DRAFT; topic = {IN_PROGRESS, STAGE_3_OUTLINE_APPROVED}; deadline đã hết hạn; templateAvailable = false",
            returns = "TOPIC_NOT_READY (lý do đề tài ưu tiên hơn hạn chấm và rubric)")
    void UTC572_resolve_manyReasons_returnTopicReasonFirst() {
        assertThat(AdvisorGradingRules.resolve(EvaluationSheetStatus.DRAFT,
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
}

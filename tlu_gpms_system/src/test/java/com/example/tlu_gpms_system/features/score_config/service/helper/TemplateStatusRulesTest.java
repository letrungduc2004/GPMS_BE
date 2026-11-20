package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// Helper static: gọi trực tiếp, không cần Mockito
@ExtendWith(UtcReportExtension.class)
class TemplateStatusRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 3, 15);

    // ===== resolveStatus (theo ngày bắt đầu "Từ kỳ" / ngày kết thúc "Đến kỳ") =====

    @Test
    @UnitTestCase(id = "UTC447", method = "resolveStatus", type = Type.NORMAL,
            input = "fromStart = null; toEnd = null; today = 2027-03-15",
            returns = "DRAFT")
    void UTC447_resolveStatus_nullFrom_returnDraft() {
        assertThat(TemplateStatusRules.resolveStatus((LocalDate) null, null, TODAY))
                .isEqualTo(TemplateDisplayStatus.DRAFT);
    }

    @Test
    @UnitTestCase(id = "UTC448", method = "resolveStatus", type = Type.BOUNDARY,
            input = "fromStart = 2027-03-16 (hôm nay + 1); toEnd = null; today = 2027-03-15",
            returns = "SCHEDULED")
    void UTC448_resolveStatus_fromTomorrow_returnScheduled() {
        assertThat(TemplateStatusRules.resolveStatus(TODAY.plusDays(1), null, TODAY))
                .isEqualTo(TemplateDisplayStatus.SCHEDULED);
    }

    @Test
    @UnitTestCase(id = "UTC449", method = "resolveStatus", type = Type.BOUNDARY,
            input = "fromStart = 2027-03-15 (đúng hôm nay); toEnd = null; today = 2027-03-15",
            returns = "ACTIVE")
    void UTC449_resolveStatus_fromToday_returnActive() {
        assertThat(TemplateStatusRules.resolveStatus(TODAY, null, TODAY)).isEqualTo(TemplateDisplayStatus.ACTIVE);
    }

    @Test
    @UnitTestCase(id = "UTC450", method = "resolveStatus", type = Type.BOUNDARY,
            input = "fromStart = 2027-01-01; toEnd = 2027-03-15 (đúng hôm nay); today = 2027-03-15",
            returns = "ACTIVE (kỳ kết thúc vẫn đang diễn ra)")
    void UTC450_resolveStatus_toToday_returnActive() {
        assertThat(TemplateStatusRules.resolveStatus(LocalDate.of(2027, 1, 1), TODAY, TODAY))
                .isEqualTo(TemplateDisplayStatus.ACTIVE);
    }

    @Test
    @UnitTestCase(id = "UTC451", method = "resolveStatus", type = Type.BOUNDARY,
            input = "fromStart = 2027-01-01; toEnd = 2027-03-14 (hôm qua); today = 2027-03-15",
            returns = "EXPIRED")
    void UTC451_resolveStatus_toYesterday_returnExpired() {
        assertThat(TemplateStatusRules.resolveStatus(LocalDate.of(2027, 1, 1), TODAY.minusDays(1), TODAY))
                .isEqualTo(TemplateDisplayStatus.EXPIRED);
    }

    @Test
    @UnitTestCase(id = "UTC617", method = "resolveStatus", type = Type.NORMAL,
            input = "fromSemester bắt đầu 2027-01-01; toSemester kết thúc 2027-06-30; today = 2027-03-15",
            returns = "ACTIVE (lấy startDate của Từ kỳ và endDate của Đến kỳ)")
    void UTC617_resolveStatus_semesterRangeContainsToday_returnActive() {
        Semester from = Semester.builder().startDate(LocalDate.of(2027, 1, 1)).endDate(LocalDate.of(2027, 2, 28)).build();
        Semester to = Semester.builder().startDate(LocalDate.of(2027, 3, 1)).endDate(LocalDate.of(2027, 6, 30)).build();

        assertThat(TemplateStatusRules.resolveStatus(from, to, TODAY)).isEqualTo(TemplateDisplayStatus.ACTIVE);
    }

    // ===== canEdit =====

    @Test
    @UnitTestCase(id = "UTC452", method = "canEdit", type = Type.NORMAL,
            input = "status = SCHEDULED; hasSheets = false",
            returns = "true")
    void UTC452_canEdit_scheduledNoSheets_returnTrue() {
        assertThat(TemplateStatusRules.canEdit(TemplateDisplayStatus.SCHEDULED, false)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC453", method = "canEdit", type = Type.ABNORMAL,
            input = "status = SCHEDULED; hasSheets = true",
            returns = "false")
    void UTC453_canEdit_scheduledHasSheets_returnFalse() {
        assertThat(TemplateStatusRules.canEdit(TemplateDisplayStatus.SCHEDULED, true)).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC454", method = "canEdit", type = Type.NORMAL,
            input = "status = ACTIVE; hasSheets = false",
            returns = "true (Đang áp dụng mà chưa có phiếu vẫn được sửa)")
    void UTC454_canEdit_activeNoSheets_returnTrue() {
        assertThat(TemplateStatusRules.canEdit(TemplateDisplayStatus.ACTIVE, false)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC618", method = "canEdit", type = Type.ABNORMAL,
            input = "status = EXPIRED; hasSheets = false",
            returns = "false (Hết áp dụng chỉ được xem)")
    void UTC618_canEdit_expired_returnFalse() {
        assertThat(TemplateStatusRules.canEdit(TemplateDisplayStatus.EXPIRED, false)).isFalse();
    }

    // ===== canApply =====

    @Test
    @UnitTestCase(id = "UTC455", method = "canApply", type = Type.NORMAL,
            input = "status = DRAFT; readyToApply = true",
            returns = "true")
    void UTC455_canApply_draftReady_returnTrue() {
        assertThat(TemplateStatusRules.canApply(TemplateDisplayStatus.DRAFT, true)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC456", method = "canApply", type = Type.ABNORMAL,
            input = "status = DRAFT; readyToApply = false",
            returns = "false")
    void UTC456_canApply_draftNotReady_returnFalse() {
        assertThat(TemplateStatusRules.canApply(TemplateDisplayStatus.DRAFT, false)).isFalse();
    }

    // ===== canChangeFromSemester / canChangeToSemester =====

    @Test
    @UnitTestCase(id = "UTC457", method = "canChangeFromSemester", type = Type.NORMAL,
            input = "status = ACTIVE; hasSheets = false",
            returns = "true")
    void UTC457_canChangeFromSemester_activeNoSheets_returnTrue() {
        assertThat(TemplateStatusRules.canChangeFromSemester(TemplateDisplayStatus.ACTIVE, false)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC458", method = "canChangeFromSemester", type = Type.ABNORMAL,
            input = "status = ACTIVE; hasSheets = true",
            returns = "false")
    void UTC458_canChangeFromSemester_hasSheets_returnFalse() {
        assertThat(TemplateStatusRules.canChangeFromSemester(TemplateDisplayStatus.ACTIVE, true)).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC619", method = "canChangeToSemester", type = Type.NORMAL,
            input = "status = ACTIVE",
            returns = "true (kể cả khi đã có phiếu)")
    void UTC619_canChangeToSemester_active_returnTrue() {
        assertThat(TemplateStatusRules.canChangeToSemester(TemplateDisplayStatus.ACTIVE)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC620", method = "canChangeToSemester", type = Type.ABNORMAL,
            input = "status = EXPIRED",
            returns = "false")
    void UTC620_canChangeToSemester_expired_returnFalse() {
        assertThat(TemplateStatusRules.canChangeToSemester(TemplateDisplayStatus.EXPIRED)).isFalse();
    }

    // ===== canCancelApply =====

    @Test
    @UnitTestCase(id = "UTC459", method = "canCancelApply", type = Type.ABNORMAL,
            input = "status = SCHEDULED; hasSheets = true",
            returns = "false")
    void UTC459_canCancelApply_hasSheets_returnFalse() {
        assertThat(TemplateStatusRules.canCancelApply(TemplateDisplayStatus.SCHEDULED, true)).isFalse();
    }

    // ===== canDelete =====

    @Test
    @UnitTestCase(id = "UTC460", method = "canDelete", type = Type.NORMAL,
            input = "status = DRAFT",
            returns = "true")
    void UTC460_canDelete_draft_returnTrue() {
        assertThat(TemplateStatusRules.canDelete(TemplateDisplayStatus.DRAFT)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC461", method = "canDelete", type = Type.ABNORMAL,
            input = "status = SCHEDULED",
            returns = "false")
    void UTC461_canDelete_scheduled_returnFalse() {
        assertThat(TemplateStatusRules.canDelete(TemplateDisplayStatus.SCHEDULED)).isFalse();
    }
}

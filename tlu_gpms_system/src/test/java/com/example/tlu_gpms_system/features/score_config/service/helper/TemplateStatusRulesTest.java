package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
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

    // ===== resolveStatus =====

    @Test
    @UnitTestCase(id = "UTC447", method = "resolveStatus", type = Type.NORMAL,
            input = "effectiveFrom = null; effectiveTo = null; today = 2027-03-15",
            returns = "DRAFT")
    void UTC447_resolveStatus_nullFrom_returnDraft() {
        assertThat(TemplateStatusRules.resolveStatus(null, null, TODAY)).isEqualTo(TemplateDisplayStatus.DRAFT);
    }

    @Test
    @UnitTestCase(id = "UTC448", method = "resolveStatus", type = Type.BOUNDARY,
            input = "effectiveFrom = 2027-03-16 (hôm nay + 1); effectiveTo = null; today = 2027-03-15",
            returns = "SCHEDULED")
    void UTC448_resolveStatus_fromTomorrow_returnScheduled() {
        assertThat(TemplateStatusRules.resolveStatus(TODAY.plusDays(1), null, TODAY))
                .isEqualTo(TemplateDisplayStatus.SCHEDULED);
    }

    @Test
    @UnitTestCase(id = "UTC449", method = "resolveStatus", type = Type.BOUNDARY,
            input = "effectiveFrom = 2027-03-15 (đúng hôm nay); effectiveTo = null; today = 2027-03-15",
            returns = "ACTIVE")
    void UTC449_resolveStatus_fromToday_returnActive() {
        assertThat(TemplateStatusRules.resolveStatus(TODAY, null, TODAY)).isEqualTo(TemplateDisplayStatus.ACTIVE);
    }

    @Test
    @UnitTestCase(id = "UTC450", method = "resolveStatus", type = Type.BOUNDARY,
            input = "effectiveFrom = 2027-01-01; effectiveTo = 2027-03-15 (đúng hôm nay); today = 2027-03-15",
            returns = "ACTIVE (ngày kết thúc vẫn còn hiệu lực)")
    void UTC450_resolveStatus_toToday_returnActive() {
        assertThat(TemplateStatusRules.resolveStatus(LocalDate.of(2027, 1, 1), TODAY, TODAY))
                .isEqualTo(TemplateDisplayStatus.ACTIVE);
    }

    @Test
    @UnitTestCase(id = "UTC451", method = "resolveStatus", type = Type.BOUNDARY,
            input = "effectiveFrom = 2027-01-01; effectiveTo = 2027-03-14 (hôm qua); today = 2027-03-15",
            returns = "EXPIRED")
    void UTC451_resolveStatus_toYesterday_returnExpired() {
        assertThat(TemplateStatusRules.resolveStatus(LocalDate.of(2027, 1, 1), TODAY.minusDays(1), TODAY))
                .isEqualTo(TemplateDisplayStatus.EXPIRED);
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
    @UnitTestCase(id = "UTC454", method = "canEdit", type = Type.ABNORMAL,
            input = "status = ACTIVE; hasSheets = false",
            returns = "false")
    void UTC454_canEdit_active_returnFalse() {
        assertThat(TemplateStatusRules.canEdit(TemplateDisplayStatus.ACTIVE, false)).isFalse();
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

    // ===== canChangeEffectiveFrom =====

    @Test
    @UnitTestCase(id = "UTC457", method = "canChangeEffectiveFrom", type = Type.NORMAL,
            input = "status = SCHEDULED; isLatest = true; hasSheets = false",
            returns = "true")
    void UTC457_canChangeEffectiveFrom_scheduledLatestNoSheets_returnTrue() {
        assertThat(TemplateStatusRules.canChangeEffectiveFrom(TemplateDisplayStatus.SCHEDULED, true, false)).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC458", method = "canChangeEffectiveFrom", type = Type.ABNORMAL,
            input = "status = SCHEDULED; isLatest = false; hasSheets = false",
            returns = "false")
    void UTC458_canChangeEffectiveFrom_notLatest_returnFalse() {
        assertThat(TemplateStatusRules.canChangeEffectiveFrom(TemplateDisplayStatus.SCHEDULED, false, false)).isFalse();
    }

    // ===== canCancelApply =====

    @Test
    @UnitTestCase(id = "UTC459", method = "canCancelApply", type = Type.ABNORMAL,
            input = "status = SCHEDULED; isLatest = true; hasSheets = true",
            returns = "false")
    void UTC459_canCancelApply_hasSheets_returnFalse() {
        assertThat(TemplateStatusRules.canCancelApply(TemplateDisplayStatus.SCHEDULED, true, true)).isFalse();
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

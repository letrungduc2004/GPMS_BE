package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaGroupRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaRequest;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Helper static: gọi trực tiếp, không cần Mockito
@ExtendWith(UtcReportExtension.class)
class TemplateTreeValidatorTest {

    // ===== sumWeights =====

    @Test
    @UnitTestCase(id = "UTC462", method = "sumWeights", type = Type.NORMAL,
            input = "weights = [10, null, 20.5]",
            returns = "30.5 (bỏ qua phần tử null)")
    void UTC462_sumWeights_containsNull_skipNull() {
        BigDecimal result = TemplateTreeValidator.sumWeights(
                Arrays.asList(new BigDecimal("10"), null, new BigDecimal("20.5")));

        assertThat(result).isEqualByComparingTo("30.5");
    }

    @Test
    @UnitTestCase(id = "UTC463", method = "sumWeights", type = Type.ABNORMAL,
            input = "weights = null",
            returns = "0")
    void UTC463_sumWeights_nullList_returnZero() {
        assertThat(TemplateTreeValidator.sumWeights(null)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // ===== maxScore =====

    @Test
    @UnitTestCase(id = "UTC464", method = "maxScore", type = Type.NORMAL,
            input = "weight = 15.00",
            returns = "1.5")
    void UTC464_maxScore_decimalWeight_returnStripped() {
        assertThat(TemplateTreeValidator.maxScore(new BigDecimal("15.00")).toPlainString()).isEqualTo("1.5");
    }

    @Test
    @UnitTestCase(id = "UTC465", method = "maxScore", type = Type.BOUNDARY,
            input = "weight = 100",
            returns = "10 (không hiển thị dạng mũ 1E+1)")
    void UTC465_maxScore_fullWeight_returnTenWithoutExponent() {
        BigDecimal result = TemplateTreeValidator.maxScore(new BigDecimal("100"));

        assertThat(result.toString()).isEqualTo("10");
    }

    @Test
    @UnitTestCase(id = "UTC466", method = "maxScore", type = Type.ABNORMAL,
            input = "weight = null",
            returns = "null")
    void UTC466_maxScore_null_returnNull() {
        assertThat(TemplateTreeValidator.maxScore(null)).isNull();
    }

    // ===== applyBlockedReason =====

    @Test
    @UnitTestCase(id = "UTC467", method = "applyBlockedReason", type = Type.NORMAL,
            input = "groups = [G1 {criteria: 60, 20}, G2 {criteria: 20}]",
            returns = "Optional rỗng (đủ điều kiện áp dụng)")
    void UTC467_applyBlockedReason_validTree_returnEmpty() {
        EvaluationCriteriaGroup g1 = group(1L, "Nội dung");
        EvaluationCriteriaGroup g2 = group(2L, "Trình bày");
        Map<Long, List<EvaluationCriteria>> criteria = Map.of(
                1L, List.of(criteria("60"), criteria("20")),
                2L, List.of(criteria("20")));

        assertThat(TemplateTreeValidator.applyBlockedReason(List.of(g1, g2), criteria)).isEmpty();
    }

    @Test
    @UnitTestCase(id = "UTC468", method = "applyBlockedReason", type = Type.ABNORMAL,
            input = "groups = []",
            returns = "Optional chứa lý do",
            log = "Rubric chưa có nhóm tiêu chí nào")
    void UTC468_applyBlockedReason_noGroup_returnReason() {
        assertThat(TemplateTreeValidator.applyBlockedReason(List.of(), Map.of()))
                .contains("Rubric chưa có nhóm tiêu chí nào");
    }

    @Test
    @UnitTestCase(id = "UTC469", method = "applyBlockedReason", type = Type.ABNORMAL,
            input = "groups = [G1 \"Nội dung\" {criteria: 100}, G2 \"Trình bày\" {criteria: []}]",
            returns = "Optional chứa lý do",
            log = "Nhóm \"Trình bày\" chưa có tiêu chí")
    void UTC469_applyBlockedReason_groupWithoutCriteria_returnReason() {
        EvaluationCriteriaGroup g1 = group(1L, "Nội dung");
        EvaluationCriteriaGroup g2 = group(2L, "Trình bày");

        assertThat(TemplateTreeValidator.applyBlockedReason(List.of(g1, g2), Map.of(1L, List.of(criteria("100")))))
                .contains("Nhóm \"Trình bày\" chưa có tiêu chí");
    }

    @Test
    @UnitTestCase(id = "UTC470", method = "applyBlockedReason", type = Type.BOUNDARY,
            input = "groups = [G1 {criteria: 60, 39.99}] (tổng 99.99)",
            returns = "Optional chứa lý do",
            log = "Tổng trọng số hiện là 99.99%, cần đúng 100%")
    void UTC470_applyBlockedReason_total9999_returnReason() {
        EvaluationCriteriaGroup g1 = group(1L, "Nội dung");

        assertThat(TemplateTreeValidator.applyBlockedReason(List.of(g1),
                Map.of(1L, List.of(criteria("60"), criteria("39.99")))))
                .contains("Tổng trọng số hiện là 99.99%, cần đúng 100%");
    }

    @Test
    @UnitTestCase(id = "UTC471", method = "applyBlockedReason", type = Type.BOUNDARY,
            input = "groups = [G1 {criteria: 60.00, 40.00}] (tổng 100.00, khác scale với 100)",
            returns = "Optional rỗng (so sánh theo giá trị, không theo scale)")
    void UTC471_applyBlockedReason_total100WithScale_returnEmpty() {
        EvaluationCriteriaGroup g1 = group(1L, "Nội dung");

        assertThat(TemplateTreeValidator.applyBlockedReason(List.of(g1),
                Map.of(1L, List.of(criteria("60.00"), criteria("40.00"))))).isEmpty();
    }

    // ===== validateTreeRequest =====

    @Test
    @UnitTestCase(id = "UTC472", method = "validateTreeRequest", type = Type.NORMAL,
            input = "groups = [G1 {publicId: null, criteria: [C {publicId: null}, C {publicId: null}]}, "
                    + "G2 {publicId: null, criteria: null}]",
            returns = "Không ném exception (publicId null là phần tử thêm mới, không tính trùng)")
    void UTC472_validateTreeRequest_newItems_noException() {
        EvaluationCriteriaGroupRequest g1 = groupRequest(null, criteriaRequest(null), criteriaRequest(null));
        EvaluationCriteriaGroupRequest g2 = EvaluationCriteriaGroupRequest.builder().name("G2").criteria(null).build();

        assertThatCode(() -> TemplateTreeValidator.validateTreeRequest(List.of(g1, g2))).doesNotThrowAnyException();
    }

    @Test
    @UnitTestCase(id = "UTC473", method = "validateTreeRequest", type = Type.ABNORMAL,
            input = "groups = [G1, null]",
            exception = "AppException: EVALUATION_TREE_ITEM_INVALID (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\")")
    void UTC473_validateTreeRequest_nullGroup_throwAppException() {
        List<EvaluationCriteriaGroupRequest> groups = new ArrayList<>();
        groups.add(groupRequest(null));
        groups.add(null);

        assertThatThrownBy(() -> TemplateTreeValidator.validateTreeRequest(groups))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC474", method = "validateTreeRequest", type = Type.ABNORMAL,
            input = "groups = [G1 {criteria: [C1, null]}]",
            exception = "AppException: EVALUATION_TREE_ITEM_INVALID (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\")")
    void UTC474_validateTreeRequest_nullCriteria_throwAppException() {
        List<EvaluationCriteriaRequest> criteria = new ArrayList<>();
        criteria.add(criteriaRequest(null));
        criteria.add(null);
        EvaluationCriteriaGroupRequest g1 = EvaluationCriteriaGroupRequest.builder().name("G1").criteria(criteria).build();

        assertThatThrownBy(() -> TemplateTreeValidator.validateTreeRequest(List.of(g1)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC475", method = "validateTreeRequest", type = Type.ABNORMAL,
            input = "groups = [G {publicId: X}, G {publicId: X}]",
            exception = "AppException: EVALUATION_TREE_ITEM_INVALID (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\")")
    void UTC475_validateTreeRequest_duplicateGroupId_throwAppException() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> TemplateTreeValidator.validateTreeRequest(List.of(groupRequest(id), groupRequest(id))))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
    }

    @Test
    @UnitTestCase(id = "UTC476", method = "validateTreeRequest", type = Type.ABNORMAL,
            input = "groups = [G1 {criteria: [C {publicId: Y}]}, G2 {criteria: [C {publicId: Y}]}] (trùng khác nhóm)",
            exception = "AppException: EVALUATION_TREE_ITEM_INVALID (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\")")
    void UTC476_validateTreeRequest_duplicateCriteriaAcrossGroups_throwAppException() {
        UUID criteriaId = UUID.randomUUID();
        EvaluationCriteriaGroupRequest g1 = groupRequest(null, criteriaRequest(criteriaId));
        EvaluationCriteriaGroupRequest g2 = groupRequest(null, criteriaRequest(criteriaId));

        assertThatThrownBy(() -> TemplateTreeValidator.validateTreeRequest(List.of(g1, g2)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
    }

    // ===== formatPercent =====

    @Test
    @UnitTestCase(id = "UTC477", method = "formatPercent", type = Type.NORMAL,
            input = "value = 99.50",
            returns = "\"99.5%\"")
    void UTC477_formatPercent_trailingZero_returnStripped() {
        assertThat(TemplateTreeValidator.formatPercent(new BigDecimal("99.50"))).isEqualTo("99.5%");
    }

    @Test
    @UnitTestCase(id = "UTC478", method = "formatPercent", type = Type.ABNORMAL,
            input = "value = null",
            returns = "\"0%\"")
    void UTC478_formatPercent_null_returnZeroPercent() {
        assertThat(TemplateTreeValidator.formatPercent(null)).isEqualTo("0%");
    }

    // ===== requestBlockedReason =====

    @Test
    @UnitTestCase(id = "UTC536", method = "requestBlockedReason", type = Type.ABNORMAL,
            input = "groups = []",
            returns = "Optional chứa \"Rubric chưa có nhóm tiêu chí nào\"")
    void UTC536_requestBlockedReason_noGroup_returnReason() {
        assertThat(TemplateTreeValidator.requestBlockedReason(List.of()))
                .contains("Rubric chưa có nhóm tiêu chí nào");
    }

    @Test
    @UnitTestCase(id = "UTC537", method = "requestBlockedReason", type = Type.ABNORMAL,
            input = "groups = [{name: \"Nhóm\", criteria: [60]}, {name: \"Nhóm\", criteria: []}]",
            returns = "Optional chứa \"Nhóm \\\"Nhóm\\\" chưa có tiêu chí\"")
    void UTC537_requestBlockedReason_groupWithoutCriteria_returnReason() {
        List<EvaluationCriteriaGroupRequest> groups = List.of(
                groupRequest(null, weightedRequest("60")), groupRequest(null));

        assertThat(TemplateTreeValidator.requestBlockedReason(groups))
                .contains("Nhóm \"Nhóm\" chưa có tiêu chí");
    }

    @Test
    @UnitTestCase(id = "UTC538", method = "requestBlockedReason", type = Type.ABNORMAL,
            input = "groups = [{name: \"Nhóm\", criteria: [60]}] (đã xóa nhóm 40%)",
            returns = "Optional chứa \"Tổng trọng số hiện là 60%, cần đúng 100%\"")
    void UTC538_requestBlockedReason_total60_returnReason() {
        assertThat(TemplateTreeValidator.requestBlockedReason(List.of(groupRequest(null, weightedRequest("60")))))
                .contains("Tổng trọng số hiện là 60%, cần đúng 100%");
    }

    @Test
    @UnitTestCase(id = "UTC539", method = "requestBlockedReason", type = Type.BOUNDARY,
            input = "groups = [{criteria: [59.99]}, {criteria: [40]}] (tổng 99.99%)",
            returns = "Optional chứa \"Tổng trọng số hiện là 99.99%, cần đúng 100%\"")
    void UTC539_requestBlockedReason_total9999_returnReason() {
        List<EvaluationCriteriaGroupRequest> groups = List.of(
                groupRequest(null, weightedRequest("59.99")), groupRequest(null, weightedRequest("40")));

        assertThat(TemplateTreeValidator.requestBlockedReason(groups))
                .contains("Tổng trọng số hiện là 99.99%, cần đúng 100%");
    }

    @Test
    @UnitTestCase(id = "UTC540", method = "requestBlockedReason", type = Type.NORMAL,
            input = "groups = [{criteria: [60]}, {criteria: [25, 15]}] (tổng 100%)",
            returns = "Optional rỗng (đủ điều kiện áp dụng)")
    void UTC540_requestBlockedReason_total100_returnEmpty() {
        List<EvaluationCriteriaGroupRequest> groups = List.of(
                groupRequest(null, weightedRequest("60")),
                groupRequest(null, weightedRequest("25"), weightedRequest("15")));

        assertThat(TemplateTreeValidator.requestBlockedReason(groups)).isEmpty();
    }

    // ===== Hàm tạo dữ liệu =====

    private static EvaluationCriteriaRequest weightedRequest(String weight) {
        return EvaluationCriteriaRequest.builder().name("Tiêu chí").weight(new BigDecimal(weight)).build();
    }

    private static EvaluationCriteriaGroup group(long id, String name) {
        return EvaluationCriteriaGroup.builder().id(id).name(name).build();
    }

    private static EvaluationCriteria criteria(String weight) {
        return EvaluationCriteria.builder().name("Tiêu chí").weight(new BigDecimal(weight)).build();
    }

    private static EvaluationCriteriaGroupRequest groupRequest(UUID publicId, EvaluationCriteriaRequest... criteria) {
        return EvaluationCriteriaGroupRequest.builder()
                .publicId(publicId).name("Nhóm").criteria(new ArrayList<>(List.of(criteria))).build();
    }

    private static EvaluationCriteriaRequest criteriaRequest(UUID publicId) {
        return EvaluationCriteriaRequest.builder().publicId(publicId).name("Tiêu chí").weight(BigDecimal.TEN).build();
    }
}

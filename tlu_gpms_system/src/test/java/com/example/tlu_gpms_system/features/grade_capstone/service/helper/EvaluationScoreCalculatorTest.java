package com.example.tlu_gpms_system.features.grade_capstone.service.helper;

import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationDetail;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(UtcReportExtension.class)
class EvaluationScoreCalculatorTest {

    // ===== Hàm dựng dữ liệu test =====

    // Điểm một tiêu chí: score có thể null (chưa chấm)
    private static EvaluationDetail detail(String score, String weight) {
        EvaluationCriteria criteria = EvaluationCriteria.builder().weight(new BigDecimal(weight)).build();
        return EvaluationDetail.builder()
                .criteria(criteria)
                .score(score != null ? new BigDecimal(score) : null)
                .build();
    }

    // ===== calculateTotal =====

    @Test
    @UnitTestCase(id = "UTC549", method = "calculateTotal", type = Type.NORMAL,
            input = "details = [{score: 8.0, weight: 20}, {score: 7.5, weight: 30}, {score: 9.0, weight: 50}]",
            returns = "8.35000 (= (8.0*20 + 7.5*30 + 9.0*50) / 100, giữ 5 chữ số thập phân)")
    void UTC549_calculateTotal_threeCriteria_returnWeightedTotal() {
        BigDecimal total = EvaluationScoreCalculator.calculateTotal(
                List.of(detail("8.0", "20"), detail("7.5", "30"), detail("9.0", "50")));

        assertThat(total).isEqualByComparingTo("8.35");
        assertThat(total.scale()).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC550", method = "calculateTotal", type = Type.NORMAL,
            input = "details = [{score: 8.0, weight: 40}, {score: null, weight: 60}]",
            returns = "3.20000 (bỏ qua tiêu chí chưa có điểm)")
    void UTC550_calculateTotal_scoreNull_skipDetail() {
        BigDecimal total = EvaluationScoreCalculator.calculateTotal(
                List.of(detail("8.0", "40"), detail(null, "60")));

        assertThat(total).isEqualByComparingTo("3.2");
    }

    @Test
    @UnitTestCase(id = "UTC551", method = "calculateTotal", type = Type.BOUNDARY,
            input = "details = [] (danh sách rỗng)",
            returns = "0.00000")
    void UTC551_calculateTotal_emptyList_returnZero() {
        BigDecimal total = EvaluationScoreCalculator.calculateTotal(new ArrayList<>());

        assertThat(total).isEqualByComparingTo("0");
        assertThat(total.scale()).isEqualTo(5);
    }

    @Test
    @UnitTestCase(id = "UTC552", method = "calculateTotal", type = Type.BOUNDARY,
            input = "details = [{score: 10, weight: 25}, {score: 10, weight: 25}, {score: 10, weight: 50}] (điểm tối đa)",
            returns = "10.00000 (điểm tối đa của phiếu)")
    void UTC552_calculateTotal_allMaxScore_returnTen() {
        BigDecimal total = EvaluationScoreCalculator.calculateTotal(
                List.of(detail("10", "25"), detail("10", "25"), detail("10", "50")));

        assertThat(total).isEqualByComparingTo("10");
    }

    // ===== round1 =====

    @Test
    @UnitTestCase(id = "UTC553", method = "round1", type = Type.NORMAL,
            input = "value = 7.25000",
            returns = "7.3 (làm tròn 1 chữ số, HALF_UP)")
    void UTC553_round1_halfValue_roundUp() {
        assertThat(EvaluationScoreCalculator.round1(new BigDecimal("7.25000"))).isEqualTo(new BigDecimal("7.3"));
    }

    @Test
    @UnitTestCase(id = "UTC554", method = "round1", type = Type.BOUNDARY,
            input = "value = 7.24999 (ngay dưới mốc làm tròn lên)",
            returns = "7.2")
    void UTC554_round1_belowHalf_roundDown() {
        assertThat(EvaluationScoreCalculator.round1(new BigDecimal("7.24999"))).isEqualTo(new BigDecimal("7.2"));
    }

    @Test
    @UnitTestCase(id = "UTC555", method = "round1", type = Type.ABNORMAL,
            input = "value = null (phiếu chưa có tổng điểm)",
            returns = "null")
    void UTC555_round1_null_returnNull() {
        assertThat(EvaluationScoreCalculator.round1(null)).isNull();
    }

    // ===== maxScore / clean =====

    @Test
    @UnitTestCase(id = "UTC556", method = "maxScore", type = Type.NORMAL,
            input = "weight = 25",
            returns = "2.5 (điểm đóng góp tối đa = weight / 10)")
    void UTC556_maxScore_weight25_returnTwoPointFive() {
        assertThat(EvaluationScoreCalculator.maxScore(new BigDecimal("25")).toPlainString()).isEqualTo("2.5");
    }

    @Test
    @UnitTestCase(id = "UTC557", method = "maxScore", type = Type.BOUNDARY,
            input = "weight = 100 (trọng số tối đa)",
            returns = "10 (hiển thị \"10\", không phải \"1E+1\")")
    void UTC557_maxScore_weight100_returnTenWithoutExponent() {
        assertThat(EvaluationScoreCalculator.maxScore(new BigDecimal("100")).toString()).isEqualTo("10");
    }

    @Test
    @UnitTestCase(id = "UTC558", method = "clean", type = Type.BOUNDARY,
            input = "value = 20.00",
            returns = "20 (bỏ số 0 thừa, hiển thị \"20\", không phải \"2E+1\")")
    void UTC558_clean_trailingZeros_returnPlainInteger() {
        assertThat(EvaluationScoreCalculator.clean(new BigDecimal("20.00")).toString()).isEqualTo("20");
    }

    // ===== finalScore =====

    @Test
    @UnitTestCase(id = "UTC614", method = "finalScore", type = Type.NORMAL,
            input = "advisorScore = 8.4; examinerScore = 7.0; councilScore = 8.0; trọng số HD 30, PB 30, HĐ 40",
            returns = "7.8 ((8.4*30 + 7.0*30 + 8.0*40) / 100 = 7.82, làm tròn 1 chữ số)")
    void UTC614_finalScore_allScoresPresent_returnWeightedScore() {
        assertThat(EvaluationScoreCalculator.finalScore(
                new BigDecimal("8.4"), new BigDecimal("7.0"), new BigDecimal("8.0"),
                new BigDecimal("30"), new BigDecimal("30"), new BigDecimal("40")))
                .isEqualTo(new BigDecimal("7.8"));
    }

    @Test
    @UnitTestCase(id = "UTC615", method = "finalScore", type = Type.NORMAL,
            input = "advisorScore = 8.4; examinerScore = 7.0; councilScore = null (Hội đồng chưa chấm); trọng số 30 / 30 / 40",
            returns = "null (chưa đủ 3 điểm thì chưa có điểm tổng kết)")
    void UTC615_finalScore_missingCouncilScore_returnNull() {
        assertThat(EvaluationScoreCalculator.finalScore(
                new BigDecimal("8.4"), new BigDecimal("7.0"), null,
                new BigDecimal("30"), new BigDecimal("30"), new BigDecimal("40")))
                .isNull();
    }

    @Test
    @UnitTestCase(id = "UTC616", method = "finalScore", type = Type.BOUNDARY,
            input = "advisorScore = 8.5; examinerScore = 8.0; councilScore = 8.1; trọng số HD 25, PB 25, HĐ 50",
            returns = "8.2 ((8.5*25 + 8.0*25 + 8.1*50) / 100 = 8.175, làm tròn 1 chữ số HALF_UP)")
    void UTC616_finalScore_halfValue_roundHalfUp() {
        assertThat(EvaluationScoreCalculator.finalScore(
                new BigDecimal("8.5"), new BigDecimal("8.0"), new BigDecimal("8.1"),
                new BigDecimal("25"), new BigDecimal("25"), new BigDecimal("50")))
                .isEqualTo(new BigDecimal("8.2"));
    }

    @Test
    @UnitTestCase(id = "UTC629", method = "finalScore", type = Type.ABNORMAL,
            input = "advisorScore = 8.4; examinerScore = 7.0; councilScore = 8.0; trọng số = null (kỳ chưa có cấu hình trọng số)",
            returns = "null (chưa có cấu hình trọng số thì chưa có điểm tổng kết)")
    void UTC629_finalScore_missingWeights_returnNull() {
        assertThat(EvaluationScoreCalculator.finalScore(
                new BigDecimal("8.4"), new BigDecimal("7.0"), new BigDecimal("8.0"),
                null, null, null))
                .isNull();
    }
}

package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator.Outcome;
import com.example.tlu_gpms_system.features.defense.service.helper.DefenseScoreCalculator.ScoreCheck;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test lớp tính thuần Bước 14 – Pha 1b (inter_3.md): xét điểm không hợp lệ & tính điểm bảo vệ.
 * Quy tắc: lệch >= 1.5 bị loại, xét theo thứ tự HĐ -> PB -> HD; trung bình so sánh không làm tròn;
 * councilScore = round1(TB HĐ hợp lệ); finalScore = round1(TB mọi điểm cá nhân hợp lệ) khi councilScore >= 5.5.
 */
@ExtendWith(UtcReportExtension.class)
class DefenseScoreCalculatorTest {

    // ===== calculate =====

    @Test
    @UnitTestCase(id = "UTC515", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "Ví dụ trong inter_3.md Bước 14 – Pha 1b",
            input = "advisor = 8; examiners = [7, 5.6]; council = [8, 8, 9, 8, 6]",
            returns = "Điểm HĐ 6 bị loại (lệch 1.8), điểm 9 hợp lệ (lệch 1.2); PB 5.6 bị loại (lệch 2.65), PB 7 hợp lệ (lệch 1.25); "
                    + "GVHD 8 hợp lệ (lệch 0); councilScore = 8.3; finalScore = 8.0; result = PASSED; allInvalidGroup = null")
    void UTC515_calculate_exampleInSpec_returnCouncil83Final80() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("8"), scores("7", "5.6"), scores("8", "8", "9", "8", "6"));

        assertThat(outcome.complete()).isTrue();
        assertThat(outcome.council()).extracting(ScoreCheck::valid).containsExactly(true, true, true, true, false);
        assertThat(outcome.council().get(4).deviation()).isEqualByComparingTo("1.8");
        assertThat(outcome.council().get(2).deviation()).isEqualByComparingTo("1.2");
        assertThat(outcome.examiners()).extracting(ScoreCheck::valid).containsExactly(true, false);
        assertThat(outcome.examiners().get(0).deviation()).isEqualByComparingTo("1.25");
        assertThat(outcome.examiners().get(1).deviation()).isEqualByComparingTo("2.65");
        assertThat(outcome.advisor().valid()).isTrue();
        assertThat(outcome.advisor().deviation()).isEqualByComparingTo("0");
        assertThat(outcome.councilScore()).isEqualByComparingTo("8.3");
        assertThat(outcome.finalScore()).isEqualByComparingTo("8.0");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
        assertThat(outcome.allInvalidGroup()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC516", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "5 điểm HĐ bằng nhau = 8 (TB HĐ hợp lệ = 8)",
            input = "advisor = 8; examiners = [6.5, 8]; council = [8, 8, 8, 8, 8]",
            returns = "PB 6.5 lệch đúng 1.5 -> không hợp lệ (validForFinal = false); PB 8 hợp lệ; finalScore = 8.0 (không tính 6.5)")
    void UTC516_calculate_deviationExactly15_markInvalid() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("8"), scores("6.5", "8"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.examiners().get(0).valid()).isFalse();
        assertThat(outcome.examiners().get(0).deviation()).isEqualByComparingTo("1.5");
        assertThat(outcome.examiners().get(1).valid()).isTrue();
        assertThat(outcome.finalScore()).isEqualByComparingTo("8.0");
        assertThat(outcome.allInvalidGroup()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC517", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "5 điểm HĐ bằng nhau = 8",
            input = "advisor = 8; examiners = [6.51, 8]; council = [8, 8, 8, 8, 8]",
            returns = "PB 6.51 lệch 1.49 (< 1.5) -> hợp lệ; finalScore = round1((8 + 6.51 + 8 + 5*8) / 8) = 7.8")
    void UTC517_calculate_deviationJustBelow15_keepValid() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("8"), scores("6.51", "8"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.examiners().get(0).valid()).isTrue();
        assertThat(outcome.examiners().get(0).deviation()).isEqualByComparingTo("1.49");
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.8");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC518", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "Mọi điểm hợp lệ, TB Hội đồng = 5.2 < PASS_SCORE (5.5)",
            input = "advisor = 6; examiners = [6, 5]; council = [5, 5, 5, 5, 6]",
            returns = "councilScore = 5.2; finalScore = null (không tính điểm HPTN); result = FAILED")
    void UTC518_calculate_councilScoreBelowPass_returnFailedWithoutFinal() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("6"), scores("6", "5"), scores("5", "5", "5", "5", "6"));

        assertThat(outcome.councilScore()).isEqualByComparingTo("5.2");
        assertThat(outcome.finalScore()).isNull();
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.FAILED);
    }

    @Test
    @UnitTestCase(id = "UTC519", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "TB Hội đồng = 5.45, làm tròn HALF_UP thành 5.5 = PASS_SCORE",
            input = "advisor = 5.45; examiners = [5.45, 5.45]; council = [5.45, 5.45, 5.45, 5.45, 5.45]",
            returns = "councilScore = 5.5; result = PASSED; finalScore = 5.5")
    void UTC519_calculate_councilScoreRoundsToPass_returnPassed() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("5.45"), scores("5.45", "5.45"),
                scores("5.45", "5.45", "5.45", "5.45", "5.45"));

        assertThat(outcome.councilScore()).isEqualByComparingTo("5.5");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
        assertThat(outcome.finalScore()).isEqualByComparingTo("5.5");
    }

    @Test
    @UnitTestCase(id = "UTC520", method = "calculate", type = UnitTestCase.Type.ABNORMAL,
            precondition = "TB Hội đồng hợp lệ = 8; cả 2 điểm PB lệch >= 1.5",
            input = "advisor = 8; examiners = [5, 10]; council = [8, 8, 8, 8, 8]",
            returns = "Cả 2 PB không hợp lệ -> allInvalidGroup = EXAMINER (chặn Hoàn tất bảo vệ); councilScore = 8.0")
    void UTC520_calculate_allExaminersInvalid_flagExaminerGroup() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("8"), scores("5", "10"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.examiners()).extracting(ScoreCheck::valid).containsExactly(false, false);
        assertThat(outcome.allInvalidGroup()).isEqualTo(DefenseScoreGroup.EXAMINER);
        assertThat(outcome.councilScore()).isEqualByComparingTo("8.0");
    }

    @Test
    @UnitTestCase(id = "UTC521", method = "calculate", type = UnitTestCase.Type.ABNORMAL,
            precondition = "TB 5 điểm HĐ = 4, mọi điểm HĐ đều lệch >= 1.5",
            input = "advisor = 8; examiners = [7, 7]; council = [0, 0, 0, 10, 10]",
            returns = "Cả 5 điểm HĐ không hợp lệ -> allInvalidGroup = COUNCIL; councilScore = null; finalScore = null; result = PENDING; "
                    + "PB và GVHD chưa xét được (validForFinal = null)")
    void UTC521_calculate_allCouncilInvalid_flagCouncilGroup() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("8"), scores("7", "7"), scores("0", "0", "0", "10", "10"));

        assertThat(outcome.complete()).isTrue();
        assertThat(outcome.council()).extracting(ScoreCheck::valid).containsOnly(false);
        assertThat(outcome.allInvalidGroup()).isEqualTo(DefenseScoreGroup.COUNCIL);
        assertThat(outcome.councilScore()).isNull();
        assertThat(outcome.finalScore()).isNull();
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PENDING);
        assertThat(outcome.examiners()).extracting(ScoreCheck::valid).containsOnlyNulls();
        assertThat(outcome.advisor().valid()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC522", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Mới có 4/5 phiếu Hội đồng đã nộp",
            input = "advisor = 8; examiners = [7, 7]; council = [8, 8, 8, 8]",
            returns = "complete = false; result = PENDING; councilScore = null; finalScore = null; không đánh dấu hợp lệ / không hợp lệ")
    void UTC522_calculate_notEnoughCouncilScores_returnPending() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("8"), scores("7", "7"), scores("8", "8", "8", "8"));

        assertThat(outcome.complete()).isFalse();
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PENDING);
        assertThat(outcome.councilScore()).isNull();
        assertThat(outcome.finalScore()).isNull();
        assertThat(outcome.council()).extracting(ScoreCheck::valid).containsOnlyNulls();
    }

    @Test
    @UnitTestCase(id = "UTC523", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "HĐ và PB đều hợp lệ; TB gộp PB + HĐ hợp lệ = 54/7 ≈ 7.714",
            input = "advisor = 10; examiners = [7, 7]; council = [8, 8, 8, 8, 8]",
            returns = "GVHD 10 lệch ≈ 2.29 -> không hợp lệ, bị loại khỏi điểm HPTN; finalScore = round1(54 / 7) = 7.7")
    void UTC523_calculate_advisorInvalid_excludeFromFinal() {
        Outcome outcome = DefenseScoreCalculator.calculate(bd("10"), scores("7", "7"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.advisor().valid()).isFalse();
        assertThat(outcome.examiners()).extracting(ScoreCheck::valid).containsExactly(true, true);
        assertThat(outcome.councilScore()).isEqualByComparingTo("8.0");
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.7");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static List<BigDecimal> scores(String... values) {
        return Arrays.stream(values).map(BigDecimal::new).toList();
    }
}

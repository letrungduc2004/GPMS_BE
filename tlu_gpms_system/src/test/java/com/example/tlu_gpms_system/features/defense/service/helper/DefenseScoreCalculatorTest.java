package com.example.tlu_gpms_system.features.defense.service.helper;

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
 * Unit test lớp tính thuần Bước 14 – Pha 1b (inter_3.md): cảnh báo điểm lệch & tính điểm bảo vệ.
 * Quy tắc: lệch >= 1.5 chỉ cảnh báo, KHÔNG loại điểm; trung bình so sánh không làm tròn;
 * councilScore = round1(TB điểm HĐ đã nộp, tối thiểu 3 - ai chưa nộp coi như vắng);
 * finalScore = round1(TB mọi điểm cá nhân: GVHD (TB nếu có 2, tính là 1 điểm) + 2 GVPB + 3-5 HĐ);
 * Đạt khi councilScore >= 5.5 và finalScore >= 5.5.
 */
@ExtendWith(UtcReportExtension.class)
class DefenseScoreCalculatorTest {

    // ===== calculate =====

    @Test
    @UnitTestCase(id = "UTC515", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "Ví dụ trong inter_3.md Bước 14 – Pha 1b, 1 GVHD",
            input = "advisors = [8]; examiners = [7, 5.6]; council = [8, 8, 9, 8, 6]",
            returns = "TB HĐ = 7.8: điểm HĐ 6 lệch 1.8 -> cảnh báo, điểm 9 lệch 1.2 không cảnh báo; PB 5.6 lệch 2.2 -> cảnh báo, "
                    + "PB 7 lệch 0.8; GVHD 8 không cảnh báo; mọi điểm vẫn được tính: councilScore = 7.8, "
                    + "finalScore = round1(59.6 / 8) = 7.5; result = PASSED")
    void UTC515_calculate_exampleInSpec_keepDeviatedScores() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8"), scores("7", "5.6"), scores("8", "8", "9", "8", "6"));

        assertThat(outcome.complete()).isTrue();
        assertThat(outcome.council()).extracting(ScoreCheck::deviated).containsExactly(false, false, false, false, true);
        assertThat(outcome.council().get(4).deviation()).isEqualByComparingTo("1.8");
        assertThat(outcome.council().get(2).deviation()).isEqualByComparingTo("1.2");
        assertThat(outcome.examiners()).extracting(ScoreCheck::deviated).containsExactly(false, true);
        assertThat(outcome.examiners().get(1).deviation()).isEqualByComparingTo("2.2");
        assertThat(outcome.advisors()).extracting(ScoreCheck::deviated).containsExactly(false);
        assertThat(outcome.councilScore()).isEqualByComparingTo("7.8");
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.5");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
        assertThat(outcome.hasDeviation()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC516", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "5 điểm HĐ bằng nhau = 8",
            input = "advisors = [8]; examiners = [6.5, 8]; council = [8, 8, 8, 8, 8]",
            returns = "PB 6.5 lệch đúng 1.5 -> cảnh báo (deviated = true) nhưng vẫn tính; finalScore = round1(62.5 / 8) = 7.8")
    void UTC516_calculate_deviationExactly15_warnButKeepScore() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8"), scores("6.5", "8"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.examiners().get(0).deviated()).isTrue();
        assertThat(outcome.examiners().get(0).deviation()).isEqualByComparingTo("1.5");
        assertThat(outcome.examiners().get(1).deviated()).isFalse();
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.8");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC517", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "5 điểm HĐ bằng nhau = 8",
            input = "advisors = [8]; examiners = [6.51, 8]; council = [8, 8, 8, 8, 8]",
            returns = "PB 6.51 lệch 1.49 (< 1.5) -> không cảnh báo; hasDeviation = false; finalScore = round1(62.51 / 8) = 7.8")
    void UTC517_calculate_deviationJustBelow15_noWarning() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8"), scores("6.51", "8"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.examiners().get(0).deviated()).isFalse();
        assertThat(outcome.examiners().get(0).deviation()).isEqualByComparingTo("1.49");
        assertThat(outcome.hasDeviation()).isFalse();
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.8");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC518", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "TB Hội đồng = 5.2 < PASS_SCORE (5.5)",
            input = "advisors = [6]; examiners = [6, 5]; council = [5, 5, 5, 5, 6]",
            returns = "councilScore = 5.2; vẫn tính finalScore = round1(43 / 8) = 5.4; result = FAILED")
    void UTC518_calculate_councilScoreBelowPass_returnFailedWithFinal() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("6"), scores("6", "5"), scores("5", "5", "5", "5", "6"));

        assertThat(outcome.councilScore()).isEqualByComparingTo("5.2");
        assertThat(outcome.finalScore()).isEqualByComparingTo("5.4");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.FAILED);
    }

    @Test
    @UnitTestCase(id = "UTC519", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Mọi điểm = 5.45, làm tròn HALF_UP thành 5.5 = PASS_SCORE",
            input = "advisors = [5.45]; examiners = [5.45, 5.45]; council = [5.45, 5.45, 5.45, 5.45, 5.45]",
            returns = "councilScore = 5.5; finalScore = 5.5; result = PASSED")
    void UTC519_calculate_scoresRoundToPass_returnPassed() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("5.45"), scores("5.45", "5.45"),
                scores("5.45", "5.45", "5.45", "5.45", "5.45"));

        assertThat(outcome.councilScore()).isEqualByComparingTo("5.5");
        assertThat(outcome.finalScore()).isEqualByComparingTo("5.5");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC520", method = "calculate", type = UnitTestCase.Type.ABNORMAL,
            precondition = "TB Hội đồng = 6 (đạt) nhưng GVHD và 2 GVPB chấm thấp",
            input = "advisors = [3]; examiners = [3, 3]; council = [6, 6, 6, 6, 6]",
            returns = "councilScore = 6.0 >= 5.5 nhưng finalScore = round1(39 / 8) = 4.9 < 5.5 -> result = FAILED; "
                    + "2 PB và GVHD bị cảnh báo lệch")
    void UTC520_calculate_finalScoreBelowPass_returnFailed() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("3"), scores("3", "3"), scores("6", "6", "6", "6", "6"));

        assertThat(outcome.councilScore()).isEqualByComparingTo("6.0");
        assertThat(outcome.finalScore()).isEqualByComparingTo("4.9");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.FAILED);
        assertThat(outcome.examiners()).extracting(ScoreCheck::deviated).containsExactly(true, true);
        assertThat(outcome.advisors()).extracting(ScoreCheck::deviated).containsExactly(true);
    }

    @Test
    @UnitTestCase(id = "UTC521", method = "calculate", type = UnitTestCase.Type.ABNORMAL,
            precondition = "TB 5 điểm HĐ = 4, mọi điểm HĐ đều lệch >= 1.5",
            input = "advisors = [8]; examiners = [7, 7]; council = [0, 0, 0, 10, 10]",
            returns = "Cả 5 điểm HĐ bị cảnh báo nhưng vẫn tính: councilScore = 4.0; finalScore = round1(42 / 8) = 5.3; "
                    + "result = FAILED; hasDeviation = true")
    void UTC521_calculate_allCouncilDeviated_stillCalculate() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8"), scores("7", "7"), scores("0", "0", "0", "10", "10"));

        assertThat(outcome.complete()).isTrue();
        assertThat(outcome.council()).extracting(ScoreCheck::deviated).containsOnly(true);
        assertThat(outcome.councilScore()).isEqualByComparingTo("4.0");
        assertThat(outcome.finalScore()).isEqualByComparingTo("5.3");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.FAILED);
        assertThat(outcome.hasDeviation()).isTrue();
    }

    @Test
    @UnitTestCase(id = "UTC522", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "1 thành viên Hội đồng vắng (chưa nộp phiếu), 4/5 phiếu Hội đồng đã nộp",
            input = "advisors = [8]; examiners = [7, 7]; council = [8, 8, 8, 8]",
            returns = "Tính trên 7 điểm: councilScore = 8.0; finalScore = round1(54 / 7) = 7.7; result = PASSED")
    void UTC522_calculate_oneCouncilMemberAbsent_countSevenScores() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8"), scores("7", "7"), scores("8", "8", "8", "8"));

        assertThat(outcome.complete()).isTrue();
        assertThat(outcome.councilScore()).isEqualByComparingTo("8.0");
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.7");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC636", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Mới có 2 phiếu Hội đồng đã nộp (dưới tối thiểu 3)",
            input = "advisors = [8]; examiners = [7, 7]; council = [8, 8]",
            returns = "complete = false; result = PENDING; councilScore = null; finalScore = null; chưa xét lệch (deviated = null)")
    void UTC636_calculate_belowMinCouncilScores_returnPending() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8"), scores("7", "7"), scores("8", "8"));

        assertThat(outcome.complete()).isFalse();
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PENDING);
        assertThat(outcome.councilScore()).isNull();
        assertThat(outcome.finalScore()).isNull();
        assertThat(outcome.council()).extracting(ScoreCheck::deviated).containsOnlyNulls();
        assertThat(outcome.hasDeviation()).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC523", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "TB gộp PB + HĐ = 54/7 ≈ 7.714",
            input = "advisors = [10]; examiners = [7, 7]; council = [8, 8, 8, 8, 8]",
            returns = "GVHD 10 lệch ≈ 2.29 -> cảnh báo nhưng vẫn tính; finalScore = round1(64 / 8) = 8.0")
    void UTC523_calculate_advisorDeviated_stillIncludedInFinal() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("10"), scores("7", "7"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.advisors().get(0).deviated()).isTrue();
        assertThat(outcome.examiners()).extracting(ScoreCheck::deviated).containsExactly(false, false);
        assertThat(outcome.councilScore()).isEqualByComparingTo("8.0");
        assertThat(outcome.finalScore()).isEqualByComparingTo("8.0");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC634", method = "calculate", type = UnitTestCase.Type.NORMAL,
            precondition = "Đề tài có GVHD chính và GV đồng hướng dẫn (2 phiếu ADVISOR)",
            input = "advisors = [8, 6]; examiners = [7, 7]; council = [8, 8, 8, 8, 8]",
            returns = "Điểm GVHD = TB(8, 6) = 7, tính là 1 điểm -> 8 điểm cá nhân: finalScore = round1(61 / 8) = 7.6; "
                    + "GVHD TB 7 lệch ≈ 0.71 so với TB PB + HĐ -> 2 phiếu GVHD đều không cảnh báo")
    void UTC634_calculate_twoAdvisors_averageAsOneScore() {
        Outcome outcome = DefenseScoreCalculator.calculate(scores("8", "6"), scores("7", "7"), scores("8", "8", "8", "8", "8"));

        assertThat(outcome.complete()).isTrue();
        assertThat(outcome.advisors()).extracting(ScoreCheck::deviated).containsExactly(false, false);
        assertThat(outcome.advisors().get(0).deviation()).isEqualByComparingTo(outcome.advisors().get(1).deviation());
        assertThat(outcome.finalScore()).isEqualByComparingTo("7.6");
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PASSED);
    }

    @Test
    @UnitTestCase(id = "UTC635", method = "calculate", type = UnitTestCase.Type.BOUNDARY,
            precondition = "Đề tài có 2 GVHD, GV đồng hướng dẫn chưa nộp phiếu",
            input = "advisors = [8, null]; examiners = [7, 7]; council = [8, 8, 8, 8, 8]",
            returns = "complete = false; result = PENDING; finalScore = null")
    void UTC635_calculate_coAdvisorNotSubmitted_returnPending() {
        Outcome outcome = DefenseScoreCalculator.calculate(Arrays.asList(bd("8"), null), scores("7", "7"),
                scores("8", "8", "8", "8", "8"));

        assertThat(outcome.complete()).isFalse();
        assertThat(outcome.result()).isEqualTo(DefenseScoreResult.PENDING);
        assertThat(outcome.finalScore()).isNull();
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static List<BigDecimal> scores(String... values) {
        return Arrays.stream(values).map(BigDecimal::new).toList();
    }
}

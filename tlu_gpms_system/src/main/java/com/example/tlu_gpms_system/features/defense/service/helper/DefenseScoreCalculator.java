package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreGroup;
import com.example.tlu_gpms_system.features.defense.enums.DefenseScoreResult;
import com.example.tlu_gpms_system.features.score_config.constant.ScoreConstants;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * BƯỚC 14 – Pha 1b: Xác định điểm không hợp lệ & tính điểm bảo vệ (QĐ1305 – Điều 9, inter_3.md).
 *
 * Lớp tính toán thuần (không phụ thuộc Spring / DB):
 * - Đầu vào: điểm GVHD, 2 điểm GVPB, 5 điểm Hội đồng (điểm cá nhân, KHÔNG làm tròn).
 * - Xét theo thứ tự: Bước 1 Hội đồng -> Bước 2 Phản biện -> Bước 3 Hướng dẫn; bước sau dùng kết quả đã loại của bước trước.
 * - Điểm không hợp lệ khi |điểm - trung bình so sánh| >= 1.5; trung bình so sánh KHÔNG làm tròn.
 * - councilScore = round1(TB điểm HĐ hợp lệ); finalScore = round1(TB mọi điểm cá nhân hợp lệ), chỉ khi councilScore >= PASS_SCORE.
 */
public final class DefenseScoreCalculator {

    public static final int EXAMINER_COUNT = 2;
    public static final int COUNCIL_COUNT = 5;

    // Độ chính xác khi chia trung bình (không làm tròn về 1 chữ số)
    private static final MathContext AVG_CONTEXT = MathContext.DECIMAL128;

    private DefenseScoreCalculator() {
    }

    /**
     * @param advisor   điểm phiếu ADVISOR đã nộp (null = chưa có)
     * @param examiners điểm 2 phiếu EXAMINER đã nộp (theo thứ tự GVPB 1, 2)
     * @param council   điểm 5 phiếu COUNCIL đã nộp (thứ tự tùy ý, kết quả giữ đúng thứ tự)
     */
    public static Outcome calculate(BigDecimal advisor, List<BigDecimal> examiners, List<BigDecimal> council) {
        List<BigDecimal> exams = examiners != null ? examiners : Collections.emptyList();
        List<BigDecimal> members = council != null ? council : Collections.emptyList();
        if (advisor == null
                || exams.size() != EXAMINER_COUNT || exams.stream().anyMatch(Objects::isNull)
                || members.size() != COUNCIL_COUNT || members.stream().anyMatch(Objects::isNull)) {
            return Outcome.pending(advisor, exams, members);
        }

        // Bước 1: điểm Hội đồng so với trung bình cả 5 điểm
        BigDecimal avgCouncilAll = average(members);
        List<ScoreCheck> councilChecks = check(members, avgCouncilAll);
        List<BigDecimal> validCouncil = validScores(councilChecks);

        if (validCouncil.isEmpty()) {
            // Nhóm Hội đồng bị loại hết: không còn trung bình để xét tiếp Bước 2, 3
            return new Outcome(true, unchecked(advisor), uncheckedList(exams), councilChecks,
                    null, null, DefenseScoreResult.PENDING, DefenseScoreGroup.COUNCIL);
        }

        // Bước 2: điểm phản biện so với trung bình điểm Hội đồng hợp lệ
        BigDecimal avgCouncilValid = average(validCouncil);
        List<ScoreCheck> examinerChecks = check(exams, avgCouncilValid);
        List<BigDecimal> validExaminer = validScores(examinerChecks);

        // Bước 3: điểm GVHD so với trung bình gộp từng điểm cá nhân hợp lệ của GVPB và Hội đồng
        List<BigDecimal> reviewPool = new ArrayList<>(validExaminer);
        reviewPool.addAll(validCouncil);
        BigDecimal avgReviewValid = average(reviewPool);
        ScoreCheck advisorCheck = check(advisor, avgReviewValid);

        DefenseScoreGroup allInvalidGroup = validExaminer.isEmpty() ? DefenseScoreGroup.EXAMINER : null;

        BigDecimal councilScore = ScoreConstants.round1(avgCouncilValid);
        if (!ScoreConstants.isPassed(councilScore)) {
            // Điểm TB Hội đồng dưới điểm đạt: không tính điểm HPTN
            return new Outcome(true, advisorCheck, examinerChecks, councilChecks,
                    councilScore, null, DefenseScoreResult.FAILED, allInvalidGroup);
        }

        // Điểm HPTN: trung bình cộng TẤT CẢ điểm cá nhân còn hợp lệ (không lấy trung bình 3 đầu điểm)
        List<BigDecimal> finalPool = new ArrayList<>();
        if (Boolean.TRUE.equals(advisorCheck.valid())) {
            finalPool.add(advisor);
        }
        finalPool.addAll(validExaminer);
        finalPool.addAll(validCouncil);
        BigDecimal finalScore = ScoreConstants.round1(average(finalPool));

        return new Outcome(true, advisorCheck, examinerChecks, councilChecks,
                councilScore, finalScore, DefenseScoreResult.PASSED, allInvalidGroup);
    }

    // Trung bình cộng, không làm tròn về 1 chữ số
    static BigDecimal average(List<BigDecimal> values) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : values) {
            sum = sum.add(v);
        }
        return sum.divide(BigDecimal.valueOf(values.size()), AVG_CONTEXT);
    }

    private static List<ScoreCheck> check(List<BigDecimal> scores, BigDecimal average) {
        List<ScoreCheck> result = new ArrayList<>(scores.size());
        for (BigDecimal score : scores) {
            result.add(check(score, average));
        }
        return result;
    }

    private static ScoreCheck check(BigDecimal score, BigDecimal average) {
        BigDecimal deviation = score.subtract(average).abs();
        // Lệch đúng bằng 1.5 cũng là không hợp lệ
        boolean valid = deviation.compareTo(ScoreConstants.INVALID_DEVIATION) < 0;
        return new ScoreCheck(score, valid, deviation);
    }

    private static List<BigDecimal> validScores(List<ScoreCheck> checks) {
        return checks.stream()
                .filter(c -> Boolean.TRUE.equals(c.valid()))
                .map(ScoreCheck::score)
                .toList();
    }

    private static ScoreCheck unchecked(BigDecimal score) {
        return new ScoreCheck(score, null, null);
    }

    private static List<ScoreCheck> uncheckedList(List<BigDecimal> scores) {
        return scores.stream().map(DefenseScoreCalculator::unchecked).toList();
    }

    /**
     * Kết quả xét 1 điểm cá nhân. valid / deviation = null: chưa xét được.
     * Value object nội bộ, không trả thẳng ra API.
     */
    public record ScoreCheck(BigDecimal score, Boolean valid, BigDecimal deviation) {
    }

    /**
     * Kết quả xét điểm của 1 sinh viên. Value object nội bộ, không trả thẳng ra API.
     *
     * @param complete        đã đủ dữ liệu (1 GVHD + 2 GVPB + 5 HĐ) để chạy Pha 1b
     * @param allInvalidGroup nhóm bị loại hết điểm (COUNCIL / EXAMINER), null = không có -> chặn "Hoàn tất bảo vệ"
     */
    public record Outcome(boolean complete,
                          ScoreCheck advisor,
                          List<ScoreCheck> examiners,
                          List<ScoreCheck> council,
                          BigDecimal councilScore,
                          BigDecimal finalScore,
                          DefenseScoreResult result,
                          DefenseScoreGroup allInvalidGroup) {

        static Outcome pending(BigDecimal advisor, List<BigDecimal> examiners, List<BigDecimal> council) {
            return new Outcome(false,
                    advisor != null ? unchecked(advisor) : null,
                    examiners.stream().filter(Objects::nonNull).map(DefenseScoreCalculator::unchecked).toList(),
                    council.stream().filter(Objects::nonNull).map(DefenseScoreCalculator::unchecked).toList(),
                    null, null, DefenseScoreResult.PENDING, null);
        }
    }
}

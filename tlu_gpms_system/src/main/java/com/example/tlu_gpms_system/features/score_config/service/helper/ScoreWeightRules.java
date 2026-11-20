package com.example.tlu_gpms_system.features.score_config.service.helper;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;

import java.math.BigDecimal;

/**
 * Quy tắc giá trị trọng số 3 đầu điểm (Hướng dẫn / Phản biện / Hội đồng), tính theo %:
 * - mỗi trọng số > 0 và <= 100, tối đa 2 chữ số thập phân;
 * - tổng 3 trọng số đúng bằng 100.
 */
public final class ScoreWeightRules {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int MAX_SCALE = 2;

    private ScoreWeightRules() {
    }

    // Một trọng số hợp lệ: > 0, <= 100, tối đa 2 chữ số thập phân (5.50 vẫn hợp lệ vì bỏ số 0 thừa trước khi xét)
    public static boolean isValidWeight(BigDecimal weight) {
        return weight != null
                && weight.signum() > 0
                && weight.compareTo(HUNDRED) <= 0
                && weight.stripTrailingZeros().scale() <= MAX_SCALE;
    }

    // Tổng 3 trọng số đúng 100 (so sánh giá trị, không so scale)
    public static boolean isTotalValid(BigDecimal advisorWeight, BigDecimal examinerWeight, BigDecimal councilWeight) {
        return advisorWeight.add(examinerWeight).add(councilWeight).compareTo(HUNDRED) == 0;
    }

    // Kiểm tra cả 3 trọng số, ném lỗi đầu tiên gặp phải
    public static void validate(BigDecimal advisorWeight, BigDecimal examinerWeight, BigDecimal councilWeight) {
        if (advisorWeight == null || examinerWeight == null || councilWeight == null) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_NULL);
        }
        if (!isValidWeight(advisorWeight) || !isValidWeight(examinerWeight) || !isValidWeight(councilWeight)) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_INVALID);
        }
        if (!isTotalValid(advisorWeight, examinerWeight, councilWeight)) {
            throw new AppException(ErrorCode.SCORE_WEIGHT_TOTAL_INVALID);
        }
    }
}

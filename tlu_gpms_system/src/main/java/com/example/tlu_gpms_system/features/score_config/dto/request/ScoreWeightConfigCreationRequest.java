package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

/**
 * Tạo cấu hình trọng số Nháp. Trọng số tính theo %: mỗi đầu điểm > 0, tối đa 2 chữ số thập phân,
 * tổng 3 đầu điểm = 100 (Service kiểm tra).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScoreWeightConfigCreationRequest {

    @NotBlank(message = "SCORE_WEIGHT_CONFIG_NAME_EMPTY")
    @Size(max = 255, message = "SCORE_WEIGHT_CONFIG_NAME_TOO_LONG")
    String name;

    // Trọng số điểm Hướng dẫn (%)
    @NotNull(message = "SCORE_WEIGHT_NULL")
    BigDecimal advisorWeight;

    // Trọng số điểm Phản biện (%)
    @NotNull(message = "SCORE_WEIGHT_NULL")
    BigDecimal examinerWeight;

    // Trọng số điểm Hội đồng (%)
    @NotNull(message = "SCORE_WEIGHT_NULL")
    BigDecimal councilWeight;
}

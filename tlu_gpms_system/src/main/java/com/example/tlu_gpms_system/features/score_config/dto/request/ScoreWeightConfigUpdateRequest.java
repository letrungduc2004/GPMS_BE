package com.example.tlu_gpms_system.features.score_config.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

/**
 * Sửa tên và trọng số của cấu hình. version là phiên bản FE đang giữ (lấy từ API chi tiết):
 * khác phiên bản hiện tại thì báo 409, không ghi đè thay đổi của người khác.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScoreWeightConfigUpdateRequest {

    @NotBlank(message = "SCORE_WEIGHT_CONFIG_NAME_EMPTY")
    @Size(max = 255, message = "SCORE_WEIGHT_CONFIG_NAME_TOO_LONG")
    String name;

    @NotNull(message = "SCORE_WEIGHT_NULL")
    BigDecimal advisorWeight;

    @NotNull(message = "SCORE_WEIGHT_NULL")
    BigDecimal examinerWeight;

    @NotNull(message = "SCORE_WEIGHT_NULL")
    BigDecimal councilWeight;

    @NotNull(message = "SCORE_WEIGHT_CONFIG_VERSION_NULL")
    Long version;
}

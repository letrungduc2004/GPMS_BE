package com.example.tlu_gpms_system.features.grade_capstone.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

/**
 * Hạn chấm phiếu (mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI của học kỳ). open = thời điểm hiện tại nằm trong [startDate, endDate].
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GradingDeadlineResponse {
    LocalDateTime startDate;
    LocalDateTime endDate;
    Boolean open;
}

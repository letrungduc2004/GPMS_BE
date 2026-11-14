package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record BatchCreateCouncilRequest(
    @NotNull(message = "Học kỳ không được để trống")
    Object semesterId,

    @NotNull(message = "Ngành không được để trống")
    Object majorId,

    @NotNull(message = "Số lượng hội đồng không được để trống")
    @Min(value = 1, message = "Số lượng hội đồng tối thiểu là 1")
    @Max(value = 20, message = "Số lượng hội đồng tạo tối đa là 20")
    Integer quantity,

    @NotNull(message = "Thời gian bắt đầu bảo vệ không được để trống")
    LocalDateTime defenseStartTime,

    @NotNull(message = "Thời gian kết thúc bảo vệ không được để trống")
    LocalDateTime defenseEndTime
) {
    public String getSemesterIdStr() {
        return semesterId != null ? semesterId.toString() : null;
    }

    public String getMajorIdStr() {
        return majorId != null ? majorId.toString() : null;
    }
}

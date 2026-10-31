package com.example.tlu_gpms_system.features.advisor.dto.request;

import jakarta.validation.constraints.Min;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UpdateAdvisorQuotaRequest {

    @Min(value = 0, message = "Số lượng sinh viên tối đa phải lớn hơn hoặc bằng 0")
    Integer maxStudents;
}


package com.example.tlu_gpms_system.features.registration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class UpdateAdvisorRegistrationRequest {
    @NotNull
    private UUID semesterPublicId;

    @NotNull
    private UUID teacherPublicId;

    @Size(max = 500)
    private String topicName;
}

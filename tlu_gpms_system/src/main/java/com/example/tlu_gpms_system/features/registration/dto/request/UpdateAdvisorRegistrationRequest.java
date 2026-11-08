package com.example.tlu_gpms_system.features.registration.dto.request;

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

    @NotNull(message = "SEMESTER_PUBLIC_ID_REQUIRED")
    private UUID semesterPublicId;

    @NotNull(message = "TEACHER_PUBLIC_ID_REQUIRED")
    private UUID teacherPublicId;

    @Size(
            max = 500,
            message = "ADVISOR_TOPIC_NAME_TOO_LONG"
    )
    private String topicName;
}
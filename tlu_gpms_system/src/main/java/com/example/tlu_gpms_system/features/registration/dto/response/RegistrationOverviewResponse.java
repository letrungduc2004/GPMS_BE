package com.example.tlu_gpms_system.features.registration.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record RegistrationOverviewResponse(
        UUID semesterPublicId,
        String mentorName,
        String topicName,
        String deadlineName,
        LocalDateTime deadlineStartDate,
        LocalDateTime deadlineEndDate,
        Boolean deadlineActive,
        String deadlineStatus
) {
}
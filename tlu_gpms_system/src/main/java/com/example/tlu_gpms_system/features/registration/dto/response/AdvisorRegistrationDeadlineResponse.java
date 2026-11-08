package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class AdvisorRegistrationDeadlineResponse {

    private UUID semesterPublicId;

    private String name;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Boolean isActive;

    private String status;
}
package com.example.tlu_gpms_system.features.defense.dto.request;

import java.time.LocalDateTime;

public record UpdateCouncilRequest(
    String location,
    LocalDateTime defenseStartTime,
    LocalDateTime defenseEndTime
) {}

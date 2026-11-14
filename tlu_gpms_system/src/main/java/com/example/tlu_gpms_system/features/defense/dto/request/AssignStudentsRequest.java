package com.example.tlu_gpms_system.features.defense.dto.request;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record AssignStudentsRequest(
    @NotEmpty(message = "Danh sách đề tài sinh viên không được để trống")
    List<UUID> thesisTopicPublicIds
) {}

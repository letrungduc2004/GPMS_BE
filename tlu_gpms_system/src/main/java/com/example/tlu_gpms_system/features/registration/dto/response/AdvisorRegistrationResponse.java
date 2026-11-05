package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class AdvisorRegistrationResponse {

    private UUID registrationPublicId;
    private UUID studentPublicId;
    private UUID semesterPublicId;
    private UUID teacherPublicId;

    private String studentCode;
    private String studentName;
    private String majorName; // Tên ngành của sinh viên

    private String teacherCode;
    private String teacherName;
    private String topicName;

    private String status;
    private String statusDescription;

    private LocalDateTime submittedAt;
    private LocalDateTime processedAt;
}
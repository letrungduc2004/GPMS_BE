package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.Builder;
import lombok.Getter;
import java.util.UUID;

@Getter
@Builder
public class AvailableAdvisorResponse {

    private UUID teacherPublicId;
    private String teacherCode;
    private String teacherName;
    private String academicTitle;
    private String organization;
    private String majorName;
    private Integer maxStudents;
    private Long occupiedStudents;
    private Long remainingSlots;

    // Số đơn đăng ký đang chờ giảng viên duyệt
    private Long pendingCount;
}
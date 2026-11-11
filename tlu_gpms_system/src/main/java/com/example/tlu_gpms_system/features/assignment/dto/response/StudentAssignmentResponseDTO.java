package com.example.tlu_gpms_system.features.assignment.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.UUID;

/**
 * DTO trả về thông tin sinh viên/đề tài và trạng thái phân công GVHD, GVNX.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentAssignmentResponseDTO {

    Long studentId;

    UUID studentPublicId;

    String studentCode;

    String studentName;

    String className;

    String majorName;

    Long topicId;

    UUID topicPublicId;

    String topicTitle;

    Long supervisorId;

    UUID supervisorPublicId;

    String supervisorName;

    Long coSupervisorId;

    UUID coSupervisorPublicId;

    String coSupervisorName;

    Long commentingLecturerId;

    UUID commentingLecturerPublicId;

    String commentingLecturerName;

    Boolean isSupervisorConflict;
}


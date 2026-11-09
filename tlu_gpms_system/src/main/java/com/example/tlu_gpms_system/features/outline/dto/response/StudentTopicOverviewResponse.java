package com.example.tlu_gpms_system.features.outline.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentTopicOverviewResponse {

    UUID topicPublicId;
    String officialName;
    String provisionalName;

    String currentStage;
    String currentStageDescription;

    String status;
    String disqualificationReason;

    UUID lecturerPublicId;
    String lecturerName;

    UUID coLecturerPublicId;
    String coLecturerName;

    List<TopicTitleHistoryResponse> histories;
}


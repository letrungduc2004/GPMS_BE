package com.example.tlu_gpms_system.features.registration.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherAdvisorRegistrationListResponse {

    private List<AdvisorRegistrationResponse> registrations;
    private long pendingCount;
    private long approvedCount;
    private long rejectedCount;
    private long totalCount;
}

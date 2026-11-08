package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationDeadlineResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.TeacherAdvisorRegistrationListResponse;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.service.TeacherAdvisorRegistrationService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/teacher/advisor-registrations")
@RequiredArgsConstructor
public class TeacherAdvisorRegistrationController {

    private final TeacherAdvisorRegistrationService registrationService;

    // Lấy danh sách đơn đăng ký theo học kỳ và trạng thái
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public TeacherAdvisorRegistrationListResponse getAllRegistrations(
            @RequestParam UUID semesterPublicId,
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(required = false) String keyword
    ) {
        return registrationService.getAllRegistrations(
                semesterPublicId,
                status,
                keyword
        );
    }

    // Xem chi tiết đơn đăng ký
    @GetMapping("/{publicId}")
    @ResponseStatus(HttpStatus.OK)
    public AdvisorRegistrationResponse getRegistrationDetail(
            @PathVariable UUID publicId
    ) {
        return registrationService.getRegistrationDetail(publicId);
    }

    // Duyệt đơn đăng ký
    @PatchMapping("/{publicId}/approve")
    @ResponseStatus(HttpStatus.OK)
    public AdvisorRegistrationResponse approveRegistration(
            @PathVariable UUID publicId
    ) {
        return registrationService.approveRegistration(publicId);
    }

    // Từ chối đơn đăng ký
    @PatchMapping("/{publicId}/reject")
    @ResponseStatus(HttpStatus.OK)
    public AdvisorRegistrationResponse rejectRegistration(
            @PathVariable UUID publicId
    ) {
        return registrationService.rejectRegistration(publicId);
    }

    // Lấy deadline đăng ký GVHD theo học kỳ
    @GetMapping("/deadline")
    @ResponseStatus(HttpStatus.OK)
    public AdvisorRegistrationDeadlineResponse getRegistrationDeadline(
            @RequestParam UUID semesterPublicId
    ) {
        return registrationService.getRegistrationDeadline(semesterPublicId);
    }
}
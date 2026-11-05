
package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.features.registration.dto.response.RegistrationOverviewResponse;
import com.example.tlu_gpms_system.features.registration.dto.request.SubmitAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.request.UpdateAdvisorRegistrationRequest;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorRegistrationResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.AvailableAdvisorResponse;
import com.example.tlu_gpms_system.features.registration.service.AdvisorRegistrationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/student/advisor-registrations")
@RequiredArgsConstructor
public class AdvisorRegistrationController {

    private final AdvisorRegistrationService advisorRegistrationService;

    // =========================================================
    // 1. LẤY LỊCH SỬ ĐĂNG KÝ GVHD THEO HỌC KỲ
    // GET /api/student/advisor-registrations?semesterPublicId={uuid}
    // =========================================================

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<AdvisorRegistrationResponse> getHistory(
            @RequestParam UUID semesterPublicId) {

        return advisorRegistrationService.getRegistrationHistory(
                semesterPublicId
        );
    }

    // =========================================================
    // 2. LẤY ĐƠN ĐĂNG KÝ MỚI NHẤT TRONG HỌC KỲ HIỆN TẠI
    // GET /api/student/advisor-registrations/current
    // =========================================================

    @GetMapping("/current")
    @ResponseStatus(HttpStatus.OK)
    public AdvisorRegistrationResponse getCurrent() {

        return advisorRegistrationService.getCurrentRegistration();
    }

    // =========================================================
    // 3. LẤY DANH SÁCH GIẢNG VIÊN CÓ THỂ ĐĂNG KÝ
    // GET /api/student/advisor-registrations/advisors?semesterPublicId={uuid}
    // =========================================================

    @GetMapping("/advisors")
    @ResponseStatus(HttpStatus.OK)
    public List<AvailableAdvisorResponse> getAvailableAdvisors(
            @RequestParam UUID semesterPublicId) {

        return advisorRegistrationService.getAvailableAdvisors(
                semesterPublicId
        );
    }

    // =========================================================
    // 4. TẠO ĐƠN ĐĂNG KÝ GVHD
    // POST /api/student/advisor-registrations
    // =========================================================

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdvisorRegistrationResponse submit(
            @Valid @RequestBody SubmitAdvisorRegistrationRequest request) {

        return advisorRegistrationService.submit(request);
    }

    // =========================================================
    // 5. CẬP NHẬT ĐƠN ĐĂNG KÝ GVHD
    // PUT /api/student/advisor-registrations
    // =========================================================

    @PutMapping
    @ResponseStatus(HttpStatus.OK)
    public AdvisorRegistrationResponse update(
            @Valid @RequestBody UpdateAdvisorRegistrationRequest request) {

        return advisorRegistrationService.update(request);
    }

    @GetMapping("/overview")
    public RegistrationOverviewResponse getRegistrationOverview(
            @RequestParam UUID semesterPublicId
    ) {
        return advisorRegistrationService.getRegistrationOverview(semesterPublicId);
    }
}

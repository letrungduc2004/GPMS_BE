package com.example.tlu_gpms_system.features.advisor.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class AdvisorController {

    private final AdvisorService advisorService;

    // Cách 1: Chọn thủ công danh sách GVHD
    @PostMapping({"/semesters/{semesterId}/advisors", "/semester/{semesterId}/advisors"})
    public APIResponse<Void> assignAdvisors(
            @PathVariable("semesterId") String semesterId,
            @RequestBody @Valid AssignAdvisorsRequest request
    ) {
        advisorService.assignAdvisors(semesterId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cấu hình danh sách giáo viên hướng dẫn thành công")
                .build();
    }

    // Cách 2: Import file Excel danh sách GVHD
    @PostMapping(value = {"/semesters/{semesterId}/advisors/import-excel", "/semester/{semesterId}/advisors/import-excel"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<TeacherImportResponse> importAdvisorsExcel(
            @PathVariable("semesterId") String semesterId,
            @RequestParam("file") MultipartFile file
    ) {
        TeacherImportResponse response = advisorService.importAdvisorsExcel(semesterId, file);
        return APIResponse.<TeacherImportResponse>builder()
                .code(1000)
                .message("Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất")
                .data(response)
                .build();
    }
}

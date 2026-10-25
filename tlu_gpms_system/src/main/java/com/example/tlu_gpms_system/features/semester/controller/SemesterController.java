package com.example.tlu_gpms_system.features.semester.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/semesters", "/api/v1/semester", "/semester", "/semesters"})
@RequiredArgsConstructor
public class SemesterController {

    private final SemesterService semesterService;

    @GetMapping
    public APIResponse<PageResponse<SemesterResponse>> getAll(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sortBy", defaultValue = "startDate") String sortBy,
            @RequestParam(name = "sortDir", defaultValue = "DESC") String sortDir
    ) {
        String validSortBy = switch (sortBy) {
            case "name" -> "name";
            case "endDate" -> "endDate";
            case "status" -> "status";
            case "createdAt" -> "createdAt";
            case "id" -> "id";
            default -> "startDate";
        };
        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, validSortBy));

        return APIResponse.<PageResponse<SemesterResponse>>builder()
                .code(1000)
                .data(semesterService.getAll(keyword, status, pageable))
                .build();
    }

    @GetMapping("/current")
    public APIResponse<SemesterResponse> getCurrent() {
        return APIResponse.<SemesterResponse>builder()
                .code(1000)
                .data(semesterService.getCurrentSemester())
                .build();
    }

    @GetMapping("/config")
    public APIResponse<SemesterConfigResponse> getConfig() {
        return APIResponse.<SemesterConfigResponse>builder()
                .code(1000)
                .data(semesterService.getSemesterConfig())
                .build();
    }

    @PutMapping("/config")
    public APIResponse<SemesterConfigResponse> updateConfig(
            @RequestBody @Valid SemesterConfigRequest request
    ) {
        return APIResponse.<SemesterConfigResponse>builder()
                .code(1000)
                .message("Cập nhật khung thời gian học kỳ thành công, các năm học tiếp theo sẽ tự động áp dụng")
                .data(semesterService.updateSemesterConfig(request))
                .build();
    }

    @GetMapping("/{id:[0-9a-fA-F\\-]{36}}")
    public APIResponse<SemesterResponse> getById(@PathVariable("id") UUID id) {
        return APIResponse.<SemesterResponse>builder()
                .code(1000)
                .data(semesterService.getByPublicId(id))
                .build();
    }

    @PutMapping("/{id:[0-9a-fA-F\\-]{36}}")
    public APIResponse<Void> update(
            @PathVariable("id") UUID id,
            @RequestBody @Valid SemesterRequest request
    ) {
        semesterService.update(id, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật thời gian học kỳ thành công")
                .build();
    }

    @PostMapping("/sync")
    public APIResponse<Void> sync() {
        semesterService.autoSyncSemesters();
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Đồng bộ học kỳ thành công")
                .build();
    }
}

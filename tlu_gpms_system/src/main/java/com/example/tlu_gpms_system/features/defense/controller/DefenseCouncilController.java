package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/defense-councils")
@RequiredArgsConstructor
public class DefenseCouncilController {

    private final DefenseCouncilService councilService;

    /**
     * 1. Lấy toàn bộ dữ liệu tổng quan (Tab 1 + badge Tab 2 & Tab 3)
     */
    @GetMapping
    public APIResponse<CouncilOverviewResponse> getOverview(
            @RequestParam String semesterId,
            @RequestParam String majorId) {
        return APIResponse.<CouncilOverviewResponse>builder()
                .code(1000)
                .message("Lấy tổng quan hội đồng bảo vệ thành công")
                .data(councilService.getCouncilOverview(semesterId, majorId))
                .build();
    }

    /**
     * 2. Modal "Tạo hội đồng": Tạo hàng loạt theo số lượng & sinh mã tự động
     */
    @PostMapping("/batch")
    public APIResponse<List<DefenseCouncilResponse>> batchCreate(
            @Valid @RequestBody BatchCreateCouncilRequest request,
            @AuthenticationPrincipal Long currentAccountId) {
        return APIResponse.<List<DefenseCouncilResponse>>builder()
                .code(1000)
                .message("Tạo danh sách hội đồng bảo vệ thành công")
                .data(councilService.batchCreateCouncils(request, currentAccountId))
                .build();
    }

    /**
     * 3. Tab 1: Cập nhật phòng hoặc ngày giờ bảo vệ trực tiếp trên bảng
     */
    @PatchMapping("/{councilPublicId}")
    public APIResponse<DefenseCouncilResponse> updateCouncil(
            @PathVariable UUID councilPublicId,
            @RequestBody UpdateCouncilRequest request) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Cập nhật hội đồng bảo vệ thành công")
                .data(councilService.updateCouncil(councilPublicId, request))
                .build();
    }

    /**
     * 4. Tab 2: Lấy danh sách giảng viên (Hỗ trợ lọc Trong BM / Ngoài BM / Ngoài trường & Tìm kiếm)
     */
    @GetMapping("/teachers")
    public APIResponse<List<TeacherCandidateResponse>> getCandidateTeachers(
            @RequestParam String semesterId,
            @RequestParam String majorId,
            @RequestParam(defaultValue = "ALL") String scope,
            @RequestParam(defaultValue = "false") boolean assignedOnly,
            @RequestParam(required = false) String keyword) {
        return APIResponse.<List<TeacherCandidateResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giảng viên thành công")
                .data(councilService.getCandidateTeachers(semesterId, majorId, scope, assignedOnly, keyword))
                .build();
    }

    /**
     * 5. Tab 2: Lưu phân công thành viên hội đồng (Chủ tịch, Thư ký, Ủy viên)
     */
    @PutMapping("/{councilPublicId}/members")
    public APIResponse<DefenseCouncilResponse> assignMembers(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody AssignCouncilMembersRequest request) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Phân công thành viên hội đồng thành công")
                .data(councilService.assignCouncilMembers(councilPublicId, request))
                .build();
    }

    /**
     * 6. Tab 3: Lấy danh sách sinh viên đủ điều kiện (STAGE_4_REPORT_APPROVED & không đình chỉ)
     */
    @GetMapping("/students")
    public APIResponse<Page<EligibleStudentTopicResponse>> getEligibleStudents(
            @RequestParam String semesterId,
            @RequestParam String majorId,
            @RequestParam(defaultValue = "false") boolean assigned,
            Pageable pageable) {
        return APIResponse.<Page<EligibleStudentTopicResponse>>builder()
                .code(1000)
                .message("Lấy danh sách sinh viên đủ điều kiện thành công")
                .data(councilService.getEligibleStudents(semesterId, majorId, assigned, pageable))
                .build();
    }

    /**
     * 7. Tab 3: Gán danh sách sinh viên vào hội đồng
     */
    @PostMapping("/{councilPublicId}/assignments")
    public APIResponse<DefenseCouncilResponse> assignStudents(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody AssignStudentsRequest request,
            @AuthenticationPrincipal Long currentAccountId) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Gán đề tài sinh viên vào hội đồng thành công")
                .data(councilService.assignStudentsToCouncil(councilPublicId, request, currentAccountId))
                .build();
    }

    /**
     * 8. Tab 3: Gỡ sinh viên khỏi hội đồng
     */
    @DeleteMapping("/{councilPublicId}/assignments/{assignmentPublicId}")
    public APIResponse<Void> removeStudentAssignment(
            @PathVariable UUID councilPublicId,
            @PathVariable UUID assignmentPublicId) {
        councilService.removeStudentAssignment(councilPublicId, assignmentPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Gỡ sinh viên khỏi hội đồng thành công")
                .build();
    }
}

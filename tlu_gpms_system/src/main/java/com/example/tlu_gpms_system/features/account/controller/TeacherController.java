package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorPayloadParser;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller cho màn hình Quản lý giáo viên (/department/lecturers) và danh mục giáo viên.
 */
@RestController
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherService teacherService;
    private final AdvisorService advisorService;

    /**
     * Lấy danh sách toàn bộ giáo viên hệ thống (có phân trang, tìm kiếm, lọc theo ngành, lọc đơn vị trong/ngoài trường).
     */
    @GetMapping("/teacher")
    public APIResponse<Page<TeacherResponse>> getAllTeachers(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "unitType", required = false) String unitType,
            @RequestParam(name = "isAssigned", required = false) Boolean isAssigned,
            @PageableDefault(size = 15) Pageable pageable) {
        return APIResponse.<Page<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giảng viên thành công")
                .data(teacherService.getAllTeachers(semesterId, keyword, majorId, unitType, isAssigned, pageable))
                .build();
    }

    /**
     * Lấy toàn bộ danh sách giáo viên hệ thống không phân trang (có tìm kiếm, lọc theo ngành, lọc đơn vị trong/ngoài trường).
     */
    @GetMapping("/teacher/all")
    public APIResponse<List<TeacherResponse>> getAllTeachersList(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "unitType", required = false) String unitType,
            @RequestParam(name = "isAssigned", required = false) Boolean isAssigned) {
        return APIResponse.<List<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy toàn bộ danh sách giảng viên thành công")
                .data(teacherService.getAllTeachersList(semesterId, keyword, majorId, unitType, isAssigned))
                .build();
    }

    /**
     * Thêm mới 1 giáo viên thủ công.
     */
    @PostMapping("/teacher")
    public APIResponse<Void> createTeacher(@RequestBody TeacherCreationRequest request) {
        TeacherCreationResult result = teacherService.createTeacher(request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    /**
     * Xem thông tin chi tiết 1 giáo viên theo publicId.
     */
    @GetMapping("/teacher/{publicId}")
    public APIResponse<TeacherResponse> getTeacher(@PathVariable("publicId") UUID publicId) {
        return APIResponse.<TeacherResponse>builder()
                .code(1000)
                .message("Lấy thông tin chi tiết giáo viên thành công")
                .data(teacherService.getTeacher(publicId))
                .build();
    }

    /**
     * Sửa hạn mức mặc định của giáo viên (cập nhật hạn mức trong học kỳ đang diễn ra).
     */
    @PatchMapping("/teacher/{publicId}/amount")
    public APIResponse<SemesterAdvisorResponse> updateTeacherAmount(
            @PathVariable("publicId") UUID publicId,
            @RequestBody(required = false) Object payload
    ) {
        Integer amount = AdvisorPayloadParser.extractMaxStudents(payload);
        SemesterAdvisorResponse response = advisorService.updateAdvisorQuota(null, publicId.toString(), amount);
        return APIResponse.<SemesterAdvisorResponse>builder()
                .code(1000)
                .message("Cập nhật số lượng hướng dẫn thành công")
                .data(response)
                .build();
    }

    /**
     * Import Excel danh sách giáo viên hệ thống.
     */
    @PostMapping(value = "/teacher/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<TeacherImportResponse> importTeachers(
            @RequestPart("file") MultipartFile file) {
        return APIResponse.<TeacherImportResponse>builder()
                .code(1000)
                .message("Xử lý file import hoàn tất")
                .data(teacherService.importTeachers(file))
                .build();
    }

    /**
     * Lấy danh sách giáo viên khả dụng (chưa phân công làm GVHD trong kỳ).
     */
    @GetMapping("/teacher/available")
    public APIResponse<List<TeacherResponse>> getAvailableTeachers(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword) {
        return APIResponse.<List<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên khả dụng thành công")
                .data(teacherService.getAvailableTeachers(semesterId, keyword))
                .build();
    }

    /**
     * Lấy danh mục học hàm, học vị (ThS., TS., PGS.TS., GS.TS.).
     */
    @GetMapping("/teacher/academic-titles")
    public APIResponse<List<AcademicTitle>> getAcademicTitles() {
        return APIResponse.<List<AcademicTitle>>builder()
                .code(1000)
                .message("Lấy danh mục học hàm, học vị thành công")
                .data(teacherService.getAcademicTitles())
                .build();
    }

    /**
     * Lấy ngành mà người dùng hiện tại (Trưởng bộ môn) đang phụ trách quản lý.
     */
    @GetMapping("/teacher/managed-major")
    public APIResponse<MajorResponse> getManagedMajor() {
        return APIResponse.<MajorResponse>builder()
                .code(1000)
                .message("Lấy ngành phụ trách thành công")
                .data(teacherService.getManagedMajor())
                .build();
    }
}

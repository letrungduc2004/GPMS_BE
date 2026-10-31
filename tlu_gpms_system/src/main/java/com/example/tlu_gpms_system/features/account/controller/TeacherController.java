package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherService teacherService;

    // Quản lý danh sách giảng viên (màn hình chính): có phân trang (15/trang), tìm kiếm, lọc theo ngành, lọc theo đơn vị trong/ngoài trường
    @GetMapping({"/teacher", "/teachers"})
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

    // Cách 1: import Excel danh sách giáo viên. TBM chỉ được import GV thuộc ngành của mình. Luôn trả 200 kèm kết quả từng dòng
    @PostMapping(value = "/teacher/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<TeacherImportResponse> importTeachers(
            @RequestPart("file") MultipartFile file) {
        return APIResponse.<TeacherImportResponse>builder()
                .code(1000)
                .message("Xử lý file import hoàn tất")
                .data(teacherService.importTeachers(file))
                .build();
    }

    // Cách 2: nhập thủ công 1 giáo viên. Message tùy kết quả (thêm mới / kích hoạt lại / cập nhật field nào),
    // giáo viên đang hoạt động trả 1100 (HTTP 200) để FE báo vàng
    @PostMapping("/teacher")
    public APIResponse<Void> createTeacher(@RequestBody TeacherCreationRequest request) {
        TeacherCreationResult result = teacherService.createTeacher(request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    // Lấy danh sách giáo viên khả dụng (nếu đã là GVHD kỳ này thì không hiện nữa)
    // semesterId: có thể là publicId học kỳ, hoặc bỏ trống -> mặc định học kỳ hiện tại
    @GetMapping({"/teacher/available", "/teachers/available"})
    public APIResponse<List<TeacherResponse>> getAvailableTeachers(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword) {
        return APIResponse.<List<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên khả dụng thành công")
                .data(teacherService.getAvailableTeachers(semesterId, keyword))
                .build();
    }

    // Lấy danh mục học hàm, học vị cho form thêm GV và bộ lọc
    @GetMapping({"/teacher/academic-titles", "/teachers/academic-titles", "/academic-titles"})
    public APIResponse<List<AcademicTitle>> getAcademicTitles() {
        return APIResponse.<List<AcademicTitle>>builder()
                .code(1000)
                .message("Lấy danh mục học hàm, học vị thành công")
                .data(teacherService.getAcademicTitles())
                .build();
    }
}

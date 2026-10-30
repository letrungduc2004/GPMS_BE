package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class StudentController {

    private static final String EXPORT_FILE_NAME = "danh_sach_sinh_vien.xlsx";
    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final StudentService studentService;

    // Danh sách sinh viên tham gia đồ án trong 1 học kỳ.
    // Ví dụ: /student?semesterId=<publicId học kỳ>&keyword=đức&majorId=<publicId ngành>&status=STAGE_1_ADVISOR_ASSIGNED&sort=name,asc
    // semesterId bỏ trống -> học kỳ hiện tại. status: tên ThesisStage hoặc DISQUALIFIED / CANCELLED
    // sort: studentCode | name | majorName | className | batch
    @GetMapping("/student")
    public APIResponse<Page<StudentResponse>> getAllStudent(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "batch", required = false) String batch,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "status", required = false) String status,
            @PageableDefault(size = 15) Pageable pageable) {
        return APIResponse.<Page<StudentResponse>>builder()
                .code(1000)
                .data(studentService.getAllStudents(semesterId, keyword, batch, majorId, status, pageable))
                .build();
    }

    // Xuất Excel danh sách sinh viên theo đúng bộ lọc + sort đang chọn trên màn hình, không phân trang.
    // Ví dụ: /student/export?semesterId=<publicId học kỳ>&majorId=<publicId ngành>&sort=name,asc
    // Ngoại lệ của quy ước APIResponse: trả thẳng file; lỗi vẫn trả APIResponse qua GlobalException
    @GetMapping("/student/export")
    public ResponseEntity<byte[]> exportStudents(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "batch", required = false) String batch,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "status", required = false) String status,
            Sort sort) {
        byte[] file = studentService.exportStudents(semesterId, keyword, batch, majorId, status, sort);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(EXPORT_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    // Popup chi tiết khi bấm vào 1 dòng trên danh sách sinh viên
    @GetMapping("/student/{publicId}")
    public APIResponse<StudentDetailResponse> getStudentDetail(@PathVariable(name = "publicId") String publicId) {
        return APIResponse.<StudentDetailResponse>builder()
                .code(1000)
                .data(studentService.getStudentDetail(publicId))
                .build();
    }

    // Cách 1: import Excel vào học kỳ hiện tại (BE tự xác định). Luôn trả 200 kèm kết quả từng dòng
    // (lỗi mức toàn file / chưa có học kỳ hiện tại mới trả lỗi)
    @PostMapping(value = "/student/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<StudentImportResponse> importStudents(
            @RequestPart("file") MultipartFile file) {
        return APIResponse.<StudentImportResponse>builder()
                .code(1000)
                .message("Xử lý file import hoàn tất")
                .data(studentService.importStudents(file))
                .build();
    }

    // Cách 2: nhập thủ công 1 sinh viên vào học kỳ hiện tại. Message tùy kết quả (thêm mới / thêm vào kỳ / khôi phục / cập nhật field nào),
    // nhập lại y hệt sinh viên đã có trong kỳ (1101) hoặc đã hoàn thành đồ án trong kỳ (1102) trả 200 để FE báo vàng
    @PostMapping("/student")
    public APIResponse<Void> createStudent(@RequestBody StudentCreationRequest request) {
        StudentCreationResult result = studentService.createStudent(request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    // Dropdown "Tất cả khóa": các khóa đang có sinh viên trong học kỳ (semesterId bỏ trống -> kỳ hiện tại), sắp tăng dần
    @GetMapping("/student/batch")
    public APIResponse<List<String>> getBatches(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "majorId", required = false) UUID majorId) {
        return APIResponse.<List<String>>builder()
                .code(1000)
                .data(studentService.getBatches(semesterId, majorId))
                .build();
    }

    // Sửa thông tin sinh viên (7 trường như form thêm trừ Ngành + trạng thái tài khoản).
    // Không đổi gì -> 1103, HTTP 200 để FE báo vàng
    @PutMapping("/student/{publicId}")
    public APIResponse<Void> updateStudent(@PathVariable(name = "publicId") String publicId,
                                           @RequestBody StudentUpdateRequest request) {
        StudentCreationResult result = studentService.updateStudent(publicId, request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    // Xóa sinh viên TBM import nhầm khỏi học kỳ semesterId (chỉ khi chưa đăng ký GVHD / đề tài).
    // Không còn đề tài ở kỳ khác -> xóa hẳn hồ sơ + tài khoản; còn đề tài ở kỳ trước -> khóa đăng nhập
    @DeleteMapping("/student/{publicId}")
    public APIResponse<Void> deleteStudent(@PathVariable(name = "publicId") String publicId,
                                           @RequestParam(name = "semesterId", required = false) UUID semesterId) {
        return APIResponse.<Void>builder()
                .code(1000)
                .message(studentService.deleteStudent(publicId, semesterId))
                .build();
    }


    //------------------------------------Giao Vien---------------------------------------
}

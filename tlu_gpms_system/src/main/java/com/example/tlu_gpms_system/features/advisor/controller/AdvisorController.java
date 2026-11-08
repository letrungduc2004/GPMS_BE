package com.example.tlu_gpms_system.features.advisor.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorPayloadParser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST Controller tiếp nhận các yêu cầu HTTP liên quan đến Giảng viên hướng dẫn (Advisor) trong học kỳ.
 * <p>
 * Đồng bộ tiền tố /semesters/{semesterId} cho các thao tác quản lý GVHD theo đặc tả Frontend:
 * <ul>
 *     <li>GET /semesters/{semesterId}/advisors - Lấy danh sách GVHD trong kỳ</li>
 *     <li>POST /semesters/{semesterId}/advisors - Phân công GV làm GVHD kỳ này</li>
 *     <li>POST /semesters/{semesterId}/advisors/import-excel - Import Excel danh sách GVHD kỳ này</li>
 *     <li>GET /semesters/{semesterId}/advisor-quotas - Lấy hạn mức theo chức danh khoa học của kỳ</li>
 *     <li>PUT /semesters/{semesterId}/advisor-quotas - Lưu hạn mức theo chức danh khoa học của kỳ</li>
 *     <li>PUT /semesters/{semesterId}/advisors/{teacherId}/quota - Sửa hạn mức cho 1 GVHD cụ thể trong kỳ</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
public class AdvisorController {

    private final AdvisorService advisorService;

    /**
     * API lấy danh sách giảng viên hướng dẫn đã được phân công trong học kỳ kèm hạn mức và thông tin chi tiết.
     *
     * @param semesterId ID học kỳ
     * @param keyword    Từ khóa tìm kiếm (họ tên, email, mã GV, đơn vị)
     * @return Danh sách DTO {@link SemesterAdvisorResponse}
     */
    @GetMapping("/semesters/{semesterId}/advisors")
    public APIResponse<List<SemesterAdvisorResponse>> getAssignedAdvisors(
            @PathVariable("semesterId") String semesterId,
            @RequestParam(name = "keyword", required = false) String keyword
    ) {
        return APIResponse.<List<SemesterAdvisorResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công")
                .data(advisorService.getAssignedAdvisors(semesterId, keyword))
                .build();
    }

    /**
     * API phân công danh sách giảng viên làm GVHD trong học kỳ (cách phân công thủ công).
     *
     * @param semesterId ID học kỳ
     * @param request    Body chứa danh sách teacherIds và maxStudentsPerTeacher (nếu có)
     * @return Phản hồi thành công
     */
    @PostMapping("/semesters/{semesterId}/advisors")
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

    /**
     * API import danh sách giảng viên hướng dẫn vào học kỳ từ file Excel (.xlsx).
     *
     * @param semesterId ID học kỳ
     * @param file       File Excel (.xlsx) upload
     * @return Kết quả thống kê chi tiết import {@link TeacherImportResponse}
     */
    @PostMapping(value = "/semesters/{semesterId}/advisors/import-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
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

    /**
     * API lấy danh sách cấu hình hạn mức sinh viên hướng dẫn theo chức danh khoa học của kỳ.
     *
     * @param semesterId ID học kỳ
     * @return Danh sách DTO {@link AdvisorTitleQuotaDTO}
     */
    @GetMapping("/semesters/{semesterId}/advisor-quotas")
    public APIResponse<List<AdvisorTitleQuotaDTO>> getAdvisorTitleQuotas(
            @PathVariable("semesterId") String semesterId,
            @RequestParam(name = "majorId", required = false) String majorId
    ) {
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lấy thiết lập hạn mức theo chức danh thành công")
                .data(advisorService.getAdvisorTitleQuotas(semesterId, majorId))
                .build();
    }

    /**
     * API lưu/cập nhật cấu hình hạn mức hướng dẫn theo chức danh khoa học của kỳ.
     *
     * @param semesterId ID học kỳ
     * @param majorId    ID/publicId ngành (tùy chọn; nếu không truyền BE tự nhận diện theo quyền TBM)
     * @param payload    Dữ liệu định mức gửi lên (mảng DTO chức danh hoặc object bọc)
     * @return Danh sách DTO {@link AdvisorTitleQuotaDTO} sau khi lưu
     */
    @PutMapping("/semesters/{semesterId}/advisor-quotas")
    public APIResponse<List<AdvisorTitleQuotaDTO>> saveAdvisorTitleQuotas(
            @PathVariable("semesterId") String semesterId,
            @RequestParam(name = "majorId", required = false) String majorId,
            @RequestBody(required = false) Object payload
    ) {
        List<AdvisorTitleQuotaDTO> list = AdvisorPayloadParser.extractAdvisorTitleQuotaList(payload);
        List<AdvisorTitleQuotaDTO> saved = advisorService.saveAdvisorTitleQuotas(semesterId, majorId, list);
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lưu thiết lập hạn mức theo chức danh thành công")
                .data(saved)
                .build();
    }

    /**
     * API cập nhật số lượng sinh viên hướng dẫn tối đa cho một giảng viên cụ thể trong học kỳ.
     *
     * @param semesterId ID học kỳ
     * @param teacherId  ID giảng viên hoặc ID phân công GVHD
     * @param payload    Dữ liệu chứa số lượng SV tối đa (ví dụ {"maxStudents": 8})
     * @return Thông tin phân công sau cập nhật {@link SemesterAdvisorResponse}
     */
    @PutMapping("/semesters/{semesterId}/advisors/{teacherId}/quota")
    public APIResponse<SemesterAdvisorResponse> updateAdvisorQuota(
            @PathVariable("semesterId") String semesterId,
            @PathVariable("teacherId") String teacherId,
            @RequestBody(required = false) Object payload
    ) {
        Integer maxStudents = AdvisorPayloadParser.extractMaxStudents(payload);
        SemesterAdvisorResponse response = advisorService.updateAdvisorQuota(semesterId, teacherId, maxStudents);
        return APIResponse.<SemesterAdvisorResponse>builder()
                .code(1000)
                .message("Cập nhật hạn mức hướng dẫn cho giáo viên thành công")
                .data(response)
                .build();
    }

    /**
     * API loại bỏ giảng viên khỏi danh sách GVHD của học kỳ.
     * Ràng buộc: Giảng viên chưa có sinh viên đăng ký hoặc phân công hướng dẫn trong kỳ.
     *
     * @param semesterId ID học kỳ
     * @param teacherId  ID giảng viên hoặc ID phân công
     */
    @DeleteMapping("/semesters/{semesterId}/advisors/{teacherId}")
    public APIResponse<Void> removeAdvisor(
            @PathVariable("semesterId") String semesterId,
            @PathVariable("teacherId") String teacherId
    ) {
        advisorService.removeAdvisor(semesterId, teacherId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công")
                .build();
    }

    /**
     * Alias API loại bỏ giảng viên theo ID phân công (advisorId).
     */
    @DeleteMapping("/semesters/advisors/{advisorId}")
    public APIResponse<Void> removeAdvisorById(
            @PathVariable("advisorId") String advisorId
    ) {
        advisorService.removeAdvisor(null, advisorId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công")
                .build();
    }
}

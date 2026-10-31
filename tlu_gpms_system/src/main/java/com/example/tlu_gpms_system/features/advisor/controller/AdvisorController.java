package com.example.tlu_gpms_system.features.advisor.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.request.SaveAdvisorTitleQuotasRequest;
import com.example.tlu_gpms_system.features.advisor.dto.request.UpdateAdvisorQuotaRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AdvisorController {

    private final AdvisorService advisorService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Lấy danh sách GVHD trong kỳ (từ bảng semester_advisor, kèm hạn mức maxStudents và thông tin GV)
    @GetMapping({"/semesters/{semesterId}/advisors", "/semester/{semesterId}/advisors", "/advisors"})
    public APIResponse<List<SemesterAdvisorResponse>> getAssignedAdvisors(
            @PathVariable(value = "semesterId", required = false) String semesterId,
            @RequestParam(name = "semesterId", required = false) String semesterIdParam,
            @RequestParam(name = "keyword", required = false) String keyword
    ) {
        String resolvedSemId = semesterId != null ? semesterId : semesterIdParam;
        return APIResponse.<List<SemesterAdvisorResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công")
                .data(advisorService.getAssignedAdvisors(resolvedSemId, keyword))
                .build();
    }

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

    // Lấy danh sách giáo viên khả dụng trong kỳ (chưa được phân công làm GVHD)
    @GetMapping({"/semesters/{semesterId}/available-teachers", "/semester/{semesterId}/available-teachers",
                 "/semesters/{semesterId}/advisors/available-teachers", "/semester/{semesterId}/advisors/available-teachers"})
    public APIResponse<List<TeacherResponse>> getAvailableTeachers(
            @PathVariable("semesterId") String semesterId,
            @RequestParam(name = "keyword", required = false) String keyword
    ) {
        return APIResponse.<List<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên khả dụng thành công")
                .data(advisorService.getAvailableTeachers(semesterId, keyword))
                .build();
    }

    // ================================= THIẾT LẬP HẠN MỨC THEO CHỨC DANH =================================

    // Lấy thiết lập hạn mức khi có semesterId trên URL
    @GetMapping({"/semesters/{semesterId}/advisor-quotas", "/semester/{semesterId}/advisor-quotas"})
    public APIResponse<List<AdvisorTitleQuotaDTO>> getAdvisorTitleQuotasWithSemester(
            @PathVariable("semesterId") String semesterId,
            @RequestParam(value = "semesterId", required = false) String semesterIdParam
    ) {
        String resolvedSemId = (semesterId != null && !semesterId.isBlank()) ? semesterId : semesterIdParam;
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lấy thiết lập hạn mức theo chức danh thành công")
                .data(advisorService.getAdvisorTitleQuotas(resolvedSemId))
                .build();
    }

    // Lấy thiết lập hạn mức khi không có semesterId trên URL (/advisor/quotas?semesterId=...)
    @GetMapping({"/advisor/quotas", "/advisor-quotas", "/teacher/quotas", "/teachers/quotas"})
    public APIResponse<List<AdvisorTitleQuotaDTO>> getAdvisorTitleQuotasWithoutSemester(
            @RequestParam(value = "semesterId", required = false) String semesterIdParam
    ) {
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lấy thiết lập hạn mức theo chức danh thành công")
                .data(advisorService.getAdvisorTitleQuotas(semesterIdParam))
                .build();
    }

    // Lưu thiết lập hạn mức khi có semesterId trên URL (PUT & POST)
    @PutMapping({"/semesters/{semesterId}/advisor-quotas", "/semester/{semesterId}/advisor-quotas"})
    @PostMapping({"/semesters/{semesterId}/advisor-quotas", "/semester/{semesterId}/advisor-quotas"})
    public APIResponse<List<AdvisorTitleQuotaDTO>> saveAdvisorTitleQuotasWithSemester(
            @PathVariable("semesterId") String semesterId,
            @RequestParam(value = "semesterId", required = false) String semesterIdParam,
            @RequestBody(required = false) Object payload
    ) {
        String resolvedSemId = (semesterId != null && !semesterId.isBlank()) ? semesterId : semesterIdParam;
        return handleSaveAdvisorTitleQuotas(resolvedSemId, payload);
    }

    // Lưu thiết lập hạn mức khi không có semesterId trên URL (/advisor/quotas?semesterId=...) (PUT & POST)
    @PutMapping({"/advisor/quotas", "/advisor-quotas", "/teacher/quotas", "/teachers/quotas"})
    @PostMapping({"/advisor/quotas", "/advisor-quotas", "/teacher/quotas", "/teachers/quotas"})
    public APIResponse<List<AdvisorTitleQuotaDTO>> saveAdvisorTitleQuotasWithoutSemester(
            @RequestParam(value = "semesterId", required = false) String semesterIdParam,
            @RequestBody(required = false) Object payload
    ) {
        return handleSaveAdvisorTitleQuotas(semesterIdParam, payload);
    }

    private APIResponse<List<AdvisorTitleQuotaDTO>> handleSaveAdvisorTitleQuotas(String semesterId, Object payload) {
        String resolvedSemId = semesterId;
        List<AdvisorTitleQuotaDTO> list = extractAdvisorTitleQuotaList(payload);
        if ((resolvedSemId == null || resolvedSemId.isBlank()) && payload instanceof java.util.Map<?, ?> map) {
            Object s = map.get("semesterId");
            if (s != null) {
                resolvedSemId = String.valueOf(s).trim();
            }
        }
        List<AdvisorTitleQuotaDTO> saved = advisorService.saveAdvisorTitleQuotas(resolvedSemId, list);
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lưu thiết lập hạn mức theo chức danh thành công")
                .data(saved)
                .build();
    }

    private List<AdvisorTitleQuotaDTO> extractAdvisorTitleQuotaList(Object payload) {
        if (payload == null) {
            return java.util.Collections.emptyList();
        }

        List<?> rawList = null;
        if (payload instanceof List<?> l) {
            rawList = l;
        } else if (payload instanceof java.util.Map<?, ?> map) {
            if (map.get("quotas") instanceof List<?> l) {
                rawList = l;
            } else if (map.get("data") instanceof List<?> l) {
                rawList = l;
            } else if (map.get("items") instanceof List<?> l) {
                rawList = l;
            } else {
                List<AdvisorTitleQuotaDTO> fromMap = new java.util.ArrayList<>();
                for (java.util.Map.Entry<?, ?> entry : map.entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    Object val = entry.getValue();
                    if (val instanceof java.util.Map<?, ?> subMap) {
                        fromMap.add(mapToQuotaDTO(key, subMap));
                    }
                }
                if (!fromMap.isEmpty()) {
                    return fromMap;
                }
            }
        }

        if (rawList != null) {
            List<AdvisorTitleQuotaDTO> result = new java.util.ArrayList<>();
            for (Object item : rawList) {
                if (item instanceof java.util.Map<?, ?> itemMap) {
                    result.add(mapToQuotaDTO(null, itemMap));
                } else {
                    try {
                        AdvisorTitleQuotaDTO dto = objectMapper.convertValue(item, AdvisorTitleQuotaDTO.class);
                        if (dto != null) {
                            result.add(dto);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
            return result;
        }

        try {
            SaveAdvisorTitleQuotasRequest req = objectMapper.convertValue(payload, SaveAdvisorTitleQuotasRequest.class);
            if (req != null && req.getQuotas() != null) {
                return req.getQuotas();
            }
        } catch (Exception ignored) {
        }

        return java.util.Collections.emptyList();
    }

    private AdvisorTitleQuotaDTO mapToQuotaDTO(String key, java.util.Map<?, ?> map) {
        Long id = parseLong(map.get("id"));
        Long academicTitleId = parseLong(map.get("academicTitleId"));
        if (academicTitleId == null) academicTitleId = parseLong(map.get("titleId"));

        String titleCode = parseString(map.get("titleCode"));
        if (titleCode == null) titleCode = parseString(map.get("code"));

        String titleName = parseString(map.get("titleName"));
        if (titleName == null) titleName = parseString(map.get("name"));

        String academicTitle = parseString(map.get("academicTitle"));
        if (academicTitle == null) academicTitle = parseString(map.get("abbreviation"));
        if (academicTitle == null) academicTitle = parseString(map.get("title"));

        if (key != null && !key.isBlank()) {
            if (titleCode == null && (key.equals("MASTER") || key.equals("DOCTOR") || key.equals("ASSOCIATE_PROFESSOR") || key.equals("PROFESSOR"))) {
                titleCode = key;
            } else if (academicTitle == null) {
                academicTitle = key;
            }
        }

        Integer internalQuota = parseInteger(map.get("internalQuota"));
        if (internalQuota == null) internalQuota = parseInteger(map.get("internal"));
        if (internalQuota == null) internalQuota = parseInteger(map.get("inSchoolQuota"));
        if (internalQuota == null) internalQuota = parseInteger(map.get("internalLimit"));

        Integer externalQuota = parseInteger(map.get("externalQuota"));
        if (externalQuota == null) externalQuota = parseInteger(map.get("external"));
        if (externalQuota == null) externalQuota = parseInteger(map.get("outSchoolQuota"));
        if (externalQuota == null) externalQuota = parseInteger(map.get("externalLimit"));

        return AdvisorTitleQuotaDTO.builder()
                .id(id)
                .academicTitleId(academicTitleId)
                .titleCode(titleCode)
                .titleName(titleName)
                .academicTitle(academicTitle)
                .internalQuota(internalQuota)
                .externalQuota(externalQuota)
                .build();
    }

    private Long parseLong(Object val) {
        if (val == null) return null;
        if (val instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(val).trim()); } catch (Exception e) { return null; }
    }

    private Integer parseInteger(Object val) {
        if (val == null) return null;
        if (val instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(val).trim()); } catch (Exception e) { return null; }
    }

    private String parseString(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        return s.isBlank() ? null : s;
    }

    // ================================= CẬP NHẬT HẠN MỨC RIÊNG CHO TỪNG GIÁO VIÊN =================================

    // Cập nhật hạn mức khi có semesterId trên URL (hỗ trợ cả teacherId và advisorId)
    @PutMapping({"/semesters/{semesterId}/advisors/{teacherId}/quota", "/semesters/{semesterId}/advisors/{teacherId}",
                 "/semester/{semesterId}/advisors/{teacherId}/quota", "/semester/{semesterId}/advisors/{teacherId}"})
    @PatchMapping({"/semesters/{semesterId}/advisors/{teacherId}/quota", "/semesters/{semesterId}/advisors/{teacherId}",
                   "/semester/{semesterId}/advisors/{teacherId}/quota", "/semester/{semesterId}/advisors/{teacherId}"})
    public APIResponse<SemesterAdvisorResponse> updateAdvisorQuota(
            @PathVariable("semesterId") String semesterId,
            @PathVariable("teacherId") String teacherId,
            @RequestBody(required = false) Object payload
    ) {
        Integer maxStudents = extractMaxStudents(payload);
        SemesterAdvisorResponse response = advisorService.updateAdvisorQuota(semesterId, teacherId, maxStudents);
        return APIResponse.<SemesterAdvisorResponse>builder()
                .code(1000)
                .message("Cập nhật hạn mức hướng dẫn cho giáo viên thành công")
                .data(response)
                .build();
    }

    // Cập nhật hạn mức khi không có semesterId trên URL (/advisors/{teacherId}/quota hoặc /advisors/{teacherId})
    @PutMapping({"/advisors/{teacherId}/quota", "/advisors/{teacherId}"})
    @PatchMapping({"/advisors/{teacherId}/quota", "/advisors/{teacherId}"})
    public APIResponse<SemesterAdvisorResponse> updateAdvisorQuotaWithoutSemester(
            @PathVariable("teacherId") String teacherId,
            @RequestBody(required = false) Object payload
    ) {
        Integer maxStudents = extractMaxStudents(payload);
        SemesterAdvisorResponse response = advisorService.updateAdvisorQuota(null, teacherId, maxStudents);
        return APIResponse.<SemesterAdvisorResponse>builder()
                .code(1000)
                .message("Cập nhật hạn mức hướng dẫn cho giáo viên thành công")
                .data(response)
                .build();
    }

    private Integer extractMaxStudents(Object payload) {
        if (payload == null) return null;
        if (payload instanceof Number number) {
            return number.intValue();
        }
        if (payload instanceof java.util.Map<?, ?> map) {
            Object val = map.get("maxStudents");
            if (val == null) val = map.get("quota");
            if (val == null) val = map.get("maxStudentsPerTeacher");
            if (val == null) val = map.get("max_students");
            if (val instanceof Number n) return n.intValue();
            if (val instanceof String s && !s.isBlank()) {
                try {
                    return Integer.parseInt(s.trim());
                } catch (Exception ignored) {
                }
            }
        }
        try {
            UpdateAdvisorQuotaRequest req = objectMapper.convertValue(payload, UpdateAdvisorQuotaRequest.class);
            if (req != null) {
                return req.getMaxStudents();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}

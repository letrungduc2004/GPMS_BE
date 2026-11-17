package com.example.tlu_gpms_system.features.score_config.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateEffectiveFromRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class EvaluationTemplateController {

    private final EvaluationTemplateService evaluationTemplateService;

    // A1 - Danh sách rubric theo loại phiếu (không phân trang: mỗi loại chỉ có vài rubric)
    @GetMapping("/evaluation-template")
    public APIResponse<List<EvaluationTemplateSummaryResponse>> getAll(
            @RequestParam(name = "type", defaultValue = "ADVISOR") EvaluationType type) {
        return APIResponse.<List<EvaluationTemplateSummaryResponse>>builder()
                .code(1000)
                .data(evaluationTemplateService.getAll(type))
                .build();
    }

    // A2 - Chi tiết rubric kèm cây nhóm / tiêu chí và cờ thao tác
    @GetMapping("/evaluation-template/{publicId}")
    public APIResponse<EvaluationTemplateResponse> getDetail(@PathVariable UUID publicId) {
        return APIResponse.<EvaluationTemplateResponse>builder()
                .code(1000)
                .data(evaluationTemplateService.getDetail(publicId))
                .build();
    }

    // A3 - Tạo rubric Nháp trống, trả publicId để FE mở màn chi tiết
    @PostMapping("/evaluation-template")
    public APIResponse<UUID> create(@RequestBody @Valid EvaluationTemplateCreationRequest request) {
        return APIResponse.<UUID>builder()
                .code(1000)
                .message("Thêm mới thành công")
                .data(evaluationTemplateService.create(request))
                .build();
    }

    // A4 - Nhân bản rubric thành rubric Nháp mới
    @PostMapping("/evaluation-template/{publicId}/clone")
    public APIResponse<UUID> clone(@PathVariable UUID publicId) {
        return APIResponse.<UUID>builder()
                .code(1000)
                .message("Nhân bản thành công")
                .data(evaluationTemplateService.clone(publicId))
                .build();
    }

    // A5 - Lưu tên và toàn bộ cây nhóm / tiêu chí
    @PutMapping("/evaluation-template/{publicId}")
    public APIResponse<Void> update(@PathVariable UUID publicId,
                                    @RequestBody @Valid EvaluationTemplateUpdateRequest request) {
        evaluationTemplateService.update(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật thành công")
                .build();
    }

    // A6 - Xóa rubric Nháp
    @DeleteMapping("/evaluation-template/{publicId}")
    public APIResponse<Void> delete(@PathVariable UUID publicId) {
        evaluationTemplateService.delete(publicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xóa thành công")
                .build();
    }

    // A7 - Xem trước khi Áp dụng / Đổi ngày áp dụng (thiếu effectiveFrom -> service báo EVALUATION_EFFECTIVE_FROM_NULL)
    @GetMapping("/evaluation-template/{publicId}/apply-preview")
    public APIResponse<EvaluationTemplateApplyPreviewResponse> previewApply(
            @PathVariable UUID publicId,
            @RequestParam(name = "effectiveFrom", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveFrom) {
        return APIResponse.<EvaluationTemplateApplyPreviewResponse>builder()
                .code(1000)
                .data(evaluationTemplateService.previewApply(publicId, effectiveFrom))
                .build();
    }

    // A8 - Áp dụng rubric Nháp từ ngày effectiveFrom
    @PostMapping("/evaluation-template/{publicId}/apply")
    public APIResponse<Void> apply(@PathVariable UUID publicId,
                                   @RequestBody @Valid EvaluationTemplateEffectiveFromRequest request) {
        evaluationTemplateService.apply(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Áp dụng thành công")
                .build();
    }

    // A9 - Đổi ngày áp dụng của rubric Sắp áp dụng mới nhất
    @PatchMapping("/evaluation-template/{publicId}/effective-from")
    public APIResponse<Void> changeEffectiveFrom(@PathVariable UUID publicId,
                                                 @RequestBody @Valid EvaluationTemplateEffectiveFromRequest request) {
        evaluationTemplateService.changeEffectiveFrom(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật thành công")
                .build();
    }

    // A10 - Hủy áp dụng, đưa rubric về Nháp
    @PostMapping("/evaluation-template/{publicId}/cancel-apply")
    public APIResponse<Void> cancelApply(@PathVariable UUID publicId) {
        evaluationTemplateService.cancelApply(publicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Hủy áp dụng thành công")
                .build();
    }
}

package com.example.tlu_gpms_system.features.score_config.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.ScoreWeightConfigUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.ScoreWeightConfigResponse;
import com.example.tlu_gpms_system.features.score_config.service.ScoreWeightConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ScoreWeightConfigController {

    private final ScoreWeightConfigService scoreWeightConfigService;

    // W1 - Danh sách cấu hình trọng số (không phân trang: chỉ có vài cấu hình)
    @GetMapping("/score-weight-config")
    public APIResponse<List<ScoreWeightConfigResponse>> getAll() {
        return APIResponse.<List<ScoreWeightConfigResponse>>builder()
                .code(1000)
                .data(scoreWeightConfigService.getAll())
                .build();
    }

    // W2 - Chi tiết cấu hình kèm cờ thao tác
    @GetMapping("/score-weight-config/{publicId}")
    public APIResponse<ScoreWeightConfigResponse> getDetail(@PathVariable UUID publicId) {
        return APIResponse.<ScoreWeightConfigResponse>builder()
                .code(1000)
                .data(scoreWeightConfigService.getDetail(publicId))
                .build();
    }

    // W3 - Tạo cấu hình Nháp, trả publicId để FE mở màn chi tiết
    @PostMapping("/score-weight-config")
    public APIResponse<UUID> create(@RequestBody @Valid ScoreWeightConfigCreationRequest request) {
        return APIResponse.<UUID>builder()
                .code(1000)
                .message("Thêm mới thành công")
                .data(scoreWeightConfigService.create(request))
                .build();
    }

    // W4 - Sửa tên và trọng số (Nháp, hoặc đã áp dụng mà kỳ chưa có phiếu nộp chính thức)
    @PutMapping("/score-weight-config/{publicId}")
    public APIResponse<Void> update(@PathVariable UUID publicId,
                                    @RequestBody @Valid ScoreWeightConfigUpdateRequest request) {
        scoreWeightConfigService.update(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật thành công")
                .build();
    }

    // W5 - Xóa cấu hình Nháp
    @DeleteMapping("/score-weight-config/{publicId}")
    public APIResponse<Void> delete(@PathVariable UUID publicId) {
        scoreWeightConfigService.delete(publicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xóa thành công")
                .build();
    }

    // W6 - Xem trước Áp dụng (Nháp) / Sửa kỳ áp dụng (Sắp áp dụng / Đang áp dụng)
    @GetMapping("/score-weight-config/{publicId}/apply-preview")
    public APIResponse<EvaluationTemplateApplyPreviewResponse> previewApply(
            @PathVariable UUID publicId,
            @RequestParam(name = "fromSemesterId", required = false) UUID fromSemesterId,
            @RequestParam(name = "toSemesterId", required = false) UUID toSemesterId) {
        return APIResponse.<EvaluationTemplateApplyPreviewResponse>builder()
                .code(1000)
                .data(scoreWeightConfigService.previewApply(publicId, fromSemesterId, toSemesterId))
                .build();
    }

    // W6' - Xem trước Hủy áp dụng: các học kỳ sẽ không còn cấu hình trọng số
    @GetMapping("/score-weight-config/{publicId}/cancel-apply-preview")
    public APIResponse<EvaluationTemplateApplyPreviewResponse> previewCancelApply(@PathVariable UUID publicId) {
        return APIResponse.<EvaluationTemplateApplyPreviewResponse>builder()
                .code(1000)
                .data(scoreWeightConfigService.previewCancelApply(publicId))
                .build();
    }

    // W7 - Áp dụng cấu hình Nháp cho khoảng học kỳ [Từ kỳ, Đến kỳ]
    @PostMapping("/score-weight-config/{publicId}/apply")
    public APIResponse<Void> apply(@PathVariable UUID publicId,
                                   @RequestBody @Valid EvaluationTemplateSemesterRangeRequest request) {
        scoreWeightConfigService.apply(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Áp dụng thành công")
                .build();
    }

    // W8 - Sửa khoảng học kỳ áp dụng
    @PatchMapping("/score-weight-config/{publicId}/semester-range")
    public APIResponse<Void> changeSemesterRange(@PathVariable UUID publicId,
                                                 @RequestBody @Valid EvaluationTemplateSemesterRangeRequest request) {
        scoreWeightConfigService.changeSemesterRange(publicId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật thành công")
                .build();
    }

    // W9 - Hủy áp dụng, đưa cấu hình về Nháp
    @PostMapping("/score-weight-config/{publicId}/cancel-apply")
    public APIResponse<Void> cancelApply(@PathVariable UUID publicId) {
        scoreWeightConfigService.cancelApply(publicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Hủy áp dụng thành công")
                .build();
    }
}

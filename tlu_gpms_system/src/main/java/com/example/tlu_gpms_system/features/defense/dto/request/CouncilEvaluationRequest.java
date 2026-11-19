package com.example.tlu_gpms_system.features.defense.dto.request;

import com.example.tlu_gpms_system.features.score_config.dto.request.CriteriaScoreRequest;
import jakarta.validation.Valid;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.List;

/**
 * Thành viên Hội đồng lưu nháp / nộp phiếu chấm bảo vệ (COUNCIL).
 * - submit = false: lưu nháp (được bỏ trống tiêu chí).
 * - submit = true: nộp (phải chấm đủ tiêu chí). Còn trong mốc tổ chức bảo vệ và chưa hoàn tất thì được nộp lại để sửa điểm.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CouncilEvaluationRequest {

    @Valid
    @Builder.Default
    List<CriteriaScoreRequest> criteriaScores = new ArrayList<>();

    String generalComment;

    boolean submit;
}

package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.request.CouncilEvaluationRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseMinutesRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilEvaluationResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilGradingBoardResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseMinutesResponse;

import java.util.UUID;

/**
 * BƯỚC 14 (Inter 3): Chấm điểm Hội đồng, xét điểm không hợp lệ, biên bản bảo vệ, hoàn tất bảo vệ.
 */
public interface DefenseEvaluationService {

    // Pha 1: danh sách sinh viên của Hội đồng kèm trạng thái phiếu COUNCIL của tôi (màn Chấm điểm)
    CouncilGradingBoardResponse getCouncilGradingBoard(UUID councilPublicId);

    // Pha 1: form chấm phiếu COUNCIL của thành viên Hội đồng đang đăng nhập
    CouncilEvaluationResponse getCouncilEvaluation(UUID defenseAssignmentPublicId);

    // Pha 1 + 1b: lưu nháp / nộp phiếu COUNCIL, rồi xét lại điểm không hợp lệ
    void saveCouncilEvaluation(UUID defenseAssignmentPublicId, CouncilEvaluationRequest request);

    // Pha 2: xem biên bản bảo vệ
    DefenseMinutesResponse getDefenseMinutes(UUID defenseAssignmentPublicId);

    // Pha 2: Thư ký lưu nháp biên bản
    void saveDefenseMinutes(UUID defenseAssignmentPublicId, DefenseMinutesRequest request);

    // Pha 2: Thư ký chốt biên bản (DRAFT -> FINALIZED)
    void finalizeDefenseMinutes(UUID defenseAssignmentPublicId);

    // Pha 3: Chủ tịch / Thư ký bấm "Hoàn tất bảo vệ"
    void completeDefense(UUID defenseAssignmentPublicId);

    /**
     * Xét lại điểm bảo vệ (Pha 1b) của đề tài khi phiếu ADVISOR thay đổi (feature report gọi tới).
     * Bỏ qua nếu đề tài chưa được gán Hội đồng hoặc đã hoàn tất bảo vệ. Không đặt @PreAuthorize (gọi nội bộ).
     */
    void recalculateByTopicId(Long topicId);
}

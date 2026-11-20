package com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.entity.ScoreWeightConfig;

import java.math.BigDecimal;
import java.util.Collection;

/**
 * Cập nhật điểm tổng hợp của đề tài (bảng thesis_score) cho mọi phần chấm (Hướng dẫn, Phản biện, Hội đồng).
 * Không phải API: chỉ được gọi từ các service chấm điểm, không gắn @PreAuthorize.
 *
 * Các phần chấm KHÔNG tự đọc rồi save ThesisScore, mà phải gọi qua service này để:
 * - không ghi đè điểm của phần khác (mỗi lần cập nhật đều khóa dòng rồi mới ghi);
 * - không lỗi trùng khi hai phần cùng tạo dòng điểm lần đầu;
 * - finalScore luôn tính từ 3 điểm mới nhất.
 *
 * Thứ tự khóa: gọi SAU khi đã khóa phiếu chấm (phiếu trước, ThesisScore sau) để không bị deadlock.
 * Gọi TRƯỚC khi sửa dòng thesis_topic trong cùng transaction: dòng điểm được tạo trong transaction riêng,
 * khóa ngoại tới thesis_topic phải đọc được dòng đề tài, nếu transaction ngoài đang khóa dòng đó thì sẽ tự chờ chính mình.
 */
public interface ThesisScoreService {

    /**
     * Ghi điểm Hướng dẫn (đã làm tròn 1 chữ số) và tính lại điểm Tổng kết. Chạy trong transaction của phần nộp phiếu.
     */
    void updateAdvisorScore(ThesisTopic topic, BigDecimal advisorScore);

    /**
     * Tính lại điểm Tổng kết của mọi đề tài thuộc các học kỳ theo cấu hình trọng số mới (lưu lại bản chụp trọng số).
     * config = null: các kỳ không còn cấu hình -> xóa trọng số, finalScore = null.
     * Gọi từ cấu hình trọng số SAU khi đã khóa bảng cấu hình (thứ tự khóa: cấu hình -> thesis_score).
     */
    void recalculateFinalScores(Collection<Long> semesterIds, ScoreWeightConfig config);
}

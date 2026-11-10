package com.example.tlu_gpms_system.features.semester.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Định danh loại hạn chót (Deadline) của từng giai đoạn trong học kỳ.
 * Giúp Backend kiểm tra đóng/mở cổng nộp bài an toàn theo Enum, loại bỏ rủi ro so khớp chuỗi text.
 */
@Getter
@RequiredArgsConstructor
public enum DeadlineType {

    /**
     * Hạn chót sinh viên nộp đơn đăng ký GVHD và đề xuất đề tài sơ bộ.
     */
    ADVISOR_REGISTRATION("Đăng ký GVHD"),

    /**
     * Hạn chót sinh viên chốt tên đề tài chính thức (GVHD xác nhận), kết thúc trước hạn nộp đề cương.
     */
    TOPIC_CONFIRMATION("Chốt tên đề tài"),

    /**
     * Hạn chót sinh viên nộp đề cương đồ án tốt nghiệp.
     */
    OUTLINE_SUBMISSION("Nộp đề cương"),

    /**
     * Hạn chót sinh viên nộp báo cáo hoàn thiện (final report).
     */
    REPORT_SUBMISSION("Nộp báo cáo"),

    /**
     * Thời gian mở chấm phiếu điểm hướng dẫn cho GVHD (EvaluationType.ADVISOR).
     */
    ADVISOR_GRADING("Chấm hướng dẫn"),

    /**
     * Thời gian mở chấm phiếu điểm phản biện cho GV phản biện (EvaluationType.EXAMINER).
     */
    EXAMINER_GRADING("Chấm phản biện"),

    /**
     * Thời gian diễn ra các ca bảo vệ và chấm phiếu Hội đồng (EvaluationType.COUNCIL).
     */
    DEFENSE_SESSION("Bảo vệ đồ án");

    private final String description;
}

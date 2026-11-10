package com.example.tlu_gpms_system.features.assignment.service;

import com.example.tlu_gpms_system.features.assignment.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.assignment.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.assignment.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.assignment.dto.response.StudentAssignmentResponseDTO;

import java.util.List;

public interface CommentingAssignmentService {

    /**
     * Lấy danh sách giảng viên đủ điều kiện làm GV nhận xét trong học kỳ kèm số lượng sinh viên đang được phân công nhận xét.
     */
    List<CommentingLecturerResponseDTO> getCommentingLecturersWithWorkload(String semesterId);

    /**
     * Lấy danh sách các sinh viên/đề tài chưa được phân công Giảng viên nhận xét trong học kỳ.
     */
    List<StudentAssignmentResponseDTO> getUnassignedStudents(String semesterId);

    /**
     * Lấy toàn bộ danh sách sinh viên/đề tài trong học kỳ (hỗ trợ lọc theo trạng thái: ALL, UNASSIGNED, ASSIGNED).
     */
    List<StudentAssignmentResponseDTO> getAllStudents(String semesterId, String status);

    /**
     * Phân công thủ công Giảng viên nhận xét cho danh sách sinh viên / đề tài được chọn.
     * Validate điều kiện: commentingLecturerId != supervisorId (và coSupervisorId).
     */
    void assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request);

    /**
     * Tự động chia đều sinh viên chưa có GV nhận xét cho các giảng viên hợp lệ trong kỳ.
     * Cân bằng số lượng nhận xét, loại trừ GVHD của từng sinh viên.
     * Hỗ trợ cờ preview (chỉ trả về danh sách phân công giả định mà không lưu DB).
     */
    List<StudentAssignmentResponseDTO> distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request);
}


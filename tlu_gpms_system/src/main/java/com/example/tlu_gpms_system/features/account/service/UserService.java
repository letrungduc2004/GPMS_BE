package com.example.tlu_gpms_system.features.account.service;

import com.example.tlu_gpms_system.common.enums.AccountStatusFilter;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface UserService {
    // Danh sách sinh viên: keyword tìm theo mã SV / họ tên / email, majorId là publicId ngành lấy từ GET /major.
    // Chỉ sort được theo các trường trong whitelist, trường khác ném INVALID_SORT_FIELD
    Page<StudentResponse> getAllStudents(String keyword, String batch, UUID majorId, AccountStatusFilter status, Pageable pageable);
    // Popup chi tiết 1 sinh viên. publicId sai định dạng hoặc không có -> STUDENT_NOT_FOUND
    StudentDetailResponse getStudentDetail(String publicId);

    // Cách 1: import danh sách sinh viên từ file Excel (lưu một phần: dòng hợp lệ vẫn được lưu)
    StudentImportResponse importStudents(MultipartFile file);
    // Cách 2: nhập thủ công 1 sinh viên. Trả về code + message cho FE (xanh/vàng), lỗi thì ném AppException
    StudentCreationResult createStudent(StudentCreationRequest request);
    // Cách 3: kích hoạt lại sinh viên đã thôi học ngay trên danh sách (chỉ bật Student.status).
    // Trả về false nếu sinh viên đang theo học sẵn
    boolean activateStudent(String publicId);
}

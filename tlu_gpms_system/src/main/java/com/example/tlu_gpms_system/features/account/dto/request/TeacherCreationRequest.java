package com.example.tlu_gpms_system.features.account.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TeacherCreationRequest {
    String firstName;
    String lastName;
    Long academicTitleId; // ID từ bảng academic_title (nếu FE gửi ID)
    String academicTitle; // Học hàm, học vị dạng chuỗi (ví dụ: "TS.", "ThS.", "PGS.TS.", "GS.TS.")
    String email;
    String phone;
    String organization;
    String major; // Tên hoặc mã ngành (đối với giáo viên trong trường)

    String degree; // Học vị (alias cho academicTitle)

    @JsonProperty("academic_rank")
    String academicRank; // Học hàm (alias cho academicTitle)

    Integer maxStudents; // Hạn mức hướng dẫn (nếu có)

    public String getEffectiveAcademicTitle() {
        if (academicTitle != null && !academicTitle.isBlank()) {
            return academicTitle;
        }
        if (academicRank != null && !academicRank.isBlank()) {
            return academicRank;
        }
        if (degree != null && !degree.isBlank()) {
            return degree;
        }
        return null;
    }
}

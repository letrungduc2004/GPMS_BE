package com.example.tlu_gpms_system.features.account.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Sửa toàn bộ thông tin 1 sinh viên (PUT /student/{publicId}), cùng 8 trường như form thêm.
// Không dùng @NotBlank/@Email ở đây: dữ liệu được kiểm tra bởi StudentRowValidator giống lúc thêm
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentUpdateRequest {
    String studentCode;
    String firstName; // Họ và tên đệm
    String lastName; // Tên
    String email;
    String phone;
    String batch; // Khóa
    String className; // Tên lớp
    String major; // Mã ngành hoặc tên ngành
}

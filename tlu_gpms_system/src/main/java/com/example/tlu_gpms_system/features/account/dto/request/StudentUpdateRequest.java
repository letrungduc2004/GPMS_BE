package com.example.tlu_gpms_system.features.account.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

// Sửa thông tin 1 sinh viên (PUT /student/{publicId}): 7 trường như form thêm (trừ Ngành) + trạng thái tài khoản.
// Không dùng @NotBlank/@Email ở đây: dữ liệu được kiểm tra bởi StudentRowValidator giống lúc thêm
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StudentUpdateRequest {
    String studentCode;//
    String firstName; // Họ và tên đệm
    String lastName; // Tên
    String email; //
    String phone; //
    String batch; // Khóa
    String className; // Tên lớp
    Boolean accountStatus; // true = cho đăng nhập, false = khóa; null = giữ nguyên
}

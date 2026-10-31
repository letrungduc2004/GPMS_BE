package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.features.account.dto.request.StudentAccountUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.List;

// 1 dòng dữ liệu sinh viên ĐÃ chuẩn hóa (từ Excel hoặc từ form nhập thủ công)
@Getter
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class StudentRowData {
    int rowNumber;
    String studentCode;
    String firstName;
    String lastName;
    String email;
    String phone;
    String batch;
    String className;
    String major;

    // cells theo đúng thứ tự cột của file mẫu (xem StudentColumn)
    public static StudentRowData fromCells(int rowNumber, List<String> cells) {
        return StudentRowData.builder()
                .rowNumber(rowNumber)
                .studentCode(TextNormalizer.normalize(cells.get(0)))
                .firstName(TextNormalizer.normalize(cells.get(1)))
                .lastName(TextNormalizer.normalize(cells.get(2)))
                .email(TextNormalizer.toLowerKey(cells.get(3)))
                .phone(TextNormalizer.normalize(cells.get(4)))
                .batch(TextNormalizer.toUpperKey(cells.get(5)))
                .className(TextNormalizer.normalize(cells.get(6)))
                .major(TextNormalizer.normalize(cells.get(7)))
                .build();
    }

    public static StudentRowData fromRequest(StudentCreationRequest request) {
        return fromFields(request.getStudentCode(), request.getFirstName(), request.getLastName(), request.getEmail(),
                request.getPhone(), request.getBatch(), request.getClassName(), request.getMajor());
    }

    // Form sửa không có Ngành: truyền ngành hiện tại của sinh viên để vẫn dùng chung StudentRowValidator
    public static StudentRowData fromRequest(StudentUpdateRequest request, String currentMajor) {
        return fromFields(request.getStudentCode(), request.getFirstName(), request.getLastName(), request.getEmail(),
                request.getPhone(), request.getBatch(), request.getClassName(), currentMajor);
    }

    // Form sửa của Admin có Ngành nên kiểm tra luôn ngành mới
    public static StudentRowData fromRequest(StudentAccountUpdateRequest request) {
        return fromFields(request.getStudentCode(), request.getFirstName(), request.getLastName(), request.getEmail(),
                request.getPhone(), request.getBatch(), request.getClassName(), request.getMajor());
    }

    private static StudentRowData fromFields(String studentCode, String firstName, String lastName, String email,
                                             String phone, String batch, String className, String major) {
        return fromCells(0, List.of(
                nullToEmpty(studentCode),
                nullToEmpty(firstName),
                nullToEmpty(lastName),
                nullToEmpty(email),
                nullToEmpty(phone),
                nullToEmpty(batch),
                nullToEmpty(className),
                nullToEmpty(major)));
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

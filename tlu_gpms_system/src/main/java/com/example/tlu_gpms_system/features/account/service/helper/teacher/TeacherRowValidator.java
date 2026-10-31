package com.example.tlu_gpms_system.features.account.service.helper.teacher;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.faculty.entity.Major;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

// Bước 1: kiểm tra Trống -> Định dạng/Danh mục cho từng cột giáo viên (fail-fast trên từng cột).
// Kiểm tra trùng trong file nằm ở service vì cần nhìn toàn bộ các dòng.
public final class TeacherRowValidator {

    private static final int MAX_LENGTH = 255;

    // Chữ cái tiếng Việt (Latin, sau NFC) và khoảng trắng đơn
    private static final Pattern FIRST_NAME = Pattern.compile("^\\p{IsLatin}+( \\p{IsLatin}+)*$");
    private static final Pattern LAST_NAME = Pattern.compile("^\\p{IsLatin}+$");
    private static final Pattern EMAIL = Pattern.compile("^[a-z0-9._%+-]+@[a-z0-9-]+(\\.[a-z0-9-]+)*\\.[a-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^0\\d{9}$");
    private static final Pattern ORGANIZATION = Pattern.compile("^[\\p{IsLatin}\\d.,&()'/-]+( [\\p{IsLatin}\\d.,&()'/-]+)*$");

    private static final String INTERNAL_EMAIL_DOMAIN = "@tlu.edu.vn";
    private static final String EXTERNAL_EMAIL_DOMAIN = "@gmail.com";

    private TeacherRowValidator() {
    }

    // Trả về lỗi theo từng cột, mỗi cột tối đa 1 lỗi, giữ đúng thứ tự cột
    public static Map<TeacherColumn, ErrorCode> validate(TeacherRowData row, Map<String, Major> majorMap) {
        Map<TeacherColumn, ErrorCode> errors = new EnumMap<>(TeacherColumn.class);

        check(errors, TeacherColumn.FIRST_NAME, row.getFirstName(), FIRST_NAME,
                ErrorCode.FIRST_NAME_EMPTY, ErrorCode.FIRST_NAME_INVALID);

        check(errors, TeacherColumn.LAST_NAME, row.getLastName(), LAST_NAME,
                ErrorCode.LAST_NAME_EMPTY, ErrorCode.LAST_NAME_INVALID);

        check(errors, TeacherColumn.EMAIL, row.getEmail(), EMAIL,
                ErrorCode.EMAIL_EMPTY, ErrorCode.EMAIL_INVALID);

        boolean emailValidFormat = !errors.containsKey(TeacherColumn.EMAIL);
        boolean isInternal = false;
        boolean isExternal = false;
        if (emailValidFormat) {
            if (row.getEmail().endsWith(INTERNAL_EMAIL_DOMAIN)) {
                isInternal = true;
            } else if (row.getEmail().endsWith(EXTERNAL_EMAIL_DOMAIN)) {
                isExternal = true;
            } else {
                errors.put(TeacherColumn.EMAIL, ErrorCode.TEACHER_EMAIL_DOMAIN_INVALID);
            }
        }

        check(errors, TeacherColumn.PHONE, row.getPhone(), PHONE,
                ErrorCode.PHONE_EMPTY, ErrorCode.PHONE_INVALID);

        check(errors, TeacherColumn.ORGANIZATION, row.getOrganization(), ORGANIZATION,
                ErrorCode.ORGANIZATION_EMPTY, ErrorCode.ORGANIZATION_INVALID);

        // Kiểm tra khớp email & đơn vị công tác (chỉ khi cả 2 hợp lệ cú pháp)
        if (!errors.containsKey(TeacherColumn.EMAIL) && !errors.containsKey(TeacherColumn.ORGANIZATION)) {
            if (isInternal && !TeacherOrganization.isTluName(row.getOrganization())) {
                errors.put(TeacherColumn.ORGANIZATION, ErrorCode.ORGANIZATION_NOT_MATCH_EMAIL);
            } else if (isExternal && TeacherOrganization.isTluName(row.getOrganization())) {
                errors.put(TeacherColumn.ORGANIZATION, ErrorCode.ORGANIZATION_NOT_MATCH_EMAIL);
            }
        }

        // Kiểm tra ngành
        if (isInternal) {
            if (row.getMajor().isEmpty()) {
                errors.put(TeacherColumn.MAJOR, ErrorCode.MAJOR_EMPTY);
            } else if (!majorMap.containsKey(TextNormalizer.toLowerKey(row.getMajor()))) {
                errors.put(TeacherColumn.MAJOR, ErrorCode.MAJOR_INVALID);
            }
        }

        return errors;
    }

    private static void check(Map<TeacherColumn, ErrorCode> errors, TeacherColumn column, String value,
                              Pattern pattern, ErrorCode emptyError, ErrorCode invalidError) {
        if (value.isEmpty()) {
            errors.put(column, emptyError);
        } else if (value.length() > MAX_LENGTH || !pattern.matcher(value).matches()) {
            errors.put(column, invalidError);
        }
    }
}


package com.example.tlu_gpms_system.features.advisor.dto.response;

import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SemesterAdvisorResponse {

    Long id;                    // ID bản ghi semester_advisor
    UUID publicId;              // publicId của bản ghi phân công
    Long teacherId;             // ID giảng viên
    UUID teacherPublicId;       // publicId của giảng viên
    String teacherCode;         // Mã GV
    String name;                // Họ và tên mộc: "Trần Quốc Bảo"
    String fullNameWithTitle;   // Họ và tên kèm học vị: "PGS.TS. Trần Quốc Bảo"
    String displayName;         // Alias của fullNameWithTitle
    Long academicTitleId;       // ID học hàm/học vị
    String academicTitle;       // "PGS.TS."
    String academicTitleName;   // "Phó Giáo sư"
    String email;               // Email giảng viên
    String phone;               // Số điện thoại
    String organization;        // Đơn vị công tác
    String majorName;           // Tên ngành (nếu trong trường)
    Boolean isInternal;         // true: trong trường, false: ngoài trường
    String unitType;            // "INTERNAL" | "EXTERNAL"
    Integer maxStudents;        // Hạn mức SV tối đa nhận hướng dẫn kỳ này
    String status;              // Trạng thái phân công: ACTIVE
    String assignedByName;      // Người thực hiện phân công
    LocalDateTime createdAt;    // Thời điểm phân công

    public static SemesterAdvisorResponse fromEntity(SemesterAdvisor sa) {
        if (sa == null) {
            return null;
        }
        Teacher teacher = sa.getTeacher();
        Account account = teacher != null ? teacher.getAccount() : null;
        AcademicTitle title = teacher != null ? teacher.getAcademicTitle() : null;

        String firstName = account != null ? account.getFirstName() : null;
        String lastName = account != null ? account.getLastName() : null;
        String fullName = null;
        if (firstName != null && !firstName.isBlank() && lastName != null && !lastName.isBlank()) {
            fullName = (firstName.trim() + " " + lastName.trim()).trim();
        } else if (lastName != null && !lastName.isBlank()) {
            fullName = lastName.trim();
        } else if (firstName != null && !firstName.isBlank()) {
            fullName = firstName.trim();
        }

        String academicTitleAbbr = title != null ? title.getAbbreviation() : null;
        String fullNameWithTitle = (academicTitleAbbr != null)
                ? (academicTitleAbbr + " " + (fullName != null ? fullName : "")).trim()
                : fullName;

        boolean isInternal = teacher != null && teacher.getOrganization() != null && TeacherOrganization.isTluName(teacher.getOrganization());

        Account assignedBy = sa.getAssignedBy();
        String assignedByName = null;
        if (assignedBy != null) {
            assignedByName = ((assignedBy.getFirstName() != null ? assignedBy.getFirstName() : "") + " " +
                    (assignedBy.getLastName() != null ? assignedBy.getLastName() : "")).trim();
            if (assignedByName.isBlank()) {
                assignedByName = assignedBy.getEmail();
            }
        }

        return SemesterAdvisorResponse.builder()
                .id(sa.getId())
                .publicId(sa.getPublicId())
                .teacherId(teacher != null ? teacher.getId() : null)
                .teacherPublicId(teacher != null ? teacher.getPublicId() : null)
                .teacherCode(teacher != null ? teacher.getTeacherCode() : null)
                .name(fullName)
                .fullNameWithTitle(fullNameWithTitle)
                .displayName(fullNameWithTitle)
                .academicTitleId(title != null ? title.getId() : null)
                .academicTitle(academicTitleAbbr)
                .academicTitleName(title != null ? title.getName() : null)
                .email(account != null ? account.getEmail() : null)
                .phone(account != null ? account.getPhone() : null)
                .organization(teacher != null ? teacher.getOrganization() : null)
                .majorName(teacher != null && teacher.getMajor() != null ? teacher.getMajor().getName() : null)
                .isInternal(isInternal)
                .unitType(isInternal ? "INTERNAL" : "EXTERNAL")
                .maxStudents(sa.getMaxStudents())
                .status(sa.getStatus() != null ? sa.getStatus().name() : null)
                .assignedByName(assignedByName)
                .createdAt(sa.getCreatedAt())
                .build();
    }
}


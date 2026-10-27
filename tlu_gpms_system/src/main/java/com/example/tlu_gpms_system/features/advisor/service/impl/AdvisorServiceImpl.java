package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorExcelReader;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorRowData;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorServiceImpl implements AdvisorService {

    private static final String EMAIL_PATTERN = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
    private static final int DEFAULT_MAX_STUDENTS = 10;

    private final SemesterRepository semesterRepository;
    private final TeacherRepository teacherRepository;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final AuthenticationService authenticationService;
    private final NotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public void assignAdvisors(String semesterId, AssignAdvisorsRequest request) {
        if (request == null || request.getTeacherIds() == null || request.getTeacherIds().isEmpty()) {
            throw new AppException(ErrorCode.TEACHER_LIST_EMPTY);
        }

        Account currentAccount = authenticationService.getAccountInfo();
        Semester semester = findSemester(semesterId);
        validateSemesterEditable(semester);

        List<Long> teacherIds = request.getTeacherIds();
        List<Teacher> teachers = teacherRepository.findAllById(teacherIds);

        long distinctRequestedCount = teacherIds.stream().distinct().count();
        if (teachers.size() != distinctRequestedCount) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }

        // Kiểm tra từng giảng viên có tài khoản hợp lệ và có vai trò giảng viên
        for (Teacher teacher : teachers) {
            Account account = teacher.getAccount();
            if (account == null || !Boolean.TRUE.equals(account.getStatus())) {
                throw new AppException(ErrorCode.TEACHER_ACCOUNT_INACTIVE);
            }
            if (!hasTeacherRole(account)) {
                throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
            }
        }

        int maxStudents = (request.getMaxStudentsPerTeacher() != null && request.getMaxStudentsPerTeacher() > 0)
                ? request.getMaxStudentsPerTeacher()
                : DEFAULT_MAX_STUDENTS;

        // Bỏ qua hoặc cập nhật bản ghi đã có; thêm mới bản ghi chưa có
        List<SemesterAdvisor> existingAdvisors = semesterAdvisorRepository
                .findBySemesterIdAndTeacherIdIn(semester.getId(), teacherIds);

        Map<Long, SemesterAdvisor> existingMap = existingAdvisors.stream()
                .collect(Collectors.toMap(sa -> sa.getTeacher().getId(), Function.identity()));

        List<SemesterAdvisor> toSave = new ArrayList<>();
        for (Teacher teacher : teachers) {
            SemesterAdvisor advisor = existingMap.get(teacher.getId());
            if (advisor != null) {
                advisor.setMaxStudents(maxStudents);
                advisor.setStatus(ActiveStatus.ACTIVE);
                advisor.setAssignedBy(currentAccount);
            } else {
                advisor = SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .maxStudents(maxStudents)
                        .status(ActiveStatus.ACTIVE)
                        .assignedBy(currentAccount)
                        .build();
            }
            toSave.add(advisor);
        }

        semesterAdvisorRepository.saveAll(toSave);

        // Gửi thông báo đến từng giảng viên được phân công
        String notificationMessage = String.format("Thầy/Cô đã được thêm vào danh sách Giáo viên hướng dẫn cho %s", semester.getName());
        for (Teacher teacher : teachers) {
            try {
                notificationService.pushNotification(notificationMessage, teacher.getAccount());
            } catch (Exception e) {
                log.warn("Không gửi được thông báo tới giảng viên {}: {}", teacher.getAccount().getEmail(), e.getMessage());
            }
        }

        // Audit Log
        log.info("Cấu hình GVHD thủ công thành công: người thực hiện = {} ({}), học kỳ = {} (id={}), số lượng GV = {}",
                currentAccount.getEmail(), currentAccount.getId(), semester.getName(), semester.getId(), teachers.size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherImportResponse importAdvisorsExcel(String semesterId, MultipartFile file) {
        Account currentAccount = authenticationService.getAccountInfo();
        Semester semester = findSemester(semesterId);
        validateSemesterEditable(semester);

        List<AdvisorRowData> rows = AdvisorExcelReader.read(file);

        int totalRows = rows.size();
        int successCount = 0;
        int failedCount = 0;
        List<TeacherImportRowResult> errors = new ArrayList<>();

        for (AdvisorRowData row : rows) {
            String email = row.getEmail() != null ? row.getEmail().trim() : "";

            // Validate email
            if (email.isEmpty() || !email.matches(EMAIL_PATTERN)) {
                failedCount++;
                errors.add(TeacherImportRowResult.builder()
                        .rowNumber(row.getRowNumber())
                        .email(email)
                        .reason("Email không đúng định dạng")
                        .build());
                continue;
            }

            Optional<Teacher> teacherOpt = teacherRepository.findByEmail(email);
            if (teacherOpt.isEmpty()) {
                failedCount++;
                errors.add(TeacherImportRowResult.builder()
                        .rowNumber(row.getRowNumber())
                        .email(email)
                        .reason(ErrorCode.TEACHER_NOT_FOUND.getMessage())
                        .build());
                continue;
            }

            Teacher teacher = teacherOpt.get();
            Account account = teacher.getAccount();

            if (!hasTeacherRole(account)) {
                failedCount++;
                errors.add(TeacherImportRowResult.builder()
                        .rowNumber(row.getRowNumber())
                        .email(email)
                        .reason(ErrorCode.TEACHER_NOT_FOUND.getMessage())
                        .build());
                continue;
            }

            if (account == null || !Boolean.TRUE.equals(account.getStatus())) {
                failedCount++;
                errors.add(TeacherImportRowResult.builder()
                        .rowNumber(row.getRowNumber())
                        .email(email)
                        .reason(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getMessage())
                        .build());
                continue;
            }

            int quota = (row.getMaxStudents() != null && row.getMaxStudents() > 0)
                    ? row.getMaxStudents()
                    : DEFAULT_MAX_STUDENTS;

            Optional<SemesterAdvisor> existingOpt = semesterAdvisorRepository
                    .findBySemesterIdAndTeacherId(semester.getId(), teacher.getId());

            SemesterAdvisor advisor;
            if (existingOpt.isPresent()) {
                advisor = existingOpt.get();
                if (row.getMaxStudents() != null && row.getMaxStudents() > 0) {
                    advisor.setMaxStudents(quota);
                }
                advisor.setStatus(ActiveStatus.ACTIVE);
                advisor.setAssignedBy(currentAccount);
            } else {
                advisor = SemesterAdvisor.builder()
                        .semester(semester)
                        .teacher(teacher)
                        .maxStudents(quota)
                        .status(ActiveStatus.ACTIVE)
                        .assignedBy(currentAccount)
                        .build();
            }
            semesterAdvisorRepository.save(advisor);
            successCount++;

            // Gửi thông báo
            try {
                String notificationMessage = String.format("Thầy/Cô đã được thêm vào danh sách Giáo viên hướng dẫn cho %s", semester.getName());
                notificationService.pushNotification(notificationMessage, account);
            } catch (Exception e) {
                log.warn("Không gửi được thông báo tới giảng viên {}: {}", email, e.getMessage());
            }
        }

        // Audit Log
        log.info("Import GVHD từ Excel hoàn tất: người thực hiện = {} ({}), học kỳ = {} (id={}), tổng dòng = {}, thành công = {}, thất bại = {}",
                currentAccount.getEmail(), currentAccount.getId(), semester.getName(), semester.getId(), totalRows, successCount, failedCount);

        return TeacherImportResponse.builder()
                .totalRows(totalRows)
                .successCount(successCount)
                .failedCount(failedCount)
                .errors(errors)
                .build();
    }

    private Semester findSemester(String semesterIdStr) {
        if (semesterIdStr == null || semesterIdStr.isBlank()) {
            throw new AppException(ErrorCode.SEMESTER_NOT_FOUND);
        }
        try {
            Long id = Long.parseLong(semesterIdStr);
            Optional<Semester> semesterOpt = semesterRepository.findById(id);
            if (semesterOpt.isPresent()) {
                return semesterOpt.get();
            }
        } catch (NumberFormatException ignored) {
        }
        try {
            UUID publicId = UUID.fromString(semesterIdStr);
            Optional<Semester> semesterOpt = semesterRepository.findByPublicId(publicId);
            if (semesterOpt.isPresent()) {
                return semesterOpt.get();
            }
        } catch (IllegalArgumentException ignored) {
        }
        throw new AppException(ErrorCode.SEMESTER_NOT_FOUND);
    }

    private void validateSemesterEditable(Semester semester) {
        if (semester.getStatus() != SemesterStatus.UPCOMING && semester.getStatus() != SemesterStatus.ONGOING) {
            throw new AppException(ErrorCode.SEMESTER_NOT_EDITABLE);
        }
    }

    private boolean hasTeacherRole(Account account) {
        if (account == null || account.getRoles() == null || account.getRoles().isEmpty()) {
            return false;
        }
        return account.getRoles().stream()
                .anyMatch(r -> !"STUDENT".equalsIgnoreCase(r.getName()));
    }
}

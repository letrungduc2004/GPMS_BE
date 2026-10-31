package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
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

    private static final List<String> ACADEMIC_TITLES = List.of(
            "PGS.TS.", "PGS.TS", "GS.TS.", "GS.TS",
            "PGS.", "PGS", "GS.", "GS",
            "TS.", "TS", "ThS.", "ThS", "Ths.", "Ths",
            "CN.", "CN", "KS.", "KS"
    );

    private final SemesterRepository semesterRepository;
    private final TeacherRepository teacherRepository;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final AuthenticationService authenticationService;
    private final NotificationService notificationService;
    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;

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
        int skippedCount = 0;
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

            // 1. Kiểm tra Teacher trong hệ thống
            Optional<Teacher> teacherOpt = teacherRepository.findByEmail(email);
            Teacher teacher;

            if (teacherOpt.isPresent()) {
                teacher = teacherOpt.get();
                Account account = teacher.getAccount();

                if (account == null || !Boolean.TRUE.equals(account.getStatus())) {
                    failedCount++;
                    errors.add(TeacherImportRowResult.builder()
                            .rowNumber(row.getRowNumber())
                            .email(email)
                            .reason(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getMessage())
                            .build());
                    continue;
                }

                if (!hasTeacherRole(account)) {
                    failedCount++;
                    errors.add(TeacherImportRowResult.builder()
                            .rowNumber(row.getRowNumber())
                            .email(email)
                            .reason("Tài khoản không có vai trò giảng viên")
                            .build());
                    continue;
                }

                // Cập nhật teacherCode nếu hiện tại chưa có mà trong file có
                String rowCode = row.getTeacherCode() != null ? row.getTeacherCode().trim() : "";
                if (!rowCode.isEmpty() && (teacher.getTeacherCode() == null || teacher.getTeacherCode().isBlank())) {
                    if (!teacherRepository.existsByTeacherCode(rowCode)) {
                        teacher.setTeacherCode(rowCode);
                        teacherRepository.save(teacher);
                    }
                }
            } else {
                // GV chưa có trong hệ thống -> Thêm mới vào hệ thống
                // Kiểm tra xem đã có Account với email này chưa
                Optional<Account> accountOpt = accountRepository.findByEmail(email);
                Account account;

                if (accountOpt.isPresent()) {
                    account = accountOpt.get();
                    if (!Boolean.TRUE.equals(account.getStatus())) {
                        failedCount++;
                        errors.add(TeacherImportRowResult.builder()
                                .rowNumber(row.getRowNumber())
                                .email(email)
                                .reason(ErrorCode.TEACHER_ACCOUNT_INACTIVE.getMessage())
                                .build());
                        continue;
                    }

                    // Nếu tài khoản chỉ có role STUDENT thì chặn lại
                    if (account.getRoles() != null && !account.getRoles().isEmpty()
                            && account.getRoles().stream().allMatch(r -> "STUDENT".equalsIgnoreCase(r.getName()))) {
                        failedCount++;
                        errors.add(TeacherImportRowResult.builder()
                                .rowNumber(row.getRowNumber())
                                .email(email)
                                .reason("Email đã được sử dụng bởi tài khoản sinh viên")
                                .build());
                        continue;
                    }
                } else {
                    String rawFullName = row.getFullName() != null ? row.getFullName().trim() : "";
                    String cleanName = removeAcademicTitle(rawFullName);
                    String[] nameParts = splitName(cleanName, email);

                    account = Account.builder()
                            .email(email)
                            .firstName(nameParts[0])
                            .lastName(nameParts[1])
                            .status(true)
                            .roles(new HashSet<>())
                            .build();
                }

                ensureSupervisorRole(account);
                account = accountRepository.save(account);

                // Kiểm tra mã giảng viên nếu có
                String rowCode = row.getTeacherCode() != null && !row.getTeacherCode().isBlank()
                        ? row.getTeacherCode().trim()
                        : null;

                if (rowCode != null && teacherRepository.existsByTeacherCode(rowCode)) {
                    failedCount++;
                    errors.add(TeacherImportRowResult.builder()
                            .rowNumber(row.getRowNumber())
                            .email(email)
                            .reason("Mã giảng viên " + rowCode + " đã tồn tại trong hệ thống")
                            .build());
                    continue;
                }

                String rawFullName = row.getFullName() != null ? row.getFullName().trim() : "";
                String academicTitle = extractAcademicTitle(rawFullName);
                String organization = email.toLowerCase().endsWith("@tlu.edu.vn")
                        ? TeacherOrganization.TLU_NAME
                        : "Ngoài trường";

                teacher = Teacher.builder()
                        .account(account)
                        .teacherCode(rowCode)
                        .academicTitle(academicTitle)
                        .organization(organization)
                        .build();

                teacher = teacherRepository.save(teacher);
                log.info("Thêm giảng viên mới vào hệ thống: email={}, code={}, org={}", email, rowCode, organization);
            }

            // 2. Kiểm tra danh sách GVHD kì này
            Optional<SemesterAdvisor> existingOpt = semesterAdvisorRepository
                    .findBySemesterIdAndTeacherId(semester.getId(), teacher.getId());

            if (existingOpt.isPresent()) {
                // ĐÃ CÓ TRONG KÌ NÀY -> BỎ QUA
                skippedCount++;
                log.info("Giảng viên {} đã có trong danh sách HD kì {}, bỏ qua", email, semester.getName());
                continue;
            }

            // CHƯA CÓ TRONG KÌ NÀY -> THÊM VÀO DSHD KÌ NÀY
            int quota = resolveQuota(email, row.getMaxStudents());

            SemesterAdvisor advisor = SemesterAdvisor.builder()
                    .semester(semester)
                    .teacher(teacher)
                    .maxStudents(quota)
                    .status(ActiveStatus.ACTIVE)
                    .assignedBy(currentAccount)
                    .build();

            semesterAdvisorRepository.save(advisor);
            successCount++;

            // Gửi thông báo
            try {
                String notificationMessage = String.format("Thầy/Cô đã được thêm vào danh sách Giáo viên hướng dẫn cho %s", semester.getName());
                notificationService.pushNotification(notificationMessage, teacher.getAccount());
            } catch (Exception e) {
                log.warn("Không gửi được thông báo tới giảng viên {}: {}", email, e.getMessage());
            }
        }

        // Audit Log
        log.info("Import GVHD từ Excel hoàn tất: người thực hiện = {} ({}), học kỳ = {} (id={}), tổng dòng = {}, thành công = {}, bỏ qua = {}, thất bại = {}",
                currentAccount.getEmail(), currentAccount.getId(), semester.getName(), semester.getId(), totalRows, successCount, skippedCount, failedCount);

        return TeacherImportResponse.builder()
                .totalRows(totalRows)
                .successCount(successCount)
                .skippedCount(skippedCount)
                .failedCount(failedCount)
                .errors(errors)
                .build();
    }

    private int resolveQuota(String email, Integer requestedQuota) {
        if (requestedQuota != null && requestedQuota > 0) {
            return requestedQuota;
        }
        TeacherOrganization org = TeacherOrganization.ofEmail(email);
        if (org != null && org.getDefaultAmount() != null) {
            return org.getDefaultAmount().intValue();
        }
        return DEFAULT_MAX_STUDENTS;
    }

    private void ensureSupervisorRole(Account account) {
        if (account.getRoles() == null) {
            account.setRoles(new HashSet<>());
        }
        boolean hasSupervisor = account.getRoles().stream()
                .anyMatch(r -> com.example.tlu_gpms_system.common.enums.Role.SUPERVISOR.name().equalsIgnoreCase(r.getName()));
        if (!hasSupervisor) {
            Role role = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.SUPERVISOR.name())
                    .orElseGet(() -> {
                        Role r = new Role();
                        r.setName(com.example.tlu_gpms_system.common.enums.Role.SUPERVISOR.name());
                        return r;
                    });
            account.getRoles().add(role);
        }
    }

    private String extractAcademicTitle(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return null;
        }
        String trimmed = fullName.trim();
        for (String title : ACADEMIC_TITLES) {
            if (trimmed.regionMatches(true, 0, title, 0, title.length())) {
                return title;
            }
        }
        return null;
    }

    private String removeAcademicTitle(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        String trimmed = fullName.trim();
        for (String title : ACADEMIC_TITLES) {
            if (trimmed.regionMatches(true, 0, title, 0, title.length())) {
                return trimmed.substring(title.length()).trim();
            }
        }
        return trimmed;
    }

    private String[] splitName(String name, String fallbackEmail) {
        if (name == null || name.isBlank()) {
            String prefix = fallbackEmail.contains("@")
                    ? fallbackEmail.substring(0, fallbackEmail.indexOf('@'))
                    : fallbackEmail;
            return new String[]{"", prefix};
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return new String[]{"", parts[0]};
        }
        String lastName = parts[parts.length - 1];
        String firstName = String.join(" ", Arrays.copyOfRange(parts, 0, parts.length - 1));
        return new String[]{firstName, lastName};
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

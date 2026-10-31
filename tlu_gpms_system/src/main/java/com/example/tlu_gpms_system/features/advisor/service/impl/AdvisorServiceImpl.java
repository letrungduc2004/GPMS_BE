package com.example.tlu_gpms_system.features.advisor.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.AdvisorTitleQuotaRepository;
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
    private final AdvisorTitleQuotaRepository advisorTitleQuotaRepository;
    private final AcademicTitleRepository academicTitleRepository;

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

        Integer requestedMax = (request.getMaxStudentsPerTeacher() != null && request.getMaxStudentsPerTeacher() > 0)
                ? request.getMaxStudentsPerTeacher()
                : null;

        // Bỏ qua hoặc cập nhật bản ghi đã có; thêm mới bản ghi chưa có
        List<SemesterAdvisor> existingAdvisors = semesterAdvisorRepository
                .findBySemesterIdAndTeacherIdIn(semester.getId(), teacherIds);

        Map<Long, SemesterAdvisor> existingMap = existingAdvisors.stream()
                .collect(Collectors.toMap(sa -> sa.getTeacher().getId(), Function.identity()));

        List<SemesterAdvisor> toSave = new ArrayList<>();
        for (Teacher teacher : teachers) {
            Integer maxStudents = resolveQuota(teacher, semester, requestedMax);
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
                String academicTitleStr = extractAcademicTitle(rawFullName);
                AcademicTitle academicTitleEntity = findAcademicTitleByText(academicTitleStr);
                String organization = email.toLowerCase().endsWith("@tlu.edu.vn")
                        ? TeacherOrganization.TLU_NAME
                        : "Ngoài trường";

                // Tự động gán ngành theo TBM thực hiện (nếu là GV trong trường)
                com.example.tlu_gpms_system.features.faculty.entity.Major majorOfCreator = null;
                if (TeacherOrganization.isTluName(organization) && currentAccount != null) {
                    Optional<Teacher> creatorTeacherOpt = teacherRepository.findByEmail(currentAccount.getEmail());
                    if (creatorTeacherOpt.isPresent()) {
                        majorOfCreator = creatorTeacherOpt.get().getMajor();
                    }
                }

                teacher = Teacher.builder()
                        .account(account)
                        .teacherCode(rowCode)
                        .academicTitle(academicTitleEntity)
                        .organization(organization)
                        .major(majorOfCreator)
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

            // CHƯA CÓ TRONG KÌ NÀY -> THÊM VÀO DSHD KÌ NÀY (tính theo hạn mức chức danh)
            Integer quota = resolveQuota(teacher, semester, row.getMaxStudents());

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

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER')")
    public List<TeacherResponse> getAvailableTeachers(String semesterId) {
        return getAvailableTeachers(semesterId, null);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER')")
    public List<TeacherResponse> getAvailableTeachers(String semesterId, String keyword) {
        Semester semester = findSemester(semesterId);
        List<Teacher> teachers = teacherRepository.findAvailableTeachersForSemester(semester.getId());
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        return teachers.stream()
                .filter(t -> {
                    if (kw == null || kw.isEmpty()) return true;
                    Account acc = t.getAccount();
                    String fullName = ((acc != null && acc.getFirstName() != null ? acc.getFirstName() : "") + " " +
                            (acc != null && acc.getLastName() != null ? acc.getLastName() : "")).trim().toLowerCase();
                    String email = acc != null && acc.getEmail() != null ? acc.getEmail().toLowerCase() : "";
                    String code = t.getTeacherCode() != null ? t.getTeacherCode().toLowerCase() : "";
                    String org = t.getOrganization() != null ? t.getOrganization().toLowerCase() : "";
                    String major = t.getMajor() != null && t.getMajor().getName() != null ? t.getMajor().getName().toLowerCase() : "";
                    return fullName.contains(kw) || email.contains(kw) || code.contains(kw) || org.contains(kw) || major.contains(kw);
                })
                .map(TeacherResponse::fromEntity)
                .toList();
    }

    // ================================= DANH SÁCH GVHD ĐÃ PHÂN CÔNG =================================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER')")
    public List<SemesterAdvisorResponse> getAssignedAdvisors(String semesterId, String keyword) {
        Semester semester = findSemester(semesterId);
        List<SemesterAdvisor> advisors = semesterAdvisorRepository.findAllBySemesterId(semester.getId());
        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        return advisors.stream()
                .filter(sa -> {
                    if (kw == null || kw.isEmpty()) return true;
                    Teacher t = sa.getTeacher();
                    if (t == null) return false;
                    Account acc = t.getAccount();
                    String fullName = ((acc != null && acc.getFirstName() != null ? acc.getFirstName() : "") + " " +
                            (acc != null && acc.getLastName() != null ? acc.getLastName() : "")).trim().toLowerCase();
                    String email = acc != null && acc.getEmail() != null ? acc.getEmail().toLowerCase() : "";
                    String code = t.getTeacherCode() != null ? t.getTeacherCode().toLowerCase() : "";
                    String org = t.getOrganization() != null ? t.getOrganization().toLowerCase() : "";
                    String major = t.getMajor() != null && t.getMajor().getName() != null ? t.getMajor().getName().toLowerCase() : "";
                    return fullName.contains(kw) || email.contains(kw) || code.contains(kw) || org.contains(kw) || major.contains(kw);
                })
                .map(SemesterAdvisorResponse::fromEntity)
                .toList();
    }

    // ================================= THIẾT LẬP HẠN MỨC THEO CHỨC DANH =================================

    @Override
    @Transactional(readOnly = true)
    public List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(String semesterId) {
        Long semId = null;
        if (semesterId != null && !semesterId.isBlank()) {
            try {
                Semester sem = findSemester(semesterId);
                semId = sem.getId();
            } catch (Exception ignored) {
            }
        }

        List<AdvisorTitleQuota> entities = Collections.emptyList();
        if (semId != null) {
            entities = advisorTitleQuotaRepository.findBySemesterId(semId);
        }
        if (entities.isEmpty()) {
            entities = advisorTitleQuotaRepository.findBySemesterIsNull();
        }

        if (!entities.isEmpty()) {
            return entities.stream().map(this::toQuotaDTO).toList();
        }

        return defaultTitleQuotas();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(String semesterId, List<AdvisorTitleQuotaDTO> dtoList) {
        if (dtoList == null || dtoList.isEmpty()) {
            return getAdvisorTitleQuotas(semesterId);
        }

        Semester semester = null;
        if (semesterId != null && !semesterId.isBlank()) {
            try {
                semester = findSemester(semesterId);
            } catch (Exception ignored) {
            }
        }

        List<AcademicTitle> allAcademicTitles = Collections.emptyList();
        try {
            allAcademicTitles = academicTitleRepository.findAll();
        } catch (Exception ignored) {
        }
        Map<Long, AcademicTitle> titleById = new HashMap<>();
        Map<String, AcademicTitle> titleByCode = new HashMap<>();
        Map<String, AcademicTitle> titleByAbbr = new HashMap<>();
        for (AcademicTitle t : allAcademicTitles) {
            if (t.getId() != null) titleById.put(t.getId(), t);
            if (t.getCode() != null) titleByCode.put(t.getCode().toUpperCase(), t);
            if (t.getAbbreviation() != null) titleByAbbr.put(t.getAbbreviation(), t);
        }

        List<AdvisorTitleQuota> existing = semester != null
                ? advisorTitleQuotaRepository.findBySemesterId(semester.getId())
                : advisorTitleQuotaRepository.findBySemesterIsNull();

        Map<String, AdvisorTitleQuota> existingMap = new HashMap<>();
        Map<Long, AdvisorTitleQuota> existingByTitleId = new HashMap<>();
        for (AdvisorTitleQuota q : existing) {
            String cat = normalizeTitleCategory(q.getAcademicTitle());
            if (cat != null) {
                existingMap.put(cat, q);
            }
            if (q.getAcademicTitleRef() != null && q.getAcademicTitleRef().getId() != null) {
                existingByTitleId.put(q.getAcademicTitleRef().getId(), q);
            }
        }

        List<AdvisorTitleQuota> toSave = new ArrayList<>();
        for (AdvisorTitleQuotaDTO dto : dtoList) {
            String category = normalizeTitleCategory(dto.getAcademicTitle() != null ? dto.getAcademicTitle() : dto.getTitleCode());
            AcademicTitle ref = null;
            if (dto.getAcademicTitleId() != null) {
                ref = titleById.get(dto.getAcademicTitleId());
            }
            if (ref == null && dto.getTitleCode() != null) {
                ref = titleByCode.get(dto.getTitleCode().toUpperCase());
            }
            if (ref == null && category != null) {
                ref = titleByAbbr.get(category);
            }

            if (ref != null && category == null) {
                category = normalizeTitleCategory(ref.getAbbreviation());
            }

            AdvisorTitleQuota entity = null;
            if (dto.getAcademicTitleId() != null) {
                entity = existingByTitleId.get(dto.getAcademicTitleId());
            }
            if (entity == null && category != null) {
                entity = existingMap.get(category);
            }
            if (entity == null && dto.getId() != null) {
                entity = existing.stream().filter(e -> dto.getId().equals(e.getId())).findFirst().orElse(null);
            }

            String finalCode = dto.getTitleCode() != null ? dto.getTitleCode() : (ref != null ? ref.getCode() : defaultTitleCode(category));
            String finalName = dto.getTitleName() != null ? dto.getTitleName() : (ref != null ? ref.getName() : defaultTitleName(category));
            String finalAbbr = dto.getAcademicTitle() != null ? dto.getAcademicTitle() : (ref != null ? ref.getAbbreviation() : (category != null ? category : "ThS."));

            if (entity != null) {
                entity.setInternalQuota(dto.getInternalQuota());
                entity.setExternalQuota(dto.getExternalQuota());
                if (finalName != null) entity.setTitleName(finalName);
                if (finalAbbr != null) entity.setAcademicTitle(finalAbbr);
                if (finalCode != null) entity.setTitleCode(finalCode);
                if (ref != null) entity.setAcademicTitleRef(ref);
            } else {
                entity = AdvisorTitleQuota.builder()
                        .semester(semester)
                        .academicTitleRef(ref)
                        .titleCode(finalCode != null ? finalCode : "MASTER")
                        .titleName(finalName != null ? finalName : "Thạc sĩ")
                        .academicTitle(finalAbbr != null ? finalAbbr : "ThS.")
                        .internalQuota(dto.getInternalQuota())
                        .externalQuota(dto.getExternalQuota())
                        .build();
            }
            toSave.add(entity);
        }

        advisorTitleQuotaRepository.saveAll(toSave);
        List<AdvisorTitleQuotaDTO> savedDtos = toSave.stream().map(this::toQuotaDTO).toList();

        // Đồng bộ hạn mức mới vào bảng danh sách giáo viên hướng dẫn trong kỳ (semester_advisor)
        Semester targetSemester = semester;
        if (targetSemester == null) {
            targetSemester = semesterRepository.findFirstByStatus(SemesterStatus.ONGOING).orElse(null);
        }
        if (targetSemester != null) {
            List<SemesterAdvisor> advisors = semesterAdvisorRepository.findAllBySemesterId(targetSemester.getId());
            if (!advisors.isEmpty()) {
                for (SemesterAdvisor sa : advisors) {
                    try {
                        Integer newQuota = resolveQuotaWithQuotas(sa.getTeacher(), savedDtos, null);
                        sa.setMaxStudents(newQuota);
                    } catch (Exception e) {
                        log.warn("Lỗi khi đồng bộ quota cho GVHD {}: {}", sa.getId(), e.getMessage());
                    }
                }
                semesterAdvisorRepository.saveAll(advisors);
                log.info("Đã đồng bộ hạn mức mới cho {} GVHD trong kỳ {}", advisors.size(), targetSemester.getName());
            }
        }

        return savedDtos;
    }

    private AdvisorTitleQuotaDTO toQuotaDTO(AdvisorTitleQuota q) {
        return AdvisorTitleQuotaDTO.builder()
                .id(q.getId())
                .academicTitleId(q.getAcademicTitleRef() != null ? q.getAcademicTitleRef().getId() : null)
                .titleCode(q.getTitleCode())
                .titleName(q.getTitleName())
                .academicTitle(q.getAcademicTitle())
                .internalQuota(q.getInternalQuota())
                .externalQuota(q.getExternalQuota())
                .build();
    }

    private List<AdvisorTitleQuotaDTO> defaultTitleQuotas() {
        try {
            List<AcademicTitle> titles = academicTitleRepository.findAllByOrderBySortOrderAsc();
            if (titles != null && !titles.isEmpty()) {
                return titles.stream().map(t -> AdvisorTitleQuotaDTO.builder()
                        .academicTitleId(t.getId())
                        .titleCode(t.getCode())
                        .titleName(t.getName())
                        .academicTitle(t.getAbbreviation())
                        .internalQuota(null)
                        .externalQuota(null)
                        .build()).toList();
            }
        } catch (Exception ignored) {
        }
        return List.of(
                AdvisorTitleQuotaDTO.builder().titleCode("MASTER").titleName("Thạc sĩ").academicTitle("ThS.").internalQuota(null).externalQuota(null).build(),
                AdvisorTitleQuotaDTO.builder().titleCode("DOCTOR").titleName("Tiến sĩ").academicTitle("TS.").internalQuota(null).externalQuota(null).build(),
                AdvisorTitleQuotaDTO.builder().titleCode("ASSOCIATE_PROFESSOR").titleName("Phó Giáo sư").academicTitle("PGS.TS.").internalQuota(null).externalQuota(null).build(),
                AdvisorTitleQuotaDTO.builder().titleCode("PROFESSOR").titleName("Giáo sư").academicTitle("GS.TS.").internalQuota(null).externalQuota(null).build()
        );
    }

    private String normalizeTitleCategory(String title) {
        if (title == null || title.isBlank()) return null;
        String t = title.trim();
        if (t.contains("PGS") || t.equalsIgnoreCase("Phó Giáo sư")) return "PGS.TS.";
        if (t.contains("GS") || t.equalsIgnoreCase("Giáo sư")) return "GS.TS.";
        if (t.contains("TS") || t.equalsIgnoreCase("Tiến sĩ") || t.equalsIgnoreCase("Tiến sỹ")) return "TS.";
        if (t.contains("ThS") || t.contains("Ths") || t.equalsIgnoreCase("Thạc sĩ") || t.equalsIgnoreCase("Thạc sỹ")) return "ThS.";
        return t;
    }

    private String defaultTitleCode(String category) {
        if ("PGS.TS.".equals(category)) return "ASSOCIATE_PROFESSOR";
        if ("GS.TS.".equals(category)) return "PROFESSOR";
        if ("TS.".equals(category)) return "DOCTOR";
        return "MASTER";
    }

    private String defaultTitleName(String category) {
        if ("PGS.TS.".equals(category)) return "Phó Giáo sư";
        if ("GS.TS.".equals(category)) return "Giáo sư";
        if ("TS.".equals(category)) return "Tiến sĩ";
        return "Thạc sĩ";
    }

    private int defaultInternalQuota(String category) {
        if ("PGS.TS.".equals(category)) return 8;
        if ("GS.TS.".equals(category)) return 10;
        if ("TS.".equals(category)) return 7;
        return 5;
    }

    private int defaultExternalQuota(String category) {
        if ("PGS.TS.".equals(category)) return 5;
        if ("GS.TS.".equals(category)) return 6;
        if ("TS.".equals(category)) return 4;
        return 3;
    }

    private Integer resolveQuota(Teacher teacher, Semester semester, Integer requestedQuota) {
        if (requestedQuota != null && requestedQuota > 0) {
            return requestedQuota;
        }
        List<AdvisorTitleQuotaDTO> quotas = getAdvisorTitleQuotas(semester != null ? String.valueOf(semester.getId()) : null);
        return resolveQuotaWithQuotas(teacher, quotas, requestedQuota);
    }

    private Integer resolveQuotaWithQuotas(Teacher teacher, List<AdvisorTitleQuotaDTO> quotas, Integer requestedQuota) {
        if (requestedQuota != null && requestedQuota > 0) {
            return requestedQuota;
        }
        if (quotas == null || quotas.isEmpty()) {
            return null;
        }

        boolean isInternal = teacher.getOrganization() != null && TeacherOrganization.isTluName(teacher.getOrganization());
        if (!isInternal && teacher.getAccount() != null && teacher.getAccount().getEmail() != null) {
            isInternal = teacher.getAccount().getEmail().toLowerCase().endsWith("@tlu.edu.vn");
        }

        // Khớp trực tiếp qua academicTitle entity ID nếu có
        if (teacher.getAcademicTitle() != null && teacher.getAcademicTitle().getId() != null) {
            Long titleId = teacher.getAcademicTitle().getId();
            for (AdvisorTitleQuotaDTO q : quotas) {
                if (titleId.equals(q.getAcademicTitleId())) {
                    return isInternal ? q.getInternalQuota() : q.getExternalQuota();
                }
            }
        }

        String rawTitle = teacher.getAcademicTitleString();
        if (rawTitle == null || rawTitle.isBlank()) {
            if (teacher.getAccount() != null) {
                String fullName = ((teacher.getAccount().getFirstName() != null ? teacher.getAccount().getFirstName() : "") + " " +
                        (teacher.getAccount().getLastName() != null ? teacher.getAccount().getLastName() : "")).trim();
                rawTitle = extractAcademicTitle(fullName);
            }
        }

        String category = normalizeTitleCategory(rawTitle);

        for (AdvisorTitleQuotaDTO q : quotas) {
            String qCategory = normalizeTitleCategory(q.getAcademicTitle() != null ? q.getAcademicTitle() : q.getTitleCode());
            if (Objects.equals(qCategory, category)) {
                return isInternal ? q.getInternalQuota() : q.getExternalQuota();
            }
        }

        return null;
    }

    private AcademicTitle findAcademicTitleByText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String t = text.trim();
        return academicTitleRepository.findByText(t)
                .or(() -> {
                    String cat = normalizeTitleCategory(t);
                    return cat != null ? academicTitleRepository.findByAbbreviation(cat) : Optional.empty();
                })
                .orElse(null);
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
        if (semester.getStatus() != SemesterStatus.ONGOING) {
            throw new AppException(ErrorCode.SEMESTER_NOT_EDITABLE);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public SemesterAdvisorResponse updateAdvisorQuota(String semesterId, String teacherOrAdvisorId, Integer maxStudents) {
        Account currentAccount = authenticationService.getAccountInfo();
        if (teacherOrAdvisorId == null || teacherOrAdvisorId.isBlank()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Semester semester = null;
        if (semesterId != null && !semesterId.isBlank() && !"current".equalsIgnoreCase(semesterId)) {
            semester = findSemester(semesterId);
        }

        SemesterAdvisor advisor = findSemesterAdvisor(semester != null ? semester.getId() : null, teacherOrAdvisorId.trim());
        if (advisor == null) {
            throw new AppException(ErrorCode.ADVISOR_NOT_FOUND);
        }

        if (semester == null) {
            semester = advisor.getSemester();
        }
        validateSemesterEditable(semester);

        advisor.setMaxStudents(maxStudents);
        advisor.setAssignedBy(currentAccount);
        advisor = semesterAdvisorRepository.save(advisor);

        log.info("Cập nhật hạn mức GVHD thành công: người thực hiện = {} ({}), học kỳ = {} (id={}), giảng viên = {} (id={}), hạn mức mới = {}",
                currentAccount.getEmail(), currentAccount.getId(), semester != null ? semester.getName() : "N/A", semester != null ? semester.getId() : null,
                advisor.getTeacher() != null && advisor.getTeacher().getAccount() != null ? advisor.getTeacher().getAccount().getEmail() : "N/A",
                advisor.getTeacher() != null ? advisor.getTeacher().getId() : null,
                maxStudents);

        return SemesterAdvisorResponse.fromEntity(advisor);
    }

    private SemesterAdvisor findSemesterAdvisor(Long semesterId, String teacherOrAdvisorId) {
        // 1. Thử parse ID số (có thể là advisor ID hoặc teacher ID)
        try {
            Long id = Long.parseLong(teacherOrAdvisorId);
            // Ưu tiên tìm theo semester_advisor.id
            Optional<SemesterAdvisor> saOpt = semesterAdvisorRepository.findById(id);
            if (saOpt.isPresent() && (semesterId == null || saOpt.get().getSemester().getId().equals(semesterId))) {
                return saOpt.get();
            }
            // Thử tìm theo teacher_id trong kỳ
            if (semesterId != null) {
                saOpt = semesterAdvisorRepository.findBySemesterIdAndTeacherId(semesterId, id);
                if (saOpt.isPresent()) {
                    return saOpt.get();
                }
            }
        } catch (NumberFormatException ignored) {
        }

        // 2. Thử parse UUID
        try {
            UUID uuid = UUID.fromString(teacherOrAdvisorId);
            Optional<SemesterAdvisor> saOpt = semesterAdvisorRepository.findByPublicId(uuid);
            if (saOpt.isPresent() && (semesterId == null || saOpt.get().getSemester().getId().equals(semesterId))) {
                return saOpt.get();
            }
            Optional<Teacher> teacherOpt = teacherRepository.findByPublicId(uuid);
            if (teacherOpt.isPresent() && semesterId != null) {
                return semesterAdvisorRepository.findBySemesterIdAndTeacherId(semesterId, teacherOpt.get().getId()).orElse(null);
            }
        } catch (IllegalArgumentException ignored) {
        }

        // 3. Thử tìm theo mã giảng viên teacherCode hoặc email
        Optional<Teacher> teacherOpt = teacherRepository.findByTeacherCode(teacherOrAdvisorId);
        if (teacherOpt.isEmpty()) {
            teacherOpt = teacherRepository.findByEmail(teacherOrAdvisorId);
        }
        if (teacherOpt.isPresent() && semesterId != null) {
            return semesterAdvisorRepository.findBySemesterIdAndTeacherId(semesterId, teacherOpt.get().getId()).orElse(null);
        }

        return null;
    }

    private boolean hasTeacherRole(Account account) {
        if (account == null || account.getRoles() == null || account.getRoles().isEmpty()) {
            return false;
        }
        return account.getRoles().stream()
                .anyMatch(r -> !"STUDENT".equalsIgnoreCase(r.getName()));
    }
}

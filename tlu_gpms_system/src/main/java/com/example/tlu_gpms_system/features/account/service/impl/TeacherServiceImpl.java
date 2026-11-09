package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.common.utils.excel.DuplicateUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportRowResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherColumn;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherExcelReader;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherRowData;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherRowValidator;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
public class TeacherServiceImpl implements TeacherService {

    private final AccountRepository accountRepository;
    private final TeacherRepository teacherRepository;
    private final RoleRepository roleRepository;
    private final MajorService majorService;
    private final SemesterService semesterService;
    private final MajorScopeResolver majorScopeResolver;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final AcademicTitleRepository academicTitleRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AcademicTitle> getAcademicTitles() {
        return academicTitleRepository.findAllByOrderBySortOrderAsc();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherResponse getTeacher(UUID publicId) {
        if (publicId == null) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        Teacher teacher = teacherRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
        return TeacherResponse.fromEntity(teacher);
    }

    @Override
    @Transactional(readOnly = true)
    public Teacher getTeacherEntity(UUID publicId) {
        if (publicId == null) {
            throw new AppException(ErrorCode.TEACHER_NOT_FOUND);
        }
        return teacherRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Teacher> findTeacherByEmail(String email) {
        return teacherRepository.findByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Teacher> getAllActiveTeacherEntities() {
        return teacherRepository.findAllActiveTeachers();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public MajorResponse getManagedMajor() {
        MajorScope scope = currentWriteScope();
        if (scope.all()) {
            return null;
        }
        return majorService.getAllMajorEntities().stream()
                .filter(scope::allows)
                .findFirst()
                .map(m -> new MajorResponse(m.getPublicId(), m.getCode(), m.getName()))
                .orElse(null);
    }

    // ================================= QUẢN LÝ DANH SÁCH GIẢNG VIÊN (PHÂN TRANG & LỌC) =================================
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public Page<TeacherResponse> getAllTeachers(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned,
            Pageable pageable
    ) {
        MajorScope scope = majorScopeResolver.current();

        Long targetSemesterId = null;
        if (semesterId != null) {
            targetSemesterId = semesterService.getSemesterEntity(semesterId).getId();
        } else {
            Optional<Semester> currentOpt = semesterService.findCurrentSemesterEntity();
            if (currentOpt.isPresent()) {
                targetSemesterId = currentOpt.get().getId();
            }
        }

        String normalizedUnitType = null;
        if (unitType != null && !unitType.isBlank()) {
            String u = unitType.trim();
            if ("INTERNAL".equalsIgnoreCase(u) || "Trong trường".equalsIgnoreCase(u) || "TRONG_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "INTERNAL";
            } else if ("EXTERNAL".equalsIgnoreCase(u) || "Ngoài trường".equalsIgnoreCase(u) || "NGOAI_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "EXTERNAL";
            }
        }

        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;

        Page<Teacher> page = teacherRepository.findAllTeachers(
                targetSemesterId,
                kw,
                majorId,
                normalizedUnitType,
                isAssigned,
                scope.all(),
                queryMajorIds(scope),
                pageable
        );

        final Set<Long> assignedTeacherIds;
        if (targetSemesterId != null) {
            assignedTeacherIds = semesterAdvisorRepository.findAllBySemesterId(targetSemesterId).stream()
                    .filter(sa -> sa.getStatus() == null || sa.getStatus() == ActiveStatus.ACTIVE)
                    .map(sa -> sa.getTeacher().getId())
                    .collect(Collectors.toSet());
        } else {
            assignedTeacherIds = Collections.emptySet();
        }

        return page.map(t -> TeacherResponse.fromEntity(t, assignedTeacherIds.contains(t.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public List<TeacherResponse> getAllTeachersList(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned
    ) {
        Long targetSemesterId = null;
        if (semesterId != null) {
            targetSemesterId = semesterService.getSemesterEntity(semesterId).getId();
        } else {
            Optional<Semester> currentOpt = semesterService.findCurrentSemesterEntity();
            if (currentOpt.isPresent()) {
                targetSemesterId = currentOpt.get().getId();
            }
        }

        String normalizedUnitType = null;
        if (unitType != null && !unitType.isBlank()) {
            String u = unitType.trim();
            if ("INTERNAL".equalsIgnoreCase(u) || "Trong trường".equalsIgnoreCase(u) || "TRONG_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "INTERNAL";
            } else if ("EXTERNAL".equalsIgnoreCase(u) || "Ngoài trường".equalsIgnoreCase(u) || "NGOAI_TRUONG".equalsIgnoreCase(u)) {
                normalizedUnitType = "EXTERNAL";
            }
        }

        final Set<Long> assignedTeacherIds;
        if (targetSemesterId != null) {
            assignedTeacherIds = semesterAdvisorRepository.findAllBySemesterId(targetSemesterId).stream()
                    .filter(sa -> sa.getStatus() == null || sa.getStatus() == ActiveStatus.ACTIVE)
                    .map(sa -> sa.getTeacher().getId())
                    .collect(Collectors.toSet());
        } else {
            assignedTeacherIds = Collections.emptySet();
        }

        List<Teacher> allTeachers = teacherRepository.findAllActiveTeachers();
        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : null;
        final String finalNormalizedUnitType = normalizedUnitType;

        return allTeachers.stream()
                .filter(t -> {
                    // Lọc theo keyword
                    if (kw != null) {
                        String tc = t.getTeacherCode() != null ? t.getTeacherCode().toLowerCase() : "";
                        String name = "";
                        if (t.getAccount() != null) {
                            String fn = t.getAccount().getFirstName() != null ? t.getAccount().getFirstName() : "";
                            String ln = t.getAccount().getLastName() != null ? t.getAccount().getLastName() : "";
                            name = (fn + " " + ln).trim().toLowerCase();
                        }
                        String email = t.getAccount() != null && t.getAccount().getEmail() != null ? t.getAccount().getEmail().toLowerCase() : "";
                        String phone = t.getAccount() != null && t.getAccount().getPhone() != null ? t.getAccount().getPhone().toLowerCase() : "";
                        String org = t.getOrganization() != null ? t.getOrganization().toLowerCase() : "";
                        String major = t.getMajor() != null && t.getMajor().getName() != null ? t.getMajor().getName().toLowerCase() : "";
                        if (!tc.contains(kw) && !name.contains(kw) && !email.contains(kw) && !phone.contains(kw) && !org.contains(kw) && !major.contains(kw)) {
                            return false;
                        }
                    }

                    // Lọc theo ngành (majorId)
                    if (majorId != null) {
                        if (t.getMajor() == null || !majorId.equals(t.getMajor().getPublicId())) {
                            return false;
                        }
                    }

                    // Lọc theo đơn vị trong trường / ngoài trường
                    if (finalNormalizedUnitType != null) {
                        boolean isInternal = "Trường Đại học Thủy lợi".equalsIgnoreCase(t.getOrganization())
                                || (t.getAccount() != null && t.getAccount().getEmail() != null && t.getAccount().getEmail().toLowerCase().endsWith("@tlu.edu.vn"));
                        if ("INTERNAL".equalsIgnoreCase(finalNormalizedUnitType) && !isInternal) {
                            return false;
                        }
                        if ("EXTERNAL".equalsIgnoreCase(finalNormalizedUnitType) && isInternal) {
                            return false;
                        }
                    }

                    // Lọc theo trạng thái phân công
                    if (isAssigned != null) {
                        boolean assigned = assignedTeacherIds.contains(t.getId());
                        if (isAssigned && !assigned) return false;
                        if (!isAssigned && assigned) return false;
                    }

                    return true;
                })
                .map(t -> TeacherResponse.fromEntity(t, assignedTeacherIds.contains(t.getId())))
                .toList();
    }

    // ================================= IMPORT EXCEL =================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherImportResponse importTeachers(MultipartFile file) {
        MajorScope scope = currentWriteScope();
        List<TeacherRowData> rows = TeacherExcelReader.read(file);
        List<RowOutcome> outcomes = processTeacherRows(rows, scope);

        List<TeacherImportRowResult> rowResults = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            rowResults.add(toTeacherRowResult(rows.get(i), outcomes.get(i)));
        }
        return TeacherImportResponse.builder()
                .totalRows(rows.size())
                .successCount(count(outcomes, RowImportStatus.SUCCESS))
                .warningCount(count(outcomes, RowImportStatus.WARNING))
                .errorCount(count(outcomes, RowImportStatus.ERROR))
                .rowResults(rowResults)
                .build();
    }

    // ================================= TẠO THỦ CÔNG =================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_TEACHER') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')")
    public TeacherCreationResult createTeacher(TeacherCreationRequest request) {
        MajorScope scope = currentWriteScope();
        boolean isExternal = request.getEmail() != null && request.getEmail().toLowerCase().endsWith("@gmail.com");
        if (!scope.all() && !isExternal && (request.getMajor() == null || request.getMajor().isBlank())) {
            Major tbmMajor = majorService.getAllMajorEntities().stream()
                    .filter(scope::allows)
                    .findFirst()
                    .orElse(null);
            if (tbmMajor != null) {
                request.setMajor(tbmMajor.getName());
            }
        }
        if (!scope.all() && !isExternal && (request.getOrganization() == null || request.getOrganization().isBlank())) {
            request.setOrganization(TeacherOrganization.TLU_NAME);
        }
        RowOutcome outcome = processTeacherRows(List.of(TeacherRowData.fromRequest(request)), scope).get(0);
        if (outcome.status() == RowImportStatus.ERROR) {
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        if (outcome.status() == RowImportStatus.WARNING) {
            return new TeacherCreationResult(outcome.error().getCode(), outcome.error().getMessage());
        }
        return new TeacherCreationResult(1000, outcome.message());
    }

    // ================================= LẤY GV KHẢ DỤNG =================================
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR') or hasAuthority('VIEW_TEACHER')")
    public List<TeacherResponse> getAvailableTeachers(UUID semesterId, String keyword) {
        Semester semester;
        if (semesterId != null) {
            semester = semesterService.getSemesterEntity(semesterId);
        } else {
            semester = semesterService.findCurrentSemesterEntity()
                    .orElseThrow(() -> new AppException(ErrorCode.SEMESTER_NOT_FOUND));
        }

        List<Teacher> teachers = teacherRepository.findAvailableTeachersForSemester(semester.getId());

        String kw = keyword != null ? keyword.trim().toLowerCase() : null;
        return teachers.stream()
                .filter(t -> {
                    if (kw == null || kw.isEmpty()) {
                        return true;
                    }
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
                .collect(Collectors.toList());
    }

    // ================================= PIPELINE XỬ LÝ =================================
    private List<RowOutcome> processTeacherRows(List<TeacherRowData> inputRows, MajorScope scope) {
        Map<String, Major> majorMap = buildMajorMap(majorService.getAllMajorEntities());

        // Nếu là TBM: tự động gán ngành của TBM nếu dòng dữ liệu để trống ngành
        List<TeacherRowData> rows = inputRows;
        if (!scope.all()) {
            Major tbmMajor = majorMap.values().stream().filter(scope::allows).findFirst().orElse(null);
            if (tbmMajor != null) {
                rows = inputRows.stream().map(row -> {
                    boolean isExternal = row.getEmail().endsWith("@gmail.com");
                    TeacherRowData updated = row;
                    if (!isExternal) {
                        if (updated.getMajor() == null || updated.getMajor().isBlank()) {
                            updated = updated.withMajor(tbmMajor.getName());
                        }
                        if (updated.getOrganization() == null || updated.getOrganization().isBlank()) {
                            updated = updated.withOrganization(TeacherOrganization.TLU_NAME);
                        }
                    }
                    return updated;
                }).toList();
            }
        }



        List<AcademicTitle> allAcademicTitles = academicTitleRepository.findAll();
        Map<Long, AcademicTitle> titleById = allAcademicTitles.stream()
                .filter(t -> t.getId() != null)
                .collect(Collectors.toMap(AcademicTitle::getId, Function.identity(), (a, b) -> a));
        Map<String, AcademicTitle> titleByText = new HashMap<>();
        for (AcademicTitle t : allAcademicTitles) {
            if (t.getCode() != null) titleByText.put(TextNormalizer.toLowerKey(t.getCode()), t);
            if (t.getAbbreviation() != null) {
                titleByText.put(TextNormalizer.toLowerKey(t.getAbbreviation()), t);
                titleByText.put(TextNormalizer.toLowerKey(t.getAbbreviation().replace(".", "")), t);
            }
            if (t.getName() != null) titleByText.put(TextNormalizer.toLowerKey(t.getName()), t);
        }

        // Bước 1: Trống -> Định dạng/Danh mục
        List<Map<TeacherColumn, ErrorCode>> rowErrors = rows.stream()
                .map(row -> TeacherRowValidator.validate(row, majorMap, titleByText))
                .toList();

        // Bước 1b: Kiểm tra quyền TBM (phạm vi ngành): TBM chỉ được import GV thuộc ngành của mình!
        if (!scope.all()) {
            for (int i = 0; i < rows.size(); i++) {
                Map<TeacherColumn, ErrorCode> errors = rowErrors.get(i);
                if (errors.containsKey(TeacherColumn.MAJOR) || errors.containsKey(TeacherColumn.ORGANIZATION)) {
                    continue;
                }
                TeacherRowData row = rows.get(i);
                boolean isExternal = row.getEmail().endsWith("@gmail.com");
                if (isExternal) {
                    // Giảng viên ngoài trường: TBM được phép thêm/import, không giới hạn theo ngành
                    continue;
                }
                Major major = majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
                if (major == null || !scope.allows(major)) {
                    errors.put(TeacherColumn.MAJOR, ErrorCode.MAJOR_NOT_IN_SCOPE);
                }
            }
        }

        markDuplicates(rows, rowErrors, TeacherColumn.EMAIL, TeacherRowData::getEmail,
                ErrorCode.EMAIL_DUPLICATED_IN_FILE);
        markDuplicates(rows, rowErrors, TeacherColumn.PHONE, TeacherRowData::getPhone,
                ErrorCode.PHONE_DUPLICATED_IN_FILE);

        Set<String> emails = new HashSet<>();
        Set<String> phones = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).isEmpty()) {
                emails.add(rows.get(i).getEmail());
                phones.add(rows.get(i).getPhone());
            }
        }

        // Bước 2: đối chiếu DB, query theo batch
        Map<String, Account> accountByEmail = new HashMap<>();
        Map<Long, Teacher> teacherByAccountId = new HashMap<>();
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        Role supervisorRole = null;
        if (!emails.isEmpty()) {
            accountRepository.findAllByEmailIn(emails)
                    .forEach(account -> accountByEmail.put(TextNormalizer.toLowerKey(account.getEmail()), account));
            Set<Long> accountIds = accountByEmail.values().stream().map(Account::getId).collect(Collectors.toSet());
            if (!accountIds.isEmpty()) {
                teacherRepository.findAllByAccountIdIn(accountIds)
                        .forEach(teacher -> teacherByAccountId.put(teacher.getAccount().getId(), teacher));
            }
            accountsByPhone = groupAccountsByPhone(phones);
            supervisorRole = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.SUPERVISOR.name())
                    .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_EXIST));
        }



        PendingTeacherSaves pending = new PendingTeacherSaves(new ArrayList<>(), new ArrayList<>());
        List<RowOutcome> outcomes = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            TeacherRowData row = rows.get(i);
            Map<TeacherColumn, ErrorCode> errors = rowErrors.get(i);
            if (!errors.isEmpty()) {
                outcomes.add(rowError(errors, TeacherColumn::getLabel));
                continue;
            }
            Account account = accountByEmail.get(row.getEmail());
            Teacher teacher = account != null ? teacherByAccountId.get(account.getId()) : null;
            outcomes.add(reconcileTeacher(row, majorMap, account, teacher, accountsByPhone, supervisorRole, pending, titleById, titleByText));
        }

        if (!pending.accounts().isEmpty()) {
            accountRepository.saveAll(pending.accounts());
            teacherRepository.saveAll(pending.teachers());
        }
        return outcomes;
    }

    private RowOutcome reconcileTeacher(TeacherRowData row, Map<String, Major> majorMap,
                                        Account account, Teacher teacher,
                                        Map<String, List<Account>> accountsByPhone, Role supervisorRole,
                                        PendingTeacherSaves pending,
                                        Map<Long, AcademicTitle> titleById,
                                        Map<String, AcademicTitle> titleByText) {
        boolean isExternal = row.getEmail().endsWith("@gmail.com");
        Major resolvedMajor = isExternal ? null : majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
        String canonicalOrg = isExternal ? row.getOrganization() : TeacherOrganization.canonicalize(row.getOrganization());
        AcademicTitle resolvedTitle = resolveAcademicTitle(row, titleById, titleByText);

        boolean sameTeacher = teacher != null && account != null
                && teacher.getAccount().getId().equals(account.getId())
                && TextNormalizer.normalize(account.getFirstName()).equalsIgnoreCase(row.getFirstName())
                && TextNormalizer.normalize(account.getLastName()).equalsIgnoreCase(row.getLastName());

        if (!sameTeacher) {
            // TH2: Trùng định danh với tài khoản khác
            List<String> duplicatedFields = new ArrayList<>();
            if (account != null) {
                duplicatedFields.add("Email");
            }
            if (isPhoneTakenByOther(row.getPhone(), null, accountsByPhone)) {
                duplicatedFields.add("Số điện thoại");
            }
            if (!duplicatedFields.isEmpty()) {
                return RowOutcome.duplicated(duplicatedFields);
            }

            // TH1: Giáo viên mới hoàn toàn
            Account newAccount = Account.builder()
                    .email(row.getEmail())
                    .firstName(row.getFirstName())
                    .lastName(row.getLastName())
                    .phone(row.getPhone())
                    .status(true)
                    .roles(new HashSet<>(Set.of(supervisorRole)))
                    .build();
            Teacher newTeacher = Teacher.builder()
                    .organization(canonicalOrg)
                    .major(resolvedMajor)
                    .academicTitle(resolvedTitle)
                    .account(newAccount)
                    .build();
            pending.accounts().add(newAccount);
            pending.teachers().add(newTeacher);
            return RowOutcome.saved("Thêm giáo viên thành công");
        }

        // TH4: Giáo viên đang hoạt động sẵn -> Báo Vàng
        if (Boolean.TRUE.equals(account.getStatus())) {
            if (resolvedTitle != null && !Objects.equals(teacher.getAcademicTitle(), resolvedTitle)) {
                teacher.setAcademicTitle(resolvedTitle);
                pending.teachers().add(teacher);
            }
            return RowOutcome.warning(ErrorCode.TEACHER_ALREADY_ACTIVE);
        }

        // TH5: Kích hoạt lại giáo viên
        if (isPhoneTakenByOther(row.getPhone(), account.getId(), accountsByPhone)) {
            return RowOutcome.duplicated(List.of("Số điện thoại"));
        }

        account.setStatus(true);

        List<String> changedFields = new ArrayList<>();
        if (!Objects.equals(account.getPhone(), row.getPhone())) {
            account.setPhone(row.getPhone());
            changedFields.add("Số điện thoại");
        }
        if (!Objects.equals(teacher.getOrganization(), canonicalOrg)) {
            teacher.setOrganization(canonicalOrg);
            changedFields.add("Đơn vị công tác");
        }
        Long oldMajorId = teacher.getMajor() != null ? teacher.getMajor().getId() : null;
        Long newMajorId = resolvedMajor != null ? resolvedMajor.getId() : null;
        if (!Objects.equals(oldMajorId, newMajorId)) {
            teacher.setMajor(resolvedMajor);
            changedFields.add("Ngành");
        }
        if (resolvedTitle != null && !Objects.equals(teacher.getAcademicTitle(), resolvedTitle)) {
            teacher.setAcademicTitle(resolvedTitle);
            changedFields.add("Học hàm, học vị");
        }
        if (row.getMaxStudents() != null) {
            Optional<Semester> currentSem = semesterService.findCurrentSemesterEntity();
            if (currentSem.isPresent()) {
                Optional<com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor> saOpt =
                        semesterAdvisorRepository.findBySemesterIdAndTeacherId(currentSem.get().getId(), teacher.getId());
                if (saOpt.isPresent()) {
                    com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor sa = saOpt.get();
                    if (!Objects.equals(sa.getMaxStudents(), row.getMaxStudents())) {
                        sa.setMaxStudents(row.getMaxStudents());
                        semesterAdvisorRepository.save(sa);
                        changedFields.add("Hạn mức");
                    }
                }
            }
        }

        pending.accounts().add(account);
        pending.teachers().add(teacher);

        String message = changedFields.isEmpty()
                ? "Đã kích hoạt lại tài khoản giáo viên"
                : "Đã kích hoạt lại và cập nhật: " + String.join(", ", changedFields);
        return RowOutcome.saved(message);
    }

    private AcademicTitle resolveAcademicTitle(
            TeacherRowData row,
            Map<Long, AcademicTitle> titleById,
            Map<String, AcademicTitle> titleByText
    ) {
        if (row.getAcademicTitleId() != null) {
            AcademicTitle t = titleById.get(row.getAcademicTitleId());
            if (t != null) return t;
        }
        String raw = row.getAcademicTitle();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String key = TextNormalizer.toLowerKey(raw.trim());
        AcademicTitle direct = titleByText.get(key);
        if (direct != null) return direct;

        if (key.contains("pgs") || key.contains("pho giao su")) {
            AcademicTitle t = titleByText.get("pgs.ts.");
            if (t != null) return t;
        }
        if (key.contains("gs") || key.contains("giao su")) {
            AcademicTitle t = titleByText.get("gs.ts.");
            if (t != null) return t;
        }
        if (key.contains("ts") || key.contains("tien si") || key.contains("tien sy")) {
            AcademicTitle t = titleByText.get("ts.");
            if (t != null) return t;
        }
        if (key.contains("ths") || key.contains("thac si") || key.contains("thac sy")) {
            AcademicTitle t = titleByText.get("ths.");
            if (t != null) return t;
        }
        return null;
    }

    private MajorScope currentWriteScope() {
        MajorScope scope = majorScopeResolver.current();
        if (scope.isEmpty()) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
        return scope;
    }

    private static Collection<Long> queryMajorIds(MajorScope scope) {
        return scope.all() || scope.majorIds().isEmpty() ? List.of(-1L) : scope.majorIds();
    }

    private static boolean isPhoneTakenByOther(String phone, Long currentAccountId,
                                                Map<String, List<Account>> accountsByPhone) {
        List<Account> accounts = accountsByPhone.getOrDefault(phone, List.of());
        return accounts.stream().anyMatch(acc -> !acc.getId().equals(currentAccountId));
    }

    private Map<String, List<Account>> groupAccountsByPhone(Set<String> phones) {
        if (phones.isEmpty()) {
            return Collections.emptyMap();
        }
        return accountRepository.findAllByPhoneIn(phones).stream()
                .collect(Collectors.groupingBy(Account::getPhone));
    }

    private static Map<String, Major> buildMajorMap(List<Major> majors) {
        Map<String, Major> map = new HashMap<>();
        majors.forEach(major -> map.put(TextNormalizer.toLowerKey(major.getName()), major));
        majors.stream()
                .filter(major -> major.getCode() != null && !major.getCode().isBlank())
                .forEach(major -> map.putIfAbsent(TextNormalizer.toLowerKey(major.getCode()), major));
        return map;
    }

    private <R, C extends Enum<C>> void markDuplicates(List<R> rows, List<Map<C, ErrorCode>> rowErrors,
                                                       C column, Function<R, String> getter, ErrorCode duplicateError) {
        List<String> keys = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            keys.add(rowErrors.get(i).containsKey(column) ? null : TextNormalizer.toLowerKey(getter.apply(rows.get(i))));
        }
        DuplicateUtils.findDuplicateIndexes(keys).forEach(i -> rowErrors.get(i).put(column, duplicateError));
    }

    private static RowOutcome rowError(Map<TeacherColumn, ErrorCode> errors, Function<TeacherColumn, String> labelExtractor) {
        if (errors.containsValue(ErrorCode.MAJOR_NOT_IN_SCOPE)) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.MAJOR_NOT_IN_SCOPE, List.of(), null);
        }
        if (errors.size() == 1) {
            return new RowOutcome(RowImportStatus.ERROR, errors.values().iterator().next(), List.of(), null);
        }
        List<String> fieldLabels = errors.keySet().stream().map(labelExtractor).toList();
        return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ROW_INFO_INVALID, fieldLabels, null);
    }

    private TeacherImportRowResult toTeacherRowResult(TeacherRowData row, RowOutcome outcome) {
        return TeacherImportRowResult.builder()
                .rowNumber(row.getRowNumber())
                .firstName(blankToNull(row.getFirstName()))
                .lastName(blankToNull(row.getLastName()))
                .email(blankToNull(row.getEmail()))
                .phone(blankToNull(row.getPhone()))
                .organization(blankToNull(row.getOrganization()))
                .majorName(blankToNull(row.getMajor()))
                .status(outcome.status())
                .message(outcome.error() == null ? outcome.message() : outcome.errorMessage())
                .build();
    }

    private String blankToNull(String value) {
        return (value == null || value.isEmpty()) ? null : value;
    }

    private int count(List<RowOutcome> outcomes, RowImportStatus status) {
        return (int) outcomes.stream().filter(outcome -> outcome.status() == status).count();
    }

    private record PendingTeacherSaves(List<Account> accounts, List<Teacher> teachers) {
    }

    private record RowOutcome(RowImportStatus status, ErrorCode error, List<String> fields, String message) {

        static RowOutcome saved(String message) {
            return new RowOutcome(RowImportStatus.SUCCESS, null, List.of(), message);
        }

        static RowOutcome warning(ErrorCode warning) {
            return new RowOutcome(RowImportStatus.WARNING, warning, List.of(), null);
        }

        static RowOutcome duplicated(List<String> duplicatedFields) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ACCOUNT_DUPLICATED, duplicatedFields, null);
        }

        String errorMessage() {
            return switch (error) {
                case ACCOUNT_DUPLICATED -> String.join(", ", fields) + " trùng với tài khoản đã tồn tại trong hệ thống";
                case ROW_INFO_INVALID -> String.join(", ", fields.subList(0, fields.size() - 1))
                        + " và " + fields.get(fields.size() - 1) + " không hợp lệ, vui lòng kiểm tra lại";
                default -> error.getMessage();
            };
        }
    }
}

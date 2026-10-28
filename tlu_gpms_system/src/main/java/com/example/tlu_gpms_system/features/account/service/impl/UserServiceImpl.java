package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.AccountStatusFilter;
import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.common.utils.excel.DuplicateUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportRowResult;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.repository.StudentRepository;
import com.example.tlu_gpms_system.features.account.service.UserService;
import com.example.tlu_gpms_system.features.account.service.helper.StudentColumn;
import com.example.tlu_gpms_system.features.account.service.helper.StudentExcelReader;
import com.example.tlu_gpms_system.features.account.service.helper.StudentRowData;
import com.example.tlu_gpms_system.features.account.service.helper.StudentRowValidator;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    // Whitelist sort cho danh sách sinh viên: key FE gửi lên -> đường dẫn JPQL (alias s., a., m. trong StudentRepository).
    // Sort theo field ngoài danh sách sẽ làm Spring ghép sai ORDER BY (lỗi 500) nên phải chặn ở đây.
    // Chỉ gồm các cột có trên bảng danh sách (email, khóa nằm trong popup chi tiết nên không sort)
    // Họ tên sắp theo Tên rồi đến Họ, đúng thói quen tra danh sách tiếng Việt
    private static final Map<String, List<String>> STUDENT_SORT_FIELDS = Map.of(
            "studentCode", List.of("s.studentCode"),
            "name", List.of("a.lastName", "a.firstName"),
            "majorName", List.of("m.name"),
            "className", List.of("s.className"));
    // Mặc định: sinh viên đang theo học lên trước (khi lọc ALL), sau đó mới thêm lên trước
    private static final Sort STUDENT_DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "s.status", "s.id");
    // Chốt thêm s.id để phân trang ổn định khi nhiều dòng trùng giá trị sort (cùng lớp, cùng khóa...)
    private static final Sort.Order STUDENT_SORT_TIE_BREAKER = Sort.Order.desc("s.id");

    private final StudentRepository studentRepository;
    private final AccountRepository accountRepository;
    private final MajorService majorService;
    private final RoleRepository roleRepository;
    private final MajorScopeResolver majorScopeResolver;

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public Page<StudentResponse> getAllStudents(String keyword, String batch, UUID majorId, AccountStatusFilter status,
                                                Pageable pageable) {
        AccountStatusFilter statusFilter = status == null ? AccountStatusFilter.ACTIVE : status;
        MajorScope scope = majorScopeResolver.current();
        return studentRepository.findAllStudents(blankToNull(TextNormalizer.normalize(keyword)),
                blankToNull(TextNormalizer.toUpperKey(batch)), majorId, statusFilter.toActive(),
                scope.all(), queryMajorIds(scope),
                toWhitelistedPageable(pageable, STUDENT_SORT_FIELDS, STUDENT_DEFAULT_SORT, STUDENT_SORT_TIE_BREAKER));
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public StudentDetailResponse getStudentDetail(String publicId) {
        UUID id = parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        // Sinh viên ngoài phạm vi ngành coi như không tồn tại (không lộ dữ liệu ngành khác)
        MajorScope scope = majorScopeResolver.current();
        return studentRepository.findStudentDetail(id, scope.all(), queryMajorIds(scope))
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public StudentImportResponse importStudents(MultipartFile file) {
        List<StudentRowData> rows = StudentExcelReader.read(file);
        List<RowOutcome> outcomes = processStudentRows(rows);

        List<StudentImportRowResult> rowResults = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            rowResults.add(toRowResult(rows.get(i), outcomes.get(i)));
        }
        return StudentImportResponse.builder()
                .totalRows(rows.size())
                .successCount(count(outcomes, RowImportStatus.SUCCESS))
                .warningCount(count(outcomes, RowImportStatus.WARNING))
                .errorCount(count(outcomes, RowImportStatus.ERROR))
                .rowResults(rowResults)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public StudentCreationResult createStudent(StudentCreationRequest request) {
        RowOutcome outcome = processStudentRows(List.of(StudentRowData.fromRequest(request))).get(0);
        if (outcome.status() == RowImportStatus.ERROR) {
            throw new AppException(outcome.error(), outcome.errorMessage());
        }
        if (outcome.status() == RowImportStatus.WARNING) {
            return new StudentCreationResult(outcome.error().getCode(), outcome.error().getMessage());
        }
        return new StudentCreationResult(1000, studentMessage(outcome));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('UPDATE_STUDENT_STATUS')")
    public boolean activateStudent(String publicId) {
        Student student = studentRepository.findByPublicId(parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND))
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
        majorScopeResolver.requireAllows(student.getMajor());
        if (Boolean.TRUE.equals(student.getStatus())) {
            return false;
        }
        // Chỉ bật Student.status (sinh viên đi học lại), giữ nguyên lớp/SĐT. Muốn đổi thì dùng nhập thủ công (cách 2).
        // Không đụng Account.status: khóa/mở đăng nhập là thao tác riêng trên tài khoản
        student.setStatus(true);
        studentRepository.save(student);
        return true;
    }

    // Phân loại toàn bộ các dòng trên bộ nhớ, cuối cùng mới lưu các dòng hợp lệ
    private List<RowOutcome> processStudentRows(List<StudentRowData> rows) {
        // Query 1: phạm vi ngành của người import
        MajorScope scope = currentWriteScope();
        // Query 2: danh mục ngành
        Map<String, Major> majorMap = buildMajorMap(majorService.getAllMajorEntities());

        // Bước 1: Trống -> Định dạng/Danh mục -> Phạm vi ngành -> Trùng trong file
        List<Map<StudentColumn, ErrorCode>> rowErrors = rows.stream()
                .map(row -> StudentRowValidator.validate(row, majorMap))
                .toList();
        markOutOfScope(rows, rowErrors, StudentColumn.MAJOR, StudentRowData::getMajor, majorMap, scope);
        markDuplicates(rows, rowErrors, StudentColumn.STUDENT_CODE, StudentRowData::getStudentCode,
                ErrorCode.STUDENT_CODE_DUPLICATED_IN_FILE);
        markDuplicates(rows, rowErrors, StudentColumn.EMAIL, StudentRowData::getEmail,
                ErrorCode.EMAIL_DUPLICATED_IN_FILE);
        markDuplicates(rows, rowErrors, StudentColumn.PHONE, StudentRowData::getPhone,
                ErrorCode.PHONE_DUPLICATED_IN_FILE);

        Set<String> studentCodes = new HashSet<>();
        Set<String> emails = new HashSet<>();
        Set<String> phones = new HashSet<>();
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).isEmpty()) {
                studentCodes.add(rows.get(i).getStudentCode());
                emails.add(rows.get(i).getEmail());
                phones.add(rows.get(i).getPhone());
            }
        }

        // Bước 2: đối chiếu DB, chỉ query 1 lần cho cả file
        Map<String, Student> studentByCode = new HashMap<>();
        Map<String, Account> accountByEmail = new HashMap<>();
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        Role studentRole = null;
        if (!studentCodes.isEmpty()) {
            // Query 3, Query 4
            studentRepository.findAllByStudentCodeIn(studentCodes)
                    .forEach(student -> studentByCode.put(student.getStudentCode(), student));
            accountRepository.findAllByEmailIn(emails)
                    .forEach(account -> accountByEmail.put(TextNormalizer.toLowerKey(account.getEmail()), account));
            // Query 5: tài khoản đang giữ các SĐT trong file
            accountsByPhone = groupAccountsByPhone(phones);
            studentRole = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.STUDENT.name())
                    .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_EXIST));
        }

        List<Account> accountsToSave = new ArrayList<>();
        List<Student> studentsToSave = new ArrayList<>();
        List<RowOutcome> outcomes = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            StudentRowData row = rows.get(i);
            Map<StudentColumn, ErrorCode> errors = rowErrors.get(i);
            if (!errors.isEmpty()) {
                outcomes.add(rowError(errors, StudentColumn::getLabel));
                continue;
            }
            Major major = majorMap.get(TextNormalizer.toLowerKey(row.getMajor()));
            outcomes.add(reconcileStudent(row, major,
                    studentByCode.get(row.getStudentCode()),
                    accountByEmail.get(row.getEmail()),
                    accountsByPhone, studentRole, accountsToSave, studentsToSave));
        }

        if (!accountsToSave.isEmpty()) {
            accountRepository.saveAll(accountsToSave);
            studentRepository.saveAll(studentsToSave);
        }
        return outcomes;
    }

    // 5 trường hợp loại trừ nhau khi đối chiếu với DB
    private RowOutcome reconcileStudent(StudentRowData row, Major major, Student student, Account account,
                                        Map<String, List<Account>> accountsByPhone, Role studentRole,
                                        List<Account> accountsToSave, List<Student> studentsToSave) {
        // Sinh viên cũ quay lại: mã SV và email thuộc cùng 1 tài khoản, khớp thông tin bất biến -> TH4 / TH5
        boolean sameStudent = student != null && account != null
                && student.getAccount().getId().equals(account.getId())
                && TextNormalizer.normalize(account.getFirstName()).equals(row.getFirstName())
                && TextNormalizer.normalize(account.getLastName()).equals(row.getLastName())
                && TextNormalizer.normalize(student.getBatch()).equalsIgnoreCase(row.getBatch())
                && student.getMajor().getId().equals(major.getId());

        if (!sameStudent) {
            // TH2, TH3: mã SV / email / SĐT trùng với tài khoản đã có -> báo đúng các trường bị trùng
            List<String> duplicatedFields = new ArrayList<>();
            if (student != null) {
                duplicatedFields.add("Mã sinh viên");
            }
            if (account != null) {
                duplicatedFields.add("Email");
            }
            if (isPhoneTakenByOther(row.getPhone(), null, accountsByPhone)) {
                duplicatedFields.add("Số điện thoại");
            }
            if (!duplicatedFields.isEmpty()) {
                return RowOutcome.duplicated(duplicatedFields);
            }

            // TH1: sinh viên hoàn toàn mới
            Account newAccount = Account.builder()
                    .email(row.getEmail())
                    .firstName(row.getFirstName())
                    .lastName(row.getLastName())
                    .phone(row.getPhone())
                    .status(true)
                    .roles(new HashSet<>(Set.of(studentRole)))
                    .build();
            Student newStudent = Student.builder()
                    .studentCode(row.getStudentCode())
                    .batch(row.getBatch())
                    .className(row.getClassName())
                    .status(true)
                    .major(major)
                    .account(newAccount)
                    .build();
            accountsToSave.add(newAccount);
            studentsToSave.add(newStudent);
            return RowOutcome.SUCCESS;
        }

        // Thông tin được phép thay đổi khi nhập lại
        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(student.getClassName()).equalsIgnoreCase(row.getClassName())) {
            changedFields.add("Lớp");
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(row.getPhone())) {
            changedFields.add("Số điện thoại");
        }

        // TH4: sinh viên đang theo học. Không đổi gì thì cảnh báo, có thay đổi thì cập nhật
        boolean active = Boolean.TRUE.equals(student.getStatus());
        if (active && changedFields.isEmpty()) {
            return RowOutcome.warning(ErrorCode.STUDENT_NO_CHANGE);
        }
        // SĐT sắp ghi vào tài khoản không được thuộc tài khoản khác
        if (isPhoneTakenByOther(row.getPhone(), account, accountsByPhone)) {
            return RowOutcome.duplicated(List.of("Số điện thoại"));
        }

        // TH5: sinh viên đã thôi học nay đi học lại (hoặc TH4 có thay đổi), cập nhật lớp/SĐT.
        // Không đụng Account.status: tài khoản đang bị khóa đăng nhập thì vẫn giữ nguyên
        account.setPhone(row.getPhone());
        student.setStatus(true);
        student.setClassName(row.getClassName());
        accountsToSave.add(account);
        studentsToSave.add(student);
        return RowOutcome.studentSaved(!active, changedFields);
    }

    // Key là SĐT đã chuẩn hóa. Dùng List vì dữ liệu cũ (trước khi có luật này) có thể đã trùng SĐT giữa nhiều tài khoản
    private Map<String, List<Account>> groupAccountsByPhone(Set<String> phones) {
        Map<String, List<Account>> accountsByPhone = new HashMap<>();
        accountRepository.findAllByPhoneIn(phones).forEach(account -> accountsByPhone
                .computeIfAbsent(TextNormalizer.normalize(account.getPhone()), key -> new ArrayList<>())
                .add(account));
        return accountsByPhone;
    }

    // SĐT bị tài khoản khác giữ (kể cả tài khoản đã tắt, khác role). owner = null khi tạo tài khoản mới
    private boolean isPhoneTakenByOther(String phone, Account owner, Map<String, List<Account>> accountsByPhone) {
        return accountsByPhone.getOrDefault(phone, List.of()).stream()
                .anyMatch(account -> owner == null || !account.getId().equals(owner.getId()));
    }

    // 1 lỗi -> lỗi cụ thể; >= 2 lỗi -> liệt kê các trường sai theo thứ tự cột (errors là EnumMap)
    private <C extends Enum<C>> RowOutcome rowError(Map<C, ErrorCode> errors, Function<C, String> label) {
        if (errors.size() == 1) {
            return RowOutcome.error(errors.values().iterator().next());
        }
        return RowOutcome.invalid(errors.keySet().stream().map(label).toList());
    }

    // Tất cả các dòng bị trùng đều bị gắn lỗi (không ưu tiên dòng đầu tiên).
    // Ô đã lỗi ở bước trước thì không tính trùng
    private <R, C extends Enum<C>> void markDuplicates(List<R> rows, List<Map<C, ErrorCode>> rowErrors,
                                                       C column, Function<R, String> getter, ErrorCode duplicateError) {
        List<String> keys = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            keys.add(rowErrors.get(i).containsKey(column) ? null : TextNormalizer.toLowerKey(getter.apply(rows.get(i))));
        }
        DuplicateUtils.findDuplicateIndexes(keys).forEach(i -> rowErrors.get(i).put(column, duplicateError));
    }

    // Tham số IN của query danh sách / chi tiết luôn cần list khác rỗng để sinh SQL hợp lệ.
    // Admin (allMajors = true) không dùng tới list; Trưởng ngành đã bị gỡ khỏi ngành thì id -1 không khớp ngành nào
    private static Collection<Long> queryMajorIds(MajorScope scope) {
        return scope.majorIds().isEmpty() ? Set.of(-1L) : scope.majorIds();
    }

    // Trưởng ngành đã bị gỡ khỏi ngành (scope rỗng): chặn cả lô, không truy vấn thêm
    private MajorScope currentWriteScope() {
        MajorScope scope = majorScopeResolver.current();
        if (scope.isEmpty()) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
        return scope;
    }

    // Ngành điền trong dòng phải thuộc phạm vi của người import. Ô ngành trống / đã lỗi ở bước trước thì bỏ qua
    private <R, C extends Enum<C>> void markOutOfScope(List<R> rows, List<Map<C, ErrorCode>> rowErrors, C column,
                                                       Function<R, String> getter, Map<String, Major> majorMap,
                                                       MajorScope scope) {
        for (int i = 0; i < rows.size(); i++) {
            if (rowErrors.get(i).containsKey(column)) {
                continue;
            }
            Major major = majorMap.get(TextNormalizer.toLowerKey(getter.apply(rows.get(i))));
            if (major != null && !scope.allows(major)) {
                rowErrors.get(i).put(column, ErrorCode.MAJOR_NOT_IN_SCOPE);
            }
        }
    }

    // Key là tên ngành hoặc mã ngành (viết thường). Tên ngành được ưu tiên: mã ngành không ghi đè key tên
    private Map<String, Major> buildMajorMap(List<Major> majors) {
        Map<String, Major> majorMap = new HashMap<>();
        for (Major major : majors) {
            majorMap.put(TextNormalizer.toLowerKey(major.getName()), major);
        }
        for (Major major : majors) {
            if (major.getCode() != null && !major.getCode().isBlank()) {
                majorMap.putIfAbsent(TextNormalizer.toLowerKey(major.getCode()), major);
            }
        }
        return majorMap;
    }

    private StudentImportRowResult toRowResult(StudentRowData row, RowOutcome outcome) {
        return StudentImportRowResult.builder()
                .rowNumber(row.getRowNumber())
                .studentCode(row.getStudentCode())
                .firstName(row.getFirstName())
                .lastName(row.getLastName())
                .email(row.getEmail())
                .phone(row.getPhone())
                .batch(row.getBatch())
                .className(row.getClassName())
                .majorName(row.getMajor())
                .status(outcome.status())
                .message(outcome.error() == null ? studentMessage(outcome) : outcome.errorMessage())
                .build();
    }

    // Đổi sort FE gửi lên (name, majorName...) sang đường dẫn JPQL theo whitelist; không gửi sort thì dùng thứ tự mặc định.
    private Pageable toWhitelistedPageable(Pageable pageable, Map<String, List<String>> sortFields,
                                           Sort defaultSort, Sort.Order tieBreaker) {
        if (pageable.getSort().isUnsorted()) {
            return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), defaultSort);
        }
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            List<String> paths = sortFields.get(order.getProperty());
            if (paths == null) {
                throw new AppException(ErrorCode.INVALID_SORT_FIELD);
            }
            paths.forEach(path -> orders.add(new Sort.Order(order.getDirection(), path)));
        }
        orders.add(tieBreaker);
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    // publicId sai định dạng cũng coi như không tìm thấy, tránh rơi vào lỗi 500
    private UUID parsePublicId(String publicId, ErrorCode notFound) {
        try {
            return UUID.fromString(publicId);
        } catch (IllegalArgumentException e) {
            throw new AppException(notFound);
        }
    }

    private String blankToNull(String value) {
        return value.isEmpty() ? null : value;
    }

    // Message cho dòng sinh viên lưu thành công: thêm mới / kích hoạt lại / cập nhật field nào
    private String studentMessage(RowOutcome outcome) {
        String changes = String.join(", ", outcome.fields());
        if (outcome.reactivated()) {
            return changes.isEmpty()
                    ? "Đã kích hoạt lại sinh viên"
                    : "Đã kích hoạt lại sinh viên và cập nhật: " + changes;
        }
        return changes.isEmpty() ? "Thêm sinh viên thành công" : "Đã cập nhật: " + changes;
    }

    private int count(List<RowOutcome> outcomes, RowImportStatus status) {
        return (int) outcomes.stream().filter(outcome -> outcome.status() == status).count();
    }

    // Kết quả xử lý 1 dòng. error là lỗi (ERROR) hoặc cảnh báo (WARNING);
    // reactivated, fields dùng để dựng message: dòng lưu thành công -> các trường được cập nhật,
    // lỗi ACCOUNT_DUPLICATED -> các trường trùng với tài khoản đã có, lỗi ROW_INFO_INVALID -> các trường nhập sai
    private record RowOutcome(RowImportStatus status, ErrorCode error, boolean reactivated, List<String> fields) {
        static final RowOutcome SUCCESS = new RowOutcome(RowImportStatus.SUCCESS, null, false, List.of());

        static RowOutcome studentSaved(boolean reactivated, List<String> changedFields) {
            return new RowOutcome(RowImportStatus.SUCCESS, null, reactivated, changedFields);
        }

        static RowOutcome warning(ErrorCode warning) {
            return new RowOutcome(RowImportStatus.WARNING, warning, false, List.of());
        }

        static RowOutcome error(ErrorCode error) {
            return new RowOutcome(RowImportStatus.ERROR, error, false, List.of());
        }

        static RowOutcome invalid(List<String> invalidFields) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ROW_INFO_INVALID, false, invalidFields);
        }

        static RowOutcome duplicated(List<String> duplicatedFields) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ACCOUNT_DUPLICATED, false, duplicatedFields);
        }

        // Message của lỗi / cảnh báo, VD "Mã sinh viên, Email trùng với tài khoản đã tồn tại trong hệ thống",
        // "Họ, Tên và Số điện thoại không hợp lệ, vui lòng kiểm tra lại"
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

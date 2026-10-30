package com.example.tlu_gpms_system.features.account.service.impl;

import com.example.tlu_gpms_system.common.enums.RowImportStatus;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.common.utils.excel.DuplicateUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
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
import com.example.tlu_gpms_system.features.account.service.StudentService;
import com.example.tlu_gpms_system.features.account.service.helper.StudentColumn;
import com.example.tlu_gpms_system.features.account.service.helper.StudentExcelReader;
import com.example.tlu_gpms_system.features.account.service.helper.StudentExcelWriter;
import com.example.tlu_gpms_system.features.account.service.helper.StudentRowData;
import com.example.tlu_gpms_system.features.account.service.helper.StudentRowValidator;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisStage;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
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
public class StudentServiceImpl implements StudentService {

    // Whitelist sort cho danh sách sinh viên: key FE gửi lên -> đường dẫn JPQL (alias t., s., a., m. trong StudentRepository).
    // Sort theo field ngoài danh sách sẽ làm Spring ghép sai ORDER BY (lỗi 500) nên phải chặn ở đây.
    // Chỉ gồm các cột có trên bảng danh sách (email nằm trong popup chi tiết nên không sort)
    // Họ tên sắp theo Tên rồi đến Họ, đúng thói quen tra danh sách tiếng Việt
    private static final Map<String, List<String>> STUDENT_SORT_FIELDS = Map.of(
            "studentCode", List.of("s.studentCode"),
            "name", List.of("a.lastName", "a.firstName"),
            "majorName", List.of("m.name"),
            "className", List.of("s.className"),
            "batch", List.of("s.batch"));
    // Mặc định: sinh viên mới được thêm vào học kỳ lên trước
    private static final Sort STUDENT_DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "t.id");
    // Chốt thêm t.id để phân trang ổn định khi nhiều dòng trùng giá trị sort (cùng lớp, cùng khóa...)
    private static final Sort.Order STUDENT_SORT_TIE_BREAKER = Sort.Order.desc("t.id");

    private final StudentRepository studentRepository;
    private final AccountRepository accountRepository;
    private final MajorService majorService;
    private final RoleRepository roleRepository;
    private final MajorScopeResolver majorScopeResolver;
    private final SemesterService semesterService;
    private final ThesisTopicService thesisTopicService;
    private final NotificationService notificationService;

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public Page<StudentResponse> getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId,
                                                String status, Pageable pageable) {
        MajorScope scope = majorScopeResolver.current();
        StatusFilter statusFilter = parseStatusFilter(status);
        Pageable whitelisted = toWhitelistedPageable(pageable, STUDENT_SORT_FIELDS, STUDENT_DEFAULT_SORT,
                STUDENT_SORT_TIE_BREAKER);
        // FE không chọn kỳ -> lấy kỳ hiện tại; chưa có kỳ hiện tại thì không có sinh viên nào để hiển thị
        UUID targetSemesterId = semesterId != null ? semesterId
                : semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        if (targetSemesterId == null) {
            return Page.empty(whitelisted);
        }
        return studentRepository.findAllStudents(targetSemesterId, blankToNull(TextNormalizer.normalize(keyword)),
                blankToNull(TextNormalizer.toUpperKey(batch)), majorId,
                statusFilter.stage(), statusFilter.topicStatus(),
                scope.all(), queryMajorIds(scope), whitelisted);
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('EXPORT_STUDENT')")
    public byte[] exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status,
                                 Sort sort) {
        StatusFilter statusFilter = parseStatusFilter(status);
        Sort whitelisted = toWhitelistedSort(sort, STUDENT_SORT_FIELDS, STUDENT_DEFAULT_SORT,
                STUDENT_SORT_TIE_BREAKER);
        // Cùng quy ước với danh sách: không chọn kỳ -> kỳ hiện tại; chưa có kỳ hiện tại -> file chỉ có dòng tiêu đề
        UUID targetSemesterId = semesterId != null ? semesterId
                : semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        if (targetSemesterId == null) {
            return StudentExcelWriter.write(List.of());
        }
        // Trưởng ngành được xuất sinh viên mọi ngành nên không áp phạm vi ngành (khác getAllStudents).
        // Không phân trang -> Spring Data không chạy câu count
        MajorScope scope = MajorScope.allMajors();
        List<StudentResponse> students = studentRepository.findAllStudents(targetSemesterId,
                blankToNull(TextNormalizer.normalize(keyword)), blankToNull(TextNormalizer.toUpperKey(batch)), majorId,
                statusFilter.stage(), statusFilter.topicStatus(),
                scope.all(), queryMajorIds(scope), Pageable.unpaged(whitelisted)).getContent();
        return StudentExcelWriter.write(students);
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
        return new StudentCreationResult(1000, outcome.message());
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('VIEW_STUDENT')")
    public List<String> getBatches(UUID semesterId, UUID majorId) {
        MajorScope scope = majorScopeResolver.current();
        // Cùng quy ước với danh sách sinh viên: không chọn kỳ -> kỳ hiện tại; chưa có kỳ hiện tại -> rỗng
        UUID targetSemesterId = semesterId != null ? semesterId
                : semesterService.findCurrentSemesterEntity().map(Semester::getPublicId).orElse(null);
        if (targetSemesterId == null) {
            return List.of();
        }
        return studentRepository.findBatchesInSemester(targetSemesterId, majorId, scope.all(), queryMajorIds(scope));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public StudentCreationResult updateStudent(String publicId, StudentUpdateRequest request) {
        MajorScope scope = currentWriteScope();
        Student student = findStudentInScope(publicId, scope);
        Account account = student.getAccount();

        // Kiểm tra định dạng giống hệt lúc thêm sinh viên. Ngành không sửa ở form này nên dùng ngành hiện tại
        Map<String, Major> majorMap = buildMajorMap(majorService.getAllMajorEntities());
        StudentRowData row = StudentRowData.fromRequest(request, student.getMajor().getName());
        Map<StudentColumn, ErrorCode> errors = StudentRowValidator.validate(row, majorMap);
        if (!errors.isEmpty()) {
            RowOutcome outcome = rowError(errors, StudentColumn::getLabel);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }

        // Mã SV / email / SĐT mới không được thuộc sinh viên / tài khoản khác
        List<String> duplicatedFields = new ArrayList<>();
        if (studentRepository.findAllByStudentCodeIn(Set.of(row.getStudentCode())).stream()
                .anyMatch(other -> !other.getId().equals(student.getId()))) {
            duplicatedFields.add("Mã sinh viên");
        }
        if (accountRepository.findAllByEmailIn(Set.of(row.getEmail())).stream()
                .anyMatch(other -> !other.getId().equals(account.getId()))) {
            duplicatedFields.add("Email");
        }
        if (isPhoneTakenByOther(row.getPhone(), account, groupAccountsByPhone(Set.of(row.getPhone())))) {
            duplicatedFields.add("Số điện thoại");
        }
        if (!duplicatedFields.isEmpty()) {
            RowOutcome outcome = RowOutcome.duplicated(duplicatedFields);
            throw new AppException(outcome.error(), outcome.errorMessage());
        }

        // Liệt kê các trường thay đổi theo thứ tự cột của form
        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(student.getStudentCode()).equals(row.getStudentCode())) {
            changedFields.add("Mã sinh viên");
        }
        if (!TextNormalizer.normalize(account.getFirstName()).equals(row.getFirstName())) {
            changedFields.add("Họ");
        }
        if (!TextNormalizer.normalize(account.getLastName()).equals(row.getLastName())) {
            changedFields.add("Tên");
        }
        if (!TextNormalizer.toLowerKey(account.getEmail()).equals(row.getEmail())) {
            changedFields.add("Email");
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(row.getPhone())) {
            changedFields.add("Số điện thoại");
        }
        if (!TextNormalizer.toUpperKey(student.getBatch()).equals(row.getBatch())) {
            changedFields.add("Khóa");
        }
        // Lớp so sánh phân biệt hoa thường để TBM sửa được lỗi viết hoa
        if (!TextNormalizer.normalize(student.getClassName()).equals(row.getClassName())) {
            changedFields.add("Lớp");
        }
        // Không gửi accountStatus (null) -> giữ nguyên trạng thái tài khoản
        Boolean newStatus = request.getAccountStatus();
        if (newStatus != null && !newStatus.equals(Boolean.TRUE.equals(account.getStatus()))) {
            if (newStatus) {
                ensureInCurrentSemester(student);
            }
            changedFields.add("Trạng thái tài khoản");
        }
        if (changedFields.isEmpty()) {
            return new StudentCreationResult(ErrorCode.STUDENT_UPDATE_NO_CHANGE.getCode(),
                    ErrorCode.STUDENT_UPDATE_NO_CHANGE.getMessage());
        }

        account.setFirstName(row.getFirstName());
        account.setLastName(row.getLastName());
        account.setEmail(row.getEmail());
        account.setPhone(row.getPhone());
        // Khóa (false) thì token đang dùng cũng mất hiệu lực vì getAccountInfo() chỉ nhận tài khoản status = true
        if (newStatus != null) {
            account.setStatus(newStatus);
        }
        student.setStudentCode(row.getStudentCode());
        student.setBatch(row.getBatch());
        student.setClassName(row.getClassName());
        accountRepository.save(account);
        studentRepository.save(student);
        return new StudentCreationResult(1000, "Đã cập nhật: " + String.join(", ", changedFields));
    }

    // Mở khóa chỉ hợp lệ khi sinh viên có đề tài ở học kỳ hiện tại, tránh mở lại tài khoản đã bị khóa ở deleteStudent.
    // Chưa có học kỳ hiện tại -> cũng chặn
    private void ensureInCurrentSemester(Student student) {
        Semester current = semesterService.findCurrentSemesterEntity()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_CURRENT_SEMESTER_CANNOT_ACTIVATE));
        boolean inCurrent = thesisTopicService.getTopicsByStudentIds(List.of(student.getId()))
                .getOrDefault(student.getId(), List.of()).stream()
                .anyMatch(topic -> topic.getSemester().getId().equals(current.getId()));
        if (!inCurrent) {
            throw new AppException(ErrorCode.STUDENT_NOT_IN_CURRENT_SEMESTER_CANNOT_ACTIVATE);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAuthority('IMPORT_STUDENT')")
    public String deleteStudent(String publicId, UUID semesterId) {
        MajorScope scope = currentWriteScope();
        Student student = findStudentInScope(publicId, scope);
        if (semesterId == null) {
            throw new AppException(ErrorCode.SEMESTER_REQUIRED);
        }
        Semester semester = semesterService.getSemesterEntity(semesterId);
        if (semester.calculateStatus() == SemesterStatus.COMPLETED) {
            throw new AppException(ErrorCode.SEMESTER_COMPLETED_CANNOT_DELETE);
        }

        List<ThesisTopic> topics = thesisTopicService.getTopicsByStudentIds(List.of(student.getId()))
                .getOrDefault(student.getId(), List.of());
        ThesisTopic topicInSemester = topics.stream()
                .filter(topic -> topic.getSemester().getId().equals(semester.getId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));
        // Chỉ xóa được khi TBM vừa import nhầm: chưa có GVHD, đề tài hay đơn đăng ký GVHD nào (kể cả đơn bị từ chối)
        if (!isUntouched(topicInSemester)
                || thesisTopicService.hasAdvisorRegistration(student.getId(), semester.getId())) {
            throw new AppException(ErrorCode.STUDENT_CANNOT_BE_DELETED);
        }
        thesisTopicService.delete(topicInSemester);

        Account account = student.getAccount();
        // Còn đồ án ở kỳ khác (lịch sử) -> giữ hồ sơ, gỡ khỏi kỳ này và khóa đăng nhập.
        // Token đang dùng cũng mất hiệu lực vì getAccountInfo() chỉ nhận tài khoản status = true.
        // Import lại vào học kỳ sẽ mở khóa (xem reconcileStudent)
        if (topics.size() > 1) {
            account.setStatus(false);
            accountRepository.save(account);
            return "Đã xóa sinh viên khỏi học kỳ, tài khoản bị khóa đăng nhập";
        }
        // Không còn kỳ nào -> xóa hẳn hồ sơ và tài khoản (thông báo trước vì khóa ngoại tới account)
        notificationService.deleteAllOfAccount(account.getId());
        studentRepository.delete(student);
        accountRepository.delete(account);
        return "Xóa sinh viên thành công";
    }

    // Sinh viên ngoài phạm vi ngành coi như không tồn tại (không lộ dữ liệu ngành khác)
    private Student findStudentInScope(String publicId, MajorScope scope) {
        UUID id = parsePublicId(publicId, ErrorCode.STUDENT_NOT_FOUND);
        return studentRepository.findWithAccountByPublicId(id)
                .filter(student -> scope.allows(student.getMajor()))
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_FOUND));
    }

    // Đề tài vẫn ở trạng thái lúc vừa thêm vào kỳ: Giai đoạn 1, đang làm, chưa có GVHD / đồng hướng dẫn / tên đề tài / đơn
    private static boolean isUntouched(ThesisTopic topic) {
        return topic.getCurrentStage() == ThesisStage.STAGE_1_REGISTERING_ADVISOR
                && topic.getStatus() == TopicStatus.IN_PROGRESS
                && topic.getLecturer() == null
                && topic.getCoLecturer() == null
                && topic.getAdvisorRegistration() == null
                && (topic.getName() == null || topic.getName().isBlank());
    }

    // Phân loại toàn bộ các dòng trên bộ nhớ, cuối cùng mới lưu các dòng hợp lệ
    private List<RowOutcome> processStudentRows(List<StudentRowData> rows) {
        // Query 1: phạm vi ngành của người import
        MajorScope scope = currentWriteScope();
        // Query 2: học kỳ hiện tại (không có thì chặn cả lô)
        Semester semester = targetSemester();
        // Query 3: danh mục ngành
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
        Map<Long, List<ThesisTopic>> topicsByStudent = Map.of();
        Role studentRole = null;
        if (!studentCodes.isEmpty()) {
            // Query 4, Query 5
            studentRepository.findAllByStudentCodeIn(studentCodes)
                    .forEach(student -> studentByCode.put(student.getStudentCode(), student));
            accountRepository.findAllByEmailIn(emails)
                    .forEach(account -> accountByEmail.put(TextNormalizer.toLowerKey(account.getEmail()), account));
            // Query 6: tài khoản đang giữ các SĐT trong file
            accountsByPhone = groupAccountsByPhone(phones);
            // Query 7: đề tài ở mọi học kỳ của các sinh viên đã có
            topicsByStudent = thesisTopicService.getTopicsByStudentIds(
                    studentByCode.values().stream().map(Student::getId).toList());
            studentRole = roleRepository.findById(com.example.tlu_gpms_system.common.enums.Role.STUDENT.name())
                    .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_EXIST));
        }

        PendingSaves pending = new PendingSaves(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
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
                    accountsByPhone, topicsByStudent, studentRole, semester, pending));
        }

        // Lưu sinh viên trước để đề tài mới tham chiếu được id sinh viên
        if (!pending.accounts().isEmpty()) {
            accountRepository.saveAll(pending.accounts());
            studentRepository.saveAll(pending.students());
        }
        thesisTopicService.saveAll(pending.topics());
        return outcomes;
    }

    // Đối chiếu 1 dòng với DB: hồ sơ sinh viên (TH1 mới / TH2-3 trùng / TH4 đã có) rồi đến đề tài trong học kỳ
    private RowOutcome reconcileStudent(StudentRowData row, Major major, Student student, Account account,
                                        Map<String, List<Account>> accountsByPhone,
                                        Map<Long, List<ThesisTopic>> topicsByStudent, Role studentRole,
                                        Semester semester, PendingSaves pending) {
        // Sinh viên đã có được nhập lại: mã SV và email thuộc cùng 1 tài khoản, khớp thông tin bất biến -> TH4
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

            // TH1: sinh viên hoàn toàn mới -> tạo tài khoản, hồ sơ và đề tài trong học kỳ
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
                    .major(major)
                    .account(newAccount)
                    .build();
            pending.accounts().add(newAccount);
            pending.students().add(newStudent);
            pending.topics().add(newTopic(newStudent, semester));
            return RowOutcome.saved("Thêm sinh viên thành công");
        }

        // TH4: sinh viên đã có -> đối chiếu đề tài trong học kỳ trước, bị chặn / cảnh báo thì không cập nhật hồ sơ
        List<ThesisTopic> topics = topicsByStudent.getOrDefault(student.getId(), List.of());
        ThesisTopic topicInSemester = topics.stream()
                .filter(topic -> topic.getSemester().getId().equals(semester.getId()))
                .findFirst()
                .orElse(null);
        TopicAction topicAction;
        if (topicInSemester != null) {
            if (topicInSemester.getStatus() == TopicStatus.COMPLETED) {
                return RowOutcome.warning(ErrorCode.STUDENT_THESIS_COMPLETED_IN_SEMESTER);
            }
            // Bị đình chỉ / đã hủy trong cùng kỳ -> khôi phục; còn lại đang làm trong kỳ -> giữ nguyên
            topicAction = isStopped(topicInSemester) ? TopicAction.RESTORE : TopicAction.KEEP;
        } else if (topics.stream().anyMatch(topic -> topic.getStatus() == TopicStatus.COMPLETED)) {
            return RowOutcome.error(ErrorCode.STUDENT_THESIS_ALREADY_COMPLETED);
        } else if (topics.stream().anyMatch(topic -> !isStopped(topic))) {
            return RowOutcome.error(ErrorCode.STUDENT_THESIS_IN_OTHER_SEMESTER);
        } else {
            // Chưa từng làm, hoặc các kỳ trước đều bị đình chỉ / hủy -> làm lại từ Giai đoạn 1 ở kỳ này
            topicAction = TopicAction.CREATE;
        }

        // Thông tin được phép thay đổi khi nhập lại
        List<String> changedFields = new ArrayList<>();
        if (!TextNormalizer.normalize(student.getClassName()).equalsIgnoreCase(row.getClassName())) {
            changedFields.add("Lớp");
        }
        if (!TextNormalizer.normalize(account.getPhone()).equals(row.getPhone())) {
            changedFields.add("Số điện thoại");
        }

        // Đã có trong kỳ và không đổi gì thì cảnh báo
        if (topicAction == TopicAction.KEEP && changedFields.isEmpty()) {
            return RowOutcome.warning(ErrorCode.STUDENT_NO_CHANGE);
        }
        // SĐT sắp ghi vào tài khoản không được thuộc tài khoản khác
        if (!changedFields.isEmpty() && isPhoneTakenByOther(row.getPhone(), account, accountsByPhone)) {
            return RowOutcome.duplicated(List.of("Số điện thoại"));
        }

        // Được thêm lại / khôi phục trong kỳ -> mở khóa tài khoản đã bị khóa khi xóa khỏi kỳ (deleteStudent)
        boolean unlock = topicAction != TopicAction.KEEP && !Boolean.TRUE.equals(account.getStatus());
        if (!changedFields.isEmpty() || unlock) {
            account.setPhone(row.getPhone());
            if (unlock) {
                account.setStatus(true);
            }
            student.setClassName(row.getClassName());
            pending.accounts().add(account);
            pending.students().add(student);
        }
        if (topicAction == TopicAction.CREATE) {
            pending.topics().add(newTopic(student, semester));
        } else if (topicAction == TopicAction.RESTORE) {
            // Giữ nguyên giai đoạn, GVHD, đề tài: sinh viên làm tiếp đúng chỗ đang dở
            topicInSemester.setStatus(TopicStatus.IN_PROGRESS);
            topicInSemester.setDisqualificationReason(null);
            pending.topics().add(topicInSemester);
        }
        return RowOutcome.saved(savedMessage(topicAction, changedFields));
    }

    // Đề tài mới của sinh viên trong học kỳ: IN_PROGRESS, Giai đoạn 1 (giá trị mặc định của entity)
    private static ThesisTopic newTopic(Student student, Semester semester) {
        return ThesisTopic.builder()
                .student(student)
                .semester(semester)
                .build();
    }

    // Đề tài bị đình chỉ hoặc đã hủy: không còn hiệu lực, được phép khôi phục / làm lại
    private static boolean isStopped(ThesisTopic topic) {
        return topic.getStatus() == TopicStatus.DISQUALIFIED || topic.getStatus() == TopicStatus.CANCELLED;
    }

    // Message cho dòng sinh viên đã có được lưu, VD "Đã thêm sinh viên vào học kỳ. Đã cập nhật: Lớp"
    private static String savedMessage(TopicAction topicAction, List<String> changedFields) {
        String changes = changedFields.isEmpty() ? null : "Đã cập nhật: " + String.join(", ", changedFields);
        String topicMessage = switch (topicAction) {
            case CREATE -> "Đã thêm sinh viên vào học kỳ";
            case RESTORE -> "Đã khôi phục đồ án của sinh viên trong học kỳ";
            case KEEP -> null;
        };
        if (topicMessage == null) {
            return changes;
        }
        return changes == null ? topicMessage : topicMessage + ". " + changes;
    }

    // Sinh viên luôn được thêm vào học kỳ hiện tại (BE tự xác định, FE không gửi học kỳ)
    private Semester targetSemester() {
        Semester semester = semesterService.findCurrentSemesterEntity()
                .orElseThrow(() -> new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND));
        // Tính theo ngày hiện tại thay vì cột status (cột chỉ được cập nhật khi đồng bộ học kỳ)
        if (semester.calculateStatus() == SemesterStatus.COMPLETED) {
            throw new AppException(ErrorCode.SEMESTER_ALREADY_COMPLETED);
        }
        return semester;
    }

    // Bộ lọc "Trạng thái": tên ThesisStage -> lọc theo giai đoạn; DISQUALIFIED / CANCELLED -> lọc theo TopicStatus
    private StatusFilter parseStatusFilter(String status) {
        String key = status == null ? "" : TextNormalizer.toUpperKey(status);
        if (key.isEmpty()) {
            return new StatusFilter(null, null);
        }
        for (ThesisStage stage : ThesisStage.values()) {
            if (stage.name().equals(key)) {
                return new StatusFilter(stage, null);
            }
        }
        if (TopicStatus.DISQUALIFIED.name().equals(key) || TopicStatus.CANCELLED.name().equals(key)) {
            return new StatusFilter(null, TopicStatus.valueOf(key));
        }
        throw new AppException(ErrorCode.STUDENT_STATUS_FILTER_INVALID);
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
                .message(outcome.error() == null ? outcome.message() : outcome.errorMessage())
                .build();
    }

    // Đổi sort FE gửi lên (name, majorName...) sang đường dẫn JPQL theo whitelist; không gửi sort thì dùng thứ tự mặc định.
    private Pageable toWhitelistedPageable(Pageable pageable, Map<String, List<String>> sortFields,
                                           Sort defaultSort, Sort.Order tieBreaker) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                toWhitelistedSort(pageable.getSort(), sortFields, defaultSort, tieBreaker));
    }

    private Sort toWhitelistedSort(Sort sort, Map<String, List<String>> sortFields,
                                   Sort defaultSort, Sort.Order tieBreaker) {
        if (sort == null || sort.isUnsorted()) {
            return defaultSort;
        }
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            List<String> paths = sortFields.get(order.getProperty());
            if (paths == null) {
                throw new AppException(ErrorCode.INVALID_SORT_FIELD);
            }
            paths.forEach(path -> orders.add(new Sort.Order(order.getDirection(), path)));
        }
        orders.add(tieBreaker);
        return Sort.by(orders);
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

    private int count(List<RowOutcome> outcomes, RowImportStatus status) {
        return (int) outcomes.stream().filter(outcome -> outcome.status() == status).count();
    }

    // Việc cần làm với đề tài của sinh viên đã có trong học kỳ được chọn
    private enum TopicAction {
        KEEP, // Đang làm đồ án trong kỳ: giữ nguyên
        CREATE, // Chưa có đề tài trong kỳ: thêm mới từ Giai đoạn 1
        RESTORE // Bị đình chỉ / đã hủy trong kỳ: khôi phục về IN_PROGRESS
    }

    // Các bản ghi gom lại để lưu 1 lần cuối lô
    private record PendingSaves(List<Account> accounts, List<Student> students, List<ThesisTopic> topics) {
    }

    // Bộ lọc trạng thái đã parse: tối đa 1 trong 2 khác null
    private record StatusFilter(ThesisStage stage, TopicStatus topicStatus) {
    }

    // Kết quả xử lý 1 dòng. error là lỗi (ERROR) hoặc cảnh báo (WARNING); message là thông báo của dòng lưu thành công;
    // fields dùng để dựng message lỗi: ACCOUNT_DUPLICATED -> các trường trùng với tài khoản đã có,
    // ROW_INFO_INVALID -> các trường nhập sai
    private record RowOutcome(RowImportStatus status, ErrorCode error, List<String> fields, String message) {

        static RowOutcome saved(String message) {
            return new RowOutcome(RowImportStatus.SUCCESS, null, List.of(), message);
        }

        static RowOutcome warning(ErrorCode warning) {
            return new RowOutcome(RowImportStatus.WARNING, warning, List.of(), null);
        }

        static RowOutcome error(ErrorCode error) {
            return new RowOutcome(RowImportStatus.ERROR, error, List.of(), null);
        }

        static RowOutcome invalid(List<String> invalidFields) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ROW_INFO_INVALID, invalidFields, null);
        }

        static RowOutcome duplicated(List<String> duplicatedFields) {
            return new RowOutcome(RowImportStatus.ERROR, ErrorCode.ACCOUNT_DUPLICATED, duplicatedFields, null);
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

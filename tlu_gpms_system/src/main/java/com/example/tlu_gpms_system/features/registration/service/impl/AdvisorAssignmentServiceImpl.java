package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.repository.SemesterAdvisorRepository;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisStage;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.registration.dto.request.*;
import com.example.tlu_gpms_system.features.registration.dto.response.*;
import com.example.tlu_gpms_system.features.registration.entity.AdvisorRegistration;
import com.example.tlu_gpms_system.features.registration.entity.RegistrationStatus;
import com.example.tlu_gpms_system.features.registration.mapper.AdvisorAssignmentMapping;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorRegistrationRepository;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
import com.example.tlu_gpms_system.features.semester.entity.Deadline;
import com.example.tlu_gpms_system.features.semester.entity.DeadlineType;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.DeadlineRepository;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdvisorAssignmentServiceImpl implements AdvisorAssignmentService {

    private final AdvisorRegistrationRepository advisorRegistrationRepository;
    private final ThesisTopicService thesisTopicService;
    private final AdvisorService advisorService;
    private final SemesterService semesterService;
    private final TeacherService teacherService;
    private final AuthenticationService authenticationService;
    private final MajorScopeResolver majorScopeResolver;
    private final AdvisorAssignmentMapping advisorAssignmentMapping;
    private final DeadlineRepository deadlineRepository;
    private final SemesterAdvisorRepository semesterAdvisorRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional(readOnly = true)
    public AdvisorAssignmentWorkspaceResponse getWorkspace(
            String semesterIdStr,
            String majorId,
            String unitType,
            String category,
            String keyword
    ) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        MajorScope scope = majorScopeResolver.current();

        // 1. Lấy toàn bộ đề tài sinh viên trong kỳ thuộc phạm vi ngành của TBM
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        List<ThesisTopic> myTopics = allTopics.stream()
                .filter(t -> t.getStudent() != null
                        && t.getStudent().getMajor() != null
                        && scope.allowsMajorId(t.getStudent().getMajor().getId()))
                .toList();

        // 2. Lấy toàn bộ đơn đăng ký trong kỳ
        List<AdvisorRegistration> allRegs = advisorRegistrationRepository.findAllWithDetailsBySemesterId(semester.getId());
        Map<Long, List<AdvisorRegistration>> regsByStudentId = allRegs.stream()
                .filter(r -> r.getStudent() != null)
                .collect(Collectors.groupingBy(r -> r.getStudent().getId()));

        // 3. Phân loại sinh viên vào 3 trạng thái: RECEIVED, UNASSIGNED, APPROVED
        List<StudentAssignmentItemResponse> studentItems = new ArrayList<>();
        int countReceived = 0;
        int countUnassigned = 0;
        int countApproved = 0;

        for (ThesisTopic topic : myTopics) {
            Long studentId = topic.getStudent().getId();
            List<AdvisorRegistration> studentRegs = regsByStudentId.getOrDefault(studentId, List.of());

            // Đơn được duyệt chính thức (HOD_APPROVED hoặc ASSIGNED_BY_HOD) khớp với GV hiện tại
            AdvisorRegistration approvedReg = studentRegs.stream()
                    .filter(r -> (r.getStatus() == RegistrationStatus.HOD_APPROVED
                            || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                            && (topic.getLecturer() == null || (r.getLecturer() != null && r.getLecturer().getId().equals(topic.getLecturer().getId()))))
                    .findFirst()
                    .orElse(null);

            // Đơn được giáo viên duyệt sơ bộ (TEACHER_APPROVED)
            AdvisorRegistration teacherApprovedReg = studentRegs.stream()
                    .filter(r -> r.getStatus() == RegistrationStatus.TEACHER_APPROVED)
                    .findFirst()
                    .orElse(null);

            String displayStatus;
            AdvisorRegistration activeReg;

            if (topic.getLecturer() != null || approvedReg != null) {
                displayStatus = "APPROVED";
                activeReg = topic.getAdvisorRegistration() != null ? topic.getAdvisorRegistration() : approvedReg;
                countApproved++;
            } else if (teacherApprovedReg != null) {
                displayStatus = "RECEIVED";
                activeReg = teacherApprovedReg;
                countReceived++;
            } else {
                displayStatus = "UNASSIGNED";
                activeReg = studentRegs.isEmpty() ? null : studentRegs.get(studentRegs.size() - 1);
                countUnassigned++;
            }

            StudentAssignmentItemResponse item = advisorAssignmentMapping.toStudentItem(
                    topic, activeReg, displayStatus, scope
            );
            studentItems.add(item);
        }

        // 4. Lấy danh sách TOÀN BỘ giảng viên có lọc (cột phải)
        List<LecturerAssignmentItemResponse> lecturerItems = getLecturersInternal(
                semester, scope, majorId, unitType, category, keyword
        );

        // 5. Thông tin trạng thái khóa
        boolean isLocked = Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked());
        String lockedByName = null;
        if (semester.getAdvisorAssignmentLockedBy() != null) {
            Account acc = semester.getAdvisorAssignmentLockedBy();
            lockedByName = advisorAssignmentMapping.mapAccountName(acc);
        }

        return AdvisorAssignmentWorkspaceResponse.builder()
                .semesterPublicId(semester.getPublicId())
                .semesterName(semester.getName())
                .academicYear(semester.getAcademicYear())
                .term(semester.getTerm())
                .isLocked(isLocked)
                .lockedAt(semester.getAdvisorAssignmentLockedAt())
                .lockedByName(lockedByName)
                .counts(AssignmentCountsResponse.builder()
                        .received(countReceived)
                        .unassigned(countUnassigned)
                        .approved(countApproved)
                        .build())
                .students(studentItems)
                .lecturers(lecturerItems)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LecturerAssignmentItemResponse> getLecturers(
            String semesterIdStr,
            String majorId,
            String unitType,
            String category,
            String keyword
    ) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        MajorScope scope = majorScopeResolver.current();
        return getLecturersInternal(semester, scope, majorId, unitType, category, keyword);
    }

    private List<LecturerAssignmentItemResponse> getLecturersInternal(
            Semester semester,
            MajorScope scope,
            String majorId,
            String unitType,
            String category,
            String keyword
    ) {
        List<Teacher> allTeachers = teacherService.getAllActiveTeacherEntities();
        List<SemesterAdvisor> saList = advisorService.getActiveSemesterAdvisors(semester.getId());
        Map<Long, SemesterAdvisor> saByTeacherId = saList.stream()
                .filter(sa -> sa.getTeacher() != null)
                .collect(Collectors.toMap(sa -> sa.getTeacher().getId(), Function.identity(), (a, b) -> a));

        Map<Long, Integer> assignedCountMap = buildAssignedCountMap(semester);

        List<LecturerAssignmentItemResponse> lecturerItems = allTeachers.stream()
                .map(t -> {
                    SemesterAdvisor sa = saByTeacherId.get(t.getId());
                    int assigned = assignedCountMap.getOrDefault(t.getId(), 0);
                    // Lấy giới hạn tối đa trực tiếp từ semester_advisor.max_students
                    int quota = (sa != null && sa.getMaxStudents() != null) ? sa.getMaxStudents() : 0;
                    return advisorAssignmentMapping.toLecturerItem(t, quota, assigned, scope);
                })
                .filter(Objects::nonNull)
                .toList();

        return filterLecturerItems(lecturerItems, majorId, unitType, category, keyword);
    }

    /**
     * Tính toán số lượng sinh viên đang được hướng dẫn theo từng giảng viên trong kỳ.
     * Công thức đồng bộ:
     * Suất đã dùng = (Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD) + (Số đề tài làm GV phụ co_lecturer_id).
     */
    private Map<Long, Integer> buildAssignedCountMap(Semester semester) {
        Map<Long, Integer> assignedCountMap = new HashMap<>();

        // 1. Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD
        List<Object[]> mainCounts = advisorRegistrationRepository.countAssignedGroupedByLecturer(
                semester.getId(),
                List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED, RegistrationStatus.ASSIGNED_BY_HOD)
        );
        for (Object[] row : mainCounts) {
            Long lecturerId = (Long) row[0];
            Long count = (Long) row[1];
            if (lecturerId != null && count != null) {
                assignedCountMap.put(lecturerId, count.intValue());
            }
        }

        // 2. Số đề tài làm GV phụ co_lecturer_id
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        for (ThesisTopic t : allTopics) {
            if (t.getCoLecturer() != null) {
                assignedCountMap.merge(t.getCoLecturer().getId(), 1, Integer::sum);
            }
        }

        return assignedCountMap;
    }

    /**
     * Tính số sinh viên hiện đang nhận của 1 giảng viên cụ thể để kiểm tra chỉ tiêu (Quota Check).
     * Công thức đồng bộ:
     * Suất đã dùng = (Số đơn TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD) + (Số đề tài làm GV phụ co_lecturer_id).
     */
    private long countAssignedForLecturer(Long semesterId, Long teacherId) {
        if (semesterId == null || teacherId == null) return 0;

        long mainCount = advisorRegistrationRepository.countAssignedByLecturer(
                semesterId,
                teacherId,
                List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED, RegistrationStatus.ASSIGNED_BY_HOD)
        );

        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);
        long coCount = allTopics.stream()
                .filter(t -> t.getCoLecturer() != null && t.getCoLecturer().getId().equals(teacherId))
                .count();

        return mainCount + coCount;
    }

    private List<LecturerAssignmentItemResponse> filterLecturerItems(
            List<LecturerAssignmentItemResponse> items,
            String majorId,
            String unitType,
            String category,
            String keyword
    ) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }

        return items.stream()
                .filter(item -> matchKeyword(item, keyword))
                .filter(item -> matchMajor(item, majorId))
                .filter(item -> matchUnitType(item, unitType))
                .filter(item -> matchCategory(item, category))
                .toList();
    }

    private boolean matchKeyword(LecturerAssignmentItemResponse item, String keyword) {
        if (keyword == null || keyword.isBlank()) return true;
        String kw = keyword.trim().toLowerCase();
        return (item.getFullName() != null && item.getFullName().toLowerCase().contains(kw))
                || (item.getTeacherCode() != null && item.getTeacherCode().toLowerCase().contains(kw))
                || (item.getEmail() != null && item.getEmail().toLowerCase().contains(kw))
                || (item.getDepartment() != null && item.getDepartment().toLowerCase().contains(kw))
                || (item.getOrganization() != null && item.getOrganization().toLowerCase().contains(kw))
                || (item.getMajorName() != null && item.getMajorName().toLowerCase().contains(kw));
    }

    private boolean matchMajor(LecturerAssignmentItemResponse item, String majorId) {
        if (majorId == null || majorId.isBlank() || "all".equalsIgnoreCase(majorId.trim())) return true;
        String mId = majorId.trim();
        if (item.getMajorPublicId() != null && item.getMajorPublicId().toString().equalsIgnoreCase(mId)) {
            return true;
        }
        if (item.getMajorId() != null && String.valueOf(item.getMajorId()).equals(mId)) {
            return true;
        }
        if (item.getMajorCode() != null && item.getMajorCode().equalsIgnoreCase(mId)) {
            return true;
        }
        if (item.getMajorName() != null && item.getMajorName().equalsIgnoreCase(mId)) {
            return true;
        }
        return false;
    }

    private boolean matchUnitType(LecturerAssignmentItemResponse item, String unitType) {
        if (unitType == null || unitType.isBlank() || "all".equalsIgnoreCase(unitType.trim())) return true;
        String u = unitType.trim();
        boolean isInternal = "INTERNAL".equalsIgnoreCase(u) || "TRONG_TRUONG".equalsIgnoreCase(u) || "Trong trường".equalsIgnoreCase(u);
        boolean isExternal = "EXTERNAL".equalsIgnoreCase(u) || "NGOAI_TRUONG".equalsIgnoreCase(u) || "Ngoài trường".equalsIgnoreCase(u);

        boolean itemIsInternal = "Trường Đại học Thủy lợi".equalsIgnoreCase(item.getOrganization())
                || (item.getEmail() != null && item.getEmail().toLowerCase().endsWith("@tlu.edu.vn"));

        if (isInternal) {
            return itemIsInternal;
        }
        if (isExternal) {
            return !itemIsInternal;
        }
        return true;
    }

    private boolean matchCategory(LecturerAssignmentItemResponse item, String category) {
        if (category == null || category.isBlank() || "all".equalsIgnoreCase(category.trim())) return true;
        String c = category.trim();
        if ("internal".equalsIgnoreCase(c) || "TRONG_BO_MON".equalsIgnoreCase(c) || "Trong bộ môn".equalsIgnoreCase(c)) {
            return "INTERNAL".equalsIgnoreCase(item.getCategory());
        }
        if ("dept_ext".equalsIgnoreCase(c) || "NGOAI_BO_MON".equalsIgnoreCase(c) || "Ngoài bộ môn".equalsIgnoreCase(c)) {
            return "DEPT_EXT".equalsIgnoreCase(item.getCategory());
        }
        if ("univ_ext".equalsIgnoreCase(c) || "external".equalsIgnoreCase(c) || "NGOAI_TRUONG".equalsIgnoreCase(c) || "Ngoài trường".equalsIgnoreCase(c)) {
            return "UNIV_EXT".equalsIgnoreCase(item.getCategory());
        }
        return item.getCategory() != null && item.getCategory().equalsIgnoreCase(c);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveRegistrations(String semesterIdStr, ApproveRegistrationsRequest request) {
        throw new AppException(ErrorCode.REGISTRATION_STATUS_INVALID,
                "Hệ thống không hỗ trợ duyệt từng đơn lẻ. Toàn bộ đơn TEACHER_APPROVED sẽ được chuyển sang HOD_APPROVED khi Chốt danh sách phân công.");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectRegistrations(String semesterIdStr, RejectRegistrationsRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        validateRegistrationPeriodEnded(semester);
        MajorScope scope = majorScopeResolver.current();

        if (request.getRegistrationPublicIds() == null || request.getRegistrationPublicIds().isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_LIST_EMPTY);
        }

        List<AdvisorRegistration> regs = advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(request.getRegistrationPublicIds());
        if (regs.isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }

        for (AdvisorRegistration reg : regs) {
            validateRegBelongsToSemester(reg, semester);
            validateStudentInScope(reg.getStudent(), scope);

            reg.setStatus(RegistrationStatus.REJECTED);
            reg.setProcessedAt(LocalDateTime.now());

            thesisTopicService.getTopicBySemesterAndStudent(semester.getId(), reg.getStudent().getId())
                    .ifPresent(topic -> {
                        if (topic.getLecturer() != null && reg.getLecturer() != null
                                && topic.getLecturer().getId().equals(reg.getLecturer().getId())) {
                            topic.setLecturer(null);
                            topic.setAdvisorRegistration(null);
                            thesisTopicService.save(topic);
                        }
                    });
        }

        advisorRegistrationRepository.saveAll(regs);
        log.info("TBM đã từ chối {} đơn đăng ký GVHD trong kỳ {}", regs.size(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignAdvisor(String semesterIdStr, AssignAdvisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        validateRegistrationPeriodEnded(semester);
        MajorScope scope = majorScopeResolver.current();

        if (request.getStudentPublicIds() == null || request.getStudentPublicIds().isEmpty()) {
            throw new AppException(ErrorCode.STUDENT_LIST_EMPTY);
        }

        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getTeacherPublicId());
        Teacher teacher = sa.getTeacher();

        // 1. Kiểm tra chỉ tiêu (Quota Check)
        long currentAssigned = countAssignedForLecturer(semester.getId(), teacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        int requestedCount = request.getStudentPublicIds().size();

        if (currentAssigned + requestedCount > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên %s hiện đang nhận %d/%d SV, không thể nhận thêm %d SV",
                            advisorAssignmentMapping.mapTeacherFullName(teacher), currentAssigned, quota, requestedCount));
        }

        // 2. Lấy danh sách đề tài sinh viên theo publicIds
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        Map<UUID, ThesisTopic> topicByStudentPublicId = allTopics.stream()
                .filter(t -> t.getStudent() != null)
                .collect(Collectors.toMap(t -> t.getStudent().getPublicId(), t -> t, (a, b) -> a));

        List<AdvisorRegistration> newRegs = new ArrayList<>();
        List<AdvisorRegistration> oldRegsToReject = new ArrayList<>();

        for (UUID studentPublicId : request.getStudentPublicIds()) {
            ThesisTopic topic = topicByStudentPublicId.get(studentPublicId);
            if (topic == null) {
                throw new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER);
            }
            validateStudentInScope(topic.getStudent(), scope);

            List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                    semester.getId(), topic.getStudent().getId()
            );

            // Chỉ tạo bản ghi mới ASSIGNED_BY_HOD cho sinh viên chưa có đơn nào được duyệt
            boolean alreadyApproved = existingRegs.stream().anyMatch(r ->
                    r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                    || r.getStatus() == RegistrationStatus.HOD_APPROVED
                    || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
            ) || topic.getLecturer() != null;

            if (alreadyApproved) {
                throw new AppException(ErrorCode.REGISTRATION_STATUS_INVALID,
                        "Sinh viên " + topic.getStudent().getStudentCode() + " đã có GVHD được chấp thuận, vui lòng sử dụng chức năng đổi GVHD.");
            }

            // Chuyển tất cả các đơn PENDING cũ của SV này sang REJECTED
            for (AdvisorRegistration oldReg : existingRegs) {
                if (oldReg.getStatus() == RegistrationStatus.PENDING) {
                    oldReg.setStatus(RegistrationStatus.REJECTED);
                    oldReg.setProcessedAt(LocalDateTime.now());
                    oldRegsToReject.add(oldReg);
                }
            }

            // Giữ lại tên đề tài dự kiến từ đơn ban đầu của sinh viên
            String initialTopicName = existingRegs.stream()
                    .map(AdvisorRegistration::getTopicName)
                    .filter(name -> name != null && !name.isBlank())
                    .findFirst()
                    .orElse(topic.getName());

            AdvisorRegistration reg = AdvisorRegistration.builder()
                    .student(topic.getStudent())
                    .lecturer(teacher)
                    .semester(semester)
                    .topicName(initialTopicName)
                    .status(RegistrationStatus.ASSIGNED_BY_HOD)
                    .submittedAt(LocalDateTime.now())
                    .processedAt(LocalDateTime.now())
                    .build();

            newRegs.add(reg);
        }

        if (!oldRegsToReject.isEmpty()) {
            advisorRegistrationRepository.saveAll(oldRegsToReject);
        }

        advisorRegistrationRepository.saveAll(newRegs);
        // Không gán topic.setLecturer trước khi chốt danh sách!

        log.info("TBM đã phân công trực tiếp {} sinh viên cho GVHD {} trong kỳ {}",
                newRegs.size(), teacher.getTeacherCode(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeSupervisor(String semesterIdStr, UUID studentPublicId, ChangeSupervisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        validateRegistrationPeriodEnded(semester);
        MajorScope scope = majorScopeResolver.current();

        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getNewTeacherPublicId());
        Teacher newTeacher = sa.getTeacher();

        ThesisTopic topic = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> t.getStudent() != null && studentPublicId.equals(t.getStudent().getPublicId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

        validateStudentInScope(topic.getStudent(), scope);

        List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                semester.getId(), topic.getStudent().getId()
        );

        // Xác định đơn hiện tại của sinh viên
        AdvisorRegistration currentReg = existingRegs.stream()
                .filter(r -> r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
                        || r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                        || r.getStatus() == RegistrationStatus.HOD_APPROVED)
                .findFirst()
                .orElse(null);

        Teacher currentLecturer = currentReg != null ? currentReg.getLecturer() : topic.getLecturer();

        // Nếu giảng viên mới chính là giảng viên hiện tại thì bỏ qua
        if (currentLecturer != null && currentLecturer.getId().equals(newTeacher.getId())) {
            log.info("Giảng viên mới trùng với giảng viên hiện tại, bỏ qua thao tác đổi GVHD");
            return;
        }

        // Kiểm tra chỉ tiêu của GV mới
        long currentAssigned = countAssignedForLecturer(semester.getId(), newTeacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        if (currentAssigned + 1 > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên %s đã đủ chỉ tiêu (%d/%d SV), không thể nhận thêm",
                            advisorAssignmentMapping.mapTeacherFullName(newTeacher), currentAssigned, quota));
        }

        // Cập nhật trực tiếp lên bản ghi đơn hiện tại: gán lecturer mới, chuyển trạng thái đơn sang ASSIGNED_BY_HOD
        if (currentReg != null) {
            currentReg.setLecturer(newTeacher);
            currentReg.setStatus(RegistrationStatus.ASSIGNED_BY_HOD);
            currentReg.setProcessedAt(LocalDateTime.now());
            advisorRegistrationRepository.save(currentReg);
        } else {
            String initialTopicName = existingRegs.stream()
                    .map(AdvisorRegistration::getTopicName)
                    .filter(name -> name != null && !name.isBlank())
                    .findFirst()
                    .orElse(topic.getName());

            AdvisorRegistration newReg = AdvisorRegistration.builder()
                    .student(topic.getStudent())
                    .lecturer(newTeacher)
                    .semester(semester)
                    .topicName(initialTopicName)
                    .status(RegistrationStatus.ASSIGNED_BY_HOD)
                    .submittedAt(LocalDateTime.now())
                    .processedAt(LocalDateTime.now())
                    .build();
            advisorRegistrationRepository.save(newReg);
        }

        // Chuyển các đơn PENDING khác sang REJECTED nếu có
        for (AdvisorRegistration r : existingRegs) {
            if (currentReg != null && !r.getId().equals(currentReg.getId()) && r.getStatus() == RegistrationStatus.PENDING) {
                r.setStatus(RegistrationStatus.REJECTED);
                r.setProcessedAt(LocalDateTime.now());
                advisorRegistrationRepository.save(r);
            }
        }

        // Không gán topic.setLecturer trước khi chốt danh sách!

        log.info("TBM đã đổi GVHD 1 cho sinh viên {} từ GV {} sang GV {}",
                topic.getStudent().getStudentCode(),
                currentLecturer != null ? currentLecturer.getTeacherCode() : "chưa có",
                newTeacher.getTeacherCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeCoSupervisor(String semesterIdStr, UUID studentPublicId, ChangeCoSupervisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        validateRegistrationPeriodEnded(semester);
        MajorScope scope = majorScopeResolver.current();

        ThesisTopic topic = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> t.getStudent() != null && studentPublicId.equals(t.getStudent().getPublicId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

        validateStudentInScope(topic.getStudent(), scope);

        // Gỡ bỏ GVHD 2 nếu coTeacherPublicId == null
        if (request.getCoTeacherPublicId() == null) {
            topic.setCoLecturer(null);
            thesisTopicService.save(topic);
            log.info("TBM đã gỡ bỏ GVHD 2 của sinh viên {}", topic.getStudent().getStudentCode());
            return;
        }

        // 1. Chỉ cho phép gán GV phụ khi sinh viên đã có GVHD chính
        List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                semester.getId(), topic.getStudent().getId()
        );
        AdvisorRegistration mainReg = existingRegs.stream()
                .filter(r -> (r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                        || r.getStatus() == RegistrationStatus.HOD_APPROVED
                        || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD)
                        && r.getLecturer() != null)
                .findFirst()
                .orElse(null);

        Teacher mainTeacher = topic.getLecturer() != null ? topic.getLecturer()
                : (mainReg != null ? mainReg.getLecturer() : null);

        if (mainTeacher == null) {
            throw new AppException(ErrorCode.CO_SUPERVISOR_REQUIRES_MAIN_SUPERVISOR);
        }

        // 2. GV phụ không được trùng với GV chính
        Teacher coTeacher = teacherService.getTeacherEntity(request.getCoTeacherPublicId());
        if (mainTeacher.getId().equals(coTeacher.getId())) {
            throw new AppException(ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN);
        }

        if (topic.getCoLecturer() != null && topic.getCoLecturer().getId().equals(coTeacher.getId())) {
            return;
        }

        // 3. Kiểm tra giảng viên phụ phải thuộc danh sách GVHD của kỳ (semester_advisor) và đang hoạt động
        SemesterAdvisor sa = semesterAdvisorRepository.findBySemesterIdAndTeacherPublicId(semester.getId(), request.getCoTeacherPublicId())
                .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER));

        if (sa.getStatus() != ActiveStatus.ACTIVE) {
            throw new AppException(ErrorCode.TEACHER_NOT_ASSIGNED_IN_SEMESTER);
        }

        // 4. Kiểm tra chỉ tiêu (Mỗi đề tài làm GV phụ chiếm 1 suất vào max_students của GV đó)
        long currentAssigned = countAssignedForLecturer(semester.getId(), coTeacher.getId());
        int quota = sa.getMaxStudents() != null ? sa.getMaxStudents() : 0;
        if (currentAssigned + 1 > quota) {
            throw new AppException(ErrorCode.ADVISOR_QUOTA_EXCEEDED,
                    String.format("Giảng viên đồng hướng dẫn %s đã đủ chỉ tiêu (%d/%d SV), không thể nhận thêm",
                            advisorAssignmentMapping.mapTeacherFullName(coTeacher), currentAssigned, quota));
        }

        topic.setCoLecturer(coTeacher);
        thesisTopicService.save(topic);
        log.info("TBM đã gán GVHD 2 cho sinh viên {} là GV {}", topic.getStudent().getStudentCode(), coTeacher.getTeacherCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateRegistrationPeriodEnded(semester);
        MajorScope scope = majorScopeResolver.current();
        Account currentAccount = authenticationService.getAccountInfo();

        if (Boolean.TRUE.equals(request.getIsLocked())) {
            validateNotLocked(semester);

            // 1. Kiểm tra không còn bất kỳ đơn nào ở trạng thái PENDING
            List<AdvisorRegistration> allRegs = advisorRegistrationRepository.findAllWithDetailsBySemesterId(semester.getId());
            List<AdvisorRegistration> myRegs = allRegs.stream()
                    .filter(r -> r.getStudent() != null
                            && (r.getStudent().getMajor() == null || scope.allowsMajorId(r.getStudent().getMajor().getId())))
                    .toList();

            boolean hasPending = myRegs.stream()
                    .anyMatch(r -> r.getStatus() == RegistrationStatus.PENDING);
            if (hasPending) {
                throw new AppException(ErrorCode.PENDING_REGISTRATIONS_REMAIN);
            }

            // 2. Kiểm tra 100% sinh viên làm đồ án trong kỳ phải có GVHD
            List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
            List<ThesisTopic> myTopics = allTopics.stream()
                    .filter(t -> t.getStudent() != null
                            && (t.getStudent().getMajor() == null || scope.allowsMajorId(t.getStudent().getMajor().getId())))
                    .toList();

            if (myTopics.isEmpty()) {
                throw new AppException(ErrorCode.STUDENT_LIST_EMPTY, "Không có sinh viên nào thuộc ngành trong học kỳ này");
            }

            Map<Long, List<AdvisorRegistration>> regsByStudentId = myRegs.stream()
                    .filter(r -> r.getStudent() != null)
                    .collect(Collectors.groupingBy(r -> r.getStudent().getId()));

            for (ThesisTopic topic : myTopics) {
                Long studentId = topic.getStudent().getId();
                List<AdvisorRegistration> studentRegs = regsByStudentId.getOrDefault(studentId, List.of());
                boolean hasAdvisor = topic.getLecturer() != null
                        || studentRegs.stream().anyMatch(r ->
                                r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                                || r.getStatus() == RegistrationStatus.HOD_APPROVED
                                || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
                        );
                if (!hasAdvisor) {
                    throw new AppException(ErrorCode.UNASSIGNED_STUDENTS_REMAIN);
                }
            }

            // 3. Thực thi khi chốt:
            // - Chuyển TEACHER_APPROVED -> HOD_APPROVED (giữ ASSIGNED_BY_HOD)
            // - Cập nhật thesis_topic: lecturer_id, advisor_registration_id, co_lecturer_id, current_stage = STAGE_1_ADVISOR_ASSIGNED
            // - Gửi thông báo Notification
            List<AdvisorRegistration> regsToSave = new ArrayList<>();
            List<ThesisTopic> topicsToSave = new ArrayList<>();
            Map<Account, List<String>> teacherMainStudentsMap = new LinkedHashMap<>();
            Map<Account, List<String>> teacherCoStudentsMap = new LinkedHashMap<>();

            for (ThesisTopic topic : myTopics) {
                Long studentId = topic.getStudent().getId();
                List<AdvisorRegistration> studentRegs = regsByStudentId.getOrDefault(studentId, List.of());

                AdvisorRegistration approvedReg = studentRegs.stream()
                        .filter(r -> r.getStatus() == RegistrationStatus.TEACHER_APPROVED
                                || r.getStatus() == RegistrationStatus.ASSIGNED_BY_HOD
                                || r.getStatus() == RegistrationStatus.HOD_APPROVED)
                        .findFirst()
                        .orElse(null);

                Teacher lecturer = null;
                if (approvedReg != null) {
                    if (approvedReg.getStatus() == RegistrationStatus.TEACHER_APPROVED) {
                        approvedReg.setStatus(RegistrationStatus.HOD_APPROVED);
                        approvedReg.setProcessedAt(LocalDateTime.now());
                        regsToSave.add(approvedReg);
                    }
                    lecturer = approvedReg.getLecturer();
                    topic.setLecturer(lecturer);
                    topic.setAdvisorRegistration(approvedReg);
                } else if (topic.getLecturer() != null) {
                    lecturer = topic.getLecturer();
                }

                topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                topicsToSave.add(topic);

                // Gửi thông báo cho sinh viên
                if (topic.getStudent() != null && topic.getStudent().getAccount() != null && lecturer != null) {
                    String studentMsg = String.format("Danh sách phân công GVHD học kỳ %s đã được chốt. Bạn đã được phân công GVHD: %s.",
                            semester.getName(),
                            advisorAssignmentMapping.mapTeacherFullName(lecturer));
                    try {
                        notificationService.pushNotification(studentMsg, topic.getStudent().getAccount());
                    } catch (Exception e) {
                        log.error("Lỗi khi gửi thông báo cho sinh viên {}: {}", topic.getStudent().getStudentCode(), e.getMessage());
                    }
                }

                String studentName = (topic.getStudent() != null && topic.getStudent().getAccount() != null)
                        ? advisorAssignmentMapping.mapAccountName(topic.getStudent().getAccount())
                        : "";
                String studentCode = topic.getStudent() != null ? topic.getStudent().getStudentCode() : "";
                String studentInfo = studentName + " (" + studentCode + ")";

                if (lecturer != null && lecturer.getAccount() != null) {
                    teacherMainStudentsMap.computeIfAbsent(lecturer.getAccount(), k -> new ArrayList<>()).add(studentInfo);
                }

                if (topic.getCoLecturer() != null && topic.getCoLecturer().getAccount() != null) {
                    teacherCoStudentsMap.computeIfAbsent(topic.getCoLecturer().getAccount(), k -> new ArrayList<>()).add(studentInfo);
                }
            }

            if (!regsToSave.isEmpty()) {
                advisorRegistrationRepository.saveAll(regsToSave);
            }
            for (ThesisTopic t : topicsToSave) {
                thesisTopicService.save(t);
            }

            // Gửi thông báo gom cho từng GVHD chính
            for (Map.Entry<Account, List<String>> entry : teacherMainStudentsMap.entrySet()) {
                Account teacherAcc = entry.getKey();
                List<String> studentList = entry.getValue();
                String msg = String.format("Danh sách phân công GVHD học kỳ %s đã được chốt. Bạn được phân công hướng dẫn %d sinh viên: %s.",
                        semester.getName(), studentList.size(), String.join(", ", studentList));
                try {
                    notificationService.pushNotification(msg, teacherAcc);
                } catch (Exception e) {
                    log.error("Lỗi khi gửi thông báo cho GVHD: {}", e.getMessage());
                }
            }

            // Gửi thông báo gom cho từng GV đồng hướng dẫn
            for (Map.Entry<Account, List<String>> entry : teacherCoStudentsMap.entrySet()) {
                Account teacherAcc = entry.getKey();
                List<String> studentList = entry.getValue();
                String msg = String.format("Danh sách phân công GVHD học kỳ %s đã được chốt. Bạn được phân công đồng hướng dẫn %d sinh viên: %s.",
                        semester.getName(), studentList.size(), String.join(", ", studentList));
                try {
                    notificationService.pushNotification(msg, teacherAcc);
                } catch (Exception e) {
                    log.error("Lỗi khi gửi thông báo cho GV đồng hướng dẫn: {}", e.getMessage());
                }
            }

            semester.setIsAdvisorAssignmentLocked(true);
            semester.setAdvisorAssignmentLockedAt(LocalDateTime.now());
            semester.setAdvisorAssignmentLockedBy(currentAccount);
            log.info("TBM đã KHÓA danh sách phân công GVHD kỳ {}", semester.getName());
        } else {
            semester.setIsAdvisorAssignmentLocked(false);
            semester.setAdvisorAssignmentLockedAt(null);
            semester.setAdvisorAssignmentLockedBy(null);
            log.info("TBM đã MỞ KHÓA danh sách phân công GVHD kỳ {}", semester.getName());
        }

        semesterService.saveSemesterEntity(semester);
    }

    private void validateNotLocked(Semester semester) {
        if (Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked())) {
            throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        }
    }

    private void validateRegistrationPeriodEnded(Semester semester) {
        List<Deadline> deadlines = deadlineRepository.findBySemesterIdAndType(
                semester.getId(), DeadlineType.ADVISOR_REGISTRATION
        );
        if (deadlines == null || deadlines.isEmpty()) {
            return;
        }
        boolean isStillActive = deadlines.stream()
                .filter(d -> Boolean.TRUE.equals(d.getIsActive()))
                .anyMatch(d -> d.getEndDate() != null && LocalDateTime.now().isBefore(d.getEndDate()));

        if (isStillActive) {
            throw new AppException(ErrorCode.ADVISOR_REGISTRATION_PERIOD_ACTIVE);
        }
    }

    private void validateRegBelongsToSemester(AdvisorRegistration reg, Semester semester) {
        if (reg == null || reg.getSemester() == null || !reg.getSemester().getId().equals(semester.getId())) {
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }
    }

    private void validateStudentInScope(Student student, MajorScope scope) {
        if (student == null || student.getMajor() == null || !scope.allowsMajorId(student.getMajor().getId())) {
            throw new AppException(ErrorCode.MAJOR_NOT_IN_SCOPE);
        }
    }
}

package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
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
import com.example.tlu_gpms_system.features.semester.entity.Semester;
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

        List<AdvisorTitleQuotaDTO> defaultQuotas = advisorService.getAdvisorTitleQuotas(String.valueOf(semester.getId()));

        List<LecturerAssignmentItemResponse> lecturerItems = allTeachers.stream()
                .map(t -> {
                    SemesterAdvisor sa = saByTeacherId.get(t.getId());
                    int assigned = assignedCountMap.getOrDefault(t.getId(), 0);
                    int quota = 0;
                    if (sa != null && sa.getMaxStudents() != null) {
                        quota = sa.getMaxStudents();
                    } else {
                        quota = resolveDefaultQuotaForTeacher(t, defaultQuotas);
                    }
                    return advisorAssignmentMapping.toLecturerItem(t, quota, assigned, scope);
                })
                .filter(Objects::nonNull)
                .toList();

        return filterLecturerItems(lecturerItems, majorId, unitType, category, keyword);
    }

    /**
     * Tính toán số lượng sinh viên đang được hướng dẫn theo từng giảng viên trong kỳ.
     * Nguồn chân lý:
     * 1. Sinh viên đã có GVHD chính thức trong bảng đề tài (ThesisTopic.lecturer).
     * 2. Sinh viên có đơn ở trạng thái GV đã chấp thuận (TEACHER_APPROVED) nhưng chưa gán đề tài chính thức.
     */
    private Map<Long, Integer> buildAssignedCountMap(Semester semester) {
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
        List<AdvisorRegistration> teacherApprovedRegs = advisorRegistrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                semester.getId(), RegistrationStatus.TEACHER_APPROVED
        );

        Map<Long, Integer> assignedCountMap = new HashMap<>();
        Set<Long> assignedStudentIds = new HashSet<>();

        // 1. Đếm từ các đề tài đã có GVHD chính thức (APPROVED)
        for (ThesisTopic t : allTopics) {
            if (t.getLecturer() != null && t.getStudent() != null) {
                assignedCountMap.merge(t.getLecturer().getId(), 1, Integer::sum);
                assignedStudentIds.add(t.getStudent().getId());
            }
        }

        // 2. Đếm từ các đơn GV đã duyệt sơ bộ (TEACHER_APPROVED - tab Đã nhận GV) nhưng chưa gán đề tài chính thức
        for (AdvisorRegistration reg : teacherApprovedRegs) {
            if (reg.getLecturer() != null && reg.getStudent() != null
                    && !assignedStudentIds.contains(reg.getStudent().getId())) {
                assignedCountMap.merge(reg.getLecturer().getId(), 1, Integer::sum);
                assignedStudentIds.add(reg.getStudent().getId());
            }
        }

        return assignedCountMap;
    }

    /**
     * Tính số sinh viên hiện đang nhận của 1 giảng viên cụ thể để kiểm tra chỉ tiêu (Quota Check).
     */
    private long countAssignedForLecturer(Long semesterId, Long teacherId) {
        List<ThesisTopic> allTopics = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);
        List<AdvisorRegistration> teacherApprovedRegs = advisorRegistrationRepository.findAllWithDetailsBySemesterIdAndStatus(
                semesterId, RegistrationStatus.TEACHER_APPROVED
        );

        long count = 0;
        Set<Long> countedStudentIds = new HashSet<>();

        for (ThesisTopic t : allTopics) {
            if (t.getLecturer() != null && t.getLecturer().getId().equals(teacherId) && t.getStudent() != null) {
                count++;
                countedStudentIds.add(t.getStudent().getId());
            } else if (t.getStudent() != null && t.getLecturer() != null) {
                countedStudentIds.add(t.getStudent().getId());
            }
        }

        for (AdvisorRegistration reg : teacherApprovedRegs) {
            if (reg.getLecturer() != null && reg.getLecturer().getId().equals(teacherId)
                    && reg.getStudent() != null && !countedStudentIds.contains(reg.getStudent().getId())) {
                count++;
                countedStudentIds.add(reg.getStudent().getId());
            }
        }

        return count;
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
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        MajorScope scope = majorScopeResolver.current();

        List<AdvisorRegistration> regs = advisorRegistrationRepository.findAllWithDetailsByPublicIdIn(request.getRegistrationPublicIds());
        if (regs.isEmpty()) {
            throw new AppException(ErrorCode.REGISTRATION_NOT_FOUND);
        }

        for (AdvisorRegistration reg : regs) {
            validateRegBelongsToSemester(reg, semester);
            validateStudentInScope(reg.getStudent(), scope);

            if (reg.getStatus() != RegistrationStatus.TEACHER_APPROVED) {
                throw new AppException(ErrorCode.REGISTRATION_STATUS_INVALID,
                        "Đơn đăng ký của sinh viên " + reg.getStudent().getStudentCode() + " không ở trạng thái giáo viên đã chấp thuận");
            }

            reg.setStatus(RegistrationStatus.HOD_APPROVED);
            reg.setProcessedAt(LocalDateTime.now());

            ThesisTopic topic = thesisTopicService.getTopicBySemesterAndStudent(semester.getId(), reg.getStudent().getId())
                    .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

            topic.setLecturer(reg.getLecturer());
            topic.setAdvisorRegistration(reg);
            if (topic.getName() == null || topic.getName().isBlank()) {
                topic.setName(reg.getTopicName());
            }
//            if (topic.getDescription() == null || topic.getDescription().isBlank()) {
//                topic.setDescription(reg.getDescription());
//            }
            thesisTopicService.save(topic);
        }

        advisorRegistrationRepository.saveAll(regs);
        log.info("TBM đã phê duyệt {} đơn đăng ký GVHD trong kỳ {}", regs.size(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectRegistrations(String semesterIdStr, RejectRegistrationsRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        MajorScope scope = majorScopeResolver.current();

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
        MajorScope scope = majorScopeResolver.current();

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

            // Hủy/từ chối các đơn cũ (nếu có) của sinh viên trong kỳ này để tránh đếm trùng
            List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                    semester.getId(), topic.getStudent().getId()
            );
            for (AdvisorRegistration oldReg : existingRegs) {
                if (oldReg.getStatus() != RegistrationStatus.REJECTED) {
                    oldReg.setStatus(RegistrationStatus.REJECTED);
                    oldReg.setProcessedAt(LocalDateTime.now());
                    oldRegsToReject.add(oldReg);
                }
            }

            AdvisorRegistration reg = AdvisorRegistration.builder()
                    .student(topic.getStudent())
                    .lecturer(teacher)
                    .semester(semester)
                    .topicName(topic.getName())
                    //.description(topic.getDescription())
                    .status(RegistrationStatus.ASSIGNED_BY_HOD)
                    .submittedAt(LocalDateTime.now())
                    .processedAt(LocalDateTime.now())
                    .build();

            newRegs.add(reg);
        }

        if (!oldRegsToReject.isEmpty()) {
            advisorRegistrationRepository.saveAll(oldRegsToReject);
        }

        List<AdvisorRegistration> savedRegs = advisorRegistrationRepository.saveAll(newRegs);
        for (AdvisorRegistration saved : savedRegs) {
            ThesisTopic topic = topicByStudentPublicId.get(saved.getStudent().getPublicId());
            topic.setLecturer(teacher);
            topic.setAdvisorRegistration(saved);
            thesisTopicService.save(topic);
        }

        log.info("TBM đã phân công trực tiếp {} sinh viên cho GVHD {} trong kỳ {}",
                savedRegs.size(), teacher.getTeacherCode(), semester.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeSupervisor(String semesterIdStr, UUID studentPublicId, ChangeSupervisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        MajorScope scope = majorScopeResolver.current();

        SemesterAdvisor sa = advisorService.ensureSemesterAdvisor(semester.getId(), request.getNewTeacherPublicId());
        Teacher newTeacher = sa.getTeacher();

        ThesisTopic topic = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> t.getStudent() != null && studentPublicId.equals(t.getStudent().getPublicId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

        validateStudentInScope(topic.getStudent(), scope);

        // Nếu giảng viên mới chính là giảng viên hiện tại thì bỏ qua
        Teacher oldLecturer = topic.getLecturer();
        if (oldLecturer != null && oldLecturer.getId().equals(newTeacher.getId())) {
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

        // Hủy/từ chối tất cả các đơn đăng ký cũ của sinh viên trong kỳ này để giải phóng số lượng của GV cũ
        List<AdvisorRegistration> existingRegs = advisorRegistrationRepository.findAllBySemesterIdAndStudentId(
                semester.getId(), topic.getStudent().getId()
        );
        for (AdvisorRegistration oldReg : existingRegs) {
            if (oldReg.getStatus() != RegistrationStatus.REJECTED) {
                oldReg.setStatus(RegistrationStatus.REJECTED);
                oldReg.setProcessedAt(LocalDateTime.now());
            }
        }
        if (!existingRegs.isEmpty()) {
            advisorRegistrationRepository.saveAll(existingRegs);
        }

        // Tạo đơn mới với trạng thái ASSIGNED_BY_HOD cho giảng viên mới
        AdvisorRegistration reg = AdvisorRegistration.builder()
                .student(topic.getStudent())
                .lecturer(newTeacher)
                .semester(semester)
                .topicName(topic.getName())
                //.description(topic.getDescription())
                .status(RegistrationStatus.ASSIGNED_BY_HOD)
                .submittedAt(LocalDateTime.now())
                .processedAt(LocalDateTime.now())
                .build();
        advisorRegistrationRepository.save(reg);

        topic.setLecturer(newTeacher);
        topic.setAdvisorRegistration(reg);
        thesisTopicService.save(topic);

        log.info("TBM đã đổi GVHD 1 cho sinh viên {} từ GV {} sang GV {}",
                topic.getStudent().getStudentCode(),
                oldLecturer != null ? oldLecturer.getTeacherCode() : "chưa có",
                newTeacher.getTeacherCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeCoSupervisor(String semesterIdStr, UUID studentPublicId, ChangeCoSupervisorRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        validateNotLocked(semester);
        MajorScope scope = majorScopeResolver.current();

        ThesisTopic topic = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
                .filter(t -> t.getStudent() != null && studentPublicId.equals(t.getStudent().getPublicId()))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.STUDENT_NOT_IN_SEMESTER));

        validateStudentInScope(topic.getStudent(), scope);

        if (request.getCoTeacherPublicId() == null) {
            topic.setCoLecturer(null);
            thesisTopicService.save(topic);
            log.info("TBM đã gỡ bỏ GVHD 2 của sinh viên {}", topic.getStudent().getStudentCode());
            return;
        }

        Teacher coTeacher = teacherService.getTeacherEntity(request.getCoTeacherPublicId());
        if (topic.getLecturer() != null && topic.getLecturer().getId().equals(coTeacher.getId())) {
            throw new AppException(ErrorCode.CO_SUPERVISOR_SAME_AS_MAIN);
        }

        topic.setCoLecturer(coTeacher);
        thesisTopicService.save(topic);
        log.info("TBM đã gán GVHD 2 cho sinh viên {} là GV {}", topic.getStudent().getStudentCode(), coTeacher.getTeacherCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request) {
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);
        Account currentAccount = authenticationService.getAccountInfo();

        if (Boolean.TRUE.equals(request.getIsLocked())) {
            semester.setIsAdvisorAssignmentLocked(true);
            semester.setAdvisorAssignmentLockedAt(LocalDateTime.now());
            semester.setAdvisorAssignmentLockedBy(currentAccount);

            // Chuyển giai đoạn sang STAGE_1_ADVISOR_ASSIGNED cho các đề tài đã có GVHD
            List<ThesisTopic> topics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId());
            for (ThesisTopic t : topics) {
                if (t.getLecturer() != null && t.getCurrentStage() == ThesisStage.STAGE_1_REGISTERING_ADVISOR) {
                    t.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
                    thesisTopicService.save(t);
                }
            }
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

    private int resolveDefaultQuotaForTeacher(Teacher teacher, List<AdvisorTitleQuotaDTO> quotas) {
        if (teacher == null || quotas == null || quotas.isEmpty()) return 0;
        boolean isInternal = teacher.getOrganization() != null && teacher.getOrganization().contains("Thủy lợi");
        if (teacher.getAcademicTitle() != null && teacher.getAcademicTitle().getId() != null) {
            Long titleId = teacher.getAcademicTitle().getId();
            for (AdvisorTitleQuotaDTO q : quotas) {
                if (titleId.equals(q.getAcademicTitleId())) {
                    Integer qVal = isInternal ? q.getInternalQuota() : q.getExternalQuota();
                    return qVal != null ? qVal : 0;
                }
            }
        }
        return isInternal ? 5 : 3;
    }
}

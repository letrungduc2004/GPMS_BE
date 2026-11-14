package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.helper.teacher.TeacherOrganization;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncilMember;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.mapper.DefenseCouncilMapping;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilMemberRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.github.f4b6a3.uuid.UuidCreator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DefenseCouncilServiceImpl implements DefenseCouncilService {

    private final DefenseCouncilRepository councilRepository;
    private final DefenseCouncilMemberRepository memberRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final TeacherRepository teacherRepository;
    private final AccountRepository accountRepository;
    private final ThesisTopicRepository thesisTopicRepository;
    private final MajorRepository majorRepository;
    private final SemesterService semesterService;
    private final MajorService majorService;
    private final MajorScopeResolver majorScopeResolver;
    private final AuthenticationService authenticationService;
    private final DefenseCouncilMapping defenseCouncilMapping;

    /**
     * 1. Lấy toàn bộ dữ liệu tổng quan cho Quản lý Hội đồng bảo vệ
     */
    @Override
    @Transactional
    public CouncilOverviewResponse getCouncilOverview(String semesterId, String majorId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Major major = resolveMajor(majorId);

        majorScopeResolver.requireAllows(major);

        List<DefenseCouncil> councils = councilRepository.findAllBySemesterIdAndMajorIdOrderByCodeAsc(semester.getId(), major.getId());

        String majorCode = cleanMajorCode(major);
        String year = extractYear(semester);

        // Chuẩn hóa tự động tên (HD + ngành + số, VD: HD KTPM 01) và mã (kèm năm, VD: KTPM202601) cho các hội đồng hiện có
        for (DefenseCouncil c : councils) {
            String currentCode = c.getCode();
            String currentName = c.getName();
            String suffix = "01";
            if (currentCode != null && currentCode.length() >= 2) {
                String last2 = currentCode.substring(currentCode.length() - 2);
                if (last2.matches("\\d{2}")) {
                    suffix = last2;
                }
            }

            String expectedName = "HD " + majorCode + " " + suffix;
            String expectedCode = majorCode + year + suffix;
            boolean updated = false;

            if (!expectedName.equals(currentName)) {
                c.setName(expectedName);
                updated = true;
            }
            if (!expectedCode.equals(currentCode) && !councilRepository.existsBySemesterIdAndCode(semester.getId(), expectedCode)) {
                c.setCode(expectedCode);
                updated = true;
            }
            if (updated) {
                councilRepository.save(c);
            }
        }

        List<Long> councilIds = councils.stream().map(DefenseCouncil::getId).toList();
        Map<Long, List<DefenseCouncilMember>> membersByCouncil = new HashMap<>();
        Map<Long, Integer> studentCountByCouncil = new HashMap<>();

        if (!councilIds.isEmpty()) {
            List<DefenseCouncilMember> allMembers = memberRepository.findAllByCouncilIdInWithTeacherDetails(councilIds);
            for (DefenseCouncilMember member : allMembers) {
                membersByCouncil.computeIfAbsent(member.getCouncil().getId(), k -> new ArrayList<>()).add(member);
            }

            List<DefenseAssignment> allAssignments = assignmentRepository.findAllByCouncilIdIn(councilIds);
            for (DefenseAssignment assignment : allAssignments) {
                Long cId = assignment.getCouncil().getId();
                studentCountByCouncil.put(cId, studentCountByCouncil.getOrDefault(cId, 0) + 1);
            }
        }

        List<DefenseCouncilResponse> councilResponses = councils.stream().map(c -> {
            List<DefenseCouncilMember> members = membersByCouncil.getOrDefault(c.getId(), Collections.emptyList());
            int studentCount = studentCountByCouncil.getOrDefault(c.getId(), 0);
            return defenseCouncilMapping.toResponse(c, members, studentCount);
        }).toList();

        long incompleteCouncilCount = councils.stream()
                .filter(c -> membersByCouncil.getOrDefault(c.getId(), Collections.emptyList()).size() < 5
                        || c.getStatus() != CouncilStatus.PUBLISHED)
                .count();

        long waitingStudentCount = thesisTopicRepository.countWaitingTopicsForDefense(semester.getId(), major.getId());

        return defenseCouncilMapping.toOverviewResponse(councilResponses, incompleteCouncilCount, waitingStudentCount);
    }

    /**
     * 2. BƯỚC 11 - PHA 1: Tạo hàng loạt hội đồng theo số lượng & sinh mã tự động (VD: KTPM202601, KTPM202602...)
     */
    @Override
    @Transactional
    public List<DefenseCouncilResponse> batchCreateCouncils(BatchCreateCouncilRequest req, Long creatorAccountId) {
        if (req.defenseEndTime().isBefore(req.defenseStartTime())) {
            throw new AppException(ErrorCode.COUNCIL_DATES_INVALID);
        }

        Semester semester = semesterService.resolveSemesterEntity(req.getSemesterIdStr());
        Major major = resolveMajor(req.getMajorIdStr());

        majorScopeResolver.requireAllows(major);

        Account creator = getAccount(creatorAccountId);

        int existingCount = councilRepository.countBySemesterIdAndMajorId(semester.getId(), major.getId());
        List<DefenseCouncil> createdCouncils = new ArrayList<>();

        String cleanCode = cleanMajorCode(major);
        String year = extractYear(semester);

        int generatedIndex = existingCount;
        for (int i = 1; i <= req.quantity(); i++) {
            generatedIndex++;
            String suffix = String.format("%02d", generatedIndex);
            String code = cleanCode + year + suffix;

            while (councilRepository.existsBySemesterIdAndCode(semester.getId(), code)) {
                generatedIndex++;
                suffix = String.format("%02d", generatedIndex);
                code = cleanCode + year + suffix;
            }

            // Tên: HD + ngành + số (VD: HD KTPM 01, HD KTPM 02)
            String name = "HD " + cleanCode + " " + suffix;

            DefenseCouncil council = DefenseCouncil.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .semester(semester)
                    .major(major)
                    .code(code)
                    .name(name)
                    .defenseStartTime(req.defenseStartTime())
                    .defenseEndTime(req.defenseEndTime())
                    .status(CouncilStatus.DRAFT)
                    .createdBy(creator)
                    .build();

            createdCouncils.add(councilRepository.save(council));
        }

        return createdCouncils.stream()
                .map(c -> defenseCouncilMapping.toResponse(c, Collections.emptyList(), 0))
                .toList();
    }

    /**
     * 3. Tab 1: Cập nhật phòng hoặc ngày giờ bảo vệ trực tiếp trên bảng
     */
    @Override
    @Transactional
    public DefenseCouncilResponse updateCouncil(UUID councilPublicId, UpdateCouncilRequest req) {
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());

        if (council.getStatus() == CouncilStatus.COMPLETED || council.getStatus() == CouncilStatus.CANCELLED) {
            throw new AppException(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        }

        LocalDateTime newStart = req.defenseStartTime() != null ? req.defenseStartTime() : council.getDefenseStartTime();
        LocalDateTime newEnd = req.defenseEndTime() != null ? req.defenseEndTime() : council.getDefenseEndTime();

        if (newStart != null && newEnd != null && newEnd.isBefore(newStart)) {
            throw new AppException(ErrorCode.COUNCIL_DATES_INVALID);
        }

        if (req.defenseStartTime() != null) {
            council.setDefenseStartTime(req.defenseStartTime());
        }
        if (req.defenseEndTime() != null) {
            council.setDefenseEndTime(req.defenseEndTime());
        }
        if (req.location() != null) {
            council.setLocation(req.location().trim());
        }

        council = councilRepository.save(council);
        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
        int studentCount = assignmentRepository.countByCouncilId(council.getId());

        return defenseCouncilMapping.toResponse(council, members, studentCount);
    }

    /**
     * 4. Tab 2: Lấy danh sách giảng viên ứng viên (Hỗ trợ lọc Trong BM / Ngoài BM / Ngoài trường & Tìm kiếm)
     */
    @Override
    @Transactional(readOnly = true)
    public List<TeacherCandidateResponse> getCandidateTeachers(
            String semesterId,
            String majorId,
            String scope,
            boolean assignedOnly,
            String keyword) {

        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Major major = resolveMajor(majorId);

        majorScopeResolver.requireAllows(major);

        // Map teacherId -> list councilCodes in this semester
        List<DefenseCouncilMember> semesterMembers = memberRepository.findAllByCouncilSemesterId(semester.getId());
        Map<Long, List<String>> teacherAssignedCouncilsMap = new HashMap<>();
        for (DefenseCouncilMember member : semesterMembers) {
            teacherAssignedCouncilsMap
                    .computeIfAbsent(member.getTeacher().getId(), k -> new ArrayList<>())
                    .add(member.getCouncil().getCode());
        }

        List<Teacher> teachers = teacherRepository.findAll();

        String normalizedKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : null;
        String filterScope = (scope != null && !scope.isBlank()) ? scope.trim().toUpperCase() : "ALL";

        return teachers.stream()
                .filter(teacher -> {
                    Account acc = teacher.getAccount();
                    boolean isInternal = teacher.getOrganization() != null
                            && (teacher.getOrganization().equals(TeacherOrganization.TLU_NAME)
                            || (acc != null && acc.getEmail() != null && acc.getEmail().endsWith("@tlu.edu.vn")));

                    boolean inMajor = isInternal && teacher.getMajor() != null && teacher.getMajor().getId().equals(major.getId());
                    boolean outMajor = isInternal && !inMajor;
                    boolean isExternal = !isInternal;

                    // Scope filter
                    if ("IN_MAJOR".equals(filterScope) && !inMajor) return false;
                    if ("OUT_MAJOR".equals(filterScope) && !outMajor) return false;
                    if ("EXTERNAL".equals(filterScope) && !isExternal) return false;

                    // Assigned filter
                    boolean isAssigned = teacherAssignedCouncilsMap.containsKey(teacher.getId());
                    if (assignedOnly && !isAssigned) return false;

                    // Keyword filter
                    if (normalizedKeyword != null) {
                        String teacherCode = teacher.getTeacherCode() != null ? teacher.getTeacherCode().toLowerCase() : "";
                        String fullName = acc != null ? (acc.getFirstName() + " " + acc.getLastName()).toLowerCase() : "";
                        String email = acc != null && acc.getEmail() != null ? acc.getEmail().toLowerCase() : "";
                        String phone = acc != null && acc.getPhone() != null ? acc.getPhone().toLowerCase() : "";
                        String organization = teacher.getOrganization() != null ? teacher.getOrganization().toLowerCase() : "";
                        String title = teacher.getAcademicTitle() != null ? teacher.getAcademicTitle().getAbbreviation().toLowerCase() : "";

                        return teacherCode.contains(normalizedKeyword)
                                || fullName.contains(normalizedKeyword)
                                || email.contains(normalizedKeyword)
                                || phone.contains(normalizedKeyword)
                                || organization.contains(normalizedKeyword)
                                || title.contains(normalizedKeyword);
                    }

                    return true;
                })
                .map(teacher -> {
                    Account acc = teacher.getAccount();
                    boolean isInternal = teacher.getOrganization() != null
                            && (teacher.getOrganization().equals(TeacherOrganization.TLU_NAME)
                            || (acc != null && acc.getEmail() != null && acc.getEmail().endsWith("@tlu.edu.vn")));

                    boolean inMajor = isInternal && teacher.getMajor() != null && teacher.getMajor().getId().equals(major.getId());
                    String teacherScope = inMajor ? "IN_MAJOR" : (isInternal ? "OUT_MAJOR" : "EXTERNAL");

                    boolean isAssigned = teacherAssignedCouncilsMap.containsKey(teacher.getId());
                    List<String> assignedCodes = teacherAssignedCouncilsMap.getOrDefault(teacher.getId(), Collections.emptyList());

                    return defenseCouncilMapping.toTeacherCandidateResponse(teacher, teacherScope, isAssigned, assignedCodes);
                })
                .sorted(Comparator.comparing(TeacherCandidateResponse::fullName))
                .toList();
    }

    /**
     * 5. Tab 2: Lưu phân công thành viên hội đồng (Chủ tịch, Thư ký, Ủy viên)
     * Ràng buộc:
     * - Tối đa 1 Chủ tịch (CHAIRPERSON), 1 Thư ký (SECRETARY), 3 Ủy viên (COUNCIL_MEMBER)
     * - Không trùng giảng viên trong cùng hội đồng
     * - Nếu Account của giảng viên đang status = false -> tự động kích hoạt (status = true)
     * - Đủ 5/5 thành viên (1 CT + 1 TK + 3 UV) -> chuyển trạng thái Hội đồng sang PUBLISHED
     */
    @Override
    @Transactional
    public DefenseCouncilResponse assignCouncilMembers(UUID councilPublicId, AssignCouncilMembersRequest req) {
        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());

        if (council.getStatus() == CouncilStatus.COMPLETED || council.getStatus() == CouncilStatus.CANCELLED) {
            throw new AppException(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);
        }

        long chairCount = req.members().stream().filter(m -> m.role() == CouncilMemberRole.CHAIRPERSON).count();
        long secCount = req.members().stream().filter(m -> m.role() == CouncilMemberRole.SECRETARY).count();
        long memberCount = req.members().stream().filter(m -> m.role() == CouncilMemberRole.COUNCIL_MEMBER).count();

        if (chairCount > 1) throw new AppException(ErrorCode.COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED);
        if (secCount > 1) throw new AppException(ErrorCode.COUNCIL_SECRETARY_LIMIT_EXCEEDED);
        if (memberCount > 3) throw new AppException(ErrorCode.COUNCIL_MEMBER_LIMIT_EXCEEDED);

        Set<Long> uniqueTeacherIds = req.members().stream()
                .map(AssignCouncilMembersRequest.MemberSlotDto::teacherId)
                .collect(Collectors.toSet());
        if (uniqueTeacherIds.size() != req.members().size()) {
            throw new AppException(ErrorCode.COUNCIL_DUPLICATE_TEACHER);
        }

        memberRepository.deleteAllByCouncilId(council.getId());
        memberRepository.flush();

        LocalDateTime now = LocalDateTime.now();
        List<DefenseCouncilMember> newMembers = new ArrayList<>();

        for (AssignCouncilMembersRequest.MemberSlotDto slot : req.members()) {
            Teacher teacher = teacherRepository.findById(slot.teacherId())
                    .orElseThrow(() -> new AppException(ErrorCode.TEACHER_NOT_FOUND));

            Account teacherAccount = teacher.getAccount();
            if (teacherAccount != null && Boolean.FALSE.equals(teacherAccount.getStatus())) {
                teacherAccount.setStatus(true);
                accountRepository.save(teacherAccount);
            }

            DefenseCouncilMember member = DefenseCouncilMember.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .council(council)
                    .teacher(teacher)
                    .role(slot.role())
                    .assignedAt(now)
                    .build();
            newMembers.add(memberRepository.save(member));
        }

        if (newMembers.size() == 5 && chairCount == 1 && secCount == 1) {
            council.setStatus(CouncilStatus.PUBLISHED);
            if (council.getPublishedAt() == null) {
                council.setPublishedAt(now);
            }
        } else {
            council.setStatus(CouncilStatus.DRAFT);
        }
        council = councilRepository.save(council);

        int studentCount = assignmentRepository.countByCouncilId(council.getId());
        return defenseCouncilMapping.toResponse(council, newMembers, studentCount);
    }

    /**
     * 6. Tab 3: Lấy danh sách sinh viên đủ điều kiện (STAGE_4_REPORT_APPROVED & không đình chỉ)
     */
    @Override
    @Transactional(readOnly = true)
    public Page<EligibleStudentTopicResponse> getEligibleStudents(
            String semesterId,
            String majorId,
            boolean assigned,
            Pageable pageable) {

        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        Major major = resolveMajor(majorId);

        majorScopeResolver.requireAllows(major);

        Page<ThesisTopic> topics = thesisTopicRepository.findEligibleTopicsForDefense(
                semester.getId(), major.getId(), assigned, pageable);

        return topics.map(topic -> {
            Optional<DefenseAssignment> assignmentOpt = assignmentRepository.findByThesisTopicId(topic.getId());
            return defenseCouncilMapping.toEligibleStudentTopicResponse(topic, assignmentOpt.orElse(null));
        });
    }

    /**
     * 7. Tab 3: Gán danh sách đề tài sinh viên vào hội đồng
     */
    @Override
    @Transactional
    public DefenseCouncilResponse assignStudentsToCouncil(
            UUID councilPublicId,
            AssignStudentsRequest req,
            Long currentAccountId) {

        DefenseCouncil council = councilRepository.findByPublicId(councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.COUNCIL_NOT_FOUND));

        majorScopeResolver.requireAllows(council.getMajor());

        Account currentAccount = getAccount(currentAccountId);
        LocalDateTime now = LocalDateTime.now();

        for (UUID topicPublicId : req.thesisTopicPublicIds()) {
            ThesisTopic topic = thesisTopicRepository.findByPublicId(topicPublicId)
                    .orElseThrow(() -> new AppException(ErrorCode.THESIS_TOPIC_NOT_FOUND));

            // Check 1: Đúng ngành & học kỳ của Hội đồng
            if (topic.getStudent() == null || topic.getStudent().getMajor() == null
                    || !topic.getStudent().getMajor().getId().equals(council.getMajor().getId())
                    || topic.getSemester() == null
                    || !topic.getSemester().getId().equals(council.getSemester().getId())) {
                throw new AppException(ErrorCode.TOPIC_MAJOR_SEMESTER_MISMATCH);
            }

            // Check 2: Đã hoàn thiện STAGE_4_REPORT_APPROVED
            if (topic.getCurrentStage() != ThesisStage.STAGE_4_REPORT_APPROVED) {
                throw new AppException(ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);
            }

            // Check 3: Không bị đình chỉ trong kỳ
            if (topic.getStatus() == TopicStatus.DISQUALIFIED || topic.getStatus() == TopicStatus.CANCELLED) {
                throw new AppException(ErrorCode.TOPIC_STUDENT_SUSPENDED);
            }

            // Check 4: Đề tài chưa được gán vào hội đồng nào (quan hệ 1-1)
            if (assignmentRepository.existsByThesisTopicId(topic.getId())) {
                throw new AppException(ErrorCode.TOPIC_ALREADY_ASSIGNED_TO_COUNCIL);
            }

            DefenseAssignment assignment = DefenseAssignment.builder()
                    .publicId(UuidCreator.getTimeOrderedEpoch())
                    .council(council)
                    .thesisTopic(topic)
                    .defenseStatus(DefenseStatus.ASSIGNED_TO_COUNCIL)
                    .room(council.getLocation())
                    .assignedBy(currentAccount)
                    .assignedAt(now)
                    .build();

            assignmentRepository.save(assignment);
        }

        List<DefenseCouncilMember> members = memberRepository.findAllByCouncilIdWithTeacherDetails(council.getId());
        int studentCount = assignmentRepository.countByCouncilId(council.getId());
        return defenseCouncilMapping.toResponse(council, members, studentCount);
    }

    /**
     * 8. Tab 3: Gỡ sinh viên khỏi hội đồng
     */
    @Override
    @Transactional
    public void removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId) {
        DefenseAssignment assignment = assignmentRepository.findByPublicIdAndCouncilPublicId(assignmentPublicId, councilPublicId)
                .orElseThrow(() -> new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND));

        majorScopeResolver.requireAllows(assignment.getCouncil().getMajor());

        if (assignment.getDefenseStatus() != DefenseStatus.ASSIGNED_TO_COUNCIL) {
            throw new AppException(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);
        }

        assignmentRepository.delete(assignment);
    }

    private Major resolveMajor(String majorIdStr) {
        if (majorIdStr == null || majorIdStr.isBlank()) {
            throw new AppException(ErrorCode.MAJOR_NOT_FOUND);
        }
        try {
            return majorService.getMajorEntity(majorIdStr.trim());
        } catch (AppException e) {
            return majorRepository.findByCode(majorIdStr.trim())
                    .orElseThrow(() -> new AppException(ErrorCode.MAJOR_NOT_FOUND));
        }
    }

    private Account getAccount(Long accountId) {
        if (accountId != null) {
            return accountRepository.findById(accountId)
                    .orElseGet(authenticationService::getAccountInfo);
        }
        return authenticationService.getAccountInfo();
    }

    private String extractYear(Semester semester) {
        if (semester != null && semester.getAcademicYear() != null && !semester.getAcademicYear().isBlank()) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})").matcher(semester.getAcademicYear());
            if (m.find()) {
                return m.group(1);
            }
        }
        if (semester != null && semester.getStartDate() != null) {
            return String.valueOf(semester.getStartDate().getYear());
        }
        return String.valueOf(java.time.LocalDate.now().getYear());
    }

    private String cleanMajorCode(Major major) {
        String rawCode = (major != null && major.getCode() != null && !major.getCode().isBlank())
                ? major.getCode().trim().toUpperCase()
                : "HD";
        String clean = rawCode.replaceAll("\\d+$", "");
        return clean.isBlank() ? rawCode : clean;
    }
}

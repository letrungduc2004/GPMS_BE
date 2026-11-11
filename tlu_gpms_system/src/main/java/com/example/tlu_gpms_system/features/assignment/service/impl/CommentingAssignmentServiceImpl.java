package com.example.tlu_gpms_system.features.assignment.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.repository.TeacherRepository;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.assignment.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.assignment.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.assignment.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.assignment.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.assignment.mapper.CommentingLecturerMapping;
import com.example.tlu_gpms_system.features.assignment.service.CommentingAssignmentService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Service xử lý logic Phân công Giảng viên Nhận xét (commenting_lecturer).
 */
@Service
@RequiredArgsConstructor
public class CommentingAssignmentServiceImpl implements CommentingAssignmentService {

    private final SemesterService semesterService;
    private final AdvisorService advisorService;
    private final TeacherRepository teacherRepository;
    private final ThesisTopicRepository thesisTopicRepository;
    private final ThesisOutlineRepository thesisOutlineRepository;
    private final CommentingLecturerMapping commentingLecturerMapping;

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(readOnly = true)
    public List<CommentingLecturerResponseDTO> getCommentingLecturersWithWorkload(String semesterId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);

        // 1. Lấy danh sách GVHD trong học kỳ (đối tượng commenting_lecturer lấy từ supervisors)
        List<SemesterAdvisor> activeAdvisors = advisorService.getActiveSemesterAdvisors(semester.getId());
        if (activeAdvisors == null || activeAdvisors.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Đếm tải công việc (COUNT group by) tránh N+1 Query
        List<Tuple> countTuples = thesisTopicRepository.countCommentingStudentsByLecturer(semester.getId());
        Map<Long, Long> workloadMap = new HashMap<>();
        for (Tuple tuple : countTuples) {
            Long lecturerId = tuple.get("lecturerId", Long.class);
            Long count = tuple.get("topicCount", Long.class);
            if (lecturerId != null && count != null) {
                workloadMap.put(lecturerId, count);
            }
        }

        // 3. Map sang DTO
        List<CommentingLecturerResponseDTO> results = new ArrayList<>();
        Set<Long> seenTeacherIds = new HashSet<>();
        for (SemesterAdvisor sa : activeAdvisors) {
            Teacher teacher = sa.getTeacher();
            if (teacher != null && seenTeacherIds.add(teacher.getId())) {
                Long count = workloadMap.getOrDefault(teacher.getId(), 0L);
                results.add(commentingLecturerMapping.toLecturerDto(teacher, count));
            }
        }

        // Sắp xếp ưu tiên: giảng viên có ít sinh viên nhận xét hơn lên trước
        results.sort(Comparator.comparing(CommentingLecturerResponseDTO::getCurrentCommentingCount)
                .thenComparing(CommentingLecturerResponseDTO::getFullName, Comparator.nullsLast(String::compareTo)));

        return results;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(readOnly = true)
    public List<StudentAssignmentResponseDTO> getUnassignedStudents(String semesterId) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        List<ThesisTopic> unassignedTopics = thesisTopicRepository.findUnassignedTopicsBySemesterId(semester.getId());
        return commentingLecturerMapping.toListStudentDto(unassignedTopics);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(readOnly = true)
    public List<StudentAssignmentResponseDTO> getAllStudents(String semesterId, String status) {
        Semester semester = semesterService.resolveSemesterEntity(semesterId);
        List<ThesisTopic> topics = thesisTopicRepository.findAllWithAllDetailsBySemesterId(semester.getId());

        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if ("UNASSIGNED".equalsIgnoreCase(status)) {
                topics = topics.stream()
                        .filter(t -> t.getCommentingLecturer() == null)
                        .collect(Collectors.toList());
            } else if ("ASSIGNED".equalsIgnoreCase(status)) {
                topics = topics.stream()
                        .filter(t -> t.getCommentingLecturer() != null)
                        .collect(Collectors.toList());
            }
        }

        return commentingLecturerMapping.toListStudentDto(topics);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(rollbackFor = Exception.class)
    public void assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        // Tìm giảng viên nhận xét
        Teacher commentingTeacher = null;
        if (request.getCommentingLecturerId() != null) {
            commentingTeacher = teacherRepository.findById(request.getCommentingLecturerId())
                    .orElse(null);
        }
        if (commentingTeacher == null && request.getCommentingLecturerPublicId() != null) {
            commentingTeacher = teacherRepository.findByPublicId(request.getCommentingLecturerPublicId())
                    .orElse(null);
        }
        if (commentingTeacher == null) {
            throw new AppException(ErrorCode.COMMENTING_LECTURER_NOT_FOUND);
        }

        // Tìm danh sách đề tài cần phân công
        List<ThesisTopic> topics = new ArrayList<>();
        if (request.getStudentOrTopicIds() != null && !request.getStudentOrTopicIds().isEmpty()) {
            topics = thesisTopicRepository.findAllById(request.getStudentOrTopicIds());
            if (topics.isEmpty()) {
                topics = thesisTopicRepository.findAllByStudentIdIn(request.getStudentOrTopicIds());
            }
        } else if (request.getPublicIds() != null && !request.getPublicIds().isEmpty()) {
            topics = thesisTopicRepository.findAllByPublicIdIn(request.getPublicIds());
        }

        if (topics.isEmpty()) {
            throw new AppException(ErrorCode.STUDENT_OR_TOPIC_LIST_EMPTY);
        }

        for (ThesisTopic topic : topics) {
            // Chỉ phân công cho đề tài đang thực hiện (chưa bị loại), không yêu cầu currentStage
            if (topic.getStatus() != TopicStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.TOPIC_NOT_IN_PROGRESS);
            }
            // Ràng buộc logic BR-05: commenting_lecturer_id != supervisor_id
            if (topic.getLecturer() != null && topic.getLecturer().getId().equals(commentingTeacher.getId())) {
                throw new AppException(ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);
            }
            if (topic.getCoLecturer() != null && topic.getCoLecturer().getId().equals(commentingTeacher.getId())) {
                throw new AppException(ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);
            }
        }

        // Cập nhật phân công cho đề tài và đồng bộ sang ThesisOutline nếu đã tồn tại đề cương
        for (ThesisTopic topic : topics) {
            topic.setCommentingLecturer(commentingTeacher);

            Optional<ThesisOutline> outlineOpt = thesisOutlineRepository.findByThesisTopicId(topic.getId());
            if (outlineOpt.isPresent()) {
                ThesisOutline outline = outlineOpt.get();
                outline.setReviewer(commentingTeacher);
                thesisOutlineRepository.save(outline);
            }
        }

        thesisTopicRepository.saveAll(topics);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('HEAD_OF_MAJOR') or hasAuthority('ASSIGN_OUTLINE_REVIEWER')")
    @Transactional(rollbackFor = Exception.class)
    public List<StudentAssignmentResponseDTO> distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request) {
        if (request == null || request.getSemesterId() == null || request.getSemesterId().isBlank()) {
            throw new AppException(ErrorCode.SEMESTER_ID_REQUIRED);
        }

        Semester semester = semesterService.resolveSemesterEntity(request.getSemesterId());

        // 1. Lấy danh sách giảng viên hợp lệ (supervisors đang active trong kỳ)
        List<SemesterAdvisor> activeAdvisors = advisorService.getActiveSemesterAdvisors(semester.getId());
        if (activeAdvisors == null || activeAdvisors.isEmpty()) {
            throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
        }

        List<Teacher> eligibleLecturers = activeAdvisors.stream()
                .map(SemesterAdvisor::getTeacher)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (eligibleLecturers.size() < 2) {
            // Nếu chỉ có 1 giảng viên thì không thể phân công hợp lệ khi giảng viên đó chính là GVHD
            boolean hasSelfConflict = thesisTopicRepository.findUnassignedTopicsBySemesterId(semester.getId()).stream()
                    .anyMatch(t -> t.getLecturer() != null && t.getLecturer().getId().equals(eligibleLecturers.get(0).getId()));
            if (hasSelfConflict) {
                throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
            }
        }

        // 2. Lấy danh sách đề tài chưa có GVNX
        List<ThesisTopic> unassignedTopics = thesisTopicRepository.findUnassignedTopicsBySemesterId(semester.getId());
        if (unassignedTopics.isEmpty()) {
            throw new AppException(ErrorCode.NO_UNASSIGNED_STUDENTS_TO_DISTRIBUTE);
        }

        // 3. Khởi tạo tải công việc hiện tại của từng giảng viên
        List<Tuple> countTuples = thesisTopicRepository.countCommentingStudentsByLecturer(semester.getId());
        Map<Long, Integer> workloadMap = new HashMap<>();
        for (Teacher t : eligibleLecturers) {
            workloadMap.put(t.getId(), 0);
        }
        for (Tuple tuple : countTuples) {
            Long teacherId = tuple.get("lecturerId", Long.class);
            Long count = tuple.get("topicCount", Long.class);
            if (teacherId != null && count != null && workloadMap.containsKey(teacherId)) {
                workloadMap.put(teacherId, count.intValue());
            }
        }

        // 4. Thuật toán phân công chia đều cân bằng tải (Min-Workload Greedy kết hợp Priority theo tần suất GVHD)
        // Tính tần suất xuất hiện của GVHD trong tập chưa phân công
        Map<Long, Long> supervisorFrequency = unassignedTopics.stream()
                .filter(t -> t.getLecturer() != null)
                .collect(Collectors.groupingBy(t -> t.getLecturer().getId(), Collectors.counting()));

        // Sắp xếp các đề tài: đề tài có GVHD đông sinh viên nhất được xử lý trước (độ gò bó cao nhất)
        List<ThesisTopic> sortedTopics = new ArrayList<>(unassignedTopics);
        sortedTopics.sort((t1, t2) -> {
            Long freq1 = t1.getLecturer() != null ? supervisorFrequency.getOrDefault(t1.getLecturer().getId(), 0L) : 0L;
            Long freq2 = t2.getLecturer() != null ? supervisorFrequency.getOrDefault(t2.getLecturer().getId(), 0L) : 0L;
            return Long.compare(freq2, freq1);
        });

        List<StudentAssignmentResponseDTO> previewResults = new ArrayList<>();

        for (ThesisTopic topic : sortedTopics) {
            Long supervisorId = topic.getLecturer() != null ? topic.getLecturer().getId() : null;
            Long coSupervisorId = topic.getCoLecturer() != null ? topic.getCoLecturer().getId() : null;

            // Lọc các ứng viên không bị xung đột với GVHD và co-supervisor
            List<Teacher> validCandidates = eligibleLecturers.stream()
                    .filter(t -> (supervisorId == null || !t.getId().equals(supervisorId)))
                    .filter(t -> (coSupervisorId == null || !t.getId().equals(coSupervisorId)))
                    .collect(Collectors.toList());

            if (validCandidates.isEmpty()) {
                throw new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);
            }

            // Chọn giảng viên có tải công việc hiện tại nhỏ nhất (load balancing)
            Teacher chosenTeacher = validCandidates.stream()
                    .min(Comparator.comparingInt((Teacher t) -> workloadMap.getOrDefault(t.getId(), 0))
                            .thenComparing(Teacher::getId))
                    .orElseThrow(() -> new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE));

            // Cập nhật tải công việc
            workloadMap.put(chosenTeacher.getId(), workloadMap.getOrDefault(chosenTeacher.getId(), 0) + 1);

            // Gán giảng viên nhận xét
            topic.setCommentingLecturer(chosenTeacher);

            previewResults.add(commentingLecturerMapping.toStudentDto(topic));
        }

        // 5. Nếu không phải chế độ preview thì thực hiện commit xuống CSDL
        if (!Boolean.TRUE.equals(request.getPreview())) {
            for (ThesisTopic topic : sortedTopics) {
                Optional<ThesisOutline> outlineOpt = thesisOutlineRepository.findByThesisTopicId(topic.getId());
                if (outlineOpt.isPresent()) {
                    ThesisOutline outline = outlineOpt.get();
                    outline.setReviewer(topic.getCommentingLecturer());
                    thesisOutlineRepository.save(outline);
                }
            }
            thesisTopicRepository.saveAll(sortedTopics);
        }

        return previewResults;
    }
}


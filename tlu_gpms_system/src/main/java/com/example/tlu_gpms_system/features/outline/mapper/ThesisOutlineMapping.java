package com.example.tlu_gpms_system.features.outline.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineHistoryResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.ThesisOutlineResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutline;
import com.example.tlu_gpms_system.features.outline.entity.ThesisOutlineHistory;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import org.mapstruct.Mapper;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ThesisOutlineMapping {

    default ThesisOutlineHistoryResponse toHistoryResponse(ThesisOutlineHistory history) {
        if (history == null) {
            return null;
        }

        Teacher reviewer = history.getReviewer();
        Account reviewerAccount = reviewer != null ? reviewer.getAccount() : null;

        return ThesisOutlineHistoryResponse.builder()
                .publicId(history.getPublicId())
                .outlineHistoryFile(history.getOutlineHistoryFile())
                .submissionNote(history.getSubmissionNote())
                .status(history.getStatus())
                .statusDescription(history.getStatus() != null ? history.getStatus().getDescription() : null)
                .submittedAt(history.getSubmittedAt())
                .reviewerPublicId(reviewer != null ? reviewer.getPublicId() : null)
                .reviewerName(formatFullName(reviewerAccount))
                .reviewFeedback(history.getReviewFeedback())
                .reviewedAt(history.getReviewedAt())
                .build();
    }

    default ThesisOutlineResponse toResponse(
            ThesisOutline outline,
            List<ThesisOutlineHistoryResponse> histories,
            boolean canReview,
            boolean canWriteAdvisorFeedback
    ) {
        if (outline == null) {
            return null;
        }

        ThesisTopic topic = outline.getThesisTopic();
        Student student = topic != null ? topic.getStudent() : null;
        Account studentAccount = student != null ? student.getAccount() : null;
        Teacher lecturer = topic != null ? topic.getLecturer() : null;
        Teacher coLecturer = topic != null ? topic.getCoLecturer() : null;
        Teacher reviewer = outline.getReviewer();

        return ThesisOutlineResponse.builder()
                .publicId(outline.getPublicId())
                .topicPublicId(topic != null ? topic.getPublicId() : null)
                .topicName(topic != null ? topic.getName() : null)
                .currentStage(topic != null ? topic.getCurrentStage() : null)
                .topicStatus(topic != null ? topic.getStatus() : null)
                .disqualificationReason(topic != null ? topic.getDisqualificationReason() : null)
                .studentPublicId(student != null ? student.getPublicId() : null)
                .studentCode(student != null ? student.getStudentCode() : null)
                .studentName(formatFullName(studentAccount))
                .lecturerPublicId(lecturer != null ? lecturer.getPublicId() : null)
                .lecturerName(formatFullName(lecturer != null ? lecturer.getAccount() : null))
                .coLecturerPublicId(coLecturer != null ? coLecturer.getPublicId() : null)
                .coLecturerName(formatFullName(coLecturer != null ? coLecturer.getAccount() : null))
                .reviewerPublicId(reviewer != null ? reviewer.getPublicId() : null)
                .reviewerName(formatFullName(reviewer != null ? reviewer.getAccount() : null))
                .title(outline.getTitle())
                .outlineFile(outline.getOutlineFile())
                .status(outline.getStatus())
                .statusDescription(outline.getStatus() != null ? outline.getStatus().getDescription() : null)
                .reviewFeedback(outline.getReviewFeedback())
                .advisorFeedback(outline.getAdvisorFeedback())
                .submittedAt(outline.getSubmittedAt())
                .reviewedAt(outline.getReviewedAt())
                .canReview(canReview)
                .canWriteAdvisorFeedback(canWriteAdvisorFeedback)
                .histories(histories)
                .build();
    }

    default String formatFullName(Account account) {
        if (account == null) {
            return null;
        }
        String first = account.getFirstName() == null ? "" : account.getFirstName().trim();
        String last = account.getLastName() == null ? "" : account.getLastName().trim();
        String full = (first + " " + last).trim();
        return full.isEmpty() ? null : full;
    }
}


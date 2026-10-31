package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.outline.entity.ThesisStage;
import com.example.tlu_gpms_system.features.outline.entity.TopicStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Xử lý tham số truy vấn danh sách / chi tiết sinh viên: bộ lọc trạng thái, sort theo whitelist, publicId
public final class StudentQueryHelper {

    private StudentQueryHelper() {
    }

    // Bộ lọc "Trạng thái": tên ThesisStage -> lọc theo giai đoạn; DISQUALIFIED / CANCELLED -> lọc theo TopicStatus
    public static StatusFilter parseStatusFilter(String status) {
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

    // Đổi sort FE gửi lên (name, majorName...) sang đường dẫn JPQL theo whitelist; không gửi sort thì dùng thứ tự mặc định.
    public static Pageable toWhitelistedPageable(Pageable pageable, Map<String, List<String>> sortFields,
                                                 Sort defaultSort, Sort.Order tieBreaker) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                toWhitelistedSort(pageable.getSort(), sortFields, defaultSort, tieBreaker));
    }

    public static Sort toWhitelistedSort(Sort sort, Map<String, List<String>> sortFields,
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
    public static UUID parsePublicId(String publicId, ErrorCode notFound) {
        try {
            return UUID.fromString(publicId);
        } catch (IllegalArgumentException e) {
            throw new AppException(notFound);
        }
    }

    public static String blankToNull(String value) {
        return value.isEmpty() ? null : value;
    }

    // Bộ lọc trạng thái đã parse: tối đa 1 trong 2 khác null
    public record StatusFilter(ThesisStage stage, TopicStatus topicStatus) {
    }
}

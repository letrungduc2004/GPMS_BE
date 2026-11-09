package com.example.tlu_gpms_system.features.deadline.repository;

import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý danh mục mốc thời hạn mẫu (DeadlineTemplate).
 */
@Repository
public interface DeadlineTemplateRepository extends JpaRepository<DeadlineTemplate, Long> {

    // Tìm template theo publicId UUID
    Optional<DeadlineTemplate> findByPublicId(UUID publicId);

    // Lấy toàn bộ template sắp xếp theo thứ tự giai đoạn và thứ tự hiển thị
    List<DeadlineTemplate> findAllByOrderByStageAscOrderIndexAsc();
}


package com.example.tlu_gpms_system.features.deadline.mapper;

import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeadlineMappingTest {

    private DeadlineMapping deadlineMapping;
    private DeadlineTemplate globalTemplate;
    private DeadlineTemplate majorTemplate;
    private Major major;
    private Semester semester;

    @BeforeEach
    void setUp() {
        deadlineMapping = Mappers.getMapper(DeadlineMapping.class);

        globalTemplate = DeadlineTemplate.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .name("Đăng kí gvhd")
                .code("DANG_KY_GVHD")
                .stage(DeadlineStage.GIAO_NHAN)
                .scope(DeadlineScope.GLOBAL)
                .orderIndex(1)
                .description("Sinh viên đăng ký nguyện vọng GVHD")
                .build();

        majorTemplate = DeadlineTemplate.builder()
                .id(5L)
                .publicId(UUID.randomUUID())
                .name("Thành lập hội đồng")
                .code("THANH_LAP_HOI_DONG")
                .stage(DeadlineStage.DANH_GIA)
                .scope(DeadlineScope.MAJOR_SPECIFIC)
                .orderIndex(1)
                .description("Trưởng bộ môn ra quyết định thành lập hội đồng")
                .build();

        major = Major.builder()
                .id(10L)
                .publicId(UUID.randomUUID())
                .name("Kỹ thuật phần mềm")
                .code("KTPM")
                .build();

        semester = Semester.builder()
                .id(100L)
                .name("Học kỳ 1 2026-2027")
                .build();
    }

    @Test
    @DisplayName("toResponse: Map chính xác từ SemesterDeadline đã lưu trong DB sang DeadlineResponse")
    void toResponse_fromSemesterDeadline_success() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 1, 8, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 15, 17, 0);

        SemesterDeadline sd = SemesterDeadline.builder()
                .id(200L)
                .publicId(UUID.randomUUID())
                .semester(semester)
                .template(majorTemplate)
                .major(major)
                .startDate(start)
                .endDate(end)
                .status(DeadlineStatus.IN_PROGRESS)
                .build();

        DeadlineResponse res = deadlineMapping.toResponse(sd);

        assertThat(res).isNotNull();
        assertThat(res.getDeadlineId()).isEqualTo(sd.getPublicId());
        assertThat(res.getTemplateId()).isEqualTo(majorTemplate.getPublicId());
        assertThat(res.getName()).isEqualTo(majorTemplate.getName());
        assertThat(res.getCode()).isEqualTo(majorTemplate.getCode());
        assertThat(res.getStage()).isEqualTo(DeadlineStage.DANH_GIA);
        assertThat(res.getScope()).isEqualTo(DeadlineScope.MAJOR_SPECIFIC);
        assertThat(res.getOrderIndex()).isEqualTo(1);
        assertThat(res.getDescription()).isEqualTo(majorTemplate.getDescription());
        assertThat(res.getMajorId()).isEqualTo(major.getPublicId());
        assertThat(res.getMajorName()).isEqualTo(major.getName());
        assertThat(res.getStartDate()).isEqualTo(start);
        assertThat(res.getEndDate()).isEqualTo(end);
        assertThat(res.getStatus()).isEqualTo(DeadlineStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("toResponseFromTemplate: Map từ DeadlineTemplate khi mốc chưa có ngày lưu DB")
    void toResponseFromTemplate_success() {
        DeadlineResponse res = deadlineMapping.toResponseFromTemplate(globalTemplate, null);

        assertThat(res).isNotNull();
        assertThat(res.getDeadlineId()).isEqualTo(globalTemplate.getPublicId());
        assertThat(res.getTemplateId()).isEqualTo(globalTemplate.getPublicId());
        assertThat(res.getName()).isEqualTo("Đăng kí gvhd");
        assertThat(res.getCode()).isEqualTo("DANG_KY_GVHD");
        assertThat(res.getStage()).isEqualTo(DeadlineStage.GIAO_NHAN);
        assertThat(res.getScope()).isEqualTo(DeadlineScope.GLOBAL);
        assertThat(res.getMajorId()).isNull();
        assertThat(res.getMajorName()).isNull();
        assertThat(res.getStartDate()).isNull();
        assertThat(res.getEndDate()).isNull();
        assertThat(res.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @DisplayName("toGroupedResponse: Phân chia chính xác danh sách DeadlineResponse vào 3 Tabs")
    void toGroupedResponse_groupsCorrectly() {
        DeadlineResponse item1 = DeadlineResponse.builder().code("M1").stage(DeadlineStage.GIAO_NHAN).build();
        DeadlineResponse item2 = DeadlineResponse.builder().code("M2").stage(DeadlineStage.THUC_HIEN).build();
        DeadlineResponse item3 = DeadlineResponse.builder().code("M3").stage(DeadlineStage.DANH_GIA).build();

        DeadlineGroupedResponse grouped = deadlineMapping.toGroupedResponse(List.of(item1, item2, item3));

        assertThat(grouped).isNotNull();
        assertThat(grouped.getGiaoNhanDeadlines()).hasSize(1);
        assertThat(grouped.getGiaoNhanDeadlines().get(0).getCode()).isEqualTo("M1");

        assertThat(grouped.getThucHienDeadlines()).hasSize(1);
        assertThat(grouped.getThucHienDeadlines().get(0).getCode()).isEqualTo("M2");

        assertThat(grouped.getDanhGiaDeadlines()).hasSize(1);
        assertThat(grouped.getDanhGiaDeadlines().get(0).getCode()).isEqualTo("M3");
    }
}


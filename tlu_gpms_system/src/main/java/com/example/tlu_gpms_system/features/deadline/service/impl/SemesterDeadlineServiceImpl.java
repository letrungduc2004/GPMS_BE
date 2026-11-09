package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineItemUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.InitSemesterDeadlinesRequest;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineScope;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.deadline.service.SemesterDeadlineService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.MajorService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service Implementation xử lý toàn bộ logic nghiệp vụ của kế hoạch và mốc thời hạn (Deadline) đồ án.
 * Tuân thủ quy chuẩn dự án:
 * - Transactional đặt ở cấp method (readOnly = true cho hàm đọc, rollbackFor = Exception.class cho hàm ghi)
 * - Giao tiếp với các feature khác qua Service Interface (SemesterService, MajorService), không inject Repository chéo
 * - Phân quyền rõ ràng qua @PreAuthorize
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SemesterDeadlineServiceImpl implements SemesterDeadlineService {

    SemesterDeadlineRepository semesterDeadlineRepository;
    DeadlineTemplateRepository deadlineTemplateRepository;
    SemesterService semesterService;
    MajorService majorService;

    /**
     * Lấy danh sách toàn bộ các mốc thời hạn theo học kỳ, gom nhóm theo 3 giai đoạn:
     * - Giai đoạn 1: Giao nhận đồ án (GLOBAL, major = null)
     * - Giai đoạn 2: Thực hiện đồ án (GLOBAL, major = null)
     * - Giai đoạn 3: Đánh giá đồ án (MAJOR_SPECIFIC, lọc theo majorId truyền vào)
     * Tự động khởi tạo toàn bộ mốc từ template nếu học kỳ chưa có dữ liệu mốc thời hạn.
     */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR', 'SUPERVISOR', 'STUDENT') or hasAuthority('VIEW_SCHEDULE')")
    public DeadlineGroupedResponse getDeadlines(String semesterIdStr, String majorIdStr) {
        // 1. Xác thực và lấy thực thể học kỳ qua SemesterService (hỗ trợ cả UUID lẫn Long ID)
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);

        // 2. Xác thực và lấy thực thể chuyên ngành (nếu người dùng có truyền lên)
        Major major = null;
        Long majorDbId = null;
        if (majorIdStr != null && !majorIdStr.isBlank()) {
            try {
                major = majorService.getMajorEntity(majorIdStr);
                if (major != null) {
                    majorDbId = major.getId();
                }
            } catch (Exception ignored) {
            }
        }

        // Đảm bảo danh mục template mẫu luôn sẵn sàng
        ensureTemplatesExist();

        // 3. Lấy toàn bộ danh mục template chuẩn của trường
        List<DeadlineTemplate> templates = deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc();

        // 4. Lấy các mốc thực tế ĐÃ ĐƯỢC THIẾT LẬP NGÀY và lưu trong DB của học kỳ này
        List<SemesterDeadline> savedDeadlines = semesterDeadlineRepository.findAllBySemesterId(semester.getId());

        // Gom map theo templateId:
        // - Mốc GLOBAL: lưu theo templateId
        // - Mốc MAJOR_SPECIFIC: chỉ lấy mốc thuộc chuyên ngành đang chọn (nếu có)
        Map<Long, SemesterDeadline> savedMap = new HashMap<>();
        for (SemesterDeadline sd : savedDeadlines) {
            if (sd.getTemplate().getScope() == DeadlineScope.GLOBAL) {
                savedMap.put(sd.getTemplate().getId(), sd);
            } else if (sd.getTemplate().getScope() == DeadlineScope.MAJOR_SPECIFIC) {
                if (majorDbId == null || (sd.getMajor() != null && sd.getMajor().getId().equals(majorDbId))) {
                    savedMap.put(sd.getTemplate().getId(), sd);
                }
            }
        }

        // 5. Kết hợp: Luôn hiển thị đầy đủ các mốc theo template.
        // - Nếu mốc đã được lưu trong DB: lấy ngày và publicId từ DB.
        // - Nếu mốc chưa được set ngày: hiển thị từ template với ngày = null (chưa lưu vào DB).
        List<DeadlineResponse> dtoList = new ArrayList<>();
        for (DeadlineTemplate t : templates) {
            SemesterDeadline sd = savedMap.get(t.getId());
            if (sd != null) {
                dtoList.add(DeadlineResponse.builder()
                        .deadlineId(sd.getPublicId())
                        .templateId(t.getPublicId())
                        .name(t.getName())
                        .code(t.getCode())
                        .stage(t.getStage())
                        .scope(t.getScope())
                        .orderIndex(t.getOrderIndex())
                        .description(t.getDescription())
                        .majorId(sd.getMajor() != null ? sd.getMajor().getPublicId() : null)
                        .majorName(sd.getMajor() != null ? sd.getMajor().getName() : null)
                        .startDate(sd.getStartDate())
                        .endDate(sd.getEndDate())
                        .status(sd.getStatus())
                        .build());
            } else {
                dtoList.add(DeadlineResponse.builder()
                        .deadlineId(t.getPublicId()) // dùng tạm template publicId làm id nhận diện
                        .templateId(t.getPublicId())
                        .name(t.getName())
                        .code(t.getCode())
                        .stage(t.getStage())
                        .scope(t.getScope())
                        .orderIndex(t.getOrderIndex())
                        .description(t.getDescription())
                        .majorId(t.getScope() == DeadlineScope.MAJOR_SPECIFIC && major != null ? major.getPublicId() : null)
                        .majorName(t.getScope() == DeadlineScope.MAJOR_SPECIFIC && major != null ? major.getName() : null)
                        .startDate(null)
                        .endDate(null)
                        .status(DeadlineStatus.NOT_STARTED)
                        .build());
            }
        }

        // 6. Gom nhóm thành 3 danh sách riêng biệt phục vụ trực tiếp cho 3 Tabs giao diện
        List<DeadlineResponse> giaoNhan = new ArrayList<>();
        List<DeadlineResponse> thucHien = new ArrayList<>();
        List<DeadlineResponse> danhGia = new ArrayList<>();

        for (DeadlineResponse item : dtoList) {
            if (item.getStage() == DeadlineStage.GIAO_NHAN) {
                giaoNhan.add(item);
            } else if (item.getStage() == DeadlineStage.THUC_HIEN) {
                thucHien.add(item);
            } else if (item.getStage() == DeadlineStage.DANH_GIA) {
                danhGia.add(item);
            }
        }

        return DeadlineGroupedResponse.builder()
                .giaoNhanDeadlines(giaoNhan)
                .thucHienDeadlines(thucHien)
                .danhGiaDeadlines(danhGia)
                .build();
    }

    /**
     * Cập nhật hoặc lưu mới thời gian cho các mốc sự kiện của học kỳ.
     * Khi mốc được thiết lập ngày thì mới được ghi vào bảng semester_deadlines.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR') or hasAuthority('UPDATE_SCHEDULE')")
    public void batchUpdateDeadlines(DeadlineBatchUpdateRequest request) {
        // 1. Kiểm tra học kỳ tồn tại
        Semester semester = semesterService.resolveSemesterEntity(request.getSemesterId().toString());

        // 2. Kiểm tra tính hợp lệ của khoảng thời gian: startDate <= endDate
        for (DeadlineItemUpdateRequest item : request.getDeadlines()) {
            if (item.getStartDate() != null && item.getEndDate() != null) {
                if (item.getStartDate().isAfter(item.getEndDate())) {
                    throw new AppException(ErrorCode.DEADLINE_INVALID_DATE_RANGE);
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<SemesterDeadline> toSave = new ArrayList<>();

        for (DeadlineItemUpdateRequest item : request.getDeadlines()) {
            SemesterDeadline deadline = null;

            // 1. Tìm bản ghi hiện có theo deadlineId (nếu đã từng lưu)
            if (item.getDeadlineId() != null) {
                deadline = semesterDeadlineRepository.findByPublicId(item.getDeadlineId()).orElse(null);
            }

            // 2. Nếu chưa từng lưu, tìm theo Template để tạo mới
            if (deadline == null) {
                UUID searchTemplatePublicId = item.getTemplateId() != null ? item.getTemplateId() : item.getDeadlineId();
                if (searchTemplatePublicId == null) {
                    throw new AppException(ErrorCode.DEADLINE_NOT_FOUND);
                }

                DeadlineTemplate template = deadlineTemplateRepository.findByPublicId(searchTemplatePublicId)
                        .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_TEMPLATE_NOT_FOUND));

                Major targetMajor = null;
                if (template.getScope() == DeadlineScope.MAJOR_SPECIFIC && item.getMajorId() != null) {
                    try {
                        targetMajor = majorService.getMajorEntity(item.getMajorId().toString());
                    } catch (Exception ignored) {
                    }
                }

                // Kiểm tra xem đã có bản ghi trong DB chưa (tránh trùng lặp)
                Long majorId = targetMajor != null ? targetMajor.getId() : null;
                if (template.getScope() == DeadlineScope.GLOBAL) {
                    deadline = semesterDeadlineRepository.findBySemesterIdAndTemplateIdAndMajorIsNull(semester.getId(), template.getId()).orElse(null);
                } else if (majorId != null) {
                    deadline = semesterDeadlineRepository.findBySemesterIdAndTemplateIdAndMajorId(semester.getId(), template.getId(), majorId).orElse(null);
                }

                if (deadline == null) {
                    deadline = SemesterDeadline.builder()
                            .semester(semester)
                            .template(template)
                            .major(template.getScope() == DeadlineScope.MAJOR_SPECIFIC ? targetMajor : null)
                            .build();
                }
            }

            // Kiểm tra bảo mật logic: mốc này có đúng thuộc học kỳ đang chỉnh sửa không
            if (deadline.getSemester() != null && !deadline.getSemester().getId().equals(semester.getId())) {
                throw new AppException(ErrorCode.DEADLINE_SEMESTER_MISMATCH);
            }

            deadline.setStartDate(item.getStartDate());
            deadline.setEndDate(item.getEndDate());

            if (item.getStatus() != null) {
                deadline.setStatus(item.getStatus());
            } else {
                if (item.getStartDate() == null || item.getEndDate() == null) {
                    deadline.setStatus(DeadlineStatus.NOT_STARTED);
                } else if (now.isBefore(item.getStartDate())) {
                    deadline.setStatus(DeadlineStatus.NOT_STARTED);
                } else if (now.isAfter(item.getEndDate())) {
                    deadline.setStatus(DeadlineStatus.COMPLETED);
                } else {
                    deadline.setStatus(DeadlineStatus.IN_PROGRESS);
                }
            }

            toSave.add(deadline);
        }

        // Lưu vào cơ sở dữ liệu (chỉ lưu những mốc được set ngày)
        semesterDeadlineRepository.saveAll(toSave);
    }

    /**
     * Khởi tạo bộ mốc thời hạn mặc định cho học kỳ mới (nếu cần gọi thủ công qua admin).
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAnyRole('HEAD_OF_MAJOR', 'ADMIN') or hasAuthority('CREATE_SCHEDULE')")
    public void initSemesterDeadlines(InitSemesterDeadlinesRequest request) {
        ensureTemplatesExist();
    }

    /**
     * Đảm bảo danh mục 9 khuôn mẫu sự kiện chuẩn luôn tồn tại trong DB.
     * Tự động khởi tạo nếu bảng deadline_templates đang trống.
     */
    private void ensureTemplatesExist() {
        if (deadlineTemplateRepository.count() > 0) {
            return;
        }

        List<DeadlineTemplate> defaultTemplates = List.of(
                DeadlineTemplate.builder().name("Đăng kí gvhd").code("DANG_KY_GVHD").stage(DeadlineStage.GIAO_NHAN).scope(DeadlineScope.GLOBAL).orderIndex(1).description("Sinh viên đăng ký nguyện vọng giảng viên hướng dẫn").build(),
                DeadlineTemplate.builder().name("Hạn TBM chốt & gửi danh sách GVHD dự kiến").code("TBM_CHOT_DS_GVHD_DU_KIEN").stage(DeadlineStage.GIAO_NHAN).scope(DeadlineScope.GLOBAL).orderIndex(2).description("Trưởng bộ môn rà soát, chốt và gửi danh sách phân công GVHD dự kiến").build(),
                DeadlineTemplate.builder().name("Hạn sinh viên chỉnh sửa & nộp lại đề cương").code("SV_CHINH_SUA_NOP_LAI_DE_CUONG").stage(DeadlineStage.GIAO_NHAN).scope(DeadlineScope.GLOBAL).orderIndex(3).description("Sinh viên hoàn thiện và nộp lại đề cương chi tiết sau khi góp ý").build(),
                DeadlineTemplate.builder().name("Hạn nộp báo cáo ĐATN & Phiếu theo dõi").code("NOP_BAO_CAO_VA_PHIEU_THEO_DOI").stage(DeadlineStage.THUC_HIEN).scope(DeadlineScope.GLOBAL).orderIndex(1).description("Nộp báo cáo đồ án tốt nghiệp định kỳ và phiếu theo dõi tiến độ").build(),
                DeadlineTemplate.builder().name("Thành lập hội đồng").code("THANH_LAP_HOI_DONG").stage(DeadlineStage.DANH_GIA).scope(DeadlineScope.MAJOR_SPECIFIC).orderIndex(1).description("Trưởng bộ môn ra quyết định và thành lập các hội đồng chấm bảo vệ").build(),
                DeadlineTemplate.builder().name("Phân công gvpb").code("PHAN_CONG_GVPB").stage(DeadlineStage.DANH_GIA).scope(DeadlineScope.MAJOR_SPECIFIC).orderIndex(2).description("Phân công giảng viên phản biện cho từng đồ án tốt nghiệp").build(),
                DeadlineTemplate.builder().name("Hạn GVPB nộp bản mềm nhận xét phản biện").code("GVPB_NOP_BAN_MEM_NHAN_XET").stage(DeadlineStage.DANH_GIA).scope(DeadlineScope.MAJOR_SPECIFIC).orderIndex(3).description("Giảng viên phản biện nộp bản mềm nhận xét và chấm điểm phản biện").build(),
                DeadlineTemplate.builder().name("Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN").code("TO_CHUC_HOI_DONG_BAO_VE").stage(DeadlineStage.DANH_GIA).scope(DeadlineScope.MAJOR_SPECIFIC).orderIndex(4).description("Tổ chức các buổi lễ bảo vệ đồ án tốt nghiệp trước Hội đồng").build(),
                DeadlineTemplate.builder().name("Hạn hoàn thiện hồ sơ sau bảo vệ").code("HOAN_THIEN_HO_SO_SAU_BAO_VE").stage(DeadlineStage.DANH_GIA).scope(DeadlineScope.MAJOR_SPECIFIC).orderIndex(5).description("Sinh viên chỉnh sửa theo góp ý của Hội đồng và nộp hồ sơ lưu chiểu").build()
        );

        deadlineTemplateRepository.saveAll(defaultTemplates);
    }
}


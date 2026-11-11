package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Implementation của DeadlineCheckService.
 * Cung cấp giải pháp tập trung, an toàn và đồng nhất để kiểm tra hạn đồ án tốt nghiệp.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Transactional(readOnly = true)
public class DeadlineCheckServiceImpl implements DeadlineCheckService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("HH'h'mm dd/MM/yyyy");

    SemesterDeadlineRepository semesterDeadlineRepository;
    DeadlineTemplateRepository deadlineTemplateRepository;

    // =========================================================================
    // 1. MỐC: ĐĂNG KÍ GVHD (GLOBAL)
    // =========================================================================
    @Override
    public void checkDangKyGvhd(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.DANG_KY_GVHD, semesterId, null);
    }

    @Override
    public void checkDangKyGvhd(Semester semester) {
        checkDangKyGvhd(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isDangKyGvhdOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.DANG_KY_GVHD, semesterId, null);
    }

    @Override
    public boolean isDangKyGvhdOpen(Semester semester) {
        return isDangKyGvhdOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getDangKyGvhdDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.DANG_KY_GVHD, semesterId, null);
    }

    // =========================================================================
    // 2. MỐC: HẠN TBM CHỐT & GỬI DANH SÁCH GVHD DỰ KIẾN (GLOBAL)
    // =========================================================================
    @Override
    public void checkTbmChotDsGvhd(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN, semesterId, null);
    }

    @Override
    public void checkTbmChotDsGvhd(Semester semester) {
        checkTbmChotDsGvhd(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isTbmChotDsGvhdOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN, semesterId, null);
    }

    @Override
    public boolean isTbmChotDsGvhdOpen(Semester semester) {
        return isTbmChotDsGvhdOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getTbmChotDsGvhdDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN, semesterId, null);
    }

    // =========================================================================
    // MỐC: HẠN CHỐT TÊN ĐỀ TÀI (GLOBAL)
    // =========================================================================
    @Override
    public Optional<SemesterDeadline> getChotTenDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.CHOT_TEN_DE_TAI, semesterId, null);
    }

    // =========================================================================
    // 3. MỐC: HẠN SINH VIÊN CHỈNH SỬA & NỘP LẠI ĐỀ CƯƠNG (GLOBAL)
    // =========================================================================
    @Override
    public void checkSvNopDeCuong(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG, semesterId, null);
    }

    @Override
    public void checkSvNopDeCuong(Semester semester) {
        checkSvNopDeCuong(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isSvNopDeCuongOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG, semesterId, null);
    }

    @Override
    public boolean isSvNopDeCuongOpen(Semester semester) {
        return isSvNopDeCuongOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getSvNopDeCuongDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG, semesterId, null);
    }

    // =========================================================================
    // 4. MỐC: HẠN NỘP BÁO CÁO ĐATN & PHIẾU THEO DÕI (GLOBAL)
    // =========================================================================
    @Override
    public void checkNopBaoCaoVaPhieuTheoDoi(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI, semesterId, null);
    }

    @Override
    public void checkNopBaoCaoVaPhieuTheoDoi(Semester semester) {
        checkNopBaoCaoVaPhieuTheoDoi(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isNopBaoCaoVaPhieuTheoDoiOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI, semesterId, null);
    }

    @Override
    public boolean isNopBaoCaoVaPhieuTheoDoiOpen(Semester semester) {
        return isNopBaoCaoVaPhieuTheoDoiOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getNopBaoCaoVaPhieuTheoDoiDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI, semesterId, null);
    }

    // =========================================================================
    // 5. MỐC: THÀNH LẬP HỘI ĐỒNG (MAJOR_SPECIFIC)
    // =========================================================================
    @Override
    public void checkThanhLapHoiDong(Long semesterId, Long majorId) {
        checkDeadline(DeadlineCodeConstants.THANH_LAP_HOI_DONG, semesterId, majorId);
    }

    @Override
    public void checkThanhLapHoiDong(Semester semester, Major major) {
        checkThanhLapHoiDong(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public boolean isThanhLapHoiDongOpen(Long semesterId, Long majorId) {
        return isDeadlineOpen(DeadlineCodeConstants.THANH_LAP_HOI_DONG, semesterId, majorId);
    }

    @Override
    public boolean isThanhLapHoiDongOpen(Semester semester, Major major) {
        return isThanhLapHoiDongOpen(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public Optional<SemesterDeadline> getThanhLapHoiDongDeadline(Long semesterId, Long majorId) {
        return getDeadline(DeadlineCodeConstants.THANH_LAP_HOI_DONG, semesterId, majorId);
    }

    // =========================================================================
    // 6. MỐC: PHÂN CÔNG GVPB (MAJOR_SPECIFIC)
    // =========================================================================
    @Override
    public void checkPhanCongGvpb(Long semesterId, Long majorId) {
        checkDeadline(DeadlineCodeConstants.PHAN_CONG_GVPB, semesterId, majorId);
    }

    @Override
    public void checkPhanCongGvpb(Semester semester, Major major) {
        checkPhanCongGvpb(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public boolean isPhanCongGvpbOpen(Long semesterId, Long majorId) {
        return isDeadlineOpen(DeadlineCodeConstants.PHAN_CONG_GVPB, semesterId, majorId);
    }

    @Override
    public boolean isPhanCongGvpbOpen(Semester semester, Major major) {
        return isPhanCongGvpbOpen(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public Optional<SemesterDeadline> getPhanCongGvpbDeadline(Long semesterId, Long majorId) {
        return getDeadline(DeadlineCodeConstants.PHAN_CONG_GVPB, semesterId, majorId);
    }

    // =========================================================================
    // 7. MỐC: HẠN GVPB NỘP BẢN MỀM NHẬN XÉT PHẢN BIỆN (MAJOR_SPECIFIC)
    // =========================================================================
    @Override
    public void checkGvpbNopNhanXet(Long semesterId, Long majorId) {
        checkDeadline(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET, semesterId, majorId);
    }

    @Override
    public void checkGvpbNopNhanXet(Semester semester, Major major) {
        checkGvpbNopNhanXet(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public boolean isGvpbNopNhanXetOpen(Long semesterId, Long majorId) {
        return isDeadlineOpen(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET, semesterId, majorId);
    }

    @Override
    public boolean isGvpbNopNhanXetOpen(Semester semester, Major major) {
        return isGvpbNopNhanXetOpen(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public Optional<SemesterDeadline> getGvpbNopNhanXetDeadline(Long semesterId, Long majorId) {
        return getDeadline(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET, semesterId, majorId);
    }

    // =========================================================================
    // 8. MỐC: THỜI GIAN TỔ CHỨC HỘI ĐỒNG CHẤM BẢO VỆ ĐATN (MAJOR_SPECIFIC)
    // =========================================================================
    @Override
    public void checkToChucHoiDongBaoVe(Long semesterId, Long majorId) {
        checkDeadline(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, semesterId, majorId);
    }

    @Override
    public void checkToChucHoiDongBaoVe(Semester semester, Major major) {
        checkToChucHoiDongBaoVe(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public boolean isToChucHoiDongBaoVeOpen(Long semesterId, Long majorId) {
        return isDeadlineOpen(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, semesterId, majorId);
    }

    @Override
    public boolean isToChucHoiDongBaoVeOpen(Semester semester, Major major) {
        return isToChucHoiDongBaoVeOpen(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public Optional<SemesterDeadline> getToChucHoiDongBaoVeDeadline(Long semesterId, Long majorId) {
        return getDeadline(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, semesterId, majorId);
    }

    // =========================================================================
    // 9. MỐC: HẠN HOÀN THIỆN HỒ SƠ SAU BẢO VỆ (MAJOR_SPECIFIC)
    // =========================================================================
    @Override
    public void checkHoanThienHoSoSauBaoVe(Long semesterId, Long majorId) {
        checkDeadline(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE, semesterId, majorId);
    }

    @Override
    public void checkHoanThienHoSoSauBaoVe(Semester semester, Major major) {
        checkHoanThienHoSoSauBaoVe(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public boolean isHoanThienHoSoSauBaoVeOpen(Long semesterId, Long majorId) {
        return isDeadlineOpen(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE, semesterId, majorId);
    }

    @Override
    public boolean isHoanThienHoSoSauBaoVeOpen(Semester semester, Major major) {
        return isHoanThienHoSoSauBaoVeOpen(
                semester != null ? semester.getId() : null,
                major != null ? major.getId() : null
        );
    }

    @Override
    public Optional<SemesterDeadline> getHoanThienHoSoSauBaoVeDeadline(Long semesterId, Long majorId) {
        return getDeadline(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE, semesterId, majorId);
    }

    // =========================================================================
    // CƠ CHẾ KIỂM TRA TẬP TRUNG (GENERIC CORE CHECK)
    // =========================================================================

    @Override
    public void checkDeadline(String templateCode, Long semesterId, Long majorId) {
        if (semesterId == null) {
            throw new AppException(ErrorCode.SEMESTER_NOT_FOUND, "Không tìm thấy thông tin học kỳ để kiểm tra thời hạn");
        }

        // Lấy thông tin khuôn mẫu template để có tên hiển thị thân thiện
        DeadlineTemplate template = deadlineTemplateRepository.findByCode(templateCode)
                .orElse(null);
        String milestoneName = (template != null) ? template.getName() : templateCode;

        // Lấy thời hạn thực tế đã lưu trong học kỳ
        Optional<SemesterDeadline> deadlineOpt = getDeadline(templateCode, semesterId, majorId);

        // Trường hợp 1: Mốc chưa được Trưởng bộ môn thiết lập ngày (chưa lưu vào DB hoặc ngày null)
        if (deadlineOpt.isEmpty() || deadlineOpt.get().getStartDate() == null || deadlineOpt.get().getEndDate() == null) {
            throw new AppException(
                    ErrorCode.DEADLINE_NOT_CONFIGURED,
                    String.format("Thời hạn '%s' chưa được thiết lập cho học kỳ này", milestoneName)
            );
        }

        SemesterDeadline deadline = deadlineOpt.get();
        LocalDateTime now = LocalDateTime.now();

        // Trường hợp 2: Chưa đến thời điểm bắt đầu mở mốc
        if (now.isBefore(deadline.getStartDate())) {
            throw new AppException(
                    ErrorCode.DEADLINE_NOT_OPEN,
                    String.format("Thời hạn '%s' chưa bắt đầu (Thời gian mở: %s)",
                            milestoneName,
                            deadline.getStartDate().format(DATE_FORMATTER))
            );
        }

        // Trường hợp 3: Đã quá hạn kết thúc mốc
        if (now.isAfter(deadline.getEndDate())) {
            throw new AppException(
                    ErrorCode.DEADLINE_EXPIRED,
                    String.format("Thời hạn '%s' đã kết thúc vào %s",
                            milestoneName,
                            deadline.getEndDate().format(DATE_FORMATTER))
            );
        }

        // Nếu nằm trong khoảng [startDate, endDate] -> Hợp lệ, cho phép tiếp tục thao tác
    }

    @Override
    public boolean isDeadlineOpen(String templateCode, Long semesterId, Long majorId) {
        if (semesterId == null) {
            return false;
        }

        Optional<SemesterDeadline> deadlineOpt = getDeadline(templateCode, semesterId, majorId);
        if (deadlineOpt.isEmpty() || deadlineOpt.get().getStartDate() == null || deadlineOpt.get().getEndDate() == null) {
            return false;
        }

        SemesterDeadline deadline = deadlineOpt.get();
        LocalDateTime now = LocalDateTime.now();

        return !now.isBefore(deadline.getStartDate()) && !now.isAfter(deadline.getEndDate());
    }

    @Override
    public Optional<SemesterDeadline> getDeadline(String templateCode, Long semesterId, Long majorId) {
        if (semesterId == null) {
            return Optional.empty();
        }

        if (majorId != null) {
            return semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorId(semesterId, templateCode, majorId);
        }

        return semesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorIsNull(semesterId, templateCode);
    }
}


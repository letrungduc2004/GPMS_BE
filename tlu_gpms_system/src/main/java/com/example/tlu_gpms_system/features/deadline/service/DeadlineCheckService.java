package com.example.tlu_gpms_system.features.deadline.service;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.util.Optional;

/**
 * Service chuyên trách kiểm tra hạn (Deadline Checker) cho toàn bộ hệ thống.
 * Cung cấp method riêng biệt cho từng mốc thời hạn.
 * Bất kỳ chức năng/feature nào cần kiểm tra thời hạn chỉ cần inject interface này và gọi method tương ứng.
 * 
 * Quy ước:
 * - Các hàm check...(): Kiểm tra thời hạn hiện tại. Nếu chưa thiết lập, chưa mở hoặc đã hết hạn -> ném AppException (Fail-fast).
 * - Các hàm is...Open(): Kiểm tra xem thời hạn có đang mở trong thời điểm hiện tại không -> trả về boolean (true/false).
 * - Các hàm get...Deadline(): Lấy thực thể SemesterDeadline tương ứng (nếu đã được thiết lập).
 */
public interface DeadlineCheckService {

    // =========================================================================
    // GIAI ĐOẠN 1: GIAO NHẬN ĐỒ ÁN (GLOBAL)
    // =========================================================================

    /**
     * Mốc 1: Đăng kí gvhd (Sinh viên đăng ký nguyện vọng GVHD)
     */
    void checkDangKyGvhd(Long semesterId);
    void checkDangKyGvhd(Semester semester);
    boolean isDangKyGvhdOpen(Long semesterId);
    boolean isDangKyGvhdOpen(Semester semester);
    Optional<SemesterDeadline> getDangKyGvhdDeadline(Long semesterId);

    /**
     * Mốc 2: Hạn TBM chốt & gửi danh sách GVHD dự kiến
     */
    void checkTbmChotDsGvhd(Long semesterId);
    void checkTbmChotDsGvhd(Semester semester);
    boolean isTbmChotDsGvhdOpen(Long semesterId);
    boolean isTbmChotDsGvhdOpen(Semester semester);
    Optional<SemesterDeadline> getTbmChotDsGvhdDeadline(Long semesterId);

    /**
     * Mốc: Hạn chốt tên đề tài (chốt tên lần đầu ở GĐ 2, tách riêng khỏi mốc đề cương)
     */
    Optional<SemesterDeadline> getChotTenDeadline(Long semesterId);

    /**
     * Mốc 3: Hạn sinh viên chỉnh sửa & nộp lại đề cương (cũng dùng cho yêu cầu đổi tên đề tài)
     */
    void checkSvNopDeCuong(Long semesterId);
    void checkSvNopDeCuong(Semester semester);
    boolean isSvNopDeCuongOpen(Long semesterId);
    boolean isSvNopDeCuongOpen(Semester semester);
    Optional<SemesterDeadline> getSvNopDeCuongDeadline(Long semesterId);

    // =========================================================================
    // GIAI ĐOẠN 2: THỰC HIỆN ĐỒ ÁN (GLOBAL)
    // =========================================================================

    /**
     * Mốc 4: Hạn nộp báo cáo ĐATN & Phiếu theo dõi tiến độ
     */
    void checkNopBaoCaoVaPhieuTheoDoi(Long semesterId);
    void checkNopBaoCaoVaPhieuTheoDoi(Semester semester);
    boolean isNopBaoCaoVaPhieuTheoDoiOpen(Long semesterId);
    boolean isNopBaoCaoVaPhieuTheoDoiOpen(Semester semester);
    Optional<SemesterDeadline> getNopBaoCaoVaPhieuTheoDoiDeadline(Long semesterId);

    // =========================================================================
    // GIAI ĐOẠN 3: ĐÁNH GIÁ ĐỒ ÁN (MAJOR_SPECIFIC - THEO CHUYÊN NGÀNH)
    // =========================================================================

    /**
     * Mốc 5: Thành lập hội đồng chấm bảo vệ
     */
    void checkThanhLapHoiDong(Long semesterId, Long majorId);
    void checkThanhLapHoiDong(Semester semester, Major major);
    boolean isThanhLapHoiDongOpen(Long semesterId, Long majorId);
    boolean isThanhLapHoiDongOpen(Semester semester, Major major);
    Optional<SemesterDeadline> getThanhLapHoiDongDeadline(Long semesterId, Long majorId);

    /**
     * Mốc 6: Phân công giảng viên phản biện (GVPB)
     */
    void checkPhanCongGvpb(Long semesterId, Long majorId);
    void checkPhanCongGvpb(Semester semester, Major major);
    boolean isPhanCongGvpbOpen(Long semesterId, Long majorId);
    boolean isPhanCongGvpbOpen(Semester semester, Major major);
    Optional<SemesterDeadline> getPhanCongGvpbDeadline(Long semesterId, Long majorId);

    /**
     * Mốc 7: Hạn GVPB nộp bản mềm nhận xét phản biện
     */
    void checkGvpbNopNhanXet(Long semesterId, Long majorId);
    void checkGvpbNopNhanXet(Semester semester, Major major);
    boolean isGvpbNopNhanXetOpen(Long semesterId, Long majorId);
    boolean isGvpbNopNhanXetOpen(Semester semester, Major major);
    Optional<SemesterDeadline> getGvpbNopNhanXetDeadline(Long semesterId, Long majorId);

    /**
     * Mốc 8: Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN
     */
    void checkToChucHoiDongBaoVe(Long semesterId, Long majorId);
    void checkToChucHoiDongBaoVe(Semester semester, Major major);
    boolean isToChucHoiDongBaoVeOpen(Long semesterId, Long majorId);
    boolean isToChucHoiDongBaoVeOpen(Semester semester, Major major);
    Optional<SemesterDeadline> getToChucHoiDongBaoVeDeadline(Long semesterId, Long majorId);

    /**
     * Mốc 9: Hạn hoàn thiện hồ sơ sau bảo vệ
     */
    void checkHoanThienHoSoSauBaoVe(Long semesterId, Long majorId);
    void checkHoanThienHoSoSauBaoVe(Semester semester, Major major);
    boolean isHoanThienHoSoSauBaoVeOpen(Long semesterId, Long majorId);
    boolean isHoanThienHoSoSauBaoVeOpen(Semester semester, Major major);
    Optional<SemesterDeadline> getHoanThienHoSoSauBaoVeDeadline(Long semesterId, Long majorId);

    // =========================================================================
    // PHƯƠNG THỨC GENERIC (DÙNG KHI CÓ MÃ CODE ĐỘNG)
    // =========================================================================

    /**
     * Kiểm tra thời hạn bất kỳ theo mã template code (ném ngoại lệ nếu chưa thiết lập hoặc hết hạn).
     */
    void checkDeadline(String templateCode, Long semesterId, Long majorId);

    /**
     * Kiểm tra xem mốc thời hạn bất kỳ có đang mở tại thời điểm này không (trả về true/false).
     */
    boolean isDeadlineOpen(String templateCode, Long semesterId, Long majorId);

    /**
     * Lấy thực thể SemesterDeadline của một mốc thời hạn bất kỳ.
     */
    Optional<SemesterDeadline> getDeadline(String templateCode, Long semesterId, Long majorId);
}


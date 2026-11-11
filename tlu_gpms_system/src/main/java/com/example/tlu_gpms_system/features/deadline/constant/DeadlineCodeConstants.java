package com.example.tlu_gpms_system.features.deadline.constant;

/**
 * Định nghĩa các hằng số mã mốc thời hạn (Deadline code) chuẩn của hệ thống.
 * Tương ứng với 10 mốc trong bảng deadline_templates.
 */
public final class DeadlineCodeConstants {

    private DeadlineCodeConstants() {
    }

    // ==========================================
    // GIAI ĐOẠN 1: GIAO NHẬN ĐỒ ÁN (GLOBAL)
    // ==========================================
    /** Sinh viên đăng ký nguyện vọng giảng viên hướng dẫn */
    public static final String DANG_KY_GVHD = "DANG_KY_GVHD";

    /** Trưởng bộ môn rà soát, chốt và gửi danh sách phân công GVHD dự kiến */
    public static final String TBM_CHOT_DS_GVHD_DU_KIEN = "TBM_CHOT_DS_GVHD_DU_KIEN";

    /** Sinh viên gửi tên đề tài chính thức lần đầu và GVHD xác nhận (tách riêng khỏi mốc đề cương) */
    public static final String CHOT_TEN_DE_TAI = "CHOT_TEN_DE_TAI";

    /** Sinh viên hoàn thiện và nộp lại đề cương chi tiết sau khi góp ý */
    public static final String SV_CHINH_SUA_NOP_LAI_DE_CUONG = "SV_CHINH_SUA_NOP_LAI_DE_CUONG";

    // ==========================================
    // GIAI ĐOẠN 2: THỰC HIỆN ĐỒ ÁN (GLOBAL)
    // ==========================================
    /** Nộp báo cáo đồ án tốt nghiệp định kỳ và phiếu theo dõi tiến độ */
    public static final String NOP_BAO_CAO_VA_PHIEU_THEO_DOI = "NOP_BAO_CAO_VA_PHIEU_THEO_DOI";

    // ==========================================
    // GIAI ĐOẠN 3: ĐÁNH GIÁ ĐỒ ÁN (MAJOR_SPECIFIC)
    // ==========================================
    /** Trưởng bộ môn ra quyết định và thành lập các hội đồng chấm bảo vệ */
    public static final String THANH_LAP_HOI_DONG = "THANH_LAP_HOI_DONG";

    /** Phân công giảng viên phản biện cho từng đồ án tốt nghiệp */
    public static final String PHAN_CONG_GVPB = "PHAN_CONG_GVPB";

    /** Giảng viên phản biện nộp bản mềm nhận xét và chấm điểm phản biện */
    public static final String GVPB_NOP_BAN_MEM_NHAN_XET = "GVPB_NOP_BAN_MEM_NHAN_XET";

    /** Tổ chức các buổi lễ bảo vệ đồ án tốt nghiệp trước Hội đồng */
    public static final String TO_CHUC_HOI_DONG_BAO_VE = "TO_CHUC_HOI_DONG_BAO_VE";

    /** Sinh viên chỉnh sửa theo góp ý của Hội đồng và nộp hồ sơ lưu chiểu */
    public static final String HOAN_THIEN_HO_SO_SAU_BAO_VE = "HOAN_THIEN_HO_SO_SAU_BAO_VE";
}


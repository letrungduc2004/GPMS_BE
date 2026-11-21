-- ==================================================================================
-- HỆ THỐNG QUẢN LÝ ĐỒ ÁN TỐT NGHIỆP - ĐẠI HỌC THỦY LỢI (TLU GPMS)
-- Script khởi tạo bảng và seed data cho tính năng "Quản lý Kế hoạch & Mốc thời hạn (Deadline)"
-- Dành cho vai trò: Trưởng bộ môn (Head of Major / TBM)
-- ==================================================================================

SET NAMES utf8mb4;

INSERT INTO deadline_templates (public_id, name, code, stage, order_index, description, created_at, updated_at) VALUES
-- [Giai đoạn 1: Giao nhận đồ án] (chung cả khoa)
(UUID_TO_BIN(UUID()), 'Đăng kí giáo viên hướng dẫn', 'DANG_KY_GVHD', 'GIAO_NHAN', 1, 'Sinh viên đăng ký nguyện vọng giảng viên hướng dẫn', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hạn TBM chốt & gửi danh sách GVHD dự kiến', 'TBM_CHOT_DS_GVHD_DU_KIEN', 'GIAO_NHAN', 2, 'Trưởng bộ môn rà soát, chốt và gửi danh sách phân công GVHD dự kiến', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hạn sinh viên chỉnh sửa & nộp lại đề cương', 'SV_CHINH_SUA_NOP_LAI_DE_CUONG', 'GIAO_NHAN', 3, 'Sinh viên hoàn thiện và nộp lại đề cương chi tiết sau khi góp ý', NOW(), NOW()),

-- [Giai đoạn 2: Thực hiện đồ án] (chung cả khoa)
(UUID_TO_BIN(UUID()), 'Hạn nộp báo cáo ĐATN & Phiếu theo dõi', 'NOP_BAO_CAO_VA_PHIEU_THEO_DOI', 'THUC_HIEN', 1, 'Nộp báo cáo đồ án tốt nghiệp định kỳ và phiếu theo dõi tiến độ', NOW(), NOW()),

-- [Giai đoạn 3: Đánh giá đồ án] (chung cả khoa)
(UUID_TO_BIN(UUID()), 'Thành lập hội đồng', 'THANH_LAP_HOI_DONG', 'DANH_GIA', 1, 'Trưởng bộ môn ra quyết định và thành lập các hội đồng chấm bảo vệ', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Phân công gvpb', 'PHAN_CONG_GVPB', 'DANH_GIA', 2, 'Phân công giảng viên phản biện cho từng đồ án tốt nghiệp', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hạn nộp phiếu chấm phản biện', 'GVPB_NOP_BAN_MEM_NHAN_XET', 'DANH_GIA', 3, 'Giảng viên phản biện nộp phiếu nhận xét và chấm điểm phản biện', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN', 'TO_CHUC_HOI_DONG_BAO_VE', 'DANH_GIA', 4, 'Tổ chức các buổi lễ bảo vệ đồ án tốt nghiệp trước Hội đồng', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hoàn thiện báo cáo cần nộp lại', 'HOAN_THIEN_HO_SO_SAU_BAO_VE', 'DANH_GIA', 5, 'Sinh viên chỉnh sửa báo cáo theo góp ý của Hội đồng và nộp lại', NOW(), NOW());
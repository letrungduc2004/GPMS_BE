-- ==================================================================================
-- RESET danh mục mốc thời hạn (deadline_templates) theo danh sách mới
-- CẢNH BÁO: xóa luôn toàn bộ mốc đã cấu hình ngày của mọi học kỳ (semester_deadlines),
-- sau khi chạy TBM phải cấu hình lại ngày cho các mốc.
-- Chạy SAU DB_UPDATE/deadline_all_global.sql (bảng không còn cột scope / major_id).
-- Mã code giữ nguyên vì code backend kiểm tra hạn theo code.
-- ==================================================================================

SET NAMES utf8mb4;
-- Tắt safe update mode của MySQL Workbench trong phiên này (DELETE không có WHERE theo khóa)
SET SQL_SAFE_UPDATES = 0;

START TRANSACTION;

-- 1. Xóa dữ liệu cũ (bảng con trước vì semester_deadlines.template_id tham chiếu deadline_templates)
DELETE FROM semester_deadlines;
DELETE FROM deadline_templates;

-- 2. Insert danh mục mốc mới (mọi mốc chung cả khoa)
INSERT INTO deadline_templates (public_id, name, code, stage, order_index, description, created_at, updated_at) VALUES
-- [Giai đoạn 1: Giao nhận đồ án]
(UUID_TO_BIN(UUID()), 'Đăng kí giáo viên hướng dẫn', 'DANG_KY_GVHD', 'GIAO_NHAN', 1, 'Sinh viên đăng ký nguyện vọng giảng viên hướng dẫn', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hạn TBM chốt & gửi danh sách GVHD dự kiến', 'TBM_CHOT_DS_GVHD_DU_KIEN', 'GIAO_NHAN', 2, 'Trưởng bộ môn rà soát, chốt và gửi danh sách phân công GVHD dự kiến', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hạn sinh viên chỉnh sửa & nộp lại đề cương', 'SV_CHINH_SUA_NOP_LAI_DE_CUONG', 'GIAO_NHAN', 3, 'Sinh viên hoàn thiện và nộp lại đề cương chi tiết sau khi góp ý', NOW(), NOW()),
-- [Giai đoạn 2: Thực hiện đồ án]
(UUID_TO_BIN(UUID()), 'Hạn nộp báo cáo ĐATN & Phiếu theo dõi', 'NOP_BAO_CAO_VA_PHIEU_THEO_DOI', 'THUC_HIEN', 1, 'Nộp báo cáo đồ án tốt nghiệp định kỳ và phiếu theo dõi tiến độ', NOW(), NOW()),
-- [Giai đoạn 3: Đánh giá đồ án]
(UUID_TO_BIN(UUID()), 'Thành lập hội đồng', 'THANH_LAP_HOI_DONG', 'DANH_GIA', 1, 'Trưởng bộ môn ra quyết định và thành lập các hội đồng chấm bảo vệ', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Phân công gvpb', 'PHAN_CONG_GVPB', 'DANH_GIA', 2, 'Phân công giảng viên phản biện cho từng đồ án tốt nghiệp', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hạn nộp phiếu chấm phản biện', 'GVPB_NOP_BAN_MEM_NHAN_XET', 'DANH_GIA', 3, 'Giảng viên phản biện nộp phiếu nhận xét và chấm điểm phản biện', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN', 'TO_CHUC_HOI_DONG_BAO_VE', 'DANH_GIA', 4, 'Tổ chức các buổi lễ bảo vệ đồ án tốt nghiệp trước Hội đồng', NOW(), NOW()),
(UUID_TO_BIN(UUID()), 'Hoàn thiện báo cáo cần nộp lại', 'HOAN_THIEN_HO_SO_SAU_BAO_VE', 'DANH_GIA', 5, 'Sinh viên chỉnh sửa báo cáo theo góp ý của Hội đồng và nộp lại', NOW(), NOW());

COMMIT;

SET SQL_SAFE_UPDATES = 1;

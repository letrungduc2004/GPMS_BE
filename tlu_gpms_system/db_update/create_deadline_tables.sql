-- ==================================================================================
-- HỆ THỐNG QUẢN LÝ ĐỒ ÁN TỐT NGHIỆP - ĐẠI HỌC THỦY LỢI (TLU GPMS)
-- Script khởi tạo bảng và seed data cho tính năng "Quản lý Kế hoạch & Mốc thời hạn (Deadline)"
-- Dành cho vai trò: Trưởng bộ môn (Head of Major / TBM)
-- ==================================================================================

SET NAMES utf8mb4;

-- 1. TẠO BẢNG DANH MỤC MỐC SỰ KIỆN MẪU (deadline_templates)
CREATE TABLE IF NOT EXISTS deadline_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính tự tăng',
    public_id BINARY(16) NOT NULL UNIQUE COMMENT 'UUID v7 đối ngoại',
    name VARCHAR(255) NOT NULL COMMENT 'Tên mốc sự kiện (Deadline)',
    code VARCHAR(100) NOT NULL UNIQUE COMMENT 'Mã mốc sự kiện duy nhất',
    stage ENUM('GIAO_NHAN', 'THUC_HIEN', 'DANH_GIA') NOT NULL COMMENT 'Giai đoạn',
    scope ENUM('GLOBAL', 'MAJOR_SPECIFIC') NOT NULL DEFAULT 'GLOBAL' COMMENT 'Phạm vi áp dụng',
    order_index INT NOT NULL DEFAULT 0 COMMENT 'Thứ tự hiển thị',
    description TEXT NULL COMMENT 'Mô tả chi tiết',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Khuôn mẫu mốc thời hạn (Deadline) chuẩn của hệ thống';

-- 2. TẠO BẢNG LƯU TRỮ MỐC THỜI HẠN THỰC TẾ THEO HỌC KỲ (semester_deadlines)
CREATE TABLE IF NOT EXISTS semester_deadlines (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính tự tăng',
    public_id BINARY(16) NOT NULL UNIQUE COMMENT 'UUID v7',
    semester_id BIGINT NOT NULL COMMENT 'Khóa ngoại tới bảng semester',
    template_id BIGINT NOT NULL COMMENT 'Khóa ngoại tới bảng deadline_templates',
    major_id BIGINT NULL COMMENT 'Khóa ngoại tới bảng major (NULL nếu là GLOBAL, có giá trị nếu là MAJOR_SPECIFIC)',
    
    start_date DATETIME NULL COMMENT 'Thời gian mở mốc (NULL nếu chưa thiết lập)',
    end_date DATETIME NULL COMMENT 'Hạn chót kết thúc (NULL nếu chưa thiết lập)',
    
    status ENUM('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'EXTENDED') NOT NULL DEFAULT 'NOT_STARTED' COMMENT 'Trạng thái',
    
    -- Cột sinh tự động giúp giải quyết triệt để vấn đề UNIQUE index trên trường có NULL trong MySQL
    major_scope_key BIGINT GENERATED ALWAYS AS (COALESCE(major_id, 0)) STORED COMMENT '0 nếu major_id là NULL, ngược lại lấy major_id',
    
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_deadline_semester FOREIGN KEY (semester_id) REFERENCES semester(id) ON DELETE CASCADE,
    CONSTRAINT fk_deadline_template FOREIGN KEY (template_id) REFERENCES deadline_templates(id) ON DELETE RESTRICT,
    CONSTRAINT fk_deadline_major FOREIGN KEY (major_id) REFERENCES major(id) ON DELETE CASCADE,

    -- Ràng buộc duy nhất: Một học kỳ chỉ có duy nhất 1 mốc cho 1 template (toàn trường hoặc theo từng ngành)
    CONSTRAINT uq_semester_deadline_scope UNIQUE (semester_id, template_id, major_scope_key),
    CONSTRAINT chk_deadline_date CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Thời hạn deadline thực tế theo từng học kỳ';

CREATE INDEX idx_semester_deadlines_filter ON semester_deadlines (semester_id, major_id, status);

-- 3. SEED DATA MẪU CHO 9 MỐC THỜI HẠN (DEADLINE) CHUẨN CỦA TRƯỜNG
DELETE FROM semester_deadlines;
DELETE FROM deadline_templates;

INSERT INTO deadline_templates (public_id, name, code, stage, scope, order_index, description) VALUES
-- Giai đoạn 1: Giao nhận đồ án (GLOBAL - Chung toàn trường)
(UUID_TO_BIN(UUID()), 'Đăng kí gvhd', 'DANG_KY_GVHD', 'GIAO_NHAN', 'GLOBAL', 1, 'Sinh viên đăng ký nguyện vọng giảng viên hướng dẫn'),
(UUID_TO_BIN(UUID()), 'Hạn TBM chốt & gửi danh sách GVHD dự kiến', 'TBM_CHOT_DS_GVHD_DU_KIEN', 'GIAO_NHAN', 'GLOBAL', 2, 'Trưởng bộ môn rà soát, chốt và gửi danh sách phân công GVHD dự kiến'),
(UUID_TO_BIN(UUID()), 'Hạn sinh viên chỉnh sửa & nộp lại đề cương', 'SV_CHINH_SUA_NOP_LAI_DE_CUONG', 'GIAO_NHAN', 'GLOBAL', 3, 'Sinh viên hoàn thiện và nộp lại đề cương chi tiết sau khi góp ý'),

-- Giai đoạn 2: Thực hiện đồ án (GLOBAL - Chung toàn trường)
(UUID_TO_BIN(UUID()), 'Hạn nộp báo cáo ĐATN & Phiếu theo dõi', 'NOP_BAO_CAO_VA_PHIEU_THEO_DOI', 'THUC_HIEN', 'GLOBAL', 1, 'Nộp báo cáo đồ án tốt nghiệp định kỳ và phiếu theo dõi tiến độ'),

-- Giai đoạn 3: Đánh giá đồ án (MAJOR_SPECIFIC - Theo từng chuyên ngành đào tạo)
(UUID_TO_BIN(UUID()), 'Thành lập hội đồng', 'THANH_LAP_HOI_DONG', 'DANH_GIA', 'MAJOR_SPECIFIC', 1, 'Trưởng bộ môn ra quyết định và thành lập các hội đồng chấm bảo vệ'),
(UUID_TO_BIN(UUID()), 'Phân công gvpb', 'PHAN_CONG_GVPB', 'DANH_GIA', 'MAJOR_SPECIFIC', 2, 'Phân công giảng viên phản biện cho từng đồ án tốt nghiệp'),
(UUID_TO_BIN(UUID()), 'Hạn GVPB nộp bản mềm nhận xét phản biện', 'GVPB_NOP_BAN_MEM_NHAN_XET', 'DANH_GIA', 'MAJOR_SPECIFIC', 3, 'Giảng viên phản biện nộp bản mềm nhận xét và chấm điểm phản biện'),
(UUID_TO_BIN(UUID()), 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN', 'TO_CHUC_HOI_DONG_BAO_VE', 'DANH_GIA', 'MAJOR_SPECIFIC', 4, 'Tổ chức các buổi lễ bảo vệ đồ án tốt nghiệp trước Hội đồng'),
(UUID_TO_BIN(UUID()), 'Hạn hoàn thiện hồ sơ sau bảo vệ', 'HOAN_THIEN_HO_SO_SAU_BAO_VE', 'DANH_GIA', 'MAJOR_SPECIFIC', 5, 'Sinh viên chỉnh sửa theo góp ý của Hội đồng và nộp hồ sơ lưu chiểu');

-- 4. TỰ ĐỘNG KHỞI TẠO MỐC THỜI HẠN CHO HỌC KỲ HIỆN TẠI (CHƯA THIẾT LẬP NGÀY -> NULL)
-- Script này tự động lấy học kỳ mới nhất và ngành để gắn mốc với start_date = NULL, end_date = NULL
INSERT INTO semester_deadlines (public_id, semester_id, template_id, major_id, start_date, end_date, status)
SELECT 
    UUID_TO_BIN(UUID()),
    s.id AS semester_id,
    t.id AS template_id,
    CASE WHEN t.scope = 'MAJOR_SPECIFIC' THEN m.id ELSE NULL END AS major_id,
    NULL AS start_date,
    NULL AS end_date,
    'NOT_STARTED' AS status
FROM deadline_templates t
CROSS JOIN (
    SELECT id 
    FROM semester 
    ORDER BY start_date DESC 
    LIMIT 1
) s
LEFT JOIN major m ON t.scope = 'MAJOR_SPECIFIC';

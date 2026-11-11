-- ==================================================================================
-- HỆ THỐNG QUẢN LÝ ĐỒ ÁN TỐT NGHIỆP - ĐẠI HỌC THỦY LỢI (TLU GPMS)
-- Script cập nhật CSDL: Bổ sung cột commenting_lecturer_id vào bảng thesis_topic
-- Tính năng: Phân công Giảng viên Nhận xét (commenting_lecturer / reviewer)
-- ==================================================================================

SET NAMES utf8mb4;

-- 1. Bổ sung cột commenting_lecturer_id nếu chưa tồn tại
ALTER TABLE thesis_topic 
ADD COLUMN commenting_lecturer_id BIGINT NULL COMMENT 'Giảng viên nhận xét (commenting_lecturer / reviewer) do TBM phân công';

-- 2. Thêm khóa ngoại trỏ tới bảng teacher(id)
ALTER TABLE thesis_topic 
ADD CONSTRAINT fk_topic_commenting_lecturer 
FOREIGN KEY (commenting_lecturer_id) REFERENCES teacher(id) ON DELETE SET NULL;

-- 3. Tạo Index tối ưu hóa truy vấn tìm kiếm và lọc theo giảng viên nhận xét
CREATE INDEX idx_topic_commenting_lecturer ON thesis_topic (commenting_lecturer_id);

-- 4. Đồng bộ dữ liệu lịch sử nếu đã có dữ liệu reviewer trong thesis_outline
UPDATE thesis_topic t
INNER JOIN thesis_outline o ON t.id = o.thesis_topic_id
SET t.commenting_lecturer_id = o.reviewer_id
WHERE o.reviewer_id IS NOT NULL AND t.commenting_lecturer_id IS NULL;


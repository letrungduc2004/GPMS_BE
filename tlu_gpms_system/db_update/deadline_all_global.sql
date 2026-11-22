-- ==================================================================================
-- MIGRATION: Mọi mốc thời hạn (deadline) áp dụng CHUNG CẢ KHOA, không thiết lập riêng theo ngành
-- Chạy 1 lần trên DB đang có dữ liệu cũ (trước đây giai đoạn "Đánh giá đồ án" lưu riêng theo major_id).
-- Nên backup 2 bảng semester_deadlines, deadline_templates trước khi chạy.
-- ==================================================================================

SET NAMES utf8mb4;
-- Tắt safe update mode của MySQL Workbench trong phiên này (UPDATE/DELETE lọc theo major_id, không theo khóa)
SET SQL_SAFE_UPDATES = 0;

-- 1. Với (học kỳ, mốc) chưa có bản ghi chung (major_id IS NULL):
--    lấy bản ghi theo ngành có id nhỏ nhất làm bản ghi chung
UPDATE semester_deadlines sd
JOIN (
    SELECT MIN(x.id) AS keep_id
    FROM semester_deadlines x
    WHERE x.major_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM semester_deadlines g
          WHERE g.semester_id = x.semester_id
            AND g.template_id = x.template_id
            AND g.major_id IS NULL
      )
    GROUP BY x.semester_id, x.template_id
) k ON k.keep_id = sd.id
SET sd.major_id = NULL;

-- 2. Xóa các bản ghi theo ngành còn lại (đã có bản ghi chung)
DELETE FROM semester_deadlines WHERE major_id IS NOT NULL;

-- 3. Bỏ index cũ có cột major_id, khóa ngoại và cột major_id
-- 3a. Tạo index mới (semester_id, status) trước: khóa ngoại semester_id cần một index bắt đầu bằng semester_id,
--     nếu không MySQL báo lỗi 1553 khi xóa index cũ
SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'semester_deadlines'
               AND index_name = 'idx_semester_deadlines_semester_status');
SET @sql := IF(@idx = 0, 'ALTER TABLE semester_deadlines ADD INDEX idx_semester_deadlines_semester_status (semester_id, status)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3b. Xóa khóa ngoại major_id
SET @fk := (SELECT constraint_name FROM information_schema.key_column_usage
            WHERE table_schema = DATABASE() AND table_name = 'semester_deadlines'
              AND column_name = 'major_id' AND referenced_table_name IS NOT NULL
            LIMIT 1);
SET @sql := IF(@fk IS NOT NULL, CONCAT('ALTER TABLE semester_deadlines DROP FOREIGN KEY ', @fk), 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3c. Xóa index cũ (semester_id, major_id, status)
SET @idx := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'semester_deadlines'
               AND index_name = 'idx_semester_deadlines_filter');
SET @sql := IF(@idx > 0, 'ALTER TABLE semester_deadlines DROP INDEX idx_semester_deadlines_filter', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col := (SELECT COUNT(*) FROM information_schema.columns
             WHERE table_schema = DATABASE() AND table_name = 'semester_deadlines' AND column_name = 'major_id');
SET @sql := IF(@col > 0, 'ALTER TABLE semester_deadlines DROP COLUMN major_id', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4. Bỏ cột scope (GLOBAL / MAJOR_SPECIFIC) của deadline_templates
SET @col := (SELECT COUNT(*) FROM information_schema.columns
             WHERE table_schema = DATABASE() AND table_name = 'deadline_templates' AND column_name = 'scope');
SET @sql := IF(@col > 0, 'ALTER TABLE deadline_templates DROP COLUMN scope', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET SQL_SAFE_UPDATES = 1;

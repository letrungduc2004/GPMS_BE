-- Cấu hình rubric: thêm cột version (optimistic lock) cho bảng evaluation_template.
-- ddl-auto=update tự thêm cột khi khởi động ứng dụng. Chạy câu lệnh dưới đây SAU khi ứng dụng đã khởi động
-- để chắc chắn các dòng cũ không bị version NULL (Hibernate không cập nhật được bản ghi có version NULL).
UPDATE evaluation_template SET version = 0 WHERE version IS NULL;

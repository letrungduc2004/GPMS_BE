-- Bỏ cột student.status (Student.status đã xóa khỏi entity).
-- ddl-auto=update không tự xóa cột, cột NOT NULL còn lại sẽ làm INSERT sinh viên mới bị lỗi.
-- Chạy 1 lần trên mỗi DB (local của từng thành viên, server).
ALTER TABLE student DROP COLUMN status;

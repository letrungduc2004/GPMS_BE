-- Bỏ cột thesis_topic.created_at / updated_at (ThesisTopic.createdAt/updatedAt đã xóa khỏi entity).
-- ddl-auto=update không tự xóa cột, cột created_at NOT NULL còn lại sẽ làm INSERT đề tài khi import sinh viên bị lỗi.
-- Chạy 1 lần trên mỗi DB (local của từng thành viên, server).
ALTER TABLE thesis_topic DROP COLUMN created_at, DROP COLUMN updated_at;

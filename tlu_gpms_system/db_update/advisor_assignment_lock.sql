-- Khóa (chốt) danh sách phân công GVHD theo TỪNG NGÀNH thay cho cờ semester.is_advisor_assignment_locked dùng chung cả học kỳ.
-- ddl-auto=update tự tạo bảng advisor_assignment_lock khi khởi động ứng dụng.
-- Chạy câu lệnh dưới đây MỘT LẦN, SAU khi ứng dụng đã khởi động, để giữ trạng thái khóa của các học kỳ đã chốt trước đây:
-- mỗi học kỳ đang khóa -> tạo khóa cho mọi ngành có sinh viên làm đồ án trong học kỳ đó.
-- Không chạy thì các học kỳ đã chốt trước đây sẽ được coi là CHƯA chốt (TBM sửa lại được phân công).
INSERT INTO advisor_assignment_lock (public_id, semester_id, major_id, locked_at, locked_by, created_at)
SELECT UUID_TO_BIN(UUID()), x.semester_id, x.major_id, x.locked_at, x.locked_by, NOW()
FROM (
    SELECT DISTINCT s.id AS semester_id,
                    st.major_id AS major_id,
                    COALESCE(s.advisor_assignment_locked_at, NOW()) AS locked_at,
                    s.advisor_assignment_locked_by AS locked_by
    FROM semester s
    JOIN thesis_topic t ON t.semester_id = s.id
    JOIN student st ON st.id = t.student_id
    WHERE s.is_advisor_assignment_locked = TRUE
      AND st.major_id IS NOT NULL
) x
WHERE NOT EXISTS (
    SELECT 1 FROM advisor_assignment_lock l
    WHERE l.semester_id = x.semester_id AND l.major_id = x.major_id
);

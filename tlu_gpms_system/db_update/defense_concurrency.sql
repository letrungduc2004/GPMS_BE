-- =====================================================================
-- Hội đồng bảo vệ: sửa lỗi thao tác đồng thời (khóa dòng + chống trùng số thứ tự ca).
-- Mục 1 và 3 chỉ ĐỌC. Mục 2 thay đổi cấu trúc bảng: sao lưu DB trước khi chạy.
-- Yêu cầu: các thao tác ghi chạy ở isolation READ COMMITTED, nên nếu bật binlog thì
-- binlog_format phải là ROW hoặc MIXED (mặc định MySQL 8 là ROW). Kiểm tra: SELECT @@log_bin, @@binlog_format;
-- =====================================================================

-- 1a. Ca bảo vệ đang trùng số thứ tự trong cùng Hội đồng. Có dòng nào thì phải xếp lại ca trước khi chạy mục 2.
SELECT council_id, slot_order, COUNT(*) AS so_sinh_vien, GROUP_CONCAT(id) AS defense_assignment_ids
FROM defense_assignment
WHERE slot_order IS NOT NULL
GROUP BY council_id, slot_order
HAVING COUNT(*) > 1;

-- 1b. Ràng buộc đã tồn tại chưa (ddl-auto=update có thể đã tự tạo). Có kết quả thì bỏ qua mục 2.
SELECT constraint_name
FROM information_schema.table_constraints
WHERE table_schema = DATABASE()
  AND table_name = 'defense_assignment'
  AND constraint_name = 'uk_defense_assignment_council_slot';

-- 2. Thêm ràng buộc (slot_order NULL = chưa xếp ca, được trùng nhau)
ALTER TABLE defense_assignment
    ADD CONSTRAINT uk_defense_assignment_council_slot UNIQUE (council_id, slot_order);

-- 3. Dò dữ liệu có thể đã bị lỗi từ trước. KHÔNG tự sửa: đối chiếu từng dòng rồi mới xử lý.

-- 3a. Đủ 2 GVPB đồng ý + 2 phiếu đã nộp + điểm trung bình đạt, nhưng sinh viên vẫn chờ xét.
--     Cách gỡ: còn trong khung chấm thì 1 GVPB lưu lại quyết định.
SELECT da.id AS defense_assignment_id, da.council_id, ROUND(AVG(es.total_score), 1) AS diem_phan_bien
FROM defense_assignment da
JOIN examiner_assignment ea ON ea.defense_assignment_id = da.id
JOIN defense_council_member m ON m.id = ea.council_member_id
JOIN evaluation_sheet es ON es.thesis_topic_id = da.thesis_topic_id
     AND es.evaluator_id = m.teacher_id AND es.type = 'EXAMINER' AND es.status = 'SUBMITTED'
WHERE da.defense_status = 'ASSIGNED_TO_COUNCIL' AND ea.review_decision = 'APPROVED'
GROUP BY da.id, da.council_id
HAVING COUNT(*) = 2 AND ROUND(AVG(es.total_score), 1) >= 5.5;

-- 3b. Hội đồng mà mọi sinh viên đã COMPLETED / FAILED_REVIEW, có ít nhất 1 COMPLETED, nhưng vẫn PUBLISHED.
SELECT c.id, c.code
FROM defense_council c
JOIN defense_assignment da ON da.council_id = c.id
WHERE c.status = 'PUBLISHED'
GROUP BY c.id, c.code
HAVING SUM(da.defense_status NOT IN ('COMPLETED', 'FAILED_REVIEW')) = 0
   AND SUM(da.defense_status = 'COMPLETED') > 0;

-- 3c. Hội đồng có cơ cấu thành viên sai (hơn 5 người, hơn 1 Chủ tịch / Thư ký, hơn 3 Ủy viên).
SELECT council_id,
       COUNT(*) AS tong,
       SUM(role = 'CHAIRPERSON') AS chu_tich,
       SUM(role = 'SECRETARY') AS thu_ky,
       SUM(role = 'COUNCIL_MEMBER') AS uy_vien
FROM defense_council_member
GROUP BY council_id
HAVING tong > 5 OR chu_tich > 1 OR thu_ky > 1 OR uy_vien > 3;

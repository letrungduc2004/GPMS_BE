-- =====================================================================
-- FAKE DATA test chấm điểm GVHD (C1–C5) và sinh viên xem điểm (S1)
-- DB: tlu_gpms_system_testing — học kỳ "Học kỳ 1 năm học 2026-2027" (id 1, ONGOING), ngành KTPM (id 1)
-- KHÔNG insert rubric / tiêu chí / trọng số (evaluation_template, evaluation_criteria_group,
-- evaluation_criteria, semester.advisor_template_id, cấu hình trọng số) — cấu hình thủ công.
-- KHÔNG insert evaluation_sheet / evaluation_detail / thesis_score — tạo qua API khi chấm.
--
-- Đăng nhập: POST /login-postman, body là email dạng raw text
--   GVHD : letrungduc18022004@gmail.com       (role SUPERVISOR)
--   SV1  : letrungduc0305@gmail.com      IN_PROGRESS / STAGE_4_REPORT_APPROVED -> chấm được
--   SV2  : letrungduc19022004@gmail.com     IN_PROGRESS / STAGE_5_REVIEW_PASSED   -> chấm được
--   SV3  : tlugpmssystem@gmail.com        IN_PROGRESS / STAGE_3_OUTLINE_APPROVED -> TOPIC_NOT_READY
--   SV4  : duclthe186183@fpt.edu.vn     DISQUALIFIED                          -> TOPIC_DISQUALIFIED
-- Mốc TO_CHUC_HOI_DONG_BAO_VE của ngành KTPM kết thúc 2026-12-31 23:59:59 (chưa khóa chấm).
-- Muốn test khóa chấm (3128): đổi end_date của mốc này về quá khứ (xem cuối file).
--
-- Lưu ý: một số email đã có sẵn trong DB nên script KHÔNG tạo trùng mà dùng lại tài khoản cũ:
--   letrungduc18022004@gmail.com: đã là TBM + GVHD ngành KTPM (đã có teacher) -> chỉ dùng lại
--   letrungduc19022004@gmail.com: đã là ADMIN -> thêm role STUDENT + bản ghi student
-- Script chạy lại nhiều lần không bị lỗi trùng account / role / teacher.
-- =====================================================================

-- ----- 1. Tài khoản (bỏ qua email đã tồn tại) -----
INSERT INTO account (email, first_name, last_name, phone, status)
SELECT x.email, x.first_name, x.last_name, NULL, b'1'
FROM (
  SELECT 'letrungduc18022004@gmail.com' email, 'Trần' first_name, 'Văn Hướng' last_name
  UNION ALL SELECT 'letrungduc0305@gmail.com', 'Nguyễn', 'Văn An'
  UNION ALL SELECT 'letrungduc19022004@gmail.com', 'Lê', 'Thị Bình'
  UNION ALL SELECT 'tlugpmssystem@gmail.com', 'Phạm', 'Minh Chiến'
  UNION ALL SELECT 'duclthe186183@fpt.edu.vn', 'Hoàng', 'Thu Dung'
) x
WHERE NOT EXISTS (SELECT 1 FROM account a WHERE a.email = x.email);

-- ----- 2. Role (bỏ qua role đã có) -----
INSERT IGNORE INTO user_role (user_id, role_name)
SELECT id, 'SUPERVISOR' FROM account WHERE email = 'letrungduc18022004@gmail.com';
INSERT IGNORE INTO user_role (user_id, role_name)
SELECT id, 'STUDENT' FROM account
WHERE email IN ('letrungduc0305@gmail.com', 'letrungduc19022004@gmail.com',
                'tlugpmssystem@gmail.com', 'duclthe186183@fpt.edu.vn');

-- ----- 3. Giáo viên (ngành KTPM, học hàm Tiến sĩ) — chỉ tạo nếu tài khoản GVHD chưa có teacher -----
INSERT INTO teacher (public_id, teacher_code, organization, academic_title_id, account_id, major_id)
SELECT UNHEX(REPLACE(UUID(), '-', '')), 'GVTEST01', 'Khoa Công nghệ thông tin',
       (SELECT id FROM academic_title WHERE code = 'DOCTOR'), a.id, (SELECT id FROM major WHERE code = 'KTPM01')
FROM account a
WHERE a.email = 'letrungduc18022004@gmail.com'
  AND NOT EXISTS (SELECT 1 FROM teacher t WHERE t.account_id = a.id);

-- ----- 4. Sinh viên (ngành KTPM) -----
INSERT INTO student (public_id, student_code, class_name, batch, account_id, major_id)
SELECT UNHEX(REPLACE(UUID(), '-', '')), x.code, '64KTPM1', 'K64', a.id, (SELECT id FROM major WHERE code = 'KTPM01')
FROM account a
JOIN (
  SELECT 'letrungduc0305@gmail.com' email, '2251TEST01' code
  UNION ALL SELECT 'letrungduc19022004@gmail.com', '2251TEST02'
  UNION ALL SELECT 'tlugpmssystem@gmail.com', '2251TEST03'
  UNION ALL SELECT 'duclthe186183@fpt.edu.vn', '2251TEST04'
) x ON x.email = a.email
WHERE NOT EXISTS (SELECT 1 FROM student s WHERE s.account_id = a.id);

-- ----- 5. GVHD của học kỳ -----
INSERT INTO semester_advisor (public_id, semester_id, teacher_id, max_students, status, assigned_by, created_at)
SELECT UNHEX(REPLACE(UUID(), '-', '')), 1, t.id, 5, 'ACTIVE',
       (SELECT head_account_id FROM major WHERE code = 'KTPM01'), NOW(6)
FROM teacher t JOIN account a ON a.id = t.account_id
WHERE a.email = 'letrungduc18022004@gmail.com'
  AND NOT EXISTS (SELECT 1 FROM semester_advisor sa WHERE sa.semester_id = 1 AND sa.teacher_id = t.id);

-- ----- 6. Đề tài (GVHD chính = letrungduc18022004@gmail.com) -----
INSERT INTO thesis_topic (public_id, name, student_id, lecturer_id, co_lecturer_id, semester_id, current_stage, status, disqualification_reason)
SELECT UNHEX(REPLACE(UUID(), '-', '')), x.name, s.id,
       (SELECT t.id FROM teacher t JOIN account a ON a.id = t.account_id WHERE a.email = 'letrungduc18022004@gmail.com'),
       NULL, 1, x.stage, x.status, x.reason
FROM student s
JOIN (
  SELECT '2251TEST01' code, 'Xây dựng hệ thống quản lý đồ án tốt nghiệp' name, 'STAGE_4_REPORT_APPROVED' stage, 'IN_PROGRESS' status, NULL reason
  UNION ALL SELECT '2251TEST02', 'Ứng dụng học máy dự báo lưu lượng nước sông Hồng', 'STAGE_5_REVIEW_PASSED', 'IN_PROGRESS', NULL
  UNION ALL SELECT '2251TEST03', 'Website thương mại điện tử bán sách trực tuyến', 'STAGE_3_OUTLINE_APPROVED', 'IN_PROGRESS', NULL
  UNION ALL SELECT '2251TEST04', 'Chatbot hỗ trợ tư vấn tuyển sinh', 'STAGE_4_REPORT_APPROVED', 'DISQUALIFIED', 'Fake data: sinh viên bị đình chỉ'
) x ON x.code = s.student_code
WHERE NOT EXISTS (SELECT 1 FROM thesis_topic tt WHERE tt.student_id = s.id AND tt.semester_id = 1);

-- ----- 7. Mốc tổ chức hội đồng bảo vệ của ngành KTPM (mốc khóa chấm GVHD) -----
INSERT INTO semester_deadlines (public_id, semester_id, major_id, template_id, start_date, end_date, status, created_at)
SELECT UNHEX(REPLACE(UUID(), '-', '')), 1, (SELECT id FROM major WHERE code = 'KTPM01'), dt.id,
       '2026-12-20 00:00:00', '2026-12-31 23:59:59', 'NOT_STARTED', NOW(6)
FROM deadline_templates dt
WHERE dt.code = 'TO_CHUC_HOI_DONG_BAO_VE'
  AND NOT EXISTS (SELECT 1 FROM semester_deadlines sd
                  WHERE sd.semester_id = 1 AND sd.template_id = dt.id
                    AND sd.major_id = (SELECT id FROM major WHERE code = 'KTPM01'));

-- =====================================================================
-- TIỆN ÍCH (chạy riêng khi cần)
-- =====================================================================
-- Khóa chấm (now > endDate):
-- UPDATE semester_deadlines SET end_date = '2026-11-01 23:59:59'
--  WHERE semester_id = 1 AND major_id = (SELECT id FROM major WHERE code = 'KTPM01')
--    AND template_id = (SELECT id FROM deadline_templates WHERE code = 'TO_CHUC_HOI_DONG_BAO_VE');
--
-- Xóa fake data (kể cả phiếu chấm / điểm đã tạo qua API).
-- KHÔNG xóa tài khoản / teacher / role có sẵn của letrungduc18022004 (TBM) và letrungduc19022004 (ADMIN).
-- DELETE d FROM evaluation_detail d JOIN evaluation_sheet es ON es.id = d.sheet_id
--   JOIN thesis_topic t ON t.id = es.thesis_topic_id JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE es FROM evaluation_sheet es JOIN thesis_topic t ON t.id = es.thesis_topic_id
--   JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE ts FROM thesis_score ts JOIN thesis_topic t ON t.id = ts.thesis_topic_id
--   JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE t FROM thesis_topic t JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE sa FROM semester_advisor sa JOIN teacher g ON g.id = sa.teacher_id JOIN account a ON a.id = g.account_id
--   WHERE sa.semester_id = 1 AND a.email = 'letrungduc18022004@gmail.com';
-- DELETE FROM semester_deadlines WHERE semester_id = 1 AND major_id = (SELECT id FROM major WHERE code = 'KTPM01')
--   AND template_id = (SELECT id FROM deadline_templates WHERE code = 'TO_CHUC_HOI_DONG_BAO_VE');
-- DELETE FROM notification WHERE ...;  -- nếu có thông báo gửi tới tài khoản fake
-- DELETE FROM student WHERE student_code LIKE '2251TEST0_';
-- DELETE ur FROM user_role ur JOIN account a ON a.id = ur.user_id
--   WHERE ur.role_name = 'STUDENT' AND a.email IN ('letrungduc0305@gmail.com', 'letrungduc19022004@gmail.com',
--         'tlugpmssystem@gmail.com', 'duclthe186183@fpt.edu.vn');
-- DELETE FROM account WHERE email IN ('letrungduc0305@gmail.com', 'tlugpmssystem@gmail.com', 'duclthe186183@fpt.edu.vn');

-- =====================================================================
-- 8. GIẢ LẬP ĐÃ NỘP ĐỀ CƯƠNG + BÁO CÁO FINAL (chạy sau mục 1–7)
--   2251TEST01 (STAGE_4)          : đề cương APPROVED, báo cáo final APPROVED (đạo văn 12.5%)
--   2251TEST02 (STAGE_5)          : đề cương APPROVED, báo cáo final APPROVED (đạo văn 8%)
--   2251TEST03 (STAGE_3)          : đề cương APPROVED, báo cáo final PENDING (đã nộp, GVHD chưa duyệt)
--   2251TEST04 (DISQUALIFIED)     : đề cương APPROVED, báo cáo final APPROVED (đạo văn 15%)
-- Link file là link giả (không mở được), chỉ để có dữ liệu hiển thị.
-- Đề cương để trống GV nhận xét (commenting_lecture_id / reviewer_id = NULL) và deadline_id = NULL.
-- =====================================================================

-- ----- 8.1 Đề cương -----
INSERT INTO thesis_outline (public_id, thesis_topic_id, current_version, title, outline_file, status,
                            advisor_feedback, review_feedback, submitted_at, reviewed_at, commenting_lecture_id, deadline_id)
SELECT UNHEX(REPLACE(UUID(), '-', '')), t.id, 1, t.name,
       CONCAT('https://res.cloudinary.com/fake-gpms/raw/upload/outline_', s.student_code, '.pdf'),
       'APPROVED', 'Đề cương đạt yêu cầu.', 'Đồng ý thông qua đề cương.',
       '2026-09-15 09:00:00', '2026-09-20 15:00:00', NULL, NULL
FROM thesis_topic t JOIN student s ON s.id = t.student_id
WHERE s.student_code LIKE '2251TEST0_' AND t.semester_id = 1
  AND NOT EXISTS (SELECT 1 FROM thesis_outline o WHERE o.thesis_topic_id = t.id);

INSERT INTO thesis_outline_history (public_id, thesis_outline_id, outline_history_file, submission_note, submitted_at,
                                    status, reviewer_id, review_feedback, advisor_feedback, reviewed_at)
SELECT UNHEX(REPLACE(UUID(), '-', '')), o.id, o.outline_file, 'Nộp đề cương lần 1', o.submitted_at,
       o.status, NULL, o.review_feedback, o.advisor_feedback, o.reviewed_at
FROM thesis_outline o JOIN thesis_topic t ON t.id = o.thesis_topic_id JOIN student s ON s.id = t.student_id
WHERE s.student_code LIKE '2251TEST0_'
  AND NOT EXISTS (SELECT 1 FROM thesis_outline_history h WHERE h.thesis_outline_id = o.id);

-- ----- 8.2 Báo cáo final (GVHD duyệt = GVHD chính của đề tài) -----
INSERT INTO thesis_final_report (public_id, thesis_topic_id, supervisor_id, deadline_id, final_report_file,
                                 plagiarism_rate, plagiarism_file, feedback_file_url, supervisor_feedback,
                                 status, submitted_at, reviewed_at)
SELECT UNHEX(REPLACE(UUID(), '-', '')), t.id, t.lecturer_id, NULL,
       CONCAT('https://res.cloudinary.com/fake-gpms/raw/upload/final_report_', s.student_code, '.pdf'),
       x.rate,
       IF(x.rate IS NULL, NULL, CONCAT('https://res.cloudinary.com/fake-gpms/raw/upload/plagiarism_', s.student_code, '.pdf')),
       NULL, x.feedback, x.status, '2026-11-10 10:00:00', x.reviewed_at
FROM thesis_topic t
JOIN student s ON s.id = t.student_id
JOIN (
  SELECT '2251TEST01' code, 12.5 rate, 'APPROVED' status, 'Báo cáo đạt, đủ điều kiện bảo vệ.' feedback, '2026-11-15 16:00:00' reviewed_at
  UNION ALL SELECT '2251TEST02', 8.0, 'APPROVED', 'Báo cáo tốt.', '2026-11-15 16:00:00'
  UNION ALL SELECT '2251TEST03', NULL, 'PENDING', NULL, NULL
  UNION ALL SELECT '2251TEST04', 15.0, 'APPROVED', 'Báo cáo đạt.', '2026-11-15 16:00:00'
) x ON x.code = s.student_code
WHERE t.semester_id = 1
  AND NOT EXISTS (SELECT 1 FROM thesis_final_report r WHERE r.thesis_topic_id = t.id);

INSERT INTO thesis_final_report_history (public_id, final_report_id, final_history_file, plagiarism_rate,
                                         plagiarism_history_file, status, supervisor_feedback, submitted_at, reviewed_at)
SELECT UNHEX(REPLACE(UUID(), '-', '')), r.id, r.final_report_file, r.plagiarism_rate,
       r.plagiarism_file, r.status, r.supervisor_feedback, r.submitted_at, r.reviewed_at
FROM thesis_final_report r JOIN thesis_topic t ON t.id = r.thesis_topic_id JOIN student s ON s.id = t.student_id
WHERE s.student_code LIKE '2251TEST0_'
  AND NOT EXISTS (SELECT 1 FROM thesis_final_report_history h WHERE h.final_report_id = r.id);

-- ----- 8.3 Xóa đề cương / báo cáo fake (chạy TRƯỚC câu DELETE thesis_topic ở phần TIỆN ÍCH) -----
-- DELETE h FROM thesis_final_report_history h JOIN thesis_final_report r ON r.id = h.final_report_id
--   JOIN thesis_topic t ON t.id = r.thesis_topic_id JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE r FROM thesis_final_report r JOIN thesis_topic t ON t.id = r.thesis_topic_id
--   JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE h FROM thesis_outline_history h JOIN thesis_outline o ON o.id = h.thesis_outline_id
--   JOIN thesis_topic t ON t.id = o.thesis_topic_id JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';
-- DELETE o FROM thesis_outline o JOIN thesis_topic t ON t.id = o.thesis_topic_id
--   JOIN student s ON s.id = t.student_id WHERE s.student_code LIKE '2251TEST0_';

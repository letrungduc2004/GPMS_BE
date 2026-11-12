-- ==================================================================================
-- TLU GPMS - Gỡ mốc "Hạn chốt tên đề tài" (CHOT_TEN_DE_TAI)
-- Lý do: chốt tên / đổi tên đề tài (GĐ 2) và nộp đề cương (GĐ 3) dùng chung mốc
--        "Hạn sinh viên chỉnh sửa & nộp lại đề cương" (SV_CHINH_SUA_NOP_LAI_DE_CUONG).
-- Chạy 1 lần trên DB đã từng seed mốc CHOT_TEN_DE_TAI. Chạy lại nhiều lần vẫn an toàn.
-- ==================================================================================

SET NAMES utf8mb4;

START TRANSACTION;

-- 1. Gỡ tham chiếu (phòng hờ) từ các bảng nghiệp vụ tới mốc CHOT_TEN_DE_TAI của từng học kỳ
UPDATE thesis_outline o
    JOIN semester_deadlines sd ON sd.id = o.deadline_id
    JOIN deadline_templates dt ON dt.id = sd.template_id
SET o.deadline_id = NULL
WHERE dt.code = 'CHOT_TEN_DE_TAI';

UPDATE advisor_registration ar
    JOIN semester_deadlines sd ON sd.id = ar.deadline_id
    JOIN deadline_templates dt ON dt.id = sd.template_id
SET ar.deadline_id = NULL
WHERE dt.code = 'CHOT_TEN_DE_TAI';

UPDATE thesis_final_report r
    JOIN semester_deadlines sd ON sd.id = r.deadline_id
    JOIN deadline_templates dt ON dt.id = sd.template_id
SET r.deadline_id = NULL
WHERE dt.code = 'CHOT_TEN_DE_TAI';

-- 2. Xóa mốc CHOT_TEN_DE_TAI đã cấu hình theo học kỳ (phải xóa trước template vì có khóa ngoại)
DELETE sd
FROM semester_deadlines sd
    JOIN deadline_templates dt ON dt.id = sd.template_id
WHERE dt.code = 'CHOT_TEN_DE_TAI';

-- 3. Xóa template CHOT_TEN_DE_TAI
DELETE FROM deadline_templates
WHERE code = 'CHOT_TEN_DE_TAI';

-- 4. Trả thứ tự mốc đề cương về vị trí số 3 trong giai đoạn Giao nhận
UPDATE deadline_templates
SET order_index = 3
WHERE code = 'SV_CHINH_SUA_NOP_LAI_DE_CUONG';

COMMIT;

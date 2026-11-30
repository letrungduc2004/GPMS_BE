-- Đồng bộ 1 lần dữ liệu cũ theo luật mới (30/11/2026): phòng bảo vệ của sinh viên chưa bảo vệ xong
-- (kể cả ca đã xếp) = phòng của Hội đồng. Trước đây đổi phòng Hội đồng không áp cho ca đã xếp.
-- Chạy mục 1 để xem trước, mục 2 để sửa. Không gửi thông báo cho sinh viên (sửa trực tiếp DB).

-- 1. Xem trước các ca sẽ bị đổi phòng
SELECT dc.code, da.id, da.defense_status, da.room AS phong_hien_tai, dc.location AS phong_hoi_dong
FROM defense_assignment da
JOIN defense_council dc ON dc.id = da.council_id
WHERE da.defense_status <> 'COMPLETED'
  AND dc.location IS NOT NULL AND TRIM(dc.location) <> ''
  AND (da.room IS NULL OR LOWER(TRIM(da.room)) <> LOWER(TRIM(dc.location)));

-- 2. Đồng bộ (chỉ Hội đồng đã có phòng; sinh viên đã bảo vệ xong giữ nguyên)
UPDATE defense_assignment da
JOIN defense_council dc ON dc.id = da.council_id
SET da.room = TRIM(dc.location)
WHERE da.defense_status <> 'COMPLETED'
  AND dc.location IS NOT NULL AND TRIM(dc.location) <> ''
  AND (da.room IS NULL OR LOWER(TRIM(da.room)) <> LOWER(TRIM(dc.location)));

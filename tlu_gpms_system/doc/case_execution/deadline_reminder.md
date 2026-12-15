# Nhắc hạn nộp / duyệt đề cương và báo cáo final

Job tự động nhắc sinh viên và giảng viên trước khi hết hạn, mỗi người nhận một lần (có lưu lịch sử để không gửi trùng).
Mỗi lần nhắc gồm **email** và **thông báo trên hệ thống** (chuông).

## 1. Mã nguồn

Toàn bộ nằm trong `features/notification`:

| Thành phần | File |
|---|---|
| Schedule (cron `0 */15 * * * ?`, 15 phút / lần) | `schedule/DeadlineReminderSchedule.java` |
| Service | `service/DeadlineReminderService.java`, `service/impl/DeadlineReminderServiceImpl.java` |
| Lịch sử nhắc | `entity/DeadlineReminderLog.java` (bảng `deadline_reminder_log`), `repository/DeadlineReminderLogRepository.java` |
| Loại nhắc | `enums/DeadlineReminderType.java` |
| Đối tượng nhắc (projection chỉ đọc) | `dto/response/DeadlineReminderTarget.java` |

Unit test: `src/test/.../features/notification/service/impl/DeadlineReminderServiceImplTest.java` (UTC001–UTC012).

## 2. Mốc dùng để tính hạn

| Hồ sơ | Mốc (template code) | Ghi chú |
|---|---|---|
| Đề cương | `SV_NOP_DE_CUONG` | Sinh viên nộp và giáo viên nhận xét duyệt dùng chung `endDate` |
| Báo cáo final | `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` | Sinh viên nộp và GVHD chính thẩm định dùng chung `endDate` |

Chỉ xét các học kỳ đang diễn ra. Mốc **không có `endDate`** thì không nhắc.

## 3. Nhắc sinh viên (48 giờ)

- **Khi nào:** `now < endDate <= now + 48h`, mốc **không** ở trạng thái `EXTENDED` / `COMPLETED`
  (khi gia hạn, sinh viên không còn nộp được nên không nhắc).
- **Ai được nhắc:**
  - Đề cương: đề tài `IN_PROGRESS`, giai đoạn `STAGE_1_ADVISOR_ASSIGNED` / `STAGE_2_TOPIC_CONFIRMED`,
    chưa nộp đề cương **hoặc** đề cương đang `REQUEST_CHANGES` (phải nộp lại).
  - Báo cáo final: đề tài `IN_PROGRESS`, giai đoạn `STAGE_3_OUTLINE_APPROVED`,
    chưa nộp báo cáo **hoặc** báo cáo đang `REQUEST_CHANGES`.
  - Cùng phạm vi với job đình chỉ khi hết hạn (`processExpiredOutlineSubmissionDeadlines`, `processExpiredReportSubmissionDeadlines`).
- **Số lần:** 1 lần cho mỗi sinh viên / mỗi mốc (không nhắc lại kể cả khi `endDate` thay đổi).
- **Tiêu đề email:** "Nhắc hạn nộp đề cương" / "Nhắc hạn nộp báo cáo final". Nội dung nêu tên đề tài,
  giờ kết thúc và lưu ý quá hạn chưa nộp sẽ bị đình chỉ.

## 4. Nhắc giảng viên (24 giờ)

- **Khi nào:** `now < endDate <= now + 24h`, mốc **không** ở trạng thái `COMPLETED` (vẫn nhắc khi `EXTENDED`).
- **Ai được nhắc:**
  - Đề cương: **giáo viên nhận xét** (`ThesisOutline.reviewer`) còn đề cương `PENDING` (sinh viên đã nộp, chưa duyệt).
  - Báo cáo final: **GVHD chính** (`ThesisTopic.lecturer`) còn báo cáo `PENDING` (chưa thẩm định). GVHD phụ không được nhắc.
  - Chỉ xét đề tài `IN_PROGRESS`.
- **Số lần:** 1 lần cho mỗi giảng viên / mỗi `endDate` của mốc. Khi mốc được gia hạn và `endDate` bị dời,
  giảng viên được nhắc thêm 1 lần khi còn <= 24 giờ tới `endDate` mới.
- Mỗi giảng viên nhận **1 email gộp** liệt kê các sinh viên: `mã SV - họ tên - Đề tài: ...`.
- **Tiêu đề email:** "Nhắc hạn nhận xét đề cương" / "Nhắc hạn thẩm định báo cáo final".

## 5. Bảng `deadline_reminder_log`

| Cột | Ý nghĩa |
|---|---|
| `semester_deadline_id` | Mốc được nhắc |
| `account_id` | Người được nhắc |
| `reminder_type` | `OUTLINE_SUBMISSION`, `FINAL_REPORT_SUBMISSION`, `OUTLINE_REVIEW`, `FINAL_REPORT_REVIEW` |
| `deadline_end_date` | `endDate` của mốc tại thời điểm nhắc |
| `sent_at` | Thời điểm gửi |

Unique key: (`semester_deadline_id`, `account_id`, `reminder_type`, `deadline_end_date`). Bảng được tạo tự động bởi `ddl-auto=update`.

## 6. Giới hạn đã biết

- Job chạy 15 phút / lần nên thời điểm nhắc lệch tối đa ~15 phút so với mốc 48h / 24h.
  Nếu server tắt trong cửa sổ nhắc, lần chạy kế tiếp vẫn nhắc miễn là chưa tới `endDate`.
- Giảng viên đã được nhắc cho một `endDate` sẽ không được nhắc lại nếu có thêm bài nộp mới sau đó trước cùng `endDate`.
- Mail chỉ gửi khi `gpms.mail.enabled=true`; thông báo trên hệ thống luôn được tạo.

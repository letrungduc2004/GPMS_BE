# ĐẶC TẢ KỸ THUẬT: CẤU HÌNH RUBRIC CHẤM ĐIỂM (TRƯỞNG NGÀNH)

> **Mục đích tài liệu:** Mô tả luồng nghiệp vụ và API cấu hình rubric chấm điểm (mẫu phiếu chấm) theo đúng code đã cài đặt:
> danh sách / chi tiết / tạo / nhân bản / sửa / xóa rubric, vòng đời áp dụng (xem trước, áp dụng, đổi ngày, hủy áp dụng)
> và gán rubric cho học kỳ. Tài liệu nghiệp vụ gốc: `doc/work_flow/CauHinhRubikDiem.md`, `doc/work_flow/TeamplatePhieuCham.md`.

---

## 0. CÁC QUYẾT ĐỊNH ĐÃ CHỐT

| # | Vấn đề | Quyết định |
|---|---|---|
| 1 | Role được gọi | Chỉ `HEAD_OF_MAJOR` (`@PreAuthorize("hasRole('HEAD_OF_MAJOR')")` ở Service). Không thêm permission mới, không cần sửa `DB_UPDATE/DATA_ROLE_PERMISSION.txt` |
| 2 | Hai người cùng sửa một rubric | Thêm `@Version` (optimistic lock) vào `EvaluationTemplate`. FE gửi `version` khi lưu; lệch → `3109 EVALUATION_TEMPLATE_VERSION_CONFLICT` (409) |
| 3 | Hai thao tác áp dụng cùng lúc cho cùng loại phiếu | Khóa bi quan `lockAppliedByType(type)` trước khi tính rubric liền trước |
| 4 | Vị trí phiếu chấm (`EvaluationSheet`, `EvaluationDetail`, `ThesisScore`) | Chuyển sang feature `grade_capstone`. `score_config` chỉ hỏi qua `EvaluationSheetService` (`existsByTemplate`, `existsBySemesterAndType`) |
| 5 | API B2 (Trưởng ngành tự đổi rubric của học kỳ) | Giữ lại |
| 6 | Gán rubric Nháp cho học kỳ | Không cho phép → `3114 EVALUATION_TEMPLATE_NOT_APPLIED` |
| 7 | Trạng thái rubric | Không lưu cột trạng thái; tính từ `effective_from` / `effective_to` so với ngày hiện tại |

---

## 1. BỐI CẢNH NGHIỆP VỤ

Mỗi loại phiếu chấm (`EvaluationType`: hướng dẫn, phản biện, hội đồng) có nhiều phiên bản rubric. Tại một ngày, mỗi loại có
tối đa một rubric có hiệu lực. Mỗi học kỳ trỏ tới 3 rubric (một rubric cho mỗi loại), được gán tự động theo `start_date` của học kỳ.

### 1.1. Trạng thái hiển thị (`TemplateStatusRules.resolveStatus`)

| Điều kiện (so với hôm nay) | Trạng thái | Tên hiển thị |
|---|---|---|
| `effectiveFrom = null` | `DRAFT` | Nháp |
| `effectiveFrom > hôm nay` | `SCHEDULED` | Sắp áp dụng |
| `effectiveTo != null` và `effectiveTo < hôm nay` | `EXPIRED` | Hết áp dụng |
| Còn lại (kể cả `effectiveFrom = hôm nay`, `effectiveTo = hôm nay`) | `ACTIVE` | Đang áp dụng |

### 1.2. Thao tác được phép

| Thao tác | Điều kiện |
|---|---|
| Sửa (`canEdit`) | `DRAFT`, hoặc `SCHEDULED` và chưa có phiếu chấm nào dùng rubric |
| Áp dụng (`canApply`) | `DRAFT` và cây tiêu chí hợp lệ |
| Đổi ngày áp dụng / Hủy áp dụng | `SCHEDULED`, là rubric mới nhất của loại, chưa có phiếu chấm |
| Xóa (`canDelete`) | `DRAFT` (và không có học kỳ / phiếu chấm trỏ tới) |
| Nhân bản | Mọi trạng thái; bản sao luôn là Nháp, cùng loại, không chép ngày áp dụng |

### 1.3. Điều kiện cây tiêu chí để áp dụng (`TemplateTreeValidator.applyBlockedReason`)
Trả lý do chặn theo thứ tự:
1. Rubric chưa có nhóm tiêu chí nào.
2. Có nhóm chưa có tiêu chí.
3. Tổng trọng số khác 100%.

Khi lưu (`validateTreeRequest`), từng nhóm / tiêu chí còn được kiểm tra tên rỗng, độ dài và trọng số (key `EVALUATION_*` mã 4000).

### 1.4. Đóng rubric liền trước
Khi áp dụng rubric mới với ngày `from`:
- Rubric đã áp dụng mới nhất cùng loại được đặt `effectiveTo = from − 1`.
- Ngày `from` không được ở quá khứ và phải sau `effectiveFrom` của rubric liền trước, nếu không → `3104`.

---

## 2. CẤU TRÚC ENTITY

| Entity | Feature | Ghi chú |
|---|---|---|
| `EvaluationTemplate` | `score_config` | `type`, `name`, `effectiveFrom`, `effectiveTo`, `createdBy`, `updatedBy`, `version` (`@Version`) |
| `EvaluationCriteriaGroup` | `score_config` | Thuộc template; unique `(template_id, display_order)` |
| `EvaluationCriteria` | `score_config` | Thuộc group; `weight`; unique `(criteria_group_id, display_order)` |
| `Semester` | `semester` | 3 FK tới `EvaluationTemplate`, mỗi FK ứng với một `EvaluationType` |
| `EvaluationSheet`, `EvaluationDetail`, `ThesisScore` | `grade_capstone` | Phiếu chấm; `score_config` chỉ đọc qua `EvaluationSheetService` |

---

## 3. DANH SÁCH API

Tất cả API yêu cầu role `HEAD_OF_MAJOR` (sai role → 403 / 2001). Lỗi kiểm tra liệt kê đúng thứ tự trong code.

### A1. `GET /evaluation-template?type=` — Danh sách rubric theo loại
- `type` mặc định `ADVISOR`; `null` → `EVALUATION_TYPE_NULL`.
- Mỗi dòng có trạng thái hiển thị và cờ `isValid` (cây tiêu chí đủ điều kiện áp dụng).

### A2. `GET /evaluation-template/{publicId}` — Chi tiết rubric
- Không tìm thấy → `3101`.
- Trả cây nhóm / tiêu chí, `version`, các cờ thao tác (`canApply`, ...) và `applyBlockedReason` (chỉ tính khi Nháp).

### A3. `POST /evaluation-template` — Tạo rubric Nháp
- Tên rỗng sau chuẩn hóa → `EVALUATION_TEMPLATE_NAME_EMPTY`. Message "Thêm mới thành công".

### A4. `POST /evaluation-template/{publicId}/clone` — Nhân bản
- Chép nhóm và tiêu chí (giữ thứ tự, trọng số). Bản sao là Nháp. Message "Nhân bản thành công".

### A5. `PUT /evaluation-template/{publicId}` — Lưu tên và cây tiêu chí
Thứ tự kiểm tra:
1. `validateTreeRequest` (lỗi 4000 theo field).
2. Tên rỗng → `EVALUATION_TEMPLATE_NAME_EMPTY`.
3. Không tìm thấy → `3101`.
4. Không sửa được (`canEdit` sai) → `3102`.
5. `version` lệch → `3109`.
6. Rubric **Sắp áp dụng** mà cây trong request không đủ 3 điều kiện ở mục 1.3 (có nhóm, nhóm nào cũng có tiêu chí, tổng đúng 100%) → `3103`. Lý do: tới ngày áp dụng rubric tự thành Đang áp dụng, nên sửa xong vẫn phải đủ điều kiện như lúc Áp dụng. Rubric **Nháp** vẫn được lưu dở dang, chỉ kiểm tra khi bấm Áp dụng.
7. `publicId` nhóm / tiêu chí gửi lên không thuộc rubric này → `3113`.

Sau đó xóa tiêu chí bị bỏ, đổi `display_order` sang số âm tạm rồi flush (tránh vướng unique), rồi dựng lại cây theo thứ tự request.
Message "Cập nhật thành công".

### A6. `DELETE /evaluation-template/{publicId}` — Xóa cứng rubric Nháp
- Không phải Nháp → `3107`; có học kỳ hoặc phiếu chấm trỏ tới → `3108`.
- Xóa theo thứ tự tiêu chí → nhóm → rubric. Message "Xóa thành công".

### A7. `GET /evaluation-template/{publicId}/apply-preview?effectiveFrom=` — Xem trước
- Nháp: xem trước Áp dụng. Sắp áp dụng: xem trước Đổi ngày (cùng điều kiện A9: `3110` / `3105` / `3106`).
- Kiểm tra ngày như mục 1.4 (`EVALUATION_EFFECTIVE_FROM_NULL`, `3104`).
- Trả rubric bị đóng (tên, ngày bắt đầu, `effectiveTo = from − 1`), số học kỳ sẽ được gán (`assignedSemesterCount`) và số học kỳ giữ nguyên vì đã có phiếu (`keptSemesterCount`).

### A8. `POST /evaluation-template/{publicId}/apply` — Áp dụng
Thứ tự:
1. Không phải Nháp → `3107`.
2. Cây chưa hợp lệ → `3103`.
3. `lockAppliedByType` → lấy rubric liền trước. Câu khóa (`lockAllByType`, `SELECT ... FOR UPDATE`) khóa **mọi** rubric cùng loại, kể cả Nháp. Rubric đang được Áp dụng luôn nằm trong tập này nên tập khóa không bao giờ rỗng. Nhờ vậy, khi loại đó chưa có rubric nào được áp dụng, 2 request Áp dụng 2 rubric Nháp khác nhau vẫn phải chờ nhau, giữ được R3. A9, A10 cũng khóa theo cách này.
4. Kiểm tra ngày (mục 1.4).
5. Đóng rubric liền trước, set `effectiveFrom`, flush (lỗi optimistic lock → `3109`).
6. `semesterService.reassignEvaluationTemplates(type, from)`.

Message "Áp dụng thành công".

### A9. `PATCH /evaluation-template/{publicId}/effective-from` — Đổi ngày áp dụng
- Phải `SCHEDULED` (`3110`), mới nhất (`3105`), chưa có phiếu (`3106`); ngày hợp lệ (mục 1.4).
- Cập nhật `effectiveTo` của rubric liền trước = ngày mới − 1.
- Gán lại học kỳ từ ngày sớm hơn trong 2 ngày (cũ / mới). Message "Cập nhật thành công".

### A10. `POST /evaluation-template/{publicId}/cancel-apply` — Hủy áp dụng
- Cùng điều kiện A9 (`3110` / `3105` / `3106`).
- Rubric về Nháp (`effectiveFrom = effectiveTo = null`), rubric liền trước mở lại (`effectiveTo = null`).
- Gọi `semesterService.replaceEvaluationTemplate(type, id rubric bị hủy, rubric liền trước)`: **chỉ** các học kỳ đang trỏ tới rubric bị hủy (kể cả kỳ gán tay ở B2) được chuyển về rubric liền trước, hoặc `null` nếu không có. Học kỳ đang dùng rubric khác, kể cả rubric gán tay, giữ nguyên. Không quét lại học kỳ theo ngày.
- Message "Hủy áp dụng thành công".

### B1. `GET /semester/{publicId}/evaluation-template` — Rubric của học kỳ
- Học kỳ không tồn tại → `SEMESTER_NOT_FOUND`.
- Trả đủ 3 dòng (mỗi `EvaluationType` một dòng): rubric đang gán (có thể `null`), trạng thái, `canChange = !hasSheets(semester, type)`.

### B2. `PUT /semester/{publicId}/evaluation-template` — Đổi rubric của học kỳ
Body `{evaluationType, templatePublicId}`. Thứ tự:
1. Học kỳ không tồn tại → `SEMESTER_NOT_FOUND`.
2. Học kỳ đã có phiếu chấm loại này → `3111` (409).
3. Rubric không tồn tại → `3101`.
4. Khác loại → `3112` (400).
5. Rubric Nháp → `3114`.
6. Trùng rubric đang gán → không lưu.

Message "Cập nhật thành công".

---

## 4. GÁN LẠI RUBRIC CHO HỌC KỲ (`SemesterService.reassignEvaluationTemplates`)
- Lấy các học kỳ có `start_date >= fromDate`.
- Bỏ qua học kỳ đã có phiếu chấm loại đó (giữ rubric cũ).
- Học kỳ còn lại gán rubric có hiệu lực tại `start_date` (`findEffectiveTemplate`), không có thì `null`.
- Mỗi lần rubric của học kỳ bị đổi đều ghi log; nếu thay một rubric đang có (có thể do gán tay ở B2) thì ghi WARN để truy vết.
- Khi tạo / sửa học kỳ, rubric cũng được gán theo `start_date` cho các loại chưa có phiếu.
- Dùng khi Áp dụng (A8) và Đổi ngày (A9). Hủy áp dụng (A10) không dùng hàm này mà dùng `replaceEvaluationTemplate`:
  + Lấy học kỳ trỏ tới rubric bị hủy (`semesterRepository.findByEvaluationTemplateId`), chuyển cột loại tương ứng sang rubric liền trước (hoặc `null`), ghi log như trên.
  + Không bỏ qua học kỳ có phiếu, vì A10 đã chặn rubric có phiếu (`3106`).

---

## 5. CẬP NHẬT DATABASE
- `ddl-auto=update` tự thêm cột `version` cho `evaluation_template`.
- Sau khi khởi động ứng dụng, chạy `db_update/evaluation_template_version.sql`:
  `UPDATE evaluation_template SET version = 0 WHERE version IS NULL;`

---

## 6. MÃ LỖI

| Key | Code | HTTP | Dùng ở |
|---|---|---|---|
| `EVALUATION_TEMPLATE_NOT_FOUND` | 3101 | 404 | A2–A10, B2 |
| `EVALUATION_TEMPLATE_NOT_EDITABLE` | 3102 | 409 | A5 |
| `EVALUATION_TEMPLATE_NOT_READY_TO_APPLY` | 3103 | 400 | A5 (rubric Sắp áp dụng), A8 |
| `EVALUATION_TEMPLATE_EFFECTIVE_FROM_INVALID` | 3104 | 400 | A7, A8, A9 |
| `EVALUATION_TEMPLATE_NOT_LATEST` | 3105 | 409 | A7, A9, A10 |
| `EVALUATION_TEMPLATE_HAS_SHEETS` | 3106 | 409 | A7, A9, A10 |
| `EVALUATION_TEMPLATE_NOT_DRAFT` | 3107 | 409 | A6, A8 |
| `EVALUATION_TEMPLATE_IN_USE` | 3108 | 409 | A6 |
| `EVALUATION_TEMPLATE_VERSION_CONFLICT` | 3109 | 409 | A5, A8–A10 |
| `EVALUATION_TEMPLATE_NOT_SCHEDULED` | 3110 | 409 | A7, A9, A10 |
| `SEMESTER_TEMPLATE_LOCKED` | 3111 | 409 | B2 |
| `EVALUATION_TEMPLATE_TYPE_MISMATCH` | 3112 | 400 | B2 |
| `EVALUATION_TREE_ITEM_INVALID` | 3113 | 400 | A5 |
| `EVALUATION_TEMPLATE_NOT_APPLIED` | 3114 | 400 | B2 |
| `EVALUATION_TYPE_NULL`, `EVALUATION_TEMPLATE_NAME_EMPTY`, `EVALUATION_EFFECTIVE_FROM_NULL`, `EVALUATION_GROUP_*`, `EVALUATION_CRITERIA_*`, ... | 4000 | 400 | Validate field |

Message tiếng Việt và HTTP status đầy đủ xem trong `ErrorCode.java`.

---

## 7. UNIT TEST (BÁO CÁO 5.1)

| Module | Mã UTC | Số case | Round 1 |
|---|---|---|---|
| `TemplateStatusRules` | UTC447–UTC461 | 15 | 15 Passed |
| `TemplateTreeValidator` | UTC462–UTC478, UTC536–UTC540 | 22 | 22 Passed |
| `EvaluationTemplateServiceImpl` | UTC361–UTC365, UTC479–UTC525, UTC541–UTC544 | 56 | 56 Passed |
| `SemesterServiceImpl` (B1/B2) | UTC526–UTC535, UTC545–UTC548 (bổ sung vào module có sẵn) | 14 mới / 32 tổng | 32 Passed |

File mapping: `doc/test_report/Unit_Test_Report/<Module>_round1.xlsx` (đã `.gitignore`, không commit).
Phân quyền `@PreAuthorize` không kiểm tra được bằng unit test → thuộc báo cáo 5.2 (integration test).

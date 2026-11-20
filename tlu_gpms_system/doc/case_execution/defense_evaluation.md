# Triển khai Bước 14 (Inter 3): Bảo vệ, Chấm điểm Hội đồng, Biên bản, Hoàn tất bảo vệ & Nộp lại báo cáo sau bảo vệ

Tài liệu đặc tả: [inter_3.md](../work_flow/inter_3.md) – mục III Bước 14 (Pha 1, 1b, 1c, 2, 3, 3b), mục IV, mục V.
Tài liệu này mô tả **những gì đã code** và các quyết định nghiệp vụ đã chốt khi triển khai.

---

## 0. Quyết định nghiệp vụ đã chốt

| # | Nội dung | Giá trị chốt |
|---|---|---|
| 1 | Điểm đạt | `PASS_SCORE = 5.5`, đặt duy nhất ở `ScoreConstants`; **Bước 12 cũng đổi từ 5 sang 5.5** (dùng chung hằng số) |
| 2 | Hội đồng | Cố định 5 thành viên (1 `CHAIRPERSON`, 1 `SECRETARY`, 3 `COUNCIL_MEMBER`), cả 5 chấm phiếu `COUNCIL` |
| 3 | Điểm không hợp lệ | Lệch **>= 1.5**, xét theo thứ tự HĐ → PB → HD. Trung bình so sánh dùng `BigDecimal` **không làm tròn**; điểm lưu / hiển thị `round1` HALF_UP |
| 4 | Điểm cá nhân đưa vào xét | `EvaluationSheet.totalScore` (chưa làm tròn, giống Bước 12) |
| 5 | `councilScore` / `finalScore` | `councilScore = round1(TB HĐ hợp lệ)`. `< 5.5` → `finalScore = null`, KHÔNG ĐẠT. `>= 5.5` → `finalScore = round1(TB mọi điểm cá nhân hợp lệ của GVHD + 2 GVPB + HĐ)` |
| 6 | `examinerScore` | Không bị Bước 14 ghi đè |
| 7 | Nhóm bị loại hết (2 PB hoặc 5 HĐ) | Chặn "Hoàn tất bảo vệ" với `DEFENSE_SCORE_GROUP_ALL_INVALID` |
| 8 | Sửa phiếu `COUNCIL` | Được sửa / nộp lại (kể cả đã `SUBMITTED`) khi còn trong mốc `TO_CHUC_HOI_DONG_BAO_VE` và bảo vệ chưa `COMPLETED`; mỗi lần lưu chạy lại Pha 1b |
| 9 | Không đạt khi bảo vệ | `thesisTopic.status = DISQUALIFIED`, giữ `STAGE_5_REVIEW_PASSED`, `disqualificationReason = "Điểm trung bình Hội đồng dưới trung bình"` |
| 10 | Điểm GVHD | **Thêm API cho GVHD chính chấm phiếu `ADVISOR`** (trước đây chưa có). Chỉ GVHD chính, trong mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` (cùng hạn Phiếu theo dõi tiến độ) |
| 11 | Xem điểm realtime | CT, TK, TBM đúng ngành, ADMIN: thấy điểm mọi phiếu `SUBMITTED`. Ủy viên: điểm của mình + trạng thái người khác, thấy toàn bộ khi đủ 5/5 `SUBMITTED`. Phiếu `DRAFT` chỉ hiện trạng thái. Sinh viên KHÔNG xem |
| 12 | Nộp lại báo cáo | Người duyệt: Thư ký, Chủ tịch. File báo cáo đã sửa bắt buộc, file giải trình tùy chọn. Quá hạn → `OVERDUE`, GIỮ điểm, đề tài giữ `IN_PROGRESS` |
| 13 | Thông báo nộp lại | Hệ thống + email; nhắc hạn trước 3 ngày và 1 ngày; kỳ chưa cấu hình mốc → ghi "sẽ được thông báo sau", **job quét gửi lại** khi TBM cấu hình mốc (cờ `deadlineNotified`) |
| 14 | Permission | Dùng lại permission có sẵn + thêm `COMPLETE_DEFENSE`, `REVIEW_DEFENSE_REVISION` (xem mục 4) |

---

## 1. Kiến trúc & luồng tổng quát

```mermaid
flowchart TD
    subgraph P0["GĐ4 – GVHD chính chấm phiếu ADVISOR (PUT /report/advisor-evaluation/{topicId})"]
        A1["Trong mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI"] --> A2["EvaluationSheetService.saveSheet(ADVISOR)"]
        A2 --> A3["advisorScore = round1(total) hoặc null nếu nháp"]
        A3 --> A4["DefenseEvaluationService.recalculateByTopicId (nếu đã gán HĐ)"]
    end

    subgraph P1["Pha 1 + 1b – Thành viên HĐ chấm phiếu COUNCIL"]
        B1["GRADE_COUNCIL + HĐ PUBLISHED + STAGE_5 + SCHEDULED/READY + trong mốc TO_CHUC_HOI_DONG_BAO_VE"] --> B2["EvaluationSheetService.saveSheet(COUNCIL)"]
        B2 --> B3["DefenseScoreSnapshotService.recalculate"]
        B3 --> B4["DefenseScoreCalculator: HĐ → PB → HD"]
        B4 --> B5["Lưu validForFinal / deviation từng phiếu + councilScore / finalScore"]
        B2 -. "EvaluationSheetChangedEvent" .-> B6["AFTER_COMMIT: đẩy bảng điểm WebSocket"]
    end

    subgraph P2["Pha 2 – Thư ký ghi & chốt biên bản"]
        C1["PUT defense-minutes (nháp)"] --> C2["PATCH defense-minutes/finalize"]
        C2 --> C3{"Đủ 3 nội dung + revisionRequired đã chọn + (true ⇒ có nội dung yêu cầu)?"}
        C3 -- "Có" --> C4["FINALIZED (khóa sửa)"]
    end

    subgraph P3["Pha 3 – CT/TK Hoàn tất bảo vệ (POST completion)"]
        D1["recalculate"] --> D2{"5/5 COUNCIL SUBMITTED, đủ advisor/examiner/council(/final), không nhóm bị loại hết, biên bản FINALIZED?"}
        D2 -- "Có" --> D3["defenseStatus = COMPLETED"]
        D3 --> D4{"councilScore >= 5.5?"}
        D4 -- "Đạt, không sửa" --> D5["STAGE_6, topic COMPLETED"]
        D4 -- "Đạt, phải sửa" --> D6["STAGE_6, giữ IN_PROGRESS, tạo DefenseRevision REQUIRED"]
        D4 -- "Không đạt" --> D7["Giữ STAGE_5, topic DISQUALIFIED"]
        D3 --> D8["Mọi SV COMPLETED/FAILED_REVIEW ⇒ council COMPLETED"]
    end

    subgraph P3b["Pha 3b – Nộp lại báo cáo sau bảo vệ"]
        E1["REQUIRED / RETURNED"] -- "SV nộp trong mốc HOAN_THIEN_HO_SO_SAU_BAO_VE" --> E2["SUBMITTED"]
        E2 -- "TK/CT duyệt" --> E3["APPROVED ⇒ topic COMPLETED"]
        E2 -- "TK/CT trả lại (bắt buộc lý do)" --> E1
        E1 -- "Job: hết mốc" --> E4["OVERDUE (giữ điểm, giữ IN_PROGRESS)"]
    end

    D6 --> E1
```

Nguyên tắc modular monolith được giữ: feature `defense` chỉ gọi `EvaluationSheetService` (score_config), `ThesisTopicService` (outline), `DeadlineCheckService`, `NotificationService`, `AccountQueryService`… không inject Repository của feature khác. Feature `report` gọi `DefenseEvaluationService.recalculateByTopicId` (không có chiều ngược lại).

---

## 2. Pha 1b – Lớp tính toán `DefenseScoreCalculator`

File: `features/defense/service/helper/DefenseScoreCalculator.java` (class `final`, method `static`, không phụ thuộc Spring).

- **Đầu vào:** điểm GVHD (1), điểm 2 GVPB (theo thứ tự 1, 2), 5 điểm HĐ. Thiếu bất kỳ điểm nào → `complete = false`, `result = PENDING`, không xét.
- **Bước 1:** `avgCouncilAll` = TB 5 điểm HĐ; điểm HĐ lệch `>= 1.5` bị loại.
  Nếu loại hết → `allInvalidGroup = COUNCIL`, `councilScore = null`, `result = PENDING`, PB và GVHD không xét được (`valid = null`).
- **Bước 2:** `avgCouncilValid` = TB điểm HĐ hợp lệ; điểm PB lệch `>= 1.5` bị loại. Loại hết cả 2 → `allInvalidGroup = EXAMINER` (vẫn tính điểm nhưng chặn hoàn tất).
- **Bước 3:** `avgReviewValid` = TB gộp từng điểm cá nhân PB hợp lệ + HĐ hợp lệ; điểm GVHD lệch `>= 1.5` bị loại.
- **Kết quả:** `councilScore = round1(avgCouncilValid)`; `< 5.5` → `FAILED`, `finalScore = null`; ngược lại `PASSED`, `finalScore = round1(TB mọi điểm cá nhân hợp lệ)`.
- Phép chia dùng `MathContext.DECIMAL128` (không làm tròn về 1 chữ số).

`DefenseScoreSnapshotService` (`load` / `recalculate`) gom dữ liệu: 5 thành viên hiện tại của HĐ (CT → TK → UV), 2 suất phản biện, phiếu `ADVISOR` của GVHD chính; chỉ phiếu `SUBMITTED` của người **hiện tại** được tính. `recalculate` lưu `validForFinal` / `deviation` từng phiếu (chưa đủ dữ liệu thì xóa kết quả cũ) và `councilScore` / `finalScore` vào `thesis_score`.

---

## 3. Thay đổi dữ liệu (ddl-auto=update tự thêm cột / bảng)

| Bảng | Thay đổi |
|---|---|
| `evaluation_sheet` | + `valid_for_final` (Boolean, null = chưa xét), `deviation` DECIMAL(8,5) |
| `defense_minutes` | + `revision_required` (Boolean), `revision_requirement` (TEXT) |
| `defense_revision` (mới) | 1-1 `defense_assignment`; `requirement`, file báo cáo đã sửa / giải trình (url, tên, publicId Cloudinary), `student_note`, `status` (`RevisionStatus`), `submitted_at`, `reviewed_by`, `reviewed_at`, `review_note`, `last_reminder_type` (`D3`/`D1`), `deadline_notified`, `created_at`, `updated_at` |
| `defense_revision_history` (mới) | Mỗi lần SV nộp 1 dòng: file, ghi chú, `status` (SUBMITTED → APPROVED/RETURNED khi duyệt), người duyệt, lý do, `created_at`, `updated_at` |

Enum mới (`features/defense/enums/`): `RevisionStatus` (REQUIRED, SUBMITTED, APPROVED, RETURNED, OVERDUE), `RevisionReminderType`, `DefenseScoreResult`, `DefenseScoreGroup`, `ScoreEntryStatus`, `ScoreBoardAccess`.

---

## 4. Phân quyền

`@PreAuthorize` ở ServiceImpl chỉ chặn mức "là giảng viên" (`TEACHER_ROLES`) hoặc `hasRole('STUDENT')`; quyền thật trong Hội đồng kiểm tra qua `CouncilPermissionService.requirePermission(council, teacher, PERMISSION)` (vai trò trong `defense_council_member` → `role_permission`).

| Permission | Vai trò | Dùng cho |
|---|---|---|
| `GRADE_COUNCIL` (có sẵn) | CT, TK, UV | Chấm phiếu `COUNCIL` |
| `VIEW_COUNCIL_FINAL_SCORES` (có sẵn) | CT, TK | Xem bảng điểm đầy đủ (không có → Ủy viên xem giới hạn) |
| `VIEW_MINUTES` (có sẵn, **thêm cho CT**) | CT, TK | Xem biên bản |
| `CREATE_MINUTES`, `UPDATE_MINUTES` (có sẵn) | TK | Lập / sửa / chốt biên bản |
| `COMPLETE_DEFENSE` (**mới**) | CT, TK | Hoàn tất bảo vệ |
| `REVIEW_DEFENSE_REVISION` (**mới**) | CT, TK | Xem danh sách & duyệt bản sửa |

Đã cập nhật `DB_UPDATE/data_role_permissions.txt`: thêm 2 permission mới, cấp cho CHAIRPERSON (SECRETARY sao chép quyền của CHAIRPERSON nên bỏ dòng `('SECRETARY','VIEW_MINUTES')` riêng để không trùng khóa), và **mục 6 – migration (`INSERT IGNORE`) cho DB đang chạy**.

TBM đúng ngành (`MajorScopeResolver`) và ADMIN: xem bảng điểm đầy đủ, xem danh sách / chi tiết nộp lại báo cáo (chỉ xem, không duyệt trừ khi là CT/TK của HĐ đó).

---

## 5. API mới

| Method | URL | Quyền | Mô tả |
|---|---|---|---|
| GET | `/report/advisor-evaluation/my?semesterPublicId=` | GVHD chính | Đề tài mình hướng dẫn chính + trạng thái phiếu, `advisorScore` |
| GET | `/report/advisor-evaluation/{topicPublicId}` | GVHD chính | Form chấm phiếu `ADVISOR` |
| PUT | `/report/advisor-evaluation/{topicPublicId}` | GVHD chính, trong mốc | Lưu nháp / nộp phiếu `ADVISOR` |
| GET | `/defense-assignment/{id}/council-evaluation` | `GRADE_COUNCIL` | Form chấm phiếu `COUNCIL` |
| PUT | `/defense-assignment/{id}/council-evaluation` | `GRADE_COUNCIL`, trong mốc | Lưu nháp / nộp phiếu `COUNCIL` + Pha 1b |
| GET | `/defense-score/{id}` | Thành viên HĐ, TBM đúng ngành, ADMIN | Snapshot bảng điểm (cùng payload WebSocket) |
| GET | `/defense-assignment/{id}/defense-minutes` | `VIEW_MINUTES` | Xem biên bản (+ cờ `editable`) |
| PUT | `/defense-assignment/{id}/defense-minutes` | `CREATE_MINUTES` / `UPDATE_MINUTES` | Lưu nháp biên bản |
| PATCH | `/defense-assignment/{id}/defense-minutes/finalize` | `UPDATE_MINUTES` | Chốt biên bản |
| POST | `/defense-assignment/{id}/completion` | `COMPLETE_DEFENSE` | Hoàn tất bảo vệ |
| GET | `/defense-revision/my?semesterId=` | `STUDENT` | Yêu cầu nộp lại của mình (banner) |
| POST (multipart) | `/defense-revision/{id}/submission` | `STUDENT` chủ đề tài | Parts `revisedReportFile` (bắt buộc), `explanationFile` (tùy chọn), param `studentNote` |
| GET | `/defense-council/{councilId}/defense-revision` | `REVIEW_DEFENSE_REVISION` / TBM / ADMIN | Kết quả bảo vệ + cột "Chỉnh sửa sau bảo vệ" (`revisionStatus = null` = Không yêu cầu) |
| GET | `/defense-revision/{id}` | `REVIEW_DEFENSE_REVISION` / TBM / ADMIN | Chi tiết + lịch sử nộp |
| PATCH | `/defense-revision/{id}/review` | `REVIEW_DEFENSE_REVISION` | Body `{decision: APPROVED \| RETURNED, reviewNote}` |

Mọi API trả `APIResponse` (`code = 1000`); API ghi trả `message` tiếng Việt.

---

## 6. Pha 1c – Bảng điểm realtime (WebSocket STOMP)

- Thêm `spring-boot-starter-websocket`; cấu hình ở `configuration/websocket/`:
  - `WebSocketConfig`: endpoint `/ws` (origin như CORS), simple broker `/topic`, `/queue`, user prefix `/user`.
  - `AccessTokenHandshakeInterceptor`: chép cookie `access_token` vào session attributes lúc handshake.
  - `WebSocketAuthChannelInterceptor`:
    - `CONNECT`: đọc `Authorization: Bearer` hoặc cookie, decode bằng `CustomJwtDecoder` (có blacklist), Principal = `account.id`. Sai / hết hạn → ERROR frame.
    - `SUBSCRIBE`: chỉ cho `/topic/defense-score/{id}` (FULL hoặc LIMITED) và `/user/queue/defense-score/{id}` (chỉ FULL); quyền kiểm tra bằng `DefenseScoreBoardService.resolveAccess` (đặt tạm SecurityContext).
    - `SEND`: từ chối (nhập điểm vẫn qua REST).
- `SecurityConfiguration`: `permitAll` cho `/ws`, `/ws/**` và `BearerTokenResolver` bỏ qua `/ws` (tránh 401 khi cookie hết hạn trước khi tới STOMP).
- Phát sự kiện: `EvaluationSheetService.saveSheet` publish `EvaluationSheetChangedEvent(topicId, type)`; `DefenseEventListener` nghe `AFTER_COMMIT` → `DefenseScoreBoardService.broadcastByTopicId` (transaction `REQUIRES_NEW` readOnly) gửi:
  - topic chung: bản ẩn điểm theo quy tắc Ủy viên (đủ 5/5 phiếu HĐ thì hiện toàn bộ);
  - `/user/queue/...`: bản đầy đủ cho từng user đang subscribe kênh riêng.
- Payload `DefenseScoreBoardResponse` theo mẫu inter_3.md, bổ sung: `defenseStatus`, `allInvalidGroup`, `scoreHidden`, và trên mỗi dòng `invalidStep` (Bước 1/2/3), `mine`. `version` tăng dần theo từng SV (giữ trong bộ nhớ).
- **Lưu ý:**
  - Simple broker chỉ đúng khi BE chạy 1 instance.
  - Trên topic chung Ủy viên không thấy cả điểm của chính mình; điểm của mình xem qua REST GET hoặc form chấm.
  - Token không được kiểm tra lại sau khi đã CONNECT.

Luồng FE đề xuất: mở màn → `GET /defense-score/{id}` → kết nối `/ws` → subscribe topic (và `/user/queue/...` nếu là CT/TK/TBM/ADMIN) → bỏ qua bản tin có `version` nhỏ hơn bản đang giữ; mất kết nối thì gọi lại GET rồi subscribe lại.

---

## 7. Pha 3b – Thông báo & job

Thông báo gửi **sau commit** (`DefenseEventListener` `AFTER_COMMIT` → `DefenseNotificationService`, transaction `REQUIRES_NEW`). Lỗi gửi mail chỉ log WARN (không log email), không rollback thao tác gốc.

> **Email đang TẠM DỪNG** (chức năng email sẽ phát triển sau): cờ `gpms.defense.mail-enabled` mặc định `false`
> nên hiện chỉ gửi thông báo trong hệ thống (cột "Email" ở bảng dưới chưa có hiệu lực).
> Khi chức năng email sẵn sàng, thêm `gpms.defense.mail-enabled=true` vào cấu hình là bật lại, không cần sửa code.

| Sự kiện | Người nhận | Kênh |
|---|---|---|
| Hoàn tất bảo vệ – Đạt, không sửa / Không đạt | SV, GVHD (+ đồng GVHD) | Hệ thống |
| Hoàn tất bảo vệ – phải sửa (`REQUIRED`) / TBM mới cấu hình mốc (`DEADLINE_ANNOUNCED`) | SV (hệ thống + email theo mẫu inter_3.md); GVHD (hệ thống) | Hệ thống + Email |
| Nhắc hạn D3 / D1 | SV | Hệ thống + Email |
| SV nộp bản sửa | Thư ký, GVHD | Hệ thống |
| Trả lại | SV, GVHD | Hệ thống + Email |
| Duyệt | SV, GVHD | Hệ thống |
| Quá hạn | SV, GVHD, TBM | Hệ thống + Email |

Job `configuration/schedule/DefenseRevisionSchedule` (mỗi 30 phút) → `DefenseRevisionService.processRevisionDeadlines()` với các revision `REQUIRED` / `RETURNED`:
1. Kỳ chưa cấu hình mốc → bỏ qua.
2. Hết mốc → `OVERDUE` + thông báo.
3. `deadlineNotified = false` → gửi lại thông báo có hạn nộp, bật cờ (đồng thời đánh dấu mốc nhắc hiện tại để không gửi trùng).
4. Còn `<= 1 ngày` và chưa nhắc D1 → nhắc D1; còn `<= 3 ngày` và chưa nhắc lần nào → nhắc D3.

`lastReminderType` không reset khi SV nộp lại: mỗi mốc D3 / D1 chỉ nhắc 1 lần cho cả vòng đời yêu cầu.

---

## 8. ErrorCode mới

| Mã | Key | HTTP |
|---|---|---|
| 3147 | `COUNCIL_TEMPLATE_NOT_CONFIGURED` | 409 |
| 3148 | `ADVISOR_TEMPLATE_NOT_CONFIGURED` | 409 |
| 3149 | `DEFENSE_EVALUATION_NOT_ALLOWED` | 409 |
| 3150 | `DEFENSE_MINUTES_NOT_FOUND` | 404 |
| 3151 | `DEFENSE_MINUTES_FINALIZED` | 409 |
| 3152 | `DEFENSE_MINUTES_INCOMPLETE` | 400 |
| 3153 | `DEFENSE_REVISION_FLAG_REQUIRED` | 400 |
| 3154 | `DEFENSE_REVISION_REQUIREMENT_REQUIRED` | 400 |
| 3155 | `DEFENSE_MINUTES_NOT_FINALIZED` | 409 |
| 3156 | `DEFENSE_COUNCIL_SCORE_INCOMPLETE` | 409 |
| 3157 | `DEFENSE_SCORE_INCOMPLETE` | 409 |
| 3158 | `DEFENSE_SCORE_GROUP_ALL_INVALID` | 409 |
| 3159 | `NOT_MAIN_SUPERVISOR` | 403 |
| 3160 | `ADVISOR_EVALUATION_NOT_ALLOWED` | 409 |
| 3161 | `ADVISOR_EVALUATION_DEADLINE_CLOSED` | 409 |
| 3162 | `DEFENSE_REVISION_NOT_FOUND` | 404 |
| 3163 | `DEFENSE_REVISION_SUBMIT_NOT_ALLOWED` | 409 |
| 3164 | `DEFENSE_REVISION_REVIEW_NOT_ALLOWED` | 409 |
| 3165 | `DEFENSE_REVISION_DECISION_INVALID` | 400 (cũng là key `@NotNull` của `decision`) |
| 3166 | `DEFENSE_REVISION_REVIEW_NOTE_REQUIRED` | 400 |

Lỗi file upload nộp lại báo cáo dùng lại `REPORT_FILE_EMPTY` / `REPORT_FILE_INVALID_FORMAT` / `REPORT_FILE_TOO_LARGE` (PDF/DOC/DOCX, < 10MB). Mốc thời gian dùng lỗi sẵn có của `DeadlineCheckService`.

> Lỗi có từ trước, chưa sửa: `COUNCIL_PERMISSION_DENIED` và `COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING` cùng mã 3146.

---

## 9. Danh sách file

**Tạo mới**
- `features/score_config/constant/ScoreConstants.java`, `features/score_config/event/EvaluationSheetChangedEvent.java`
- `features/defense/service/helper/`: `DefenseScoreCalculator`, `DefenseScoreSnapshot`, `DefenseScoreBoardAssembler`
- `features/defense/service/`: `DefenseEvaluationService`, `DefenseScoreSnapshotService`, `DefenseScoreBoardService`, `DefenseRevisionService`, `DefenseNotificationService` (+ `impl/`)
- `features/defense/controller/`: `DefenseEvaluationController`, `DefenseRevisionController`
- `features/defense/entity/`: `DefenseRevision`, `DefenseRevisionHistory`; `repository/`: `DefenseMinutesRepository`, `DefenseRevisionRepository`, `DefenseRevisionHistoryRepository`
- `features/defense/event/`: `DefenseCompletedEvent`, `DefenseRevisionEvent`, `DefenseEventListener`
- `features/defense/dto/`: `CouncilEvaluationRequest`, `DefenseMinutesRequest`, `DefenseRevisionReviewRequest`, `CouncilEvaluationResponse`, `DefenseMinutesResponse`, `DefenseScoreBoardResponse`, `DefenseScoreEntryResponse`, `DefenseRevisionResponse`, `DefenseRevisionHistoryResponse`, `CouncilRevisionItemResponse`
- `features/report/`: `AdvisorEvaluationService` (+ impl), `AdvisorEvaluationController`, `AdvisorEvaluationRequest`, `AdvisorEvaluationResponse`
- `configuration/websocket/`: `WebSocketConfig`, `WebSocketAuthChannelInterceptor`, `AccessTokenHandshakeInterceptor`
- `configuration/schedule/DefenseRevisionSchedule.java`
- Test: `src/test/.../features/defense/service/helper/DefenseScoreCalculatorTest.java`

**Sửa**
- `pom.xml` (websocket), `ErrorCode`, `SecurityConfiguration`
- `EvaluationSheet` (2 cột), `ThesisScore` (javadoc), `EvaluationSheetRepository`, `EvaluationSheetService` (+ impl: `updateAdvisorScore`, `updateDefenseResult`, `updateSheetValidity`, `clearSheetValidity`, publish event)
- `DefenseMinutes` (2 cột), `DefenseAssignmentRepository` (`findByIdWithTopicDetails`), `CouncilPermissionService` (hằng số permission)
- `ExaminerReviewServiceImpl` (PASS_SCORE dùng chung 5.5)
- `DB_UPDATE/data_role_permissions.txt`

---

## 10. Kiểm tra

- `.\mvnw.cmd clean compile` (JDK 17): thành công.
- Unit test chuẩn UTC (`DefenseScoreCalculatorTest`, round 1): **9/9 Passed**. File mapping: `doc/test_report/Unit_Test_Report/DefenseScoreCalculator_round1.xlsx`.

| ID | Type | Tình huống | Kỳ vọng |
|---|---|---|---|
| UTC515 | Normal | Ví dụ inter_3.md: HĐ 8,8,9,8,6 / PB 7, 5.6 / HD 8 | 6 và 5.6 bị loại; councilScore 8.3; finalScore 8.0; PASSED |
| UTC516 | Boundary | PB lệch đúng 1.5 | Không hợp lệ |
| UTC517 | Boundary | PB lệch 1.49 | Hợp lệ; finalScore 7.8 |
| UTC518 | Normal | TB HĐ 5.2 | FAILED, finalScore null |
| UTC519 | Boundary | TB HĐ 5.45 → làm tròn 5.5 | PASSED |
| UTC520 | Abnormal | Cả 2 PB bị loại | allInvalidGroup = EXAMINER |
| UTC521 | Abnormal | Cả 5 HĐ bị loại | allInvalidGroup = COUNCIL, councilScore null, PENDING |
| UTC522 | Boundary | Mới 4/5 phiếu HĐ | PENDING, không xét |
| UTC523 | Normal | GVHD lệch ≈ 2.29 | GVHD bị loại khỏi finalScore (7.7) |

- **Chưa kiểm tra end-to-end** (cần MySQL + cấu hình): REST, WebSocket (CONNECT / SUBSCRIBE / broadcast), gửi mail, job. Khi test tay nên đi theo thứ tự: chạy mục 6 file permission → GVHD chấm ADVISOR → 2 GVPB chấm (Bước 12) → xếp ca (Bước 13) → 5 thành viên chấm COUNCIL (xem bảng điểm realtime ở 2 tài khoản CT và UV) → Thư ký chốt biên bản → Hoàn tất bảo vệ → SV nộp lại → TK duyệt / trả lại.

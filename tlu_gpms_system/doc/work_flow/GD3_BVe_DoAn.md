# CHI TIẾT QUY TRÌNH & ĐẶC TẢ SERVICE: GIAI ĐOẠN 5 & GIAI ĐOẠN 6 (HỘI ĐỒNG, PHẢN BIỆN & BẢO VỆ ĐỒ ÁN)

> Tài liệu này đặc tả chi tiết mô hình dữ liệu (Entity) và luồng xử lý Service cho **Giai đoạn 5 (Bước 11–12)** và **Giai đoạn 6 (Bước 13–14)**, đồng bộ hoàn toàn với [Tong_Quan_3GDoan.md](Tong_Quan_3GDoan.md), [CauHinhRubikDiem.md](../screen/CauHinhRubikDiem.md) và [Project_Context.md](../Project_Context.md).

---

## I. QUY TẮC CỐT LÕI & QUYỀN HẠN TRONG GIAI ĐOẠN 5 – 6

1. **Phân quyền theo Ngành & theo từng Hội đồng:**
   * **Trưởng ngành (`HEAD_OF_MAJOR`):** Quản lý toàn bộ trong phạm vi ngành phụ trách (`MajorScopeResolver`): tạo Hội đồng, lập lịch bảo vệ dự kiến, phân công thành viên, gán sinh viên cùng ngành vào Hội đồng và công bố Hội đồng (BR-09).
   * **Chủ tịch (`CHAIRPERSON`) & Thư ký (`SECRETARY`):** Quyền gắn **động theo từng Hội đồng** qua bảng `defense_council_member`, không dựa vào role tĩnh toàn hệ thống. Chủ tịch/Thư ký của Hội đồng nào chỉ thao tác được với sinh viên thuộc **đúng Hội đồng đó** (phân công 2 GVPB theo BR-06, xếp/đổi lịch ca bảo vệ theo BR-10, bấm hoàn tất bảo vệ). Riêng **Thư ký** là người ghi và chốt biên bản bảo vệ.
   * **Giảng viên hướng dẫn làm thành viên Hội đồng:** GVHD (chính hoặc phụ) **được phép** nằm trong Hội đồng có chứa sinh viên mình hướng dẫn. Khi bảo vệ, cả 5 thành viên (bao gồm GVHD) đều chấm phiếu `COUNCIL` độc lập; riêng ở bước phân công Phản biện vẫn cấm chọn GVHD chính & phụ (BR-06).
2. **Đủ 5 thành viên & Đủ 5/5 phiếu Hội đồng:**
   * Khi TBM bấm **Công bố Hội đồng** (`DRAFT` $\rightarrow$ `PUBLISHED`), Hội đồng **bắt buộc phải có đủ đúng 5 thành viên**: `1 Chủ tịch + 1 Thư ký + 3 Ủy viên`.
   * Nhờ đủ 5 người, ngay cả khi GVHD chính và đồng GVHD đều có mặt trong Hội đồng, vẫn luôn còn ít nhất 3 thành viên khác để chọn đủ **2 Giảng viên phản biện**.
   * Điểm Hội đồng (`council_score`) và Điểm tổng kết (`final_score`) trong `thesis_score` **chỉ được tính khi có đủ 5/5 phiếu Hội đồng ở trạng thái `SUBMITTED`** (cùng 1 phiếu `ADVISOR` và 2 phiếu `EXAMINER`).
3. **Mốc thời gian mở chấm điểm (`DeadlineType`):**
   * Chấm Hướng dẫn (`ADVISOR`): kiểm soát theo `DeadlineType.ADVISOR_GRADING`.
   * Chấm Phản biện (`EXAMINER`): kiểm soát theo `DeadlineType.EXAMINER_GRADING`.
   * Chấm Hội đồng (`COUNCIL`): kiểm soát theo `DeadlineType.DEFENSE_SESSION`.
   *(Chi tiết cơ chế chấm điểm xem tại [CauHinhRubikDiem.md](../screen/CauHinhRubikDiem.md)).*
4. **Tái sử dụng module chấm điểm (`score_config`):**
   * Module `defense` **không** tạo lại bảng điểm. Toàn bộ điểm phản biện (`EXAMINER`) và điểm Hội đồng (`COUNCIL`) lưu ở `evaluation_sheet` + `evaluation_detail`, tổng hợp tự động vào `thesis_score`.

---

---

## PHẦN 6: GIAI ĐOẠN 5 - THÀNH LẬP HỘI ĐỒNG & PHẢN BIỆN ĐỒ ÁN

### Bước 11: Thành lập Hội đồng & Lập lịch bảo vệ (Trưởng ngành)

#### Pha 1: TBM tạo Hội đồng & Lập lịch bảo vệ (`createDefenseCouncil`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `semesterId`, `majorId`, `code`, `name`, `location`, `defenseStartTime`, `defenseEndTime`, `description`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Kiểm tra quyền phạm vi ngành qua `MajorScopeResolver.requireAllows(major)`.
     * Kiểm tra `semester` tồn tại và đang `ONGOING`.
     * Kiểm tra không trùng `code` trong cùng học kỳ (`!existsBySemesterIdAndCode`).
     * Nếu nhập `defenseStartTime` và `defenseEndTime`: phải thỏa `defenseStartTime < defenseEndTime` (và nằm trong khoảng thời gian của `DeadlineType.DEFENSE_SESSION` nếu kỳ đã thiết lập mốc này).
  2. **Thực thi:** Tạo `DefenseCouncil` với `status = CouncilStatus.DRAFT`, `createdBy = currentAccount`.

#### Pha 2: TBM phân công / điều chỉnh Thành viên Hội đồng (`addCouncilMember` / `removeCouncilMember`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `councilId`, `teacherId`, `role` (`CHAIRPERSON` / `SECRETARY` / `COUNCIL_MEMBER`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Kiểm tra quyền ngành trên `council.major`.
     * Khóa bản ghi `DefenseCouncil` (tránh 2 request thêm vượt quá 5 thành viên).
     * Kiểm tra `teacher` hợp lệ (tài khoản đang hoạt động).
     * Kiểm tra giảng viên chưa có mặt trong Hội đồng này (`UK(council_id, teacher_id)`).
     * **Quy tắc BR-09:** Tổng thành viên không vượt quá 5; tối đa **1 `CHAIRPERSON`**, **1 `SECRETARY`**, **3 `COUNCIL_MEMBER`**.
     * Nếu Hội đồng đang `PUBLISHED`: chỉ cho phép **thay thế thành viên** (giữ nguyên sĩ số đúng 5 người), và **chặn thay thế** người cũ nếu người cũ đã được gán làm GVPB (`ExaminerAssignment`) hoặc đã có phiếu chấm `COUNCIL` cho bất kỳ SV nào trong Hội đồng.
  2. **Thực thi:** Lưu / cập nhật `DefenseCouncilMember`.

#### Pha 3: TBM gán Danh sách Sinh viên vào Hội đồng (`assignTopicsToCouncil`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `councilId`, `topicIds` (`List<UUID>`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Kiểm tra quyền ngành trên `council.major`.
     * Kiểm tra `council.status` là `DRAFT` hoặc `PUBLISHED`.
     * Với từng `ThesisTopic`:
       * Thuộc đúng `council.semester` và ngành của sinh viên thuộc đúng `council.major`.
       * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
       * Sinh viên **chưa được gán** vào Hội đồng nào khác (`!existsByThesisTopicId`).
     * **Lưu ý GVHD:** Cho phép gán sinh viên vào Hội đồng có mặt GVHD chính hoặc đồng GVHD của sinh viên đó.
  2. **Thực thi:** Tạo `DefenseAssignment` cho từng đề tài với `defenseStatus = DefenseStatus.ASSIGNED_TO_COUNCIL`, `assignedBy = currentAccount`, `assignedAt = now()`. Giữ nguyên `thesis_topic.currentStage = STAGE_4_REPORT_APPROVED`.
* *(TBM được phép gỡ sinh viên khỏi Hội đồng nếu `defenseStatus == ASSIGNED_TO_COUNCIL` và chưa có `ExaminerAssignment` / phiếu chấm `EXAMINER`).*

#### Pha 4: TBM Công bố Hội đồng (`publishCouncil`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `councilId`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * `council.status == CouncilStatus.DRAFT`.
     * **Bắt buộc đủ đúng 5 thành viên:** Đếm chính xác trong `defense_council_member`:
       * `count(CHAIRPERSON) == 1`
       * `count(SECRETARY) == 1`
       * `count(COUNCIL_MEMBER) == 3`
     * Lịch bảo vệ tổng thể của Hội đồng (`location`, `defenseStartTime`, `defenseEndTime`) đã được điền đầy đủ.
     * *(Khuyến nghị)* Hội đồng có ít nhất 1 sinh viên được gán.
  2. **Thực thi:**
     * Cập nhật `council.status = CouncilStatus.PUBLISHED`, `council.publishedAt = now()`.
     * Gửi thông báo (BR-08) đến toàn bộ 5 thành viên Hội đồng và các sinh viên thuộc Hội đồng.

---

### Bước 12: Phân công Giảng viên phản biện & Chấm điểm phản biện

#### Pha 1: Chủ tịch / Thư ký phân công 2 Giảng viên phản biện & Lịch phản biện (`assignExaminers`)
* **Actor:** Chủ tịch (`CHAIRPERSON`) hoặc Thư ký (`SECRETARY`) của Hội đồng.
* **Input:** `defenseAssignmentId`, danh sách 2 suất phân công (`councilMemberId`, `examinerOrder` = 1 và 2, `reviewTime`, `reviewLocation`) và tùy chọn cập nhật `reviewStartTime`/`reviewEndTime` trên `DefenseCouncil`.
* **Luồng xử lý trong Service:**
  1. **Validate quyền hạn (BR-06):**
     * Kiểm tra giảng viên đăng nhập phải đang giữ vai trò `CHAIRPERSON` hoặc `SECRETARY` trong bảng `defense_council_member` của **đúng `defenseAssignment.council`**.
  2. **Validate điều kiện:**
     * `council.status == CouncilStatus.PUBLISHED`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
     * `defenseAssignment.defenseStatus == ASSIGNED_TO_COUNCIL`.
     * Phải chọn đủ **2 thành viên khác nhau** (`member1 != member2`) cùng thuộc `defenseAssignment.council`.
     * **Quy tắc BR-06:** Cả 2 thành viên được chọn **không được trùng với GVHD chính và đồng GVHD** (`teacherId != topic.lecturer.id` và `teacherId != topic.coLecturer.id` nếu có).
     * Nếu thay đổi GVPB đã phân công trước đó: **chặn thay thế** nếu giảng viên đó đã nộp phiếu chấm `EXAMINER` (`EvaluationSheet.status == SUBMITTED`); nếu đang `DRAFT` thì xóa/hủy phiếu nháp cũ trước khi đổi.
  3. **Thực thi:**
     * Lưu 2 bản ghi `ExaminerAssignment` (`examinerOrder = 1`, `examinerOrder = 2`).
     * Gửi thông báo cho 2 GVPB và sinh viên.

#### Pha 2: Giảng viên phản biện chấm điểm (`score_config` — `EvaluationType.EXAMINER`)
* **Actor:** 2 Giảng viên phản biện được phân công.
* **Luồng xử lý kết hợp giữa `score_config` và `defense`:**
  1. **Validate khi mở phiếu & nộp phiếu:**
     * Tồn tại bản ghi `ExaminerAssignment` khớp `thesisTopic` và `currentTeacher`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
     * Thời điểm hiện tại nằm trong thời gian chấm của mốc **`DeadlineType.EXAMINER_GRADING`** của học kỳ (`isOpen`).
     * Thực hiện chấm điểm từng tiêu chí (0–10, 1 chữ số thập phân), nhập nhận xét và nộp phiếu `SUBMITTED` theo đúng đặc tả tại [CauHinhRubikDiem.md](../screen/CauHinhRubikDiem.md).

#### Pha 3: Tự động xét kết quả khi đủ 2 phiếu Phản biện đã nộp
* **Trigger:** Ngay khi phiếu `EXAMINER` **thứ 2** chuyển sang `SUBMITTED` trong cùng transaction nộp phiếu:
  1. Tính `examinerScore = round1((totalScore_1 + totalScore_2) / 2)` (làm tròn `HALF_UP` 1 chữ số) và lưu vào `thesis_score.examiner_score`.
  2. **Rẽ nhánh kết quả (trên điểm đã làm tròn):**
     * 👉 **Nếu ĐẠT (`examinerScore >= 5.0`):**
       * `thesisScore.examinerPassed = true`.
       * `thesisTopic.currentStage = STAGE_5_REVIEW_PASSED` (Mở quyền Giai đoạn 6).
       * `defenseAssignment.defenseStatus = DefenseStatus.READY_FOR_DEFENSE`.
       * Gửi thông báo chúc mừng sinh viên đủ điều kiện bảo vệ và báo Chủ tịch/Thư ký xếp ca.
     * 👉 **Nếu KHÔNG ĐẠT (`examinerScore < 5.0`):**
       * `thesisScore.examinerPassed = false`.
       * `defenseAssignment.defenseStatus = DefenseStatus.FAILED_REVIEW`.
       * `thesisTopic.status = TopicStatus.DISQUALIFIED`.
       * `thesisTopic.disqualificationReason = "Không đạt yêu cầu phản biện (điểm trung bình < 5.0)"`.
       * Gửi thông báo dừng đồ án cho sinh viên và GVHD.

---

## PHẦN 7: GIAI ĐOẠN 6 - BẢO VỆ TRƯỚC HỘI ĐỒNG & TỔNG KẾT

### Bước 13: Đổi lịch bảo vệ & Xếp ca bảo vệ cho sinh viên

#### Pha 1: Chủ tịch / Thư ký đổi lịch bảo vệ tổng thể của Hội đồng (`updateCouncilSchedule` — BR-10)
* **Actor:** Chủ tịch hoặc Thư ký của Hội đồng.
* **Input:** `councilId`, `newDefenseStartTime`, `newDefenseEndTime`, `newLocation`.
* **Luồng xử lý trong Service:**
  1. **Validate:** Đúng `CHAIRPERSON` hoặc `SECRETARY` của `council`; `council.status == PUBLISHED`; `newDefenseStartTime < newDefenseEndTime` (và hợp lệ với mốc `DEFENSE_SESSION` nếu có).
  2. **Thực thi:** Cập nhật lịch bảo vệ và địa điểm trên `DefenseCouncil`, gửi thông báo cập nhật lịch tới toàn bộ thành viên Hội đồng và sinh viên trong Hội đồng.

#### Pha 2: Chủ tịch / Thư ký xếp hoặc đổi ca bảo vệ riêng cho sinh viên (`scheduleDefenseSlot`)
* **Actor:** Chủ tịch hoặc Thư ký của Hội đồng.
* **Input:** `defenseAssignmentId`, `slotOrder`, `defenseStartTime`, `defenseEndTime`, `room` (tùy chọn; mặc định kế thừa `council.location`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Đúng `CHAIRPERSON` hoặc `SECRETARY` của `defenseAssignment.council`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage >= STAGE_5_REVIEW_PASSED`.
     * `defenseAssignment.defenseStatus` là `READY_FOR_DEFENSE` hoặc `SCHEDULED` (chặn xếp ca cho SV `FAILED_REVIEW` hoặc đã `COMPLETED`).
     * `defenseStartTime < defenseEndTime`. Kiểm tra khung giờ ca mới **không bị chồng lấn** với ca của sinh viên khác trong cùng Hội đồng và không trùng `slotOrder`.
  2. **Thực thi:**
     * Cập nhật `slotOrder`, `defenseStartTime`, `defenseEndTime`, `room`, `scheduledBy = currentTeacher`, `scheduledAt = now()`.
     * Cập nhật `defenseAssignment.defenseStatus = DefenseStatus.SCHEDULED`.
     * Gửi thông báo lịch ca bảo vệ cho sinh viên và thành viên Hội đồng.

---

### Bước 14: Bảo vệ, Ghi biên bản, Chấm điểm Hội đồng & Hoàn tất bảo vệ

#### Pha 1: Thư ký ghi và chốt Biên bản bảo vệ (`saveDefenseMinutes` / `finalizeDefenseMinutes`)
* **Actor:** Thư ký (`SECRETARY`) của Hội đồng.
* **Input:** `defenseAssignmentId`, `presentationSummary`, `qaContent`, `councilConclusion`, `minutesFile` (URL file nếu đính kèm).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập phải giữ vai trò **`SECRETARY`** trong `defense_council_member` của đúng `defenseAssignment.council` (Chủ tịch hoặc Ủy viên không ghi thay Thư ký).
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_5_REVIEW_PASSED`.
     * `defenseAssignment.defenseStatus == SCHEDULED` (hoặc `READY_FOR_DEFENSE`).
     * Nếu biên bản đã `FINALIZED` thì chặn chỉnh sửa.
  2. **Thực thi:**
     * Tạo mới hoặc cập nhật `DefenseMinutes` (`status = DRAFT`).
     * Khi Thư ký bấm **Chốt biên bản**: kiểm tra các nội dung bắt buộc (`presentationSummary`, `qaContent`, `councilConclusion`) không trống $\rightarrow$ chuyển `status = DefenseMinutesStatus.FINALIZED`, `finalizedAt = now()`.

#### Pha 2: 5 Thành viên Hội đồng chấm điểm (`score_config` — `EvaluationType.COUNCIL`)
* **Actor:** Toàn bộ **5 thành viên Hội đồng** (Chủ tịch, Thư ký, 3 Ủy viên — bao gồm cả GVHD nếu có mặt trong Hội đồng).
* **Luồng xử lý kết hợp giữa `score_config` và `defense`:**
  1. **Validate khi mở & nộp phiếu:**
     * Tồn tại bản ghi `DefenseCouncilMember` khớp `currentTeacher` và `defenseAssignment.council`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_5_REVIEW_PASSED`.
     * Thời điểm hiện tại nằm trong thời gian mở chấm của mốc **`DeadlineType.DEFENSE_SESSION`**.
  2. **Tính điểm trên `ThesisScore` khi nộp phiếu `COUNCIL`:**
     * Hệ thống đếm số phiếu `COUNCIL` trạng thái `SUBMITTED` của đề tài đó.
     * Nếu **chưa đủ 5/5 phiếu**: `thesisScore.councilScore` và `thesisScore.finalScore` giữ `null` (*"Chưa có điểm"*).
     * Khi **đủ 5/5 phiếu `COUNCIL` đã `SUBMITTED`**:
       * Tính `councilScore = round1(sum(5 phiếu) / 5)`.
       * Nếu đã có đủ `advisorScore != null` và `examinerScore != null`: tính `finalScore = round1((advisorScore + examinerScore + councilScore) / 3)`.

#### Pha 3: Chủ tịch / Thư ký bấm nút "Hoàn tất bảo vệ" (`completeDefense`)
* **Actor:** Chủ tịch (`CHAIRPERSON`) hoặc Thư ký (`SECRETARY`) của Hội đồng.
* **Input:** `defenseAssignmentId`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện nghiêm ngặt:**
     * Giảng viên đăng nhập phải là `CHAIRPERSON` hoặc `SECRETARY` của `defenseAssignment.council`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_5_REVIEW_PASSED`.
     * `defenseAssignment.defenseStatus != DefenseStatus.COMPLETED` và `!= FAILED_REVIEW`.
     * **Điều kiện điểm (đủ 5/5 phiếu Hội đồng & đủ 3 đầu điểm):**
       * Số phiếu `EvaluationSheet (type = COUNCIL, status = SUBMITTED)` của đề tài **đúng bằng 5**.
       * Trong `ThesisScore`: `advisorScore != null`, `examinerScore != null`, `councilScore != null`, `finalScore != null`.
     * **Điều kiện biên bản:** Tồn tại `DefenseMinutes` của ca bảo vệ này và đang ở trạng thái **`FINALIZED`**.
  2. **Thực thi (1 Transaction):**
     * Cập nhật `DefenseAssignment`:
       * `defenseStatus = DefenseStatus.COMPLETED`.
       * `completedBy = currentTeacher`, `completedAt = now()`.
     * Cập nhật `ThesisTopic`:
       * 👉 `currentStage = ThesisStage.STAGE_6_DEFENSE_COMPLETED`.
       * 👉 `status = TopicStatus.COMPLETED`.
     * Kiểm tra Hội đồng: nếu 100% `DefenseAssignment` trong Hội đồng đều ở trạng thái `COMPLETED` hoặc `FAILED_REVIEW`, cập nhật `council.status = CouncilStatus.COMPLETED`.
     * Gửi thông báo hoàn thành đồ án & kết quả điểm tổng kết đến sinh viên và GVHD.

#### Pha 4: Kết thúc học kỳ
* Khi toàn bộ đề tài trong học kỳ đã hoàn tất hoặc bị đình chỉ và hết thời gian học kỳ, hệ thống / Admin / TBM đóng học kỳ $\rightarrow$ `semester.status = SemesterStatus.COMPLETED`. TBM xuất báo cáo thống kê kết quả đồ án từ bảng `thesis_score`.

---

## IV. BẢNG TỔNG KẾT CHUYỂN TRẠNG THÁI (GIAI ĐOẠN 5 – 6)

| Bước | Hành động | Bảng tác động | Trạng thái trên `defense_*` | Trạng thái trên `thesis_topic` / `thesis_score` |
| :---: | :--- | :--- | :--- | :--- |
| **11** | TBM tạo HĐ, gán 5 TV & gán SV, Công bố HĐ | `defense_council`<br>`defense_council_member`<br>`defense_assignment` | `Council`: `DRAFT` $\rightarrow$ `PUBLISHED` (khi đủ 5 TV)<br>`Assignment`: `ASSIGNED_TO_COUNCIL` | Giữ `STAGE_4_REPORT_APPROVED`, `IN_PROGRESS` |
| **12** | Chủ tịch/Thư ký phân công 2 GVPB & lịch PB | `examiner_assignment` | Tạo 2 bản ghi (`order = 1, 2`) thuộc `council_member`, khác GVHD chính & phụ | Giữ `STAGE_4_REPORT_APPROVED`, `IN_PROGRESS` |
| **12** | 2 GVPB chấm & nộp đủ 2 phiếu `EXAMINER` ($\ge 5.0$) | `evaluation_sheet`<br>`thesis_score`<br>`defense_assignment`<br>`thesis_topic` | `Assignment`: `READY_FOR_DEFENSE` | `examinerPassed = true`<br>👉 Nhảy mốc: **`STAGE_5_REVIEW_PASSED`** |
| **12** | 2 GVPB chấm & nộp đủ 2 phiếu `EXAMINER` ($< 5.0$) | `evaluation_sheet`<br>`thesis_score`<br>`defense_assignment`<br>`thesis_topic` | `Assignment`: `FAILED_REVIEW` | `examinerPassed = false`<br>👉 **`status = DISQUALIFIED`** |
| **13** | Chủ tịch/Thư ký đổi lịch / xếp ca bảo vệ | `defense_council`<br>`defense_assignment` | `Assignment`: `SCHEDULED` (có `slotOrder`, giờ, phòng) | Giữ `STAGE_5_REVIEW_PASSED`, `IN_PROGRESS` |
| **14** | Thư ký ghi & chốt biên bản bảo vệ | `defense_minutes` | `Minutes`: `DRAFT` $\rightarrow$ `FINALIZED` | Giữ `STAGE_5_REVIEW_PASSED`, `IN_PROGRESS` |
| **14** | 5 TVHĐ chấm & nộp đủ 5/5 phiếu `COUNCIL` | `evaluation_sheet`<br>`thesis_score` | Chờ Chủ tịch/Thư ký xác nhận | Khi đủ 5/5 HĐ (+ 1 HD + 2 PB): tính `councilScore` và `finalScore` |
| **14** | Chủ tịch/Thư ký bấm **"Hoàn tất bảo vệ"** | `defense_assignment`<br>`thesis_topic`<br>`defense_council` | `Assignment`: `COMPLETED` (lưu `completedBy`, `completedAt`)<br>`Council`: `COMPLETED` (nếu xong hết SV) | 👉 **`STAGE_6_DEFENSE_COMPLETED`**<br>👉 **`status = COMPLETED`** |

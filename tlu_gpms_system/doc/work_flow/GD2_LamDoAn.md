# Giai đoạn 2, 3, 4: Chốt tên đề tài, Nộp đề cương & Nộp báo cáo Final

Tài liệu gồm các phần:
* Quy tắc chung: Hạn nộp và hạn chấm (áp dụng cho GĐ 2, GĐ 3, GĐ 4)
* Quy tắc chung: Validate file tài liệu tải lên (áp dụng cho GĐ 3, GĐ 4)
* Nghiệp vụ TBM tạo và gia hạn Deadline
* Phần 3: Giai đoạn 2 - Chốt tên đề tài chính thức
* Phần 4: Giai đoạn 3 - Nộp & Thẩm định đề cương
* Phần 5: Giai đoạn 4 - Thực hiện đồ án & Nộp báo cáo Final

---

## QUY TẮC CHUNG: HẠN NỘP VÀ HẠN CHẤM (áp dụng cho GĐ 2, GĐ 3, GĐ 4)

* Mỗi Deadline `TOPIC_CONFIRMATION`, `OUTLINE_SUBMISSION`, `REPORT_SUBMISSION` có 2 mốc:
  * `end_date`: hạn sinh viên gửi tên / nộp bài.
  * `grading_end_date`: hạn GV xác nhận tên / chấm bài (`grading_end_date >= end_date`).
* **Thời gian nộp (`now <= end_date`):**
  * Sinh viên được gửi / nộp lại theo quy tắc của từng giai đoạn.
  * GV được duyệt `APPROVED` hoặc yêu cầu sửa `REQUEST_CHANGES` (GĐ 2: xác nhận hoặc từ chối tên, sinh viên gửi lại tên khác).
* **Thời gian chấm (`end_date < now <= grading_end_date`):**
  * Sinh viên **không được** gửi / nộp lại.
  * GV chỉ xử lý các bản đang `PENDING` và chỉ được chọn **ĐẠT (`APPROVED`)** hoặc **KHÔNG ĐẠT (`REJECTED`)**, không được chọn `REQUEST_CHANGES` (vì sinh viên không còn quyền nộp lại).
  * Chọn KHÔNG ĐẠT thì áp dụng hậu quả ngay: GĐ 3, GĐ 4 chuyển `thesis_topic.status = DISQUALIFIED`; GĐ 2 áp dụng quy tắc "không có tên được xác nhận" (dùng tên dự kiến ở đơn đăng ký, không có thì `DISQUALIFIED`).
* **Sau `grading_end_date`:** GV không xác nhận / chấm được nữa. Nếu còn bản `PENDING`, TBM **bắt buộc** lùi `grading_end_date` (không lùi `end_date`, sinh viên vẫn không được nộp lại) để GV xử lý nốt.
* **Job quét khi hết `end_date`:** chỉ xử lý các đề tài vi phạm (không nộp, hoặc đang `REQUEST_CHANGES`). Bản `PENDING` Job bỏ qua, để GV xử lý trong thời gian chấm.
* Ở GĐ 2, quy tắc này chỉ áp dụng cho lần chốt tên đầu tiên. Yêu cầu đổi tên (mục 2 Bước 7) không gắn với Deadline.

---

## QUY TẮC CHUNG: VALIDATE FILE TÀI LIỆU TẢI LÊN (áp dụng cho GĐ 3, GĐ 4)

* Áp dụng bắt buộc tại Backend (trước khi upload lên Cloudinary) cho **4 loại file tài liệu**:
  1. **Đề cương sinh viên** (`ThesisOutline` – `submitOutline`)
  2. **Phiếu theo dõi tiến độ sinh viên** (`ThesisProgressReport` – `submitProgressReport`)
  3. **Báo cáo Final** (`ThesisFinalReport` – `submitFinalReport`)
  4. **Báo cáo check trùng / đạo văn PDF** (`plagiarismFile` – `reviewFinalReport`, khi có đính kèm)

| Tiêu chí validate | Quy định bắt buộc |
| :--- | :--- |
| **Tính rỗng / tên file** | File không được rỗng (`file != null && !file.isEmpty()`), có tên file gốc hợp lệ. |
| **Định dạng cho phép** | Chỉ nhận file Word (**`.doc`**, **`.docx`**) và **`.pdf`** *(kiểm tra phần mở rộng hợp lệ, không chấp nhận Excel, ảnh, file nén...)*. |
| **Dung lượng tối đa** | **Nhỏ hơn 10 MB** (`file.getSize() < 10 * 1024 * 1024` bytes, phù hợp giới hạn lưu trữ Cloudinary). |

---

## NGHIỆP VỤ TBM TẠO VÀ GIA HẠN DEADLINE (GĐ 2, GĐ 3, GĐ 4)

* **Actor:** Trưởng bộ môn.
* **Bảng tác động:** `deadline`, `thesis_outline` (gán `deadline_id` khi tạo hạn GĐ 3).
* **Nguyên tắc chung:**
  * Hệ thống không tạo sẵn các hạn này khi tạo học kỳ (Bước 1 chỉ tạo `ADVISOR_REGISTRATION`). TBM tạo hạn ở đầu mỗi giai đoạn.
  * Mỗi học kỳ chỉ có **1 Deadline** cho mỗi loại `TOPIC_CONFIRMATION`, `OUTLINE_SUBMISSION`, `REPORT_SUBMISSION`. Gia hạn là sửa chính bản ghi đó, không tạo bản ghi mới.

### Pha 1: TBM tạo Deadline (`createStageDeadline`)
* **Input:** `semesterId`, `type` (`TOPIC_CONFIRMATION` / `OUTLINE_SUBMISSION` / `REPORT_SUBMISSION`), `name`, `description`, `startDate`, `endDate`, `gradingEndDate`.
* **Luồng xử lý trong Service:**
  1. **Validate chung:**
     * `type` thuộc 3 loại trên (không tạo `ADVISOR_REGISTRATION` qua chức năng này).
     * Học kỳ chưa có Deadline cùng `type`.
     * `startDate < endDate <= gradingEndDate`, và `endDate > now`.
  2. **Validate theo loại:**
     * **`TOPIC_CONFIRMATION`:** Khuyến nghị tạo sau khi hết hạn đăng ký GVHD (`ADVISOR_REGISTRATION`) và TBM đã gán đủ GVHD cho sinh viên. Hệ thống **không chặn** nếu TBM tạo sớm hơn.
     * **`OUTLINE_SUBMISSION`:** Chặn nếu GĐ 2 chưa khép lại, nếu `startDate` không sau `gradingEndDate` của `TOPIC_CONFIRMATION`, hoặc nếu còn đề tài đủ điều kiện chưa được phân công GV nhận xét (chi tiết ở GĐ 3 Pha 1).
     * **`REPORT_SUBMISSION`:** Chặn nếu GĐ 3 chưa khép lại, tức chưa hết `gradingEndDate` của `OUTLINE_SUBMISSION` hoặc còn đề cương ở `PENDING` (cùng nguyên tắc với GĐ 3); `startDate` phải sau `gradingEndDate` của `OUTLINE_SUBMISSION`.
  3. **Thực thi:**
     * Tạo bản ghi `deadline` với `isActive = true`.
     * Riêng `OUTLINE_SUBMISSION`: gán Deadline này vào `ThesisOutline.deadline` của mọi đề tài đủ điều kiện (`status == IN_PROGRESS`, `currentStage == STAGE_2_TOPIC_CONFIRMED`).
     * Gửi thông báo cho sinh viên và GV liên quan.

### Pha 2: TBM gia hạn Deadline (`extendStageDeadline`)
* **Input:** `deadlineId`, `newEndDate` (tùy chọn), `newGradingEndDate` (tùy chọn), `name`, `description` (tùy chọn).
* **Luồng xử lý trong Service:**
  1. **Validate chung:**
     * Deadline thuộc 3 loại trên.
     * Chặn nếu Deadline của giai đoạn kế tiếp đã được tạo (giai đoạn này đã khép lại). Thứ tự: `TOPIC_CONFIRMATION` → `OUTLINE_SUBMISSION` → `REPORT_SUBMISSION`.
     * Chỉ được **lùi** mốc (mốc mới muộn hơn mốc cũ), không được rút ngắn.
  2. **Lùi hạn nộp `endDate` (kéo dài thời gian nộp cho sinh viên):**
     * Chỉ được khi **chưa hết hạn nộp** (`now <= endDate` hiện tại). Khi đã qua `endDate`, Job đã xử lý vi phạm, nên `endDate` bị khóa.
     * `newEndDate > endDate`. Nếu `gradingEndDate < newEndDate` thì hệ thống tự đặt `gradingEndDate = newEndDate`.
  3. **Lùi hạn chấm `gradingEndDate` (gia hạn cho GV chấm):**
     * Được phép cả khi đã quá `gradingEndDate` cũ. Đây là thao tác TBM bắt buộc làm khi còn bản `PENDING` (Quy tắc chung).
     * `newGradingEndDate > gradingEndDate`, `newGradingEndDate > now` và `newGradingEndDate >= endDate`.
     * Không ảnh hưởng `endDate`: sinh viên vẫn không được nộp lại.
  4. **Khác:** `startDate` chỉ được sửa khi chưa tới thời điểm bắt đầu (`now < startDate`). Không được đổi `type`, `semester`.
  5. **Thực thi:** Cập nhật Deadline (`updatedAt` tự cập nhật), gửi thông báo cho sinh viên và GV liên quan về mốc mới.

### Cách các thao tác GĐ 2–4 tìm Deadline
* **GĐ 2 (chốt tên):** `topic_title_history` không có khóa ngoại tới Deadline. Tìm Deadline theo học kỳ của đề tài và `type = TOPIC_CONFIRMATION`. Chưa có Deadline thì chặn gửi tên và xác nhận tên.
* **GĐ 3 (đề cương):** Dùng `ThesisOutline.deadline` (đã gán khi tạo Deadline ở Pha 1).
* **GĐ 4 (báo cáo):** Khi tạo bản ghi `ThesisFinalReport` lần đầu (sinh viên nộp lần đầu), gán `ThesisFinalReport.deadline` = Deadline `REPORT_SUBMISSION` của học kỳ. Chưa có Deadline thì chặn nộp. Job GĐ 4 quét từ `thesis_topic` (vì đề tài không nộp sẽ không có bản ghi `ThesisFinalReport`).

---

## PHẦN 3: GIAI ĐOẠN 2 - CHỐT TÊN ĐỀ TÀI CHÍNH THỨC

### Bước 7: Sinh viên và GVHD làm việc để chốt tên đề tài
* **Actor:** Sinh viên & GVHD.
* **Bảng tác động:** `thesis_topic`, `topic_title_history`.

#### 1. Thao tác chốt tên đề tài chính thức (Lần đầu)
* **Điều kiện tiên quyết:**
  * `thesis_topic.status == IN_PROGRESS`.
  * `thesis_topic.current_stage == STAGE_1_ADVISOR_ASSIGNED`.
  * Đề tài chưa có tên chính thức (`thesis_topic.name == null`).
  * Kiểm tra không có yêu cầu nào khác của đề tài này đang ở trạng thái `PENDING` trong `topic_title_history` (chống gửi trùng lặp).
* **Quy trình:**
  1. Sinh viên chỉ nhập tên đề tài chính thức (không nhập mô tả, vì `thesis_topic` không còn field `description`) trước hạn chốt tên (Deadline `TOPIC_CONFIRMATION`, `now <= deadline.endDate`). Tên chờ xác nhận được lưu vào `topic_title_history`, `thesis_topic.name` chưa đổi:
     * `old_name`: `thesis_topic.name` (`null` vì đề tài chưa có tên chính thức).
     * `new_name`: Tên sinh viên nhập.
     * `status`: `PENDING`, `requested_at` = `LocalDateTime.now()`.
  2. GVHD của đề tài xác nhận hoặc từ chối giống Pha 2 ở mục 2 bên dưới, nhưng phải trong hạn chấm (`now <= deadline.gradingEndDate`). Chỉ sau khi GVHD xác nhận, tên đề tài mới được chốt.
     * Từ chối trong thời gian nộp (`now <= deadline.endDate`): sinh viên nhập lại tên khác.
     * Từ chối trong thời gian chấm (`endDate < now <= gradingEndDate`): sinh viên không được gửi lại, hệ thống áp dụng ngay quy tắc "không có tên được xác nhận" ở mục hết hạn bên dưới.
* **Biến động trạng thái (khi GVHD xác nhận):**
  * `topic_title_history.status` = `APPROVED`.
  * `thesis_topic.name` = `history.getNewName()`.
  * 👉 `thesis_topic.current_stage` chuyển từ `STAGE_1_ADVISOR_ASSIGNED` $\rightarrow$ `STAGE_2_TOPIC_CONFIRMED` (Hoàn thành Giai đoạn 2, mở quyền nộp đề cương).
* **Khi hết hạn chốt tên (Job chạy khi hết `end_date` của Deadline `TOPIC_CONFIRMATION`):**
  * **Phạm vi quét:** các đề tài trong học kỳ của Deadline có `thesis_topic.status == IN_PROGRESS`, `current_stage == STAGE_1_ADVISOR_ASSIGNED` và `name == null` (chưa có tên chính thức).
  * 👉 **Bỏ qua bản `PENDING` (Ưu tiên cao nhất):** Sinh viên đã gửi tên mới đúng hạn nhưng GVHD chưa xác nhận (`topic_title_history.status = PENDING`) thì Job **bỏ qua hoàn toàn, sinh viên KHÔNG bị loại** (đồng nhất với quy tắc ở GĐ 3 và GĐ 4). GVHD xác nhận hoặc từ chối trong thời gian chấm theo Quy tắc chung; hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date`.
  * 👉 **Xử lý các trường hợp không có tên được xác nhận** (sinh viên không gửi tên, hoặc tên đã bị GVHD từ chối mà sinh viên không gửi lại, và không còn bản `PENDING`):
    * Nếu đã có tên đề tài dự kiến ở đơn đăng ký đã được chốt (đơn `advisor_registration` theo `thesis_topic.advisor_registration_id`, có `topic_name` khác `null` **và không rỗng**; `topic_name` là trường tùy chọn nên sinh viên có thể để trống): hệ thống tự động dùng tên dự kiến này làm `thesis_topic.name` và chuyển `current_stage` sang `STAGE_2_TOPIC_CONFIRMED`.
    * Nếu không có tên đề tài dự kiến ở đơn đăng ký: `current_stage` đứng yên ở `STAGE_1_ADVISOR_ASSIGNED`, hệ thống chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không chốt tên đề tài đúng hạn"`. Sinh viên dừng đồ án trong kỳ này.

#### 2. Luồng hoạt động khi code Service: Đổi tên đề tài (`topic_title_history`)
* **Pha 1: Sinh viên gửi yêu cầu xin đổi tên đề tài**
  1. **Validate điều kiện:**
     * `thesis_topic.status == IN_PROGRESS`.
     * `thesis_topic.current_stage >= STAGE_2_TOPIC_CONFIRMED` (phải đã có tên chính thức trước đó).
     * Kiểm tra không có yêu cầu nào khác của đề tài này đang ở trạng thái `PENDING` (chống spam / gửi trùng lặp).
  2. **Thực thi:** Tạo mới 1 bản ghi vào bảng `topic_title_history`:
     * `thesis_topic_id`: ID của đề tài.
     * `old_name`: `thesis_topic.name` (tên đề tài hiện tại).
     * `new_name`: Tên đề tài mới sinh viên đề xuất.
     * `status`: `PENDING` (Chờ GVHD duyệt).
     * `requested_at`: Thời điểm gửi yêu cầu (`LocalDateTime.now()`).
     * `thesis_topic.name` **vẫn giữ nguyên tên cũ** trong thời gian chờ GVHD xét duyệt.

* **Pha 2: GVHD xem xét và Phê duyệt / Từ chối**
  1. **Validate quyền hạn:** Giảng viên thực hiện phải đúng là GVHD của đề tài (`teacher.id == thesis_topic.lecturer_id`).
  2. **Trường hợp Phê duyệt (`APPROVED`):**
     * Cập nhật bản ghi `topic_title_history`:
       * `status = APPROVED`.
       * `reviewed_at = LocalDateTime.now()`.
       * `reviewer_id = teacher.id`.
     * **Cập nhật đề tài chính thức:**
       * `thesis_topic.name = history.getNewName()`.
  3. **Trường hợp Từ chối (`REJECTED`):**
     * Cập nhật bản ghi `topic_title_history`:
       * `status = REJECTED`.
       * `reviewed_at = LocalDateTime.now()`.
       * `reviewer_id = teacher.id`.
     * `thesis_topic.name` **giữ nguyên không đổi**.
  4. **Gửi thông báo:** Cả 2 kết quả (`APPROVED`, `REJECTED`) đều gửi **thông báo trên hệ thống** cho sinh viên (real-time qua SSE bằng `NotificationService`), **không gửi email**. Nội dung nêu kết quả và tên đề tài sinh viên đã gửi.

---

## PHẦN 4: GIAI ĐOẠN 3 - NỘP & THẨM ĐỊNH ĐỀ CƯƠNG

* **Điều kiện tiên quyết:** `thesis_topic.status == IN_PROGRESS` và `thesis_topic.current_stage >= STAGE_2_TOPIC_CONFIRMED`.
* **Bảng tác động:** `thesis_outline`, `thesis_outline_history`, `thesis_topic`.

### Luồng hoạt động khi code Service (4 Pha chuẩn)

#### Pha 1: Trưởng bộ môn phân công Giảng viên nhận xét (`assignReviewer`)
* **Actor:** Trưởng bộ môn.
* **Input:** `topicId`, `reviewerId`.
* **Quy tắc thứ tự:** Hạn chốt tên (`TOPIC_CONFIRMATION`) và hạn nộp đề cương (`OUTLINE_SUBMISSION`) là 2 hạn riêng biệt. Hạn nộp đề cương bắt đầu **sau khi Giai đoạn 2 kết thúc hoàn toàn (tức sau `grading_end_date` của `TOPIC_CONFIRMATION`)**:
  * Trong thời gian chấm của GĐ 2 (`end_date < now <= grading_end_date`), GVHD hoàn tất xác nhận các tên đang `PENDING`. GĐ 2 chính thức khép lại khi đã hết `grading_end_date` **và** không còn bản `topic_title_history` nào ở `PENDING` (nếu còn, TBM bắt buộc lùi `grading_end_date` theo Quy tắc chung, GĐ 2 chưa khép lại). Lúc đó 100% sinh viên đi tiếp đều đã có tên đề tài chính thức và đạt `currentStage == STAGE_2_TOPIC_CONFIRMED`.
  * **Hệ thống kiểm tra khi TBM tạo Deadline `OUTLINE_SUBMISSION`:** chặn nếu GĐ 2 chưa khép lại (chưa hết `grading_end_date` của `TOPIC_CONFIRMATION` hoặc còn tên `PENDING`), hoặc `start_date` của hạn đề cương không sau `grading_end_date` của `TOPIC_CONFIRMATION`, hoặc còn đề tài đủ điều kiện chưa được phân công GV nhận xét.
  * Sau mốc đó, TBM tiến hành phân công GV nhận xét cho 100% sinh viên đủ điều kiện này trước khi tạo Deadline `OUTLINE_SUBMISSION`. Khi tạo Deadline, hệ thống gán Deadline này vào `ThesisOutline` của các đề tài đó (ví dụ: SV nộp tên 01/03 → 10/03, GV duyệt tên 11/03 → 15/03, nộp đề cương mở từ 16/03 → 31/03).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Đề tài hợp lệ (`status == IN_PROGRESS`, `currentStage >= STAGE_2_TOPIC_CONFIRMED`).
     * **Quy tắc BR-05:** Giảng viên nhận xét **không được trùng** với GVHD (`reviewerId != topic.lecturer.id`).
  2. **Thực thi:**
     * Tìm hoặc tạo mới bản ghi `ThesisOutline` gắn với `thesisTopic`.
     * Gán `reviewer`.
     * Khởi tạo `status = null` (chưa có trạng thái vì sinh viên chưa nộp), `outlineFile = null`.
     * Lưu vào Database và gửi thông báo cho GV nhận xét & Sinh viên.

#### Pha 2: Sinh viên nộp đề cương (`submitOutline`)
* **Actor:** Sinh viên thực hiện đề tài.
* **Input:** `topicId`, `file` (MultipartFile - đề cương Word/PDF), `submissionNote` (ghi chú nộp bài).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Sinh viên đăng nhập đúng là người sở hữu đề tài (`topic.student.id == currentStudentId`).
     * `thesis_topic.status == IN_PROGRESS` (chặn mọi thao tác nộp của sinh viên đã bị `DISQUALIFIED`).
     * `currentStage >= STAGE_2_TOPIC_CONFIRMED`.
     * **Kiểm tra Deadline:** Thời điểm hiện tại phải trước hạn chót (`now <= deadline.endDate`).
     * **Trạng thái cho phép:** `ThesisOutline` chưa có trạng thái (`status == null`, chưa nộp), `PENDING` (nộp đè trước khi GV chấm), hoặc `REQUEST_CHANGES` (nộp bản sửa). Sinh viên được nộp lại nhiều lần miễn là còn hạn. Chặn nếu đã `APPROVED` hoặc `REJECTED`.
     * **Validate file tải lên:** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
  2. **Thực thi (Upload & Lưu vết Lịch sử):**
     * Upload file lên Cloudinary $\rightarrow$ nhận về chuỗi đường dẫn URL (`fileUrl`).
     * **Tạo bản ghi mới trong `ThesisOutlineHistory`**:
       * Lưu `outlineHistoryFile = fileUrl`, `submissionNote = submissionNote`, `status = OutlineStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * **Cập nhật bản ghi chính `ThesisOutline`**:
       * Cập nhật `outlineFile = fileUrl`, `status = OutlineStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * Gửi thông báo đến GV nhận xét có bài nộp mới.

#### Pha 3: Giảng viên nhận xét thẩm định & Cho kết quả (`reviewOutline`)
* **Actor:** Giảng viên nhận xét.
* **Input:** `outlineId`, `decision` (Enum `OutlineStatus`), `feedback` (ý kiến nhận xét).
  * Thời gian nộp (`now <= deadline.endDate`): chỉ chọn `APPROVED` hoặc `REQUEST_CHANGES`.
  * Thời gian chấm (`endDate < now <= gradingEndDate`): chỉ chọn `APPROVED` hoặc `REJECTED` (KHÔNG ĐẠT), không được chọn `REQUEST_CHANGES`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập đúng là `reviewer` được phân công.
     * `ThesisOutline` đang ở trạng thái `PENDING`.
     * `thesis_topic.status == IN_PROGRESS`.
     * **Kiểm tra hạn chấm:** `now <= deadline.gradingEndDate`. Quá hạn chấm thì chặn, TBM phải lùi `gradingEndDate`.
     * `decision` hợp lệ với khoảng thời gian hiện tại như mô tả ở Input.
  2. **Thực thi cập nhật kết quả:**
     * **Cập nhật History (lần nộp gần nhất)**:
       * Gán `reviewer = giảng viên nhận xét`, `reviewFeedback = feedback`, `status = decision`, `reviewedAt = LocalDateTime.now()`.
     * **Cập nhật Outline chính**:
       * Gán `status = decision`, `reviewFeedback = feedback`, `reviewedAt = LocalDateTime.now()`.
  3. **Rẽ nhánh trạng thái đồ án:**
     * 👉 **Nếu Duyệt ĐẠT (`APPROVED`):**
       * Tự động nâng mốc tiến trình đề tài: `thesis_topic.currentStage = STAGE_3_OUTLINE_APPROVED`.
       * Sinh viên hoàn thành GĐ 3, chính thức mở quyền bước sang GĐ 4 (Làm đồ án & theo dõi tiến độ).
     * 👉 **Nếu Chưa đạt / Yêu cầu chỉnh sửa (`REQUEST_CHANGES`):**
       * Mốc tiến trình giữ nguyên `STAGE_2_TOPIC_CONFIRMED`.
       * Sinh viên nhận thông báo kèm nhận xét của GV để sửa lại bài và nộp lại, được nộp nhiều lần miễn là còn hạn Deadline.
     * 👉 **Nếu KHÔNG ĐẠT (`REJECTED`, chỉ trong thời gian chấm):**
       * Chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không hoàn thành phê duyệt đề cương đúng hạn"`.
  4. **Gửi thông báo:** Cả 3 kết quả (`APPROVED`, `REQUEST_CHANGES`, `REJECTED`) đều gửi **thông báo trên hệ thống** cho sinh viên (real-time qua SSE bằng `NotificationService`), **không gửi email**. Nội dung nêu kết quả đề cương và nhận xét của GV nhận xét.

#### Pha 3b: GVHD viết nhận xét cho đề cương (`writeAdvisorFeedback`)
* **Actor:** Giảng viên hướng dẫn của đề tài.
* **Input:** `outlineId`, `feedback` (ý kiến nhận xét của GVHD).
* **Đặc điểm:** Nhận xét của GVHD chỉ mang tính góp ý cho sinh viên. GVHD **không** quyết định kết quả đề cương: không đổi `ThesisOutline.status`, không đổi `thesis_topic.currentStage` (quyết định ĐẠT / YÊU CẦU SỬA / KHÔNG ĐẠT vẫn thuộc GV nhận xét ở Pha 3).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập đúng là GVHD của đề tài (`topic.lecturer.id == currentTeacherId`).
     * `thesis_topic.status == IN_PROGRESS`.
     * Sinh viên **đã nộp đề cương** (`ThesisOutline.status != null`, tức đã có `outlineFile`). Chưa nộp thì chặn.
     * **Kiểm tra hạn chấm:** `now <= deadline.gradingEndDate` (Deadline lấy từ `ThesisOutline.deadline`). GVHD được nhận xét cả trong thời gian nộp lẫn thời gian chấm; quá hạn chấm thì chặn (nếu TBM lùi `gradingEndDate` thì GVHD được nhận xét tới mốc mới).
  2. **Thực thi:**
     * Gán `ThesisOutline.advisorFeedback = feedback`. GVHD được viết lại nhiều lần, lần sau ghi đè lần trước.
     * `advisorFeedback` chỉ lưu ở `ThesisOutline` (bảng `thesis_outline_history` không có field này nên không lưu vết theo từng lần nộp).
     * Gửi thông báo cho sinh viên: *"GVHD đã nhận xét đề cương"*.

#### Pha 4: Job tự động quét khi hết hạn Deadline (Scheduled Task)
* **Actor:** Hệ thống chạy tự động khi đợt nộp đề cương kết thúc.
* **Lưu ý:** Job xử lý vi phạm (`DISQUALIFIED`) không áp dụng cho Giai đoạn 1; hết hạn đăng ký GVHD không ai bị `DISQUALIFIED`, hệ thống chỉ tự động chuyển các đơn `advisor_registration` còn `PENDING` thành `REJECTED`.
* **Luồng xử lý trong Service:**
  1. Quét các đề tài trong học kỳ có `thesis_topic.status == IN_PROGRESS` (bỏ qua đề tài đã `DISQUALIFIED`), đang ở mốc `STAGE_2_TOPIC_CONFIRMED` mà Deadline `OUTLINE_SUBMISSION` đã hết `end_date`. Theo quy tắc thứ tự ở Pha 1, các đề tài này đều đã được phân công GV nhận xét và có bản ghi `ThesisOutline`.
  2. **Điều kiện vi phạm:**
     * Sinh viên không nộp bài (`status == null`), HOẶC
     * Đề cương đang ở `REQUEST_CHANGES` (sinh viên không nộp lại bản sửa trước hạn).
  3. **Bỏ qua bản `PENDING`:** Đề cương sinh viên đã nộp đúng hạn nhưng GV nhận xét chưa chấm (`status == PENDING`) thì Job không xử lý, sinh viên không bị loại. GV nhận xét chấm ĐẠT hoặc KHÔNG ĐẠT trong thời gian chấm (Pha 3); hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date` (không lùi `end_date`).
  4. **Thực thi (với đề tài vi phạm):**
     * Nếu đề cương đang ở `REQUEST_CHANGES`: tự động chuyển `ThesisOutline.status = OutlineStatus.REJECTED`.
     * Chuyển trạng thái đề tài: `thesis_topic.status = DISQUALIFIED`.
     * Ghi rõ: `disqualificationReason = "Không hoàn thành phê duyệt đề cương đúng hạn"`.
     * Dừng quyền thực hiện đồ án của sinh viên trong kỳ này.
     * Gửi **thông báo trên hệ thống** (không gửi email) cho sinh viên của từng đề tài vi phạm: đề cương bị chuyển `REJECTED` (nếu đang `REQUEST_CHANGES`) và đề tài bị `DISQUALIFIED` vì không hoàn thành đề cương đúng hạn.


## PHẦN 5: GIAI ĐOẠN 4 - THỰC HIỆN ĐỒ ÁN & NỘP BÁO CÁO FINAL
* **Điều kiện tiên quyết:** `thesis_topic.status == IN_PROGRESS` và `thesis_topic.current_stage >= STAGE_3_OUTLINE_APPROVED`.
* **Bảng tác động:** `thesis_progress_report`, `thesis_final_report`, `thesis_final_report_history`, `thesis_topic`.

### Luồng hoạt động khi code Service (4 Pha chuẩn)

#### Pha 1: GVHD nộp Phiếu theo dõi tiến độ (`submitProgressReport`)
* **Actor:** Giảng viên hướng dẫn (Supervisor).
* **Input:** `topicId`, `file` (MultipartFile - phiếu theo dõi tiến độ định dạng Word `.doc`/`.docx` hoặc `.pdf`), `supervisorNote` (nhận xét đánh giá chung).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Đề tài hợp lệ: `status == IN_PROGRESS` và `currentStage == STAGE_3_OUTLINE_APPROVED` (đang trong GĐ 4, chưa được duyệt hoàn thành báo cáo Final lên `STAGE_4_REPORT_APPROVED`).
     * Giảng viên thực hiện phải đúng là GVHD của đề tài (`topic.lecturer.id == currentTeacherId`).
     * **Validate file tải lên:** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
  2. **Thực thi:**
     * Upload file lên Cloudinary $\rightarrow$ lưu BE nhận chuỗi URL (`fileUrl`).
     * Tìm bản ghi `ThesisProgressReport` theo `topicId`:
       * Nếu chưa có: Tạo mới `ThesisProgressReport` gắn với `topic`, gán `supervisor`.
       * Nếu đã có: Cho phép GVHD cập nhật lại file và ghi chú mới khi đề tài còn `IN_PROGRESS` và chưa lên `STAGE_4_REPORT_APPROVED` (kể cả trong thời gian chấm sau `end_date` của `REPORT_SUBMISSION`, để GVHD nộp phiếu rồi chấm bài đang `PENDING`).
     * Nếu Deadline `REPORT_SUBMISSION` đã được tạo thì phải còn trong hạn chấm (`now <= deadline.gradingEndDate`).
     * Gán `progressFile = fileUrl`, `supervisorNote = supervisorNote`, `submittedAt = LocalDateTime.now()`.
     * Lưu vào Database.
     * Bắn thông báo cho sinh viên: *"GVHD đã nộp phiếu theo dõi tiến độ"*.

#### Pha 2: Sinh viên nộp Báo cáo Final (`submitFinalReport`)
* **Actor:** Sinh viên thực hiện đề tài.
* **Input:** `topicId`, `file` (MultipartFile - báo cáo toàn văn Word/PDF).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Sinh viên đăng nhập đúng là chủ sở hữu đề tài (`topic.student.id == currentStudentId`).
     * `thesis_topic.status == IN_PROGRESS` (chặn mọi thao tác nộp của sinh viên đã bị `DISQUALIFIED`).
     * `currentStage >= STAGE_3_OUTLINE_APPROVED`.
     * **Kiểm tra Deadline:** Thời điểm nộp phải trước hạn chót (`now <= deadline.endDate` của loại `DeadlineType.REPORT_SUBMISSION`).
     * **Trạng thái cho phép:** `ThesisFinalReport` chưa nộp, hoặc đang ở `PENDING` (nộp đè trước khi GV chấm), hoặc `REQUEST_CHANGES` (nộp bản sửa). Sinh viên được nộp lại nhiều lần miễn là còn hạn. Chặn nếu đã `APPROVED` hoặc `REJECTED`.
     * **Validate file tải lên:** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
  2. **Thực thi (Upload & Lưu vết Lịch sử):**
     * Upload file lên Cloudinary $\rightarrow$ nhận chuỗi URL (`fileUrl`).
     * Tìm hoặc tạo mới bản ghi `ThesisFinalReport` gắn với `topic`.
     * **Tạo bản ghi mới trong `ThesisFinalReportHistory`**:
       * Lưu `finalHistoryFile = fileUrl`, `status = FinalReportStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * **Cập nhật `ThesisFinalReport` chính**:
       * Cập nhật `finalReportFile = fileUrl`, `status = FinalReportStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * Gửi thông báo đến GVHD: *"Sinh viên đã nộp báo cáo hoàn thiện (Final Report)"*.

#### Pha 3: GVHD kiểm tra đạo văn & Thẩm định Báo cáo Final (`reviewFinalReport`)
* **Actor:** Giảng viên hướng dẫn.
* **Input:** `finalReportId`, `plagiarismRate` (Double - tỷ lệ đạo văn %), `plagiarismFile` (MultipartFile - file kết quả quét Turnitin/DoIT nếu có), `decision` (Enum `FinalReportStatus`), `feedback` (ý kiến nhận xét).
  * Thời gian nộp (`now <= deadline.endDate`): chỉ chọn `APPROVED` hoặc `REQUEST_CHANGES`.
  * Thời gian chấm (`endDate < now <= gradingEndDate`): chỉ chọn `APPROVED` hoặc `REJECTED` (KHÔNG ĐẠT), không được chọn `REQUEST_CHANGES`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Người duyệt đúng là GVHD của đề tài (`topic.lecturer.id == currentTeacherId`).
     * Báo cáo đang ở trạng thái `PENDING`.
     * `thesis_topic.status == IN_PROGRESS`.
     * **Kiểm tra hạn chấm:** `now <= deadline.gradingEndDate`. Quá hạn chấm thì chặn, TBM phải lùi `gradingEndDate`.
     * `decision` hợp lệ với khoảng thời gian hiện tại như mô tả ở Input.
     * **Validate file check trùng (`plagiarismFile`):** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
     * **Điều kiện tiên quyết:** Kiểm tra GVHD **đã nộp Phiếu theo dõi tiến độ** (`ThesisProgressReport`) cho sinh viên hay chưa.
  2. **Thực thi cập nhật kết quả:**
     * Nếu có file kết quả quét đạo văn $\rightarrow$ upload lấy chuỗi URL `plagiarismUrl`.
     * **Cập nhật History (lần nộp gần nhất)**:
       * Gán `plagiarismRate = plagiarismRate`, `plagiarismHistoryFile = plagiarismUrl`, `supervisorFeedback = feedback`, `status = decision`, `reviewedAt = LocalDateTime.now()`.
     * **Cập nhật `ThesisFinalReport` chính**:
       * Gán `plagiarismRate = plagiarismRate`, `plagiarismFile = plagiarismUrl`, `supervisorFeedback = feedback`, `status = decision`, `reviewedAt = LocalDateTime.now()`.
  3. **Rẽ nhánh trạng thái đồ án:**
     * 👉 **Nếu Duyệt ĐẠT (`APPROVED`):**
       * Tự động nâng mốc tiến trình đề tài: 
         `thesis_topic.currentStage = STAGE_4_REPORT_APPROVED`.
       * Sinh viên hoàn thành GĐ 4, **đủ điều kiện chuyển sang GĐ 5 (Thành lập Hội đồng & phân công GV phản biện)**.
     * 👉 **Nếu Chưa đạt / Yêu cầu chỉnh sửa (`REQUEST_CHANGES`):**
       * Mốc tiến trình giữ nguyên `STAGE_3_OUTLINE_APPROVED`.
       * Sinh viên nhận thông báo kèm tỷ lệ đạo văn và nhận xét để sửa lại bài và nộp lại, được nộp nhiều lần miễn là còn hạn Deadline.
     * 👉 **Nếu KHÔNG ĐẠT (`REJECTED`, chỉ trong thời gian chấm):**
       * Chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không hoàn thành phê duyệt báo cáo đúng hạn"`.
       * Sinh viên bị dừng đồ án, không được phân công ra phản biện ở Giai đoạn 5.
  4. **Gửi thông báo:** Cả 3 kết quả (`APPROVED`, `REQUEST_CHANGES`, `REJECTED`) đều gửi **thông báo trên hệ thống** cho sinh viên (real-time qua SSE bằng `NotificationService`), **không gửi email**. Nội dung nêu kết quả báo cáo, tỷ lệ đạo văn và nhận xét của GVHD.

#### Pha 4: Job tự động quét khi hết hạn Deadline Báo cáo (Scheduled Task)
* **Actor:** Hệ thống chạy tự động khi đợt nộp báo cáo kết thúc.
* **Luồng xử lý trong Service:**
  1. Quét các đề tài trong học kỳ có `thesis_topic.status == IN_PROGRESS` (bỏ qua đề tài đã `DISQUALIFIED`), đang ở mốc `STAGE_3_OUTLINE_APPROVED` mà Deadline `REPORT_SUBMISSION` đã hết `end_date`.
  2. **Thứ tự kiểm tra ưu tiên:**
     * 👉 **Ưu tiên 1 - Bỏ qua bản `PENDING` (Không xử lý, không bị loại):**
       Nếu sinh viên đã nộp báo cáo đúng hạn và đang ở trạng thái `PENDING` thì Job **bỏ qua hoàn toàn, sinh viên KHÔNG bị loại** (kể cả khi GVHD chưa nộp Phiếu theo dõi tiến độ). Trách nhiệm nộp phiếu và chấm bài thuộc về GVHD, thực hiện trong thời gian chấm (Pha 1, Pha 3); hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date` (không lùi `end_date`).
     * 👉 **Ưu tiên 2 - Xử lý vi phạm kỷ luật (`DISQUALIFIED`):**
       Chỉ áp dụng với các đề tài:
       - Sinh viên không nộp báo cáo Final trước hạn (`thesis_final_report == null`), HOẶC
       - Báo cáo đang ở `REQUEST_CHANGES` mà sinh viên không nộp lại bản sửa trước khi hết hạn.
  3. **Thực thi (với đề tài vi phạm):**
     * Nếu báo cáo đang ở `REQUEST_CHANGES`: tự động chuyển `ThesisFinalReport.status = FinalReportStatus.REJECTED`.
     * Chuyển trạng thái đề tài: `thesis_topic.status = DISQUALIFIED`.
     * Ghi rõ lý do: `disqualificationReason = "Không hoàn thành phê duyệt báo cáo đúng hạn"`.
     * Sinh viên bị dừng đồ án, không được phân công ra phản biện ở Giai đoạn 5.
     * Gửi **thông báo trên hệ thống** (không gửi email) cho sinh viên của từng đề tài vi phạm: báo cáo bị chuyển `REJECTED` (nếu đang `REQUEST_CHANGES`) và đề tài bị `DISQUALIFIED` vì không hoàn thành báo cáo đúng hạn.

    
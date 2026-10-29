# Giai đoạn 1: Đăng ký Giáo viên hướng dẫn & Đề tài

---

## 0. Quy ước trạng thái & Bảng nguồn chân lý (Status Conventions & Source of Truth)

### 0.1. Trạng thái tài khoản (Account Status)
- `Account.status = true`: Tài khoản hoạt động, được phép đăng nhập.
- `Account.status = false`: Tài khoản bị khóa, không được đăng nhập.

### 0.2. Trạng thái sinh viên trong trường & trong đợt đồ án
- `Student.status` (Boolean): Trạng thái hành chính tại trường:
  - `true`: Sinh viên đang theo học bình thường tại trường (Active student).
  - `false`: Sinh viên đã thôi học / nghỉ học / chuyển trường (Không còn là sinh viên của trường).
- **Tư cách và tiến trình làm đồ án trong kỳ:** Được quản lý **100% bằng bảng `thesis_topic`** (với ràng buộc duy nhất `UK(student_id, semester_id)`). 
  - Ngay khi Trưởng bộ môn import file Excel sinh viên đủ điều kiện từ Phòng Đào tạo vào kỳ mới, hệ thống tự động khởi tạo bản ghi trong bảng `thesis_topic` đại diện cho đồ án của sinh viên trong học kỳ đó.
  - Bảng `advisor_registration` thuần túy đóng vai trò là **Đơn đăng ký nguyện vọng GVHD** của sinh viên trong quá trình diễn ra Giai đoạn 1.

---

## 1. Mục đích nghiệp vụ

Giai đoạn 1 là giai đoạn khởi đầu của một đợt đồ án tốt nghiệp tại Khoa Công nghệ Thông tin, Trường Đại học Thủy lợi. 

Toàn bộ quy trình thực hiện đồ án tốt nghiệp được chia thành **6 giai đoạn tuần tự**:
1. **Giai đoạn 1:** Đăng ký Giáo viên hướng dẫn (GVHD)
2. **Giai đoạn 2:** Đăng ký / Cập nhật tên đề tài chính thức
3. **Giai đoạn 3:** Nộp đề cương
4. **Giai đoạn 4:** Nộp báo cáo final
5. **Giai đoạn 5:** Tham gia phản biện
6. **Giai đoạn 6:** Tham gia bảo vệ trước hội đồng

Mục tiêu chính của Giai đoạn 1:
- Xác lập danh sách sinh viên đủ điều kiện tham gia làm đồ án tốt nghiệp trong học kỳ (khởi tạo vào bảng `thesis_topic`).
- Cho phép sinh viên chủ động đăng ký Giảng viên hướng dẫn (GVHD) và đề xuất ý tưởng đề tài sơ bộ thông qua bảng `advisor_registration`.
- Cho phép giảng viên rà soát, đồng ý tiếp nhận hoặc từ chối hướng dẫn sinh viên.
- Hỗ trợ Trưởng bộ môn thẩm định tổng thể, điều phối cân bằng tải hướng dẫn giữa các giảng viên và chốt danh sách phân công chính thức cho toàn khóa.

---

## 2. Đối tượng (Actor) tham gia

1. **Trưởng bộ môn (Head of Department - TBM):**
   - Khởi tạo danh sách sinh viên đủ điều kiện làm đồ án trong học kỳ bằng file Excel do Phòng Đào tạo cấp $\rightarrow$ Hệ thống khởi tạo các bản ghi `thesis_topic` tương ứng.
   - Cấu hình danh sách giảng viên tham gia hướng dẫn và chỉ tiêu tối đa của từng giảng viên trong kỳ theo cấp bậc (Thạc sĩ, Tiến sĩ...) và đơn vị công tác (trong/ngoài trường) tại bảng `semester_advisor`.
   - Thẩm định toàn diện danh sách tiếp nhận của các giảng viên.
   - Thực hiện phân công lại (điều chuyển sinh viên giữa các giảng viên) để cân bằng tải (tránh người thừa, người thiếu).
   - Trực tiếp chỉ định/phân công GVHD cho các sinh viên chưa có giảng viên (do hết hạn hoặc bị từ chối).
   - Thực hiện chốt và công bố danh sách phân công GVHD chính thức cho toàn khóa $\rightarrow$ Cập nhật GVHD vào `thesis_topic` và đẩy mốc tiến trình sang hoàn tất Giai đoạn 1.

2. **Sinh viên (Student):**
   - Xem danh sách giảng viên hướng dẫn và chỉ tiêu của từng giảng viên trong kỳ.
   - Nộp đơn đăng ký GVHD và đề xuất tên đề tài sơ bộ (`advisor_registration`).
   - Cập nhật thông tin đề tài sơ bộ hoặc thay đổi GVHD khi đơn còn đang ở trạng thái chờ giảng viên duyệt (`PENDING`).
   - Theo dõi trạng thái đơn và xem lịch sử các lần bị từ chối (nếu có).
   - Nộp đơn mới nếu đơn trước đó bị từ chối và thời hạn đăng ký vẫn còn hiệu lực.
   - Chỉnh sửa lại tên đề tài chính thức sau khi danh sách phân công GVHD được TBM công bố (Giai đoạn 2).

3. **Giảng viên hướng dẫn (Supervisor / Teacher):**
   - Xem danh sách các đơn đăng ký do sinh viên gửi đến mình.
   - Duyệt tiếp nhận sơ bộ sinh viên (`TEACHER_APPROVED`).
   - Từ chối tiếp nhận sinh viên (`REJECTED`) (không cần nêu lý do từ chối).
   - Giám sát số lượng sinh viên đã nhận so với chỉ tiêu `max_students` được giao trong kỳ.

4. **Hệ thống (System):**
   - Tự động kiểm tra thời hạn mở/đóng cổng đăng ký theo mốc hạn chót (`deadline`).
   - Tự động kiểm tra chỉ tiêu (Quota Check) của giảng viên và báo lỗi ngăn chặn khi giảng viên đã đủ số lượng sinh viên tối đa.
   - Tự động cập nhật `lecturer_id` và chuyển mốc giai đoạn trong `thesis_topic` sau khi Trưởng bộ môn bấm chốt danh sách.
   - Gửi thông báo sự kiện đồng loạt sau khi danh sách được chốt.

---

## 3. Các quy tắc nghiệp vụ (Business Rules)

### 3.1. Quy tắc về sinh viên & đề tài
- **BR-01:** Một sinh viên chỉ thực hiện một đồ án tốt nghiệp trong một học kỳ (1 Sinh viên ↔ 1 Đồ án). Ràng buộc duy nhất `UK(student_id, semester_id)` trên bảng `thesis_topic`.
- **BR-02:** Một sinh viên chỉ đăng ký một giáo viên hướng dẫn (1 Sinh viên → 1 GVHD).
- **BR-03:** Một đề tài thông thường có một giáo viên hướng dẫn chính.
- **BR-04:** Trường hợp đặc biệt do Trưởng bộ môn phân công, một đề tài có thể có hai giáo viên hướng dẫn (1 GVHD chính và 1 GV đồng hướng dẫn/GV phụ).
- **Quy tắc tên đề tài:** Tên đề tài sinh viên nhập lúc nộp đơn đăng ký GVHD chỉ là tên đề tài dự kiến/sơ bộ (`advisor_registration.topic_name`), không phải tên chính thức. Tên đề tài chính thức được lưu tại `thesis_topic.name` sau khi sinh viên và GVHD thống nhất ở Giai đoạn 2.
- **Quy tắc làm lại đồ án:** Trường hợp sinh viên bị rớt hoặc xin hoãn đồ án sang kỳ sau:
  - Hệ thống sẽ tạo một bản ghi đề tài mới (`thesis_topic`) gắn với học kỳ mới (`semester_id` mới).
  - Sinh viên trải qua lại toàn bộ quy trình đăng ký GVHD từ đầu ở học kỳ mới.

### 3.2. Quy tắc về đơn đăng ký & quyền chỉnh sửa
- **Số lượng đơn:** Sinh viên chỉ được nộp **1 đơn duy nhất tại một thời điểm**. Trong 1 đơn chỉ được đăng ký **1 giáo viên**.
- **Không tự hủy đơn:** Sinh viên **không được phép hủy đơn** sau khi đã bấm gửi.
- **Quyền cập nhật khi đơn chờ duyệt (`PENDING`):** Khi đơn đang ở trạng thái `PENDING` (chờ GV duyệt):
  - Sinh viên được phép cập nhật lại tên đề tài sơ bộ (`topic_name`) và mô tả ý tưởng (`description`).
  - Sinh viên được phép sửa/đổi Giảng viên hướng dẫn (`lecturer_id`) sang một thầy/cô khác.
- **Quy tắc khi bị từ chối (`REJECTED`):**
  - Giảng viên không cần nêu lý do khi từ chối tiếp nhận sinh viên.
  - Sinh viên xem được lịch sử các lần bị từ chối trước đó.
  - Khi bị từ chối và thời hạn đăng ký vẫn còn hiệu lực, sinh viên được quyền nộp tiếp đơn mới cho giảng viên khác.

### 3.3. Quy tắc chỉ tiêu & kiểm tra hạn ngạch (Quota Check)
- **Cấu hình hạn ngạch:** Trưởng bộ môn cấu hình danh sách và số lượng sinh viên tối đa (`max_students`) được hướng dẫn trong kỳ cho từng giảng viên tại bảng `semester_advisor`, dựa trên:
  - Cấp bậc / Học hàm, học vị (Thạc sĩ, Tiến sĩ, PGS, GS).
  - Đơn vị công tác (Giảng viên trong trường hoặc Giảng viên thỉnh giảng/ngoài trường).
- **Kiểm tra vượt chỉ tiêu:** Khi sinh viên nộp đơn hoặc khi GV bấm Accept, nếu GV đó đã đủ số lượng sinh viên tối đa trong kỳ thì hệ thống tự động báo lỗi và chặn thao tác.

### 3.4. Quy tắc phê duyệt 2 cấp & Cân bằng tải của Trưởng bộ môn (BR-11)
- Quy trình phê duyệt phân công GVHD là quy trình **2 cấp (Two-tier Approval)**:
  - **Cấp 1 (Giảng viên):** GV duyệt/từ chối đơn của sinh viên (chấp thuận tiếp nhận sơ bộ).
  - **Cấp 2 (Trưởng bộ môn):** TBM là người xác nhận cuối cùng xem giáo viên đó có được hướng dẫn sinh viên hay không.
- **Quyền điều phối cân bằng tải:**
  - Nếu số lượng phân bổ chưa hợp lý (người thừa, người thiếu sinh viên), TBM có quyền điều phối, phân công lại để chia đều sinh viên cho các giảng viên.
  - Khi TBM chuyển sinh viên X từ Thầy A sang Thầy B: Hệ thống tạo bản ghi phân công mới (`ASSIGNED_BY_HOD`), không cần lưu vết lịch sử phức tạp.
- **Phân công sinh viên sót:** TBM phân công GVHD cho các sinh viên chưa có giáo viên (do hết hạn đăng ký mà chưa nộp đơn hoặc bị từ chối hết).
- **Công bố danh sách:** TBM chốt danh sách hoàn tất thì hệ thống mới gửi thông báo chính thức và danh sách phân công mới có hiệu lực.

### 3.5. Quy tắc kiểm soát cổng tuần tự giữa các giai đoạn (Stage-Gate Rule)
- **Nguyên tắc tuần tự (Sequential Progression):** Sinh viên bắt buộc phải hoàn thành và đạt yêu cầu của giai đoạn trước thì mới được phép thực hiện các giai đoạn tiếp theo.
- **Ràng buộc hoàn thành Giai đoạn 1:** Chỉ sau khi Giai đoạn 1 kết thúc thành công (`thesis_topic.current_stage = STAGE_1_ADVISOR_ASSIGNED`), sinh viên mới được mở quyền bước vào Giai đoạn 2 (Chốt tên đề tài chính thức).
- **Quy tắc đình chỉ đồ án (Disqualification) khi vi phạm hạn chót hoặc không đạt:**
  - Nếu ở bất kỳ giai đoạn nào sinh viên cố tình không nộp bài mà để hết hạn deadline, hoặc bài nộp bị đánh trượt:
    - Hệ thống set `thesis_topic.status = DISQUALIFIED` kèm `disqualification_reason`.
    - Khóa toàn bộ quyền đi tiếp ở các giai đoạn sau và sinh viên phải làm lại đồ án ở học kỳ sau.

---

## 4. Các trạng thái trong hệ thống (State Lifecycles)

### 4.1. Mốc tiến trình đồ án (`ThesisStage` trên bảng `thesis_topic`)

| Mốc tiến trình (`ThesisStage`) | Thứ tự (`order`) | Diễn giải nghiệp vụ |
| :--- | :---: | :--- |
| **`STAGE_1_REGISTERING_ADVISOR`** | **0** | **Khởi tạo:** Sinh viên có tên trong danh sách đợt đồ án (import từ Excel), đang thực hiện đăng ký GVHD. |
| **`STAGE_1_ADVISOR_ASSIGNED`** | **1** | **Xong GĐ1:** TBM đã chốt danh sách phân công GVHD chính thức cho sinh viên. |
| **`STAGE_2_TOPIC_CONFIRMED`** | **2** | **Xong GĐ2:** Sinh viên và GVHD đã thống nhất chốt tên đề tài chính thức. |
| **`STAGE_3_OUTLINE_APPROVED`** | **3** | **Xong GĐ3:** Đề cương đã được GV nhận xét đánh giá ĐẠT. |
| **`STAGE_4_REPORT_APPROVED`** | **4** | **Xong GĐ4:** Báo cáo final được GVHD duyệt cho phép ra phản biện. |
| **`STAGE_5_REVIEW_PASSED`** | **5** | **Xong GĐ5:** Đạt yêu cầu phản biện (đủ điều kiện bảo vệ trước Hội đồng). |
| **`STAGE_6_DEFENSE_COMPLETED`** | **6** | **Xong GĐ6:** Đã bảo vệ thành công trước Hội đồng và có điểm tổng kết. |

### 4.2. Trạng thái đơn đăng ký GVHD (`RegistrationStatus` trên bảng `advisor_registration`)

| Trạng thái | Diễn giải nghiệp vụ | Ghi chú & Quyền hạn |
| :--- | :--- | :--- |
| **`PENDING`** | Sinh viên đã nộp đơn, đang chờ GV duyệt. | - Sinh viên được phép sửa đề tài sơ bộ.<br>- Sinh viên được phép đổi GVHD.<br>- Sinh viên **không được** tự hủy đơn. |
| **`TEACHER_APPROVED`** | Giảng viên đã đồng ý tiếp nhận sơ bộ. | Đơn chuyển sang hàng đợi chờ Trưởng bộ môn thẩm định và chốt cuối cùng. |
| **`REJECTED`** | Giảng viên từ chối tiếp nhận. | - Không cần nêu lý do từ chối.<br>- Hiển thị trong lịch sử của sinh viên.<br>- Sinh viên được nộp đơn mới nếu còn hạn. |
| **`HOD_APPROVED`** | Trưởng bộ môn phê chuẩn chính thức GV mà SV đã đăng ký. | Xác lập sau khi TBM thẩm định và bấm chốt danh sách. |
| **`ASSIGNED_BY_HOD`** | Đơn do Trưởng bộ môn trực tiếp chỉ định hoặc phân công lại để cân bằng tải. | Xác lập khi TBM can thiệp điều chuyển GV hoặc gán GV cho SV chưa có đơn. |

---

## 5. Quy trình thực hiện chi tiết (Workflow Steps)

### Bước 1: Khởi tạo đợt đăng ký & Danh sách sinh viên
1. Trưởng bộ môn thiết lập học kỳ và mốc thời gian hạn chót (`deadline`) cho đợt Đăng ký GVHD.
2. Trưởng bộ môn cấu hình danh sách giảng viên hướng dẫn trong kỳ và chỉ tiêu tối đa `max_students` cho từng thầy/cô trong bảng `semester_advisor`.
3. Trưởng bộ môn upload file Excel danh sách sinh viên đủ điều kiện làm đồ án (do Phòng Đào tạo cấp).
4. **Hệ thống tự động khởi tạo bản ghi trong bảng `thesis_topic`** cho từng sinh viên trong kỳ:
   - `student_id`: ID sinh viên
   - `semester_id`: ID học kỳ
   - `lecturer_id`: `NULL` (chưa có GVHD)
   - `name`: `NULL` (chưa có tên đề tài chính thức)
   - `current_stage`: `STAGE_1_REGISTERING_ADVISOR`
   - `status`: `IN_PROGRESS`

### Bước 2: Sinh viên nộp đơn đăng ký GVHD & Đề tài sơ bộ
1. Sinh viên đăng nhập vào hệ thống trong thời gian mở đăng ký của `deadline`.
2. Hệ thống kiểm tra: Sinh viên có bản ghi `thesis_topic` với `current_stage = STAGE_1_REGISTERING_ADVISOR` $\rightarrow$ Mở quyền nộp đơn.
3. Sinh viên chọn 1 Giảng viên hướng dẫn trong danh sách và nhập tên đề tài dự kiến (`topic_name`), mô tả ý tưởng (`description`).
4. Sinh viên bấm nộp đơn $\rightarrow$ Hệ thống tạo 1 bản ghi trong bảng **`advisor_registration`** với trạng thái **`PENDING`** và `submitted_at = now()`.
5. *(Tùy chọn)* Trong khi đơn vẫn đang ở trạng thái `PENDING` và chưa được GV xử lý:
   - Sinh viên có thể cập nhật lại tên đề tài sơ bộ / mô tả.
   - Sinh viên có thể đổi sang chọn một giảng viên khác.

### Bước 3: Giảng viên tiếp nhận & Phê duyệt cấp 1
1. Giảng viên đăng nhập, vào danh sách đơn gửi đến mình trong bảng `advisor_registration`.
2. Giảng viên kiểm tra thông tin sinh viên và ý tưởng đề tài:
   - **Nếu chấp thuận:** Giảng viên bấm duyệt $\rightarrow$ Hệ thống kiểm tra hạn mức `max_students` từ bảng `semester_advisor`. Nếu còn chỉ tiêu, trạng thái đơn chuyển thành **`TEACHER_APPROVED`**. Nếu đã hết chỉ tiêu, hệ thống báo lỗi chặn lại.
   - **Nếu từ chối:** Giảng viên bấm từ chối (không cần nhập lý do) $\rightarrow$ Trạng thái đơn chuyển thành **`REJECTED`**, ghi nhận `processed_at = now()`.
3. Trường hợp bị từ chối: Sinh viên nhận được thông báo, xem được lịch sử các lần bị từ chối và được quyền nộp tiếp đơn mới cho GV khác (nếu còn hạn đăng ký).

### Bước 4: Trưởng bộ môn thẩm định, Cân bằng tải & Chốt danh sách (Cấp 2)
1. Khi hết hạn đăng ký hoặc khi các giảng viên đã hoàn tất duyệt sơ bộ, Trưởng bộ môn truy cập bảng tổng hợp phân bổ toàn khoa/bộ môn:
   - Rà soát số lượng sinh viên trên từng giảng viên để phát hiện tình trạng mất cân đối (người quá nhiều, người quá ít sinh viên).
   - Rà soát danh sách sinh viên chưa có GVHD (những sinh viên có `thesis_topic` ở stage `STAGE_1_REGISTERING_ADVISOR` nhưng chưa có đơn nào được duyệt).
2. Trưởng bộ môn thực hiện điều phối:
   - Với các sinh viên cần chuyển giáo viên để cân bằng tải: TBM chọn phân công lại sang giảng viên mới $\rightarrow$ Hệ thống tạo bản ghi mới trong `advisor_registration` với trạng thái **`ASSIGNED_BY_HOD`**.
   - Với các sinh viên chưa có GV: TBM chỉ định giảng viên trực tiếp $\rightarrow$ Hệ thống gán trạng thái **`ASSIGNED_BY_HOD`**.
   - Với các sinh viên đã hợp lý: Giữ nguyên trạng thái chờ chốt.
3. Trưởng bộ môn bấm **"Chốt danh sách & Công bố chính thức"**:
   - Tất cả các đơn ở `TEACHER_APPROVED` được chuyển thành **`HOD_APPROVED`**.
   - **Cập nhật trực tiếp vào bản ghi `thesis_topic` có sẵn của từng sinh viên:**
     - `lecturer_id = giảng viên chính thức`
     - `advisor_registration_id = ID đơn được duyệt`
     - `current_stage = ThesisStage.STAGE_1_ADVISOR_ASSIGNED` (Đánh dấu hoàn thành Giai đoạn 1).
   - Hệ thống gửi thông báo kết quả phân công chính thức đồng loạt đến toàn thể sinh viên và giảng viên.

### Bước 5: Chốt tên đề tài chính thức (Giai đoạn 2)
1. Sau khi danh sách phân công GVHD được TBM công bố chính thức, sinh viên làm việc với GVHD được phân công.
2. Sinh viên và GVHD cập nhật lại tên đề tài chính thức (`thesis_topic.name`) và mô tả mục tiêu trong bảng `thesis_topic`.
3. Sau khi chốt tên đề tài, `thesis_topic.current_stage` chuyển sang **`STAGE_2_TOPIC_CONFIRMED`** trước khi bước vào giai đoạn nộp đề cương (Giai đoạn 3).

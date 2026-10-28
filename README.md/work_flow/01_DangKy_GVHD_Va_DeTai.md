# Giai đoạn 1: Đăng ký Giáo viên hướng dẫn & Đề tài

---

## 0. Quy ước trạng thái (Status Conventions)

### 0.1. Trạng thái tài khoản (Account Status)
- `Account.status = true`: Tài khoản hoạt động, được phép đăng nhập.
- `Account.status = false`: Tài khoản bị khóa, không được đăng nhập.

### 0.2. Trạng thái sinh viên trong đợt đồ án (Student Status in Thesis Period)
- Student.status (Boolean): Trạng thái sinh viên tại trường:
true: Sinh viên đang theo học bình thường tại trường (Active student).
- false: Sinh viên đã thôi học / nghỉ học / chuyển trường (Không còn là sinh viên của trường).
- Trạng thái tham gia đồ án trong kỳ: 100% do bảng advisor_registration và thesis_topic đảm nhiệm (dựa vào status và current_stage gắn với semester_id).


---

## 1. Mục đích nghiệp vụ

Giai đoạn 1 là giai đoạn khởi đầu của một đợt đồ án tốt nghiệp tại Khoa Công nghệ Thông tin, Trường Đại học Thủy lợi. 

Toàn bộ quy trình thực hiện đồ án tốt nghiệp được chia thành **6 giai đoạn tuần tự**:
1. **Giai đoạn 1:** Đăng ký Giáo viên hướng dẫn
2. **Giai đoạn 2:** Đăng ký / Cập nhật tên đề tài
3. **Giai đoạn 3:** Nộp đề cương
4. **Giai đoạn 4:** Nộp báo cáo final
5. **Giai đoạn 5:** Tham gia phản biện
6. **Giai đoạn 6:** Tham gia bảo vệ trước hội đồng

Mục tiêu chính của Giai đoạn 1:
- Xác lập danh sách sinh viên đủ điều kiện tham gia làm đồ án tốt nghiệp trong học kỳ.
- Cho phép sinh viên chủ động đăng ký Giảng viên hướng dẫn (GVHD) và đề xuất ý tưởng đề tài sơ bộ.
- Cho phép giảng viên rà soát, đồng ý tiếp nhận hoặc từ chối hướng dẫn sinh viên.
- Hỗ trợ Trưởng bộ môn thẩm định tổng thể, điều phối cân bằng tải hướng dẫn giữa các giảng viên và chốt danh sách phân công chính thức cho toàn khóa.

---

## 2. Đối tượng (Actor) tham gia

1. **Trưởng bộ môn (Head of Department - TBM):**
   - Khởi tạo danh sách sinh viên đủ điều kiện làm đồ án trong học kỳ bằng file Excel do Phòng Đào tạo cấp.
   - Cấu hình danh sách giảng viên tham gia hướng dẫn và chỉ tiêu tối đa của từng giảng viên trong kỳ theo cấp bậc (Thạc sĩ, Tiến sĩ...) và đơn vị công tác (trong/ngoài trường).
   - Thẩm định toàn diện danh sách tiếp nhận của các giảng viên.
   - Thực hiện phân công lại (điều chuyển sinh viên giữa các giảng viên) để cân bằng tải (tránh người thừa, người thiếu).
   - Trực tiếp chỉ định/phân công GVHD cho các sinh viên chưa có giảng viên (do hết hạn hoặc bị từ chối).
   - Thực hiện chốt và công bố danh sách phân công GVHD chính thức cho toàn khóa.

2. **Sinh viên (Student):**
   - Xem danh sách giảng viên hướng dẫn và chỉ tiêu của từng giảng viên trong kỳ.
   - Nộp đơn đăng ký GVHD và đề xuất tên đề tài sơ bộ.
   - Cập nhật thông tin đề tài hoặc thay đổi GVHD khi đơn còn đang ở trạng thái chờ giảng viên duyệt (`PENDING`).
   - Theo dõi trạng thái đơn, xem lý do từ chối và lịch sử các lần bị từ chối (nếu có).
   - Nộp đơn mới nếu đơn trước đó bị từ chối và thời hạn đăng ký vẫn còn.
   - Chỉnh sửa lại tên đề tài chính thức sau khi danh sách phân công GVHD được TBM công bố.

3. **Giảng viên hướng dẫn (Supervisor / Teacher):**
   - Xem danh sách các đơn đăng ký do sinh viên gửi đến mình.
   - Duyệt tiếp nhận sơ bộ sinh viên (`TEACHER_APPROVED`).
   - Từ chối tiếp nhận sinh viên (`REJECTED`) và bắt buộc cung cấp lý do từ chối.
   - Giám sát số lượng sinh viên đã nhận so với chỉ tiêu được giao trong kỳ.

4. **Hệ thống (System):**
   - Tự động kiểm tra thời hạn mở/đóng cổng đăng ký theo mốc hạn chót (`deadline`).
   - Tự động kiểm tra chỉ tiêu (Quota Check) của giảng viên và báo lỗi ngăn chặn khi giảng viên đã đủ số lượng sinh viên.
   - Tự động khởi tạo dữ liệu đề tài tốt nghiệp chính thức (`thesis_topic`) sau khi Trưởng bộ môn bấm chốt danh sách.
   - Gửi thông báo sự kiện đồng loạt sau khi danh sách được chốt.

---

## 3. Các quy tắc nghiệp vụ (Business Rules)

### 3.1. Quy tắc về sinh viên & đề tài
- **BR-01:** Một sinh viên chỉ thực hiện một đồ án tốt nghiệp trong một học kỳ (1 Sinh viên ↔ 1 Đồ án).
- **BR-02:** Một sinh viên chỉ đăng ký một giáo viên hướng dẫn (1 Sinh viên → 1 GVHD).
- **BR-03:** Một đề tài thông thường có một giáo viên hướng dẫn chính.
- **BR-04:** Trường hợp đặc biệt do Trưởng bộ môn phân công, một đề tài có thể có hai giáo viên hướng dẫn (1 GVHD chính và 1 GV đồng hướng dẫn/GV phụ).
- **Quy tắc tên đề tài:** Tên đề tài sinh viên nhập lúc nộp đơn đăng ký GVHD chỉ là tên đề tài dự kiến/sơ bộ, không phải tên chính thức. Sinh viên được phép đổi lại tên đề tài chính thức sau khi Trưởng bộ môn xác định GVHD cuối cùng cho sinh viên.
- **Quy tắc làm lại đồ án:** Trường hợp sinh viên bị rớt hoặc xin hoãn đồ án sang kỳ sau:
  - Hệ thống sẽ tạo một bản ghi đề tài mới (`thesis_topic`) gắn với học kỳ mới (`semester_id` mới).
  - Sinh viên phải trải qua lại toàn bộ quy trình đăng ký GVHD từ đầu.

### 3.2. Quy tắc về đơn đăng ký & quyền chỉnh sửa
- **Số lượng đơn:** Sinh viên chỉ được nộp **1 đơn duy nhất tại một thời điểm**. Trong 1 đơn chỉ được đăng ký **1 giáo viên**.
- **Không tự hủy đơn:** Sinh viên **không được phép hủy đơn** sau khi đã bấm gửi.
- **Quyền cập nhật khi đơn chờ duyệt (`PENDING`):** Khi đơn đang ở trạng thái `PENDING` (chờ GV duyệt):
  - Sinh viên được phép cập nhật lại tên đề tài sơ bộ (`topic_name`) và mô tả (`description`).
  - Sinh viên được phép sửa/đổi Giảng viên hướng dẫn (`lecturer_id`) sang một thầy/cô khác.
- **Quy tắc khi bị từ chối (`REJECTED`):**
  - Giảng viên bắt buộc phải nhập lý do từ chối.
  - Sinh viên xem được lý do từ chối và xem được lịch sử các lần bị từ chối trước đó.
  - Khi bị từ chối và thời hạn đăng ký vẫn còn hiệu lực, sinh viên được quyền nộp tiếp đơn mới cho giảng viên khác.

### 3.3. Quy tắc chỉ tiêu & kiểm tra hạn ngạch (Quota Check)
- **Cấu hình hạn ngạch:** Trưởng bộ môn cấu hình danh sách và số lượng sinh viên tối đa (`max_students`) được hướng dẫn trong kỳ cho từng giảng viên, dựa trên:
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
- **Ràng buộc hoàn thành Giai đoạn 1:** Chỉ sau khi Giai đoạn 1 kết thúc thành công (TBM đã phê duyệt và công bố danh sách phân công GVHD chính thức), sinh viên mới được mở quyền bước vào Giai đoạn 2 (Đăng ký / cập nhật tên đề tài).
- **Quy tắc đình chỉ đồ án (Disqualification) khi vi phạm hạn chót hoặc không đạt:**
  - Nếu ở bất kỳ giai đoạn nào (ví dụ: Giai đoạn 3 sinh viên cố tình không nộp đề cương mà để hết hạn deadline, hoặc đề cương bị đánh trượt không được thông qua):
    - Hệ thống sẽ **khóa quyền đi tiếp** của sinh viên đối với các giai đoạn 4, 5, 6.
    - Sinh viên bị coi là không hoàn thành đồ án trong học kỳ hiện tại (`DISQUALIFIED`) và phải đăng ký làm lại đồ án ở học kỳ sau theo quy định.

---

## 4. Các trạng thái của đơn đăng ký (Registration Status Lifecycle)

Bảng đơn đăng ký GVHD vận hành qua 6 trạng thái nghiệp vụ chuẩn:

| Trạng thái | Diễn giải nghiệp vụ | Ghi chú & Quyền hạn |
| :--- | :--- | :--- |
| **`NOT_REGISTERED`** | Sinh viên chưa đăng ký GVHD (mặc định ban đầu). | Hệ thống tự động gán khi TBM import danh sách sinh viên đủ điều kiện vào học kỳ. Lúc này thông tin giảng viên và đề tài để trống (`NULL`). |
| **`PENDING`** | Sinh viên đã nộp đơn, đang chờ GV duyệt. | - Sinh viên được phép sửa đề tài sơ bộ.<br>- Sinh viên được phép đổi GVHD.<br>- Sinh viên **không được** tự hủy đơn. |
| **`TEACHER_APPROVED`** | Giảng viên đã đồng ý tiếp nhận sơ bộ. | Đơn chuyển sang hàng đợi chờ Trưởng bộ môn thẩm định và chốt cuối cùng. |
| **`REJECTED`** | Giảng viên từ chối tiếp nhận. | - Kèm theo lý do từ chối.<br>- Hiển thị trong lịch sử của sinh viên.<br>- Sinh viên được nộp đơn mới nếu còn hạn. |
| **`HOD_APPROVED`** | Trưởng bộ môn phê chuẩn chính thức GV mà SV đã đăng ký. | Xác lập sau khi TBM thẩm định và bấm chốt danh sách. |
| **`ASSIGNED_BY_HOD`** | Đơn do Trưởng bộ môn trực tiếp chỉ định hoặc phân công lại để cân bằng tải. | Xác lập khi TBM can thiệp điều chuyển GV hoặc gán GV cho SV chưa có đơn. |

---

## 5. Quy trình thực hiện chi tiết (Workflow Steps)

### Bước 1: Khởi tạo đợt đăng ký & Danh sách sinh viên
1. Trưởng bộ môn thiết lập học kỳ và mốc thời gian hạn chót (`deadline`) cho đợt Đăng ký GVHD.
2. Trưởng bộ môn cấu hình danh sách giảng viên hướng dẫn trong kỳ và chỉ tiêu tối đa `max_students` cho từng thầy/cô (dựa trên học vị và đơn vị công tác).
3. Trưởng bộ môn upload file Excel danh sách sinh viên đủ điều kiện làm đồ án (do Phòng Đào tạo cấp).
4. Hệ thống kiểm tra tài khoản sinh viên và tự động khởi tạo bản ghi đăng ký với trạng thái mặc định **`NOT_REGISTERED`** cho từng sinh viên trong kỳ.

### Bước 2: Sinh viên nộp đơn đăng ký GVHD & Đề tài sơ bộ
1. Sinh viên đăng nhập vào hệ thống trong thời gian mở đăng ký của `deadline`.
2. Sinh viên chọn 1 Giảng viên hướng dẫn trong danh sách và nhập tên đề tài dự kiến (`topic_name`), mô tả ý tưởng (`description`).
3. Sinh viên bấm nộp đơn $\rightarrow$ Trạng thái đơn chuyển từ `NOT_REGISTERED` sang **`PENDING`**.
4. *(Tùy chọn)* Trong khi đơn vẫn đang ở trạng thái `PENDING` và chưa được GV xử lý:
   - Sinh viên có thể cập nhật lại tên đề tài/mô tả.
   - Sinh viên có thể đổi sang chọn một giảng viên khác.

### Bước 3: Giảng viên tiếp nhận & Phê duyệt cấp 1
1. Giảng viên đăng nhập, vào danh sách đơn gửi đến mình.
2. Giảng viên kiểm tra thông tin sinh viên và ý tưởng đề tài:
   - **Nếu chấp thuận:** Giảng viên bấm duyệt $\rightarrow$ Hệ thống kiểm tra hạn mức `max_students`. Nếu còn chỉ tiêu, trạng thái đơn chuyển thành **`TEACHER_APPROVED`**. Nếu đã hết chỉ tiêu, hệ thống báo lỗi chặn lại.
   - **Nếu từ chối:** Giảng viên nhập lý do từ chối và bấm từ chối $\rightarrow$ Trạng thái đơn chuyển thành **`REJECTED`**.
3. Trường hợp bị từ chối: Sinh viên nhận được thông báo kèm lý do từ chối, được xem lại lịch sử và được quyền nộp đơn mới cho GV khác (nếu còn hạn đăng ký).

### Bước 4: Trưởng bộ môn thẩm định, Cân bằng tải & Chốt danh sách (Cấp 2)
1. Khi hết hạn đăng ký hoặc khi các giảng viên đã hoàn tất duyệt sơ bộ, Trưởng bộ môn truy cập bảng tổng hợp phân bổ toàn khoa/bộ môn:
   - Rà soát số lượng sinh viên trên từng giảng viên để phát hiện tình trạng mất cân đối (người quá nhiều, người quá ít sinh viên).
   - Rà soát danh sách sinh viên chưa có GVHD (vẫn ở trạng thái `NOT_REGISTERED` hoặc bị `REJECTED` hết hạn).
2. Trưởng bộ môn thực hiện điều phối:
   - Với các sinh viên cần chuyển giáo viên để cân bằng tải: TBM chọn phân công lại sang giảng viên mới $\rightarrow$ Hệ thống tạo bản ghi mới với trạng thái **`ASSIGNED_BY_HOD`**.
   - Với các sinh viên chưa có GV: TBM chỉ định giảng viên trực tiếp $\rightarrow$ Hệ thống gán trạng thái **`ASSIGNED_BY_HOD`**.
   - Với các sinh viên đã hợp lý: Giữ nguyên trạng thái chờ chốt.
3. Trưởng bộ môn bấm **"Chốt danh sách & Công bố chính thức"**:
   - Tất cả các đơn ở `TEACHER_APPROVED` được chuyển thành **`HOD_APPROVED`**.
   - Hệ thống tự động tạo các bản ghi đề tài tốt nghiệp chính thức trong bảng `thesis_topic` (ràng buộc duy nhất `student_id` và `semester_id`).
   - Hệ thống gửi thông báo kết quả phân công chính thức đồng loạt đến toàn thể sinh viên và giảng viên.

### Bước 5: Chốt tên đề tài chính thức
1. Sau khi danh sách phân công GVHD được TBM công bố chính thức, sinh viên làm việc với GVHD được phân công.
2. Sinh viên được phép cập nhật lại tên đề tài chính thức (`name`) và mô tả mục tiêu trong bảng `thesis_topic` trước khi bước vào giai đoạn nộp đề cương.

# TÀI LIỆU CẤU HÌNH & ĐẶC TẢ CHẤM ĐIỂM RUBRIC ĐỒ ÁN TỐT NGHIỆP (TLU)

---

## I. TỔNG QUAN HỆ THỐNG ĐÁNH GIÁ ĐIỂM RUBRIC

Hệ thống đánh giá điểm đồ án tốt nghiệp Trường Đại học Thủy Lợi (TLU GPMS) được xây dựng theo **chuẩn Rubric phân tầng**, bảo đảm tính minh bạch, khách quan và phân định rõ ràng giữa các vai trò đánh giá trong từng học kỳ.

Hệ thống gồm 2 tầng tách biệt:
* **Tầng cấu hình theo học kỳ:** Mỗi học kỳ có các biểu mẫu Rubric cho 3 loại phiếu (`ADVISOR`, `EXAMINER`, `COUNCIL`). Mỗi cặp **(học kỳ, loại phiếu)** chỉ có **1 biểu mẫu đang active**, dùng **chung cho mọi ngành**. Mọi Trưởng ngành (`HEAD_OF_MAJOR`) đều có quyền tạo, sửa, kích hoạt và nhân bản biểu mẫu.
* **Tầng phiếu chấm của sinh viên:** Mỗi đầu điểm (hướng dẫn, phản biện, hội đồng) có các phiếu chấm riêng thuộc về đề tài của sinh viên đó. Giảng viên chấm bằng biểu mẫu đang active của học kỳ.

```mermaid
graph TD
    A["Học kỳ (Semester)"] --> B["Biểu mẫu Rubric (EvaluationTemplate)<br/>• 1 mẫu active / (kỳ, loại phiếu)<br/>• Dùng chung mọi ngành"]
    B --> L["Thang đo (EvaluationTemplateLevel)<br/>• 5 mức: tên + khoảng %<br/>• Cấu hình theo biểu mẫu"]
    B --> G1["Nhóm tiêu chí (EvaluationCriteriaGroup)"]
    G1 --> C["Tiêu chí (EvaluationCriteria)<br/>• Trọng số %<br/>• 5 mô tả ứng với 5 mức của thang đo"]

    D["Sinh viên / Đề tài (ThesisTopic)"] --> E["Phiếu chấm cá nhân (EvaluationSheet)"]
    B -. Áp dụng biểu mẫu .-> E
    F["Giảng viên chấm (Evaluator)"] --> E

    E --> G["Chi tiết điểm từng tiêu chí (EvaluationDetail)<br/>• Điểm 0 – 10, tối đa 1 chữ số thập phân<br/>• Ghi chú riêng cho tiêu chí"]
    D --> S["Điểm tổng kết (ThesisScore)<br/>• Điểm HD, PB, HĐ, tổng kết"]
    E -. Cập nhật khi nộp phiếu .-> S
```

---

## II. QUY TẮC NGHIỆP VỤ ĐÁNH GIÁ (BUSINESS RULES)

### 1. Số lượng phiếu chấm điểm theo từng đề tài (BR-07)
Mỗi đề tài sinh viên có tối đa **8 phiếu chấm điểm** độc lập:
* **01 Phiếu Hướng dẫn (`ADVISOR`):** Do Giảng viên hướng dẫn **chính** (`thesis_topic.lecturer`) chấm trong Giai đoạn 4. Giảng viên đồng hướng dẫn (`co_lecturer`) **không** có phiếu chấm.
* **02 Phiếu Phản biện (`EXAMINER`):** Do 02 Giảng viên phản biện độc lập chấm trong Giai đoạn 5.
* **05 Phiếu Hội đồng (`COUNCIL`):** Do **cả 05 thành viên** Hội đồng (Chủ tịch, Thư ký, 3 Ủy viên) chấm độc lập tại buổi bảo vệ (Giai đoạn 6).
  * Giảng viên phản biện đồng thời là thành viên Hội đồng nên chấm **2 phiếu riêng**: 1 phiếu `EXAMINER` và 1 phiếu `COUNCIL`.

> [!NOTE]
> * Tên loại phiếu dùng `EXAMINER` (khớp role `EXAMINER` — Giáo viên phản biện), **không** dùng `REVIEWER` để tránh nhầm với Giáo viên nhận xét đề cương (`COMMENTING_LECTURER`).
> * Giới hạn số phiếu mỗi loại (1 / 2 / 5) do **service kiểm tra**, ràng buộc duy nhất của bảng không chặn được.

### 2. Cách chấm và công thức tính điểm

| Bước | Cách tính | Làm tròn |
| :--- | :--- | :--- |
| **1. Điểm tiêu chí** | Giảng viên nhập điểm từ **0 đến 10**, tối đa **1 chữ số thập phân** (8.5 hợp lệ, 8.55 bị chặn). | Không cần (nhập đúng 1 chữ số). |
| **2. Tổng điểm phiếu** | $\sum (\text{Điểm tiêu chí} \times \text{Trọng số \%})$ | **Không làm tròn**, lưu đủ số lẻ. |
| **3. Điểm Hướng dẫn** | Tổng điểm của 1 phiếu GVHD. | Làm tròn **1 chữ số**. |
| **3. Điểm Phản biện** | Trung bình tổng điểm của 2 phiếu phản biện. | Làm tròn **1 chữ số**. |
| **3. Điểm Hội đồng** | Trung bình tổng điểm của các phiếu hội đồng **đã nộp** ($3 \le n \le 5$). | Làm tròn **1 chữ số**. |
| **4. Điểm Tổng kết ĐATN** | Tính từ **3 điểm thành phần đã làm tròn**. | Làm tròn **1 chữ số**. |

$$\text{Điểm Tổng kết ĐATN} = \frac{\text{Điểm Hướng dẫn} + \text{Điểm Phản biện} + \text{Điểm Hội đồng}}{3}$$

Trong đó:
* $\text{Điểm Hướng dẫn} = \text{round}_1(\text{Tổng điểm phiếu GVHD})$
* $\text{Điểm Phản biện} = \text{round}_1\left(\frac{\text{Tổng phiếu GVPB 1} + \text{Tổng phiếu GVPB 2}}{2}\right)$
* $\text{Điểm Hội đồng} = \text{round}_1\left(\frac{\sum_{i=1}^{n} \text{Tổng phiếu TVHĐ}_i}{n}\right) \quad (3 \le n \le 5,\ n = \text{số phiếu đã nộp})$

> [!NOTE]
> * Thang điểm 10. Làm tròn kiểu **HALF_UP** (VD: 4.95 → 5.0).
> * Cột "Điểm tối đa" của tiêu chí trên biểu mẫu chỉ để hiển thị phần đóng góp tối đa ($\text{Trọng số \%} \times 10$), **không** phải giới hạn khi chấm. Mọi tiêu chí đều chấm trên thang 0 – 10.
> * Mức đánh giá được suy ra từ điểm tiêu chí trên thang 10 (điểm × 10 = %) theo **thang đo của biểu mẫu** mà phiếu đang dùng, và **chỉ để hiển thị**, không lưu vào `EvaluationDetail`. VD với thang đo mặc định TLU: 8.4 điểm = 84% → **Giỏi**.
> * Thang đo chỉ ảnh hưởng tới **mức hiển thị**, không ảnh hưởng tới công thức tính điểm.

**Ví dụ:** Phiếu hướng dẫn có 5 tiêu chí với trọng số 20% / 30% / 25% / 15% / 10%, giảng viên chấm 8.6 / 9.1 / 9.3 / 8.4 / 9.8:

| Tiêu chí | Điểm (thang 10) | Trọng số | Đóng góp |
| :---: | :---: | :---: | :---: |
| 1 | 8.6 | 20% | 1.720 |
| 2 | 9.1 | 30% | 2.730 |
| 3 | 9.3 | 25% | 2.325 |
| 4 | 8.4 | 15% | 1.260 |
| 5 | 9.8 | 10% | 0.980 |
| **Tổng phiếu** | | **100%** | **9.015** |

→ Điểm Hướng dẫn = $\text{round}_1(9.015)$ = **9.0**.

### 3. Điều kiện tính Điểm Tổng kết
* Chỉ tính Điểm Tổng kết khi đã có đủ phiếu **đã nộp (`SUBMITTED`)**: **1** phiếu hướng dẫn, **2** phiếu phản biện và **ít nhất 3** phiếu hội đồng.
* Sau khi hết thời gian `DEFENSE_SESSION` mà vẫn thiếu phiếu, đề tài giữ trạng thái **"chưa có điểm"** (`final_score = null`).

### 4. Điều kiện qua phản biện
* So sánh trên **Điểm Phản biện đã làm tròn** (VD: trung bình 4.96 → 5.0 → đạt).
* Khi phiếu phản biện thứ 2 được nộp, hệ thống tự động xét:
  * **Điểm Phản biện ≥ 5.0:** đạt, `thesis_topic.current_stage` chuyển sang `STAGE_5_REVIEW_PASSED`, được ra bảo vệ trước Hội đồng.
  * **Điểm Phản biện < 5.0:** **tự động** chuyển `thesis_topic.status = DISQUALIFIED` và ghi `disqualification_reason`.

### 5. Thời gian chấm điểm
* Bổ sung 2 loại mốc mới vào `DeadlineType`: một mốc cho **chấm hướng dẫn** và một mốc cho **chấm phản biện**. Trưởng ngành đặt các mốc này như các deadline khác.
* Phiếu hội đồng chấm trong thời gian của mốc `DEFENSE_SESSION`.
* Ngoài thời gian chấm của loại phiếu tương ứng, hệ thống không cho tạo, sửa hoặc nộp phiếu.
* Không cho chấm đề tài có `status` là `DISQUALIFIED` hoặc `CANCELLED`.

### 6. Vòng đời biểu mẫu (EvaluationTemplate)
Biểu mẫu có 2 trạng thái, suy ra từ cột `is_active`:

| Trạng thái | `is_active` | Được làm gì |
| :--- | :--- | :--- |
| **Nháp (DRAFT)** | `false` | Thêm, sửa, xóa nhóm tiêu chí và tiêu chí; sửa thông tin biểu mẫu; **xóa luôn biểu mẫu**. |
| **Đang áp dụng (ACTIVE)** | `true` | **Chỉ xem.** Cấm thêm, sửa, xóa nhóm tiêu chí / tiêu chí; cấm xóa biểu mẫu. |

* Biểu mẫu mới tạo ra mặc định ở trạng thái **nháp** (`is_active = false`).
* **Tạo trước cho kỳ tới:** Trưởng ngành được tạo biểu mẫu cho học kỳ có `semester.status = UPCOMING` (chưa bắt đầu), kể cả bằng cách nhân bản từ kỳ trước.
  * Biểu mẫu của kỳ `UPCOMING` **luôn ở trạng thái nháp**: hệ thống **cấm kích hoạt** cho tới khi kỳ đó chuyển sang `ONGOING`.
  * **Mọi Trưởng ngành** (`HEAD_OF_MAJOR`) đều được sửa, xóa tiêu chí và xóa biểu mẫu nháp này, không chỉ người tạo. Lưu `updated_by` để biết ai sửa gần nhất.
  * Kỳ `COMPLETED` (đã kết thúc) không được tạo, sửa hay kích hoạt biểu mẫu.
* **Mỗi (học kỳ, loại phiếu) chỉ có đúng 1 biểu mẫu active.** Không được phép tồn tại 2 biểu mẫu active cùng loại phiếu trong 1 kỳ. Mỗi kỳ do đó có tối đa 3 biểu mẫu active (1 `ADVISOR`, 1 `EXAMINER`, 1 `COUNCIL`).
  * MySQL không có unique index có điều kiện nên service phải kiểm tra trong transaction và **khóa các bản ghi** cùng (học kỳ, loại phiếu) (VD: `SELECT ... FOR UPDATE`) để 2 request kích hoạt đồng thời không cùng thành công.
* Chỉ được kích hoạt khi:
  * Tổng trọng số các tiêu chí của biểu mẫu đúng **100%**.
  * Mỗi nhóm tiêu chí có **ít nhất 1** tiêu chí.
  * Thang đo hợp lệ (xem mục 6a).

### 6a. Thang đo đánh giá (5 mức) của biểu mẫu
* Mỗi biểu mẫu có **thang đo riêng gồm đúng 5 mức** (không thêm, không bớt). Trưởng ngành cấu hình được **tên mức** và **khoảng %** của từng mức khi biểu mẫu còn nháp.
* Biểu mẫu mới tạo được gán sẵn **thang đo mặc định TLU**:

| Thứ tự | Tên mức | Từ % | Đến % |
| :---: | :--- | :---: | :---: |
| 1 | Yếu | 0 | 39 |
| 2 | Trung bình | 40 | 54 |
| 3 | Khá | 55 | 69 |
| 4 | Giỏi | 70 | 84 |
| 5 | Xuất sắc | 85 | 100 |

* **Ràng buộc hợp lệ** (service kiểm tra khi lưu và khi kích hoạt):
  * Có đúng 5 mức, thứ tự 1 → 5, tên không rỗng và không trùng nhau.
  * Mức 1 bắt đầu từ **0**, mức 5 kết thúc ở **100**.
  * Các khoảng **liền nhau, không chồng, không hở**: `min_percent` của mức sau = `max_percent` của mức trước + 1; `min_percent ≤ max_percent`.
  * Khoảng % là số nguyên. Vì điểm tiêu chí có 1 chữ số thập phân nên % luôn là số nguyên (8.4 → 84%), không có giá trị rơi vào khe giữa 2 mức.
* Mô tả mức thứ *i* của mỗi tiêu chí (`level1_description` … `level5_description`) ứng với mức thứ *i* của thang đo. Đổi tên hay khoảng % của mức thì **giữ nguyên** mô tả đã nhập.
* Thang đo bị khóa cùng biểu mẫu: biểu mẫu active hoặc thuộc kỳ `COMPLETED` thì không sửa được thang đo.
* Nhân bản biểu mẫu thì sao chép luôn thang đo.
* **Trọng số và Điểm tối đa:** chỉ lưu `weight`. Điểm tối đa = `weight × total_max_score / 100`, tính ra khi hiển thị. Trên giao diện Trưởng ngành sửa ô nào thì ô kia tự cập nhật theo, nhưng gửi về BE chỉ có `weight`.
* Kích hoạt một biểu mẫu thì hệ thống tự tắt biểu mẫu đang active cùng (học kỳ, loại phiếu), trong cùng 1 transaction. Biểu mẫu bị tắt quay về trạng thái nháp.
* Muốn sửa tiêu chí của biểu mẫu đang active thì phải **nhân bản** nó ra bản nháp, sửa bản nháp, rồi kích hoạt bản nháp đó.
* Khi đã có phiếu `SUBMITTED` dùng biểu mẫu đang active: **cấm** đổi biểu mẫu active của (học kỳ, loại phiếu) đó.
* Khi đổi biểu mẫu active mà chỉ mới có phiếu `DRAFT`: các phiếu nháp chuyển sang biểu mẫu mới và **xóa điểm đã nhập**.
* Xóa biểu mẫu nháp thì xóa theo toàn bộ nhóm tiêu chí và tiêu chí của nó. Không xóa được nếu còn phiếu chấm trỏ tới biểu mẫu (trường hợp này không xảy ra nếu tuân thủ các rule trên, nhưng service vẫn kiểm tra).
* Hỗ trợ **nhân bản** biểu mẫu từ học kỳ trước sang học kỳ hiện tại (cùng loại phiếu), sao chép cả thang đo, nhóm tiêu chí và tiêu chí. Biểu mẫu nhân bản mặc định chưa active.
* Mỗi loại phiếu có **bộ tiêu chí riêng** (tên và nội dung khác nhau) nhưng **cùng cấu trúc**: thang đo 5 mức, nhóm tiêu chí, tiêu chí, trọng số, điểm tối đa (hiển thị), điểm đánh giá.

### 7. Vòng đời phiếu chấm (EvaluationSheet)
* Phiếu được tạo khi giảng viên **mở màn hình chấm lần đầu**. Lúc đó hệ thống kiểm tra:
  * Giảng viên đúng là người được phân công cho loại phiếu đó.
  * Đang trong thời gian chấm.
  * Rồi lấy phiếu đã có, hoặc tạo phiếu mới bằng biểu mẫu đang active của học kỳ.
* **`DRAFT`:** giảng viên đang nhập điểm dở dang, có thể chỉnh sửa tự do. Điểm chưa được tính vào điểm tổng kết.
* **`SUBMITTED`:** muốn nộp phải chấm **đủ mọi tiêu chí**. Tổng điểm phiếu do **server tính**, không nhận từ client.
* Phiếu đã nộp bị **khóa vĩnh viễn**, không ai được mở lại. Màn hình nộp phải hỏi xác nhận rõ ràng trước khi nộp.

---

## III. CHI TIẾT CÁC ENTITY TRONG CƠ SỞ DỮ LIỆU

> [!NOTE]
> Toàn bộ điểm số và trọng số dùng kiểu `BigDecimal` (cột `DECIMAL`), **không** dùng `Double`, để tránh sai số khi cộng số thực (VD: 1.5 + 0.3 + 1.4 có thể ra 3.1999999), ảnh hưởng tới ngưỡng phản biện 5.0.

### 1. Enum `EvaluationType` (Loại phiếu chấm)

| Giá trị | Ý nghĩa | Người chấm |
| :--- | :--- | :--- |
| `ADVISOR` | Phiếu hướng dẫn | GVHD chính (`thesis_topic.lecturer`) |
| `EXAMINER` | Phiếu phản biện | Giảng viên phản biện |
| `COUNCIL` | Phiếu hội đồng | Thành viên Hội đồng (Chủ tịch, Thư ký, Ủy viên) |

---

### 2. Entity `EvaluationTemplate` (Biểu mẫu Rubric theo học kỳ)
* **Bảng Database:** `evaluation_template`
* **Mục đích:** Quản lý mẫu phiếu chấm chuẩn cho từng loại phiếu (`ADVISOR`, `EXAMINER`, `COUNCIL`) trong từng học kỳ, dùng chung cho mọi ngành.
* **Quy tắc:** Mỗi cặp (`semester`, `type`) chỉ có tối đa 1 bản ghi `is_active = true`. MySQL không có unique index có điều kiện nên ràng buộc này do **service kiểm tra** trong transaction (có khóa bản ghi).
* `is_active = false` là biểu mẫu **nháp**, được sửa / xóa tự do; `is_active = true` thì biểu mẫu và toàn bộ tiêu chí **chỉ đọc** (xem mục II.6).

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh an toàn giao tiếp API |
| `semester` | `Semester` | `@ManyToOne`, Not Null | Học kỳ áp dụng biểu mẫu |
| `name` | `String (255)` | Not Null | Tên biểu mẫu (VD: *"Rubric đánh giá ĐATN - Cán bộ hướng dẫn"*) |
| `type` | `EvaluationType` | `@Enumerated(STRING)`, Not Null | Loại phiếu: `ADVISOR`, `EXAMINER`, `COUNCIL` |
| `is_active` | `Boolean` | Not Null, Default `false` | Biểu mẫu đang được dùng để chấm trong kỳ |
| `total_max_score` | `BigDecimal` (`DECIMAL(3,1)`) | Not Null, Default `10.0` | Thang điểm tối đa của biểu mẫu |
| `created_by` | `Account` | `@ManyToOne`, Not Null | Trưởng ngành tạo biểu mẫu |
| `updated_by` | `Account` | `@ManyToOne`, Nullable | Trưởng ngành sửa gần nhất |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

---

### 2a. Entity `EvaluationTemplateLevel` (Thang đo – 5 mức đánh giá của biểu mẫu)
* **Bảng Database:** `evaluation_template_level`
* **Mục đích:** Lưu tên và khoảng % của 5 mức đánh giá cho từng biểu mẫu (xem mục II.6a).
* **Ràng buộc duy nhất:** `@UniqueConstraint(columnNames = {"template_id", "level_order"})`. Mỗi biểu mẫu có đúng 5 bản ghi, `level_order` từ 1 đến 5 (service kiểm tra).
* Không cần `public_id`: API xác định mức bằng `public_id` của biểu mẫu và `level_order`.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `template` | `EvaluationTemplate` | `@ManyToOne`, Not Null | Thuộc biểu mẫu nào |
| `level_order` | `Integer` | Not Null, 1 – 5 | Thứ tự mức (1 = thấp nhất). Ứng với cột `level{n}_description` của tiêu chí |
| `name` | `String (50)` | Not Null | Tên mức (VD: *"Giỏi"*) |
| `min_percent` | `Integer` | Not Null, 0 – 100 | Cận dưới khoảng % (bao gồm) |
| `max_percent` | `Integer` | Not Null, 0 – 100 | Cận trên khoảng % (bao gồm) |

---

### 3. Entity `EvaluationCriteriaGroup` (Nhóm tiêu chí)
* **Bảng Database:** `evaluation_criteria_group`
* **Mục đích:** Lưu các nhóm tiêu chí lớn của biểu mẫu (VD: *"Chuyên cần, ý thức và thái độ"*). Tổng trọng số của nhóm **tính ra từ các tiêu chí con**, không lưu.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `template` | `EvaluationTemplate` | `@ManyToOne`, Not Null | Thuộc biểu mẫu nào |
| `display_order` | `Integer` | Not Null | Thứ tự nhóm trong biểu mẫu (1, 2, 3, 4...) |
| `name` | `String (255)` | Not Null | Tên nhóm tiêu chí |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

---

### 4. Entity `EvaluationCriteria` (Tiêu chí chấm chi tiết & 5 mức Rubric)
* **Bảng Database:** `evaluation_criteria`
* **Mục đích:** Lưu từng tiêu chí đánh giá trong nhóm, kèm 5 cột mô tả ứng với 5 mức của thang đo.
* **Điểm tối đa hiển thị** = $\text{weight} \times \text{total\_max\_score} / 100$ (VD: 15% → 1.5 điểm), **không lưu** vào DB.
* Tên và khoảng % của 5 mức lấy từ `EvaluationTemplateLevel` của biểu mẫu, **không** lưu theo từng tiêu chí và **không** viết cứng trong code (code chỉ giữ thang đo mặc định TLU để gán cho biểu mẫu mới).
* Đặt tên cột theo thứ tự mức (`level1` … `level5`) thay vì theo tên mức (`poor`, `fair`...), vì tên mức đổi được.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `group` | `EvaluationCriteriaGroup` | `@ManyToOne`, Not Null | Thuộc nhóm tiêu chí nào |
| `display_order` | `Integer` | Not Null | Thứ tự tiêu chí trong nhóm (VD: 2.1 → `1`, 2.2 → `2`) |
| `name` | `String (500)` | Not Null | Tên tiêu chí (VD: *"Thực hiện các nội dung theo đúng đề cương"*) |
| `weight` | `BigDecimal` (`DECIMAL(5,2)`) | Not Null, `> 0` | Trọng số phần trăm (VD: `15.00` tương ứng 15%) |
| `level1_description` | `String (TEXT)` | Nullable | Mô tả ứng với mức 1 của thang đo (mặc định **Yếu**, 0% - 39%) |
| `level2_description` | `String (TEXT)` | Nullable | Mô tả ứng với mức 2 (mặc định **Trung bình**, 40% - 54%) |
| `level3_description` | `String (TEXT)` | Nullable | Mô tả ứng với mức 3 (mặc định **Khá**, 55% - 69%) |
| `level4_description` | `String (TEXT)` | Nullable | Mô tả ứng với mức 4 (mặc định **Giỏi**, 70% - 84%) |
| `level5_description` | `String (TEXT)` | Nullable | Mô tả ứng với mức 5 (mặc định **Xuất sắc**, 85% - 100%) |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

---

### 5. Entity `EvaluationSheet` (Phiếu chấm điểm của Giảng viên)
* **Bảng Database:** `evaluation_sheet`
* **Mục đích:** Lưu phiếu chấm thực tế của một Giảng viên cụ thể chấm cho một Đề tài sinh viên.
* **Ràng buộc duy nhất:** `@UniqueConstraint(columnNames = {"thesis_topic_id", "evaluator_id", "type"})` $\rightarrow$ Một giảng viên chỉ chấm duy nhất 1 phiếu cho 1 sinh viên trong cùng 1 loại phiếu.
* `type` luôn **bằng** `template.type`. Vẫn giữ cột `type` vì nó nằm trong ràng buộc duy nhất.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh phiếu chấm |
| `thesis_topic` | `ThesisTopic` | `@ManyToOne`, Not Null | Đề tài / Sinh viên được đánh giá |
| `evaluator` | `Teacher` | `@ManyToOne`, Not Null | Cán bộ chấm điểm (GVHD, GVPB, Thành viên Hội đồng) |
| `template` | `EvaluationTemplate` | `@ManyToOne`, Not Null | Biểu mẫu Rubric được áp dụng |
| `type` | `EvaluationType` | `@Enumerated(STRING)`, Not Null | Loại phiếu: `ADVISOR`, `EXAMINER`, `COUNCIL` |
| `general_comment` | `String (TEXT)` | Nullable | Nhận xét tổng quát của cán bộ chấm điểm |
| `total_score` | `BigDecimal` (`DECIMAL(8,5)`) | Nullable | Tổng điểm phiếu = $\sum (\text{score} \times \text{weight} / 100)$, **không làm tròn**. Server tính khi nộp, `null` khi đang nháp. |
| `status` | `EvaluationSheetStatus`| `@Enumerated(STRING)`, Not Null | `DRAFT` (lưu tạm) hoặc `SUBMITTED` (chính thức, khóa vĩnh viễn) |
| `submitted_at` | `LocalDateTime` | Nullable | Thời điểm cán bộ nộp phiếu chấm chính thức |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo phiếu |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

> [!IMPORTANT]
> * **`DRAFT`:** Giảng viên đang nhập điểm dở dang, có thể chỉnh sửa tự do. Điểm chưa được tính vào điểm tổng kết.
> * **`SUBMITTED`:** Giảng viên đã xác nhận nộp chính thức. Phiếu **khóa vĩnh viễn**, không ai mở lại được. Hệ thống cập nhật `ThesisScore`.

---

### 6. Entity `EvaluationDetail` (Chi tiết điểm từng tiêu chí)
* **Bảng Database:** `evaluation_detail`
* **Mục đích:** Lưu điểm cụ thể giảng viên chấm cho từng tiêu chí trên phiếu.
* **Ràng buộc duy nhất:** `@UniqueConstraint(columnNames = {"sheet_id", "criteria_id"})` $\rightarrow$ Chống trùng lặp tiêu chí trên cùng một phiếu chấm.
* Không cần `public_id`: API xác định dòng điểm bằng `public_id` của phiếu và của tiêu chí.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `evaluation_sheet` | `EvaluationSheet` | `@ManyToOne`, Not Null | Thuộc về phiếu chấm nào |
| `criteria` | `EvaluationCriteria` | `@ManyToOne`, Not Null | Tiêu chí được chấm điểm |
| `score` | `BigDecimal` (`DECIMAL(3,1)`) | Not Null | Điểm đánh giá trên **thang 10**: $0 \le \text{score} \le 10$, tối đa 1 chữ số thập phân |
| `note` | `String (TEXT)` | Nullable | Ghi chú hoặc giải trình riêng cho tiêu chí này |

---

### 7. Entity `ThesisScore` (Điểm tổng kết của đề tài)
* **Bảng Database:** `thesis_score`
* **Mục đích:** Lưu 3 điểm thành phần và điểm tổng kết của đề tài, để xem danh sách và xuất báo cáo không phải cộng lại toàn bộ phiếu. Được cập nhật mỗi khi có phiếu chấm của đề tài được nộp.
* **Quan hệ:** 1-1 với `thesis_topic` (unique `thesis_topic_id`).

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `thesis_topic` | `ThesisTopic` | `@OneToOne`, Unique, Not Null | Đề tài được tổng hợp điểm |
| `advisor_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Hướng dẫn (đã làm tròn 1 chữ số) |
| `examiner_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Phản biện (đã làm tròn), chỉ có khi đủ 2 phiếu |
| `examiner_passed` | `Boolean` | Nullable | `true` nếu Điểm Phản biện ≥ 5.0; `null` khi chưa đủ phiếu |
| `council_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Hội đồng (đã làm tròn), chỉ có khi có ít nhất 3 phiếu |
| `final_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Tổng kết ĐATN; `null` = "chưa có điểm" |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm cập nhật gần nhất |

---

## IV. MẪU PHIẾU THAM CHIẾU

* Mẫu phiếu chấm **Hướng dẫn** chuẩn TLU: xem [`TeamplatePhieuCham.md`](TeamplatePhieuCham.md) (4 nhóm 20% / 30% / 40% / 10%, 9 tiêu chí, kèm mô tả 5 mức).
* Mẫu phiếu **Phản biện** và **Hội đồng** có tên và nội dung tiêu chí riêng nhưng **cùng cấu trúc** (nhóm tiêu chí, tiêu chí, trọng số, điểm tối đa hiển thị, điểm đánh giá).

---

## V. PHỤ THUỘC CHƯA CÓ TRONG CODE

* Module **Hội đồng** (thành lập hội đồng, phân công thành viên, gán sinh viên) chưa được xây dựng.
* Chức năng **phân công Giảng viên phản biện** chưa được xây dựng.
* `DeadlineType` chưa có 2 mốc chấm hướng dẫn và chấm phản biện.
* $\rightarrow$ Phiếu `ADVISOR` có thể làm trước. Phiếu `EXAMINER` và `COUNCIL` chỉ chấm được sau khi có các module trên, vì cần biết giảng viên nào được phân công chấm.

---

## VI. ĐẶC TẢ GIAO DIỆN (FRONTEND)

### 1. Nguyên tắc chung
* **Công nghệ:** hệ thống component tự dựng theo phong cách shadcn/ui, dùng Tailwind CSS v4 + Class Variance Authority (CVA) + Lucide React. **Không** dùng Ant Design, MUI, Chakra UI hay Radix UI → Dialog, Panel, Tooltip tự xử lý focus trap, phím `Esc` và thuộc tính `aria-*`.
* **Thiết bị:** tối ưu cho **máy tính / laptop** (màn hình rộng, bàn phím). Không cần tối ưu cảm ứng.
* **Rule nằm ở BE:** FE không tự suy luận quyền hay trạng thái mà hiển thị theo cờ BE trả về:
  * `GET /templates/{id}` → `displayStatus` (`DRAFT` / `ACTIVE` / `CLOSED`), `canEdit`, `canActivate`, `activateBlockedReason`.
  * `GET /sheets/{id}` → `canEdit`, `readonlyReason`.
* **Hiển thị số:** dấu phẩy thập phân kiểu Việt Nam (`8,5`). Giá trị `null` hiển thị **"Chưa có điểm"**, không để trống, không hiện `0`.
* **Component dùng chung (CVA variants):** `Badge` (`draft` / `active` / `closed` / `submitted` / `disqualified`), `ScoreInput`, `WeightBar`, `ConfirmDialog`, `ReadonlyBanner`, `Breadcrumb`, `StickyActionBar`.
* **Mỗi màn một việc (danh sách → chi tiết):** màn danh sách chỉ để xem tổng quan và chọn; màn chi tiết chỉ để sửa / chấm **một** đối tượng, chiếm toàn bộ chiều rộng. Mỗi màn có URL riêng (mở tab mới, gửi link, F5 không mất chỗ). Màn chi tiết có `Breadcrumb` và nút ← quay lại danh sách; rời màn khi còn thay đổi chưa lưu thì hỏi xác nhận.

| Vai trò | Màn danh sách | Màn chi tiết |
| :--- | :--- | :--- |
| Trưởng ngành | `/rubric/templates?semester={id}` – Danh sách biểu mẫu trong kỳ | `/rubric/templates/{publicId}` – Cấu hình 1 biểu mẫu |
| Giảng viên | `/grading?semester={id}&type={ADVISOR\|EXAMINER\|COUNCIL}` – Danh sách sinh viên cần chấm | `/grading/sheets/{publicId}` – Phiếu chấm của 1 sinh viên |

### 2. Trạng thái hiển thị của biểu mẫu (suy ra, không lưu DB)

| `is_active` | `semester.status` | Hiển thị | Thao tác |
| :--- | :--- | :--- | :--- |
| `false` | `UPCOMING` | **Nháp** + banner "Kỳ chưa bắt đầu, chưa kích hoạt được" | Sửa, xóa; nút Kích hoạt có icon khóa kèm lý do |
| `false` | `ONGOING` | **Nháp** | Sửa, xóa, kích hoạt |
| `true` | `ONGOING` | **Đang áp dụng** | Chỉ xem; nút **Nhân bản để sửa** |
| bất kỳ | `COMPLETED` | **Đã kết thúc** | Chỉ xem, không có nút thao tác |

### 3. Cấu hình biểu mẫu (Trưởng ngành) – 2 màn

#### 3a. Màn Danh sách biểu mẫu trong kỳ
* **API:** `GET /templates?semesterId={id}` trả danh sách rút gọn (không kèm tiêu chí): `publicId`, `name`, `evaluationType`, `displayStatus`, `totalWeight`, `groupCount`, `criteriaCount`, `isValid`, `updatedBy`, `updatedAt`, `sheetCount` (số phiếu đang dùng biểu mẫu).
* **Đầu trang:** tiêu đề "Cấu hình phiếu chấm", ô chọn học kỳ (kèm badge trạng thái kỳ, mặc định kỳ `ONGOING`), nút **Tạo biểu mẫu** (chọn loại phiếu trong hộp thoại) và **Nhân bản từ kỳ trước**. Kỳ `COMPLETED` ẩn 2 nút này.
* **Dải tổng quan 3 thẻ** (Hướng dẫn / Phản biện / Hội đồng): mỗi thẻ cho biết biểu mẫu đang áp dụng của loại đó, hoặc cảnh báo amber "Chưa có biểu mẫu áp dụng" nếu kỳ đang diễn ra mà chưa kích hoạt. Bấm thẻ thì lọc bảng bên dưới theo loại đó.
* **Bảng biểu mẫu**, nhóm theo loại phiếu, biểu mẫu active đứng đầu mỗi nhóm. Cột: Tên · Trạng thái (badge) · Tổng trọng số (đỏ nếu ≠ 100%) · Số tiêu chí · Sửa gần nhất · Thao tác.
  * Nháp mà chưa hợp lệ (`isValid=false`) hiện icon cảnh báo cạnh tên, tooltip "Chưa đủ điều kiện kích hoạt".
  * Thao tác: **Mở** (bấm cả dòng cũng được) · menu `⋯` gồm Nhân bản, Xóa (chỉ biểu mẫu nháp).
  * **Không** kích hoạt từ danh sách: kích hoạt cần kiểm tra lỗi và chỉ ra chỗ sai, nên làm ở màn chi tiết.
* Loại phiếu chưa có biểu mẫu: dòng trống "Chưa có biểu mẫu" kèm nút Tạo mới / Nhân bản từ kỳ trước.
* Tạo hoặc nhân bản xong thì **chuyển thẳng sang màn chi tiết** của biểu mẫu mới.

#### 3b. Màn Chi tiết biểu mẫu
* **API:** `GET /templates/{publicId}` trả cả cây (thang đo, nhóm, tiêu chí) và các cờ ở mục 1.
* **Đầu trang (gọn, 2 dòng):**
  * Dòng 1: `Breadcrumb` "Cấu hình phiếu chấm › HK1 2026-2027 › Phiếu hướng dẫn", nút ← quay lại.
  * Dòng 2: tên biểu mẫu (sửa được khi nháp) + badge trạng thái + chấm "Chưa lưu" nếu có thay đổi · `WeightBar` thu nhỏ (VD `90% / 100%`) · "Sửa gần nhất: {updated_by} lúc {updated_at}" · menu `⋯` (Nhân bản, Xóa).
  * `ReadonlyBanner` (nếu chỉ đọc) nằm ngay dưới, kèm nút **Nhân bản để sửa** với biểu mẫu active.
* **2 tab** để mỗi lúc chỉ thấy một phần:
  * **Tab "Tiêu chí đánh giá"** (mặc định): bảng ma trận Rubric chiếm toàn bộ chiều rộng (mô tả bên dưới).
  * **Tab "Thang đo đánh giá"**: 5 ô, mỗi ô gồm tên mức, từ %, đến %. Có thanh trực quan 0 → 100% chia 5 đoạn màu và nút "Khôi phục thang đo mặc định TLU". Lỗi khoảng chồng / hở hiện ngay khi gõ.
  * Tab đang có lỗi hiện chấm đỏ trên nhãn tab.
* **Thanh thao tác dính đáy** (`StickyActionBar`): tóm tắt lỗi ("2 lỗi cần sửa", bấm thì nhảy tới lỗi đầu tiên) · nút **Lưu thay đổi** · nút **Kích hoạt**. Biểu mẫu chỉ đọc thì không hiện thanh này.
* **Bảng ma trận Rubric** giống phiếu giấy của trường. Cột: Tiêu chí đánh giá · 5 cột mức (tiêu đề = tên mức + khoảng %, lấy từ thang đo) · Trọng số · Điểm tối đa · Điểm đánh giá.
    * Dòng nhóm (tiêu chí lớn): tên nhóm, tổng trọng số và tổng điểm tối đa của nhóm (tính ra). Dòng cuối "TỔNG": 100% · 10,0.
    * Dòng tiêu chí (tiêu chí nhỏ, đánh số 1.1, 1.2... tự động): tên, 5 ô mô tả mức, trọng số, điểm tối đa.
    * Ở biểu mẫu nháp, mọi ô **sửa trực tiếp trong bảng**. Trọng số và điểm tối đa đồng bộ hai chiều (sửa 5% thì điểm tối đa thành 0,5 và ngược lại). Cột "Điểm đánh giá" được thay bằng cột thao tác (kéo thả `display_order`, xóa).
    * Ô mô tả còn trống có placeholder và viền nhắc. Nhóm chưa có tiêu chí hiện lỗi ngay tại chỗ: "Nhóm cần ít nhất 1 tiêu chí".
* **Lưu:** sửa trên màn hình rồi bấm **Lưu thay đổi** một lần.
  * FE giữ cả cây biểu mẫu trong state, có cờ chưa lưu và cảnh báo khi rời trang (`beforeunload` + chặn chuyển route).
  * BE nhận cả cây qua `PUT /templates/{id}` và validate trong 1 transaction.
  * Dùng optimistic lock (`@Version`): khi 2 Trưởng ngành sửa cùng lúc, BE trả `409` → FE báo "Biểu mẫu vừa được người khác sửa. Tải lại để xem bản mới".
* **Kích hoạt:**
  * Nút luôn bấm được (trừ kỳ `UPCOMING`/`COMPLETED`). Nếu chưa hợp lệ thì chuyển sang tab chứa lỗi và cuộn tới chỗ lỗi đầu tiên.
  * Còn thay đổi chưa lưu thì hỏi "Lưu rồi kích hoạt?" (kích hoạt luôn áp dụng bản đã lưu).
  * Hộp xác nhận nêu rõ: "Biểu mẫu {X} đang áp dụng sẽ bị tắt. {N} phiếu nháp sẽ chuyển sang biểu mẫu mới và mất điểm đã nhập". BE cung cấp số `N` trước khi xác nhận.
  * Nếu đã có phiếu `SUBMITTED` thì hiện lý do không đổi được biểu mẫu.

### 4. Chấm điểm (Giảng viên) – 2 màn

#### 4a. Màn Danh sách sinh viên cần chấm
* **API:** `GET /grading/assignments?semesterId={id}&type={type}` trả mỗi dòng: thông tin sinh viên + đề tài, `thesisStatus`, `sheetPublicId` (null nếu chưa mở phiếu), `sheetStatus` (`NOT_STARTED` / `DRAFT` / `SUBMITTED`, `NOT_STARTED` chỉ là giá trị hiển thị, không lưu DB), `gradedCount`, `totalCriteria`, `totalScore` (chỉ khi đã nộp), `canGrade`, `readonlyReason`. Giảng viên chỉ thấy sinh viên được phân công cho mình.
* **Đầu trang:** tiêu đề "Chấm điểm đồ án", ô chọn học kỳ, **tab loại phiếu** chỉ hiện những loại giảng viên có phân công (Hướng dẫn / Phản biện / Hội đồng), mỗi tab kèm số lượng.
* **Dải tóm tắt:** hạn chấm của loại phiếu đang xem ("Hạn chấm: 20/12/2026 · còn 5 ngày", ngoài hạn thì đỏ) và 3 chip đếm **Chưa chấm x · Đang nháp y · Đã nộp z**. Bấm chip thì lọc bảng.
* **Bảng sinh viên** kèm ô tìm theo tên / mã SV. Cột: STT · Họ tên · Mã SV · Lớp · Tên đề tài (cắt 1 dòng, tooltip đầy đủ) · Trạng thái phiếu (badge) · Tiến độ "x/9 tiêu chí" (thanh nhỏ) · Điểm (chỉ khi đã nộp) · Thao tác.
  * Nút thao tác đổi theo trạng thái: **Chấm điểm** (chưa chấm) · **Tiếp tục chấm** (nháp) · **Xem phiếu** (đã nộp hoặc chỉ đọc).
  * Sắp xếp mặc định: việc cần làm lên trước (Nháp → Chưa chấm → Đã nộp).
  * Đề tài bị loại / đã hủy hiện badge xám, nút "Xem phiếu".
* Bấm **Chấm điểm** lần đầu thì FE gọi `POST` lấy hoặc tạo phiếu rồi chuyển sang màn 4b. Không có nút "Tạo phiếu" riêng.

#### 4b. Màn Phiếu chấm của một sinh viên
* **Đầu phiếu (gọn):**
  * Dòng 1: `Breadcrumb` "Chấm điểm › Phiếu hướng dẫn › {Họ tên}", nút ← quay lại danh sách, nút **‹ Sinh viên trước** / **Sinh viên tiếp ›** (theo thứ tự trong danh sách đang lọc) để chấm liên tục không phải quay ra.
  * Dòng 2: họ tên, mã SV, lớp · tên đề tài · badge trạng thái · tiến độ "Đã chấm x/9 tiêu chí". Thông tin phụ (ngành, hạn chấm) để trong nút "Chi tiết" mở ra khi cần.
* **Bảng ma trận Rubric** giống phiếu giấy (cùng component với màn cấu hình, ở chế độ chấm): Tiêu chí · 5 cột mô tả mức · Trọng số · Điểm tối đa · **Điểm đánh giá (thang 10)**.
  * Phím `Tab` / `Enter` nhảy sang ô điểm tiếp theo.
  * Ô điểm kiểm tra ngay khi gõ: 0–10, tối đa 1 chữ số thập phân. BE vẫn validate lại.
  * Nhập điểm thì **ô mô tả của mức tương ứng được tô sáng**. Mức suy ra theo thang đo của biểu mẫu (BE trả kèm phiếu) để FE và BE không lệch nhau.
  * Bấm vào ô mô tả một mức thì điền điểm gợi ý (cận dưới của mức, VD Giỏi 70% → 7,0) và focus ô điểm.
  * Dưới ô điểm hiện phần đóng góp (VD "→ 0,43 / 0,5"); dòng nhóm hiện tổng đóng góp tạm tính của nhóm.
  * Mỗi tiêu chí có ô ghi chú riêng (thu gọn, bấm mới mở).
* **Nhận xét chung** ở cuối bảng.
* **Thanh thao tác dính đáy** (`StickyActionBar`): "Tổng phiếu (tạm tính)" chỉ để tham khảo (con số chính thức lấy từ response của server sau khi nộp) · "Đã lưu lúc …" · nút **Lưu nháp** · nút **Nộp phiếu**.
* **Lưu nháp:** **chỉ lưu khi bấm nút** "Lưu nháp" (hỗ trợ `Ctrl+S`). Rời màn (quay lại, sang sinh viên khác) mà chưa lưu thì hỏi "Lưu nháp / Bỏ thay đổi / Ở lại".
* **Nộp phiếu:**
  * Còn thiếu tiêu chí thì cuộn tới tiêu chí chưa chấm, không mở hộp xác nhận.
  * Hộp xác nhận: "Sau khi nộp, phiếu bị khóa vĩnh viễn và không ai mở lại được", hiện tổng phiếu và điểm sau làm tròn, có checkbox "Tôi đã kiểm tra lại toàn bộ điểm".
  * Nộp xong: phiếu chuyển chỉ đọc, toast kèm nút **Chấm sinh viên tiếp theo** (sinh viên kế tiếp chưa nộp); không còn ai thì quay về danh sách.
* **Chỉ đọc** khi: phiếu đã nộp, ngoài thời gian chấm, đề tài `DISQUALIFIED` / `CANCELLED`. Hiện `ReadonlyBanner` với lý do từ `readonlyReason`.

### 5. Màn Tổng hợp Hội đồng (Chủ tịch, Thư ký)
* Thành viên Hội đồng và GVPB **chỉ thấy phiếu của mình**. Chủ tịch và Thư ký có thêm màn tổng hợp.
* Danh sách sinh viên của buổi bảo vệ, mỗi dòng gồm:
  * Tiến độ nộp: "3/5 thành viên đã nộp".
  * Điểm từng thành viên (**chỉ phiếu đã nộp**; phiếu nháp hiện "Đang chấm").
  * Điểm Hội đồng tạm tính khi đã có ít nhất 3 phiếu nộp.
* Phụ thuộc module Hội đồng (mục V), làm sau phiếu `ADVISOR`.

### 6. Màn Điểm của Sinh viên
* Sinh viên **chỉ thấy điểm cuối của từng đầu điểm** (đọc từ `ThesisScore`), **không** thấy từng phiếu, điểm từng tiêu chí hay nhận xét của từng giảng viên. BE phải chặn quyền: sinh viên không gọi được API `EvaluationSheet`.
* Điểm hiện **ngay khi có**, không cần Trưởng ngành công bố.

```
Điểm hướng dẫn:  8,5
Điểm phản biện:  8,8   (trung bình 2 GV phản biện)
Điểm hội đồng:   Chưa có điểm
Điểm tổng kết:   Chưa có điểm
```

* **Đề tài bị loại** (`DISQUALIFIED` vì Điểm Phản biện < 5,0): hiện badge **"Không đạt phản biện"** và lý do (`disqualification_reason`). Điểm hướng dẫn và điểm phản biện vẫn hiển thị. Điểm hội đồng và điểm tổng kết hiện **"Không xét"** thay vì "Chưa có điểm", vì sinh viên không được ra bảo vệ.

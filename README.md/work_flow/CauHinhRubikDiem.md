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
    B --> G1["Nhóm tiêu chí (EvaluationCriteriaGroup)"]
    G1 --> C["Tiêu chí (EvaluationCriteria)<br/>• Trọng số %<br/>• 5 mức mô tả chuẩn TLU"]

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
> * Mức đánh giá (Yếu / Trung bình / Khá / Giỏi / Xuất sắc) được suy ra từ điểm tiêu chí trên thang 10 và **chỉ để hiển thị**, không lưu vào DB. VD: 8.4 điểm = 84% → **Giỏi**.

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
* Biểu mẫu mới tạo ra mặc định **chưa active** (`is_active = false`).
* Chỉ được kích hoạt khi:
  * Tổng trọng số các tiêu chí của biểu mẫu đúng **100%**.
  * Mỗi nhóm tiêu chí có **ít nhất 1** tiêu chí.
* Kích hoạt một biểu mẫu thì hệ thống tự tắt các biểu mẫu khác cùng (học kỳ, loại phiếu), trong cùng 1 transaction.
* Khi đã có phiếu `SUBMITTED` dùng biểu mẫu đang active:
  * **Cấm** đổi biểu mẫu active của (học kỳ, loại phiếu) đó.
  * **Cấm** sửa, xóa nhóm tiêu chí và tiêu chí của biểu mẫu đó.
* Khi đổi biểu mẫu active mà chỉ mới có phiếu `DRAFT`: các phiếu nháp chuyển sang biểu mẫu mới và **xóa điểm đã nhập**.
* Hỗ trợ **nhân bản** biểu mẫu từ học kỳ trước sang học kỳ hiện tại (cùng loại phiếu). Biểu mẫu nhân bản mặc định chưa active.
* Mỗi loại phiếu có **bộ tiêu chí riêng** (tên và nội dung khác nhau) nhưng **cùng cấu trúc**: nhóm tiêu chí, tiêu chí, trọng số, điểm tối đa (hiển thị), điểm đánh giá.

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
* **Quy tắc:** Mỗi cặp (`semester`, `type`) chỉ có tối đa 1 bản ghi `is_active = true`. MySQL không có unique index có điều kiện nên ràng buộc này do **service kiểm tra** trong transaction.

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
* **Mục đích:** Lưu từng tiêu chí đánh giá trong nhóm, kèm 5 cột mô tả mức độ đạt chuẩn của Đại học Thủy Lợi.
* **Điểm tối đa hiển thị** = $\text{weight} \times \text{total\_max\_score} / 100$ (VD: 15% → 1.5 điểm), **không lưu** vào DB.
* Ranh giới 5 mức (0–39%, 40–54%, 55–69%, 70–84%, 85–100%) là **hằng số chung** trong code, không lưu theo từng tiêu chí.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `group` | `EvaluationCriteriaGroup` | `@ManyToOne`, Not Null | Thuộc nhóm tiêu chí nào |
| `display_order` | `Integer` | Not Null | Thứ tự tiêu chí trong nhóm (VD: 2.1 → `1`, 2.2 → `2`) |
| `name` | `String (500)` | Not Null | Tên tiêu chí (VD: *"Thực hiện các nội dung theo đúng đề cương"*) |
| `weight` | `BigDecimal` (`DECIMAL(5,2)`) | Not Null, `> 0` | Trọng số phần trăm (VD: `15.00` tương ứng 15%) |
| `poor_description` | `String (TEXT)` | Nullable | Mô tả mức độ **Yếu** (0% - 39%) |
| `fair_description` | `String (TEXT)` | Nullable | Mô tả mức độ **Trung bình** (40% - 54%) |
| `good_description` | `String (TEXT)` | Nullable | Mô tả mức độ **Khá** (55% - 69%) |
| `very_good_description`| `String (TEXT)` | Nullable | Mô tả mức độ **Giỏi** (70% - 84%) |
| `excellent_description`| `String (TEXT)` | Nullable | Mô tả mức độ **Xuất sắc** (85% - 100%) |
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

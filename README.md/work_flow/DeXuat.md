# Đề xuất cải tiến và chuẩn hóa kiến trúc Database & Backend (Giai đoạn 1)

---

## 1. Mục đích tài liệu

Tài liệu này tổng hợp toàn bộ các đề xuất sửa đổi và chuẩn hóa cấu trúc Database, các Entity JPA, Enum và logic xử lý Backend phục vụ **Giai đoạn 1: Đăng ký GVHD & Đề tài** tại Khoa CNTT - ĐH Thủy Lợi, dựa trên kiến trúc thống nhất:

> **Thống nhất Hướng 1:** Bảng `thesis_topic` là bảng nguồn duy nhất đại diện cho việc sinh viên có đồ án trong kỳ (`UK(student_id, semester_id)`), được khởi tạo ngay khi Trưởng bộ môn import danh sách sinh viên đủ điều kiện từ Excel. Bảng `advisor_registration` thuần túy lưu các lá đơn đăng ký GVHD của sinh viên.

Mục tiêu chính:
- Khắc phục các xung đột và hạn chế trong thiết kế trước đó (không cần đẻ thêm bảng `semester_student`, loại bỏ các bản ghi giữ chỗ ảo `NOT_REGISTERED` trong bảng đơn đăng ký).
- Đảm bảo tính toàn vẹn dữ liệu (Data Integrity) và tuân thủ chặt chẽ các quy tắc nghiệp vụ (BR-01, BR-02, BR-11).
- Tối ưu hóa cho quy trình vận hành thực tế: Import sinh viên đủ điều kiện từ Excel, sinh viên nộp/đổi GVHD khi chờ duyệt, TBM điều phối cân bằng tải và chốt danh sách chính thức.

---

## 2. Bảng tổng hợp các đề xuất sửa đổi

| STT | Thành phần | Trạng thái trước | Đề xuất sửa đổi (Hướng 1) | Mục đích & Lợi ích |
| :---: | :--- | :--- | :--- | :--- |
| **1** | **`ThesisTopic`** *(Entity/Table)* | Chỉ tạo sau khi duyệt đơn; `lecturer_id` và `name` đang để `nullable = false` | - Khởi tạo ngay khi TBM import Excel.<br>- Chuyển `lecturer_id` và `name` sang cho phép `NULL`.<br>- Bổ sung `UK(student_id, semester_id)`. | Giữ vai trò bảng gốc duy nhất quản lý đồ án trong kỳ (BR-01), không cần thêm bảng `semester_student`. |
| **2** | **`ThesisStage`** *(Enum)* | Bắt đầu từ `STAGE_1_ADVISOR_ASSIGNED` | Bổ sung mốc khởi đầu:<br>`STAGE_1_REGISTERING_ADVISOR("Đang đăng ký GVHD", 0)` | Thể hiện trạng thái ngay sau khi import Excel (đang trong quá trình đăng ký GVHD). |
| **3** | **`AdvisorRegistration`** *(Entity/Table)* | Có trường `rejection_reason` bắt buộc | - Bỏ trường `rejection_reason` (GV không cần nêu lý do khi từ chối).<br>- Chỉ lưu các lá đơn thực sự do SV nộp (`PENDING`). | Giữ bảng đơn đăng ký sạch sẽ, đúng ngữ nghĩa là Transaction nộp đơn, không chứa bản ghi ảo. |
| **4** | **`RegistrationStatus`** *(Enum)* | Có `CANCELLED` | Bỏ `CANCELLED`, giữ: `PENDING`, `TEACHER_APPROVED`, `REJECTED`, `HOD_APPROVED`, `ASSIGNED_BY_HOD` | Thể hiện đầy đủ quy trình phê duyệt 2 cấp (GV tiếp nhận sơ bộ $\rightarrow$ TBM chốt/phân công lại). |
| **5** | **`teacher` vs `semester_advisor`** | Bảng `teacher` lưu cứng cột `amount` gây xung đột với `semester_advisor.max_students` | - Không dùng `teacher.amount` để check hạn mức.<br>- Dùng `semester_advisor.max_students` làm nguồn chân lý duy nhất (Single Source of Truth). | Giải quyết xung đột chỉ tiêu; linh hoạt thay đổi hạn mức theo từng học kỳ. |
| **6** | **`advisor_quota_rule`** *(Đề xuất mới)* | Chưa có cơ chế tự động gợi ý chỉ tiêu theo cấp bậc | Thêm bảng hoặc service cấu hình định mức theo học vị (TS, ThS...) và đơn vị (trong/ngoài trường) | Giúp TBM tự động điền `max_students` khi khởi tạo danh sách GVHD trong kỳ mới. |
| **7** | **`deadline`** *(Entity/Table)* | Chỉ có cột text `name` (như *"Đăng ký GVHD"*) | Thêm cột `type` kiểu Enum `DeadlineType` | Giúp Backend kiểm tra đóng/mở cổng nộp đơn chính xác, tránh rủi ro so sánh chuỗi text. |
| **8** | **Kiểm soát cổng giai đoạn** *(Stage-Gate Pipeline)* | `thesis_topic` chưa theo dõi mốc giai đoạn, chưa có cờ đình chỉ đồ án | - Quản lý qua `current_stage` (Enum `ThesisStage`).<br>- Thêm trạng thái `DISQUALIFIED` vào `TopicStatus`.<br>- Cơ chế khóa tự động khi sinh viên quá hạn. | Ngăn chặn sinh viên chưa hoàn thành hoặc quá hạn ở giai đoạn trước đi tiếp vào các giai đoạn sau. |

---

## 3. Chi tiết các đề xuất sửa đổi

### 3.1. Đề xuất 1: Chuẩn hóa Entity `ThesisTopic` làm bảng gốc đồ án trong kỳ
*File mã nguồn:* [ThesisTopic.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisTopic.java)

#### Hiện trạng trước:
- Cột `lecturer_id` và `name` để `nullable = false`.
- Chỉ được tạo sau khi đơn đăng ký GVHD được duyệt.

#### Đề xuất chuẩn hóa:
1. **Khởi tạo ngay từ lúc Import Excel:** Mỗi sinh viên có tên trong danh sách đủ điều kiện của kỳ sẽ có ngay 1 bản ghi `thesis_topic`.
2. **Cho phép `lecturer_id` và `name` nhận giá trị `NULL`:**
   ```java
   // Tên đề tài chính thức (NULL khi mới import, chốt ở Giai đoạn 2)
   @Column(name = "name", length = 500)
   String name;

   // Giảng viên hướng dẫn chính (NULL khi mới import, cập nhật sau khi TBM chốt danh sách)
   @ManyToOne(fetch = FetchType.LAZY)
   @JoinColumn(name = "lecturer_id")
   Teacher lecturer;
   ```
3. **Ràng buộc duy nhất `(student_id, semester_id)`:**
   ```java
   @Table(
       name = "thesis_topic",
       uniqueConstraints = {
           @UniqueConstraint(name = "uk_topic_student_semester", columnNames = {"student_id", "semester_id"})
       },
       indexes = {
           @Index(name = "idx_topic_student", columnList = "student_id"),
           @Index(name = "idx_topic_lecturer", columnList = "lecturer_id"),
           @Index(name = "idx_topic_semester", columnList = "semester_id"),
           @Index(name = "idx_topic_stage", columnList = "current_stage"),
           @Index(name = "idx_topic_status", columnList = "status")
       }
   )
   ```
4. **Mặc định khi khởi tạo:**
   - `currentStage = ThesisStage.STAGE_1_REGISTERING_ADVISOR`
   - `status = TopicStatus.IN_PROGRESS`

---

### 3.2. Đề xuất 2: Bổ sung mốc khởi đầu trong Enum `ThesisStage`
*File mã nguồn:* [ThesisStage.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisStage.java)

```java
public enum ThesisStage {
    /** Mốc khởi tạo: Sinh viên có tên trong đợt đồ án (import từ Excel), đang đăng ký GVHD */
    STAGE_1_REGISTERING_ADVISOR("Đang đăng ký GVHD", 0),

    /** Xong GĐ1: Đã hoàn tất phân công GVHD chính thức (TBM đã chốt danh sách) */
    STAGE_1_ADVISOR_ASSIGNED("Đã phân công GVHD", 1),

    /** Xong GĐ2: Đã chốt tên đề tài chính thức */
    STAGE_2_TOPIC_CONFIRMED("Đã chốt tên đề tài", 2),

    /** Xong GĐ3: Đề cương đã được GV nhận xét duyệt ĐẠT */
    STAGE_3_OUTLINE_APPROVED("Đã duyệt đề cương", 3),

    /** Xong GĐ4: Báo cáo final đã được GVHD duyệt cho phép ra phản biện */
    STAGE_4_REPORT_APPROVED("Đã duyệt báo cáo", 4),

    /** Xong GĐ5: Đạt yêu cầu phản biện (được phép ra bảo vệ trước Hội đồng) */
    STAGE_5_REVIEW_PASSED("Đạt phản biện", 5),

    /** Xong GĐ6: Đã hoàn thành bảo vệ trước Hội đồng */
    STAGE_6_DEFENSE_COMPLETED("Đã bảo vệ hội đồng", 6);

    private final String description;
    private final int order;
}
```

---

### 3.3. Đề xuất 3: Chuẩn hóa Entity `AdvisorRegistration` & Enum `RegistrationStatus`
*File mã nguồn:* [AdvisorRegistration.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/registration/entity/AdvisorRegistration.java) & [RegistrationStatus.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/registration/entity/RegistrationStatus.java)

1. **Bảng `advisor_registration`:**
   - Thuần túy là bảng lưu các lá đơn đăng ký GVHD.
   - Khi sinh viên nộp đơn $\rightarrow$ Tạo mới 1 bản ghi với `status = PENDING`, `submitted_at = now()`.
   - Bỏ cột `rejection_reason` (GV từ chối không cần nêu lý do).
2. **Enum `RegistrationStatus`:**
   ```java
   public enum RegistrationStatus {
       /** Sinh viên đã nộp đơn, đang chờ GV duyệt (được phép sửa đề tài sơ bộ hoặc đổi GVHD) */
       PENDING("Chờ duyệt"),

       /** GV đã đồng ý tiếp nhận sơ bộ (chờ TBM thẩm định và chốt) */
       TEACHER_APPROVED("GV đã chấp thuận"),

       /** GV từ chối tiếp nhận (không cần nêu lý do, SV được nộp đơn mới nếu còn hạn) */
       REJECTED("Đã từ chối"),

       /** TBM phê duyệt chính thức giảng viên mà sinh viên đã đăng ký */
       HOD_APPROVED("TBM đã duyệt"),

       /** TBM trực tiếp chỉ định hoặc phân công lại sang GV khác để cân bằng tải */
       ASSIGNED_BY_HOD("TBM phân công");

       private final String description;
   }
   ```

---

### 3.4. Đề xuất 4: Giải quyết xung đột chỉ tiêu giữa `Teacher` và `SemesterAdvisor`
*File mã nguồn:* [Teacher.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/account/entity/Teacher.java) & [SemesterAdvisor.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/advisor/entity/SemesterAdvisor.java)

1. **Xác lập nguồn chân lý duy nhất (Single Source of Truth):**
   - Nghiệp vụ kiểm tra chỉ tiêu (Quota Check) ở Backend **100% sử dụng cột `max_students` trong bảng `semester_advisor`**.
   - Cột `teacher.amount` không dùng làm điều kiện kiểm tra trong logic đăng ký của học kỳ.
2. **Cơ chế gợi ý chỉ tiêu tự động (`advisor_quota_rule`):**
   - Hỗ trợ TBM cấu hình định mức theo học hàm/học vị (PGS, TS, ThS) và đơn vị công tác (nội bộ/ngoài trường) để tự động điền `max_students` gợi ý khi mở đợt mới.

---

### 3.5. Đề xuất 5: Bổ sung định danh loại hạn chót trong `Deadline`
*File mã nguồn:* [Deadline.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/semester/entity/Deadline.java)

```java
public enum DeadlineType {
    ADVISOR_REGISTRATION, // Hạn chót đăng ký GVHD
    OUTLINE_SUBMISSION,   // Hạn chót nộp đề cương
    REPORT_SUBMISSION,    // Hạn chót nộp báo cáo
    DEFENSE_SESSION       // Hạn chót bảo vệ đồ án
}
```
Truy vấn chuẩn: `findBySemesterIdAndType(semesterId, DeadlineType.ADVISOR_REGISTRATION)` kết hợp gọi `deadline.isOpen()`.

---

## 4. Chuẩn hóa logic xử lý Backend (Service Layer)

### 4.1. Luồng Import danh sách sinh viên đủ điều kiện vào học kỳ
1. Trưởng bộ môn upload file Excel sinh viên (do Phòng Đào tạo cấp).
2. Service thực hiện:
   - Rà soát tài khoản: Nếu sinh viên chưa có trong hệ thống thì tạo bản ghi `account` và `student`.
   - Khởi tạo đề tài trong kỳ: Kiểm tra `thesis_topic` với cặp `(student_id, semester_id)`. Nếu chưa có thì chèn mới 1 bản ghi `thesis_topic`:
     - `student_id`: ID sinh viên
     - `semester_id`: ID học kỳ
     - `lecturer_id`: `null`
     - `name`: `null`
     - `current_stage`: `ThesisStage.STAGE_1_REGISTERING_ADVISOR`
     - `status`: `TopicStatus.IN_PROGRESS`

### 4.2. Luồng Sinh viên nộp & sửa đơn khi ở trạng thái `PENDING`
1. Kiểm tra điều kiện nộp đơn:
   - Sinh viên phải có bản ghi `thesis_topic` trong kỳ với `current_stage = STAGE_1_REGISTERING_ADVISOR` và `status = IN_PROGRESS`.
   - Mốc `deadline` loại `ADVISOR_REGISTRATION` đang mở (`deadline.isOpen() == true`).
2. Sinh viên gửi đơn:
   - Tạo mới bản ghi trong `advisor_registration` với `status = PENDING`, `submitted_at = now()`.
3. Khi đơn đang ở `PENDING`:
   - Cho phép sửa `topic_name`, `description`.
   - Cho phép đổi sang GVHD mới (`lecturer_id`).

### 4.3. Luồng Kiểm tra chỉ tiêu (Quota Check)
Khi Giảng viên bấm duyệt (`TEACHER_APPROVED`):
- Đếm số lượng sinh viên GV đã duyệt hoặc đã được gán trong kỳ:
  ```sql
  SELECT COUNT(ar) FROM AdvisorRegistration ar 
  WHERE ar.semester.id = :semesterId 
    AND ar.lecturer.id = :teacherId 
    AND ar.status IN ('TEACHER_APPROVED', 'HOD_APPROVED', 'ASSIGNED_BY_HOD')
  ```
- So sánh với `semester_advisor.max_students`. Nếu `count >= max_students` $\rightarrow$ Ném ngoại lệ: *"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"*.

### 4.4. Luồng Trưởng bộ môn điều phối & Chốt danh sách
1. **Phân công lại (Cân bằng tải):**
   - TBM chuyển sinh viên X từ Thầy A sang Thầy B: Tạo bản ghi mới trong `advisor_registration` với `lecturer_id = Teacher B` và `status = ASSIGNED_BY_HOD`.
2. **Chốt danh sách & Công bố:**
   - Cập nhật toàn bộ các đơn ở trạng thái `TEACHER_APPROVED` thành `HOD_APPROVED`.
   - Với mỗi sinh viên có đơn `HOD_APPROVED` hoặc `ASSIGNED_BY_HOD`:
     - Cập nhật bản ghi `thesis_topic` có sẵn của sinh viên đó:
       - `lecturer_id = ar.getLecturer().getId()`
       - `advisor_registration_id = ar.getId()`
       - `current_stage = ThesisStage.STAGE_1_ADVISOR_ASSIGNED`
   - Bắn thông báo kết quả phân công chính thức đồng loạt đến toàn thể sinh viên và giảng viên.

### 4.5. Luồng kiểm tra cổng giai đoạn và tự động khóa sinh viên quá hạn (Stage-Gate Engine)
1. **Kiểm tra điều kiện tiên quyết ở từng API (Guard Clause):**
   ```java
   // 1. Kiểm tra có bị đình chỉ không
   if (topic.getStatus() == TopicStatus.DISQUALIFIED) {
       throw new AppException(ErrorCode.THESIS_DISQUALIFIED);
   }
   // 2. Kiểm tra giai đoạn tiên quyết
   if (requiredStage != null && topic.getCurrentStage().getOrder() < requiredStage.getOrder()) {
       throw new AppException(ErrorCode.PREREQUISITE_STAGE_NOT_COMPLETED);
   }
   ```
2. **Cơ chế tự động khóa khi hết hạn (Deadline Auto-Lock Job):**
   - Khi mốc `deadline` của một giai đoạn kết thúc (ví dụ hạn nộp đề cương GĐ3 kết thúc):
     - Hệ thống quét các sinh viên chưa đạt mốc yêu cầu và set `status = DISQUALIFIED`, `disqualification_reason = 'Không nộp đề cương đúng hạn'`.
     - Sinh viên bị khóa toàn bộ các giai đoạn sau và phải làm lại ở kỳ tiếp theo.

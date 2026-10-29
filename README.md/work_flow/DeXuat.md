# Đề xuất cải tiến và chuẩn hóa kiến trúc Database & Backend (Giai đoạn 1)

---

## 1. Mục đích tài liệu

Tài liệu này tổng hợp toàn bộ các đề xuất sửa đổi và chuẩn hóa cấu trúc Database, các Entity JPA, Enum và logic xử lý Backend phục vụ **Giai đoạn 1: Đăng ký GVHD & Đề tài** tại Khoa CNTT - ĐH Thủy Lợi, dựa trên các quy tắc nghiệp vụ đã phân tích và xác nhận.

Mục tiêu chính:
- Khắc phục các xung đột và hạn chế trong thiết kế hiện tại (xung đột chỉ tiêu, thiếu trạng thái duyệt 2 cấp, ràng buộc khóa chưa linh hoạt cho sinh viên làm lại đồ án).
- Đảm bảo tính toàn vẹn dữ liệu (Data Integrity) và tuân thủ chặt chẽ các quy tắc nghiệp vụ (BR-01, BR-02, BR-11).
- Tối ưu hóa cho quy trình vận hành thực tế: Import sinh viên đủ điều kiện từ Excel, sinh viên đổi GVHD khi chờ duyệt, TBM điều phối cân bằng tải và chốt danh sách chính thức.

---

## 2. Bảng tổng hợp các đề xuất sửa đổi

| STT | Thành phần | Trạng thái hiện tại | Đề xuất sửa đổi | Mục đích & Lợi ích |
| :---: | :--- | :--- | :--- | :--- |
| **1** | **`RegistrationStatus`** *(Enum)* | Chỉ có: `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED` | - Bỏ: `CANCELLED`<br>- Thêm: `NOT_REGISTERED`, `TEACHER_APPROVED`, `HOD_APPROVED`, `ASSIGNED_BY_HOD` | Thể hiện đầy đủ quy trình phê duyệt 2 cấp (GV tiếp nhận $\rightarrow$ TBM chốt/phân công lại). |
| **2** | **`advisor_registration`** *(Entity/Table)* | `lecturer_id`, `topic_name`, `submitted_at` đang để `nullable = false` | Đổi sang `nullable = true`; đổi trạng thái mặc định thành `NOT_REGISTERED` | Hỗ trợ lưu bản ghi khởi tạo khi TBM import danh sách sinh viên đủ điều kiện làm đồ án vào kỳ. |
| **3** | **`thesis_topic`** *(Entity/Table)* | Chỉ có các index đơn lẻ trên `student_id`, `lecturer_id`, `semester_id` | Thêm ràng buộc duy nhất:<br>`UK (student_id, semester_id)` | Đảm bảo triệt để BR-01 (1 SV ↔ 1 Đồ án/kỳ), đồng thời cho phép SV làm lại đề tài mới ở kỳ sau. |
| **4** | **`teacher` vs `semester_advisor`** | Bảng `teacher` lưu cứng cột `amount` gây xung đột với `semester_advisor.max_students` | - Không dùng `teacher.amount` để check hạn mức.<br>- Dùng `semester_advisor.max_students` làm nguồn chân lý duy nhất (Single Source of Truth). | Giải quyết xung đột chỉ tiêu; linh hoạt thay đổi hạn mức theo từng học kỳ. |
| **5** | **`advisor_quota_rule`** *(Đề xuất mới)* | Chưa có cơ chế tự động gợi ý chỉ tiêu theo cấp bậc | Thêm bảng hoặc service cấu hình định mức theo học vị (TS, ThS...) và đơn vị (trong/ngoài trường) | Giúp TBM tự động điền `max_students` khi khởi tạo danh sách GVHD trong kỳ mới. |
| **6** | **`deadline`** *(Entity/Table)* | Chỉ có cột text `name` (như *"Đăng ký GVHD"*) | Thêm cột `type` kiểu Enum `DeadlineType` | Giúp Backend kiểm tra đóng/mở cổng nộp đơn chính xác, tránh rủi ro so sánh chuỗi text. |
| **7** | **Logic Backend** | Chưa có logic cập nhật khi PENDING, chưa có Quota check | - Cho phép sửa đề tài & đổi GV khi đơn `PENDING`.<br>- Tự động chặn khi GV đủ chỉ tiêu `max_students`. | Đáp ứng đúng quy tắc nghiệp vụ người dùng đã chốt. |
| **8** | **Kiểm soát cổng giai đoạn** *(Stage-Gate Pipeline)* | `thesis_topic` chưa theo dõi mốc giai đoạn, chưa có cờ đình chỉ đồ án | - Thêm trường `current_stage` (Enum `ThesisStage` 6 giai đoạn).<br>- Thêm trạng thái `DISQUALIFIED` vào `TopicStatus`.<br>- Cơ chế khóa tự động khi sinh viên quá hạn. | Ngăn chặn sinh viên chưa hoàn thành hoặc quá hạn ở giai đoạn trước đi tiếp vào các giai đoạn sau. |

---

## 3. Chi tiết các đề xuất sửa đổi

### 3.1. Đề xuất 1: Chuẩn hóa Enum `RegistrationStatus`
*File mã nguồn:* [RegistrationStatus.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/registration/entity/RegistrationStatus.java)

#### Hiện trạng:
```java
public enum RegistrationStatus {
    PENDING("Chờ duyệt"),
    APPROVED("Đã duyệt"),
    REJECTED("Đã từ chối"),
    CANCELLED("Đã hủy");
}
```

#### Nhược điểm:
- Không phân biệt được cấp độ duyệt của Giảng viên (sơ bộ) và Trưởng bộ môn (chính thức).
- Có trạng thái `CANCELLED` nhưng thực tế nghiệp vụ quy định: *Sinh viên không được tự hủy đơn sau khi đã gửi*.
- Chưa có trạng thái ban đầu `NOT_REGISTERED` khi sinh viên mới được import vào kỳ.

#### Đề xuất sửa đổi:
```java
public enum RegistrationStatus {
    /** Chưa đăng ký GVHD (mặc định khi TBM import danh sách sinh viên đủ điều kiện vào kỳ) */
    NOT_REGISTERED("Chưa đăng ký"),

    /** Sinh viên đã nộp đơn, đang chờ GV duyệt (được phép sửa đề tài hoặc đổi GVHD) */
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

### 3.2. Đề xuất 2: Cập nhật Entity `AdvisorRegistration`
*File mã nguồn:* [AdvisorRegistration.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/registration/entity/AdvisorRegistration.java)

#### Hiện trạng:
- Các cột `lecturer_id`, `topic_name`, `submitted_at` đang để `nullable = false`.
- Khởi tạo mặc định `@Builder.Default status = RegistrationStatus.PENDING`.

#### Nhược điểm:
- Khi TBM import danh sách sinh viên đủ điều kiện làm đồ án vào học kỳ, sinh viên chưa chọn GV và chưa có tên đề tài $\rightarrow$ Gây lỗi database vi phạm ràng buộc NOT NULL.

#### Đề xuất sửa đổi:
1. **Chuyển các cột sang cho phép NULL:**
   ```java
   // Giảng viên được sinh viên đăng ký (NULL khi mới import ở trạng thái NOT_REGISTERED)
   @ManyToOne(fetch = FetchType.LAZY)
   @JoinColumn(name = "lecturer_id", nullable = true)
   Teacher lecturer;

   // Tên đề tài sơ bộ (NULL khi mới import)
   @Column(name = "topic_name", length = 500, nullable = true)
   String topicName;

   // Thời gian nộp đơn (NULL khi ở NOT_REGISTERED, được ghi nhận khi SV bấm gửi đơn)
   @Column(name = "submitted_at", nullable = true)
   LocalDateTime submittedAt;
   ```
2. **Cập nhật giá trị mặc định:**
   ```java
   @Enumerated(EnumType.STRING)
   @Column(name = "status", nullable = false)
   @Builder.Default
   RegistrationStatus status = RegistrationStatus.NOT_REGISTERED;
   ```
3. **Cập nhật hàm `@PrePersist`:**
   ```java
   @PrePersist
   protected void onCreate() {
       this.createdAt = LocalDateTime.now();
       if (this.publicId == null) {
           this.publicId = UuidCreator.getTimeOrderedEpoch();
       }
       if (this.status == null) {
           this.status = RegistrationStatus.NOT_REGISTERED;
       }
   }
   ```

---

### 3.3. Đề xuất 3: Ràng buộc duy nhất trong Entity `ThesisTopic`
*File mã nguồn:* [ThesisTopic.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisTopic.java)

#### Hiện trạng:
- Đang chỉ có các chỉ mục tìm kiếm (`Index`), chưa có ràng buộc duy nhất đảm bảo 1 sinh viên chỉ làm 1 đồ án trong kỳ.

#### Đề xuất sửa đổi:
Bổ sung `UniqueConstraint` trên cặp cột `(student_id, semester_id)`:
```java
@Table(
    name = "thesis_topic",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_topic_student_semester", columnNames = {"student_id", "semester_id"})
    },
    indexes = {
        @Index(name = "idx_topic_student", columnList = "student_id"),
        @Index(name = "idx_topic_lecturer", columnList = "lecturer_id"),
        @Index(name = "idx_topic_semester", columnList = "semester_id")
    }
)
```

#### Lợi ích nghiệp vụ:
1. Đảm bảo đúng quy tắc **BR-01**: Một sinh viên trong cùng 1 học kỳ không thể bị trùng lặp hoặc tạo 2 đề tài tốt nghiệp.
2. Đảm bảo quy tắc **Sinh viên làm lại đồ án**: Nếu sinh viên bị rớt ở học kỳ 1 (`semester_id = 1`), khi sang học kỳ 2 (`semester_id = 2`), hệ thống hoàn toàn cho phép tạo bản ghi `thesis_topic` mới mà không hề bị xung đột khóa.

---

### 3.4. Đề xuất 4: Giải quyết xung đột chỉ tiêu giữa `Teacher` và `SemesterAdvisor`
*File mã nguồn:* [Teacher.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/account/entity/Teacher.java) & [SemesterAdvisor.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/advisor/entity/SemesterAdvisor.java)

#### Hiện trạng:
- Bảng `teacher` có cột `amount` (Long).
- Bảng `semester_advisor` có cột `max_students` (Integer).

#### Đề xuất sửa đổi:
1. **Xác lập nguồn chân lý duy nhất (Single Source of Truth):**
   - Toàn bộ nghiệp vụ kiểm tra vượt chỉ tiêu (Quota Check) ở Backend **100% sử dụng cột `max_students` trong bảng `semester_advisor`**.
   - Cột `teacher.amount` sẽ không dùng làm điều kiện chặn trong logic đăng ký của học kỳ.
2. **Cơ chế cấu hình chỉ tiêu của TBM theo học hàm, học vị & đơn vị:**
   - Để hỗ trợ TBM không phải nhập tay từng giảng viên, đề xuất bổ sung bảng cấu hình định mức:
   ```sql
   CREATE TABLE advisor_quota_rule (
       id BIGINT PRIMARY KEY AUTO_INCREMENT,
       semester_id BIGINT NOT NULL,          -- Áp dụng cho học kỳ nào
       academic_title VARCHAR(50) NOT NULL,   -- PGS.TS, TS, ThS...
       is_internal BOOLEAN NOT NULL,         -- TRUE: Giảng viên trong trường, FALSE: Ngoài trường
       max_students INT NOT NULL,            -- Số lượng sinh viên tối đa mặc định
       FOREIGN KEY (semester_id) REFERENCES semester(id)
   );
   ```
   - Khi TBM khởi tạo danh sách GVHD cho kỳ mới, hệ thống căn cứ vào bảng quy tắc này để tự động điền `max_students` gợi ý cho từng giảng viên. TBM có thể điều chỉnh lại cho từng cá nhân nếu cần.

---

### 3.5. Đề xuất 5: Bổ sung định danh loại hạn chót trong `Deadline`
*File mã nguồn:* [Deadline.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/semester/entity/Deadline.java)

#### Hiện trạng:
- Bảng `deadline` chỉ có trường `name` kiểu text (vd: *"Đăng ký GVHD"*).

#### Đề xuất sửa đổi:
Thêm cột `type` dạng Enum `DeadlineType`:
```java
public enum DeadlineType {
    ADVISOR_REGISTRATION, // Hạn chót đăng ký GVHD
    OUTLINE_SUBMISSION,   // Hạn chót nộp đề cương
    REPORT_SUBMISSION,    // Hạn chót nộp báo cáo
    DEFENSE_SESSION       // Hạn chót bảo vệ đồ án
}
```
Thêm trường vào Entity `Deadline`:
```java
@Enumerated(EnumType.STRING)
@Column(name = "type", nullable = false)
DeadlineType type;
```

#### Lợi ích nghiệp vụ:
- Khi sinh viên nộp đơn đăng ký GVHD hoặc khi giảng viên duyệt đơn, Backend chỉ cần truy vấn:
  `findBySemesterIdAndType(semesterId, DeadlineType.ADVISOR_REGISTRATION)` và gọi hàm `deadline.isOpen()`.
- Loại bỏ hoàn toàn nguy cơ lỗi do gõ sai chuỗi tên text hiển thị.

---

### 3.6. Đề xuất 6: Cơ chế kiểm soát cổng tiến trình tuần tự (Stage-Gate) trên Entity `ThesisTopic`
*File mã nguồn:* [ThesisTopic.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisTopic.java) & [TopicStatus.java](file:///D:/Dowload%20for%20d/Do_An_Fall26/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/entity/TopicStatus.java)

#### Bối cảnh quy trình 6 giai đoạn:
Hệ thống đồ án vận hành qua 6 giai đoạn tuần tự:
1. `Giai đoạn 1`: Đăng ký Giáo viên hướng dẫn
2. `Giai đoạn 2`: Đăng ký / Cập nhật tên đề tài
3. `Giai đoạn 3`: Nộp đề cương
4. `Giai đoạn 4`: Nộp báo cáo final
5. `Giai đoạn 5`: Tham gia phản biện
6. `Giai đoạn 6`: Tham gia bảo vệ trước hội đồng

**Quy tắc nghiệp vụ:** Phải hoàn thành giai đoạn trước mới được làm giai đoạn tiếp theo. Nếu sinh viên không nộp bài hoặc để quá hạn ở bất kỳ giai đoạn nào (vd: không nộp đề cương ở GĐ3) thì bị đình chỉ đồ án trong kỳ (`DISQUALIFIED`), không được phép đi tiếp các giai đoạn sau (GĐ 4, 5, 6).

#### Đề xuất sửa đổi:

1. **Tạo mới Enum `ThesisStage`:**
   ```java
   public enum ThesisStage {
       STAGE_1_ADVISOR_ASSIGNED,  // Xong GĐ1: Đã được TBM công bố phân công GVHD
       STAGE_2_TOPIC_CONFIRMED,   // Xong GĐ2: Đã chốt tên đề tài chính thức
       STAGE_3_OUTLINE_APPROVED,  // Xong GĐ3: Đề cương đã được duyệt ĐẠT
       STAGE_4_REPORT_APPROVED,   // Xong GĐ4: Báo cáo final được GVHD duyệt cho ra phản biện
       STAGE_5_REVIEW_PASSED,     // Xong GĐ5: Phản biện chấm ĐẠT (được ra Hội đồng)
       STAGE_6_DEFENSE_COMPLETED  // Xong GĐ6: Đã bảo vệ trước Hội đồng
   }
   ```

2. **Cập nhật Enum `TopicStatus`:**
   Bổ sung thêm trạng thái `DISQUALIFIED`:
   ```java
   public enum TopicStatus {
       OFFICIAL("Đã giao chính thức"),
       IN_PROGRESS("Đang thực hiện"),
       COMPLETED("Đã hoàn thành"),
       DISQUALIFIED("Bị đình chỉ / Không đủ điều kiện đi tiếp"), // Bị loại do không nộp hoặc trượt
       CANCELLED("Đã hủy");
   }
   ```

3. **Cập nhật Entity `ThesisTopic`:**
   Thêm các cột quản lý tiến trình:
   ```java
   // Giai đoạn hiện tại mà đề tài/sinh viên đã hoàn thành hoặc đang được phép làm
   @Enumerated(EnumType.STRING)
   @Column(name = "current_stage", nullable = false)
   @Builder.Default
   ThesisStage currentStage = ThesisStage.STAGE_1_ADVISOR_ASSIGNED;

   // Trạng thái chung: IN_PROGRESS, DISQUALIFIED, COMPLETED
   @Enumerated(EnumType.STRING)
   @Column(name = "status", nullable = false)
   @Builder.Default
   TopicStatus status = TopicStatus.IN_PROGRESS;

   // Lý do bị đình chỉ (nếu có, ví dụ: "Không nộp đề cương đúng hạn")
   @Column(name = "disqualification_reason", columnDefinition = "TEXT")
   String disqualificationReason;
   ```

---

## 4. Đề xuất cập nhật logic xử lý Backend (Service Layer)

### 4.1. Luồng Import sinh viên đủ điều kiện vào học kỳ
1. Trưởng bộ môn upload file Excel sinh viên (do Phòng Đào tạo cấp).
2. Service thực hiện:
   - Rà soát tài khoản: Nếu sinh viên chưa có trong hệ thống thì tạo bản ghi `account` và `student`.
   - Kiểm tra trùng lặp trong kỳ: Nếu sinh viên chưa có trong bảng `advisor_registration` của kỳ hiện tại $\rightarrow$ Chèn mới 1 bản ghi với:
     - `semester_id`: ID kỳ hiện tại.
     - `student_id`: ID sinh viên.
     - `status`: `RegistrationStatus.NOT_REGISTERED`.
     - `lecturer_id`: `null`.
     - `topic_name`: `null`.
     - `deadline_id`: ID đợt đăng ký GVHD của kỳ.

### 4.2. Luồng Sinh viên sửa đơn khi ở trạng thái `PENDING`
1. Kiểm tra trạng thái hiện tại: Đơn phải đang ở trạng thái `PENDING`.
2. Kiểm tra thời hạn: `deadline.isOpen()` phải trả về `true`.
3. Cho phép cập nhật:
   - `topic_name`: Tên đề tài sơ bộ mới.
   - `description`: Mô tả ý tưởng mới.
   - `lecturer_id`: Cho phép đổi sang GVHD mới. Nếu đổi GVHD mới, đơn vẫn giữ nguyên trạng thái `PENDING` và chuyển sang danh sách chờ duyệt của giảng viên mới.

### 4.3. Luồng Kiểm tra chỉ tiêu (Quota Check)
1. Khi Giảng viên bấm duyệt (`TEACHER_APPROVED`):
   - Đếm số lượng sinh viên GV đã duyệt hoặc đã được gán trong kỳ:
     ```sql
     SELECT COUNT(ar) FROM AdvisorRegistration ar 
     WHERE ar.semester.id = :semesterId 
       AND ar.lecturer.id = :teacherId 
       AND ar.status IN ('TEACHER_APPROVED', 'HOD_APPROVED', 'ASSIGNED_BY_HOD')
     ```
   - So sánh với `semester_advisor.max_students` của giảng viên đó.
   - Nếu `count >= max_students` $\rightarrow$ Ném ngoại lệ lỗi nghiệp vụ: `"Giảng viên đã đủ chỉ tiêu hướng dẫn trong học kỳ này"`.

### 4.4. Luồng Trưởng bộ môn điều phối & Chốt danh sách
1. **Phân công lại (Cân bằng tải):**
   - Khi TBM chuyển sinh viên X từ Thầy A sang Thầy B:
     - Đơn cũ được cập nhật hoặc tạo bản ghi mới với `lecturer_id = Teacher B` và `status = ASSIGNED_BY_HOD`.
2. **Chốt danh sách & Công bố:**
   - Cập nhật toàn bộ các đơn ở trạng thái `TEACHER_APPROVED` thành `HOD_APPROVED`.
   - Với mỗi đơn có trạng thái `HOD_APPROVED` hoặc `ASSIGNED_BY_HOD`:
     - Tự động tạo bản ghi đề tài trong `thesis_topic` với `student_id`, `lecturer_id`, `semester_id`, `name = ar.getTopicName()`, `current_stage = ThesisStage.STAGE_1_ADVISOR_ASSIGNED`, `status = TopicStatus.IN_PROGRESS`.
   - Bắn thông báo thông báo hoàn tất danh sách phân công chính thức cho toàn bộ sinh viên và giảng viên.

### 4.5. Luồng kiểm tra cổng giai đoạn và tự động khóa sinh viên quá hạn (Stage-Gate Engine)
1. **Kiểm tra điều kiện tiên quyết ở từng API (Guard Clause):**
   - Khi sinh viên gọi bất kỳ API nộp bài nào (vd: Nộp đề cương GĐ3, Nộp báo cáo final GĐ4):
     ```java
     // 1. Kiểm tra có bị đình chỉ không
     if (topic.getStatus() == TopicStatus.DISQUALIFIED) {
         throw new AppException(ErrorCode.THESIS_DISQUALIFIED); // Đã bị dừng đồ án kỳ này
     }
     // 2. Kiểm tra giai đoạn tiên quyết
     if (requiredStage != null && topic.getCurrentStage().ordinal() < requiredStage.ordinal()) {
         throw new AppException(ErrorCode.PREREQUISITE_STAGE_NOT_COMPLETED); // Chưa xong giai đoạn trước
     }
     ```
2. **Cơ chế tự động khóa khi hết hạn (Deadline Auto-Lock Job):**
   - Khi mốc `deadline` của một giai đoạn kết thúc (ví dụ hạn nộp đề cương GĐ3 kết thúc):
     - Hệ thống chạy tác vụ quét các sinh viên chưa hoàn thành giai đoạn:
       ```sql
       UPDATE thesis_topic 
       SET status = 'DISQUALIFIED', 
           disqualification_reason = 'Không hoàn thành nộp bài đúng hạn'
       WHERE semester_id = :currentSemesterId 
         AND current_stage < 'STAGE_3_OUTLINE_APPROVED'
         AND status = 'IN_PROGRESS';
       ```
     - Sinh viên bị khóa toàn bộ các giai đoạn 4, 5, 6 và phải đăng ký làm lại đồ án ở học kỳ sau.


# PROMPT: DEMO GIAO DIỆN CHẤM ĐIỂM RUBRIC ĐATN (TLU GPMS)

Bạn là một frontend developer giỏi. Hãy viết **bản demo giao diện chạy được ngay** cho phân hệ **Cấu hình Rubric và Chấm điểm Đồ án tốt nghiệp** của Trường Đại học Thủy Lợi. Đây là demo giao diện, **không có backend**: mọi dữ liệu là dữ liệu giả lập trong JavaScript, mọi thao tác chỉ thay đổi state trong bộ nhớ.

---

## 1. Ràng buộc kỹ thuật (bắt buộc)

* Chỉ dùng **HTML + Tailwind CSS + JavaScript thuần (vanilla JS, ES6+)**. Không dùng React, Vue, jQuery, Alpine hay bất kỳ framework nào.
* Tailwind CSS v4 qua CDN: `<script src="https://cdn.jsdelivr.net/npm/@tailwindcss/browser@4"></script>`.
* Icon dùng **Lucide** qua CDN: `<script src="https://unpkg.com/lucide@0.469.0/dist/umd/lucide.min.js"></script>`, gọi `lucide.createIcons()` sau mỗi lần render.
* **Không** dùng thư viện UI dựng sẵn (Ant Design, MUI, Bootstrap, Flowbite, DaisyUI, Radix...). Tự dựng component theo phong cách **shadcn/ui**: nền trắng, viền mảnh `border-slate-200`, bo góc `rounded-lg`, chữ `text-sm`, màu trung tính slate, một màu nhấn duy nhất (blue-600), không gradient, không đổ bóng nặng.
* Tất cả trong **1 file `index.html` duy nhất**, mở trực tiếp bằng trình duyệt là chạy.
* Toàn bộ giao diện bằng **tiếng Việt**. Số thập phân hiển thị bằng **dấu phẩy** (`8,5`), dùng `toLocaleString('vi-VN', { minimumFractionDigits: 1, maximumFractionDigits: 1 })` hoặc hàm format tự viết.
* Tối ưu cho **laptop / màn hình rộng ≥ 1280px**. Không cần tối ưu điện thoại.
* Tổ chức code JS rõ ràng: `state` → các hàm `render...()` → các hàm xử lý sự kiện. Dùng event delegation. Có comment tiếng Việt ở các khối chính.

---

## 2. Cấu trúc ứng dụng

* **Thanh trên cùng:** logo chữ "TLU GPMS" và một **ô chọn vai trò giả lập**. Đổi vai trò thì về màn đầu tiên của vai trò đó:
  1. Trưởng ngành → **Thư viện rubric** (`#/templates`) → bấm một rubric → **Chi tiết rubric** (`#/templates/{id}`); thêm mục menu **Rubric của học kỳ** (`#/semesters/{id}`)
  2. Giảng viên → **Danh sách sinh viên cần chấm** (`#/grading`) → bấm một sinh viên → **Phiếu chấm** (`#/grading/{sheetId}`)
  3. Chủ tịch / Thư ký Hội đồng → **Tổng hợp hội đồng** (`#/council`)
  4. Sinh viên → **Điểm của tôi** (`#/my-score`)
* **Nguyên tắc bố cục: mỗi màn một việc.** Màn danh sách chỉ để xem tổng quan và chọn. Màn chi tiết chỉ để sửa / chấm **một** đối tượng, chiếm **toàn bộ chiều rộng**, không có cột danh sách bên cạnh. **Không** dùng bố cục 2 cột (danh sách trái + chi tiết phải).
* **Điều hướng bằng hash router tự viết** (`window.addEventListener('hashchange', ...)`): mỗi màn có hash riêng, nút Back của trình duyệt và F5 vẫn đúng màn. Không reload trang.
* Màn chi tiết có `Breadcrumb` và nút ← quay lại. Rời màn chi tiết (quay lại, đổi hash, đổi vai trò) khi còn thay đổi chưa lưu thì mở `ConfirmDialog` hỏi trước.
* Có **toast** góc dưới phải cho thông báo ("Đã lưu thay đổi", lỗi...), tự ẩn sau 3 giây.

---

## 3. Component tự dựng (dùng lại ở mọi màn)

| Component | Yêu cầu |
| :--- | :--- |
| `Badge` | Các biến thể: `draft` "Nháp" (amber), `scheduled` "Sắp áp dụng từ {ngày}" (sky), `active` "Đang áp dụng" (green), `expired` "Hết áp dụng" (slate), `submitted` "Đã nộp" (blue), `disqualified` "Không đạt phản biện" (red). Nền nhạt + chữ đậm cùng tông. |
| `Button` | Biến thể `primary` (nền blue-600, chữ trắng; **tối đa 1 nút primary mỗi màn**), `secondary` (viền), `ghost`, `danger` (chữ đỏ). |
| `ConfirmDialog` | Hộp thoại xác nhận có lớp phủ mờ, **tự xử lý**: khóa focus trong hộp, phím `Esc` để đóng, `role="dialog"`, `aria-modal="true"`, trả focus về nút đã mở khi đóng. |
| `ReadonlyBanner` | Dải thông báo ngang (amber hoặc slate) có icon `info` hoặc `lock` và nội dung lý do. |
| `WeightBar` | Thanh tiến độ tổng trọng số: xanh khi = 100%, amber khi < 100%, đỏ khi > 100%. |
| `Toast` | Thông báo góc dưới phải ("Đã lưu thay đổi", lỗi...), tự ẩn sau 3 giây, có thể kèm 1 nút hành động. |
| `Breadcrumb` | Đường dẫn dạng "Cấu hình phiếu chấm › Phiếu hướng dẫn › Rubric HD 2026", các cấp trước là link. |
| `StickyActionBar` | Thanh dính đáy màn chi tiết, nền trắng viền trên: bên trái là thông tin tóm tắt, bên phải là các nút chính. |
| `Tabs` | Tab gạch chân, điều khiển được bằng phím mũi tên, `role="tablist"`. Dùng cho tab loại phiếu ở màn chấm điểm. |
| `DropdownMenu` | Menu `⋯` cho các thao tác phụ (Nhân bản, Xóa). Đóng khi bấm ra ngoài hoặc `Esc`. |
| `RubricTable` | **Component quan trọng nhất**, dùng chung cho màn Cấu hình (chế độ sửa / chỉ xem) và màn Phiếu chấm (chế độ chấm). Mô tả chi tiết ở mục 3.1. |

### 3.1. `RubricTable` – Bảng tiêu chí đánh giá

Phải hiển thị **giống mẫu phiếu chấm giấy của trường**: một bảng kẻ ô đầy đủ, tiêu đề "Tiêu chí đánh giá:" phía trên. **Không có xếp mức** (không có cột Yếu / Trung bình / Khá / Giỏi / Xuất sắc, không có thang đo, không có badge mức).

**Các cột (theo đúng thứ tự):**

| Tiêu chí đánh giá | Trọng số | Điểm tối đa | Điểm đánh giá |
| :--- | :---: | :---: | :---: |

* **Dòng nhóm (tiêu chí lớn):** VD "**1. Chuyên cần, ý thức và thái độ**". Ô tên in đậm, ô Trọng số = tổng trọng số các tiêu chí con (VD **20%**), ô Điểm tối đa = tổng điểm tối đa (VD **2,0**), cả hai in đậm, tự tính. Nền xám rất nhạt.
* **Dòng tiêu chí (tiêu chí nhỏ):** ô tên dạng "**1.1** Tham gia đầy đủ các buổi hướng dẫn theo quy định" (số thứ tự in đậm, tự đánh theo vị trí). Trọng số (VD 10%), Điểm tối đa (VD 1,0).
* **Dòng tổng cuối bảng:** "TỔNG", Trọng số **100%**, Điểm tối đa **10,0** (tự tính; nếu khác 100% thì tô đỏ).
* Độ rộng cột gợi ý: tên tiêu chí ~64%, 3 cột số ~12% mỗi cột.

**3 chế độ của `RubricTable`:**

| Chế độ | Dùng ở | Hành vi |
| :--- | :--- | :--- |
| `edit` | Rubric Nháp / Sắp áp dụng chưa có phiếu | Tên nhóm, tên tiêu chí, trọng số, điểm tối đa **sửa trực tiếp ngay trong ô** (textarea tự giãn chiều cao, viền chỉ hiện khi hover/focus). Cột "Điểm đánh giá" ẩn đi, thay bằng cột thao tác (kéo, xóa). |
| `view` | Rubric Đang áp dụng / Hết áp dụng | Giống `edit` nhưng chỉ đọc, cột "Điểm đánh giá" để trống. |
| `grade` | Phiếu chấm của giảng viên | Tên, trọng số, điểm tối đa chỉ đọc; cột "Điểm đánh giá" là ô nhập điểm (thang 10). |

---

## 4. Dữ liệu giả lập (đặt trong `const mockData`)

* **Ngày hiện tại giả lập:** `10/11/2026` (dùng để suy ra trạng thái rubric).
* **Học kỳ** (kèm rubric đang gán qua 3 khóa ngoại):
  * `HK2 2025-2026` – `COMPLETED`, bắt đầu 01/02/2026: Hướng dẫn = "Rubric HD 2025".
  * `HK1 2026-2027` – `ONGOING`, bắt đầu 01/09/2026: Hướng dẫn = "Rubric HD 2026" (đã có 2 phiếu `SUBMITTED`), Phản biện = "Rubric PB 2026" (chỉ có phiếu nháp), Hội đồng = `null` (cảnh báo chưa có rubric).
  * `HK2 2026-2027` – `UPCOMING`, bắt đầu 01/02/2027: Hướng dẫn = "Rubric HD 2027" (chưa có phiếu), Phản biện = "Rubric PB 2026".
* **Loại phiếu:** `ADVISOR` (Phiếu hướng dẫn), `EXAMINER` (Phiếu phản biện), `COUNCIL` (Phiếu hội đồng).
* **Thư viện rubric** (dùng chung, không gắn kỳ):
  * `ADVISOR`: "Rubric HD 2025" (01/01/2025 → 31/08/2026, **Hết áp dụng**) · "Rubric HD 2026" (01/09/2026 → 31/01/2027, **Đang áp dụng**) · "Rubric HD 2027" (01/02/2027 → để trống, **Sắp áp dụng**) · "Rubric HD v2" (**Nháp**).
  * `EXAMINER`: "Rubric PB 2026" (01/09/2026 → để trống, **Đang áp dụng**).
  * `COUNCIL`: chưa có rubric nào.
* **Nội dung biểu mẫu hướng dẫn** (dùng cho các biểu mẫu `ADVISOR`), lấy đúng theo mẫu "Rubric đánh giá đồ án tốt nghiệp dành cho cán bộ hướng dẫn" của trường:

| Nhóm | Tiêu chí | Trọng số |
| :--- | :--- | :---: |
| 1. Chuyên cần, ý thức và thái độ | 1.1 Tham gia đầy đủ các buổi hướng dẫn theo quy định | 10 |
| | 1.2 Nghiêm túc, tích cực tham gia trao đổi, thảo luận | 10 |
| 2. Tiến độ thực hiện | 2.1 Thực hiện các nội dung theo đúng đề cương và yêu cầu của giáo viên hướng dẫn | 15 |
| | 2.2 Nộp tiến độ đồ án đúng hạn | 15 |
| 3. Đánh giá kết quả thực hiện | 3.1 Hoàn thành và đảm bảo đầy đủ nội dung theo yêu cầu học phần Đồ án tốt nghiệp | 25 |
| | 3.2 Đảm bảo yêu cầu về hình thức trình bày, bản vẽ, tham khảo | 15 |
| 4. Tính khoa học và ứng dụng thực tiễn | 4.1 Tính mới, tính sáng tạo | 3 |
| | 4.2 Phạm vi và mức độ ứng dụng | 4 |
| | 4.3 Triển vọng của đề tài | 3 |

  Rubric nháp "Rubric HD v2" cố tình **sai**: nhóm 4 chưa có tiêu chí nào và tổng trọng số = 90%, để demo lỗi validate.
* **Nội dung biểu mẫu phản biện** (`EXAMINER`): tự đặt 4 nhóm hợp lý, cùng cấu trúc (nhóm, tiêu chí, trọng số), tổng = 100%. VD nhóm "1. Hình thức ĐATN" (20%) gồm "1.1 Thực hiện đúng theo quy định về cấu trúc, cách trình bày, định dạng, tham khảo" (5%), "1.2 Văn phong khoa học, lỗi chính tả, lỗi đánh máy" (5%), "1.3 Chất lượng hình vẽ, bảng biểu" (5%), "1.4 Tóm tắt và kết luận" (5%).
* **Giảng viên, sinh viên:** khoảng 10 sinh viên giả (họ tên, mã SV, lớp, ngành, tên đề tài) chia cho các tab ở mục 7.1, 5 thành viên hội đồng (Chủ tịch, Thư ký, 3 Ủy viên). Giảng viên đang đăng nhập có họ tên và đơn vị công tác (VD "TS. Nguyễn Văn A – Khoa Công nghệ thông tin").

---

## 5. Quy tắc tính điểm (phải làm đúng)

* Điểm tiêu chí: **0 – 10**, tối đa **1 chữ số thập phân** (8,5 hợp lệ; 8,55 bị chặn). Cho phép người dùng gõ cả dấu `.` và `,`.
* Tổng phiếu = Σ(điểm × trọng số / 100), **không làm tròn**.
* Điểm hướng dẫn = làm tròn 1 chữ số của tổng phiếu GVHD.
* Điểm phản biện = làm tròn 1 chữ số của **trung bình** 2 phiếu phản biện.
* Điểm hội đồng = làm tròn 1 chữ số của trung bình các phiếu hội đồng **đã nộp** (cần ít nhất 3).
* Điểm tổng kết = làm tròn 1 chữ số của (HD + PB + HĐ) / 3, tính từ 3 điểm **đã làm tròn**.
* Làm tròn kiểu **HALF_UP** (4,95 → 5,0). **Tránh lỗi số thực của JS**: quy điểm về số nguyên (điểm × 10, trọng số × 100) rồi mới cộng, hoặc tự viết hàm `roundHalfUp(value, digits)` dùng `Number.EPSILON`. Ví dụ kiểm tra: điểm 8,6 / 9,1 / 9,3 / 8,4 / 9,8 với trọng số 20 / 30 / 25 / 15 / 10 → tổng phiếu **9,015** → làm tròn **9,0**.
* **Trọng số và Điểm tối đa luôn đồng bộ:** Điểm tối đa = Trọng số × 10 / 100 (VD 5% ↔ 0,5; 15% ↔ 1,5). Trưởng ngành sửa ô nào thì ô kia tự cập nhật theo. Điểm tối đa của nhóm và của toàn biểu mẫu là tổng các tiêu chí con.
* Ô "Điểm đánh giá" giảng viên nhập trên **thang 10** của từng tiêu chí (tiêu đề cột ghi rõ "Điểm đánh giá (thang 10)"), **không** nhập theo điểm tối đa; dưới ô hiện chữ nhỏ phần đóng góp, VD "→ 0,85 / 1,0".
* Giá trị chưa có hiển thị **"Chưa có điểm"**, không để trống, không hiện 0.

---

## 6. Cấu hình rubric (Trưởng ngành) – 2 màn + khối trong màn học kỳ

Rubric **dùng chung nhiều kỳ, mọi ngành**, không gắn với học kỳ. Mỗi rubric có **Áp dụng từ** (`effectiveFrom`) và **Đến** (`effectiveTo`, hệ thống tự đặt, để trống = vẫn đang áp dụng). Khi thang điểm thay đổi thì **tạo rubric mới**, không sửa rubric đang áp dụng.

### 6.1. Màn Thư viện rubric (`#/templates`)
* **Đầu trang:** tiêu đề "Cấu hình phiếu chấm", `Tabs` loại phiếu (Hướng dẫn / Phản biện / Hội đồng), nút **Tạo rubric** (primary, hộp thoại nhập tên; loại theo tab đang chọn).
* **Thẻ "Đang áp dụng"** ở đầu tab: tên rubric + badge "Đang áp dụng", "Áp dụng từ {dd/MM/yyyy}", "{n} học kỳ đang dùng". Loại chưa có rubric nào áp dụng thì thẻ viền amber + "Chưa có rubric áp dụng cho loại phiếu này".
* **Bảng rubric dạng dòng thời gian**, Nháp ở đầu, rồi sắp theo "Áp dụng từ" giảm dần. Cột: Tên · Trạng thái (badge) · Áp dụng từ · Đến · Tổng trọng số (đỏ nếu ≠ 100%) · Số tiêu chí · Số học kỳ · Sửa gần nhất (tên + thời gian) · Thao tác.
  * Cột "Đến" trống thì hiện chữ xám "Đang áp dụng" (rubric đã áp dụng) hoặc "–" (Nháp).
  * Rubric nháp chưa hợp lệ: icon `triangle-alert` amber cạnh tên, `title` "Chưa đủ điều kiện áp dụng".
  * Bấm cả dòng hoặc nút **Mở** để sang màn chi tiết. Menu `⋯`: Nhân bản, Xóa (chỉ Nháp, có `ConfirmDialog`).
  * Không có nút Áp dụng ở danh sách (áp dụng làm ở màn chi tiết).
* Tab chưa có rubric: dòng trống "Chưa có rubric" + nút nhỏ Tạo mới.
* Tạo hoặc nhân bản xong thì **chuyển thẳng sang màn chi tiết** của rubric mới + toast.

### 6.2. Màn Chi tiết rubric (`#/templates/{id}`)

**Đầu trang (gọn, 2 dòng):**
* Dòng 1: nút ← + `Breadcrumb` "Cấu hình phiếu chấm › {Loại phiếu} › {Tên rubric}".
* Dòng 2: tên rubric (input không viền khi sửa được, chữ thường khi chỉ đọc) + badge trạng thái + chữ "Áp dụng: {từ} → {đến hoặc 'nay'}" + chấm cam "Chưa lưu" nếu có thay đổi · `WeightBar` thu nhỏ (rộng ~200px, VD "90% / 100%") · chữ xám "Sửa gần nhất: {tên} lúc {giờ}" · menu `⋯` (Nhân bản, Xóa, Đổi ngày áp dụng, Hủy áp dụng – chỉ hiện mục được phép).
* `ReadonlyBanner` ngay dưới khi chỉ đọc (xem bảng trạng thái bên dưới).

**Nội dung chính:** `RubricTable` chiếm toàn bộ chiều rộng. Không có tab.

**`StickyActionBar`** (chỉ khi được sửa): bên trái "{k} lỗi cần sửa" (link đỏ, bấm thì cuộn tới lỗi đầu tiên) hoặc "Sẵn sàng áp dụng" (xanh); bên phải nút **Lưu thay đổi** (secondary) và **Áp dụng** (primary, chỉ khi Nháp).

### Trạng thái hiển thị và quyền thao tác

| Điều kiện | Badge | Thao tác |
| :--- | :--- | :--- |
| Chưa có "Áp dụng từ" | Nháp | Sửa, xóa, **Áp dụng**. |
| "Áp dụng từ" > hôm nay | Sắp áp dụng từ {ngày} | Chưa có phiếu: sửa nội dung, **Đổi ngày áp dụng**, **Hủy áp dụng** (chỉ rubric mới nhất). Đã có phiếu: chỉ xem. |
| Hôm nay nằm trong khoảng áp dụng | Đang áp dụng | **Chỉ xem** (mọi ô nhập chuyển thành chữ). Banner: "Rubric đang áp dụng nên không sửa được. Muốn thay đổi thang điểm, hãy tạo rubric mới." + nút **Nhân bản để tạo rubric mới**. |
| "Đến" < hôm nay | Hết áp dụng | Chỉ xem; menu `⋯` chỉ có Nhân bản. |

### Sửa tiêu chí – `RubricTable` ở chế độ `edit` (chế độ `view` khi chỉ đọc)
* Sửa trực tiếp trong ô: tên nhóm, tên tiêu chí, trọng số, điểm tối đa (2 ô này đồng bộ với nhau như mục 5).
* Dòng nhóm có: icon kéo (`grip-vertical`), nút **+ Thêm tiêu chí** vào nhóm, nút xóa nhóm. Trọng số / điểm tối đa của nhóm tự tính, chỉ đọc.
* Dòng tiêu chí có: icon kéo, nút xóa. Số thứ tự (1.1, 1.2...) tự đánh lại khi thêm/xóa/kéo.
* Nhóm rỗng hiện một dòng lỗi đỏ ngay dưới dòng nhóm: "Nhóm cần ít nhất 1 tiêu chí".
* Dưới bảng có nút **+ Thêm tiêu chí lớn (nhóm)**.
* Kéo thả đổi thứ tự nhóm và tiêu chí (trong cùng nhóm) bằng HTML5 Drag and Drop; nếu phức tạp thì dùng 2 nút mũi tên lên/xuống.

### Lưu
* Sửa trên màn hình rồi bấm **Lưu thay đổi** một lần. Khi có thay đổi chưa lưu: hiện chấm "Chưa lưu" cạnh tên biểu mẫu, cảnh báo `beforeunload` khi đóng tab; quay lại danh sách hoặc đổi vai trò thì hỏi "Bỏ thay đổi chưa lưu?".
* Lưu xong: toast "Đã lưu thay đổi", cập nhật "Sửa gần nhất".

### Áp dụng (rubric Nháp)
* Nếu rubric chưa hợp lệ (tổng trọng số ≠ 100% hoặc có nhóm rỗng) thì **cuộn tới lỗi đầu tiên** và toast lý do, không mở hộp thoại.
* Còn thay đổi chưa lưu thì hỏi "Lưu rồi áp dụng?".
* Mở `ConfirmDialog` có ô **"Áp dụng từ ngày"** (input `date`). Chặn ngày quá khứ và ngày ≤ "Áp dụng từ" của rubric mới nhất cùng loại, báo lỗi ngay dưới ô. **Không** có ô "Đến ngày".
* Nội dung xác nhận (tính từ mock data): "Rubric **{X}** sẽ hết áp dụng vào **{ngày − 1}**. **{N}** học kỳ bắt đầu từ ngày này sẽ chuyển sang rubric mới. **{M}** học kỳ đã có phiếu chấm giữ rubric cũ." Xác nhận thì cập nhật ngày 2 rubric và rubric của các học kỳ.

### Đổi ngày áp dụng / Hủy áp dụng (rubric Sắp áp dụng, mới nhất, chưa có phiếu)
* **Đổi ngày:** hộp thoại giống Áp dụng, điền sẵn ngày cũ.
* **Hủy áp dụng:** `ConfirmDialog` "Rubric quay về Nháp. Rubric **{X}** liền trước sẽ áp dụng tiếp (không còn ngày hết áp dụng). **{N}** học kỳ sẽ quay về rubric {X}."

### Tạo / Nhân bản / Xóa
* **Tạo mới:** tạo rubric nháp rỗng có 1 nhóm trống.
* **Nhân bản / Nhân bản để tạo rubric mới:** sao chép toàn bộ nhóm và tiêu chí thành rubric **Nháp** mới tên "{tên cũ} (bản sao)", chưa có ngày áp dụng.
* **Xóa rubric:** chỉ với rubric Nháp, có `ConfirmDialog`.

### 6.3. Khối "Rubric áp dụng" trong màn học kỳ (`#/semesters/{id}`)
* Ô chọn học kỳ ở đầu màn. Bảng 3 dòng (Hướng dẫn / Phản biện / Hội đồng): tên rubric (link sang màn chi tiết) · khoảng áp dụng · số phiếu đã có trong kỳ · Thao tác.
* Khóa ngoại trống: dòng viền amber "Chưa có rubric áp dụng".
* Nút **Đổi rubric** (hộp thoại chọn trong các rubric đã áp dụng cùng loại, không có Nháp) chỉ bấm được khi kỳ **chưa có phiếu** loại đó; ngược lại có icon khóa, `title` "Kỳ đã có phiếu chấm, không đổi được rubric".

---

## 7. Chấm điểm (Giảng viên) – 2 màn

### 7.1. Màn Danh sách sinh viên cần chấm (`#/grading`)
* **Đầu trang:** tiêu đề "Chấm điểm đồ án", ô chọn học kỳ, `Tabs` loại phiếu kèm số lượng: **Hướng dẫn (6)** · **Phản biện (3)** · **Hội đồng (4)** (chỉ hiện loại giảng viên có phân công).
* **Dải tóm tắt:** "Hạn chấm: 20/12/2026 · còn 5 ngày" (quá hạn thì chữ đỏ) và 3 chip đếm **Chưa chấm · Đang nháp · Đã nộp**. Bấm chip thì lọc bảng; chip đang chọn có nền nhấn.
* **Ô tìm kiếm** theo tên hoặc mã SV (lọc ngay khi gõ).
* **Bảng sinh viên.** Cột: STT · Họ tên · Mã SV · Lớp · Tên đề tài (cắt 1 dòng, `title` đầy đủ) · Trạng thái phiếu (badge: Chưa chấm xám / Nháp amber / Đã nộp blue / Đề tài đã hủy slate) · Tiến độ (thanh nhỏ + "x/9") · Điểm (chỉ khi đã nộp, VD "9,0") · Thao tác.
  * Nút thao tác theo trạng thái: **Chấm điểm** · **Tiếp tục chấm** · **Xem phiếu**. Bấm cả dòng cũng mở.
  * Sắp xếp mặc định: Nháp → Chưa chấm → Đã nộp → Đề tài bị hủy.
  * Không có kết quả lọc: trạng thái trống "Không có sinh viên phù hợp".
* Dữ liệu giả: tab Hướng dẫn có **6 sinh viên** (2 chưa chấm, 2 nháp với điểm đã nhập dở, 1 đã nộp, 1 đề tài đã hủy); tab Phản biện và Hội đồng mỗi tab 3–4 sinh viên.

### 7.2. Màn Phiếu chấm của một sinh viên (`#/grading/{sheetId}`)
* **Đầu phiếu (gọn, 2 dòng):**
  * Dòng 1: nút ← + `Breadcrumb` "Chấm điểm › Phiếu hướng dẫn › {Họ tên}"; bên phải 2 nút **‹ Sinh viên trước** / **Sinh viên tiếp ›** (theo thứ tự danh sách đang lọc, hết thì disable).
  * Dòng 2: **{Họ tên}** · {Mã SV} · {Lớp} · tên đề tài · badge trạng thái · "Đã chấm x/9 tiêu chí". Nút nhỏ "Chi tiết" mở ra thêm ngành, cán bộ chấm + đơn vị công tác, hạn chấm.
* **Tiêu đề phiếu** ngay trên bảng, căn giữa, chữ hoa: phiếu hướng dẫn "RUBRIC ĐÁNH GIÁ ĐỒ ÁN TỐT NGHIỆP DÀNH CHO CÁN BỘ HƯỚNG DẪN"; phiếu phản biện / hội đồng đặt tên tương tự.
* Bảng chấm là **`RubricTable` ở chế độ `grade`** (mục 3.1), 4 cột như phiếu giấy: Tiêu chí đánh giá · Trọng số · Điểm tối đa · **Điểm đánh giá (thang 10)**.
  * Dưới ô điểm hiện phần đóng góp, VD "→ 0,85 / 1,0".
  * Dòng nhóm hiện tổng đóng góp tạm tính của nhóm ở cột Điểm đánh giá (VD "1,72 / 2,0").
* Phím `Tab` và `Enter` nhảy sang ô điểm tiếp theo.
* Ô điểm sai (ngoài 0–10 hoặc quá 1 chữ số thập phân) thì viền đỏ + dòng lỗi "Điểm từ 0 đến 10, tối đa 1 chữ số thập phân".
* Ô **Nhận xét** (textarea) ở cuối bảng, placeholder "Nêu rõ ưu, nhược điểm và những nội dung cần chỉnh sửa trong đồ án, câu hỏi (nếu có)."
* **`StickyActionBar`:** bên trái "Tổng phiếu (tạm tính): 7,24" + chữ xám "Đã lưu lúc HH:mm"; bên phải nút **Lưu nháp** (secondary), nút **Nộp phiếu** (primary).
* **Lưu nháp:** chỉ lưu khi bấm nút hoặc `Ctrl+S`. Có thay đổi chưa lưu mà bấm ←, Sinh viên trước/tiếp hoặc đổi vai trò thì hỏi 3 lựa chọn: **Lưu nháp** / **Bỏ thay đổi** / **Ở lại**.
* **Nộp phiếu:**
  * Còn tiêu chí chưa chấm hoặc ô lỗi: cuộn tới ô đầu tiên, viền đỏ, toast "Còn {k} tiêu chí chưa chấm".
  * Đủ: mở `ConfirmDialog` nội dung "Sau khi nộp, phiếu bị khóa vĩnh viễn và không ai mở lại được. Tổng phiếu: 9,015 → Điểm: 9,0." + checkbox "Tôi đã kiểm tra lại toàn bộ điểm" (chưa tick thì nút Nộp báo lỗi, không nộp).
  * Nộp xong: phiếu chuyển chỉ đọc, badge "Đã nộp", hiện thời điểm nộp. Toast có nút **Chấm sinh viên tiếp theo** (sinh viên kế tiếp chưa nộp); không còn ai thì nút đổi thành **Về danh sách**. Danh sách cập nhật chip đếm và trạng thái ngay.
* **Chỉ đọc** (ô nhập thành chữ + `ReadonlyBanner` có lý do) khi: phiếu đã nộp / ngoài thời gian chấm / đề tài bị loại hoặc đã hủy. Dữ liệu giả phải có ít nhất 1 sinh viên ở mỗi trường hợp: chưa chấm, đang nháp, đã nộp, đề tài đã bị hủy.

---

## 8. Màn 3 – Tổng hợp hội đồng (Chủ tịch / Thư ký)

* Tiêu đề: tên hội đồng, phòng, ngày bảo vệ.
* Bảng sinh viên của buổi bảo vệ, mỗi dòng gồm: họ tên, mã SV, đề tài, **tiến độ "3/5 đã nộp"** (kèm thanh nhỏ), 5 cột điểm của 5 thành viên (Chủ tịch, Thư ký, Ủy viên 1–3), cột **Điểm hội đồng (tạm tính)**.
* Ô điểm thành viên: phiếu đã nộp hiện điểm tổng phiếu (2 chữ số thập phân); phiếu nháp hiện chữ xám "Đang chấm"; chưa mở hiện "—".
* Điểm hội đồng chỉ hiện khi có **≥ 3 phiếu đã nộp**, ngược lại hiện "Chưa có điểm".
* Màn này chỉ xem, không có thao tác sửa.

---

## 9. Màn 4 – Điểm của tôi (Sinh viên)

* Thẻ thông tin đề tài (tên đề tài, GVHD, trạng thái).
* Thẻ điểm, **chỉ hiện điểm cuối của từng đầu điểm**, không hiện từng phiếu, điểm tiêu chí hay nhận xét:

```
Điểm hướng dẫn:  8,5
Điểm phản biện:  8,8   (trung bình 2 GV phản biện)
Điểm hội đồng:   Chưa có điểm
Điểm tổng kết:   Chưa có điểm
```

* Điểm hiện **ngay khi có** (không có bước công bố).
* Thêm ô chọn "Xem như sinh viên" (3 sinh viên giả) để demo 3 trường hợp:
  1. Đang chấm dở (như ví dụ trên).
  2. Đã đủ điểm (có cả điểm hội đồng và điểm tổng kết, điểm tổng kết in to nổi bật).
  3. **Bị loại** vì điểm phản biện 4,6 < 5,0: badge đỏ **"Không đạt phản biện"** + lý do ("Điểm phản biện trung bình dưới 5,0"); điểm hướng dẫn và phản biện vẫn hiện; điểm hội đồng và tổng kết hiện **"Không xét"**.

---

## 10. Yêu cầu chất lượng

* Chạy không lỗi console. Không có chữ `undefined`, `NaN` hay số kiểu `7.700000000000001` trên màn hình.
* Mọi nút icon-only có `aria-label`. Ô nhập có `<label>` (có thể ẩn bằng `sr-only`).
* Focus hiển thị rõ (`focus-visible:ring-2 ring-blue-500`).
* Chữ tiêu đề dùng `font-medium` hoặc `font-semibold`, không lạm dụng in đậm.
* Viết hoa kiểu câu ("Lưu thay đổi", không phải "Lưu Thay Đổi").
* Trả về **toàn bộ nội dung file `index.html`** trong một khối code, không lược bớt, không ghi "...phần còn lại tương tự".

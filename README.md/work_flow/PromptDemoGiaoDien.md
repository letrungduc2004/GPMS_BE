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
  1. Trưởng ngành → **Danh sách biểu mẫu** (`#/templates`) → bấm một biểu mẫu → **Chi tiết biểu mẫu** (`#/templates/{id}`)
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
| `Badge` | Các biến thể: `draft` "Nháp" (amber), `active` "Đang áp dụng" (green), `closed` "Đã kết thúc" (slate), `submitted` "Đã nộp" (blue), `disqualified` "Không đạt phản biện" (red). Nền nhạt + chữ đậm cùng tông. |
| `Button` | Biến thể `primary` (nền blue-600, chữ trắng; **tối đa 1 nút primary mỗi màn**), `secondary` (viền), `ghost`, `danger` (chữ đỏ). |
| `ConfirmDialog` | Hộp thoại xác nhận có lớp phủ mờ, **tự xử lý**: khóa focus trong hộp, phím `Esc` để đóng, `role="dialog"`, `aria-modal="true"`, trả focus về nút đã mở khi đóng. |
| `SidePanel` | Panel trượt từ bên phải (rộng ~420px), dùng để xem rộng / sửa một mô tả mức quá dài. Đóng bằng `Esc` hoặc nút X. |
| `ReadonlyBanner` | Dải thông báo ngang (amber hoặc slate) có icon `info` hoặc `lock` và nội dung lý do. |
| `WeightBar` | Thanh tiến độ tổng trọng số: xanh khi = 100%, amber khi < 100%, đỏ khi > 100%. |
| `Toast` | Thông báo góc dưới phải ("Đã lưu thay đổi", lỗi...), tự ẩn sau 3 giây, có thể kèm 1 nút hành động. |
| `Breadcrumb` | Đường dẫn dạng "Cấu hình phiếu chấm › HK1 2026-2027 › Phiếu hướng dẫn", các cấp trước là link. |
| `StickyActionBar` | Thanh dính đáy màn chi tiết, nền trắng viền trên: bên trái là thông tin tóm tắt, bên phải là các nút chính. |
| `Tabs` | Tab gạch chân, có thể hiện chấm đỏ báo lỗi trên nhãn tab. Điều khiển được bằng phím mũi tên, `role="tablist"`. |
| `DropdownMenu` | Menu `⋯` cho các thao tác phụ (Nhân bản, Xóa). Đóng khi bấm ra ngoài hoặc `Esc`. |
| `RubricMatrix` | **Component quan trọng nhất**, dùng chung cho màn Cấu hình (chế độ sửa / chỉ xem) và màn Phiếu chấm (chế độ chấm). Mô tả chi tiết ở mục 3.1. |

### 3.1. `RubricMatrix` – Bảng ma trận tiêu chí đánh giá

Phải hiển thị **giống mẫu phiếu chấm giấy của trường**: một bảng kẻ ô đầy đủ, tiêu đề "Tiêu chí đánh giá:" phía trên.

**Các cột (theo đúng thứ tự):**

| Tiêu chí đánh giá | Yếu (0 - 39%) | Trung bình (40 - 54%) | Khá (55 - 69%) | Giỏi (70 - 84%) | Xuất sắc (85 - 100%) | Trọng số | Điểm tối đa | Điểm đánh giá |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: | :---: | :---: |

* Tên và khoảng % của 5 cột mức **lấy từ cấu hình thang đo của biểu mẫu** (mục 6), không viết cứng. Tiêu đề cột 2 dòng: tên mức + khoảng %.
* **Dòng nhóm (tiêu chí lớn):** VD "**1. Hình thức ĐATN**". Ô tên in đậm, 5 ô mức để trống, ô Trọng số = tổng trọng số các tiêu chí con (VD **20%**), ô Điểm tối đa = tổng điểm tối đa (VD **2,0**), cả hai in đậm, tự tính. Nền xám rất nhạt.
* **Dòng tiêu chí (tiêu chí nhỏ):** ô tên dạng "**1.1** Thực hiện đúng theo quy định về cấu trúc, cách trình bày, định dạng, tham khảo" (số thứ tự in đậm, tự đánh theo vị trí). 5 ô mức chứa **mô tả của tiêu chí ở từng mức** (chữ nhỏ, cho xuống dòng, hỗ trợ xuống dòng / gạch đầu dòng trong mô tả). Trọng số (VD 5%), Điểm tối đa (VD 0,5).
* **Dòng tổng cuối bảng:** "TỔNG", Trọng số **100%**, Điểm tối đa **10,0** (tự tính; nếu khác 100% thì tô đỏ).
* Độ rộng cột gợi ý: tên tiêu chí ~16%, mỗi cột mức ~14%, 3 cột số ~5–6% mỗi cột. Bảng có thể rộng hơn màn hình thì cho cuộn ngang bên trong khung bảng; giữ cố định (sticky) cột tên tiêu chí và hàng tiêu đề.

**3 chế độ của `RubricMatrix`:**

| Chế độ | Dùng ở | Hành vi |
| :--- | :--- | :--- |
| `edit` | Biểu mẫu nháp | Mọi ô (tên nhóm, tên tiêu chí, 5 mô tả mức, trọng số, điểm tối đa) **sửa trực tiếp ngay trong ô** (textarea tự giãn chiều cao, viền chỉ hiện khi hover/focus). Cột "Điểm đánh giá" ẩn đi, thay bằng cột thao tác (kéo, xóa). |
| `view` | Biểu mẫu active / đã kết thúc | Giống `edit` nhưng chỉ đọc, cột "Điểm đánh giá" để trống. |
| `grade` | Phiếu chấm của giảng viên | Mô tả chỉ đọc; cột "Điểm đánh giá" là ô nhập điểm. Khi nhập điểm, **ô mô tả của mức tương ứng được tô sáng** (nền màu nhạt theo mức + viền) để giảng viên thấy ngay mình đang chấm ở mức nào. Bấm vào một ô mô tả mức thì điền sẵn điểm gợi ý (cận dưới của mức đó, VD Giỏi 70% → 7,0) vào ô điểm và focus ô đó để giảng viên chỉnh lại. |

---

## 4. Dữ liệu giả lập (đặt trong `const mockData`)

* **Học kỳ:**
  * `HK2 2025-2026` – `COMPLETED` (Đã kết thúc)
  * `HK1 2026-2027` – `ONGOING` (Đang diễn ra)
  * `HK2 2026-2027` – `UPCOMING` (Chưa bắt đầu)
* **Loại phiếu:** `ADVISOR` (Phiếu hướng dẫn), `EXAMINER` (Phiếu phản biện), `COUNCIL` (Phiếu hội đồng).
* **Biểu mẫu:**
  * HK2 2025-2026: 1 biểu mẫu `ADVISOR` active.
  * HK1 2026-2027: biểu mẫu `ADVISOR` "Rubric HD v1" **active** (đã có 2 phiếu `SUBMITTED`), biểu mẫu `ADVISOR` "Rubric HD v2" nháp; 1 biểu mẫu `EXAMINER` active (chỉ có phiếu nháp); `COUNCIL` chưa có biểu mẫu.
  * HK2 2026-2027: 1 biểu mẫu `ADVISOR` nháp.
* **Nội dung biểu mẫu hướng dẫn chuẩn TLU** (dùng cho các biểu mẫu `ADVISOR`; các loại khác có thể rút gọn 2–3 nhóm):

| Nhóm | Tiêu chí | Trọng số |
| :--- | :--- | :---: |
| 1. Chuyên cần, ý thức và thái độ | 1.1 Tham gia đầy đủ các buổi hướng dẫn theo quy định | 10 |
| | 1.2 Nghiêm túc, tích cực tham gia trao đổi, thảo luận | 10 |
| 2. Tiến độ thực hiện | 2.1 Thực hiện các nội dung theo đúng đề cương và yêu cầu của GVHD | 15 |
| | 2.2 Nộp tiến độ đồ án đúng hạn | 15 |
| 3. Đánh giá kết quả thực hiện | 3.1 Hoàn thành và đảm bảo đầy đủ nội dung theo yêu cầu học phần ĐATN | 25 |
| | 3.2 Đảm bảo yêu cầu về hình thức trình bày, bản vẽ, tham khảo | 15 |
| 4. Tính khoa học và ứng dụng thực tiễn | 4.1 Tính mới, tính sáng tạo | 3 |
| | 4.2 Phạm vi và mức độ ứng dụng | 4 |
| | 4.3 Triển vọng của đề tài | 3 |

  Mỗi tiêu chí có 5 mô tả mức: Yếu, Trung bình, Khá, Giỏi, Xuất sắc (tự viết nội dung ngắn hợp lý, ví dụ cho 1.1: "Tham gia dưới 39% số buổi...", "Tham gia 40% - 54% số buổi..."...).

  Biểu mẫu nháp "Rubric HD v2" cố tình **sai**: nhóm 4 chưa có tiêu chí nào và tổng trọng số = 90%, để demo lỗi validate.
* **Nội dung biểu mẫu phản biện** (`EXAMINER`), nhóm 1 lấy đúng theo mẫu của trường (các nhóm sau tự bổ sung hợp lý sao cho tổng = 100%):

| Nhóm / Tiêu chí | Yếu | Trung bình | Khá | Giỏi | Xuất sắc | Trọng số |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| **1. Hình thức ĐATN** | | | | | | **20%** |
| 1.1 Thực hiện đúng theo quy định về cấu trúc, cách trình bày, định dạng, tham khảo | Thực hiện dưới 39% các nội dung đúng theo quy định của Trường về cấu trúc, cách trình bày, định dạng<br>- Không trích dẫn tham khảo với các nội dung tham khảo | Thực hiện các nội dung (40-54%) đúng theo quy định của Trường về cấu trúc, cách trình bày, định dạng<br>- Còn rất nhiều nội dung tham khảo chưa trích dẫn | Thực hiện các nội dung (55-69%) đúng theo quy định của Trường về cấu trúc, cách trình bày, định dạng<br>- Còn nhiều nội dung tham khảo chưa trích dẫn | Thực hiện các nội dung (70-84%) đúng theo quy định của Trường về cấu trúc, cách trình bày, định dạng<br>- Còn một số nội dung tham khảo chưa trích dẫn | Thực hiện các nội dung (>84%) đúng theo quy định của Trường về cấu trúc, cách trình bày, định dạng<br>- Các nội dung tham khảo được trích dẫn hết | 5% |
| 1.2 Văn phong khoa học, lỗi chính tả, lỗi đánh máy | Còn rất nhiều lỗi chính tả, lỗi đánh máy. Văn phong không phù hợp với nghiên cứu khoa học. | Còn nhiều lỗi chính tả, lỗi đánh máy. Văn phong không hoàn toàn phù hợp với nghiên cứu khoa học. | Còn một số lỗi chính tả, đánh máy. Văn phong sử dụng trong một số trường hợp chưa hoàn toàn phù hợp với nghiên cứu khoa học | Còn rất ít lỗi chính tả, đánh máy. Văn phong sử dụng hầu hết phù hợp với nghiên cứu khoa học | Không có lỗi chính tả, lỗi đánh máy. Văn phong sử dụng phù hợp với nghiên cứu khoa học, chính xác, mạch lạc, rõ ràng và ngắn gọn. | 5% |
| 1.3, 1.4 | (tự bổ sung, VD: chất lượng hình vẽ/bảng biểu; tóm tắt và kết luận) | | | | | 5% mỗi tiêu chí |
* **Giảng viên, sinh viên:** khoảng 10 sinh viên giả (họ tên, mã SV, lớp, ngành, tên đề tài) chia cho các tab ở mục 7.1, 5 thành viên hội đồng (Chủ tịch, Thư ký, 3 Ủy viên).

---

## 5. Quy tắc tính điểm (phải làm đúng)

* Điểm tiêu chí: **0 – 10**, tối đa **1 chữ số thập phân** (8,5 hợp lệ; 8,55 bị chặn). Cho phép người dùng gõ cả dấu `.` và `,`.
* Tổng phiếu = Σ(điểm × trọng số / 100), **không làm tròn**.
* Điểm hướng dẫn = làm tròn 1 chữ số của tổng phiếu GVHD.
* Điểm phản biện = làm tròn 1 chữ số của **trung bình** 2 phiếu phản biện.
* Điểm hội đồng = làm tròn 1 chữ số của trung bình các phiếu hội đồng **đã nộp** (cần ít nhất 3).
* Điểm tổng kết = làm tròn 1 chữ số của (HD + PB + HĐ) / 3, tính từ 3 điểm **đã làm tròn**.
* Làm tròn kiểu **HALF_UP** (4,95 → 5,0). **Tránh lỗi số thực của JS**: quy điểm về số nguyên (điểm × 10, trọng số × 100) rồi mới cộng, hoặc tự viết hàm `roundHalfUp(value, digits)` dùng `Number.EPSILON`. Ví dụ kiểm tra: điểm 8,6 / 9,1 / 9,3 / 8,4 / 9,8 với trọng số 20 / 30 / 25 / 15 / 10 → tổng phiếu **9,015** → làm tròn **9,0**.
* Mức đánh giá suy ra từ điểm tiêu chí (điểm × 10 = %) theo **thang đo của biểu mẫu** (mục 6). Mặc định: Yếu 0–39%, Trung bình 40–54%, Khá 55–69%, Giỏi 70–84%, Xuất sắc 85–100%. Hàm `getLevel(score, scale)` nhận thang đo làm tham số, không dùng hằng số viết cứng.
* **Trọng số và Điểm tối đa luôn đồng bộ:** Điểm tối đa = Trọng số × 10 / 100 (VD 5% ↔ 0,5; 15% ↔ 1,5). Trưởng ngành sửa ô nào thì ô kia tự cập nhật theo. Điểm tối đa của nhóm và của toàn biểu mẫu là tổng các tiêu chí con.
* Ô "Điểm đánh giá" giảng viên nhập trên **thang 10** của từng tiêu chí (tiêu đề cột ghi rõ "Điểm đánh giá (thang 10)"); dưới ô hiện chữ nhỏ phần đóng góp, VD "→ 0,43 / 0,5".
* Giá trị chưa có hiển thị **"Chưa có điểm"**, không để trống, không hiện 0.

---

## 6. Cấu hình biểu mẫu (Trưởng ngành) – 2 màn

### 6.1. Màn Danh sách biểu mẫu trong kỳ (`#/templates`)
* **Đầu trang:** tiêu đề "Cấu hình phiếu chấm", ô chọn học kỳ (kèm badge trạng thái kỳ, mặc định kỳ đang diễn ra), nút **Tạo biểu mẫu** (primary, mở hộp thoại chọn loại phiếu + nhập tên) và **Nhân bản từ kỳ trước** (secondary, hộp thoại chọn biểu mẫu nguồn). Kỳ COMPLETED ẩn 2 nút này.
* **3 thẻ tổng quan** xếp ngang (Phiếu hướng dẫn / Phiếu phản biện / Phiếu hội đồng). Mỗi thẻ: icon loại phiếu, tên biểu mẫu đang áp dụng + badge "Đang áp dụng", số bản nháp. Loại chưa có biểu mẫu active trong kỳ đang diễn ra thì thẻ viền amber + "Chưa có biểu mẫu áp dụng". Bấm thẻ thì lọc bảng theo loại đó (bấm lại để bỏ lọc).
* **Bảng biểu mẫu** nhóm theo loại phiếu (mỗi nhóm có dòng tiêu đề nhóm), biểu mẫu active đứng đầu nhóm. Cột: Tên · Trạng thái (badge) · Tổng trọng số (đỏ nếu ≠ 100%) · Số tiêu chí · Sửa gần nhất (tên + thời gian) · Thao tác.
  * Biểu mẫu nháp chưa hợp lệ: icon `triangle-alert` amber cạnh tên, `title` "Chưa đủ điều kiện kích hoạt".
  * Bấm cả dòng hoặc nút **Mở** để sang màn chi tiết. Menu `⋯`: Nhân bản, Xóa (chỉ nháp, có `ConfirmDialog`).
  * Không có nút Kích hoạt ở danh sách (kích hoạt làm ở màn chi tiết).
* Nhóm chưa có biểu mẫu: dòng trống "Chưa có biểu mẫu" + nút nhỏ Tạo mới / Nhân bản từ kỳ trước.
* Tạo hoặc nhân bản xong thì **chuyển thẳng sang màn chi tiết** của biểu mẫu mới + toast.

### 6.2. Màn Chi tiết biểu mẫu (`#/templates/{id}`)

**Đầu trang (gọn, 2 dòng):**
* Dòng 1: nút ← + `Breadcrumb` "Cấu hình phiếu chấm › {Học kỳ} › {Loại phiếu}".
* Dòng 2: tên biểu mẫu (input không viền khi nháp, chữ thường khi chỉ đọc) + badge trạng thái + chấm cam "Chưa lưu" nếu có thay đổi · `WeightBar` thu nhỏ (rộng ~200px, VD "90% / 100%") · chữ xám "Sửa gần nhất: {tên} lúc {giờ}" · menu `⋯` (Nhân bản, Xóa biểu mẫu).
* `ReadonlyBanner` ngay dưới khi chỉ đọc (xem bảng trạng thái bên dưới).

**2 tab** (`Tabs`), mỗi lúc chỉ hiện một phần:
* **Tiêu chí đánh giá** (mặc định): `RubricMatrix` chiếm toàn bộ chiều rộng.
* **Thang đo đánh giá**: thẻ cấu hình 5 mức (mục (b) bên dưới).
* Tab đang có lỗi hiện chấm đỏ trên nhãn.

**`StickyActionBar`** (chỉ khi được sửa): bên trái "{k} lỗi cần sửa" (link đỏ, bấm thì chuyển tab và cuộn tới lỗi đầu tiên) hoặc "Sẵn sàng kích hoạt" (xanh); bên phải nút **Lưu thay đổi** (secondary) và **Kích hoạt** (primary).

### Trạng thái hiển thị và quyền thao tác

| `isActive` | Trạng thái kỳ | Badge | Thao tác |
| :--- | :--- | :--- | :--- |
| false | UPCOMING | Nháp | Sửa, xóa. Banner amber: "Kỳ chưa bắt đầu nên biểu mẫu chỉ ở dạng nháp. Kích hoạt được khi kỳ chuyển sang đang diễn ra." Nút Kích hoạt có icon khóa, bấm thì toast lý do. |
| false | ONGOING | Nháp | Sửa, xóa, kích hoạt. |
| true | ONGOING | Đang áp dụng | **Chỉ xem** (mọi ô nhập chuyển thành chữ). Banner: "Biểu mẫu đang áp dụng nên không sửa được. Hãy nhân bản để sửa." + nút **Nhân bản để sửa**. |
| bất kỳ | COMPLETED | Đã kết thúc | Chỉ xem, không có nút thao tác nào. |

### Nội dung các tab

**(b) Tab "Thang đo đánh giá"** (cấu hình 5 mức của biểu mẫu):
* Một hàng 5 ô, mỗi ô gồm: **tên mức** (input, VD "Yếu"), **từ %** và **đến %** (2 input số), một chấm màu của mức.
* Có thanh trực quan 0 → 100% chia 5 đoạn màu theo khoảng đã nhập.
* Nút "Khôi phục thang đo mặc định TLU".
* Validate ngay khi gõ: mức đầu bắt đầu từ 0, mức cuối kết thúc ở 100, các khoảng **liền nhau, không chồng, không hở** (mức sau bắt đầu = mức trước kết thúc + 1, VD 0–39, 40–54...). Sai thì viền đỏ ô lỗi + dòng lỗi.
* Số mức cố định là 5 (không thêm/bớt). Đổi tên hoặc khoảng % thì tiêu đề 5 cột trong `RubricMatrix` cập nhật ngay.

**(c) Tab "Tiêu chí đánh giá" – `RubricMatrix` ở chế độ `edit`** (chế độ `view` khi chỉ đọc):
* Sửa trực tiếp trong ô: tên nhóm, tên tiêu chí, 5 mô tả mức, trọng số, điểm tối đa (2 ô này đồng bộ với nhau như mục 5).
* Dòng nhóm có: icon kéo (`grip-vertical`), nút **+ Thêm tiêu chí** vào nhóm, nút xóa nhóm. Trọng số / điểm tối đa của nhóm tự tính, chỉ đọc.
* Dòng tiêu chí có: icon kéo, nút xóa. Số thứ tự (1.1, 1.2...) tự đánh lại khi thêm/xóa/kéo.
* Ô mô tả mức còn trống thì hiện placeholder xám "Nhập mô tả mức {tên mức}" và viền vàng nhạt để nhắc.
* Nhóm rỗng hiện một dòng lỗi đỏ ngay dưới dòng nhóm: "Nhóm cần ít nhất 1 tiêu chí".
* Dưới bảng có nút **+ Thêm tiêu chí lớn (nhóm)**.
* Kéo thả đổi thứ tự nhóm và tiêu chí (trong cùng nhóm) bằng HTML5 Drag and Drop; nếu phức tạp thì dùng 2 nút mũi tên lên/xuống.
* Không cần `SidePanel` để sửa mô tả nữa (sửa thẳng trong ô); `SidePanel` chỉ dùng để xem rộng khi mô tả quá dài (nút phóng to nhỏ ở góc ô).

### Lưu
* Sửa trên màn hình rồi bấm **Lưu thay đổi** một lần. Khi có thay đổi chưa lưu: hiện chấm "Chưa lưu" cạnh tên biểu mẫu, cảnh báo `beforeunload` khi đóng tab; quay lại danh sách hoặc đổi vai trò thì hỏi "Bỏ thay đổi chưa lưu?".
* Lưu xong: toast "Đã lưu thay đổi", cập nhật "Sửa gần nhất".

### Kích hoạt
* Nút luôn bấm được (trừ kỳ UPCOMING / COMPLETED). Nếu biểu mẫu chưa hợp lệ (tổng trọng số ≠ 100%, có nhóm rỗng, hoặc thang đo sai) thì **chuyển sang tab có lỗi, cuộn tới lỗi đầu tiên** và toast lý do, không mở hộp xác nhận.
* Còn thay đổi chưa lưu thì hỏi "Lưu rồi kích hoạt?".
* Nếu biểu mẫu active hiện tại đã có phiếu `SUBMITTED`: toast/hộp thông báo "Đã có phiếu chấm được nộp bằng biểu mẫu đang áp dụng nên không thể đổi biểu mẫu."
* Ngược lại mở `ConfirmDialog`: "Biểu mẫu **{X}** đang áp dụng sẽ bị tắt. **{N}** phiếu nháp sẽ chuyển sang biểu mẫu mới và **mất điểm đã nhập**." Xác nhận thì đổi trạng thái 2 biểu mẫu.

### Tạo / Nhân bản / Xóa
* **Tạo mới:** tạo biểu mẫu nháp rỗng có 1 nhóm trống.
* **Nhân bản từ kỳ trước / Nhân bản để sửa:** sao chép toàn bộ nhóm và tiêu chí thành biểu mẫu **nháp** mới tên "{tên cũ} (bản sao)".
* **Xóa biểu mẫu:** chỉ với biểu mẫu nháp, có `ConfirmDialog`.
* Kỳ COMPLETED: không hiện nút Tạo / Nhân bản.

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
  * Dòng 2: **{Họ tên}** · {Mã SV} · {Lớp} · tên đề tài · badge trạng thái · "Đã chấm x/9 tiêu chí". Nút nhỏ "Chi tiết" mở ra thêm ngành, GVHD, hạn chấm.
* Bảng chấm là **`RubricMatrix` ở chế độ `grade`** (mục 3.1), hiển thị đầy đủ như phiếu giấy: tên tiêu chí, 5 cột mô tả mức, Trọng số, Điểm tối đa, **Điểm đánh giá (thang 10)**.
  * Nhập điểm thì ô mô tả của mức tương ứng được tô sáng theo màu mức (Yếu đỏ, Trung bình cam, Khá vàng, Giỏi xanh dương, Xuất sắc xanh lá, nền rất nhạt + viền đậm hơn).
  * Bấm vào một ô mô tả mức thì điền điểm gợi ý (cận dưới của mức) vào ô điểm và focus ô đó.
  * Dưới ô điểm hiện phần đóng góp, VD "→ 0,43 / 0,5".
  * Dòng nhóm hiện tổng đóng góp tạm tính của nhóm ở cột Điểm đánh giá (VD "1,72 / 2,0").
  * Icon ghi chú ở cột Điểm đánh giá: bấm thì mở một dòng textarea ghi chú ngay dưới tiêu chí (trải hết chiều ngang bảng).
* Phím `Tab` và `Enter` nhảy sang ô điểm tiếp theo.
* Ô điểm sai (ngoài 0–10 hoặc quá 1 chữ số thập phân) thì viền đỏ + dòng lỗi "Điểm từ 0 đến 10, tối đa 1 chữ số thập phân".
* Ô **Nhận xét chung** (textarea) ở cuối bảng, placeholder "Ưu, nhược điểm và nội dung cần chỉnh sửa".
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

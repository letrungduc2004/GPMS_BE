---
name: system-test-report-5-3
description: >-
  Sử dụng skill này khi viết system test (FRs) theo luồng nghiệp vụ của GPMS trên giao diện thật,
  dùng MCP Playwright (hoặc trình duyệt tích hợp) để đọc giao diện và Playwright Test để chạy,
  hoặc khi lấy kết quả cho báo cáo 5.3 System Test. Ví dụ: "viết system test cho luồng cấu hình rubric",
  "test luồng chuẩn bị học kỳ trên giao diện", "chạy system test round 2", "xuất báo cáo 5.3",
  "đối chiếu tài liệu work_flow với code". Quy trình: đối chiếu tài liệu với code → user chốt →
  viết test case → MCP khám phá giao diện → sinh script Playwright → user chạy → reporter xuất file mapping .xlsx.
---

# System test (FRs) GPMS bằng Playwright → file mapping báo cáo 5.3

Quy trình giống 5.1 và 5.2: AI viết test, **user chạy**, reporter lấy kết quả **thật** và ghi file mapping `.xlsx`, user tự dán vào báo cáo. **Không bao giờ sửa trực tiếp file báo cáo Excel của user hay file template** (`doc/test_template/G14_Report-5.3_System Test_FRs.xlsx`).

5.3 test **cả một luồng nghiệp vụ** qua nhiều màn hình, nhiều role. Test **một chức năng trên một màn hình** (kiểm tra chỗ nối FE ↔ BE) thuộc báo cáo 5.2, skill `integration-test-report-5-2`.

Phân vai giữa hai công cụ:

| Công cụ | Dùng để | KHÔNG dùng để |
|---|---|---|
| MCP Playwright / trình duyệt tích hợp | Mở giao diện thật, đọc cây accessibility, lấy selector, xác nhận các bước thao tác có làm được không | Tự chấm Passed/Failed, chạy test cho báo cáo |
| Playwright Test (`@playwright/test`) | Chạy script cố định có assertion, lặp lại được cho Round 1–3, chụp ảnh làm bằng chứng | Khám phá giao diện |

## Nguyên tắc bắt buộc

1. **Expected lấy từ yêu cầu nghiệp vụ, không lấy từ code.** Nguồn là `doc/work_flow/`, `doc/case_execution/`, `doc/screen/` sau khi user đã chốt các điểm lệch (Bước 1). Viết Expected theo code thì test luôn xanh và không phát hiện được lỗi nghiệp vụ nào.
2. **Tài liệu lệch với code thì HỎI user, không tự chọn bên đúng.** AI chỉ liệt kê điểm lệch; user quyết định theo tài liệu hay theo code.
3. **Kết quả lấy từ lần chạy Playwright Test thật.** Không lấy kết quả từ việc AI thao tác qua MCP. Test fail là kết quả hợp lệ (defect): KHÔNG sửa assertion, KHÔNG `test.skip`/`test.fixme`, KHÔNG sửa code production hay frontend cho test xanh khi user chưa đồng ý.
4. **Test case là đặc tả, khớp 1-1 với script.** Mỗi ý trong `expected` có `expect(...)` tương ứng; mỗi bước trong `procedure` có thao tác tương ứng; dữ liệu ghi trong `procedure` đúng dữ liệu script nhập.
5. **Viết bằng lời người dùng.** Procedure là thao tác trên giao diện ("Bấm nút \"Thêm mới\"", "Chọn học kỳ \"Học kỳ 1 2026-2027\""), không ghi URL API, selector, tên hàm. Expected ghi đúng từng chữ thông báo hiển thị trên màn hình.
6. **An toàn:**
   - Chỉ chạy trên môi trường local (xem mục **Thông tin môi trường**). DB local đang dùng chung với dev nên chỉ thao tác trên dữ liệu do test tạo và dọn sau mỗi test; không sửa/xóa dữ liệu có sẵn.
   - Không nhập mật khẩu, không đăng nhập qua trang Google/OAuth thật. Đăng nhập theo mục **Đăng nhập trong test**.
   - Không hard-code email tài khoản trong script; đọc từ biến môi trường. Không ghi email, token ra log hay báo cáo.
   - Không đọc `application.properties`, `oauth2GpmsConfig.json`, file `.env` của frontend.
   - Qua MCP: không bấm nút xóa/gửi/công bố trên dữ liệu không phải do test tạo ra; gặp trang đăng nhập Google thì dừng và báo user.

## Thông tin môi trường (hỏi user lần đầu, rồi ghi lại vào mục này ở cả `.claude` và `.agents`)

| Mục | Giá trị |
|---|---|
| Repo / thư mục frontend | `FE/Frontend/Lecturer` (TBM, Admin, giảng viên) và `FE/Frontend/Student` (sinh viên), React + Vite (tính từ thư mục chứa `BE/` và `FE/`) |
| URL frontend khi chạy local | `http://localhost:5173` (app Lecturer: giảng viên, Trưởng bộ môn, Admin); `http://localhost:5174` (app Student: sinh viên). Playwright chia 2 project `lecturer` / `student` theo 2 URL này |
| URL backend khi chạy local | User điền vào `E2E_API_URL` trong `FE/Frontend/e2e/.env.e2e` (FE lấy từ `VITE_API_BASE_URL` trong `.env.local`, AI không đọc file đó). Token là cookie HttpOnly `access_token` của domain backend |
| Thư mục đặt project Playwright | `FE/Frontend/e2e/`, dùng chung cho 5.2 (`tests/integration/`), 5.3 (`tests/<workflow>/`) và 5.4 (`tests/nfr/`) |
| DB dùng để chạy test | `tlu_gpms_system` trên MySQL local, **user chốt dùng chung với DB dev** (không có DB test riêng). Vì vậy BẮT BUỘC: chỉ thao tác trên dữ liệu do test tạo (mã/tên riêng, ví dụ mã SV `999xxxxxxx`, email `itc.<...>@gmail.com`), dọn bằng API ngay sau mỗi test, không sửa/xóa dữ liệu có sẵn; test nào không dọn được thì báo user trước khi viết |
| Email tài khoản test theo role | User tự điền vào `FE/Frontend/e2e/.env.e2e` (copy từ `.env.e2e.example`, file thật đã `.gitignore`). AI không hỏi, không đọc, không ghi email ra chat hay file commit |

Khi mục nào còn "Chưa xác định" thì hỏi user trước khi làm bước cần đến nó. KHÔNG đoán URL hay vị trí repo.

## Đăng nhập trong test

GPMS chỉ đăng nhập bằng Google OAuth2, Playwright không đi qua được trang Google. Backend có endpoint public `POST /login-postman` (body là email, trả token trong `data`, xem `AuthenticationController`). Cách dùng trong Playwright:
- `global-setup` nạp `FE/Frontend/e2e/.env.e2e`, gọi `POST /login-postman` (tại `E2E_API_URL`) cho từng role cần dùng, email đọc từ biến `E2E_EMAIL_<ROLE>` (ví dụ `E2E_EMAIL_HEAD_OF_MAJOR`), rồi `context.addCookies` cookie `access_token` cho domain backend và lưu `storageState` theo role (`.auth/<role>.json`, đã `.gitignore`). Role nào để trống email thì bỏ qua role đó và báo rõ test nào không chạy được.
- Mỗi test dùng `test.use({ storageState: '.auth/head_of_major.json' })` theo role của case.
- Email là tài khoản test trên DB local, do user tự điền biến môi trường. AI không hỏi, không ghi email ra chat hay file commit.
- Nếu frontend không đọc cookie mà lưu token kiểu khác (localStorage...), dùng MCP xem cách frontend lưu token sau khi user tự đăng nhập, rồi báo user trước khi đổi cách làm.

## Bước 1 — Đối chiếu tài liệu với code (BẮT BUỘC, trước khi viết case)

1. Đọc tài liệu luồng (`doc/work_flow/<luồng>.md`, `doc/case_execution/<tính năng>.md`, `doc/screen/<màn hình>.md`).
2. Đọc code tương ứng: Controller, ServiceImpl (`@PreAuthorize`, kiểm tra trạng thái), `ErrorCode.java`.
3. Lập bảng điểm lệch, mỗi dòng một điểm:

| # | Bước trong luồng | Tài liệu nói | Code đang làm | Vị trí code |
|---|---|---|---|---|
| 1 | TBM sửa rubric đang dùng | Cho sửa | Chặn, báo "…" | `features/score_config/service/impl/...:120` |

4. Gửi bảng cho user và hỏi từng điểm: **theo tài liệu** (test sẽ Failed, ghi defect) hay **theo code** (đề nghị user cập nhật tài liệu). Dùng AskUserQuestion nếu ít điểm. Chưa có câu trả lời thì không viết Expected cho điểm đó.
5. Phần tài liệu không nhắc tới (ví dụ thông báo lỗi chi tiết) → hỏi user, không tự lấy từ code mà không nói rõ.

## Bước 2 — Viết test case (user duyệt trước khi viết script)

Cấu trúc theo template 5.3: mỗi **Workflow** là 1 sheet, trong sheet chia nhóm theo **Scenario**, mỗi Scenario có nhiều test case.

- **Mã case:** `STC###`, tiếp nối số lớn nhất đã dùng (Grep `STC[0-9]{3}` trong thư mục Playwright), không trùng giữa các workflow.
- **Scenario:** một nhánh của luồng, ví dụ "Scenario: TBM tạo và kích hoạt rubric", "Scenario: Giảng viên chấm theo rubric đã kích hoạt".
- Mỗi Scenario nên có: luồng chính thành công đi hết các bước và nhiều role; nhánh bị chặn do sai trạng thái (đã khóa, đã hết hạn, chưa duyệt); nhánh nhập sai trên form; role không được phép không thấy nút/menu hoặc bị chặn.
- Viết bảng case cho user xem trước khi sinh script:

| Trường | Cách viết |
|---|---|
| `description` | 1 dòng, "Kiểm tra <hành động> khi <điều kiện>" |
| `procedure` | Các bước đánh số, mỗi bước 1 thao tác trên giao diện. Bước 1 là đăng nhập vai trò gì (tên tiếng Việt). Đổi role giữa luồng thì ghi rõ "Đăng xuất, đăng nhập vai trò Giảng viên hướng dẫn" |
| `expected` | Những gì người dùng thấy: thông báo (đúng từng chữ), dòng mới trong bảng, trạng thái đổi, nút bị ẩn/khóa |
| `precondition` | Dữ liệu cần có trước, có thể là case khác ("Đã chạy STC001"). Không có thì `N/A` |

## Bước 3 — Khám phá giao diện bằng MCP

Dùng MCP Playwright (nếu đã cấu hình) hoặc trình duyệt tích hợp của app (`mcp__Claude_Browser__*`):
1. Mở URL frontend local. Nếu cần đăng nhập, nhờ user tự đăng nhập trong trình duyệt, hoặc dùng cookie từ `/login-postman` như mục **Đăng nhập trong test**.
2. Đi theo từng bước trong `procedure`, dùng `read_page`/`find` (ưu tiên hơn screenshot) để lấy role, label, text của phần tử.
3. Ghi lại selector theo thứ tự ưu tiên: `getByRole(..., { name })` → `getByLabel` → `getByPlaceholder` → `getByText` → `getByTestId`. Không dùng CSS/XPath theo class sinh tự động.
4. Bước nào không làm được trên giao diện (thiếu nút, trang lỗi) → báo user, không tự đổi `procedure`.
5. Chỉ thao tác trên dữ liệu do chính test tạo. Không bấm hành động không đảo ngược (xóa, gửi, công bố) trên dữ liệu có sẵn.

## Bước 4 — Viết script Playwright Test

Hạ tầng dùng chung (tạo ở lần đầu, các lần sau KHÔNG sửa trừ khi user yêu cầu), trong thư mục Playwright:

| File | Vai trò |
|---|---|
| `support/system-test-case.ts` | Hàm `defineCase({ id, workflow, sheet, scenario, description, procedure, expected, precondition })` trả về `title` và `annotation` cho `test(...)` |
| `support/global-setup.ts` | Đăng nhập từng role qua `/login-postman`, lưu `.auth/<role>.json` |
| `reporters/system-test-reporter.ts` | Gom kết quả theo workflow → ghi TSV vào `System_Test_Report/<workflow>/` → gọi `java ReportXlsx.java` để ra `.xlsx` (xem Bước 5) |
| `playwright.config.ts` | `baseURL` từ biến môi trường, `globalSetup`, reporter trên, `screenshot: 'only-on-failure'`, `trace: 'retain-on-failure'`, `retries: 0` |

Khung một test:
```ts
import { test, expect } from '@playwright/test';
import { defineCase } from '../../support/system-test-case';

const STC001 = defineCase({
  id: 'STC001',
  workflow: 'CauHinhRubric',              // tên workflow = tên thư mục và tên file báo cáo
  sheet: 'CauHinhRubric',                 // tên sheet trong file .xlsx
  scenario: 'TBM tạo và kích hoạt rubric',
  description: 'Kiểm tra TBM tạo rubric mới khi nhập đủ thông tin hợp lệ',
  procedure: '1. Đăng nhập vai trò Trưởng bộ môn.\n'
           + '2. Vào menu "Cấu hình rubric", bấm "Thêm mới".\n'
           + '3. Nhập tên "Rubric GVHD 2026", thang điểm 10, bấm "Lưu".',
  expected: 'Hiện thông báo "Thêm mới thành công".\n'
          + 'Bảng rubric có dòng "Rubric GVHD 2026" ở trạng thái "Nháp".',
  precondition: 'Có tài khoản Trưởng bộ môn; chưa có rubric tên "Rubric GVHD 2026"',
});

test.describe(STC001.scenario, () => {
  test.use({ storageState: '.auth/head_of_major.json' });

  test(STC001.title, { annotation: STC001.annotation }, async ({ page }) => {
    await page.goto('/');
    await page.getByRole('link', { name: 'Cấu hình rubric' }).click();
    await page.getByRole('button', { name: 'Thêm mới' }).click();
    await page.getByLabel('Tên rubric').fill('Rubric GVHD 2026');
    await page.getByLabel('Thang điểm').fill('10');
    await page.getByRole('button', { name: 'Lưu' }).click();

    await expect(page.getByText('Thêm mới thành công')).toBeVisible();
    const row = page.getByRole('row', { name: /Rubric GVHD 2026/ });
    await expect(row).toContainText('Nháp');
  });
});
```
Quy tắc script:
- Mỗi file spec là 1 workflow, đặt ở `tests/<workflow>/`. Mỗi `test(...)` đúng 1 case STC.
- Dùng `expect` tự chờ (web-first assertion). KHÔNG dùng `page.waitForTimeout`.
- Dữ liệu test có tên riêng, dễ nhận ra (thêm hậu tố thời gian nếu cần) và được dọn sau khi chạy (`afterAll` gọi API xóa). System test KHÔNG rollback được như `@Transactional` và DB dùng chung với dev không reset được, nên dữ liệu không dọn được bằng API thì báo user trước khi viết case.
- Case phụ thuộc case trước thì dùng `test.describe.configure({ mode: 'serial' })` và ghi rõ trong `precondition`.
- Cần đối chiếu dữ liệu không hiện trên giao diện (ví dụ đồ án được tạo trong học kỳ, tài khoản bị khóa) → dùng chung `support/db.ts` (`dbSelect`, chỉ đọc, tài khoản MySQL chỉ có quyền SELECT, biến `E2E_DB_*` trong `.env.e2e`) theo đúng quy tắc ở mục **Kiểm tra dữ liệu trong DB** của skill `integration-test-report-5-2`. Ưu tiên kiểm tra qua giao diện trước.

### Tự đối chiếu case với script (BẮT BUỘC trước khi giao cho user chạy)

| # | Câu hỏi | Nếu "không" |
|---|---|---|
| 1 | Mỗi ý trong `expected` có `expect(...)` tương ứng? | Thêm assert hoặc bỏ ý đó |
| 2 | Mỗi `expect` chính đã được mô tả trong `expected`? | Bổ sung `expected` |
| 3 | Mỗi bước trong `procedure` có thao tác tương ứng, đúng dữ liệu nhập? | Sửa cho khớp |
| 4 | Role trong `procedure` trùng `storageState` của test? | Sửa cho khớp |
| 5 | Thông báo trong `expected` chép đúng từng chữ theo nghiệp vụ đã chốt ở Bước 1? | Chép lại |
| 6 | `expected` có lấy từ code ở điểm user chưa chốt không? | Hỏi user |
| 7 | Còn sót selector, URL API, tên hàm trong `procedure`/`expected`? | Viết lại bằng lời người dùng |

## Bước 5 — Reporter và file xuất

Reporter (`reporters/system-test-reporter.ts`), đọc tham số từ biến môi trường:
- `STC_ROUND` (1–3, mặc định 1), `STC_TESTER` (mặc định để trống), `STC_OUT_DIR` (mặc định đường dẫn tới `tlu_gpms_system/doc/test_report/System_Test_Report`).

### Thư mục và tên file (BẮT BUỘC)

Mỗi workflow một thư mục riêng trong `System_Test_Report`:
```
doc/test_report/System_Test_Report/
├── CauHinhRubric/
│   ├── CauHinhRubric_round1.tsv
│   ├── CauHinhRubric_round1.xlsx
│   └── CauHinhRubric_round2.xlsx
└── ChuanBiHocKy/
    └── ChuanBiHocKy_round1.xlsx
```
- `<workflow>` là giá trị trường `workflow` trong `defineCase`: tên workflow viết PascalCase, không dấu, không khoảng trắng, đặt theo tên luồng nghiệp vụ (ví dụ `CauHinhRubric`, `ChuanBiHocKy`, `DangKyGVHD`), KHÔNG dùng tên package BE (`score_config`). Mọi case trong cùng một workflow phải có cùng giá trị `workflow`.
- Tên thư mục = tên workflow; tên file = `<workflow>_round<N>.tsv` và `<workflow>_round<N>.xlsx`. Chạy lại cùng round thì ghi đè file của round đó.
- Thư mục spec Playwright đặt cùng tên: `tests/<workflow>/`.
- Thư mục workflow do reporter tự tạo nếu chưa có. File bên trong đã `.gitignore`, không commit.

Reporter ghi `<STC_OUT_DIR>/<workflow>/<workflow>_round<N>.tsv` rồi gọi:
```
java tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/testreport/ReportXlsx.java <file>.tsv <file>.xlsx
```
(`ReportXlsx` đọc TSV UTF-8, ô cách nhau bằng TAB, trong ô viết `\n` để xuống dòng; dòng đầu `#sheet: <Tên>` để đặt tên sheet.)

Nội dung file, 16 cột A–P theo sheet Workflow của template (dán từ ô **A11**):

`Test Case ID | Test Case Description | Test Case Procedure | Expected Results | Pre-conditions | Round 1 | Test date | Tester | Round 2 | Test date | Tester | Round 3 | Test date | Tester | Defect IDs | Note`

- Dòng Scenario: chỉ có cột A (`Scenario: <tên>`), đặt trước các case của scenario đó, giữ thứ tự xuất hiện trong spec.
- Kết quả: `passed` → `Passed`; `failed`/`timedOut` → `Failed`; `skipped`/`interrupted` → `Pending`. Round chưa chạy để `Pending`.
- Note: case Failed ghi lỗi ngắn (dòng đầu message của `expect`) và đường dẫn screenshot/trace. Không ghi email, token.
- Case thiếu annotation hoặc trùng `STC###` → ghi `[CẢNH BÁO]` vào Note, không bỏ qua.

**Không xuất** sheet Cover, Test Cases (danh sách workflow), Test Statistics hay ô B2/B3 của sheet Workflow. Các phần này user điền thủ công.

## Bước 6 — Chạy test (user chạy)

Cần backend, frontend và MySQL local đang chạy, file `.env.e2e` đã điền `E2E_API_URL` và `E2E_EMAIL_<ROLE>`:
```powershell
$env:STC_ROUND = "1"; $env:STC_TESTER = "<Tên>"; npx playwright test tests/<workflow>
```
Chạy một case: `npx playwright test -g "STC001"`. Xem bằng chứng lỗi: `npx playwright show-report`.

## Bước 7 — Báo lại cho user

1. Kết quả thật: số Passed/Failed/Pending từng workflow, case Failed kèm lý do ngắn. Nói rõ case nào Failed do **điểm lệch user đã chốt theo tài liệu** (defect thật) và case nào Failed do script/môi trường (cần sửa script). Không ghi "đã pass" nếu chưa chạy.
2. Đường dẫn file đã xuất (`doc/test_report/System_Test_Report/<workflow>/<workflow>_round<N>.xlsx`).
3. Xác nhận đã làm bảng đối chiếu ở Bước 4.
4. Dữ liệu test đã tạo và cách dọn.
5. Cách dán vào bản copy của `doc/test_template/G14_Report-5.3_System Test_FRs.xlsx`, luôn *Paste Special → Values* (Ctrl+Alt+V):
   - Sheet Workflow: xóa dòng mẫu cũ, chọn ô **A11** rồi dán từ dòng 2 của file `<workflow>_round<N>.xlsx`.
   - Round 2, 3: chỉ dán 3 cột của vòng đó (Round 2: I–K, Round 3: L–N).
   - Cover, Test Cases, Test Statistics, ô B2/B3: user điền thủ công.
6. Lưu ý template gốc:
   - Ô Number of TCs (`B4 = COUNTA(A12:A...)`) đếm cả dòng Scenario nên ra lớn hơn thực tế.
   - Dòng thống kê Round 2, Round 3 (dòng 7, 8) đang đếm cột F (Round 1) thay vì cột I, L.
   - Test Statistics `SUM(D9:D13)` chỉ cộng tới dòng 13; thêm workflow từ dòng 14 trở đi thì phải sửa công thức.

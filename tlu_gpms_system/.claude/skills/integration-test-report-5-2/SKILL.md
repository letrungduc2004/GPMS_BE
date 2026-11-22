---
name: integration-test-report-5-2
description: >-
  Sử dụng skill này khi viết integration test FE + BE của GPMS: thao tác trên giao diện thật (Playwright),
  kiểm tra frontend gọi đúng API, backend trả đúng kết quả và giao diện hiển thị đúng, hoặc khi lấy kết quả
  cho báo cáo 5.2 Integration Test (sheet Feature + sheet SecurityTest).
  Ví dụ: "viết integration test cho màn quản lý sinh viên", "test chức năng import sinh viên trên giao diện",
  "viết security test 5.2 cho /student", "chạy integration test round 2", "xuất báo cáo 5.2".
  Quy trình: đọc code BE + FE → user duyệt bảng case → MCP khám phá giao diện → sinh script Playwright →
  user chạy → reporter xuất file mapping .xlsx đúng cột báo cáo.
---

# Integration test FE + BE GPMS bằng Playwright → file mapping báo cáo 5.2

Báo cáo 5.2 **bắt buộc thao tác qua giao diện**: mỗi case bấm/nhập trên frontend thật, frontend gọi backend thật, backend ghi MySQL thật. Quy trình giống 5.3: AI viết test, **user chạy**, reporter lấy kết quả **thật** và ghi file mapping `.xlsx`, user tự dán vào báo cáo. **Không bao giờ sửa trực tiếp file báo cáo Excel của user hay file template** (`doc/test_template/G14_Report-5.2_Integration Test.xlsx`).

## Phân biệt 5.2 với 5.3 và 5.4

| | 5.2 Integration (skill này) | 5.3 System test FRs | 5.4 System test NFRs |
|---|---|---|---|
| Đơn vị test | **1 chức năng trên 1 màn hình** (nút Import, form Thêm, nút Xóa...) | **Cả một luồng nghiệp vụ** qua nhiều màn hình, nhiều role | Chất lượng: bảo mật toàn hệ thống, hiệu năng |
| Kiểm tra | Chỗ nối FE ↔ BE: thao tác → request đúng API → response đúng (status, `code`) → giao diện hiển thị đúng → dữ liệu được ghi đúng | Người dùng đi hết quy trình, đạt mục tiêu nghiệp vụ | Ngưỡng đo được, tấn công/lộ dữ liệu |
| Mã case | `ITC###` (Feature), `TC-SEC-###` (SecurityTest) | `STC###` | `TC-SEC-###`, `TC-PERF-###` |

Case nào là một luồng nhiều bước nhiều role → chuyển sang 5.3. Case bảo mật cần cả hệ thống (XSS, cookie, truy cập file trực tiếp, IDOR qua nhiều màn hình) → 5.4.

Phân vai công cụ (giống 5.3):

| Công cụ | Dùng để | KHÔNG dùng để |
|---|---|---|
| MCP Playwright / trình duyệt tích hợp (`mcp__Claude_Browser__*`) | Mở giao diện thật, lấy selector, xem request thật FE gửi (URL, body, header) | Tự chấm Passed/Failed |
| Playwright Test (`@playwright/test`) | Chạy script có assertion, lặp lại cho Round 1–3, chụp ảnh/trace làm bằng chứng | Khám phá giao diện |

## Nguyên tắc bắt buộc

1. **Kết quả lấy từ lần chạy Playwright Test thật của user.** Không lấy kết quả từ việc AI thao tác qua MCP. Test fail là kết quả hợp lệ (defect): KHÔNG sửa assertion, KHÔNG `test.skip`/`test.fixme`, KHÔNG sửa code BE/FE cho test xanh khi user chưa đồng ý.
2. **Mỗi case kiểm tra đủ chỗ nối FE ↔ BE**, không chỉ nhìn giao diện:
   - **Request:** thao tác trên giao diện gọi đúng API (method + URL) với dữ liệu đúng như đã nhập.
   - **Response:** HTTP status và `code` đúng như BE quy định.
   - **Hiển thị:** giao diện hiện đúng thông báo/dữ liệu BE trả về (chép đúng từng chữ).
   - **Dữ liệu:** thao tác ghi thì kiểm tra lại dữ liệu đã đổi, theo thứ tự ưu tiên: mở lại màn hình → gọi API GET bằng fixture `request` → đọc thẳng DB bằng `mysql2` (chỉ khi API không trả ra được dữ liệu cần kiểm tra, xem mục **Kiểm tra dữ liệu trong DB**).
3. **Tách 2 loại case:**
   - Case chức năng (thành công, nhập sai, vi phạm nghiệp vụ, không tìm thấy...) → `defineItc`, mã `ITC###`, vào sheet Feature.
   - **Mọi case 401/403** (chưa đăng nhập, sai role, token đã đăng xuất/bị sửa, thao tác dữ liệu ngoài phạm vi) → `defineItcSec`, mã `TC-SEC-###`, vào sheet SecurityTest. Không đưa các case này vào sheet Feature.
4. **Bám vào code thật cả hai phía.** URL, method, role, message lấy từ Controller, ServiceImpl (`@PreAuthorize`), DTO, `ErrorCode.java` ở BE và từ component/hàm gọi API ở FE. Nghiệp vụ chưa rõ, hoặc FE và BE không khớp nhau (FE gọi sai URL, hiển thị khác message BE trả) → liệt kê và **hỏi user**, không tự chọn bên đúng.
5. **Case là đặc tả, khớp 1-1 với script.** Mỗi ý trong `expected`/`then` có `expect(...)` tương ứng; mỗi bước trong `procedure` có thao tác tương ứng; dữ liệu ghi trong `procedure` đúng dữ liệu script nhập.
6. **Viết bằng lời người dùng, kèm API ở phần kết quả.** `procedure` là thao tác trên giao diện ("Bấm nút \"Import\"", "Chọn file students.xlsx"), không ghi selector, tên hàm. `expected` ghi API được gọi (method + URL), HTTP status, `code`, message hiển thị và dữ liệu quan sát được. Không ghi `jsonPath`, tên repository, `ErrorCode.X`, kiểu Java.
7. **An toàn:**
   - Chỉ chạy trên môi trường local. DB `tlu_gpms_system` local dùng chung với dev nên chỉ thao tác trên dữ liệu do test tạo và dọn sau mỗi test; không sửa/xóa dữ liệu có sẵn.
   - Không nhập mật khẩu, không đăng nhập qua trang Google/OAuth thật. Đăng nhập theo mục **Đăng nhập trong test**.
   - Không hard-code email tài khoản, token trong script; đọc từ biến môi trường. Không ghi email, token ra log hay báo cáo.
   - Không đọc `application.properties`, `oauth2GpmsConfig.json`, file `.env` của frontend.
   - Qua MCP: chỉ thao tác trên dữ liệu do test tạo; không bấm xóa/gửi/công bố trên dữ liệu có sẵn; gặp trang đăng nhập Google thì dừng và báo user.

## Thông tin môi trường

Dùng chung với skill 5.3 và 5.4 (xem mục **Thông tin môi trường** của skill `system-test-report-5-3`, cập nhật ở đó cho cả 3 skill).

| Mục | Giá trị |
|---|---|
| Frontend | `FE/Frontend/Lecturer` (TBM, Admin, giảng viên) và `FE/Frontend/Student` (sinh viên), React + Vite |
| Thư mục project Playwright (chung cho 5.2, 5.3, 5.4) | `FE/Frontend/e2e/` |
| Thư mục spec của 5.2 | `FE/Frontend/e2e/tests/integration/<feature>/` |
| URL frontend | `http://localhost:5173` (Lecturer: giảng viên, TBM, Admin), `http://localhost:5174` (Student) |
| URL backend, email tài khoản test | User điền vào `FE/Frontend/e2e/.env.e2e` (`E2E_API_URL`, `E2E_EMAIL_<ROLE>`), AI không đọc file này |
| DB | `tlu_gpms_system` local, dùng chung với dev: chỉ thao tác dữ liệu do test tạo, dọn bằng API sau mỗi test |
| Kết nối DB để đọc đối chiếu | User điền `E2E_DB_HOST`, `E2E_DB_PORT`, `E2E_DB_NAME`, `E2E_DB_USER`, `E2E_DB_PASSWORD` vào `.env.e2e`, dùng tài khoản MySQL chỉ có quyền SELECT. AI không đọc `application.properties` để lấy mật khẩu |

(Các đường dẫn `FE/...` tính từ thư mục chứa cả `BE/` và `FE/`, tức `D:\Main`.)

## Đăng nhập trong test

Giống skill 5.3: `support/global-setup.ts` gọi `POST /login-postman` cho từng role, email đọc từ `E2E_EMAIL_<ROLE>`, gắn cookie `access_token` và lưu `.auth/<role>.json`. Mỗi test dùng `test.use({ storageState: '.auth/<role>.json' })`. Case chưa đăng nhập dùng `test.use({ storageState: { cookies: [], origins: [] } })`.

## Bước 1 — Đọc code và thiết kế case (user duyệt trước khi viết script)

1. Đọc BE: Controller, DTO request/response, ServiceImpl (`@PreAuthorize`, phạm vi ngành, kiểm tra trạng thái), `ErrorCode.java`.
2. Đọc FE: màn hình tương ứng trong `src/features/...` (component, dialog, hàm gọi API) để biết thao tác nào gọi API nào, FE hiển thị gì khi thành công/lỗi.
3. Lập bảng **mapping chức năng**: thao tác trên giao diện → API (method + URL) → kết quả hiển thị. Thấy FE và BE lệch nhau → ghi vào bảng điểm lệch và hỏi user.
4. Thiết kế case cho từng **Function** (một chức năng trên màn hình):
   - Luồng thành công: thao tác → API trả 200, `code = 1000` → thông báo thành công → dữ liệu mới xuất hiện trên bảng/chi tiết.
   - Nhập sai trên form/file: FE chặn trước khi gửi (nếu FE có validate) hoặc BE trả lỗi → FE hiện đúng message.
   - Vi phạm nghiệp vụ: trùng, sai trạng thái, không tìm thấy → FE hiện đúng message BE trả.
   - Import Excel: file sai đuôi, sai cột, dòng lỗi lẫn dòng hợp lệ → bảng kết quả từng dòng trên FE.
   - Danh sách: tìm kiếm, lọc, phân trang, sắp xếp → request gửi đúng tham số, bảng hiện đúng dòng.
5. SecurityTest (qua giao diện):
   - Chưa đăng nhập mở thẳng URL màn hình → bị chuyển về trang đăng nhập hoặc chặn; API gọi ra trả 401, `code = 2000`.
   - Sai role: không thấy menu/nút; mở thẳng URL màn hình → bị chặn; API gọi ra trả 403, `code = 2001`, không hiện dữ liệu.
   - Token đã đăng xuất / bị sửa → API trả 401, giao diện không hiện dữ liệu.
   - Thao tác dữ liệu ngoài phạm vi (TBM sửa sinh viên ngành khác) → API trả 403 với message của BE, FE hiện đúng message, dữ liệu không đổi.
   - Mỗi role bị chặn nên là 1 case riêng nếu API giới hạn ít role; nhiều role bị chặn thì chọn đại diện và nói rõ trong `scenario`.
6. **Mã case:** tiếp nối số lớn nhất đã dùng, không trùng giữa các file:
   - `ITC###`: Grep `ITC[0-9]{3}` trong `FE/Frontend/e2e/tests/` và trong `src/test/java` của BE (bộ MockMvc cũ còn giữ mã).
   - `TC-SEC-###`: dùng **chung một dãy số với 5.4**, Grep `TC-SEC-[0-9]{3}` trong cả `FE/Frontend/e2e/tests/` lẫn `src/test/java`.
7. Gửi user bảng case (ID | Function | Tình huống | Expected) kèm bảng mapping và các điểm lệch FE/BE trước khi viết script.

## Bước 2 — Khám phá giao diện bằng MCP

1. Mở URL frontend local, đăng nhập bằng cookie từ `/login-postman` hoặc nhờ user tự đăng nhập.
2. Đi theo từng bước trong `procedure`, dùng `read_page`/`find` (ưu tiên hơn screenshot) để lấy role, label, text phần tử. Xem request thật FE gửi (`read_network_requests`) để xác nhận URL, tham số, body.
3. Selector theo thứ tự ưu tiên: `getByRole(..., { name })` → `getByLabel` → `getByPlaceholder` → `getByText` → `getByTestId`. Không dùng CSS/XPath theo class sinh tự động.
4. Bước nào không làm được trên giao diện (thiếu nút, trang lỗi, FE chưa làm chức năng) → báo user, không tự đổi `procedure`, không gọi thẳng API thay cho thao tác.

## Bước 3 — Viết script Playwright Test

Hạ tầng dùng chung trong `FE/Frontend/e2e/` (tạo lần đầu, các lần sau KHÔNG sửa trừ khi user yêu cầu):

| File | Vai trò |
|---|---|
| `support/global-setup.ts` | Dùng chung với 5.3: đăng nhập từng role qua `/login-postman`, lưu `.auth/<role>.json` |
| `support/integration-test-case.ts` | `defineItc({ id, feature, module, sheet, fn, description, procedure, expected, precondition })` và `defineItcSec({ id, feature, module, sheet, scenario, roleSession, technique, given, when, then })`, trả về `title` + `annotation` (type `ITC` / `ITC-SEC`, khác type `TC-SEC` của 5.4 để hai reporter không lấy nhầm case của nhau) |
| `support/api.ts` | Hàm gọi API bằng fixture `request` để tạo/dọn dữ liệu test và kiểm tra dữ liệu sau thao tác |
| `support/db.ts` | Kết nối MySQL bằng `mysql2/promise` (đọc `E2E_DB_*` từ `.env.e2e`), chỉ xuất hàm đọc `dbSelect(sql, params)` có chặn câu lệnh không phải `SELECT`; đóng pool trong `globalTeardown` |
| `reporters/integration-test-reporter.ts` | Lấy các test có annotation `ITC` / `ITC-SEC` → ghi TSV → gọi `ReportXlsx` (Bước 4) |
| `playwright.config.ts` | Dùng chung: `globalSetup`, reporter của 5.2 + 5.3 + 5.4, `screenshot: 'only-on-failure'`, `trace: 'retain-on-failure'`, `retries: 0` |

`technique` chỉ nhận đúng danh sách của template: `EP`, `BVA`, `DECISION_TABLE`, `STATE_TRANSITION`, `USE_CASE`, `ERROR_GUESSING`, `BRANCH_CONDITION`, `INPUT_DOMAIN` (reporter đổi sang nhãn đầy đủ, ví dụ `EP` → "Equivalence Partitioning (EP)").

### Khung case chức năng
```ts
import { test, expect } from '@playwright/test';
import { defineItc } from '../../../support/integration-test-case';

const ITC001 = defineItc({
  id: 'ITC001',
  feature: 'account',                 // package BE, dùng làm thư mục báo cáo
  module: 'QuanLySinhVien',           // tên file báo cáo
  sheet: 'QuanLySinhVien',            // tên sheet Feature
  fn: 'Import sinh viên',             // dòng nhóm Function
  description: 'Kiểm tra import file Excel có 2 dòng sinh viên hợp lệ',
  procedure: '1. Đăng nhập vai trò Trưởng bộ môn.\n'
           + '2. Vào menu "Sinh viên", bấm "Import".\n'
           + '3. Chọn file students.xlsx có 2 dòng hợp lệ (mã SV 9990000001, 9990000002), bấm "Tải lên".',
  expected: 'Gọi POST /student/import, HTTP 200, code = 1000.\n'
          + 'Hiện thông báo "Xử lý file import hoàn tất"; bảng kết quả có 2 dòng "Thêm sinh viên thành công".\n'
          + 'Danh sách sinh viên có 2 sinh viên mới.',
  precondition: 'Trưởng bộ môn phụ trách ngành của 2 sinh viên; có học kỳ đang diễn ra; 2 sinh viên chưa có trong hệ thống',
});

test.describe(ITC001.fn, () => {
  test.use({ storageState: '.auth/head_of_major.json' });

  test(ITC001.title, { annotation: ITC001.annotation }, async ({ page, request }) => {
    await page.goto('/');
    await page.getByRole('link', { name: 'Sinh viên' }).click();
    await page.getByRole('button', { name: 'Import' }).click();
    await page.getByLabel('Chọn file').setInputFiles('fixtures/students_2_valid.xlsx');

    const responsePromise = page.waitForResponse(r =>
      r.url().endsWith('/student/import') && r.request().method() === 'POST');
    await page.getByRole('button', { name: 'Tải lên' }).click();
    const response = await responsePromise;

    expect(response.status()).toBe(200);
    expect((await response.json()).code).toBe(1000);
    await expect(page.getByText('Xử lý file import hoàn tất')).toBeVisible();
    await expect(page.getByRole('row', { name: /Thêm sinh viên thành công/ })).toHaveCount(2);
    // kiểm tra dữ liệu: ưu tiên giao diện / API (support/api.ts); API không trả ra được thì đọc DB (support/db.ts)
  });
});
```

### Khung case bảo mật
```ts
const SEC = defineItcSec({
  id: 'TC-SEC-001',
  feature: 'account', module: 'QuanLySinhVien', sheet: 'QuanLySinhVien',
  scenario: 'Sinh viên mở thẳng màn hình quản lý sinh viên',
  roleSession: 'Sinh viên (STUDENT), đã đăng nhập',
  technique: 'EP',
  given: 'Đăng nhập bằng tài khoản Sinh viên',
  when: 'Mở thẳng đường dẫn màn hình "Quản lý sinh viên" của Trưởng bộ môn',
  then: 'Không hiện danh sách sinh viên; GET /student trả HTTP 403, code = 2001',
});
```

Quy tắc script:
- Spec đặt ở `tests/integration/<feature>/<module>.spec.ts`. Mỗi `test(...)` đúng 1 case ITC hoặc TC-SEC.
- Bắt response bằng `page.waitForResponse(...)` tạo **trước** thao tác gây ra request. Kiểm tra `status()`, `code` trong body và dữ liệu request (`response.request().postDataJSON()` hoặc tham số URL) khi `expected` có ghi.
- Dùng `expect` tự chờ (web-first assertion). KHÔNG dùng `page.waitForTimeout`.
- **Không có rollback như `@Transactional`.** Dữ liệu test có mã/tên riêng dễ nhận ra (mã SV `999xxxxxxx`, email `itc.<...>@gmail.com`), tạo bằng API trong `beforeEach`/ngay trong test và dọn bằng API trong `afterEach`. Không dọn được bằng API → báo user và KHÔNG chạy case đó (DB `tlu_gpms_system` dùng chung với dev, không reset được).
- Không gọi thẳng API để thay cho bước thao tác chính của case; API chỉ dùng để chuẩn bị, dọn và kiểm tra dữ liệu.
- File Excel mẫu cho case import đặt ở `fixtures/`, sinh bằng script hoặc tạo tay, không chứa dữ liệu thật.

### Kiểm tra dữ liệu trong DB (đọc thẳng bằng `mysql2`)

Dùng khi kết quả cần kiểm tra **không hiện trên giao diện và API không trả ra**, ví dụ:
- Import / thêm sinh viên phải tạo kèm đồ án (`thesis_topic`) trong học kỳ hiện tại.
- Xóa sinh viên: hồ sơ và tài khoản bị xóa hẳn, hay chỉ tài khoản bị khóa (`account.status = false`).
- Đăng xuất: token đã nằm trong danh sách token bị vô hiệu hóa.

Quy tắc bắt buộc:
1. **Chỉ đọc.** Chỉ chạy `SELECT`. Tạo và dọn dữ liệu vẫn qua API. KHÔNG `INSERT` / `UPDATE` / `DELETE` / DDL thẳng vào DB (DB `tlu_gpms_system` dùng chung với dev). `dbSelect` từ chối mọi câu không bắt đầu bằng `SELECT`.
2. **Tài khoản MySQL chỉ có quyền SELECT**, do user tạo và điền vào `.env.e2e` (gợi ý ở Bước 5). Không dùng tài khoản root hay tài khoản BE đang dùng.
3. **Luôn dùng tham số `?`**, không nối chuỗi vào câu SQL. Luôn lọc theo dữ liệu do test tạo (mã SV `999xxxxxxx`, email `itc.<...>@gmail.com`, `public_id` vừa tạo). Không `SELECT *` cả bảng.
4. **Tên bảng / cột lấy từ `@Table` / `@Column` của Entity** (ví dụ `student.student_code`, `thesis_topic.semester_id`, `account.status`). Mở file Entity để chép, không đoán. Cột `public_id` (UUID) có thể được Hibernate lưu dạng `BINARY(16)` nên không so sánh trực tiếp với chuỗi UUID; lọc theo cột khác (mã SV, email) hoặc theo `id` lấy được trước đó.
5. **Annotation viết bằng lời nghiệp vụ**: `expected` ghi "Sinh viên 9990000001 có đồ án trong học kỳ hiện tại", không chép câu SQL hay tên bảng.
6. Không in kết quả truy vấn có dữ liệu cá nhân ra log/Note; chỉ assert.

Khung `support/db.ts`:
```ts
import mysql from 'mysql2/promise';

// Chỉ dùng để đọc đối chiếu sau thao tác trên giao diện. Tạo / dọn dữ liệu đi qua API.
const pool = mysql.createPool({
  host: process.env.E2E_DB_HOST,
  port: Number(process.env.E2E_DB_PORT ?? 3306),
  database: process.env.E2E_DB_NAME,
  user: process.env.E2E_DB_USER,
  password: process.env.E2E_DB_PASSWORD,
  connectionLimit: 2,
});

export async function dbSelect<T = any>(sql: string, params: unknown[] = []): Promise<T[]> {
  if (!/^\s*select\b/i.test(sql)) {
    throw new Error('support/db.ts chỉ cho phép câu SELECT');
  }
  const [rows] = await pool.query(sql, params);
  return rows as T[];
}

export async function closeDb() {
  await pool.end();
}
```

Dùng trong test:
```ts
import { dbSelect } from '../../../support/db';

// expected: "Sinh viên 9990000001 có đồ án trong học kỳ hiện tại"
const rows = await dbSelect<{ total: number }>(
  `SELECT COUNT(*) AS total
     FROM thesis_topic t JOIN student s ON s.id = t.student_id
    WHERE s.student_code = ? AND t.semester_id = ?`,
  ['9990000001', currentSemesterId]);
expect(rows[0].total).toBe(1);
```
`mysql2` là devDependency của `FE/Frontend/e2e/` (cài cùng `@playwright/test`). Chưa có `E2E_DB_*` thì case cần đọc DB báo lỗi rõ ràng "chưa cấu hình kết nối DB", không tự bỏ qua.

### Tự đối chiếu case với script (BẮT BUỘC trước khi giao cho user chạy)

| # | Câu hỏi | Nếu "không" |
|---|---|---|
| 1 | Mỗi ý trong `expected`/`then` có `expect(...)` tương ứng (cả phần API lẫn phần hiển thị)? | Thêm assert hoặc bỏ ý đó |
| 2 | Mỗi `expect` chính đã được mô tả trong `expected`/`then`? | Bổ sung annotation |
| 3 | Mỗi bước trong `procedure`/`when` có thao tác trên giao diện tương ứng, đúng dữ liệu nhập? | Sửa cho khớp |
| 4 | Case có kiểm tra đủ request → response → hiển thị (→ dữ liệu nếu là thao tác ghi)? | Bổ sung phần còn thiếu |
| 5 | Role trong `procedure`/`roleSession` trùng `storageState` của test? | Sửa cho khớp |
| 6 | Message chép đúng từng chữ trong `ErrorCode`/Controller và đúng chữ FE hiển thị? Hai bên lệch nhau đã hỏi user chưa? | Chép lại / hỏi user |
| 7 | Case 401/403 đã dùng `defineItcSec` (không phải `defineItc`)? | Chuyển sang SecurityTest |
| 8 | Còn sót selector, tên hàm, `jsonPath`, `ErrorCode.X`, kiểu Java, `<uuid>` trong annotation? | Viết lại bằng lời người dùng |
| 9 | Dữ liệu test do test tự tạo và có bước dọn? | Bổ sung, hoặc báo user |
| 10 | Câu đọc DB (nếu có) chỉ là `SELECT`, có tham số `?`, lọc đúng dữ liệu do test tạo, và chỉ dùng khi API không trả ra được? Ý tương ứng trong `expected` viết bằng lời nghiệp vụ, không chép SQL? | Sửa câu đọc / chuyển sang kiểm tra qua API |

## Bước 4 — Reporter và file xuất

Reporter (`reporters/integration-test-reporter.ts`), đọc tham số từ biến môi trường:
- `ITC_ROUND` (1–3, mặc định 1), `ITC_TESTER` (mặc định để trống), `ITC_OUT_DIR` (mặc định `BE/tlu_gpms_system/doc/test_report/Integration_Test_Report`).

Reporter ghi `<ITC_OUT_DIR>/<feature>/<module>_round<N>.tsv` và `<module>_SecurityTest_round<N>.tsv` rồi gọi:
```
java BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/testreport/ReportXlsx.java <file>.tsv <file>.xlsx
```
(`ReportXlsx` đọc TSV UTF-8, ô cách nhau bằng TAB, trong ô viết `\n` để xuống dòng; dòng đầu `#sheet: <Tên>` để đặt tên sheet.) Thư mục do reporter tự tạo; file bên trong đã `.gitignore`, không commit.

| File | Nội dung |
|---|---|
| `<module>_round<N>.xlsx` | Sheet `<sheet>`, 16 cột A–P: `Test Case ID | Test Case Description | Test Case Procedure | Expected Results | Pre-conditions | Round 1 | Test date | Tester | Round 2 | Test date | Tester | Round 3 | Test date | Tester | Defect IDs | Note` |
| `<module>_SecurityTest_round<N>.xlsx` | Sheet `SecurityTest`, 10 cột A–J: `Test Case ID | Scenario Name | Role / Session | Coverage Technique | Given | When | Then (Expected: HTTP Status / Visibility) | Status | Defect ID | Notes` |

- Sheet Feature: dòng nhóm Function chỉ có cột A (giá trị `fn`), đặt trước các case của Function đó, giữ thứ tự trong spec. Kết quả round hiện tại ghi vào 3 cột của round (Round 1: F–H, Round 2: I–K, Round 3: L–N); round 1 thì cột Round 2, Round 3 để `Pending`. `passed` → `Passed`; `failed`/`timedOut` → `Failed`; `skipped`/`interrupted` → `Pending`.
- Sheet SecurityTest: Status là kết quả round hiện tại (`Pass`/`Fail`/`Blocked`/`Skip`); Notes ghi "Round N - ngày - tester" và lỗi nếu có.
- Note/Notes của case Failed: dòng đầu message của `expect` và đường dẫn screenshot/trace. Không ghi email, token.
- Thiếu annotation, sai tiền tố (`ITC` / `TC-SEC-`), trùng mã → ghi `[CẢNH BÁO]` vào Note, không bỏ qua.
- In ra console: `[ITC-REPORT] <sheet> | round N | x Passed, y Failed, z Pending | <đường dẫn>` và `[ITC-REPORT] SecurityTest (<sheet>) | round N | x Pass, y Fail, z Blocked/Skip | <đường dẫn>`.

**Không xuất** sheet Cover / Test case list hay ô B2 (Feature), B3 (Test requirement). User điền thủ công.

## Bước 5 — Chạy test (user chạy)

Cần backend, frontend (app tương ứng) và MySQL local đang chạy, file `.env.e2e` đã điền `E2E_API_URL`, `E2E_EMAIL_<ROLE>` và `E2E_DB_*` (nếu có case đọc DB). Trong `FE/Frontend/e2e/`:
```powershell
$env:ITC_ROUND = "1"; $env:ITC_TESTER = "<Tên>"; npx playwright test tests/integration/<feature>
```
Tạo tài khoản MySQL chỉ đọc cho test (user tự chạy bằng tài khoản quản trị MySQL, tự đặt mật khẩu, điền vào `.env.e2e`):
```sql
CREATE USER 'gpms_e2e_reader'@'localhost' IDENTIFIED BY '<mật khẩu tự đặt>';
GRANT SELECT ON tlu_gpms_system.* TO 'gpms_e2e_reader'@'localhost';
```

Chạy một case: `npx playwright test -g "ITC001"`. Xem bằng chứng lỗi: `npx playwright show-report`.

## Bước 6 — Báo lại cho user

1. Kết quả thật: số Passed/Failed của từng sheet, case Failed kèm lý do ngắn; nói rõ Failed do defect (FE, BE hay chỗ nối hai bên) hay do script/môi trường. Không ghi "đã pass" nếu chưa chạy.
2. Đường dẫn các file đã xuất.
3. Xác nhận đã làm bảng tự đối chiếu ở Bước 3.
4. Dữ liệu test đã tạo và cách dọn; dữ liệu/role cần có trước khi chạy.
5. Cách dán vào bản copy của `doc/test_template/G14_Report-5.2_Integration Test.xlsx`, luôn *Paste Special → Values* (Ctrl+Alt+V):
   - Sheet Feature: xóa dòng mẫu cũ, chọn ô **A11** rồi dán từ dòng 2 của file `<module>_round<N>.xlsx`. Ô B2, B3 user tự điền.
   - Round 2, 3: chỉ dán 3 cột của vòng đó (Round 2: I–K, Round 3: L–N).
   - SecurityTest: dán vào ô **A2**. Nhiều module thì dán nối tiếp nhau; mỗi round mới dán đè cột Status và Notes.
   - Sheet Cover / Test case list: user điền thủ công.
6. Lưu ý template gốc: ô Number of TCs (A4) đếm cả dòng nhóm nên ra số lớn hơn thực tế; các dòng thống kê Round 2, Round 3 ở đầu sheet đang đếm nhầm cột Round 1 (cột F).

## Hạ tầng Java cũ (không dùng cho báo cáo 5.2)

`IntegrationTestFeature`, `IntegrationTestCase`, `SecurityTestCase`, `ItcReportExtension` trong `src/test/java/.../testreport/` là hạ tầng của bộ integration test MockMvc trước đây. Chỉ còn phục vụ các test MockMvc cũ đang có trong `src/test/java`; KHÔNG viết test MockMvc mới cho báo cáo 5.2 và không dán kết quả của chúng vào báo cáo. `ReportXlsx` vẫn dùng chung cho mọi reporter.

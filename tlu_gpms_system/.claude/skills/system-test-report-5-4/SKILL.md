---
name: system-test-report-5-4
description: >-
  Sử dụng skill này khi viết system test phi chức năng (NFRs) cho GPMS: Security (phân quyền, truy cập API,
  token, cookie, XSS, truy cập file trực tiếp) bằng Playwright, Performance (tốc độ tải trang bằng Chrome DevTools MCP
  và Playwright, upload file và N user đồng thời bằng k6), hoặc khi lấy kết quả cho báo cáo 5.4 System Test NFRs.
  Ví dụ: "viết security test hệ thống", "test IDOR trên giao diện", "đo tốc độ tải trang dashboard",
  "load test 200 user", "test upload 5MB đồng thời", "chạy NFR test round 2", "xuất báo cáo 5.4".
  Quy trình: chốt danh sách case và ngưỡng (Target) với user → MCP khám phá/phân tích → sinh script
  Playwright/k6 → user chạy → reporter xuất file mapping .xlsx vào NFR_Test_Report.
---

# System test phi chức năng (NFRs) GPMS → file mapping báo cáo 5.4

Quy trình giống 5.1–5.3: AI viết test, **user chạy**, script ghi kết quả **thật** ra file mapping `.xlsx`, user tự dán vào báo cáo. **Không bao giờ sửa trực tiếp file báo cáo Excel của user hay file template** (`doc/test_template/G14_Report-5.4_System Test_NFRs.xlsx`).

Template có 2 sheet, tiêu đề ở dòng 1, dữ liệu dán từ ô **A2**, không có sheet Cover/Thống kê:

| Sheet | Cột | Mã case |
|---|---|---|
| Security | A–J: `Test Case ID | Scenario Name | Role / Session | Given | When | Then (Expected) | Priority | Status | Defect ID | Notes` | `TC-SEC-###` |
| Performance | A–H: `Test Case ID | Scenario | Tool | Target | Actual | Status | Defect IDs | Notes` | `TC-PERF-###` |

Dòng mẫu trong template (customer, order, BF-01) là của dự án khác, không dùng lại.

## Phân vai công cụ

| Loại test | Công cụ khám phá / phân tích (AI dùng) | Công cụ chạy lấy kết quả báo cáo (user chạy) |
|---|---|---|
| Security: phân quyền, truy cập API, token, cookie, XSS | MCP Playwright / trình duyệt tích hợp (`mcp__Claude_Browser__*`): xem nút/menu theo role, lấy selector, xem request thật trong tab Network | Playwright Test: fixture `request` gọi thẳng API, `page` cho phần giao diện |
| Performance: tốc độ tải trang | Chrome DevTools MCP: `performance_start_trace` / `performance_analyze_insight` để tìm trang chậm, xác định mốc "trang đã dùng được", phân tích nguyên nhân khi Fail | Playwright Test (`tests/nfr/performance/`) đo lặp lại nhiều lần, ghi file JSON bằng chứng |
| Performance: upload file, N user đồng thời | k6 MCP (nếu đã cấu hình): sinh script, kiểm tra cú pháp, chạy thử **smoke 1 VU, 1 iteration** | `k6 run` do user chạy, `handleSummary` ghi file JSON bằng chứng |

MCP chưa được cấu hình thì báo user, không tự cài. Không có k6 MCP vẫn viết được script k6 theo skill này.

## Nguyên tắc bắt buộc

1. **Số liệu và Pass/Fail lấy từ lần chạy script thật của user, có file bằng chứng.** Không lấy số đo AI thấy qua MCP để điền cột Actual hay Status. Test fail là kết quả hợp lệ (defect): KHÔNG nới Target, KHÔNG sửa assertion/threshold, KHÔNG `test.skip`, KHÔNG sửa code production hay frontend cho test xanh khi user chưa đồng ý.
2. **Target và Expected lấy từ yêu cầu, không lấy từ code hay từ số đo thực tế.** Nguồn: `doc/Project_Context.md` mục 6 "Yêu cầu phi chức năng" (hiện có: 200–300 người dùng đồng thời giai đoạn cao điểm; RBAC; chỉ người có thẩm quyền truy cập dữ liệu tương ứng). Ngưỡng tài liệu chưa có (thời gian tải trang, thời gian upload, p95, tỉ lệ lỗi) → đề xuất và **hỏi user chốt** trước khi viết script.
3. **Không lặp lại báo cáo 5.2.** Sheet SecurityTest của 5.2 đã kiểm tra 401/403 của từng chức năng qua giao diện (chưa đăng nhập, sai role, token đã đăng xuất/bị sửa, dữ liệu ngoài phạm vi). 5.4 chỉ viết case bảo mật ở mức toàn hệ thống (XSS, cookie, truy cập file trực tiếp, IDOR qua nhiều màn hình, Cloudinary). Trước khi viết, Grep `TC-SEC-` trong `FE/Frontend/e2e/tests/integration/` (5.2) và `src/test/java` (bộ MockMvc cũ) để xem đã có gì; case trùng (cùng chức năng, cùng role, cùng kết quả) thì bỏ.
4. **Chỉ chạy trên local.** BE, FE, MySQL đều trên máy dev. Không chạy load test vào server dùng chung, dịch vụ mail hay môi trường thật. Cột Notes của Performance ghi rõ cấu hình máy (CPU, RAM), số lần đo, cách lấy số (trung vị / p95) vì số đo local chỉ mang tính tham khảo.
5. **Upload phải dọn file sau test.** Mọi file test đẩy lên Cloudinary phải bị xóa sau khi chạy (qua API xóa của GPMS trong `teardown()` / `afterAll`). Không có API xóa phù hợp → báo user, **không chạy** case đó. Load test upload mặc định **≤ 20 VU**; muốn tăng phải hỏi user.
6. **An toàn:**
   - Không nhập mật khẩu, không đăng nhập qua trang Google/OAuth thật. Đăng nhập theo mục **Đăng nhập trong test**.
   - Không hard-code email, token trong script; đọc từ biến môi trường. Không ghi email, token ra log, Notes hay file bằng chứng.
   - Không đọc `application.properties`, `oauth2GpmsConfig.json`, file `.env` của frontend.
   - Payload tấn công (XSS, SQL injection, file giả mạo) chỉ dùng chuỗi kiểm thử vô hại (`<img src=x onerror=alert(1)>`, `' OR '1'='1`), chỉ nhắm vào môi trường local của dự án, chỉ trên dữ liệu do test tạo.
   - Không tấn công từ chối dịch vụ: load test luôn có `stages` tăng dần và giới hạn thời gian.

## Thông tin môi trường

Dùng chung bảng "Thông tin môi trường" của skill `system-test-report-5-3` (repo frontend, URL FE/BE local, thư mục Playwright, DB `tlu_gpms_system` local dùng chung với dev, file `.env.e2e`). Mục nào còn "Chưa xác định" thì hỏi user, không đoán. Thêm:

| Mục | Giá trị |
|---|---|
| Đã cài k6 / k6 MCP | *Chưa xác định — hỏi user* |
| Đã cấu hình Chrome DevTools MCP | *Chưa xác định — hỏi user* |
| API xóa file dùng để dọn sau upload | *Chưa xác định — tìm trong code ở Bước 1, báo user* |

## Đăng nhập trong test

Giống 5.3: endpoint public `POST /login-postman` (body là email, trả token trong `data`), email đọc từ `E2E_EMAIL_<ROLE>`.
- **Playwright:** dùng lại `support/global-setup.ts` và `.auth/<role>.json` của 5.3. Case gọi API trực tiếp thì lấy cookie `access_token` từ `storageState` hoặc header `Authorization: Bearer`.
- **k6:** `setup()` gọi `/login-postman` bằng `__ENV.E2E_EMAIL_<ROLE>`, trả token cho các VU; VU gửi header `Authorization: Bearer <token>`. Không `console.log` token.
- **Chrome DevTools MCP:** cookie `access_token` là HttpOnly nên không gán được bằng JavaScript. Nhờ user tự đăng nhập trong profile Chrome mà MCP dùng, hoặc cho MCP kết nối Chrome đang mở (`--browser-url`).

## Bước 1 — Lập danh sách case và chốt với user (BẮT BUỘC trước khi viết script)

Đọc `configuration/security/SecurityConfiguration.java` (endpoint public, CORS), `features/account/controller/AuthenticationController.java` (cookie), Controller/ServiceImpl của chức năng liên quan, `common/utils/cloudinary/`. Gợi ý case theo cơ chế của GPMS (chỉ là gợi ý, user chọn):

**Security**
| Nhóm | Case gợi ý |
|---|---|
| Truy cập dữ liệu người khác (IDOR) | Đăng nhập Sinh viên A, đổi `publicId` trên URL giao diện hoặc trong request để xem đề tài/đề cương/điểm của Sinh viên B |
| Chặn theo role trên giao diện | Sinh viên gõ thẳng URL trang của Trưởng bộ môn → bị chuyển hướng/chặn, và API phía sau trả 403 |
| Phiên đăng nhập | Đăng xuất trên giao diện rồi dùng lại cookie cũ gọi API → 401 (token đã vào blacklist) |
| Cookie | `access_token` có `HttpOnly`, `SameSite`; `Secure` hiện đặt `false` cho local (xem comment trong `AuthenticationController`) → hỏi user ghi case này là Fail, hay Not Run kèm Notes "chỉ kiểm tra được trên HTTPS" |
| Endpoint chỉ dùng cho dev | `POST /login-postman` đăng nhập chỉ bằng email, đang nằm trong danh sách public → hỏi user expected trên local và ngoài môi trường dev |
| File | Mở thẳng link file Cloudinary của người khác khi chưa đăng nhập; upload file đổi đuôi (`.exe` → `.xlsx`) bị từ chối |
| Đầu vào độc hại | Nhập chuỗi XSS vào tên đề tài/nhận xét → hiển thị dạng chữ, không chạy script; chuỗi SQL injection ở ô tìm kiếm → không lỗi 500, không lộ dữ liệu |
| CORS / WebSocket | Request có `Origin` lạ không nhận header `Access-Control-Allow-Origin`; kết nối `/ws` không có cookie bị từ chối |
| Lộ thông tin lỗi | Gây lỗi hệ thống → response chỉ có message chung, không có stack trace, tên bảng, câu SQL |

**Performance**
| Nhóm | Case gợi ý | Tool |
|---|---|---|
| Tải trang | Dashboard từng role, trang danh sách lớn (sinh viên, đề tài) | Playwright (đo) + Chrome DevTools MCP (phân tích) |
| Upload 1 user | Upload file 5MB từ lúc bấm đến lúc hiện thông báo thành công | Playwright |
| Import | Import file Excel N dòng | Playwright hoặc k6 |
| Đồng thời, API đọc | Tăng dần tới 200–300 VU (theo `Project_Context.md`) gọi API danh sách | k6 |
| Đồng thời, upload | ≤ 20 VU cùng upload file 5MB, có dọn file | k6 |

Gửi user bảng case dự kiến gồm: mã, scenario, role, Given/When/Then (Security) hoặc Target (Performance), Priority. **Hỏi user** mọi điểm: Target chưa có trong tài liệu, Expected tài liệu không nói rõ, Priority. Chưa chốt thì không viết script cho case đó.

**Mã case:**
- `TC-SEC-###` dùng **chung một dãy số với 5.2**: Grep `TC-SEC-[0-9]{3}` trong cả thư mục Playwright `FE/Frontend/e2e/tests/` (gồm `tests/integration/` của 5.2) lẫn `src/test/java` của BE, lấy số lớn nhất + 1. Không đánh lại từ 001. Annotation của 5.4 có type `TC-SEC`, của 5.2 có type `ITC-SEC`, để reporter mỗi báo cáo chỉ lấy case của mình.
- `TC-PERF-###`: tiếp nối số lớn nhất trong thư mục Playwright và thư mục k6.

**Cách viết cột:**
| Cột | Cách viết |
|---|---|
| Scenario Name / Scenario | 1 dòng, nói rõ cần chứng minh điều gì |
| Role / Session | Tên role tiếng Việt + tình trạng phiên ("Sinh viên (đã đăng xuất)", "Chưa đăng nhập") |
| Given | Dữ liệu và trạng thái trước khi thử |
| When | Hành động: thao tác trên giao diện, hoặc method + URL API nếu case gọi API trực tiếp |
| Then (Expected) | HTTP status, `code`, message (đúng từng chữ), dữ liệu có bị lộ/bị ghi hay không, giao diện hiển thị gì |
| Priority | `Critical` / `High` / `Medium` / `Low`, user chốt |
| Tool | `Playwright`, `k6`, `Chrome DevTools MCP + Playwright` |
| Target | Ngưỡng đo được, có đơn vị: "< 2 giây (trung vị 5 lần)", "200 VU, p95 < 1 giây, lỗi < 1%" |

## Bước 2 — Khám phá và phân tích bằng MCP

- **MCP Playwright / trình duyệt tích hợp:** đi theo từng case Security, xem request thật FE gửi (URL, `publicId`, header), lấy selector theo thứ tự `getByRole` → `getByLabel` → `getByPlaceholder` → `getByText` → `getByTestId`. Chỉ thao tác trên dữ liệu do test tạo. Gặp trang đăng nhập Google thì dừng và báo user.
- **Chrome DevTools MCP:** trace trang cần đo để chọn mốc "trang đã dùng được" (ví dụ bảng dữ liệu hiện dòng đầu tiên) làm điểm dừng đo trong Playwright. Số AI đo được ở bước này chỉ để tham khảo, không ghi vào báo cáo.
- **k6 MCP:** sinh và kiểm tra script, chạy smoke 1 VU để chắc script đúng (đăng nhập được, upload được, dọn file được). Không chạy load thật qua MCP.

## Bước 3 — Viết script

Hạ tầng dùng chung (tạo lần đầu, sau đó KHÔNG sửa trừ khi user yêu cầu), trong thư mục Playwright của 5.3:

| File | Vai trò |
|---|---|
| `support/nfr-case.ts` | `defineSecCase({ id, scenario, roleSession, given, when, then, priority })` trả về `title` + `annotation` (type `TC-SEC`); `recordPerf({ id, scenario, tool, target, actual, status, notes })` ghi file JSON bằng chứng |
| `reporters/nfr-security-reporter.ts` | Lấy các test có annotation `TC-SEC` → ghi `Security_round<N>.tsv` → gọi `ReportXlsx` |
| `scripts/nfr-perf-report.mjs` | Gom mọi file JSON trong `Performance/evidence/round<N>/` → ghi `Performance_round<N>.tsv` → gọi `ReportXlsx` |
| `tests/nfr/security/*.spec.ts` | Mỗi `test(...)` đúng 1 case TC-SEC |
| `tests/nfr/performance/*.spec.ts` | Case đo tải trang, upload 1 user |
| `k6/<tên>.js` | Mỗi file 1 case TC-PERF đồng thời; file 5MB sinh ra trong `k6/fixtures/` (thêm vào `.gitignore`) |

Khung case Security:
```ts
const SEC = defineSecCase({
  id: 'TC-SEC-021',
  scenario: 'Sinh viên không xem được đề cương của sinh viên khác bằng cách đổi publicId',
  roleSession: 'Sinh viên A (đã đăng nhập)',
  given: 'Sinh viên B đã nộp đề cương; Sinh viên A biết publicId đề cương của B',
  when: 'Sinh viên A gọi GET /outline/{publicId của B}',
  then: 'HTTP 403, code 2001, không trả dữ liệu đề cương của B',
  priority: 'Critical',
});
test(SEC.title, { annotation: SEC.annotation }, async ({ request }) => { /* ... expect(...) theo từng ý của then */ });
```

Khung case tải trang (đo N lần, ghi bằng chứng TRƯỚC khi `expect`, để case Fail vẫn có số liệu):
```ts
const samples: number[] = [];
for (let i = 0; i < 5; i++) {
  const start = Date.now();
  await page.goto('/dashboard', { waitUntil: 'commit' });
  await expect(page.getByRole('table').getByRole('row').nth(1)).toBeVisible(); // mốc chọn ở Bước 2
  samples.push(Date.now() - start);
}
const median = samples.sort((a, b) => a - b)[2];
recordPerf({ id: 'TC-PERF-001', scenario: '...', tool: 'Chrome DevTools MCP + Playwright',
  target: '< 2 giây (trung vị 5 lần)', actual: `${(median / 1000).toFixed(2)} giây`,
  status: median < 2000 ? 'Pass' : 'Fail', notes: `5 lần: ${samples.join(', ')} ms` });
expect(median).toBeLessThan(2000);
```

Khung k6:
- `options.stages` tăng dần, `options.thresholds` đúng Target đã chốt (`http_req_failed: ['rate<0.01']`, `http_req_duration: ['p(95)<1000']`).
- `setup()` đăng nhập; `default` thực hiện hành động; `teardown()` dọn file đã upload (gom `publicId` file trả về, gọi API xóa).
- `handleSummary(data)` ghi `<NFR_OUT_DIR>/Performance/evidence/round<N>/<TC-PERF-###>.json` (cùng cấu trúc với `recordPerf`, `status` = mọi threshold đạt ? `Pass` : `Fail`) và `<TC-PERF-###>_summary.json` (toàn bộ summary k6). Không ghi token.

### Tự đối chiếu case với script (BẮT BUỘC trước khi giao user chạy)

| # | Câu hỏi | Nếu "không" |
|---|---|---|
| 1 | Mỗi ý trong `then` / Target có `expect(...)` hoặc threshold tương ứng? | Thêm assert/threshold hoặc bỏ ý đó |
| 2 | Target, Expected đều đã được user chốt hoặc lấy từ tài liệu (không lấy từ số đo, không lấy từ code)? | Hỏi user |
| 3 | Role / Session trùng tài khoản script dùng? | Sửa cho khớp |
| 4 | Case Security không trùng case TC-SEC đã có ở 5.2? | Bỏ case trùng |
| 5 | Case upload có dọn file, VU upload ≤ 20 hoặc user đã đồng ý số lớn hơn? | Thêm dọn file / hỏi user |
| 6 | File bằng chứng được ghi cả khi Fail? | Ghi trước `expect` / trong `handleSummary` |
| 7 | Không có email, token, mật khẩu trong script, log, Notes, JSON? | Xóa, đọc từ biến môi trường |

## Bước 4 — Thư mục và file xuất (BẮT BUỘC)

Tham số từ biến môi trường: `NFR_ROUND` (1–3, mặc định 1), `NFR_TESTER` (mặc định trống), `NFR_OUT_DIR` (mặc định đường dẫn tới `tlu_gpms_system/doc/test_report/NFR_Test_Report`). k6 nhận qua `-e NFR_ROUND=1 ...` (`__ENV`).

```
doc/test_report/NFR_Test_Report/
├── Security/
│   ├── Security_round1.tsv
│   └── Security_round1.xlsx
└── Performance/
    ├── Performance_round1.tsv
    ├── Performance_round1.xlsx
    └── evidence/
        └── round1/
            ├── TC-PERF-001.json
            ├── TC-PERF-003.json
            └── TC-PERF-003_summary.json
```
- Mỗi sheet một thư mục; tên file `<Sheet>_round<N>`. Chạy lại cùng round thì ghi đè.
- Thư mục con do script tự tạo. `NFR_Test_Report/` được giữ trên git bằng `.gitkeep`, file bên trong đã `.gitignore`, không commit.
- Chuyển sang xlsx bằng:
```
java tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/testreport/ReportXlsx.java <file>.tsv <file>.xlsx
```
(TSV UTF-8, ô cách nhau bằng TAB, trong ô viết `\n` để xuống dòng; dòng đầu `#sheet: Security` hoặc `#sheet: Performance`.)

Nội dung file:
- **Security:** 10 cột A–J đúng thứ tự template. `Status`: `passed` → `Pass`; `failed`/`timedOut` → `Fail`; `skipped`/`interrupted` → `Not Run`. `Defect ID` để trống (user điền). `Notes`: "Round N - <ngày> - <tester>", case Fail thêm dòng đầu lỗi của `expect` và đường dẫn screenshot/trace.
- **Performance:** 8 cột A–H đúng thứ tự template, lấy từ file JSON bằng chứng. Case đã khai báo nhưng thiếu file JSON của round đó → `Status = Not Run`, `Actual` trống. `Notes`: "Round N - <ngày> - <tester>", cấu hình máy, số lần đo, đường dẫn file bằng chứng.
- Case thiếu annotation, trùng mã, hoặc JSON hỏng → ghi `[CẢNH BÁO]` vào Notes, không bỏ qua.

## Bước 5 — Chạy test (user chạy)

Cần BE, FE, MySQL local đang chạy và biến `E2E_EMAIL_<ROLE>` đã điền.
```powershell
$env:NFR_ROUND = "1"; $env:NFR_TESTER = "<Tên>"; npx playwright test tests/nfr
```
```powershell
k6 run -e NFR_ROUND=1 -e NFR_TESTER="<Tên>" -e E2E_EMAIL_STUDENT=$env:E2E_EMAIL_STUDENT k6/<tên>.js
```
```powershell
$env:NFR_ROUND = "1"; node scripts/nfr-perf-report.mjs
```
Chạy k6 sau cùng, khi không chạy việc nặng khác trên máy, để số đo ít nhiễu.

## Bước 6 — Báo lại cho user

1. Kết quả thật từng sheet: số Pass/Fail/Not Run; case Fail kèm lý do ngắn, tách rõ Fail do **defect** và Fail do script/môi trường. Không nói "đã pass" khi chưa chạy.
2. Đường dẫn file: `doc/test_report/NFR_Test_Report/Security/Security_round<N>.xlsx`, `.../Performance/Performance_round<N>.xlsx`, thư mục `evidence/round<N>/`.
3. Xác nhận đã làm bảng đối chiếu ở Bước 3.
4. File đã upload lên Cloudinary và kết quả dọn (đã xóa hết hay còn sót).
5. Case Performance Fail: gợi ý nguyên nhân từ trace Chrome DevTools MCP (nếu đã phân tích), ghi rõ đó là phân tích, không phải số liệu báo cáo.
6. Cách dán vào bản copy của `doc/test_template/G14_Report-5.4_System Test_NFRs.xlsx`, luôn *Paste Special → Values* (Ctrl+Alt+V): xóa dòng mẫu cũ, chọn ô **A2** của sheet tương ứng, dán từ dòng 2 của file xuất. Round sau dán đè cột Status, Actual (Performance) và Notes.

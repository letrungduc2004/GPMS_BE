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
| Performance: upload file, N user đồng thời | **k6 CLI** qua Terminal: `k6 inspect` kiểm tra cú pháp/options, chạy thử **smoke 1 VU, 1 iteration** | `k6 run` do user chạy, `handleSummary` ghi file JSON bằng chứng |

MCP (Playwright, Chrome DevTools) chưa được cấu hình thì báo user, không tự cài. **Không dùng k6 MCP** (user đã chốt): bản mcp-k6 còn experimental, không có bản cài native cho Windows, `run_script` giới hạn 5 phút; k6 CLI đủ cho mọi bước của skill này.

## Nguyên tắc bắt buộc

1. **Số liệu và Pass/Fail lấy từ lần chạy script thật của user, có file bằng chứng.** Không lấy số đo AI thấy qua MCP để điền cột Actual hay Status. Test fail là kết quả hợp lệ (defect): KHÔNG nới Target, KHÔNG sửa assertion/threshold, KHÔNG `test.skip`, KHÔNG sửa code production hay frontend cho test xanh khi user chưa đồng ý.
2. **Target và Expected lấy từ yêu cầu, không lấy từ code hay từ số đo thực tế.** Nguồn: bảng **Đặc tả 2.2 Performance** dưới đây (nguồn chuẩn, ưu tiên cao nhất), `doc/Project_Context.md` mục 6 "Yêu cầu phi chức năng" (hiện có: 200–300 người dùng đồng thời giai đoạn cao điểm; RBAC; chỉ người có thẩm quyền truy cập dữ liệu tương ứng) và bảng **Target đã chốt với user** dưới đây. Ngưỡng chưa có trong các nguồn này → đề xuất và **hỏi user chốt** trước khi viết script.

   **Đặc tả 2.2 Performance** (user cung cấp ngày 2026-12-05, là bộ tham số chuẩn; nếu khác bảng "Target đã chốt với user" thì theo bảng này):
   | Requirement | Target | Condition |
   |---|---|---|
   | Page load time | Any page loads within 2 seconds | Up to 300 users active simultaneously |
   | Form submission response | System acknowledges user requests within 2 - 3 seconds | Up to 300 users active simultaneously |
   | File upload response | PDF upload request is processed within 5 seconds | PDF file size < 10 MB |
   | Maximum simultaneous users | System remains fully functional for up to 300 concurrent users | Peak periods such as project registration and supervisor registration |
   | Annual user capacity | System supports management of at least 500 students per graduation project semester | Single faculty deployment |
   | API response time | Average API response time shall not exceed 2 seconds | Normal operating conditions |

   - Dung lượng file upload: tài liệu gốc ghi "≤ 10 MB" (bản cũ ghi "≤ 50 MB"); user đã chốt ngày 2026-12-05 **chỉ nhận file < 10 MB**, khớp quy tắc validate trong `doc/work_flow/GD2_LamDoAn.md` và `DocumentFileValidator` của BE.
   - Khi viết case, cột Notes ghi rõ dòng đặc tả được dùng, ví dụ `Spec 2.2 Performance - File upload response: PDF upload request is processed within 5 seconds; accepted file size < 10 MB`.

   **Target đã chốt với user** (dùng mặc định, chỉ đổi khi user yêu cầu):
   | Nhóm | Dòng đặc tả 2.2 | Cách chạy | Target |
   |---|---|---|---|
   | Tải trang | Page load time | Đo 5 lần, lấy trung vị | ≤ 2 giây |
   | Gửi form (không có file) | Form submission response | 1 user (Playwright), đo 5 lần từ lúc bấm nút gửi đến lúc hiện thông báo kết quả, lấy trung vị | ≤ 3 giây (cận trên của khoảng 2–3 giây) |
   | Đồng thời, API đọc | API response time + Maximum simultaneous users | k6 tăng theo bậc **50 → 100 → 200 → 300 VU**, mỗi bậc giữ 2–3 phút, think time 1–3 giây | Thời gian phản hồi **trung bình** ≤ 2 giây, tỉ lệ lỗi < 1% (ghi kết quả từng bậc, ví dụ "đạt 200 users, vượt ngưỡng ở 300 users") |
   | Upload 5MB | File upload response | 1 user (Playwright) và k6 theo bậc **1 → 5 → 10 VU** | ≤ 5 giây/file (k6: p95 < 5 giây mỗi bậc), mọi lượt nộp thành công (tỉ lệ lỗi 0%) |

   Lý do các bậc: máy test là laptop (xem nguyên tắc 4) chạy chung k6 + BE + MySQL; đặc tả yêu cầu 300 người dùng đồng thời nên bậc cuối là 300, nếu máy không chịu nổi thì kết quả bậc đó vẫn ghi đúng như đo (không bỏ bậc). Upload bị giới hạn bởi tốc độ upload mạng nhà ra Cloudinary: file 5MB ≈ 40 Mbit, xong trong 5 giây cần ~8 Mbps mỗi file, ước lượng `N tối đa ≈ tốc độ upload (Mbps) ÷ 8`.
   Điều kiện "Up to 300 users active simultaneously" của Tải trang và Gửi form: case đo 1 user không chứng minh được điều kiện này, ghi rõ trong Notes ("measured for a single user; the 300-concurrent-user condition is covered by the concurrent API case").
3. **Không lặp lại báo cáo 5.2.** Sheet SecurityTest của 5.2 đã kiểm tra 401/403 của từng chức năng qua giao diện (chưa đăng nhập, sai role, token đã đăng xuất/bị sửa, dữ liệu ngoài phạm vi). 5.4 chỉ viết case bảo mật ở mức toàn hệ thống (XSS, cookie, truy cập file trực tiếp, IDOR qua nhiều màn hình, Cloudinary). Trước khi viết, đọc **sheet `SecurityTest` của file tổng hợp 5.2** `doc/test_report/Integration_Test_Report/G14_Report-5.2_Integration Test.xlsx` (nguồn đầy đủ nhất, chỉ đọc, không sửa; ngày 2026-11-27 có 159 case TC-SEC-001 → 159, đã gồm IDOR đề cương/báo cáo của SV khác, GVHD/GVNX/GVPB không liên quan, đồng hướng dẫn chỉ đọc, TBM khác ngành), rồi Grep thêm `TC-SEC-` trong `FE/Frontend/e2e/tests/integration/` và `src/test/java` (bộ MockMvc cũ); case trùng (cùng chức năng, cùng role, cùng kết quả) thì bỏ.
4. **Chỉ chạy trên localhost** (user đã chốt, không có môi trường deploy/HTTPS). BE, FE, MySQL đều trên máy dev. Không chạy load test vào server dùng chung, dịch vụ mail hay môi trường thật. Cột Notes của Performance ghi rõ:
   - Cấu hình máy: laptop i5-10300H (4 nhân / 8 luồng), RAM 16GB (trống ~5GB khi chạy); k6, BE, FE, MySQL chạy chung một máy nên số đo là giới hạn của cả máy, chỉ mang tính tham khảo.
   - BE dùng cấu hình pool mặc định của Spring Boot (Tomcat 200 thread, HikariCP 10 kết nối DB); không chỉnh cấu hình để test đạt khi user chưa đồng ý.
   - Số lần đo, cách lấy số (trung vị / p95); case upload ghi thêm tốc độ upload mạng đo được (speedtest) lúc chạy.
5. **Upload: dùng API sinh viên nộp báo cáo, user dọn dữ liệu thủ công** (user đã chốt).
   - API: `POST /report/submit` (multipart, part `file`), trả `APIResponse<Void>` nên **không có** URL / `publicId` file trong response. Ràng buộc trong `ThesisReportServiceImpl.submitFinalReport`: role `STUDENT`, học kỳ đang diễn ra, sinh viên có đề tài trong học kỳ, đề tài đủ điều kiện nộp, đang trong hạn nộp, báo cáo chưa `APPROVED`/`REJECTED`; file `.doc/.docx/.pdf`, **< 10MB**. Nộp lại khi đang `PENDING` được phép (ghi đè URL, file cũ vẫn nằm trên Cloudinary). Mỗi lần nộp gửi notification cho GVHD.
   - Mỗi VU dùng **một tài khoản sinh viên riêng** đủ điều kiện nộp (email `E2E_EMAIL_STUDENT_1` … `E2E_EMAIL_STUDENT_<N>`), để không bị khóa dòng / ghi đè lẫn nhau (user chốt cách này ngày 2026-11-27). Lý do: lần nộp đầu `submitFinalReport` tạo bản ghi `thesis_final_report` mới, nhiều VU cùng một tài khoản nộp lần đầu có thể tạo bản ghi trùng; nộp lại khi PENDING thì ghi đè cùng bản ghi, không đo đúng N sinh viên khác nhau. Tài khoản là tài khoản test trong DB local (email giả được, không cần sinh viên thật), mỗi tài khoản có đề tài trong học kỳ đang diễn ra, còn hạn nộp, báo cáo chưa APPROVED/REJECTED. Thiếu tài khoản cho bậc nào → báo user, bậc đó `Not Run`.
   - File fixture: PDF hợp lệ ~5MB sinh trong `k6/fixtures/` (đã `.gitignore`), tên file có đuôi rõ ràng (ví dụ `report_5mb.pdf`).
   - GPMS không có API xóa báo cáo → script **không tự dọn**. Sau mỗi round, `teardown()` / `afterAll` chỉ in ra danh sách tài khoản sinh viên đã nộp và số lượt nộp (không in email đầy đủ, chỉ chỉ số `STUDENT_<n>`), để user tự xóa file trên Cloudinary (thư mục upload báo cáo) và reset bản ghi `thesis_final_report` / lịch sử trong DB. Nhắc user việc dọn này ở Bước 6.
   - Load test upload mặc định **≤ 10 VU**; muốn tăng phải hỏi user. Hạn mức gói Cloudinary free (25 credit/tháng, file raw/image tối đa 10MB) dư cho các bậc trên (10 VU × vài lượt × 5MB ≈ 0,15 credit).
6. **An toàn:**
   - Không nhập mật khẩu, không đăng nhập qua trang Google/OAuth thật. Đăng nhập theo mục **Đăng nhập trong test**.
   - Không hard-code email, token trong script; đọc từ biến môi trường. Không ghi email, token ra log, Notes hay file bằng chứng.
   - Không đọc `application.properties`, `oauth2GpmsConfig.json`, file `.env` của frontend.
   - Payload tấn công (XSS, SQL injection, file giả mạo) chỉ dùng chuỗi kiểm thử vô hại (`<img src=x onerror=alert(1)>`, `' OR '1'='1`), chỉ nhắm vào môi trường local của dự án, chỉ trên dữ liệu do test tạo.
   - Không tấn công từ chối dịch vụ: load test luôn có `stages` tăng dần và giới hạn thời gian.
7. **Phạm vi đã loại (user đã chốt), không viết case:**
   - `POST /login-postman`: là công cụ dev, chỉ dùng để đăng nhập trong test, **không** viết case Security nhắm vào endpoint này.
   - Cookie `Secure` và HTTPS: môi trường test chỉ có localhost nên bỏ hẳn, không đưa vào báo cáo (kể cả dạng Not Run). Vẫn kiểm tra `HttpOnly`, `SameSite`.
   - Link file Cloudinary public: hệ thống **chấp nhận** URL file public miễn là URL khó đoán; không viết case "mở link file khi chưa đăng nhập phải bị chặn".

## Thông tin môi trường

Dùng chung bảng "Thông tin môi trường" của skill `system-test-report-5-3` (repo frontend, URL FE/BE local, thư mục Playwright, DB `tlu_gpms_system` local dùng chung với dev, file `.env.e2e`). Mục nào còn "Chưa xác định" thì hỏi user, không đoán. Thêm:

| Mục | Giá trị |
|---|---|
| Môi trường | Chỉ localhost (không có HTTPS / deploy) |
| Máy test | Laptop i5-10300H (4 nhân / 8 luồng), RAM 16GB |
| Đã cài k6 CLI | Đã cài **k6 v2.4.0** (windows/amd64, qua `winget`, user xác nhận 2026-11-27). Trước khi chạy smoke vẫn kiểm tra `k6 version`; terminal không thấy lệnh `k6` thì nhờ user mở lại terminal/ứng dụng để nhận PATH mới, không tự cài |
| Đã cấu hình Chrome DevTools MCP | Chưa thấy (kiểm tra 2026-11-27). Chưa có thì bỏ bước phân tích bằng MCP, vẫn đo bằng Playwright |
| API upload dùng cho case Performance | `POST /report/submit` (sinh viên nộp báo cáo hoàn thiện) |
| API xóa file dùng để dọn sau upload | Không có cho báo cáo → user dọn thủ công (nguyên tắc 5) |
| Tài khoản sinh viên cho upload đồng thời | `E2E_EMAIL_STUDENT_1` … `E2E_EMAIL_STUDENT_10` trong `.env.e2e`, tài khoản test trong DB local (email giả được), mỗi tài khoản đủ điều kiện nộp báo cáo. User chốt N = 10 (cách B, 2026-11-27); trước khi chạy hỏi user đã tạo đủ dữ liệu chưa |

## Đăng nhập trong test

Giống 5.3: endpoint public `POST /login-postman` (body là email, trả token trong `data`), email đọc từ `E2E_EMAIL_<ROLE>`.
- **Playwright:** dùng lại `support/global-setup.ts` và `.auth/<role>.json` của 5.3. Case gọi API trực tiếp thì lấy cookie `access_token` từ `storageState` hoặc header `Authorization: Bearer`.
- **k6:** `setup()` gọi `/login-postman` bằng `__ENV.E2E_EMAIL_<ROLE>`, trả token cho các VU; VU gửi header `Authorization: Bearer <token>`. Không `console.log` token.
  - API đọc: vài tài khoản mỗi role là đủ, nhiều VU dùng chung token (ghi điều này vào Notes).
  - Upload: `setup()` đăng nhập lần lượt `E2E_EMAIL_STUDENT_1..N`, trả mảng token; VU thứ `i` dùng `tokens[(__VU - 1) % tokens.length]`. Số token < số VU của bậc → dừng, báo user (không cho 2 VU nộp chung một tài khoản).
- `/login-postman` chỉ là cách đăng nhập trong test, không phải đối tượng test (nguyên tắc 7).
- **Chrome DevTools MCP:** cookie `access_token` là HttpOnly nên không gán được bằng JavaScript. Nhờ user tự đăng nhập trong profile Chrome mà MCP dùng, hoặc cho MCP kết nối Chrome đang mở (`--browser-url`).

## Bước 1 — Lập danh sách case và chốt với user (BẮT BUỘC trước khi viết script)

Đọc `configuration/security/SecurityConfiguration.java` (endpoint public, CORS), `features/account/controller/AuthenticationController.java` (cookie), Controller/ServiceImpl của chức năng liên quan, `common/utils/cloudinary/`. Gợi ý case theo cơ chế của GPMS (chỉ là gợi ý, user chọn):

**Security**
| Nhóm | Case gợi ý |
|---|---|
| Truy cập dữ liệu người khác (IDOR) | Đăng nhập Sinh viên A, đổi `publicId` trên URL giao diện hoặc trong request để xem đề tài/đề cương/điểm của Sinh viên B |
| Chặn theo role trên giao diện | Sinh viên gõ thẳng URL trang của Trưởng bộ môn → bị chuyển hướng/chặn, và API phía sau trả 403 |
| Phiên đăng nhập | Đăng xuất trên giao diện rồi dùng lại cookie cũ gọi API → 401 (token đã vào blacklist) |
| Cookie | `access_token` có `HttpOnly`, `SameSite` (không kiểm tra `Secure`, xem nguyên tắc 7) |
| File | User không có quyền không lấy được URL file của người khác qua API hay giao diện (ví dụ Sinh viên A gọi API xem báo cáo của B → 403, response không chứa URL file); URL file Cloudinary chứa chuỗi ngẫu nhiên, không suy ra được từ mã SV / tên đề tài / `publicId` của đồ án; upload file đổi đuôi (`.exe` → `.pdf`) bị từ chối |
| Đầu vào độc hại | Nhập chuỗi XSS vào tên đề tài/nhận xét → hiển thị dạng chữ, không chạy script; chuỗi SQL injection ở ô tìm kiếm → không lỗi 500, không lộ dữ liệu |
| CORS / WebSocket | Request có `Origin` lạ không nhận header `Access-Control-Allow-Origin`; kết nối `/ws` không có cookie bị từ chối |
| Lộ thông tin lỗi | Gây lỗi hệ thống → response chỉ có message chung, không có stack trace, tên bảng, câu SQL |

**Performance**
| Nhóm | Case gợi ý | Tool |
|---|---|---|
| Tải trang | Dashboard từng role, trang danh sách lớn (sinh viên, đề tài) | Playwright (đo) + Chrome DevTools MCP (phân tích) |
| Gửi form | Gửi một form không có file (ví dụ đăng ký GVHD, đăng ký đề tài), từ lúc bấm gửi đến lúc hiện thông báo kết quả | Playwright |
| Upload 1 user | Sinh viên nộp báo cáo hoàn thiện file PDF 5MB, từ lúc bấm nộp đến lúc hiện thông báo thành công | Playwright |
| Import | Import file Excel N dòng | Playwright hoặc k6 |
| Đồng thời, API đọc | Theo bậc 50 → 100 → 200 → 300 VU gọi API danh sách | k6 |
| Đồng thời, upload | Theo bậc 1 → 5 → 10 VU cùng gọi `POST /report/submit` với file 5MB, mỗi VU một tài khoản sinh viên, user dọn dữ liệu thủ công | k6 |

Gửi user bảng case dự kiến gồm: mã, scenario, role, Given/When/Then (Security) hoặc Target (Performance), Priority. **Hỏi user** mọi điểm: Target chưa có trong tài liệu, Expected tài liệu không nói rõ, Priority. Chưa chốt thì không viết script cho case đó.

**Mã case:**
- `TC-SEC-###` dùng **chung một dãy số với 5.2**: Grep `TC-SEC-[0-9]{3}` trong cả thư mục Playwright `FE/Frontend/e2e/tests/` (gồm `tests/integration/` của 5.2) lẫn `src/test/java` của BE, **và cả sheet `SecurityTest` của file tổng hợp 5.2** (`doc/test_report/Integration_Test_Report/G14_Report-5.2_Integration Test.xlsx`), lấy số lớn nhất + 1 (ngày 2026-11-27: lớn nhất TC-SEC-159 → 5.4 bắt đầu từ **TC-SEC-160**). Không đánh lại từ 001. Annotation của 5.4 có type `TC-SEC`, của 5.2 có type `ITC-SEC`, để reporter mỗi báo cáo chỉ lấy case của mình.
- `TC-PERF-###`: tiếp nối số lớn nhất trong thư mục Playwright và thư mục k6.

**Cách viết cột:** mọi cột của sheet Security và Performance (kể cả Notes và chuỗi do script ghi vào bằng chứng) viết **tiếng Anh**, giống báo cáo 5.2. Chỉ giữ tiếng Việt trong dấu nháy kép `""` cho chữ trên giao diện (tên trang, nút, toast, message API chép đúng từng chữ). Case đo 1 người dùng (tải trang, upload qua giao diện) ghi rõ trong Scenario "for a single user (no concurrent load)".
| Cột | Cách viết |
|---|---|
| Scenario Name / Scenario | 1 dòng, nói rõ cần chứng minh điều gì |
| Role / Session | Role tiếng Anh + tình trạng phiên ("Student (logged out)", "Not logged in") |
| Given | Dữ liệu và trạng thái trước khi thử |
| When | Hành động: thao tác trên giao diện, hoặc method + URL API nếu case gọi API trực tiếp |
| Then (Expected) | HTTP status, `code`, message (đúng từng chữ), dữ liệu có bị lộ/bị ghi hay không, giao diện hiển thị gì |
| Priority | `Critical` / `High` / `Medium` / `Low`, user chốt |
| Tool | `Playwright`, `k6`, `Chrome DevTools MCP + Playwright` |
| Target | Ngưỡng đo được, có đơn vị, theo đặc tả 2.2: "≤ 2 s (median of 5 loads)", "50 → 100 → 200 → 300 users at the same time, average response time ≤ 2 s, error rate < 1% at each level", "≤ 5 s per file, all submissions succeed" |

Không viết chữ "VU" trong các cột của case (Scenario, Target, Actual, Notes): mô tả rõ bằng lời, ví dụ "10 students submitting at the same time", "300 users at the same time" (user yêu cầu ngày 2026-12-05). "VU" chỉ dùng trong script k6 và trong skill.

## Bước 2 — Khám phá và phân tích bằng MCP, kiểm tra script k6 bằng CLI

- **MCP Playwright / trình duyệt tích hợp:** đi theo từng case Security, xem request thật FE gửi (URL, `publicId`, header), lấy selector theo thứ tự `getByRole` → `getByLabel` → `getByPlaceholder` → `getByText` → `getByTestId`. Chỉ thao tác trên dữ liệu do test tạo. Gặp trang đăng nhập Google thì dừng và báo user.
- **Chrome DevTools MCP:** trace trang cần đo để chọn mốc "trang đã dùng được" (ví dụ bảng dữ liệu hiện dòng đầu tiên) làm điểm dừng đo trong Playwright. Số AI đo được ở bước này chỉ để tham khảo, không ghi vào báo cáo.
- **k6 CLI (AI chạy qua Terminal, chỉ để kiểm tra script):**
  ```powershell
  k6 inspect k6/<tên>.js
  k6 run --vus 1 --iterations 1 -e NFR_SMOKE=1 -e E2E_EMAIL_STUDENT=$env:E2E_EMAIL_STUDENT k6/<tên>.js
  ```
  - `k6 inspect`: script parse được, `options` (stages, thresholds) đúng Target đã chốt.
  - Smoke 1 VU, 1 iteration: đăng nhập được, request trả đúng `code`, `teardown` in đúng danh sách cần dọn. `--vus/--iterations` ghi đè `stages`.
  - Khi `NFR_SMOKE=1`, `handleSummary` **không** ghi vào `evidence/round<N>/` (chỉ in tóm tắt ra console), để số liệu smoke không lẫn vào báo cáo.
  - Smoke của case upload tạo một báo cáo thật trong DB và trên Cloudinary → **hỏi user trước khi chạy**, chạy xong nhắc user dọn.
  - AI **không** chạy load test thật (các bậc VU) qua Terminal: số liệu báo cáo phải từ lần chạy của user, và agent chạy chung máy làm nhiễu CPU.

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
  scenario: 'A student cannot view the outline of another student by changing the publicId',
  roleSession: 'Student A (logged in)',
  given: 'Student B has submitted an outline; Student A knows the publicId of that outline',
  when: 'Student A calls GET /outline/{publicId of B}',
  then: 'HTTP 403, code 2001; no outline data of B is returned',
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
  target: '≤ 2 s (median of 5 loads)', actual: `${(median / 1000).toFixed(2)} s`,
  status: median <= 2000 ? 'Pass' : 'Fail', notes: `5 loads: ${samples.join(', ')} ms` });
expect(median).toBeLessThanOrEqual(2000);
```

Khung k6:
- `options.stages` tăng dần theo bậc đã chốt, `options.thresholds` đúng Target theo đặc tả 2.2 (API đọc: `http_req_failed: ['rate<0.01']`, `http_req_duration: ['avg<=2000']`; upload: `http_req_duration: ['p(95)<5000']`, metric lỗi `['rate==0']`). Gắn tag `stage` cho request để `handleSummary` tách số liệu từng bậc (ví dụ threshold `http_req_duration{stage:200}`).
- `setup()` đăng nhập; `default` thực hiện hành động (API đọc có `sleep` 1–3 giây); `teardown()` của case upload in danh sách `STUDENT_<n>` đã nộp và số lượt nộp để user dọn thủ công (nguyên tắc 5).
- `handleSummary(data)` ghi `<NFR_OUT_DIR>/Performance/evidence/round<N>/<TC-PERF-###>.json` (cùng cấu trúc với `recordPerf`, `status` = mọi threshold đạt ? `Pass` : `Fail`) và `<TC-PERF-###>_summary.json` (toàn bộ summary k6). Không ghi token. Khi `__ENV.NFR_SMOKE === '1'` thì chỉ trả `stdout` tóm tắt, không ghi file bằng chứng.

### Tự đối chiếu case với script (BẮT BUỘC trước khi giao user chạy)

| # | Câu hỏi | Nếu "không" |
|---|---|---|
| 1 | Mỗi ý trong `then` / Target có `expect(...)` hoặc threshold tương ứng? | Thêm assert/threshold hoặc bỏ ý đó |
| 2 | Target, Expected đều đã được user chốt hoặc lấy từ tài liệu (không lấy từ số đo, không lấy từ code)? | Hỏi user |
| 3 | Role / Session trùng tài khoản script dùng? | Sửa cho khớp |
| 4 | Case Security không trùng case TC-SEC đã có ở 5.2? | Bỏ case trùng |
| 5 | Case upload dùng mỗi VU một tài khoản sinh viên, VU ≤ 10 (hoặc user đã đồng ý số lớn hơn), `teardown` in danh sách cần dọn? | Sửa script / hỏi user |
| 8 | Không có case nằm trong phạm vi đã loại (`/login-postman`, cookie `Secure` / HTTPS, chặn link Cloudinary public)? | Bỏ case đó |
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
- **Performance:** 8 cột A–H đúng thứ tự template, lấy từ file JSON bằng chứng. Case đã khai báo nhưng thiếu file JSON của round đó → `Status = Not Run`, `Actual` trống. `Notes` ngắn gọn, 3–4 dòng, chỉ giữ thông tin cốt lõi: số đo thô (tải trang: N lần đo + mốc dừng; k6: số request mỗi stage + định nghĩa lỗi), điều kiện chạy (dùng chung tài khoản, file upload, tài khoản cần dọn), 1 dòng "Localhost; all components on one laptop (<CPU>, <RAM>)", dòng cuối "Round N - <ngày> - <tester>; evidence/round<N>/<TC-PERF-###>.json". Không lặp lại thông tin đã có ở Scenario/Target/Actual; HTTP status chỉ ghi khi có lần khác 200.
- Case thiếu annotation, trùng mã, hoặc JSON hỏng → ghi `[CẢNH BÁO]` vào Notes, không bỏ qua.

## Bước 5 — Chạy test (user chạy)

Cần BE, FE, MySQL local đang chạy và biến `E2E_EMAIL_<ROLE>` đã điền.
```powershell
$env:NFR_ROUND = "1"; $env:NFR_TESTER = "<Tên>"; npx playwright test tests/nfr
```
```powershell
k6 run -e NFR_ROUND=1 -e NFR_TESTER="<Tên>" -e E2E_EMAIL_STUDENT=$env:E2E_EMAIL_STUDENT k6/<tên>.js
```
Case upload đồng thời truyền đủ `-e E2E_EMAIL_STUDENT_1=... -e E2E_EMAIL_STUDENT_10=...` (đọc từ `.env.e2e`), đo tốc độ upload mạng ngay trước khi chạy để ghi vào Notes.
```powershell
$env:NFR_ROUND = "1"; node scripts/nfr-perf-report.mjs
```
Chạy k6 sau cùng, khi không chạy việc nặng khác trên máy, để số đo ít nhiễu.

## Bước 6 — Báo lại cho user

1. Kết quả thật từng sheet: số Pass/Fail/Not Run; case Fail kèm lý do ngắn, tách rõ Fail do **defect** và Fail do script/môi trường. Không nói "đã pass" khi chưa chạy.
2. Đường dẫn file: `doc/test_report/NFR_Test_Report/Security/Security_round<N>.xlsx`, `.../Performance/Performance_round<N>.xlsx`, thư mục `evidence/round<N>/`.
3. Xác nhận đã làm bảng đối chiếu ở Bước 3.
4. Việc user cần dọn sau case upload: danh sách `STUDENT_<n>` đã nộp, số lượt nộp, nhắc xóa file trên Cloudinary và reset báo cáo / lịch sử nộp trong DB trước round sau.
5. Case Performance Fail: gợi ý nguyên nhân từ trace Chrome DevTools MCP (nếu đã phân tích), ghi rõ đó là phân tích, không phải số liệu báo cáo.
6. Cách dán vào bản copy của `doc/test_template/G14_Report-5.4_System Test_NFRs.xlsx`, luôn *Paste Special → Values* (Ctrl+Alt+V): xóa dòng mẫu cũ, chọn ô **A2** của sheet tương ứng, dán từ dòng 2 của file xuất. Round sau dán đè cột Status, Actual (Performance) và Notes.

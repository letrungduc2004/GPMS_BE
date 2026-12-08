# Gửi email kèm thông báo

## Cách gửi
- Helper dùng chung: `common/utils/mail/NotificationMailSender` (gửi qua `MailFuncation` / SMTP).
- Mỗi người nhận một email riêng. Email chỉ gửi **sau khi transaction commit**, trên một luồng nền riêng, nên request không bị chậm. Gửi lỗi chỉ ghi WARN và nghiệp vụ vẫn chạy bình thường.
- Tắt toàn bộ email bằng cấu hình `gpms.mail.enabled=false` (mặc định: bật).
- Khung email:
  - Giảng viên: `Kính gửi Thầy/Cô <Họ tên>,` + nội dung + `Thầy/Cô vui lòng đăng nhập hệ thống GPMS để xem chi tiết.`
  - Sinh viên: `Chào bạn <Họ tên>,` + nội dung + `Bạn vui lòng đăng nhập hệ thống GPMS để xem chi tiết.`
  - Chữ ký chung: `Trân trọng, Hệ thống Quản lý Đồ án tốt nghiệp (GPMS) - Trường Đại học Thủy Lợi (Email gửi tự động, vui lòng không trả lời email này.)`

## Bảng email theo bước

| Bước (Workflow) | Khi nào gửi (code) | Gửi cho | Tiêu đề | Nội dung chính |
|---|---|---|---|---|
| 1 | Phân công GV vào danh sách GVHD của học kỳ (thủ công / import) — `AdvisorServiceImpl` | GV được phân công | [GPMS] Phân công giáo viên hướng dẫn ĐATN `<học kỳ>` | Thầy/Cô được phân công là GVHD học kỳ X; sinh viên sẽ đăng ký GVHD trên hệ thống, nhờ Thầy/Cô theo dõi và duyệt đăng ký. |
| 3 | Chốt danh sách phân công GVHD — `AdvisorAssignmentServiceImpl` | Từng GVHD chính | [GPMS] Danh sách phân công GVHD đồ án tốt nghiệp `<học kỳ>` | Danh sách sinh viên được phân công hướng dẫn (đánh số 1, 2, 3…, kèm mã SV); nhờ kiểm tra, phản hồi Bộ môn sai sót; nhờ hỗ trợ SV hoàn thành đề cương. |
| 3 | như trên | Từng GV đồng hướng dẫn | như trên | Như trên, với vai trò "đồng hướng dẫn". |
| 3 | như trên | Từng sinh viên | như trên | Danh sách phân công đã chốt; GVHD của bạn là …; liên hệ GVHD để thống nhất tên đề tài, xây dựng đề cương. |
| 5 | Phân công GV nhận xét (thủ công / chia đều, không gửi khi preview, không gửi khi gán lại đúng GV cũ) — `CommentingAssignmentServiceImpl` | Từng GVNX | [GPMS] Phân công Giảng viên nhận xét đề cương ĐATN | Danh sách sinh viên cần nhận xét (đánh số); nhờ rà soát đề cương trên hệ thống, nhận xét tên đề tài và chi tiết, hoàn thành đúng hạn để Bộ môn trình Trường công nhận đề tài. |
| 5 | như trên | Từng sinh viên | như trên | Đề cương của bạn được phân công GVNX: …; theo dõi nhận xét và chỉnh sửa nếu có yêu cầu. |
| 11 | Thêm GV vào Hội đồng, hoặc đổi vai trò của GV — `DefenseCouncilServiceImpl.assignCouncilMembers` | GV được thêm / đổi vai trò | [GPMS] Tham gia Hội đồng chấm ĐATN `<mã HĐ>` | Cảm ơn Thầy/Cô tham gia Hội đồng chấm ĐATN học kỳ X; Hội đồng …, vai trò Chủ tịch / Thư ký / Ủy viên; thời gian bảo vệ dự kiến; địa điểm; các thông báo tiếp theo do Chủ tịch, Thư ký triển khai. |
| 11 | Gán sinh viên vào Hội đồng / chuyển sang Hội đồng khác — `assignStudentsToCouncil`, `transferAssignments` | Sinh viên được gán / chuyển | [GPMS] Phân Hội đồng bảo vệ ĐATN | Đồ án "…" được phân vào Hội đồng …; thời gian bảo vệ dự kiến; địa điểm; lịch phản biện và ca bảo vệ sẽ thông báo sau. |
| 12 | Phân công GVPB (một SV / nhiều SV) — `ExaminerReviewServiceImpl` | GVPB được phân công | [GPMS] Phân công phản biện ĐATN | Được phân công phản biện SV … / N đồ án của Hội đồng …; nhờ đọc báo cáo, viết nhận xét phản biện, chấm Phiếu tóm tắt Rubric GVPB; nộp bản mềm trên hệ thống trong thời hạn phản biện, gửi bản cứng cho Thư ký theo hướng dẫn của Hội đồng. |
| 12 | như trên | Sinh viên | [GPMS] Thông báo phản biện ĐATN | Đồ án của bạn đã được phân công GVPB: … (Hội đồng …). |
| 13 | GVPB tạo / sửa lịch phản biện | Sinh viên | [GPMS] Thông báo phản biện ĐATN | Lịch phản biện với GVPB …: ngày, giờ, địa điểm. |
| 13 | Kết quả phản biện: Đạt | Sinh viên | như trên | Chúc mừng, đạt phản biện (điểm …), đủ điều kiện bảo vệ trước Hội đồng. |
| 13 | như trên | Chủ tịch, Thư ký Hội đồng | như trên | Sinh viên … đã đạt phản biện, cần xếp ca bảo vệ. |
| 13 | Kết quả phản biện: Không đạt / bị điều chỉnh chờ xét lại | Sinh viên | như trên | Chưa đạt yêu cầu phản biện, liên hệ GVPB / GVHD; hoặc kết quả đang được điều chỉnh, chờ xét lại. |
| 14 | Xếp / sửa ca bảo vệ cho 1 SV, tạo ca hàng loạt, đổi giờ ca, gỡ ca — `DefenseScheduleServiceImpl` | Sinh viên | [GPMS] Thông báo lịch bảo vệ ĐATN | Được xếp / đổi lịch bảo vệ: ca số, giờ, phòng, Hội đồng; hoặc lịch bị hủy, chờ xếp lại. |
| 14 | như trên | Thành viên Hội đồng | như trên | Tóm tắt: SV … được xếp / đổi lịch; hoặc đã tạo N ca cho M sinh viên; hoặc ca … đổi giờ. |
| 14 | Hội đồng đổi ngày bảo vệ / đổi phòng — `DefenseScheduleGuardServiceImpl` | Sinh viên | [GPMS] Thay đổi lịch bảo vệ ĐATN | Lịch dời sang …, tại …; hoặc phòng đổi sang …, thời gian giữ nguyên. |
| 14 | Hội đồng đổi ngày bảo vệ | Thành viên Hội đồng | như trên | Hội đồng … đổi ngày bảo vệ, N ca được dời theo ngày mới. |
| 15–16 | Hội đồng chốt điểm (bảo vệ xong) — `DefenseNotificationServiceImpl.notifyDefenseCompleted` | Sinh viên | [GPMS] Kết quả bảo vệ ĐATN | Đạt + điểm tổng kết; hoặc Không đạt (điểm TB Hội đồng dưới 5.5), phải làm đề tài khác lần sau. |
| 15–16 | như trên | GVHD, GV đồng hướng dẫn | như trên | Sinh viên … đã bảo vệ tại Hội đồng …, kết quả Đạt / Không đạt. |
| 17 | Hội đồng yêu cầu sửa / công bố hạn nộp lại | Sinh viên | [GPMS] Yêu cầu chỉnh sửa và nộp lại báo cáo ĐATN sau bảo vệ / [GPMS] Thông báo hạn nộp lại … | Nội dung cần sửa, hạn nộp, hồ sơ cần nộp (báo cáo đã sửa + bản giải trình), nơi nộp. |
| 17 | như trên | GVHD, GV đồng hướng dẫn | như trên | SV … được yêu cầu sửa, hạn nộp …; nhờ Thầy/Cô hỗ trợ SV nộp lại đúng hạn. |
| 17 | Nhắc hạn (còn 3 ngày / 1 ngày) | Sinh viên | [GPMS] Nhắc hạn nộp lại báo cáo ĐATN sau bảo vệ | Còn … đến hạn, trạng thái hiện tại, nơi nộp. |
| 17 | Sinh viên nộp bản sửa | Thư ký HĐ, GVHD, GV đồng hướng dẫn | [GPMS] Sinh viên đã nộp bản sửa báo cáo ĐATN sau bảo vệ | SV … đã nộp bản sửa, đang chờ duyệt; nhờ xem và duyệt trên hệ thống. |
| 17 | Bản sửa bị trả lại | Sinh viên | [GPMS] Bản sửa báo cáo ĐATN sau bảo vệ bị trả lại | Lý do, hạn nộp (còn bao lâu / đã hết hạn), nơi nộp lại. |
| 17 | như trên | GVHD, GV đồng hướng dẫn | như trên | Bản sửa của SV … bị trả lại, lý do, hạn nộp. |
| 17 | Bản sửa được duyệt | Sinh viên | [GPMS] Bản sửa báo cáo ĐATN sau bảo vệ đã được duyệt | Bản sửa đã được duyệt, đồ án đã hoàn thành. |
| 17 | như trên | GVHD, GV đồng hướng dẫn | như trên | Bản sửa của SV … đã được duyệt, đồ án hoàn thành. |
| 17 | Quá hạn nộp lại | Sinh viên | [GPMS] Quá hạn nộp lại báo cáo ĐATN sau bảo vệ | Hết hạn mà chưa nộp / chưa duyệt → Không đạt (đình chỉ); nếu mốc được gia hạn thì nộp lại; liên hệ Thư ký / GVHD. |
| 17 | như trên | GVHD, GV đồng hướng dẫn, TBM | như trên | SV … quá hạn nộp lại báo cáo sau bảo vệ. |

## Chưa làm (so với mẫu trong Workflow)
- Không có file đính kèm (quyết định thành lập Hội đồng, Rubric, phiếu chấm…): `MailFuncation` hiện chỉ gửi text thuần.
- Không có link trực tiếp tới màn hình FE: chưa có cấu hình URL FE; email hướng dẫn đăng nhập hệ thống GPMS.
- Không gửi email cho GVNX cũ / thành viên Hội đồng bị gỡ.
- Gmail SMTP giới hạn khoảng 500 email/ngày; vượt giới hạn thì email lỗi (chỉ ghi WARN).

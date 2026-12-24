# SmartLocker trên Vercel Hobby

Bản cloud đóng gói cùng mã Java và JSP của SmartLocker. Script prepare.py tạo bản sao ở target/cloud-build và chuyển các câu lệnh đặc thù SQL Server sang PostgreSQL. Bản gốc vẫn chạy bằng Docker Compose. Không dùng tệp .env của máy cá nhân cho Vercel.

## Đưa gói đã build lên mạng

Thư mục bàn giao SmartLocker-Vercel có thư mục con app chỉ gồm Dockerfile và smartlocker.war. Mở PowerShell trong thư mục app. Nếu dùng bản ZIP, giải nén trước rồi mở tại nơi có hai tệp đó. Các lệnh dưới đây dùng Node.js từ 22 và Vercel CLI. Chỉ chọn tài khoản cá nhân Hobby. Không thêm thẻ, không bật Pro hoặc tự động mua thêm hạn mức.

```powershell
npx.cmd --yes vercel@69.10.0 login
npx.cmd --yes vercel@69.10.0 deploy --prod
```

1. Đăng nhập trong trình duyệt. Khi CLI hỏi nơi triển khai, chọn nhóm Hobby. Tạo dự án mới với tên riêng của bạn, thư mục hiện tại là dấu chấm. Chọn Container nếu cần chọn framework. Giữ cổng mặc định 80. Lần đầu chưa có cơ sở dữ liệu nên trang gốc chỉ hiện trạng thái chờ. Không dùng thư mục mã nguồn hoặc đẩy tệp .env lên Vercel.
2. Mở dự án, chọn Storage và kết nối một PostgreSQL **trống** dùng gói miễn phí. Chỉ kết nối vào Production. Kiểm tra Settings → Environment Variables có DATABASE_URL. Nếu nhà cung cấp dùng tên khác, thêm biến DATABASE_URL tại đây với URL PostgreSQL có tên tài khoản, mật khẩu và tên cơ sở dữ liệu. Không gửi chuỗi này trong tin nhắn.
3. Trước lần chạy với cơ sở dữ liệu mới, thêm SMARTLOCKER_ADMIN_EMAIL và SMARTLOCKER_ADMIN_PASSWORD trên Production nếu cần tài khoản quản trị. Dùng mật khẩu riêng, từ 8 ký tự, không trùng mật khẩu thật. Đánh dấu mật khẩu là Sensitive. Không cấu hình khóa payOS thật cho bản thực hành.
4. Trong Deployments, chọn bản mới nhất và Redeploy để nhận biến môi trường. Nếu dùng CLI, chạy lại lệnh deploy ở trên trong chính thư mục app, giữ thư mục ẩn .vercel để chọn đúng dự án. Kiểm tra /smartlocker/login, tạo tài khoản thử và đăng nhập. Khi chưa có DATABASE_URL, địa chỉ gốc chỉ hiện trạng thái chờ kết nối. Khi đã có, ứng dụng tạo lược đồ, sinh tủ mẫu và lưu dữ liệu trên PostgreSQL.
5. Chatbot mặc định trả lời từ kho hướng dẫn. Chỉ bật SMARTLOCKER_FREE_AI=true nếu tài khoản có AI Gateway miễn phí, không có thanh toán tự động và bạn chấp nhận gửi câu hỏi cùng một đoạn hướng dẫn cho dịch vụ AI. Khi thiếu token OIDC hoặc không gọi được API, ứng dụng vẫn hiển thị hướng dẫn. Không đặt khóa tính phí.

## Build lại khi thay đổi mã

Chỉ cần mục này khi muốn đóng gói lại từ mã nguồn. Dùng Python 3.10+, Maven và JDK 21. Chạy trong thư mục có pom.xml.

```powershell
python deploy/vercel/prepare.py
mvn -f target/cloud-build/pom.xml -DskipTests package
Copy-Item -LiteralPath target/cloud-build/target/smartlocker.war -Destination target/cloud-upload/smartlocker.war -Force
Set-Location -LiteralPath target/cloud-upload
vercel deploy --dry
```

Chỉ tải Dockerfile và smartlocker.war trong target/cloud-upload. Chọn framework Container. Khi đã xác minh đúng dự án, đúng nhóm Hobby và không có tệp nhạy cảm, triển khai bằng `vercel deploy --prod` từ thư mục đó. Không nhập kho Git gốc làm thư mục triển khai.

## Khác biệt vận hành

- Dữ liệu, phiên đăng nhập, vé QR thuê nhanh, mã băm OTP và khóa Web Push nằm ở PostgreSQL riêng. Không sao chép các tài khoản, giao dịch hay đơn từ SQL Server. Tài nguyên có thể bị tạm ngưng khi hết hạn mức.
- Thời gian khởi động lần đầu có thể lâu hơn lần truy cập sau. Khi không có lưu lượng, Vercel có thể dừng instance. Các tác vụ định kỳ như nhắc giờ, tìm ngăn thay thế và đối soát có thể chậm khi dịch vụ ngủ. WebSocket gửi sự kiện trong từng instance, các trang được làm mới định kỳ khi đang mở để nhận thay đổi từ instance khác.
- Chế độ thanh toán mặc định là mô phỏng. Cần SMTP riêng nếu muốn gửi email. Tính năng Web Push phụ thuộc quyền thông báo và hỗ trợ của trình duyệt.
- Chỉ dùng cho mục đích học tập. Không dùng cho tủ vật lý hoặc thu tiền thật khi chưa đánh giá bảo mật, tính sẵn sàng và các tác vụ nền.


## Đối chiếu

- [Triển khai Dockerfile trên Vercel](https://vercel.com/docs/functions/runtimes/container)
- [Hạn mức Hobby](https://vercel.com/docs/plans/hobby)
- [Kết nối Neon PostgreSQL](https://vercel.com/marketplace/neon)
- [Hạn mức AI Gateway](https://vercel.com/docs/ai-gateway/pricing)

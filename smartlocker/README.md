# SmartLocker · Hướng dẫn chạy và trình diễn

SmartLocker là ứng dụng web tiếng Việt để tìm, thuê và quản lý ngăn tủ theo giờ. Khách hàng chọn ngăn trên sơ đồ vật lý, xem khung giờ trống, thanh toán và nhận mã mở tủ. Quản trị viên quản lý danh mục, theo dõi đơn thuê và doanh thu. Thao tác mở khóa vật lý được mô phỏng trong ứng dụng.

## Chạy từ mã nguồn

Cần JDK 17 hoặc 21, Maven 3.9 và Docker Compose v2. Trên Windows, khởi động Docker Desktop ở chế độ Linux containers. Các lệnh dưới đây chạy trong thư mục `smartlocker/` chứa `pom.xml` và `compose.yaml`.

1. Tạo tệp cấu hình cho lần chạy đầu bằng PowerShell.

   ```powershell
   Copy-Item .env.example .env
   ```

   Với macOS hoặc Linux, chạy `cp .env.example .env`.

2. Mở `.env` và đặt hai mật khẩu riêng. `SMARTLOCKER_DB_PASSWORD` là mật khẩu SQL Server, cần ít nhất 8 ký tự và có ít nhất 3 nhóm trong chữ hoa, chữ thường, số, ký tự đặc biệt. `SMARTLOCKER_ADMIN_PASSWORD` là mật khẩu quản trị ứng dụng, ít nhất 8 ký tự và tối đa 72 byte UTF-8. Giữ `SMARTLOCKER_PAYMENT_MODE=demo` để chạy thử thanh toán mô phỏng. Nếu cổng 8080 đã được sử dụng, đặt `SMARTLOCKER_HTTP_PORT=8081`.

3. Build WAR và khởi động dịch vụ.

   ```sh
   mvn clean package
   docker compose up -d
   docker compose ps -a
   ```

   Maven tạo `target/smartlocker.war`. Compose khởi động SQL Server, chạy `db-init` để tạo database rồi triển khai WAR lên Tomcat. Khi sẵn sàng, `db` ở trạng thái `healthy`, `db-init` thoát với mã 0 và `app` đang chạy. Có thể theo dõi Tomcat bằng `docker compose logs -f app`.

4. Mở ứng dụng theo cổng đã cấu hình. Khách hàng bấm **Đăng ký**. Quản trị viên dùng email `SMARTLOCKER_ADMIN_EMAIL` và mật khẩu đã đặt ở bước 2. Mặc định email quản trị là `admin@smartlocker.local`. Tài khoản này được tạo khi ứng dụng khởi động lần đầu với database mới. [Mở cổng 8080](http://localhost:8080/smartlocker/) · [Mở cổng 8081](http://localhost:8081/smartlocker/)

## Kịch bản trình diễn

| Bước | Thao tác | Kết quả cần thấy |
| --- | --- | --- |
| 1. Tìm tủ | Đăng nhập khách hàng, chọn khu vực, lọc kích cỡ hoặc tick **Tủ trống** rồi bấm **Tìm**. | Sơ đồ hiển thị một cụm 6 × 3 × 1. Có địa chỉ, liên kết Google Maps và nút chuyển cụm khi khu vực có nhiều cụm. |
| 2. Đặt trước | Chọn **Đặt trước**, nhập ngày, giờ và phút. Chọn ngăn tủ rồi chọn khung giờ còn trống và thời lượng từ 10 đến 720 phút. | Màn hình xác nhận hiển thị mã tủ, kích cỡ, địa chỉ, thời gian, đơn giá, tổng tiền và mức phí quá hạn. |
| 3. Thuê và mở tủ | Để thử ngay, chọn **Thuê ngay**, xác nhận thanh toán mô phỏng và lưu PIN hoặc QR vừa được cấp. Mở **Đơn của tôi**. | Có thể mở tủ trong thời gian cho phép, theo dõi đơn và nhập PIN để trả tủ. Khi trả trễ hơn 15 phút, phí tính từ giờ hết hạn, làm tròn lên theo giờ. |
| 4. Quản lý tủ | Đăng nhập quản trị viên, vào **Quản lý tủ**, lọc danh sách rồi bấm **Thêm tủ** hoặc bấm ID để sửa. | ID do SQL Server tự tăng từ 100. Sau khi lưu, bộ lọc và trang được khôi phục. Danh sách có tối đa 15 tủ/trang. |
| 5. Xem đơn và doanh thu | Mở **Đơn thuê** để xem chi tiết, rồi vào **Tổng quan** và lọc theo ngày. | Quản trị viên xem được đơn, nhật ký thao tác và số liệu doanh thu. |

Để thử hộp thoại xóa, chọn một hoặc nhiều tủ rồi bấm **Xóa**. Hộp thoại liệt kê số lượng và mã tủ. Bấm **Hủy** để quay lại. Khi xác nhận xóa, ứng dụng ẩn tủ khỏi danh mục và giữ lịch sử thuê.

## Màn hình cảm ứng và thuê nhanh

Mở [màn hình tủ](http://localhost:8081/smartlocker/terminal) trên máy mô phỏng. Đổi cổng nếu cần. Với thiết bị công cộng, dùng trình duyệt riêng, không đăng nhập tài khoản cá nhân hoặc quản trị.

1. **Thuê ngay.** Chọn ngăn trống, nhập 10–720 phút rồi bấm **Tạo QR thuê nhanh**. Dùng camera điện thoại quét mã, bấm **Tiếp tục** và kiểm tra thông tin. Mã chuyển tiếp dùng một lần, có hạn 3 phút kể từ lúc tạo. Ngăn chỉ được giữ khi tạo giao dịch, hệ thống kiểm tra lại lịch và giá tại bước này.
2. **Thanh toán.** Nếu điện thoại đã đăng nhập, đơn thuộc tài khoản đó. Khách vãng lai không phải đăng ký. Hãy sao chép liên kết quản lý riêng trước khi rời trang thanh toán. Ai có liên kết này cũng có thể lấy mã mở tủ trong thời gian thuê. Không chia sẻ hoặc lưu liên kết trên máy công cộng. VietQR thanh toán và QR mở tủ có mục đích khác nhau.
3. **Mở cửa.** Chọn ngăn đã thuê, bấm **Mở tủ** và nhập PIN hoặc đưa QR đã lưu trước camera của tủ. **Quét QR mở tủ** trên sơ đồ cho phép tìm đúng ngăn tự động. Chạm vào ngăn đang mở để đóng cửa và tiếp tục thuê.
4. **Quên PIN.** Trong chi tiết đơn, bấm **Lấy OTP**. Mã 6 số thay cho PIN trong một lần xác thực, tối đa 3 phút. Lấy mã mới sẽ thay mã tạm trước đó. PIN gốc vẫn dùng được. Nên nhớ PIN nếu định cất cả điện thoại trong ngăn.
5. **Gia hạn.** Chọn ngăn, xác thực, chọn số giờ còn trống rồi thanh toán qua payOS. Kiểm tra hạn trả mới sau khi giao dịch được xác nhận.
6. **Trả tại tủ.** Chọn **Trả tủ**, xác thực và thanh toán phí quá hạn nếu có. Lấy hết đồ khi cửa mở, chạm ngăn và xác nhận đóng cửa để kết thúc đơn. Nếu đã thanh toán nhưng đóng màn hình trước khi cửa mở, chọn lại **Trả tủ** và xác thực lại. Không chuyển tiền lần thứ hai.

### Thử trên một máy hoặc điện thoại

Với địa chỉ localhost, bấm **Mở trên máy này để thử** dưới QR. Để thử như khách vãng lai, sao chép đường dẫn đó sang một cửa sổ riêng tư chưa đăng nhập. Khi cấu hình payOS thật, thao tác chuyển tiền trong ứng dụng ngân hàng sẽ phát sinh giao dịch thật.

Mặc định Compose chỉ lắng nghe ở `127.0.0.1`. Điện thoại khác không truy cập được localhost của máy tính. Khi đã có địa chỉ HTTPS chuyển tiếp đến ứng dụng, đặt `SMARTLOCKER_PUBLIC_URL` thành địa chỉ đầy đủ có đuôi `/smartlocker` trong phiên PowerShell và tạo lại riêng dịch vụ app. Có thể dùng `SMARTLOCKER_BIND` để chọn địa chỉ mạng của máy chủ trong môi trường thử cô lập. Tránh công khai màn hình mô phỏng và các liên kết riêng trên mạng không tin cậy.

QR chuyển tiếp và OTP tạm được giữ trong bộ nhớ của một phiên bản ứng dụng. Sau khi khởi động lại, hãy tạo lại các mã tạm. Liên kết quản lý đơn dùng khóa riêng, tách biệt với QR chuyển tiếp. Mỗi lượt thuê vãng lai dùng một bản ghi khách nội bộ không đăng nhập bằng mật khẩu để giữ liên kết đơn và thanh toán.

## Nhắc giờ, đổi ngăn và hỗ trợ

- Vào **Đơn của tôi → Chi tiết → Nhắc giờ trả tủ**. Chọn email hoặc thông báo trình duyệt, hoặc bật cả hai. Mỗi đơn hỗ trợ một địa chỉ email và một trình duyệt. Khách vãng lai nhập email riêng. Khi đã bật, bạn vẫn nhận tin sau khi đóng trang. Hãy tắt thông báo trước khi rời thiết bị dùng chung.
- Hệ thống kiểm tra khoảng 20 giây một lần. Mỗi kênh nhận một tin ở mốc 30 phút và một tin ở mốc 10 phút trước hạn. Đơn ngắn hoặc đăng ký muộn chỉ nhận mốc gần nhất còn phù hợp trong thời gian thuê. Gia hạn sẽ tính lại lịch nhắc. Hệ thống dừng nhắc sau khi kết thúc đơn.
- Để gửi thư, cấu hình nhóm biến `SMARTLOCKER_SMTP_*` và `SMARTLOCKER_MAIL_FROM` trong môi trường chạy theo `.env.example`. Mặc định dùng STARTTLS cổng 587. Nếu chưa cấu hình, nút bật email được thay bằng thông báo hướng dẫn. Có thể cập nhật biến môi trường bằng `docker compose up -d --no-deps --force-recreate app`.
- Web Push yêu cầu quyền thông báo trên trình duyệt hỗ trợ và HTTPS hoặc localhost. Truy cập địa chỉ IP qua HTTP trên Wi-Fi vẫn dùng được các chức năng khác. Đặt `SMARTLOCKER_PUSH_CONTACT` thành địa chỉ liên hệ dạng `mailto:...` khi triển khai. Giữ volume `push-keys` để bảo toàn khóa VAPID. Nếu đổi khóa cần đăng ký lại trên thiết bị.
- Khi đến giờ nhận tủ mà khách trước chưa trả, hệ thống tìm ngăn cùng loại trong cùng cụm, không bảo trì, không bị giữ để thanh toán và còn trống đến hết đơn. Mã mở tủ, giá và thời gian giữ nguyên. Nếu chưa có ngăn, hệ thống kiểm tra lại sau khoảng 15 giây. Xem trạng thái trong chi tiết đơn. Không tự động hoàn tiền hoặc bù giờ.
- Chọn **Báo sự cố** trong chi tiết đơn hoặc vào **Hỗ trợ** để gửi câu hỏi. Quản trị viên vào **Hỗ trợ** để lọc theo trạng thái, tiếp nhận và trả lời. Hai bên có thể đóng yêu cầu. Nội dung trao đổi cập nhật qua WebSocket. Không đưa mã mở tủ hoặc thông tin thẻ vào yêu cầu.

## Trợ lý hỏi đáp từ tài liệu

Mở **Hỏi đáp** ở góc dưới trang đăng nhập hoặc trang quản lý. Thử hỏi “Thuê nhanh không cần tài khoản?” hoặc “Phí trả trễ tính thế nào?”. Bấm **Nguồn** để đối chiếu đoạn hướng dẫn. Cửa sổ trò chuyện chỉ giữ các lượt hỏi trên trang đang mở. Mỗi câu được xử lý độc lập. Khách cần hỗ trợ trực tiếp có thể chọn **Liên hệ hỗ trợ**.

- `docker compose up -d` chạy thêm dịch vụ `assistant`. Lần đầu cần Internet để tải image llama.cpp và mô hình Qwen3 1.7B khoảng 1,36 GB. Docker lưu mô hình trong volume `chat-model`. Dịch vụ chỉ được gọi trong mạng Compose, không cần API key. Không cần cài thêm Ollama.
- Nếu app đang chạy với bản WAR cũ, chạy `mvn package`, `docker compose up -d assistant`, sau đó `docker compose up -d --no-deps --force-recreate app`. Kiểm tra bằng `docker compose ps` và `docker compose logs --tail 10 assistant`.
- Kho tri thức ở `src/main/resources/chat/guide.json` gồm các đoạn biên soạn từ User Guide và README. Sau khi sửa hướng dẫn, cập nhật JSON, chạy `mvn test` và build lại WAR. Việc sửa Word không tự cập nhật kho tri thức. Các mục 4.x chỉ dành cho admin.
- `GuideIndex` xếp hạng theo từ và cụm từ tiếng Việt. `ChatService` ghép đoạn liên quan vào yêu cầu gửi tới llama.cpp. Khi AI bận, chưa khởi động, hết thời gian chờ hoặc câu trả lời không đạt kiểm tra, ứng dụng hiển thị trực tiếp đoạn hướng dẫn. Nếu thiếu nguồn phù hợp, trợ lý đề nghị hỏi lại.
- Trợ lý chưa đọc đơn cá nhân, gửi yêu cầu hỗ trợ thay khách hoặc điều khiển tủ. Khi chạy WAR riêng ngoài Compose, có thể cấu hình `SMARTLOCKER_CHAT_URL` trỏ đến máy chủ llama.cpp nội bộ. Nếu để trống, ứng dụng dùng chế độ tra cứu tài liệu.

## Dữ liệu ban đầu

Với database mới và `SMARTLOCKER_SEED_DEMO=true`, ứng dụng tạo 2 khu vực tại Quy Nhơn, 3 cụm với 32 ngăn. Hai bố cục là **4S + 4M + 2L** và **6S + 3M + 2L**. Một ngăn S chiếm 1 đơn vị chiều ngang, M chiếm 2 và L chiếm 3. Đơn giá mẫu tính bằng đồng/giờ.

| Kích cỡ | Giá thuê | Phí quá hạn |
| --- | ---: | ---: |
| S | 10.000 | 15.000 |
| M | 15.000 | 20.000 |
| L | 22.000 | 30.000 |

Volume `sql-data` lưu dữ liệu qua các lần dừng và khởi động. Chạy `docker compose down` để dừng hệ thống mà vẫn giữ volume. Khi chỉ cập nhật ứng dụng, chạy hai lệnh sau trên hệ thống đang hoạt động.

```sh
mvn package
docker compose up -d --no-deps --force-recreate app
```

Lược đồ hiện tại đã khai báo `IDENTITY(100,1)` cho ID tủ. Với database cũ cần đánh lại ID, script chuyển đổi cập nhật cả tham chiếu của đơn thuê và giao dịch ngân hàng. Sao lưu database và dừng `app` trước khi chạy script thủ công trên database cần chuyển. [Script chuyển đổi ID](database/migrate-locker-ids-to-100.sql)

## Thanh toán ngân hàng qua payOS

Chế độ `demo` là mặc định để chấm và trình diễn. Để thu tiền qua VietQR, đặt `SMARTLOCKER_PAYMENT_MODE=payos` và điền `PAYOS_CLIENT_ID`, `PAYOS_API_KEY`, `PAYOS_CHECKSUM_KEY` của kênh thanh toán vào `.env`, sau đó tạo lại riêng `app`. Khi cần quét QR mở tủ từ thiết bị khác, đặt `SMARTLOCKER_PUBLIC_URL` thành URL mà thiết bị đó truy cập được, gồm cả `/smartlocker`.

Trang thanh toán hiển thị số tiền, mã giao dịch và tự kiểm tra kết quả. Với đơn đã thanh toán qua ngân hàng, mở **Đơn của tôi** rồi chọn **Chi tiết** để thanh toán tiếp. Mỗi khoản có một mã giao dịch riêng.

| Khoản thu | Thao tác | Sau khi payOS xác nhận đủ tiền |
|---|---|---|
| Tiền thuê | Chọn ngăn, thời lượng và tạo VietQR. | Cấp đơn, PIN và QR mở tủ. |
| Gia hạn | Chọn số giờ thêm khi còn ít nhất một phút để thanh toán. Tổng thời lượng tối đa 12 giờ. | Cập nhật giờ kết thúc và thời hạn mã mở trên chính đơn đó nếu vẫn còn hạn và không trùng lịch. |
| Phí quá hạn | Sau 15 phút miễn phí, kiểm tra số tiền, lấy đồ, nhập PIN và chọn trả phí qua VietQR. | Ghi phí, kết thúc đơn, thu hồi mã mở và trả ngăn về trạng thái trống. Trả đúng hạn hoặc trong 15 phút đầu chỉ cần PIN. |

Nếu đóng trang, mở lại giao dịch trong **Đơn của tôi**. Mã bổ sung có hiệu lực tối đa 10 phút, mã gia hạn hết hiệu lực chậm nhất vào giờ kết thúc hiện tại. Trong thời gian mã còn hiệu lực, phí trễ được giữ theo báo giá lúc xác nhận PIN.

Nếu đã chuyển tiền, chọn **Kiểm tra giao dịch** trước khi thử lại. Khi số tiền nhận được sai lệch hoặc giao dịch không thể áp dụng vào đơn, quản trị viên kiểm tra mục **Giao dịch ngân hàng cần đối soát**. Trong lúc đối soát tiền gia hạn, khách vẫn trả được tủ theo hạn cũ. Không chuyển thêm tiền cho cùng yêu cầu. Quản trị viên xử lý riêng việc hủy đơn và hoàn tiền ngân hàng. Ứng dụng chưa tích hợp dịch vụ chi hộ.

Khi chạy phiên bản này lần đầu, Spring bổ sung `purpose` và `target_booking_id` vào `BankPayments`. Các dòng cũ mặc định là `RENTAL`. Hai loại mới là `EXTENSION` và `OVERDUE`. Báo cáo doanh thu vẫn tính từ `Payments`, không cộng thêm số tiền ở `BankPayments`. Đơn tạo ở chế độ mô phỏng vẫn sử dụng luồng mô phỏng.

## Eclipse và Tomcat cài riêng

- **Eclipse** — nhập thư mục `smartlocker/` qua **File → Import → Maven → Existing Maven Projects**. Có thể build bằng Maven với goal `clean package`.
- **Tomcat cài riêng** — chạy script tạo database trên SQL Server, bật TCP/IP và cấp quyền tạo bảng/chỉ mục cho tài khoản ứng dụng. Đặt `SMARTLOCKER_DB_URL`, `SMARTLOCKER_DB_USER`, `SMARTLOCKER_DB_PASSWORD` cùng các biến quản trị trong môi trường của tiến trình Tomcat. Sao chép WAR vào `webapps/smartlocker.war` của Tomcat 10.1 và mở `/smartlocker/`. [Script tạo database](database/create-database.sql)

## Cấu trúc dự án

| Đường dẫn | Nội dung |
| --- | --- |
| [pom.xml](pom.xml) | Maven, Java 17, Spring Boot 3.5, Spring MVC, Spring Security, Spring JDBC, JSP/JSTL và ZXing. |
| [compose.yaml](compose.yaml) | SQL Server 2022, khởi tạo database và Tomcat 10.1 chạy JDK 21. |
| [src/main/java/vn/smartlocker](src/main/java/vn/smartlocker) | Controller, nghiệp vụ, truy cập dữ liệu, phân quyền và tạo dữ liệu mẫu. |
| [src/main/webapp/WEB-INF](src/main/webapp/WEB-INF) | Màn hình JSP và các thẻ giao diện dùng chung. |
| [src/main/resources/static](src/main/resources/static) | Bootstrap, CSS và JavaScript của ứng dụng. |
| [src/main/resources/schema.sql](src/main/resources/schema.sql) | Bảng, chỉ mục và các ràng buộc SQL Server. |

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

Chế độ `demo` là mặc định để chấm và trình diễn. Để dùng VietQR cho tiền thuê ban đầu, đặt `SMARTLOCKER_PAYMENT_MODE=payos` và điền `PAYOS_CLIENT_ID`, `PAYOS_API_KEY`, `PAYOS_CHECKSUM_KEY` của kênh thanh toán vào `.env`, sau đó tạo lại riêng `app`. Khi cần quét QR mở tủ từ thiết bị khác, đặt `SMARTLOCKER_PUBLIC_URL` thành URL mà thiết bị đó truy cập được, gồm cả `/smartlocker`.

Trang thanh toán hiển thị số tiền, mã giao dịch và tự kiểm tra kết quả. Giao dịch cần đối soát xuất hiện trong phần quản trị. Với đơn đã trả qua ngân hàng, quản trị viên xử lý riêng các khoản gia hạn, hoàn tiền và phí trễ.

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

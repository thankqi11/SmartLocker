# SmartLocker

Đồ án ứng dụng web quản lý tủ khóa tự động. Khách hàng chọn ngăn S, M hoặc L trên sơ đồ tủ, đặt theo giờ và mở tủ bằng PIN hoặc QR. Quản trị viên quản lý ngăn tủ, đơn thuê và doanh thu. Chế độ mặc định mô phỏng thanh toán và thao tác mở khóa để có thể trình diễn trên localhost.

## Chạy bản nộp

Cần JDK 17 hoặc 21, Maven 3.9 và Docker Compose v2. Từ terminal, tải mã nguồn và vào thư mục ứng dụng.

```sh
git clone https://github.com/thankqi11/SmartLocker.git
cd SmartLocker/smartlocker
```

1. Sao chép `.env.example` thành `.env` bằng `Copy-Item .env.example .env` trên PowerShell hoặc `cp .env.example .env` trên macOS/Linux.
2. Điền `SMARTLOCKER_DB_PASSWORD` và `SMARTLOCKER_ADMIN_PASSWORD`. Giữ `SMARTLOCKER_PAYMENT_MODE=demo` để trình diễn.
3. Chạy `mvn clean package`, sau đó `docker compose up -d`. Khi Tomcat sẵn sàng, mở [SmartLocker trên localhost](http://localhost:8080/smartlocker/).

Lần chạy đầu với dữ liệu mẫu tạo **2 khu vực, 3 cụm và 32 ngăn tủ**. Dùng **Đăng ký** để trải nghiệm phía khách hàng. Dùng email quản trị trong `.env` để xem phần quản lý. [Hướng dẫn chi tiết và kịch bản trình diễn](smartlocker/README.md)

## Thành phần chính

| Thành phần | Công nghệ |
| --- | --- |
| Ứng dụng web | Java 17, Spring Boot 3.5, Spring MVC, Spring Security |
| Giao diện | JSP/JSTL, Bootstrap 5, CSS, JavaScript |
| Lưu trữ và triển khai | Spring JDBC, SQL Server 2022, Tomcat 10.1, Docker Compose |

[Mã nguồn ứng dụng](smartlocker/src/main) · [Cấu hình dịch vụ](smartlocker/compose.yaml) · [Lược đồ dữ liệu](smartlocker/src/main/resources/schema.sql)

# SmartLocker · 52 ca Selenium WebDriver và TestNG

## Chạy trên Eclipse

1. Mở Docker Desktop ở chế độ Linux containers. Máy cần có Chrome, JDK 21, Eclipse có Maven (m2e) và quyền chạy Docker Compose. Lần đầu cần mạng để tải phần còn thiếu của Maven, ChromeDriver và ảnh Docker.
2. Nếu dùng bản ZIP, giải nén cả thư mục. Trong Eclipse chọn **File → Import → Maven → Existing Maven Projects**. Trỏ đến **smartlocker-testng** chứa `pom.xml` và `testng.xml`, chọn **Finish**. Dự án kiểm thử này đứng riêng với dự án web.
3. Chọn JDK 21 cho dự án và cho cấu hình chạy. Chờ Maven tải thư viện. Nếu có dấu lỗi thư viện, nhấn chuột phải vào dự án, chọn **Maven → Update Project** và chờ Eclipse biên dịch xong.
4. Nhấn chuột phải vào **testng.xml → Run As → TestNG Suite**. Xem từng ca trong cửa sổ **TestNG** và **Console**. Bấm vào một ca lỗi để xem thông báo và dòng mã. Tên phương thức bắt đầu bằng mã trong báo cáo, ví dụ `TC02_SaiEmailVaMatKhau`.
5. Nếu thiếu menu TestNG, mở **src/test/java → vn.smartlocker.tests → RunSuite.java → Run As → Java Application**. Cách này cũng chạy đúng bộ TestNG và hiển thị từng kết quả ở Console. Muốn có cửa sổ TestNG, cài **TestNG for Eclipse** trong Eclipse Marketplace rồi khởi động lại Eclipse.

Cả hai cách đều cần thư mục làm việc là thư mục chứa `testng.xml`. Nếu cần, đặt lại **Run Configurations → Arguments → Working directory**. Muốn xem Chrome thao tác, thêm `-DshowBrowser=true` tại **VM arguments**. Mặc định Chrome chạy ẩn. Một số ca mở nhiều phiên Chrome cùng lúc. Hãy để chương trình chạy hết để tự dọn môi trường.

## Đọc kết quả

| Kết quả | Ý nghĩa |
|---|---|
| PASS | Các điều kiện kiểm tra của phương thức đã đạt. |
| FAIL | Có điều kiện sai hoặc ngoại lệ. Xem thông báo, dòng mã và ảnh nếu có. |
| SKIP | Ca chưa được xác nhận vì thiếu điều kiện hoặc có lỗi cấu hình. Kiểm tra ca tiên quyết và phần Configuration Failures. |

- Chọn dự án và nhấn **F5** để hiện các tệp mới. Dòng “Minh chứng” trong Console ghi đường dẫn chính xác tới `target/smartlocker-testng-…/minh-chung` của lượt chạy.
- `results.tsv` có một dòng cho mỗi phương thức, ghi trạng thái TestNG, thời gian tính bằng mili giây và mục tiêu. Mở bằng Eclipse hoặc Excel với bảng mã UTF-8, phân tách bằng tab. `probes.txt` chứa các giá trị đã đối chiếu trên trang thử. Khi một ca thất bại, chương trình cố chụp cửa sổ chính thành `TCxx-FAIL.png`.
- Khi đủ 52 ca PASS, chương trình chạy thêm `fixture/verify.sql` và lưu `sql-results.txt`. Kiểm tra dòng **SQL cuối đợt: PASS** cùng số lỗi cấu hình. Lỗi đối chiếu cuối đợt là lỗi cấu hình của TestNG.
- Với **RunSuite.java**, mở `test-output/emailable-report.html` để xem bảng tổng hợp hoặc `test-output/index.html` để duyệt chi tiết. Kết quả XML nằm ở `test-output/testng-results.xml`. Lần chạy tiếp theo có thể ghi lại các tệp này. Với plugin Eclipse, vị trí báo cáo tùy cấu hình plugin.
- Cũng có thể chạy `mvn test` tại thư mục dự án kiểm thử. Xem báo cáo trong `target/surefire-reports`. Sao chép minh chứng muốn giữ trước khi chạy `mvn clean`.

## Đối chiếu mã nguồn với báo cáo

Trong **SmartLockerTest.java**, dùng **Ctrl+F** tìm mã có dấu gạch dưới, ví dụ `TC31_`. Tham số `description` là mục tiêu. `priority` chỉ thứ tự, còn `dependsOnMethods` chỉ ca cần đạt trước. Chạy toàn bộ `testng.xml` để tạo đúng dữ liệu và thực hiện đối chiếu SQL cuối đợt. Không bật chế độ chạy song song.

- TC01 đăng ký khách 1003 rồi nạp 8 đơn gốc. TC17 thêm ngăn B-12. TC07–TC10 sử dụng chung một đơn. TC29 và TC30 giữ phiên đặt thành công để thử gửi lại yêu cầu. TC46–TC49 dùng chung một đơn A-13. TC36 gộp cả hai mốc thời gian và thao tác thu hồi vào một phương thức.
- **Browser.java** chứa các thao tác WebDriver, hàm so sánh và chụp ảnh. **CaseResults.java** nhận sự kiện từ TestNG. **TestEnvironment.java** quản lý Docker Compose, tệp WAR thử và truy vấn SQL.
- **fixture/TestStand.java** chỉ được biên dịch vào bản sao WAR. Trang thử gọi hàm nghiệp vụ và truy vấn cố định dưới quyền quản trị. Các ca ngân hàng dùng payOS mô phỏng trên máy cục bộ. Không quét mã QR để chuyển tiền. Giờ ứng dụng thử được cố định để có thể chạy lại các ca đặt trước và quá hạn.

## Ứng dụng dùng để kiểm thử

Bộ nộp có sẵn `fixture/app/smartlocker.war` và `fixture/app/create-database.sql`. Trong cây mã nguồn, khi không có hai tệp này, chương trình dùng `../target/smartlocker.war` và `../database/create-database.sql`. Để thử phiên bản mới, đóng gói ứng dụng bằng Maven rồi chỉ định `-Dsmartlocker.war=...` và `-Dsmartlocker.schema=...` trong VM arguments. Hai tham số này được ưu tiên trước bản kèm theo.

Mỗi lượt tạo một Docker Compose project riêng, chỉ mở cổng ngẫu nhiên trên 127.0.0.1 và dùng SQL Server tạm. Bộ kiểm thử tự sinh mật khẩu, không cần sửa .env hay khởi động dịch vụ SmartLocker thật. Không triển khai tệp isolated.war ra ngoài môi trường kiểm thử.

Nếu thiếu lệnh Docker, thêm đường dẫn đầy đủ tới tệp thực thi bằng `-Ddocker.bin=...`. Nếu Selenium Manager không tải được trình điều khiển, đặt `-Dwebdriver.chrome.driver=...` trỏ tới ChromeDriver tương thích với Chrome trên máy. Khi chạy lại sau lỗi, xem lỗi đầu tiên trong Console, nhất là lỗi setUp nếu tất cả ca bị SKIP.

<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Thanh toán VietQR" section="find">
    <div class="narrow">
        <a class="back" href="${ctx}/rentals">Đơn của tôi</a>
        <div class="page-head"><h1>Thanh toán VietQR</h1></div>
        <section class="panel card-pad">
            <c:if test="${not empty payment.targetBooking()}">
                <h2>${payment.purpose().label()} · Đơn #${payment.targetBooking()}</h2>
                <c:if test="${payment.pending()}">
                    <c:choose>
                        <c:when test="${payment.purpose().name() eq 'EXTENSION'}">
                            <p>Gia hạn thêm ${payment.hours()} giờ. Giờ kết thúc chỉ thay đổi sau khi xác nhận thanh toán.</p>
                        </c:when>
                        <c:otherwise><p>Sau khi thanh toán, kiểm tra chi tiết đơn. Nếu yêu cầu trả tại tủ, hãy lấy đồ và xác nhận đóng cửa trên màn hình tủ.</p></c:otherwise>
                    </c:choose>
                </c:if>
            </c:if>
            <div class="receipt-total"><strong>Số tiền chuyển</strong><strong><ui:money value="${paymentAmount}"/></strong></div>
            <p class="muted">Mã giao dịch ${payment.code()}</p>
            <c:choose>
                <c:when test="${qrActive}">
                    <section class="payment-qr" aria-labelledby="bank-qr-title">
                        <img src="data:image/png;base64,${bankQrImage}" width="224" height="224"
                             alt="Mã VietQR để thanh toán ${payment.purpose().label()}">
                        <div>
                            <h2 id="bank-qr-title">Quét bằng ứng dụng ngân hàng</h2>
                            <p>Trên cùng điện thoại, lưu ảnh VietQR rồi chọn ảnh trong ứng dụng ngân hàng. Kiểm tra số tiền trước khi chuyển.</p>
                            <p class="muted">Mã có hiệu lực đến ${expiresTime}.</p>
                        </div>
                    </section>
                </c:when>
                <c:when test="${payment.pending()}">
                    <p class="message warning" data-notification="warning">QR đã hết giờ. Nếu bạn đã chuyển tiền, hãy kiểm tra kết quả giao dịch.</p>
                </c:when>
                <c:when test="${payment.state() eq 'REVIEW'}">
                    <p class="message warning" data-notification="warning">Giao dịch cần đối soát. Hãy gửi mã giao dịch trên trang này cho quản trị viên.</p>
                </c:when>
                <c:otherwise>
                    <p class="message warning" data-notification="warning">Yêu cầu thanh toán đã đóng.</p>
                </c:otherwise>
            </c:choose>
            <c:if test="${payment.pending()}">
                <p class="muted" role="status" data-payment-message>Đang chờ payOS xác nhận giao dịch.</p>
                <form method="post" action="${ctx}/payments/${payment.code()}/check"
                      data-payment-status="${ctx}/payments/${payment.code()}/status">
                    <ui:csrf/>
                    <button class="button primary full" type="submit">Kiểm tra giao dịch</button>
                </form>
            </c:if>
            <c:if test="${not empty payment.targetBooking()}">
                <a class="button secondary full mt-3" href="${ctx}/rentals/${payment.targetBooking()}">Xem đơn #${payment.targetBooking()}</a>
            </c:if>
            <a class="button secondary full mt-3" href="${ctx}/support?booking=${payment.targetBooking()}">Hỗ trợ thanh toán</a>
        </section>
    </div>
</ui:layout>

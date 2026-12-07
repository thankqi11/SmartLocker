<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Thanh toán VietQR" section="find">
    <div class="narrow">
        <a class="back" href="${ctx}/rentals">Đơn của tôi</a>
        <div class="page-head"><h1>Thanh toán VietQR</h1></div>
        <section class="panel card-pad">
            <div class="receipt-total"><strong>Số tiền chuyển</strong><strong><ui:money value="${paymentAmount}"/></strong></div>
            <p class="muted">Mã giao dịch ${payment.code()}</p>
            <c:choose>
                <c:when test="${qrActive}">
                    <section class="payment-qr" aria-labelledby="bank-qr-title">
                        <img src="data:image/png;base64,${bankQrImage}" width="224" height="224"
                             alt="Mã VietQR để thanh toán tiền thuê">
                        <div>
                            <h2 id="bank-qr-title">Quét bằng ứng dụng ngân hàng</h2>
                            <p>Kiểm tra số tiền đã điền sẵn và xác nhận chuyển khoản trong ứng dụng ngân hàng.</p>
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
        </section>
    </div>
</ui:layout>

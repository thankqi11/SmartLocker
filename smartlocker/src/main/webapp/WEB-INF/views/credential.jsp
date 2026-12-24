<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Đặt tủ thành công" section="rentals">
    <section class="narrow panel card-pad credential-card">
        <span class="status available" data-credential-door="${booking.lockerId()}">Đã thanh toán</span>
        <h1>Đặt tủ thành công</h1>
        <p>Tủ <strong data-current-door="${booking.id()}"><c:out value="${booking.locker()}"/></strong> · <c:out value="${booking.area()}"/></p>
        <p id="credential-notice" aria-live="polite"></p>
        <%@ include file="parts/code.jspf" %>
        <p class="muted">Lưu PIN và QR trước khi rời trang. Nếu quên PIN, bạn có thể lấy OTP trong chi tiết đơn.</p>
        <a class="button secondary full mb-2" href="${ctx}/rentals/${booking.id()}/alerts">Nhắc giờ trả tủ</a>
        <a class="button primary full" href="${ctx}/rentals/${booking.id()}">Xem chi tiết đơn thuê</a>
    </section>
</ui:layout>

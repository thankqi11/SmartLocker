<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Đặt tủ thành công" section="rentals">
    <section class="narrow panel card-pad credential-card">
        <span class="status available">Đã thanh toán</span>
        <h1>Đặt tủ thành công</h1>
        <p>Tủ <strong><c:out value="${booking.locker()}"/></strong> · <c:out value="${booking.area()}"/></p>
        <%@ include file="parts/code.jspf" %>
        <p class="muted">Hãy lưu PIN và QR. Màn hình này chỉ hiển thị mã một lần.</p>
        <a class="button primary full" href="${ctx}/rentals/${booking.id()}">Xem chi tiết đơn thuê</a>
    </section>
</ui:layout>

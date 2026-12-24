<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Đơn của tôi" section="rentals">
    <div class="page-head">
        <div><h1>Đơn của tôi</h1><p class="muted">Theo dõi phiên thuê hiện tại và lịch sử đặt tủ.</p></div>
        <c:if test="${not viewer.guest()}"><a class="button primary" href="${ctx}/">Tìm tủ</a></c:if>
    </div>
    <nav class="tabs" aria-label="Lọc đơn thuê">
        <a class="${filter eq 'all' ? 'selected' : ''}" href="${ctx}/rentals">Tất cả</a>
        <a class="${filter eq 'current' ? 'selected' : ''}" href="${ctx}/rentals?filter=current">Đang hiệu lực</a>
        <a class="${filter eq 'history' ? 'selected' : ''}" href="${ctx}/rentals?filter=history">Lịch sử</a>
    </nav>
    <c:if test="${not empty bankPayments}">
        <section class="panel card-pad mb-3">
            <h2>Thanh toán ngân hàng</h2>
            <ul class="activity">
                <c:forEach var="payment" items="${bankPayments}">
                    <li><span>${payment.purpose().label()}<c:if test="${not empty payment.targetBooking()}"> · Đơn #${payment.targetBooking()}</c:if>
                        · ${amountFormat.display(payment.amount())} · ${payment.pending() ? 'Chờ xác nhận' : 'Cần đối soát'}</span>
                        <a class="button secondary" href="${ctx}/payments/${payment.code()}">Xem giao dịch</a></li>
                </c:forEach>
            </ul>
        </section>
    </c:if>
    <section class="panel rental-list">
        <c:choose>
            <c:when test="${empty bookings}"><div class="empty">Chưa có đơn thuê trong mục này.</div></c:when>
            <c:otherwise>
                <c:forEach var="booking" items="${bookings}">
                    <c:set var="bookingId" value="${booking.id()}"/>
                    <c:set var="rentalStatus" value="${rentalStatuses[bookingId]}"/>
                    <article class="order-row">
                        <span class="door" aria-hidden="true"><i></i></span>
                        <div class="order-title">
                            <h2>Tủ <c:out value="${booking.locker()}"/> <span class="subtle">· Đơn #${booking.id()}</span></h2>
                            <p class="muted"><c:out value="${booking.area()}"/></p>
                            <small>${appTime.display(booking.start())} – ${appTime.display(booking.end())}</small>
                            <c:if test="${rentalStatus.ongoing()}">
                                <div class="rental-time" role="timer" data-start="${appTime.epochMillis(booking.start())}"
                                     data-end="${appTime.epochMillis(booking.end())}" data-in-use="${rentalStatus.inUse()}"></div>
                            </c:if>
                        </div>
                        <span class="status ${rentalStatus.style()}">${rentalStatus.label()}</span>
                        <strong><ui:money value="${booking.total()}"/></strong>
                        <a class="button secondary" href="${ctx}/rentals/${booking.id()}" aria-label="Chi tiết đơn ${booking.id()}">Chi tiết</a>
                    </article>
                </c:forEach>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>

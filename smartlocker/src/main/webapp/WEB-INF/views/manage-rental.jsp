<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Chi tiết đơn thuê" section="orders">
    <a class="back" href="${ctx}/admin/rentals">Danh sách đơn thuê</a>
    <div class="page-head">
        <div><h1>Đơn #${booking.id()} · Tủ <c:out value="${booking.locker()}"/></h1>
            <p class="muted"><c:out value="${booking.customer()}"/> · <c:out value="${booking.email()}"/></p></div>
        <span class="status ${booking.status().style()}">${booking.status().label()}</span>
    </div>
    <div class="detail-grid">
        <div class="stack">
            <section class="panel card-pad">
                <h2>Thông tin đơn thuê</h2>
                <%@ include file="parts/rental-facts.jspf" %>
            </section>
            <c:if test="${mayReset or not empty issued}">
                <section class="panel card-pad">
                    <h2>Mã mở tủ</h2>
                    <c:choose>
                        <c:when test="${not empty issued}"><%@ include file="parts/code.jspf" %></c:when>
                        <c:otherwise>
                            <p class="muted">Cấp PIN và QR mới sẽ vô hiệu hóa mã cũ ngay lập tức.</p>
                            <form action="${ctx}/admin/rentals/${booking.id()}/reset" method="post" data-confirm="Bạn muốn cấp mã mới cho đơn này?">
                                <ui:csrf/><button class="button secondary" type="submit">Cấp lại mã</button>
                            </form>
                        </c:otherwise>
                    </c:choose>
                </section>
            </c:if>
            <c:if test="${mayForce or booking.status().name() eq 'OVERDUE'}">
                <section class="panel card-pad">
                    <h2>Thu hồi tủ</h2>
                    <c:choose>
                        <c:when test="${mayForce}">
                            <form class="form-stack" action="${ctx}/admin/rentals/${booking.id()}/force" method="post" data-confirm="Bạn muốn thu hồi tủ và đóng đơn thuê này?">
                                <ui:csrf/>
                                <label>Lý do thu hồi<textarea name="reason" maxlength="500" rows="3" required></textarea></label>
                                <button class="button danger" type="submit">Xác nhận thu hồi</button>
                            </form>
                        </c:when>
                        <c:otherwise><p class="muted">Có thể thu hồi khi đơn quá hạn trên 24 giờ.</p></c:otherwise>
                    </c:choose>
                </section>
            </c:if>
        </div>
        <aside class="stack"><%@ include file="parts/history.jspf" %></aside>
    </div>
</ui:layout>

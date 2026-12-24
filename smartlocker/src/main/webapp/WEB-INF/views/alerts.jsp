<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Nhắc giờ trả tủ" section="rentals">
    <div class="narrow stack">
        <a class="back" href="${ctx}/rentals/${booking.id()}">Đơn #${booking.id()} · <c:out value="${booking.locker()}"/></a>
        <div>
            <h1>Nhắc giờ trả tủ</h1>
            <p>Hạn trả <strong>${appTime.display(booking.end())}</strong></p>
            <p class="muted">Nhận tin khi còn 30 phút và 10 phút trong phiên thuê, hoặc khi có thay đổi ngăn. Nếu bạn gia hạn, lịch nhắc sẽ tự cập nhật.</p>
            <c:if test="${not empty alertResult}"><strong role="status"><c:out value="${alertResult}"/></strong></c:if>
        </div>
        <form class="panel card-pad fields" method="post" id="email-settings" action="${ctx}/rentals/${booking.id()}/alerts">
            <ui:csrf/>
            <input type="hidden" name="channel" value="email">
            <h2>Email</h2>
            <c:choose>
                <c:when test="${not empty settings.email()}">
                    <p>Đang gửi đến <strong><c:out value="${settings.email()}"/></strong></p>
                    <button name="enable" value="false" class="button secondary">Tắt email</button>
                </c:when>
                <c:when test="${not mailReady}"><p class="muted">Máy chủ chưa cấu hình gửi email. Bạn vẫn có thể bật thông báo trình duyệt.</p></c:when>
                <c:otherwise>
                    <c:choose>
                        <c:when test="${viewer.guest()}"><label>Email của bạn<input type="email" name="email" maxlength="254" required></label></c:when>
                        <c:otherwise><p><c:out value="${booking.email()}"/></p></c:otherwise>
                    </c:choose>
                    <button name="enable" value="true" class="button primary">Bật email</button>
                </c:otherwise>
            </c:choose>
        </form>
        <form method="post" id="web-push" class="panel card-pad fields" data-root="${ctx}" data-public="${publicKey}" action="${ctx}/rentals/${booking.id()}/alerts">
            <ui:csrf/>
            <input type="hidden" name="channel" value="push">
            <h2>Thông báo trình duyệt</h2>
            <p>${settings.subscribed() ? 'Đã bật trên một thiết bị. Bạn có thể chuyển sang thiết bị này.' : 'Chỉ bật trên thiết bị cá nhân. Thông báo có thể hiện trên màn hình khóa.'}</p>
            <output aria-live="polite" class="muted"></output>
            <button type="button" id="subscribe" class="button primary" disabled>${settings.subscribed() ? 'Nhận trên thiết bị này' : 'Bật thông báo'}</button>
            <c:if test="${settings.subscribed()}"><button class="button secondary" name="enable" value="false">Tắt thông báo</button></c:if>
        </form>
    </div>
    <script defer src="${ctx}/js/alerts.js"></script>
</ui:layout>

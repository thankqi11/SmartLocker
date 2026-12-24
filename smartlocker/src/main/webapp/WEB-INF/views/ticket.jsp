<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Chi tiết hỗ trợ" section="support">
    <div class="narrow stack">
        <a class="back" href="${ctx}/support">Yêu cầu hỗ trợ</a>
        <section class="panel card-pad stack">
            <h1>#${ticket.id()} · <c:out value="${ticket.category()}"/></h1>
            <c:if test="${not empty ticket.booking()}">
                <a class="link" href="${ctx}${viewer.admin() ? '/admin' : ''}/rentals/${ticket.booking()}">Đơn #${ticket.booking()} · Tủ <c:out value="${ticket.locker()}"/></a>
            </c:if>
            <div class="stack" id="conversation" aria-live="polite">
                <strong>${states[ticket.state()]}</strong>
                <c:forEach items="${messages}" var="msg">
                    <div class="border-top pt-3">
                        <small class="muted"><c:out value="${msg.staff() ? 'Hỗ trợ SmartLocker' : ticket.customer()}"/> · ${appTime.display(msg.at())}</small>
                        <div class="support-message"><c:out value="${msg.body()}"/></div>
                    </div>
                </c:forEach>
                <c:if test="${ticket.state() ne 'CLOSED'}">
                    <form method="post" action="${ctx}/support/${ticket.id()}" class="d-flex gap-2 flex-wrap">
                        <ui:csrf/>
                        <c:if test="${viewer.admin() and ticket.state() eq 'OPEN'}"><button class="button secondary" name="action" value="take">Tiếp nhận</button></c:if>
                        <button class="button secondary" name="action" value="close">Đóng yêu cầu</button>
                    </form>
                </c:if>
            </div>
            <c:if test="${ticket.state() ne 'CLOSED'}">
                <form class="fields" method="post" action="${ctx}/support/${ticket.id()}" id="reply">
                    <ui:csrf/>
                    <label>Phản hồi<textarea name="body" rows="3" maxlength="2000" required></textarea></label>
                    <small class="muted">Không chia sẻ PIN, OTP hoặc mật khẩu.</small>
                    <button class="button primary" name="action" value="reply">Gửi phản hồi</button>
                </form>
            </c:if>
        </section>
    </div>
</ui:layout>

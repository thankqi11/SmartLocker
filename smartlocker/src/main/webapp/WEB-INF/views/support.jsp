<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Hỗ trợ" section="support">
    <div class="page-head"><h1>Yêu cầu hỗ trợ</h1></div>
    <div class="stack">
        <c:if test="${not viewer.admin()}">
            <form class="panel card-pad fields" method="post" action="${ctx}/support">
                <ui:csrf/>
                <h2>Báo sự cố</h2>
                <div class="fields two">
                    <label>Đơn liên quan
                        <select name="booking">
                            <option value="">Không gắn với đơn thuê</option>
                            <c:forEach var="b" items="${orders}">
                                <option value="${b.id()}" ${b.id() eq selectedBooking ? 'selected' : ''}>#${b.id()} · <c:out value="${b.locker()}"/> · ${appTime.display(b.start())}</option>
                            </c:forEach>
                        </select>
                    </label>
                    <label>Vấn đề
                        <select name="category" required>
                            <option value="">Chọn vấn đề</option>
                            <c:forEach var="category" items="${categories}"><option value="${category}">${category}</option></c:forEach>
                        </select>
                    </label>
                </div>
                <label>Mô tả sự cố
                    <textarea name="body" rows="3" maxlength="2000" required placeholder="Ghi rõ mã ngăn, địa điểm và thời điểm gặp sự cố"></textarea>
                </label>
                <small class="muted">Không gửi PIN, OTP, mật khẩu hoặc thông tin thẻ ngân hàng.</small>
                <div><button class="button primary">Gửi yêu cầu</button></div>
            </form>
        </c:if>
        <section class="panel card-pad stack">
            <form action="${ctx}/support" method="get" class="inline-form">
                <label>Trạng thái
                    <select name="state">
                        <option value="">Tất cả yêu cầu</option>
                        <c:forEach var="s" items="${states}">
                            <option value="${s.key}" ${s.key eq filter ? 'selected' : ''}>${s.value}</option>
                        </c:forEach>
                    </select>
                </label>
                <button class="button secondary">Lọc</button>
            </form>
            <div class="stack" id="support-list" aria-live="polite">
                <c:if test="${empty tickets}"><p class="muted">Chưa có yêu cầu phù hợp.</p></c:if>
                <c:forEach items="${tickets}" var="t">
                    <div class="border-top pt-3">
                        <div class="d-flex justify-content-between align-items-center gap-2 flex-wrap">
                            <a class="link" href="${ctx}/support/${t.id()}">#${t.id()} · <c:out value="${t.category()}"/></a>
                            <strong>${states[t.state()]}</strong>
                        </div>
                        <small class="muted">
                            <c:if test="${viewer.admin()}"><c:out value="${t.customer()}"/> · </c:if>
                            <c:if test="${not empty t.booking()}">Đơn #${t.booking()} · <c:out value="${t.locker()}"/> · </c:if>
                            ${appTime.display(t.updated())}
                        </small>
                    </div>
                </c:forEach>
            </div>
        </section>
    </div>
</ui:layout>

<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Chi tiết đơn thuê" section="rentals">
    <a class="back" href="${ctx}/rentals">Đơn của tôi</a>
    <div class="page-head">
        <div><h1>Tủ <c:out value="${booking.locker()}"/></h1><p class="muted">Đơn thuê #${booking.id()}</p></div>
        <span class="status ${status.style()}">${status.label()}</span>
    </div>
    <div class="detail-grid">
        <div class="stack">
            <section class="panel card-pad">
                <h2>Thông tin đơn thuê</h2>
                <%@ include file="parts/rental-facts.jspf" %>
            </section>
            <c:if test="${mayOpen}">
                <section class="panel card-pad" id="open">
                    <h2>Mở tủ</h2>
                    <p class="muted">Nhập PIN để mở tủ mà vẫn giữ đơn thuê.</p>
                    <form method="post" action="${ctx}/rentals/${booking.id()}/open" class="inline-form">
                        <ui:csrf/>
                        <label>PIN 6 số
                            <input class="pin-input" name="secret" type="password" inputmode="numeric" maxlength="6" pattern="[0-9]{6}" autocomplete="off" required>
                        </label>
                        <button type="submit" class="button primary">Mở tủ</button>
                    </form>
                    <form method="post" action="${ctx}/rentals/${booking.id()}/open" class="inline-form qr-confirm" data-qr-form hidden>
                        <ui:csrf/>
                        <input type="hidden" name="qr" value="true">
                        <input type="hidden" name="secret" value="" data-qr-token>
                        <button class="button secondary" type="submit">Xác nhận mở bằng QR</button>
                    </form>
                </section>
            </c:if>
            <c:if test="${status.name() eq 'CONFIRMED' and not mayOpen}">
                <section class="panel card-pad"><h2>Mở tủ</h2>
                    <p class="muted">Bạn có thể mở tủ từ 15 phút trước giờ bắt đầu.</p></section>
            </c:if>
            <c:if test="${extensionHours gt 0}">
                <section class="panel card-pad">
                    <h2>Gia hạn giờ thuê</h2>
                    <p class="muted">Thêm tối đa ${extensionHours} giờ nếu khung giờ kế tiếp còn trống.</p>
                    <form method="post" action="${ctx}/rentals/${booking.id()}/extend" class="inline-form">
                        <ui:csrf/>
                        <input type="hidden" name="end" value="${booking.end()}">
                        <label>Số giờ thêm
                            <select name="hours">
                                <c:forEach var="hour" begin="1" end="${extensionHours}">
                                    <option value="${hour}">${hour} giờ · ${amountFormat.display(booking.rate() * hour)}</option>
                                </c:forEach>
                            </select>
                        </label>
                        <button type="submit" class="button primary">Thanh toán gia hạn</button>
                    </form>
                </section>
            </c:if>
            <c:if test="${mayReturn}">
                <section class="panel card-pad">
                    <h2>Trả tủ</h2>
                    <c:choose>
                        <c:when test="${feeDue gt 0}">
                            <div class="message warning" data-notification="warning">Phí quá hạn cần thanh toán <strong><ui:money value="${feeDue}"/></strong>.</div>
                        </c:when>
                        <c:otherwise><p class="muted">Lấy hết đồ trong tủ trước khi kết thúc phiên thuê.</p></c:otherwise>
                    </c:choose>
                    <form method="post" action="${ctx}/rentals/${booking.id()}/checkout" class="inline-form">
                        <ui:csrf/>
                        <c:if test="${feeDue gt 0}"><input type="hidden" name="fee" value="${feeDue}"></c:if>
                        <label>PIN 6 số
                            <input class="pin-input" name="pin" type="password" inputmode="numeric" maxlength="6" pattern="[0-9]{6}" autocomplete="off" required>
                        </label>
                        <button type="submit" class="button ${feeDue gt 0 ? 'primary' : 'secondary'}">
                            <c:choose>
                                <c:when test="${feeDue gt 0}">Thanh toán <ui:money value="${feeDue}"/> và trả tủ</c:when>
                                <c:otherwise>Trả tủ</c:otherwise>
                            </c:choose>
                        </button>
                    </form>
                </section>
            </c:if>
            <c:if test="${bankPaid and status.ongoing()}">
                <section class="panel card-pad">
                    <h2>Đơn thanh toán qua ngân hàng</h2>
                    <p class="muted">Liên hệ quản trị viên để xử lý gia hạn, hủy, hoàn tiền hoặc phí quá hạn.</p>
                </section>
            </c:if>
            <c:if test="${mayCancel}">
                <section class="panel card-pad">
                    <h2>Hủy đơn đặt trước</h2>
                    <p class="muted">Hủy đơn trước giờ bắt đầu ít nhất 30 phút để được hoàn tiền mô phỏng.</p>
                    <form method="post" action="${ctx}/rentals/${booking.id()}/cancel" data-confirm="Bạn muốn hủy đơn thuê này?">
                        <ui:csrf/><button type="submit" class="button danger">Hủy đơn và hoàn tiền</button>
                    </form>
                </section>
            </c:if>
        </div>
        <aside class="stack">
            <%@ include file="parts/history.jspf" %>
        </aside>
    </div>
</ui:layout>

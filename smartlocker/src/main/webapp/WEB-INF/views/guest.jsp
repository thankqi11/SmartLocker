<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Thuê nhanh tại tủ" section="guest">
    <section class="narrow panel card-pad">
        <c:choose>
            <c:when test="${empty quote}">
                <h1 id="guestTitle">Thuê nhanh tại tủ</h1>
                <p id="guestHint">Quét mã trên màn hình tủ bằng điện thoại của bạn.</p>
                <form id="guestEntry" method="post" action="${ctx}/guest/claim" hidden>
                    <ui:csrf/><input type="hidden" name="key">
                    <button class="button primary full">Tiếp tục</button>
                </form>
            </c:when>
            <c:otherwise>
                <h1>Thuê ngăn <c:out value="${quote.locker().code()}"/> · ${quote.locker().size()}</h1>
                <p><c:out value="${quote.locker().area()}"/> · <c:out value="${address}"/></p>
                <p>Thuê ngay sau thanh toán · <strong>${quote.slot().minutes()} phút</strong></p>
                <p>Đơn giá <ui:money value="${quote.locker().rate()}"/>/giờ. Phí quá hạn <ui:money value="${quote.locker().overdue()}"/>/giờ.</p>
                <div class="receipt-total"><strong>Tổng tiền</strong><strong><ui:money value="${quote.amount()}"/></strong></div>
                <p class="mt-3">${empty viewer ? 'Không cần đăng ký. Hãy lưu liên kết quản lý đơn trên thiết bị cá nhân.' : 'Đơn sẽ được lưu vào tài khoản đang đăng nhập.'}</p>
                <p>Ngăn chưa được giữ. Hãy tiếp tục trong vòng 3 phút kể từ khi tạo mã tại tủ.</p>
                <form method="post" action="${ctx}/guest/pay">
                    <ui:csrf/><input type="hidden" name="requestId" value="${requestId}">
                    <button class="button primary full">${bankEnabled ? 'Thanh toán qua payOS' : 'Xác nhận thanh toán mô phỏng'}</button>
                </form>
            </c:otherwise>
        </c:choose>
    </section>
</ui:layout>

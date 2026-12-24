<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Tổng quan" section="dashboard">
    <div class="page-head">
        <div><h1>Tổng quan</h1><p class="muted">Tình trạng ngăn tủ và doanh thu theo ngày.</p></div>
    </div>
    <div class="metrics">
        <section class="panel metric"><h2>Đang sử dụng</h2><strong>${occupiedCount}<small> / ${lockerCount} tủ</small></strong></section>
        <section class="panel metric"><h2>Còn trống</h2><strong>${lockerCount - occupiedCount - maintenanceCount}</strong></section>
        <section class="panel metric"><h2>Bảo trì</h2><strong>${maintenanceCount}</strong></section>
    </div>
    <section class="panel card-pad">
        <div class="section-head">
            <div><h2>Doanh thu</h2>
                <p class="muted">Tổng thu sau hoàn tiền <strong><ui:money value="${report.total().total()}"/></strong></p></div>
            <form class="inline-form date-filter" method="get" action="${ctx}/admin">
                <label>Từ ngày<input type="date" name="from" value="${from}" required></label>
                <label>Đến ngày<input type="date" name="through" value="${through}" required></label>
                <button type="submit" class="button secondary">Lọc</button>
            </form>
        </div>
        <div class="table-responsive">
            <table class="data-table">
                <thead><tr><th>Ngày</th><th>Lượt đặt</th><th>Tiền thuê</th><th>Gia hạn</th><th>Quá hạn</th><th>Hoàn tiền</th><th>Doanh thu</th></tr></thead>
                <tbody>
                    <c:if test="${empty report.days()}"><tr><td colspan="7" class="empty">Chưa có giao dịch trong khoảng thời gian này.</td></tr></c:if>
                    <c:forEach var="day" items="${report.days()}">
                        <tr><th scope="row">${day.label()}</th><td>${day.bookings()}</td><td><ui:money value="${day.rent()}"/></td>
                            <td><ui:money value="${day.extension()}"/></td><td><ui:money value="${day.overdue()}"/></td>
                            <td><ui:money value="${day.refunds()}"/></td><td><strong><ui:money value="${day.total()}"/></strong></td></tr>
                    </c:forEach>
                </tbody>
                <tfoot><tr><th scope="row">Tổng cộng</th><td>${report.total().bookings()}</td><td><ui:money value="${report.total().rent()}"/></td>
                    <td><ui:money value="${report.total().extension()}"/></td><td><ui:money value="${report.total().overdue()}"/></td>
                    <td><ui:money value="${report.total().refunds()}"/></td><td><ui:money value="${report.total().total()}"/></td></tr></tfoot>
            </table>
        </div>
    </section>
    <c:if test="${not empty paymentsToReview}">
        <section class="panel card-pad mt-3">
            <h2>Giao dịch ngân hàng cần đối soát</h2>
            <ul class="activity">
                <c:forEach var="payment" items="${paymentsToReview}">
                    <li><div><strong>Mã ${payment.code()}</strong>
                            <p class="muted">Khách #${payment.user()} · Tủ #${payment.locker()} · ${payment.purpose().label()}
                                <c:if test="${not empty payment.targetBooking()}"> · <a href="${ctx}/admin/rentals/${payment.targetBooking()}">Đơn #${payment.targetBooking()}</a></c:if>
                            </p></div>
                        <span>Đã nhận ${amountFormat.display(payment.paidAmount())}</span></li>
                </c:forEach>
            </ul>
        </section>
    </c:if>
</ui:layout>

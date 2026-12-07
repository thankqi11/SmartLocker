<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Quản lý đơn thuê" section="orders">
    <div class="page-head">
        <div><h1>Quản lý đơn thuê</h1><p class="muted">Theo dõi phiên thuê, cấp mã và xử lý quá hạn.</p></div>
    </div>
    <section class="panel card-pad">
        <div class="section-head">
            <h2>Danh sách đơn thuê</h2>
            <form class="inline-form" action="${ctx}/admin/rentals" method="get">
                <label>Trạng thái
                    <select name="status">
                        <option value="">Tất cả</option>
                        <c:forEach var="option" items="${statuses}">
                            <option value="${option.name()}" ${selectedStatus eq option.name() ? 'selected' : ''}>${option.label()}</option>
                        </c:forEach>
                    </select>
                </label>
                <button class="button secondary" type="submit">Lọc</button>
            </form>
        </div>
        <div class="table-responsive">
            <table class="data-table">
                <thead><tr><th>Đơn</th><th>Khách hàng</th><th>Tủ</th><th>Giờ kết thúc</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
                <tbody>
                    <c:if test="${empty bookings}"><tr><td colspan="6" class="empty">Chưa có đơn thuê phù hợp.</td></tr></c:if>
                    <c:forEach var="booking" items="${bookings}">
                        <tr><th scope="row">#${booking.id()}</th>
                            <td><c:out value="${booking.customer()}"/><small class="muted"><c:out value="${booking.email()}"/></small></td>
                            <td><c:out value="${booking.locker()}"/></td><td>${appTime.display(booking.end())}</td>
                            <td><span class="status ${booking.status().style()}">${booking.status().label()}</span></td>
                            <td><a class="button secondary" href="${ctx}/admin/rentals/${booking.id()}">Chi tiết</a></td></tr>
                    </c:forEach>
                </tbody>
            </table>
        </div>
    </section>
</ui:layout>

<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Đơn giá thuê" section="lockers">
    <div class="page-head">
        <h1>Đơn giá thuê</h1>
        <a class="button secondary" href="${ctx}/admin/lockers">Quay lại quản lý tủ</a>
    </div>
    <form method="post" action="${ctx}/admin/rates" class="panel card-pad">
        <ui:csrf/>
        <p>Giá mới áp dụng cho các lượt thuê mới ở tất cả khu vực. Đơn đã tạo và phí quá hạn giữ nguyên.</p>
        <div class="row g-3">
            <c:forEach var="type" items="${types}">
                <c:set var="rate" value="${type.rate().stripTrailingZeros().toPlainString()}"/>
                <div class="col-12 col-md-4">
                    <label class="w-100">
                        <span class="size-chip" data-size="${type.name()}"><c:out value="${type.name()}"/></span>
                        <span class="visually-hidden">Đơn giá thuê cỡ ${type.name()}</span> Đồng/giờ
                        <input class="mt-2" type="number" name="price-${type.id()}" value="${rate}"
                               inputmode="numeric" min="1" max="99999999" step="1" required>
                    </label>
                    <input type="hidden" name="previous-${type.id()}" value="${rate}">
                    <small class="muted">Giá hiện tại <ui:money value="${type.rate()}"/>/giờ</small>
                </div>
            </c:forEach>
        </div>
        <div class="d-flex justify-content-end gap-2 mt-4">
            <button class="button secondary" type="reset">Đặt lại</button>
            <button class="button primary" type="submit">Lưu đơn giá</button>
        </div>
    </form>
</ui:layout>

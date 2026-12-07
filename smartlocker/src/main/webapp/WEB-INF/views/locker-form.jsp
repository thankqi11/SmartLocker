<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="${empty lockerId ? 'Thêm tủ' : 'Cập nhật tủ'}"/>
<ui:layout title="${pageTitle}" section="lockers">
    <div class="narrow">
        <c:url var="back" value="/admin/lockers">
            <c:forEach var="entry" items="${filterParams}"><c:param name="${entry.key}" value="${entry.value}"/></c:forEach>
        </c:url>
        <a class="back" href="<c:out value='${back}'/>">Quay lại danh sách tủ</a>
        <div class="page-head"><h1>${pageTitle}<c:if test="${not empty lockerId}"> #${lockerId}</c:if></h1></div>
        <section class="panel card-pad">
            <c:url var="saveUrl" value="/admin/lockers"/>
            <c:if test="${not empty lockerId}"><c:url var="saveUrl" value="/admin/lockers/${lockerId}/edit"/></c:if>
            <form class="form-stack" method="post" action="${saveUrl}" data-clear-form>
                <ui:csrf/>
                <c:if test="${empty lockerId}"><p class="muted">ID tủ sẽ được cấp sau khi thêm thành công.</p></c:if>
                <c:forEach var="entry" items="${filterParams}">
                    <input type="hidden" name="${entry.key}" value="<c:out value='${entry.value}'/>">
                </c:forEach>
                <label>Mã tủ
                    <input name="code" maxlength="50" pattern="[A-Za-z0-9][A-Za-z0-9\-]*" value="<c:out value='${lockerForm.code()}'/>" required data-clear-field>
                </label>
                <div class="fields two">
                    <label>Khu vực
                        <select name="area" required data-clear-field>
                            <option value="">Chọn khu vực</option>
                            <c:forEach var="area" items="${areas}">
                                <option value="${area.id()}" ${lockerForm.area() eq area.id() ? 'selected' : ''}><c:out value="${area.name()}"/></option>
                            </c:forEach>
                        </select>
                    </label>
                    <label>Kích cỡ
                        <select name="type" required data-clear-field>
                            <option value="">Chọn kích cỡ</option>
                            <c:forEach var="type" items="${types}">
                                <option value="${type.id()}" ${lockerForm.type() eq type.id() ? 'selected' : ''}>
                                    ${type.name()} · <c:out value="${type.description()}"/>
                                </option>
                            </c:forEach>
                        </select>
                    </label>
                </div>
                <div class="fields two">
                    <label>Cụm tủ
                        <select name="cabinet" data-clear-field>
                            <option value="">Chưa gán cụm</option>
                            <c:forEach var="cabinet" items="${cabinets}">
                                <option value="${cabinet.id()}" ${lockerForm.cabinet() eq cabinet.id() ? 'selected' : ''}>
                                    <c:out value="${cabinet.area()}"/> · <c:out value="${cabinet.name()}"/>
                                </option>
                            </c:forEach>
                        </select>
                    </label>
                    <label>Vị trí trong cụm
                        <input name="position" type="number" min="1" max="11" value="${lockerForm.position()}" data-clear-field>
                        <small>Đếm từ trái sang phải, từ hàng trên xuống.</small>
                    </label>
                </div>
                <label>Trạng thái
                    <select name="status" required data-clear-field>
                        <option value="">Chọn trạng thái</option>
                        <option value="AVAILABLE" ${lockerForm.status() eq 'AVAILABLE' ? 'selected' : ''}>Còn trống</option>
                        <option value="MAINTENANCE" ${lockerForm.status() eq 'MAINTENANCE' ? 'selected' : ''}>Bảo trì</option>
                        <option value="OCCUPIED" ${lockerForm.status() eq 'OCCUPIED' ? 'selected' : 'disabled'}>Đang sử dụng</option>
                    </select>
                </label>
                <div class="row-actions">
                    <button class="button primary" type="submit" ${empty areas ? 'disabled' : ''}>${pageTitle}</button>
                    <button class="button secondary" type="button" data-clear-inputs hidden>Xóa nội dung nhập</button>
                </div>
            </form>
        </section>
    </div>
</ui:layout>

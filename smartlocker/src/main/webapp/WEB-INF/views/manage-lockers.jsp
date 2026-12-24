<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Quản lý tủ" section="lockers">
    <div class="page-head">
        <h1>Quản lý tủ</h1>
        <a class="button secondary" href="${ctx}/admin/rates">Đơn giá thuê</a>
    </div>
    <div class="search-layout">
        <section class="panel search-panel" aria-labelledby="admin-search-title">
            <h2 id="admin-search-title">Bộ lọc</h2>
            <form class="search-filters" method="get" action="${ctx}/admin/lockers">
                <label>ID hoặc mã tủ
                    <input name="q" maxlength="50" value="<c:out value='${filter.q()}'/>">
                </label>
                <label>Khu vực
                    <select name="filterArea">
                        <option value="">Tất cả khu vực</option>
                        <c:forEach var="area" items="${areas}">
                            <option value="${area.id()}" ${filter.filterArea() eq area.id() ? 'selected' : ''}><c:out value="${area.name()}"/></option>
                        </c:forEach>
                    </select>
                </label>
                <label>Cụm tủ
                    <select name="filterCabinet">
                        <option value="">Tất cả cụm</option>
                        <c:forEach var="cabinet" items="${cabinets}">
                            <option value="${cabinet.id()}" ${filter.filterCabinet() eq cabinet.id() ? 'selected' : ''}>
                                <c:out value="${cabinet.area()}"/> · <c:out value="${cabinet.name()}"/>
                            </option>
                        </c:forEach>
                    </select>
                </label>
                <label>Kích cỡ
                    <select name="filterType">
                        <option value="">Tất cả kích cỡ</option>
                        <c:forEach var="type" items="${types}">
                            <option value="${type.id()}" ${filter.filterType() eq type.id() ? 'selected' : ''}><c:out value="${type.name()}"/></option>
                        </c:forEach>
                    </select>
                </label>
                <label>Trạng thái
                    <select name="filterStatus">
                        <option value="">Tất cả trạng thái</option>
                        <c:forEach var="state" items="${lockerStatuses}">
                            <option value="${state.name()}" ${filter.filterStatus() eq state ? 'selected' : ''}>${state.label()}</option>
                        </c:forEach>
                    </select>
                </label>
                <button type="submit" class="button primary full">Tìm</button>
            </form>
        </section>
        <section class="panel card-pad">
            <c:url var="addUrl" value="/admin/lockers/new">
                <c:forEach var="entry" items="${filterParams}"><c:param name="${entry.key}" value="${entry.value}"/></c:forEach>
            </c:url>
            <div class="section-head">
                <h2>Danh sách ngăn tủ <span class="count">${totalLockers}</span></h2>
                <div class="row-actions">
                    <a class="button primary" href="<c:out value='${addUrl}'/>">Thêm tủ</a>
                    <button type="submit" class="button danger" form="delete-lockers" id="delete-selected"
                            aria-haspopup="dialog" aria-controls="locker-delete-dialog" disabled>Xóa</button>
                </div>
            </div>
            <c:if test="${pageCount gt 1}">
                <form class="cabinet-nav locker-list-pagination" method="get" action="${ctx}/admin/lockers" aria-label="Phân trang danh sách ngăn tủ">
                    <c:forEach var="entry" items="${filterParams}">
                        <c:if test="${entry.key ne 'page'}">
                            <input type="hidden" name="${entry.key}" value="<c:out value='${entry.value}'/>">
                        </c:if>
                    </c:forEach>
                    <button class="button secondary" type="submit" name="page" value="1" title="Trang đầu" ${currentPage eq 1 ? 'disabled' : ''}>First</button>
                    <button class="button secondary" type="submit" name="page" value="${currentPage - 1}" title="Trang trước" ${currentPage eq 1 ? 'disabled' : ''}>Pre</button>
                    <span>Trang ${currentPage}/${pageCount}</span>
                    <button class="button secondary" type="submit" name="page" value="${currentPage + 1}" title="Trang sau" ${currentPage eq pageCount ? 'disabled' : ''}>Next</button>
                    <button class="button secondary" type="submit" name="page" value="${pageCount}" title="Trang cuối" ${currentPage eq pageCount ? 'disabled' : ''}>Last</button>
                </form>
            </c:if>
            <form id="delete-lockers" method="post" action="${ctx}/admin/lockers/delete" data-check-all-form>
                <ui:csrf/>
                <c:forEach var="entry" items="${filterParams}">
                    <input type="hidden" name="${entry.key}" value="<c:out value='${entry.value}'/>">
                </c:forEach>
                <div class="table-responsive">
                    <table class="data-table">
                        <thead><tr>
                            <th scope="col"><input type="checkbox" class="table-check" data-check-all aria-label="Chọn tất cả ngăn tủ"></th>
                            <th scope="col">ID</th><th scope="col">Mã tủ</th><th scope="col">Khu vực</th>
                            <th scope="col">Cụm và vị trí</th><th scope="col">Kích cỡ</th><th scope="col">Trạng thái</th>
                        </tr></thead>
                        <tbody>
                            <c:if test="${empty lockers}"><tr><td colspan="7" class="empty">Không tìm thấy ngăn tủ phù hợp.</td></tr></c:if>
                            <c:forEach var="locker" items="${lockers}">
                                <c:url var="editUrl" value="/admin/lockers/${locker.id()}/edit">
                                    <c:forEach var="entry" items="${filterParams}"><c:param name="${entry.key}" value="${entry.value}"/></c:forEach>
                                </c:url>
                                <tr>
                                    <td><input type="checkbox" class="table-check" name="ids" value="${locker.id()}"
                                               data-locker-code="<c:out value='${locker.code()}'/>"
                                               aria-label="Chọn tủ <c:out value='${locker.code()}'/>"
                                               ${locker.status().name() eq 'OCCUPIED' ? 'disabled' : ''}></td>
                                    <th scope="row"><a class="link" href="<c:out value='${editUrl}'/>">${locker.id()}</a></th>
                                    <td><c:out value="${locker.code()}"/></td>
                                    <td><c:out value="${locker.area()}"/></td>
                                    <td>
                                        <c:if test="${empty locker.cabinetId()}">—</c:if>
                                        <c:forEach var="cabinet" items="${cabinets}">
                                            <c:if test="${locker.cabinetId() eq cabinet.id()}"><c:out value="${cabinet.name()}"/> · ${locker.cabinetPosition()}</c:if>
                                        </c:forEach>
                                    </td>
                                    <td><ui:size value="${locker.size()}"/></td>
                                    <td><span class="status ${locker.status().style()}">${locker.status().label()}</span></td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
                <dialog id="locker-delete-dialog" class="panel card-pad locker-delete-dialog"
                        aria-labelledby="locker-delete-title" aria-describedby="locker-delete-summary">
                    <h2 id="locker-delete-title">Xóa tủ đã chọn?</h2>
                    <p id="locker-delete-summary">Bạn sắp xóa <strong data-delete-count></strong> tủ sau khỏi danh mục.</p>
                    <ul class="locker-delete-codes" aria-label="Mã tủ đã chọn"></ul>
                    <div class="row-actions">
                        <button type="button" class="button secondary" data-cancel-delete autofocus>Hủy</button>
                        <button type="submit" class="button danger" data-confirm-delete>Xóa</button>
                    </div>
                </dialog>
            </form>
        </section>
    </div>
</ui:layout>

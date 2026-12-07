<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Tìm ngăn tủ" section="find" pageHeading="Tìm ngăn tủ"
           pageDescription="Chọn khu vực, thời gian và kích cỡ tủ phù hợp.">
    <div class="search-layout">
        <section class="panel search-panel" aria-labelledby="search-title">
            <h2 id="search-title">Bộ lọc</h2>
            <form class="search-filters" method="get" action="${ctx}/find" data-search>
                <label>Khu vực
                    <select name="area" required>
                        <c:forEach var="area" items="${areas}">
                            <option value="${area.id()}" ${selected.id() eq area.id() ? 'selected' : ''}><c:out value="${area.name()}"/></option>
                        </c:forEach>
                    </select>
                </label>
                <fieldset>
                    <legend>Thời gian bắt đầu</legend>
                    <div class="choice-row">
                        <label><input type="radio" name="mode" value="now" ${mode eq 'now' ? 'checked' : ''}><span>Thuê ngay</span></label>
                        <label><input type="radio" name="mode" value="scheduled" ${mode eq 'scheduled' ? 'checked' : ''}><span>Đặt trước</span></label>
                    </div>
                </fieldset>
                <label data-start>Ngày bắt đầu
                    <input type="date" name="startDate" min="${minimumDate}" value="${startDate}">
                </label>
                <label data-start>Giờ và phút bắt đầu
                    <input type="time" name="startTime" step="60" value="${startTime}">
                </label>
                <label>Kích cỡ
                    <select name="size">
                        <option value="">Tất cả kích cỡ</option>
                        <option value="S" ${size eq 'S' ? 'selected' : ''}>S · Nhỏ</option>
                        <option value="M" ${size eq 'M' ? 'selected' : ''}>M · Vừa</option>
                        <option value="L" ${size eq 'L' ? 'selected' : ''}>L · Lớn</option>
                    </select>
                </label>
                <label class="search-availability">
                    <input type="checkbox" name="availableOnly" value="true" ${availableOnly ? 'checked' : ''}>
                    Tủ trống
                </label>
                <button type="submit" class="button primary full" ${empty areas ? 'disabled' : ''}>Tìm</button>
            </form>
        </section>
        <section class="panel map-panel" aria-labelledby="map-title">
            <div class="map-head">
                <div>
                    <h2 id="map-title"><c:out value="${empty selected ? 'Sơ đồ ngăn tủ' : selected.name()}"/></h2>
                    <c:if test="${not empty selected and empty cabinet}">
                        <p class="muted"><c:out value="${selected.address()}"/></p>
                    </c:if>
                </div>
                <c:if test="${not empty cabinet}">
                    <span class="status available">${available}<c:if test="${not availableOnly}"> / ${lockerCount}</c:if> tủ trống</span>
                </c:if>
            </div>
            <c:if test="${not empty slot}">
                <div class="slot-summary"><span class="clock" aria-hidden="true"></span>
                    <c:choose>
                        <c:when test="${slot.immediate()}">Thuê ngay</c:when>
                        <c:otherwise>Bắt đầu ${appTime.display(slot.start())}</c:otherwise>
                    </c:choose>
                    <span class="muted">· Chọn tủ để kiểm tra theo thời lượng thuê</span>
                </div>
            </c:if>
            <c:choose>
                <c:when test="${not empty cabinet}">
                    <div class="cabinet-info">
                        <div>
                            <h3><c:out value="${cabinet.name()}"/> <span class="muted">${cabinet.layout().label()}</span></h3>
                            <p class="muted"><c:out value="${cabinet.address()}"/></p>
                        </div>
                        <c:url var="cabinetMap" value="https://www.google.com/maps/search/">
                            <c:param name="api" value="1"/>
                            <c:param name="query" value="${cabinet.address()}"/>
                        </c:url>
                        <a class="button secondary" href="<c:out value='${cabinetMap}'/>" target="_blank" rel="noopener noreferrer">Mở Google Maps</a>
                    </div>
                    <c:if test="${cabinetCount gt 1}">
                        <form class="cabinet-nav" method="get" action="${ctx}/find" aria-label="Chuyển cụm tủ">
                            <input type="hidden" name="area" value="${selected.id()}">
                            <input type="hidden" name="size" value="${size}">
                            <input type="hidden" name="mode" value="${mode}">
                            <input type="hidden" name="start" value="${start}">
                            <input type="hidden" name="minutes" value="${searchMinutes}">
                            <c:if test="${availableOnly}"><input type="hidden" name="availableOnly" value="true"></c:if>
                            <button class="button secondary" type="submit" name="cabinet" value="1" title="Tủ đầu tiên" ${cabinetNumber eq 1 ? 'disabled' : ''}>First</button>
                            <button class="button secondary" type="submit" name="cabinet" value="${cabinetNumber - 1}" title="Tủ trước" ${cabinetNumber eq 1 ? 'disabled' : ''}>Pre</button>
                            <span>Tủ ${cabinetNumber}/${cabinetCount}</span>
                            <button class="button secondary" type="submit" name="cabinet" value="${cabinetNumber + 1}" title="Tủ sau" ${cabinetNumber eq cabinetCount ? 'disabled' : ''}>Next</button>
                            <button class="button secondary" type="submit" name="cabinet" value="${cabinetCount}" title="Tủ cuối cùng" ${cabinetNumber eq cabinetCount ? 'disabled' : ''}>Last</button>
                        </form>
                    </c:if>
                    <p class="locker-scroll-hint muted">Vuốt ngang để xem hết sơ đồ tủ.</p>
                    <div class="locker-cabinets" role="region" aria-label="Sơ đồ ngăn tủ" tabindex="0">
                        <div class="locker-cabinet">
                            <c:forEach var="row" items="${cabinet.rows()}" varStatus="rowNumber">
                                <div class="locker-row" role="group" aria-label="Hàng ${rowNumber.count}">
                                    <c:forEach var="door" items="${row}">
                                        <c:set var="item" value="${door.item()}"/>
                                        <c:set var="isAvailable" value="${not empty item and item.state().name() eq 'AVAILABLE'}"/>
                                        <c:choose>
                                            <c:when test="${not empty item and (empty size or size eq door.size) and (not availableOnly or isAvailable)}">
                                                <c:set var="locker" value="${item.locker()}"/>
                                                <article class="locker-tile locker-width-${door.size} ${item.state().style()}">
                                                    <div class="tile-top">
                                                        <h3><c:out value="${locker.code()}"/></h3>
                                                        <ui:size value="${door.size}"/>
                                                    </div>
                                                    <span class="status ${item.state().style()}">${item.state().label()}</span>
                                                    <div class="tile-bottom">
                                                        <div><strong><ui:money value="${locker.rate()}"/></strong><span class="muted"> / giờ</span></div>
                                                        <c:if test="${isAvailable}">
                                                            <c:url var="reserve" value="/reserve">
                                                                <c:param name="locker" value="${locker.id()}"/>
                                                                <c:param name="mode" value="${mode}"/>
                                                                <c:param name="start" value="${start}"/>
                                                            </c:url>
                                                            <a class="button tile-action" href="${reserve}" aria-label="Chọn tủ <c:out value='${locker.code()}'/>">Chọn tủ</a>
                                                        </c:if>
                                                    </div>
                                                </article>
                                            </c:when>
                                            <c:otherwise>
                                                <div class="locker-slot locker-width-${door.size}" aria-hidden="true">
                                                    <c:choose>
                                                        <c:when test="${empty item}">Chưa có ngăn</c:when>
                                                        <c:otherwise><ui:size value="${door.size}"/></c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </c:otherwise>
                                        </c:choose>
                                    </c:forEach>
                                </div>
                            </c:forEach>
                        </div>
                    </div>
                    <c:choose>
                        <c:when test="${lockerCount eq 0}"><p class="empty compact">Cụm này chưa có ngăn tủ phù hợp với bộ lọc.</p></c:when>
                        <c:when test="${available eq 0}"><p class="empty compact">Cụm này chưa có ngăn trống. Hãy thử cụm khác hoặc đổi bộ lọc.</p></c:when>
                    </c:choose>
                </c:when>
                <c:otherwise>
                    <div class="empty">Không có ngăn tủ phù hợp với bộ lọc hiện tại.</div>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</ui:layout>

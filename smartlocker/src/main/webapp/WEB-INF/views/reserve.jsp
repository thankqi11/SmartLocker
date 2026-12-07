<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="${choosingDuration ? 'Chọn thời lượng thuê' : 'Xác nhận thuê tủ'}"/>
<ui:layout title="${pageTitle}" section="find">
    <div class="narrow">
        <c:choose>
            <c:when test="${choosingDuration}">
                <c:url var="back" value="/find">
                    <c:param name="area" value="${lockerDetails.areaId()}"/>
                    <c:param name="mode" value="${mode}"/>
                    <c:param name="start" value="${start}"/>
                </c:url>
                <a class="back" href="<c:out value='${back}'/>">Sơ đồ ngăn tủ</a>
            </c:when>
            <c:otherwise>
                <c:url var="edit" value="/reserve">
                    <c:param name="locker" value="${lockerDetails.id()}"/>
                    <c:param name="mode" value="${mode}"/>
                    <c:param name="start" value="${start}"/>
                    <c:param name="minutes" value="${quote.slot().minutes()}"/>
                    <c:param name="editDuration" value="true"/>
                </c:url>
                <a class="back" href="<c:out value='${edit}'/>">Sửa thời lượng thuê</a>
            </c:otherwise>
        </c:choose>
        <div class="page-head"><h1>${pageTitle}</h1></div>
        <section class="panel card-pad">
            <div class="receipt-title">
                <span class="door" aria-hidden="true"><i></i></span>
                <div><h2>Tủ <c:out value="${lockerDetails.code()}"/></h2>
                    <p class="muted"><c:out value="${lockerDetails.area()}"/></p></div>
            </div>
            <dl class="facts">
                <div><dt>Kích cỡ</dt><dd><ui:size value="${lockerDetails.size()}"/></dd></div>
                <c:if test="${not choosingDuration}">
                    <div><dt>Địa chỉ</dt><dd><c:out value="${lockerAddress}"/></dd></div>
                </c:if>
                <div><dt>Bắt đầu</dt><dd>${mode eq 'now' ? 'Ngay sau khi thanh toán' : appTime.display(scheduledStart)}</dd></div>
                <c:if test="${not choosingDuration}">
                    <div><dt>Thời lượng</dt><dd>${appTime.duration(quote.slot().minutes())}</dd></div>
                    <c:if test="${not quote.slot().immediate()}">
                        <div><dt>Kết thúc</dt><dd>${appTime.display(quote.slot().end())}</dd></div>
                    </c:if>
                </c:if>
                <div><dt>Đơn giá thuê</dt><dd><ui:money value="${lockerDetails.rate()}"/> / giờ</dd></div>
            </dl>
            <c:choose>
                <c:when test="${choosingDuration}">
                    <c:if test="${mode eq 'scheduled'}">
                        <section class="booking-availability" aria-labelledby="booking-availability-title">
                            <h3 id="booking-availability-title">Khung giờ trống ngày ${availabilityDate}</h3>
                            <c:choose>
                                <c:when test="${empty availableWindows}">
                                    <p class="muted">Tủ này không còn khung trống trong ngày đã chọn. Hãy đổi ngày hoặc chọn tủ khác.</p>
                                </c:when>
                                <c:otherwise>
                                    <ul class="booking-windows">
                                        <c:forEach var="window" items="${availableWindows}">
                                            <c:url var="pickStart" value="/reserve">
                                                <c:param name="locker" value="${lockerDetails.id()}"/>
                                                <c:param name="mode" value="scheduled"/>
                                                <c:param name="start" value="${appTime.localDateTime(window.start())}"/>
                                            </c:url>
                                            <li><a class="button secondary" href="<c:out value='${pickStart}'/>" aria-current="${scheduledStart eq window.start()}">
                                                ${appTime.display(window.start())} – ${appTime.display(window.end())}
                                            </a></li>
                                        </c:forEach>
                                    </ul>
                                    <c:if test="${durationLimit eq 0}">
                                        <p class="muted">Chọn một khung trống để tiếp tục.</p>
                                    </c:if>
                                </c:otherwise>
                            </c:choose>
                        </section>
                    </c:if>
                    <c:if test="${durationLimit gt 0}">
                        <form class="form-stack reserve-duration" action="${ctx}/reserve" method="get">
                            <input type="hidden" name="locker" value="${lockerDetails.id()}">
                            <input type="hidden" name="mode" value="${mode}">
                            <input type="hidden" name="start" value="${start}">
                            <ui:duration value="${duration}" maximum="${durationLimit}"/>
                            <c:if test="${mode eq 'scheduled'}"><p class="muted booking-duration-limit">Tối đa ${appTime.duration(durationLimit)} từ giờ bắt đầu đã chọn.</p></c:if>
                            <button class="button primary full" type="submit">Xem tổng tiền</button>
                        </form>
                    </c:if>
                </c:when>
                <c:otherwise>
                    <div class="receipt-total"><strong>Tổng thanh toán</strong><strong><ui:money value="${quote.amount()}"/></strong></div>
                    <p class="message warning">
                        <strong>Vui lòng trả tủ đúng hạn.</strong>
                        Nếu trả muộn hơn ${overdueGraceMinutes} phút, phí quá hạn là <strong><ui:money value="${lockerDetails.overdue()}"/> / giờ</strong>.
                        Thời gian quá hạn được tính từ lúc hết hạn thuê và làm tròn lên theo giờ.
                    </p>
                    <c:choose>
                        <c:when test="${bankEnabled}">
                            <c:if test="${not bankReady}">
                                <p class="message warning" data-notification="warning">Thanh toán ngân hàng chưa được cấu hình.</p>
                            </c:if>
                        </c:when>
                        <c:when test="${viaPaymentQr}">
                            <p class="message warning" data-notification="warning">Bạn đang ở bước thanh toán QR mô phỏng. Kiểm tra số tiền trước khi xác nhận.</p>
                        </c:when>
                        <c:otherwise>
                            <section class="payment-qr" aria-labelledby="payment-qr-title">
                                <img src="data:image/png;base64,${paymentQrImage}" width="144" height="144"
                                     alt="Mã QR thanh toán mô phỏng">
                                <div>
                                    <h2 id="payment-qr-title">Thanh toán bằng QR</h2>
                                    <p class="muted">Quét QR hoặc mở liên kết để xem và xác nhận giao dịch mô phỏng.</p>
                                    <a class="button secondary" href="<c:out value='${paymentQrUrl}'/>">Mở trang thanh toán QR</a>
                                </div>
                            </section>
                            <p class="muted">Bạn cũng có thể xác nhận trực tiếp bên dưới để nhận PIN và QR mở tủ.</p>
                        </c:otherwise>
                    </c:choose>
                    <form action="${ctx}/reserve" method="post">
                        <ui:csrf/>
                        <input type="hidden" name="locker" value="${lockerDetails.id()}">
                        <input type="hidden" name="minutes" value="${quote.slot().minutes()}">
                        <input type="hidden" name="mode" value="${mode}">
                        <input type="hidden" name="start" value="${start}">
                        <input type="hidden" name="amount" value="${quote.amount()}">
                        <input type="hidden" name="requestId" value="${requestId}">
                        <c:choose>
                            <c:when test="${bankEnabled}">
                                <button class="button primary full" type="submit" ${bankReady ? '' : 'disabled'}>Tạo mã thanh toán VietQR</button>
                            </c:when>
                            <c:otherwise>
                                <button class="button primary full" type="submit">Xác nhận thanh toán mô phỏng</button>
                            </c:otherwise>
                        </c:choose>
                    </form>
                </c:otherwise>
            </c:choose>
        </section>
    </div>
</ui:layout>

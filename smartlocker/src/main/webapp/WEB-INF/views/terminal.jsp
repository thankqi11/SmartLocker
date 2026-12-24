<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Bảng điều khiển tủ" section="terminal">
    <script src="${ctx}/js/jsQR.js" defer></script>
    <script src="${ctx}/js/terminal.js" defer></script>
    <c:if test="${empty current}"><p class="empty">Chưa có cụm tủ để mô phỏng.</p></c:if>
    <c:if test="${not empty current}">
        <div id="terminal">
            <section class="panel card-pad" id="overview">
                <div class="section-head">
                    <h1>Chọn ngăn tủ</h1>
                    <span id="signal" role="status">Đang kết nối…</span>
                </div>
                <div class="station-line"><label for="station">Vị trí</label>
                <select id="station">
                    <c:forEach var="cab" items="${cabinets}">
                        <option value="${cab.id()}" ${cab.id() eq current.id() ? 'selected' : ''}><c:out value="${cab.area()}"/> · <c:out value="${cab.name()}"/></option>
                    </c:forEach>
                </select></div>
                <p class="muted"><c:out value="${current.address()}"/></p>
                <div id="doors">
                    <c:forEach var="row" items="${rows}">
                        <c:forEach var="door" items="${row}">
                            <c:set var="item" value="${door.item()}"/>
                            <c:choose>
                                <c:when test="${empty item}"><span class="blank slot-${door.size()}"></span></c:when>
                                <c:otherwise>
                                    <c:set var="id" value="${item.locker().id()}"/>
                                    <c:set var="opening" value="${openDoors[item.locker().id()]}"/>
                                    <button type="button" class="cell slot-${door.size()} state-${item.state().name()} ${not empty opening ? 'unlocked' : ''}"
                                            data-opening="${opening}" data-pickup="${pickupDoors.contains(id)}"
                                            data-rate="${item.locker().rate()}" data-fee="${item.locker().overdue()}"
                                            data-state="${item.state().name()}" data-advance="${advance.contains(id)}"
                                            data-id="${item.locker().id()}" aria-pressed="false"
                                            ${item.state().name() eq 'MAINTENANCE' or waiting.contains(id) ? 'disabled' : ''}>
                                        <small>${door.size()}</small>
                                        <b><c:out value="${item.locker().code()}"/></b>
                                        <span>${not empty opening ? 'Cửa mở' : waiting.contains(id) ? 'Chờ thanh toán' : item.state().label()}</span>
                                        <c:if test="${not empty opening}"><strong>${pickupDoors.contains(id) ? 'Lấy đồ' : 'Đóng cửa'}</strong></c:if>
                                    </button>
                                </c:otherwise>
                            </c:choose>
                        </c:forEach>
                    </c:forEach>
                </div>
                <div class="touch-foot">
                    <span>Chọn ngăn trống để thuê ngay hoặc ngăn của bạn để sử dụng.</span>
                    <button class="button primary" id="quick">Quét QR mở tủ</button>
                </div>
            </section>
            <section class="panel card-pad" id="workflow" hidden>
                <div class="touch-foot">
                    <h2 id="doorTitle"></h2>
                    <button class="button secondary" id="back">← Sơ đồ</button>
                </div>
                <div id="choices" class="terminal-actions" hidden>
                    <p>Chọn thao tác cho ngăn này</p>
                    <button class="button primary" id="openMode">Mở tủ</button>
                    <button class="button secondary" id="extendMode">Gia hạn</button>
                    <button class="button secondary" id="returnMode">Trả tủ</button>
                </div>
                <div id="hire" hidden>
                    <p id="tariff"></p>
                    <label for="minutes">Thời lượng thuê (phút)</label>
                    <div class="presets">
                        <button data-min="30" class="button secondary">30 phút</button>
                        <button data-min="60" class="button secondary">1 giờ</button>
                        <button data-min="120" class="button secondary">2 giờ</button>
                        <button data-min="180" class="button secondary">3 giờ</button>
                    </div>
                    <div class="stepper">
                        <button class="button secondary" id="less">−10</button>
                        <input type="number" id="minutes" value="60" inputmode="numeric" min="10" max="720" required>
                        <button class="button secondary" id="more">+10</button>
                    </div>
                    <div class="receipt-total"><span>Tổng tiền</span><strong id="total"></strong></div>
                    <p>Thuê từ 10 đến 720 phút, bắt đầu sau khi thanh toán. Không cần đăng ký tài khoản.</p>
                    <button id="invite" class="button primary full">Tạo QR thuê nhanh</button>
                </div>
                <div id="handoff" hidden>
                    <h3>Tiếp tục trên điện thoại</h3>
                    <p id="price"></p>
                    <img id="handoffImage" width="256" height="256" alt="QR thuê nhanh">
                    <p>Dùng camera điện thoại quét mã rồi bấm Tiếp tục. Mã dùng một lần, chưa giữ ngăn.</p>
                    <strong id="countdown"></strong>
                    <p id="localHint" hidden>Địa chỉ localhost chỉ dùng trên máy này. Để quét bằng điện thoại, cần địa chỉ máy chủ truy cập được từ điện thoại.</p>
                    <a id="testLink" class="link" target="_blank" rel="noopener noreferrer">Mở trên máy này để thử</a>
                </div>
                <div id="pickup" hidden>
                    <h3>Cửa đang mở</h3>
                    <p>Hãy lấy hết đồ trong ngăn trước khi xác nhận. Đơn sẽ kết thúc khi bạn đóng cửa.</p>
                    <button id="finish" class="button primary full">Đã lấy hết đồ · Đóng cửa và trả tủ</button>
                </div>
                <div id="extendOptions" hidden>
                    <p id="existingEnd"></p>
                    <label for="extraHours">Thời gian gia hạn</label>
                    <select id="extraHours"></select>
                    <p class="muted">Tổng thời gian thuê tối đa 12 giờ, tùy theo lịch trống.</p>
                    <button id="payExtra" class="button primary full">Thanh toán qua payOS</button>
                </div>
                <div id="auth" hidden>
                <p id="returnHint" hidden>Xác thực để mở cửa lấy đồ. Nếu có phí quá hạn, bạn cần thanh toán trước khi cửa mở.</p>
                <div class="modes" id="methods">
                    <button type="button" id="byPin" class="button primary" aria-pressed="true">PIN / OTP</button>
                    <button type="button" id="byQr" class="button secondary" aria-pressed="false">Quét QR</button>
                </div>
                <form id="unlock" method="post" action="${ctx}/terminal/open">
                    <ui:csrf/>
                    <input type="hidden" name="cabinet" value="${current.id()}">
                    <div id="pinPanel">
                        <label for="doorPin">PIN hoặc OTP 6 chữ số</label>
                        <input id="doorPin" type="password" autocomplete="off" inputmode="numeric" maxlength="6" placeholder="••••••">
                        <div class="keys">
                            <c:forEach begin="1" end="9" var="n"><button type="button" class="button secondary">${n}</button></c:forEach>
                            <button type="button" class="button secondary">Xóa hết</button>
                            <button type="button" class="button secondary">0</button>
                            <button type="button" class="button secondary" aria-label="Xóa số cuối">⌫</button>
                        </div>
                        <button class="button primary full" type="submit">Mở tủ</button>
                    </div>
                    <div id="qrPanel" hidden>
                        <p id="scanHint">Đưa QR mở tủ vào khung hình. Tủ sẽ mở ngay khi mã hợp lệ.</p>
                        <video muted playsinline hidden></video>
                        <button id="camera" type="button" class="button secondary full">Bật camera</button>
                        <label for="photo">Hoặc chọn ảnh QR</label>
                        <input type="file" id="photo" accept="image/*">
                    </div>
                </form>
                </div>
            </section>
            <p id="feedback" role="status" aria-live="polite"></p>
                <dialog id="latePayment" aria-labelledby="lateTitle" class="panel card-pad">
                    <h2 id="lateTitle"><span id="chargeTitle">Phí quá hạn</span> · <span id="lateDoor"></span></h2>
                    <p id="extensionTimes" hidden></p>
                    <strong id="lateAmount"></strong>
                    <p>Quét VietQR bằng ứng dụng ngân hàng để thanh toán qua payOS.</p>
                    <img id="lateImage" alt="VietQR thanh toán phí quá hạn" width="224" height="224">
                    <p id="lateExpiry" class="muted"></p>
                    <p id="lateState" role="status"></p>
                    <button type="button" id="hidePayment" class="button secondary full">Đóng</button>
                </dialog>
        </div>
    </c:if>
</ui:layout>

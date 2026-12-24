<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<button type="button" class="button primary" id="chat-launch" aria-haspopup="dialog" aria-controls="guide-chat">
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" aria-hidden="true">
        <path d="M3 4h18v13H10l-6 4v-4H3zM7 9h10M7 13h6"/>
    </svg>
    Hỏi đáp
</button>
<dialog id="guide-chat" aria-labelledby="chat-title">
    <div class="chat-frame">
        <div class="chat-top">
            <div><strong id="chat-title">Trợ lý SmartLocker</strong><small>Tra cứu hướng dẫn sử dụng</small></div>
            <button type="button" id="chat-close" aria-label="Đóng hộp thoại">×</button>
        </div>
        <div id="chat-log" role="log" aria-live="polite" aria-label="Trao đổi với trợ lý">
            <p class="chat-bubble">Bạn cần hướng dẫn thao tác nào? Mình có thể giải thích cách dùng tủ. Mình không xem được đơn cá nhân.</p>
            <div class="chat-prompts">
                <c:choose>
                    <c:when test="${not empty viewer and viewer.admin()}">
                        <button type="button">Cách xem doanh thu?</button>
                        <button type="button">Cấp lại PIN cho khách thế nào?</button>
                    </c:when>
                    <c:otherwise>
                        <button type="button">Quên PIN thì làm sao?</button>
                        <button type="button">Thuê nhanh không cần tài khoản?</button>
                        <button type="button">Cách gia hạn tại tủ?</button>
                        <button type="button">Trả tủ trễ có mất phí không?</button>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
        <form id="chat-form" method="post" action="${ctx}/chat/ask">
            <ui:csrf/>
            <small>Không nhập PIN, OTP hoặc thông tin cá nhân.</small>
            <div class="chat-input">
                <input name="question" maxlength="400" required autocomplete="off" aria-label="Câu hỏi" placeholder="Hỏi về cách sử dụng tủ…" autofocus>
                <button type="submit" class="button primary">Gửi</button>
            </div>
            <div class="chat-actions">
                <button type="button" id="chat-clear">Xóa trò chuyện</button>
                <a href="${ctx}/support">${empty viewer ? 'Đăng nhập để được hỗ trợ' : 'Liên hệ hỗ trợ'}</a>
            </div>
        </form>
    </div>
</dialog>

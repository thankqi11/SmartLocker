<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Đăng nhập">
    <div class="auth-grid panel">
        <%@ include file="parts/auth-art.jspf" %>
        <section class="auth-content">
            <h1>Đăng nhập</h1>
            <a class="link" href="${ctx}/terminal" target="_blank" rel="noopener">Mở màn hình tủ mô phỏng</a>
            <p class="muted">Truy cập tài khoản SmartLocker của bạn.</p>
            <c:if test="${param.error ne null}">
                <div class="message error" data-notification="error">Email hoặc mật khẩu chưa đúng.</div>
            </c:if>
            <c:if test="${param.logout ne null}">
                <div class="message success" data-notification="success">Bạn đã đăng xuất.</div>
            </c:if>
            <form class="form-stack" action="${ctx}/login" method="post" data-login>
                <ui:csrf/>
                <label>Email
                    <input type="email" name="email" autocomplete="username" maxlength="255" required
                           placeholder="ban@example.com" aria-describedby="login-email-error" value="<c:out value='${loginEmail}'/>">
                </label>
                <span id="login-email-error" class="visually-hidden"></span>
                <div>
                    <label for="login-password">Mật khẩu</label>
                    <div class="password-field">
                        <input id="login-password" type="password" name="password" autocomplete="current-password" required placeholder="Nhập mật khẩu"
                           ${param.error ne null and not empty loginEmail ? 'autofocus' : ''}>
                        <button type="button" data-toggle-password aria-controls="login-password" aria-label="Hiện mật khẩu"
                                aria-pressed="false" title="Hiện mật khẩu" hidden>
                            <svg class="password-eye" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                                 stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                <path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6S2 12 2 12Z"/>
                                <circle cx="12" cy="12" r="2.5"/>
                                <path class="password-eye-slash" d="M3 3l18 18"/>
                            </svg>
                        </button>
                    </div>
                </div>
                <button class="button primary full" type="submit">Đăng nhập</button>
            </form>
            <p class="auth-switch">Bạn chưa có tài khoản? <a href="${ctx}/register">Đăng ký</a></p>
        </section>
    </div>
</ui:layout>

<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Đăng ký">
    <div class="auth-grid panel">
        <%@ include file="parts/auth-art.jspf" %>
        <section class="auth-content">
            <h1>Tạo tài khoản</h1>
            <p class="muted">Đăng ký để đặt tủ và theo dõi đơn thuê.</p>
            <form class="form-stack" action="${ctx}/register" method="post">
                <ui:csrf/>
                <label>Họ và tên
                    <input name="name" maxlength="100" autocomplete="name" value="<c:out value='${fullName}'/>" required>
                </label>
                <label>Email
                    <input name="email" type="email" maxlength="255" autocomplete="email" value="<c:out value='${email}'/>" required>
                </label>
                <label>Số điện thoại <span class="muted">(tùy chọn)</span>
                    <input name="phone" type="tel" maxlength="20" autocomplete="tel" value="<c:out value='${phone}'/>">
                </label>
                <div class="fields two">
                    <label>Mật khẩu
                        <input name="password" type="password" minlength="8" maxlength="72" autocomplete="new-password" required>
                    </label>
                    <label>Nhập lại mật khẩu
                        <input name="confirm" type="password" minlength="8" maxlength="72" autocomplete="new-password" required>
                    </label>
                </div>
                <small class="muted">Mật khẩu cần ít nhất 8 ký tự.</small>
                <button class="button primary full" type="submit">Đăng ký</button>
            </form>
            <p class="auth-switch">Đã có tài khoản? <a href="${ctx}/login">Đăng nhập</a></p>
        </section>
    </div>
</ui:layout>

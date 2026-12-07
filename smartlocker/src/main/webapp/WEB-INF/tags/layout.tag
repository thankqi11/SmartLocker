<%@ tag pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="section" required="false" %>
<%@ attribute name="pageHeading" required="false" %>
<%@ attribute name="pageDescription" required="false" %>
<c:set var="ctx" value="${pageContext.request.contextPath}" scope="request" />
<!doctype html>
<html lang="vi">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#ffffff">
    <title><c:out value="${title}"/> · SmartLocker</title>
    <link rel="stylesheet" href="${ctx}/css/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/css/app.css">
    <script src="${ctx}/js/app.js" defer></script>
</head>
<body>
<header class="site-header ${empty pageHeading ? '' : 'has-page-heading'}">
    <div class="topbar">
        <div class="wrap topbar-inner">
            <a class="brand" href="${ctx}${empty viewer ? '/login' : viewer.admin() ? '/admin' : '/'}">
                <span class="brand-mark" aria-hidden="true"><i></i></span>
                <span>Smart<span class="brand-accent">Locker</span></span>
            </a>
            <c:if test="${not empty viewer}">
                <nav class="top-nav" aria-label="Điều hướng chính">
                    <c:choose>
                        <c:when test="${viewer.admin()}">
                            <a class="${section eq 'dashboard' ? 'selected' : ''}" href="${ctx}/admin">Tổng quan</a>
                            <a class="${section eq 'lockers' ? 'selected' : ''}" href="${ctx}/admin/lockers">Quản lý tủ</a>
                            <a class="${section eq 'orders' ? 'selected' : ''}" href="${ctx}/admin/rentals">Đơn thuê</a>
                        </c:when>
                        <c:otherwise>
                            <a class="${section eq 'find' ? 'selected' : ''}" href="${ctx}/">Tìm tủ</a>
                            <a class="${section eq 'rentals' ? 'selected' : ''}" href="${ctx}/rentals">Đơn của tôi</a>
                        </c:otherwise>
                    </c:choose>
                </nav>
                <div class="account">
                    <span class="account-name"><c:out value="${viewer.name()}"/></span>
                    <form method="post" action="${ctx}/logout">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}">
                        <button type="submit" class="btn-logout">Đăng xuất</button>
                    </form>
                </div>
            </c:if>
            <c:if test="${empty pageHeading}"><ui:clock/></c:if>
        </div>
    </div>
    <c:if test="${not empty pageHeading}">
        <div class="wrap finder-heading">
            <div class="finder-title-row">
                <h1><c:out value="${pageHeading}"/></h1>
                <ui:clock/>
            </div>
            <p class="muted"><c:out value="${pageDescription}"/></p>
        </div>
    </c:if>
</header>
<div class="notification-stack" data-notifications role="region" aria-label="Thông báo"></div>
<template id="notification-template">
    <div class="message notification">
        <span></span>
        <button class="button notification-close" type="button">Đóng</button>
        <progress class="notification-progress" max="5" value="5"
                  aria-label="Thời gian còn lại trước khi thông báo đóng (giây)"></progress>
    </div>
</template>
<main id="main" class="wrap main">
    <c:if test="${not empty notice}">
        <div class="message success" data-notification="success"><c:out value="${notice}"/></div>
    </c:if>
    <c:if test="${not empty errorMessage}">
        <div class="message error" data-notification="error"><c:out value="${errorMessage}"/></div>
    </c:if>
    <jsp:doBody />
</main>
</body>
</html>

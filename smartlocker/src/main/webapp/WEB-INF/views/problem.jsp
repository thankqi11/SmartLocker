<%@ page contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ui" tagdir="/WEB-INF/tags" %>
<ui:layout title="Không thể thực hiện">
    <section class="panel card-pad narrow">
        <h1>Không thể thực hiện</h1>
        <p><c:out value="${problem}"/></p>
        <a class="button primary" href="${ctx}${empty viewer ? '/login' : viewer.admin() ? '/admin' : '/'}">Về trang chính</a>
    </section>
</ui:layout>

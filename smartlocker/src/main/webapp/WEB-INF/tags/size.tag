<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ attribute name="value" required="true" type="java.lang.String" %>
<span class="size-chip" data-size="<c:out value='${value}'/>"><c:out value="${value}"/></span>

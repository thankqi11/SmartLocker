<%@ tag pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ attribute name="value" required="true" type="java.math.BigDecimal" %>
<span class="money">${amountFormat.display(value)}</span>

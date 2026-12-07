<%@ tag pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="system-clock" title="Giờ hệ thống">
    <span class="clock" aria-hidden="true"></span>
    <span class="visually-hidden">Giờ hệ thống</span>
    <time data-clock data-clock-millis="${appTime.clockMillis()}"
          data-clock-zone="<c:out value='${appTime.zoneName()}'/>">${appTime.clockDisplay()}</time>
</div>

<%@ tag pageEncoding="UTF-8" %>
<%@ attribute name="value" required="true" type="java.lang.Integer" %>
<%@ attribute name="maximum" required="true" type="java.lang.Integer" %>
<div class="duration-field" data-duration>
    <label for="booking-minutes">Thời lượng thuê (phút)</label>
    <div class="duration-picker">
        <button type="button" class="button secondary" data-duration-step="-10" aria-label="Giảm 10 phút">−10</button>
        <input id="booking-minutes" name="minutes" type="number" min="10" max="${maximum}" step="1"
               value="${value}" inputmode="numeric" required>
        <button type="button" class="button secondary" data-duration-step="10" aria-label="Tăng 10 phút">+10</button>
    </div>
</div>

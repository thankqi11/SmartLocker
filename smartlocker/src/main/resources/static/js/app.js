"use strict";

const notifications = document.querySelector("[data-notifications]");
const notificationTemplate = document.getElementById("notification-template");

function showNotification(text, tone) {
    const popup = notificationTemplate.content.firstElementChild.cloneNode(true);
    const message = popup.querySelector("span");
    const previousFocus = document.activeElement;
    popup.classList.add(tone);
    message.setAttribute("role", tone === "error" ? "alert" : "status");
    notifications.append(popup);
    message.textContent = text;

    const progress = popup.querySelector("progress");
    const deadline = performance.now() + progress.max * 1000;
    let timeout;
    function updateProgress() {
        const remaining = Math.max(0, deadline - performance.now());
        progress.value = remaining / 1000;
        if (remaining === 0) {
            dismiss();
        } else {
            timeout = window.setTimeout(updateProgress, Math.min(100, remaining));
        }
    }
    function dismiss() {
        window.clearTimeout(timeout);
        if (popup.contains(document.activeElement) && previousFocus?.isConnected) {
            previousFocus.focus({preventScroll: true});
        }
        popup.remove();
    }
    popup.querySelector("button").addEventListener("click", dismiss);
    updateProgress();
    return dismiss;
}

document.querySelectorAll("[data-notification]").forEach(source => {
    showNotification(source.textContent.trim(), source.dataset.notification);
    source.remove();
});

const login = document.querySelector("[data-login]");
if (login) {
    const email = login.elements.email;
    const password = login.elements.password;
    const error = login.querySelector("#login-email-error");
    let dismissError;
    const toggle = login.querySelector("[data-toggle-password]");
    login.noValidate = true;
    toggle.hidden = false;
    toggle.addEventListener("click", () => {
        const visible = password.type === "password";
        password.type = visible ? "text" : "password";
        toggle.setAttribute("aria-pressed", String(visible));
        toggle.title = visible ? "Ẩn mật khẩu" : "Hiện mật khẩu";
    });

    login.addEventListener("submit", event => {
        dismissError?.();
        if (!email.validity.valid || !/\.[a-z]{2,}$/i.test(email.value)) {
            event.preventDefault();
            error.textContent = email.validity.valueMissing ? "Vui lòng nhập email." : "Địa chỉ email không hợp lệ.";
            email.setAttribute("aria-invalid", "true");
            email.focus();
            dismissError = showNotification(error.textContent, "error");
        } else if (!password.validity.valid) {
            event.preventDefault();
            password.focus();
            dismissError = showNotification("Vui lòng nhập mật khẩu.", "error");
        }
    });

    email.addEventListener("input", () => {
        error.textContent = "";
        dismissError?.();
        email.removeAttribute("aria-invalid");
    });
}

const search = document.querySelector("[data-search]");
if (search) {
    const startFields = search.querySelectorAll("[data-start]");
    const updateStart = () => {
        const scheduled = search.querySelector('input[name="mode"]:checked')?.value === "scheduled";
        startFields.forEach(field => {
            const input = field.querySelector("input");
            field.hidden = !scheduled;
            input.required = scheduled;
            input.disabled = !scheduled;
        });
    };
    search.querySelectorAll('input[name="mode"]').forEach(radio => radio.addEventListener("change", updateStart));
    updateStart();
}

document.querySelectorAll("[data-check-all-form]").forEach(form => {
    const all = form.querySelector("[data-check-all]");
    const rows = Array.from(form.querySelectorAll('input[name="ids"]:enabled'));
    const remove = form.elements.namedItem("delete-selected");
    const dialog = form.querySelector("dialog");
    const confirmDelete = dialog.querySelector("[data-confirm-delete]");
    const selectedRows = () => rows.filter(row => row.checked);
    const refresh = () => {
        const count = selectedRows().length;
        all.disabled = rows.length === 0;
        all.checked = count > 0 && count === rows.length;
        remove.disabled = count === 0;
    };
    all.addEventListener("change", () => {
        rows.forEach(row => { row.checked = all.checked; });
        refresh();
    });
    rows.forEach(row => row.addEventListener("change", refresh));
    dialog.querySelector("[data-cancel-delete]").addEventListener("click", () => dialog.close());
    form.addEventListener("submit", event => {
        if (dialog.open && event.submitter === confirmDelete) {
            dialog.close();
            return;
        }
        event.preventDefault();
        const selected = selectedRows();
        if (!selected.length || dialog.open) return;

        dialog.querySelector("[data-delete-count]").textContent = selected.length;
        dialog.querySelector(".locker-delete-codes").replaceChildren(...selected.map(row => {
            const item = document.createElement("li");
            item.textContent = row.dataset.lockerCode;
            return item;
        }));
        dialog.showModal();
    });
    refresh();
});

document.querySelectorAll("[data-clear-form]").forEach(form => {
    const clear = form.querySelector("[data-clear-inputs]");
    const fields = form.querySelectorAll("[data-clear-field]");
    clear.hidden = false;
    clear.addEventListener("click", () => {
        fields.forEach(field => { field.value = ""; });
        fields[0]?.focus();
    });
});

document.querySelectorAll("[data-confirm]").forEach(form => {
    form.addEventListener("submit", event => {
        if (!window.confirm(form.dataset.confirm)) {
            event.preventDefault();
        }
    });
});

document.querySelectorAll("[data-copy-pin]").forEach(button => {
    button.addEventListener("click", async () => {
        const pin = button.closest(".pin-block").querySelector("[data-pin]");
        try {
            await navigator.clipboard.writeText(pin.textContent.trim());
            showNotification("Đã sao chép PIN.", "success");
        } catch {
            const selection = window.getSelection();
            const range = document.createRange();
            range.selectNodeContents(pin);
            selection.removeAllRanges();
            selection.addRange(range);
            showNotification("Hãy sao chép mã PIN đang được chọn.", "warning");
        }
    });
});

const qrForm = document.querySelector("[data-qr-form]");
function readQr() {
    const match = /^#qr=([0-9a-f-]{36})$/.exec(window.location.hash);
    if (qrForm && match) {
        qrForm.querySelector("[data-qr-token]").value = match[1];
        qrForm.hidden = false;
        qrForm.scrollIntoView({ block: "nearest" });
    }
}
readQr();
window.addEventListener("hashchange", readQr);

function updateRentalTimers(now) {
    let refresh = false;
    for (const timer of document.querySelectorAll(".rental-time")) {
        const start = Number(timer.dataset.start);
        const end = Number(timer.dataset.end);
        const waiting = now < start;
        const expired = now >= end;
        const phase = waiting ? "waiting" : expired ? "expired" : end - now <= 600000 ? "soon" : "active";
        // Ask the server once at expiry to re-evaluate the status and the current filter.
        if (expired && timer.dataset.phase && timer.dataset.phase !== phase) refresh = true;
        timer.dataset.phase = phase;
        if (expired && timer.dataset.inUse !== "true") {
            timer.textContent = "Đã hết thời gian nhận tủ";
            continue;
        }
        const seconds = expired ? Math.floor((now - end) / 1000) : Math.ceil(((waiting ? start : end) - now) / 1000);
        const days = Math.floor(seconds / 86400);
        const duration = [Math.floor(seconds / 3600) % 24, Math.floor(seconds / 60) % 60, seconds % 60]
            .map(value => String(value).padStart(2, "0")).join(":");
        const label = waiting ? "Bắt đầu sau" : expired ? "Quá hạn" : "Còn lại";
        timer.textContent = label + " " + (days ? days + " ngày " : "") + duration;
    }
    if (refresh) window.refreshDoors?.();
}

const clock = document.querySelector("[data-clock]");
if (clock) {
    let offset = Number(clock.dataset.clockMillis) - Date.now();
    let formatter;
    try {
        formatter = new Intl.DateTimeFormat("vi-VN", {
            timeZone: clock.dataset.clockZone,
            hourCycle: "h23",
            hour: "2-digit",
            minute: "2-digit",
            second: "2-digit"
        });
    } catch (error) {
        if (!(error instanceof RangeError)) {
            throw error;
        }
        // Keep the server-rendered time when this browser cannot format the configured zone.
    }
    const rentals = document.querySelector(".rental-list");
    const tick = () => {
        const now = Date.now() + offset;
        if (formatter) clock.textContent = formatter.format(now);
        if (rentals) updateRentalTimers(now);
    };
    if (rentals) {
        document.addEventListener("rentalsUpdated", event => {
            if (Number.isFinite(event.detail)) offset = event.detail - Date.now();
            tick();
        });
        document.addEventListener("visibilitychange", () => {
            if (!document.hidden) {
                tick();
                window.refreshDoors?.();
            }
        });
    }
    tick();
    window.setInterval(tick, 1000);
}

const paymentForm = document.querySelector("[data-payment-status]");
if (paymentForm) {
    const message = document.querySelector("[data-payment-message]");
    const button = paymentForm.querySelector('button[type="submit"]');
    const waiting = "Đang chờ payOS xác nhận giao dịch.";
    const retrying = "Tạm thời chưa kiểm tra được giao dịch. SmartLocker sẽ thử lại.";
    let timer;
    let checking = false;
    let finished = false;

    function showStatus(text) {
        if (message.textContent !== text) {
            message.textContent = text;
            showNotification(text, text === waiting ? "info" : "warning");
        }
    }

    async function checkPayment() {
        if (checking || finished || document.hidden) {
            return;
        }
        checking = true;
        button.disabled = true;
        let nextDelay = 5000;
        try {
            const response = await fetch(paymentForm.dataset.paymentStatus, {
                method: "POST",
                body: new URLSearchParams(new FormData(paymentForm)),
                headers: { Accept: "application/json" },
                redirect: "manual"
            });
            if (response.type === "opaqueredirect" || response.status === 401 || response.status === 403) {
                finished = true;
                showStatus("Bấm Kiểm tra giao dịch để tiếp tục xác minh phiên đăng nhập.");
                return;
            }
            if (!response.ok) {
                throw new Error("Payment status request failed");
            }
            const result = await response.json();
            if (result.location) {
                finished = true;
                window.location.replace(result.location);
                return;
            }
            if (result.status === "retry") {
                nextDelay = 10000;
                showStatus(retrying);
            } else {
                showStatus(waiting);
            }
        } catch {
            nextDelay = 10000;
            showStatus(retrying);
        } finally {
            checking = false;
            button.disabled = false;
            if (!finished && !document.hidden) {
                timer = window.setTimeout(checkPayment, nextDelay);
            }
        }
    }

    paymentForm.addEventListener("submit", () => {
        finished = true;
        window.clearTimeout(timer);
    });
    document.addEventListener("visibilitychange", () => {
        window.clearTimeout(timer);
        if (!document.hidden) {
            checkPayment();
        }
    });
    timer = window.setTimeout(checkPayment, 2000);
}

document.querySelectorAll("[data-duration]").forEach(picker => {
    const input = picker.querySelector("input");
    const minimum = Number(input.min);
    const maximum = Number(input.max);
    const buttons = picker.querySelectorAll("[data-duration-step]");

    const defaultMinutes = Number(input.defaultValue);

    function updateDuration() {
        const value = input.valueAsNumber;
        buttons.forEach(button => {
            const step = Number(button.dataset.durationStep);
            button.disabled = step < 0 ? value <= minimum : value >= maximum;
        });
    }

    buttons.forEach(button => button.addEventListener("click", () => {
        const value = Number.isFinite(input.valueAsNumber) ? input.valueAsNumber : defaultMinutes;
        const next = Math.round(value + Number(button.dataset.durationStep));
        input.value = String(Math.min(maximum, Math.max(minimum, next)));
        updateDuration();
    }));
    input.addEventListener("input", updateDuration);
    updateDuration();
});

(() => {
    const entry = document.getElementById('guestEntry');
    if (entry) {
        const match = /^#(claim|resume)=([a-f0-9-]{36})$/.exec(location.hash);
        if (!match) return;
        const resume = match[1] === 'resume';
        entry.action = new URL(match[1], entry.action);
        entry.elements.namedItem('key').value = match[2];
        document.getElementById('guestTitle').textContent = resume ? 'Mở lại đơn thuê' : 'Tiếp nhận yêu cầu thuê tủ';
        document.getElementById('guestHint').textContent = resume ? 'Chỉ tiếp tục trên thiết bị cá nhân.' :
            'Mã chỉ dùng được một lần. Bấm tiếp tục để xem thông tin và thanh toán trên điện thoại.';
        entry.hidden = false;
        history.replaceState(null, '', location.pathname);
    }
    const form = document.querySelector('[data-otp]');
    if (!form) return;
    const output = form.querySelector('output'), button = form.querySelector('button');
    let timer, generation = 0;
    const hide = () => {
        generation++;
        clearInterval(timer);
        output.textContent = '';
        button.textContent = 'Lấy OTP';
    };
    form.onsubmit = async e => {
        e.preventDefault();
        if (output.textContent) return hide();
        const current = ++generation;
        button.disabled = true;
        try {
            const res = await fetch(form.action, {method:'POST',body:new URLSearchParams(new FormData(form))});
            const data = await res.json();
            if (generation !== current) return;
            button.textContent = 'Ẩn mã';
            if (!res.ok) {output.textContent = data.error; button.textContent = 'Đóng'; return;}
            const end = Date.now() + 180000;
            const draw = () => {
                const left = Math.ceil((end - Date.now())/1000);
                if (left < 1) return hide();
                output.textContent = data.otp + ' · ' + left + ' giây hoặc đến khi dùng';
            };
            draw();
            timer = setInterval(draw,1000);
        } catch {output.textContent = 'Không lấy được mã. Hãy tải lại trang.';button.textContent='Đóng';}
        finally { button.disabled = false; }
    };
    window.addEventListener('pagehide',hide);
    form.closest('.stack')?.addEventListener('submit', e => { if (e.target !== form) hide(); });
})();

document.querySelector('[data-copy-guest]')?.addEventListener('click', async event => {
    const button = event.currentTarget;
    try {
        await navigator.clipboard.writeText(button.previousElementSibling.href);
        button.textContent = 'Đã sao chép';
    } catch {
        button.textContent = 'Nhấn giữ liên kết để sao chép';
    }
});

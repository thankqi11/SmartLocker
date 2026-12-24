(() => {
    const form = document.querySelector('#web-push');
    const button = form.querySelector('#subscribe');
    const message = form.querySelector('output');
    if (!window.isSecureContext) {
        message.textContent = 'Cần HTTPS trên điện thoại. Trên máy chạy SmartLocker, bạn có thể dùng localhost.';
        return;
    }
    if (!navigator.serviceWorker || !window.PushManager || !window.Notification) {
        message.textContent = 'Trình duyệt này chưa hỗ trợ Web Push.';
        return;
    }
    if (!form.dataset.public) {
        message.textContent = 'Máy chủ chưa sẵn sàng gửi thông báo.';
        return;
    }
    const key = Uint8Array.from(atob(form.dataset.public.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0));
    button.disabled = false;
    button.addEventListener('click', async () => {
        button.disabled = true;
        message.textContent = 'Đang đăng ký…';
        try {
            if (await Notification.requestPermission() !== 'granted') {
                message.textContent = 'Hãy cho phép thông báo trong cài đặt trang web của trình duyệt.';
                return;
            }
            await navigator.serviceWorker.register(form.dataset.root + '/locker-sw.js');
            const registration = await navigator.serviceWorker.ready;
            const manager = registration.pushManager;
            const previous = await manager.getSubscription();
            if (previous && String(new Uint8Array(previous.options.applicationServerKey)) !== String(key))
                await previous.unsubscribe();
            const result = await manager.subscribe({userVisibleOnly: true, applicationServerKey: key});
            const {endpoint, keys} = result.toJSON();
            for (const [name,value] of Object.entries({enable:'true', endpoint, key:keys.p256dh, auth:keys.auth})) {
                const input = document.createElement('input');
                Object.assign(input, {type:'hidden', name, value});
                form.append(input);
            }
            form.submit();
        } catch {
            message.textContent = 'Đăng ký chưa thành công. Hãy kiểm tra kết nối và quyền thông báo.';
        } finally {
            button.disabled = false;
        }
    });
})();

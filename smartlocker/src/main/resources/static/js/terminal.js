(() => {
    const el = id => document.getElementById(id);
    const form = el('unlock');
    if (!form) return;
    const pin = el('doorPin'), video = form.querySelector('video');
    const msg = el('feedback'), station = el('station'), dialog = el('latePayment');
    const money = value => Number(value).toLocaleString('vi-VN') + ' ₫';
    const current = () => el('doors').querySelector('[data-id="' + selected + '"]');
    const title = () => 'Ngăn ' + current().querySelector('b').textContent;
    let selected, stream, timer, idle, interval, clearMessage, ticket, preview;
    let busy = false, generation = 0, operation, section, originalState;
    function feedback(text, success = false) {
        clearTimeout(clearMessage);
        msg.textContent = text;
        msg.classList.toggle('success', success);
        if (text) clearMessage = setTimeout(() => msg.textContent = '', 6500);
    }
    function resetIdle() {
        clearTimeout(idle);
        if (!['overview','handoff'].includes(section))
            idle = setTimeout(() => busy || dialog.open ? resetIdle() : home(), 60000);
    }
    ['pointerdown','keydown'].forEach(type => document.addEventListener(type,resetIdle));
    function show(id, heading) {
        section = id;
        stop();
        pin.value = '';
        feedback('');
        el('overview').hidden = id !== 'overview';
        el('workflow').hidden = id === 'overview';
        for (const part of ['choices','auth','hire','handoff','pickup','extendOptions'])
            el(part).hidden = id !== part;
        el('doorTitle').textContent = heading || '';
        window.scrollTo(0,0);
        resetIdle();
    }
    function home() {
        clearInterval(interval);
        if (ticket) post('invite/status', {key:ticket,cancel:true}).catch(() => {});
        el('handoffImage').removeAttribute('src');
        el('lateAmount').textContent = '';
        el('extensionTimes').textContent = '';
        el('testLink').removeAttribute('href');
        el('existingEnd').textContent = '';
        el('extraHours').replaceChildren();
        selected = preview = ticket = operation = null;
        show('overview');
    }
    function action(name) {
        if (busy) return;
        operation = name;
        show('auth', selected ? title() + ' · ' + el(name + 'Mode').textContent : 'Quét QR mở tủ');
        el('methods').hidden = !selected;
        el('returnHint').hidden = name !== 'return';
        el('scanHint').textContent = name === 'extend' ? 'Quét QR mở tủ để xem thời gian có thể gia hạn.'
            : name === 'return' ? 'Quét QR mở tủ để trả tủ và lấy đồ.' : 'Đưa QR mở tủ vào khung hình. Cửa sẽ mở khi mã hợp lệ.';
        form.querySelector('[type=submit]').textContent = name === 'open' ? 'Mở tủ' :
            name === 'extend' ? 'Xem thời gian gia hạn' : 'Xác thực trả tủ';
        mode(!selected);
    }
    el('back').onclick = () => {if (!busy) home();};
    el('quick').onclick = () => action('open');
    for (const name of ['open','extend','return']) el(name+'Mode').onclick = () => action(name);
    station.onchange = () => location.assign(location.pathname + '?cabinet=' + station.value);
    el('doors').onclick = event => {
        const button = event.target.closest('button');
        if (!button || button.disabled || busy) return;
        const data = button.dataset;
        selected = data.id;
        originalState = data.state + ':' + data.opening;
        if (data.opening) {
            if (data.pickup === 'true') show('pickup',title());
            else run('close', {opening:data.opening});
        } else if (data.state === 'AVAILABLE') {
            show('hire',title() + ' · Size ' + button.querySelector('small').textContent);
            el('tariff').textContent = money(data.rate) + '/giờ · Quá hạn ' + money(data.fee) + '/giờ';
            el('minutes').value = 60;
            quote();
        } else if (data.advance === 'true') action('open');
        else show('choices',title());
    };
    document.addEventListener('doorsChanged', () => {
        if (!selected || busy || dialog.open) return;
        const button = current();
        if (!button || button.disabled || originalState !== button.dataset.state + ':' + button.dataset.opening) {
            home();
            feedback('Trạng thái ngăn đã thay đổi. Hãy kiểm tra sơ đồ.',true);
        }
    });
    setInterval(() => { if (section === 'overview') window.refreshDoors(); }, 30000);
    const minutes = el('minutes');
    function quote() {
        el('total').textContent = minutes.validity.valid ? money(Math.round(current().dataset.rate*minutes.value/60)) : '—';
    }
    minutes.oninput = quote;
    for (const button of document.querySelectorAll('[data-min]'))
        button.onclick = () => {minutes.value = button.dataset.min; quote();};
    for (const [id,delta] of [['less',-10],['more',10]])
        el(id).onclick = () => {minutes.value = Math.max(10, Math.min(720, Number(minutes.value)+delta));quote();};
    el('invite').onclick = () => { if (minutes.reportValidity()) run('invite',{minutes:minutes.value}); };
    function handoff(data) {
        ticket = data.key;
        show('handoff',title());
        el('price').textContent = minutes.value + ' phút · ' + money(data.amount);
        el('handoffImage').src = 'data:image/png;base64,' + data.image;
        el('localHint').hidden = !['localhost','127.0.0.1','[::1]'].includes(new URL(data.url).hostname);
        el('testLink').href = data.url;
        el('testLink').hidden = el('localHint').hidden;
        const end = Date.now()+180000;
        el('countdown').textContent = '03:00';
        interval = setInterval(async () => {
            const s = Math.ceil((end-Date.now())/1000);
            if (s <= 0) {home();feedback('QR đã hết hạn. Hãy chọn lại ngăn.');return;}
            el('countdown').textContent = new Date(s*1000).toISOString().slice(14,19);
            if (s%2) return;
            try {
                const result = await post('invite/status',{key:data.key});
                if (ticket === data.key && !result.active) {home();feedback('QR đã đóng. Tiếp tục trên điện thoại.',true);}
            } catch { /* The server also enforces the expiry. */ }
        },1000);
    }
    function options(data) {
        preview = data.preview;
        show('extendOptions',title() + ' · Gia hạn');
        el('existingEnd').textContent = 'Hạn trả hiện tại ' + data.end;
        el('extraHours').replaceChildren();
        for (let h=1;h<=Number(data.limit);h++) {
            if (Number(data.pending) && Number(data.pending)!==h) continue;
            el('extraHours').add(new Option(h+' giờ · '+money(h*data.rate),h));
        }
    }
    el('payExtra').onclick = () => run('extend',{hours:el('extraHours').value,preview});
    el('finish').onclick = () => run('close',{opening:current().dataset.opening,collected:true});
    async function post(command,params) {
        const body = new URLSearchParams(new FormData(form));
        if (selected) body.set('locker',selected);
        for (const [key,value] of Object.entries(params)) body.set(key,value);
        const response = await fetch(new URL(command,form.action),{method:'POST',body,signal:AbortSignal.timeout(20000)});
        if (!(response.headers.get('content-type') || '').includes('json')) throw new Error('Phiên đã hết hạn. Vui lòng tải lại trang.');
        const data = await response.json();
        if (!response.ok) throw new Error(data.error || 'Không thể thực hiện thao tác.');
        return data;
    }
    function unlock(secret) {run(operation,{secret});}
    async function run(command,params) {
        if (busy) return;
        stop();
        busy = true;
        pin.value = '';
        feedback('Đang xác nhận…',true);
        try {
            const data = await post(command,params);
            if (command === 'invite') return handoff(data);
            if (data.preview) return options(data);
            if (data.payment) {home();showPayment(data);return;}
            home();
            await window.refreshDoors();
            if (command === 'close') feedback(params.collected ? 'Đã trả tủ '+data.code+'. Cảm ơn bạn!' :
                'Đã đóng cửa '+data.code+'. Đơn thuê vẫn tiếp tục.', true);
            else if (command === 'return' || command === 'collect')
                feedback('Đã mở '+data.code+'. Lấy hết đồ rồi chọn ngăn đang mở để hoàn tất trả tủ.',true);
            else feedback('Đã mở '+data.code+'. Chạm ngăn để đóng cửa sau khi sử dụng.',true);
        } catch (error) {
            feedback(error.name === 'Error' ? error.message : 'Kiểm tra lại trạng thái trước khi thử lại.');
            await window.refreshDoors();
        } finally {busy = false;}
    }
    home();
    form.querySelector('.keys').onclick = event => {
        if (!event.target.matches('button') || busy) return;
        const key = event.target.textContent;
        pin.value = key === 'Xóa hết' ? '' : key === '⌫' ? pin.value.slice(0,-1) : (pin.value + key).slice(0,6);
    };
    pin.oninput = () => pin.value = pin.value.replace(/\D/g, '').slice(0,6);
    form.onsubmit = event => {
        event.preventDefault();
        if (!current()) return feedback('Hãy chọn ngăn trên sơ đồ.');
        if (pin.value.length !== 6) return feedback('Nhập đủ 6 chữ số.');
        unlock(pin.value);
    };
    el('hidePayment').onclick = () => dialog.close();
    function showPayment(data) {
        const expires = Date.now() + Number(data.remaining);
        const state = el('lateState'), image = el('lateImage');
        let poll, expiry, finished = false, closed = false;
        const renewal = Boolean(data.hours);
        const retry = renewal ? 'Gia hạn' : 'Trả tủ';
        el('chargeTitle').textContent = renewal ? 'Gia hạn ' + data.hours + ' giờ' : 'Phí quá hạn';
        image.alt = renewal ? 'VietQR thanh toán gia hạn' : 'VietQR thanh toán phí quá hạn';
        el('extensionTimes').hidden = !renewal;
        el('extensionTimes').textContent = renewal ? 'Hạn hiện tại ' + data.oldEnd + '\nHạn mới ' + data.newEnd : '';
        el('lateDoor').textContent = data.code;
        el('lateAmount').textContent = Number(data.amount).toLocaleString('vi-VN') + ' ₫';
        el('lateExpiry').textContent = 'Hạn thanh toán ' + data.expires;
        const waiting = renewal ? 'Đang chờ thanh toán. Đơn thuê sẽ tự động gia hạn khi nhận đủ tiền.' : 'Đang chờ thanh toán. Sau khi thanh toán, lấy hết đồ và đóng cửa để hoàn tất.';
        const expired = 'QR đã hết hạn. Không chuyển thêm tiền. Đang kiểm tra giao dịch…';
        function expire() {
            image.hidden = true;
            state.textContent = expired;
        }
        image.hidden = false;
        state.textContent = waiting;
        if (expires > Date.now()) {
            image.src = 'data:image/png;base64,' + data.image;
            expiry = setTimeout(expire, expires - Date.now());
        } else expire();
        feedback('');
        dialog.onclose = () => {
            closed = true;
            clearTimeout(poll);
            clearTimeout(expiry);
            image.removeAttribute('src');
            if (!finished) feedback('Chưa xác nhận thanh toán. Nếu chưa chuyển tiền, hãy chọn ' + retry + ' và xác thực lại để xem QR.');
        };
        dialog.showModal();
        async function check() {
            if (closed || !dialog.open) return;
            const body = new FormData(form);
            body.set('payment',data.payment);
            body.set('token',data.token);
            try {
                const response = await fetch(new URL('payment',form.action), {
                    method:'POST', body:new URLSearchParams(body), signal:AbortSignal.timeout(16000)
                });
                const result = await response.json();
                if (closed || !dialog.open) return;
                if (!response.ok) throw new Error();
                if (result.state !== 'PENDING') {
                    finished = true;
                    dialog.close();
                    home();
                    if (result.state === 'BOOKED') {
                        if (!renewal) return run('collect',{payment:data.payment,token:data.token});
                        feedback('Đã gia hạn tủ ' + data.code + ' thêm ' + data.hours + ' giờ. Hạn mới ' + data.newEnd + '.', true);
                    } else if (result.state === 'REVIEW') {
                        feedback('Giao dịch cần đối soát. Không thanh toán lại. Hãy liên hệ quản trị viên.');
                    } else {
                        feedback('Giao dịch đã hủy hoặc hết hạn. Hãy chọn ' + retry + ' và xác thực lại.');
                    }
                    return window.refreshDoors();
                }
                state.textContent = Date.now() >= expires ? expired : waiting;
            } catch {
                if (closed || !dialog.open) return;
                state.textContent = 'Chưa xác nhận được giao dịch. Hệ thống sẽ thử lại. Nếu đã chuyển tiền, không thanh toán lại.';
            }
            poll = setTimeout(check, 4000);
        }
        poll = setTimeout(check, 2000);
    }
    function stop() {
        generation++;
        clearTimeout(timer);
        stream?.getTracks().forEach(track => track.stop());
        stream = video.srcObject = null;
        video.hidden = true;
        el('camera').textContent = 'Bật camera';
    }
    function mode(qr) {
        stop();
        pin.value = '';
        feedback('');
        el('pinPanel').hidden = qr;
        el('qrPanel').hidden = !qr;
        [el('byPin'), el('byQr')].forEach((b,i) => {
            const active = Boolean(i) === qr;
            b.className = 'button ' + (active ? 'primary' : 'secondary');
            b.setAttribute('aria-pressed', String(active));
        });
    }
    el('byPin').onclick = () => mode(false);
    el('byQr').onclick = () => mode(true);
    const canvas = document.createElement('canvas');
    function scan(image, w, h) {
        const scale = Math.min(1, 1200 / Math.max(w,h));
        canvas.width = w * scale;
        canvas.height = h * scale;
        const ctx = canvas.getContext('2d', {willReadFrequently:true});
        ctx.drawImage(image,0,0,canvas.width,canvas.height);
        const pixels = ctx.getImageData(0,0,canvas.width,canvas.height);
        const result = jsQR(pixels.data,pixels.width,pixels.height);
        if (!result) return false;
        if (!/^https?:\/\/[^?#\s]+\/rentals\/\d+#qr=[a-f0-9-]{36}$/.test(result.data)) {
            stop();
            feedback('Hãy dùng QR mở tủ, không dùng QR thanh toán.');
        } else unlock(result.data);
        return true;
    }
    el('camera').onclick = async () => {
        if (stream || busy) return stop();
        const version = ++generation;
        try {
            const source = await navigator.mediaDevices.getUserMedia({video:{facingMode:'environment'}});
            if (version !== generation) return source.getTracks().forEach(track => track.stop());
            stream = video.srcObject = source;
            video.hidden = false;
            await video.play();
            if (version !== generation) return;
            el('camera').textContent = 'Tắt camera';
            feedback('');
            function frame() {
                if (version !== generation) return;
                if (video.readyState >= 2 && scan(video,video.videoWidth,video.videoHeight)) return;
                timer = setTimeout(frame,250);
            }
            frame();
        } catch {
            if (version === generation) {
                stop();
                feedback('Không mở được camera. Hãy cấp quyền trên localhost hoặc HTTPS, hoặc chọn ảnh QR.');
            }
        }
    };
    el('photo').onchange = async event => {
        const file = event.target.files[0];
        event.target.value = '';
        if (!file || busy) return;
        stop();
        const version = generation;
        try {
            const image = await createImageBitmap(file);
            if (version === generation && !scan(image,image.width,image.height)) feedback('Không tìm thấy QR trong ảnh.');
            image.close();
        } catch { feedback('Không đọc được ảnh. Hãy chọn ảnh rõ hơn.'); }
    };
    window.addEventListener('pagehide', () => {dialog.close();home();});
    document.addEventListener('visibilitychange', () => { if (document.hidden) { stop(); pin.value = ''; } });
})();

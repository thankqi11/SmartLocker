(() => {
    const root = document.currentScript.dataset.root;
    const path = location.pathname.slice(root.length);
    const target = document.querySelector('#support-list, #conversation, #doors, .map-panel, .rental-list, .metrics, [data-rental-door], [data-credential-door], #delete-lockers');
    if (!target && !path.startsWith('/admin/rentals')) return;
    const url = new URL(root + '/live', location.href);
    url.protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const signal = document.querySelector('#signal');
    let socket, reconnect, timer, pending, active = true, failures = 0;
    window.refreshDoors = refresh;
    function notifyOpened(id) {
        const badge = document.querySelector('[data-credential-door="' + id + '"]');
        if (badge) badge.textContent = 'Đã mở tủ';
    };
    async function refresh() {
        const credential = document.querySelector('[data-current-door]');
        pending?.abort();
        const request = pending = new AbortController();
        try {
            if (credential) {
                const status = await fetch(root + '/rentals/' + credential.dataset.currentDoor + '/assignment',
                    {signal:request.signal,cache:'no-store'});
                if (!status.ok || status.redirected) return;
                const result = await status.json();
                if (request.signal.aborted) return;
                credential.textContent = result.code;
                document.querySelector('[data-credential-door]').dataset.credentialDoor = result.door;
                document.querySelector('#credential-notice').textContent = result.notice;
                return;
            }
            const response = await fetch(location.pathname + location.search, {signal:request.signal,cache:'no-store'});
            if (!response.ok || response.url.endsWith('/login') || request.signal.aborted) return;
            const body = await response.text();
            if (request.signal.aborted) return;
            const doc = new DOMParser().parseFromString(body,'text/html');
            for (const selector of ['#support-list','#conversation','#assignment','[data-rental-door]','#doors','.map-panel','.metrics','.rental-list','.page-head .status','aside .stack','.detail-grid aside','.detail-grid .facts']) {
                const old = document.querySelector(selector), fresh = doc.querySelector(selector);
                if (old && fresh && old.innerHTML !== fresh.innerHTML) {
                    old.replaceChildren(...fresh.childNodes);
                    if (selector === '.rental-list') {
                        const serverTime = Number(doc.querySelector('[data-clock]')?.dataset.clockMillis);
                        document.dispatchEvent(new CustomEvent('rentalsUpdated', { detail: serverTime }));
                    }
                    if (fresh.dataset.rentalDoor) old.dataset.rentalDoor = fresh.dataset.rentalDoor;
                    if (selector === '#doors') {

                        document.dispatchEvent(new Event('doorsChanged'));
                    }
                }
            }
            if (document.querySelector('#conversation') && !doc.querySelector('#reply')) document.querySelector('#reply')?.remove();
            if (path === '/admin/rentals') {
                const table = doc.querySelector('main .table-responsive');
                if (table) document.querySelector('main .table-responsive')?.replaceWith(table);
            }
            for (const box of document.querySelectorAll('#delete-lockers input[name=ids]')) {
                const fresh = doc.querySelector('#delete-lockers input[name=ids][value="' + box.value + '"]');
                if (!fresh) continue;
                const status = fresh.closest('tr').querySelector('.status');
                if (status) box.closest('tr').querySelector('.status')?.replaceWith(status);
                box.disabled = fresh.disabled;
                if (box.disabled && box.checked) { box.checked = false; box.dispatchEvent(new Event('change',{bubbles:true})); }
            }
        } catch (err) {
            if (!request.signal.aborted && active) setTimeout(schedule,3000);
        }
    }
    function schedule() { clearTimeout(timer); timer = setTimeout(refresh,180); }
    function connect() {
        if (!active) return;
        const ws = socket = new WebSocket(url);
        ws.onopen = () => {
            if (signal) { signal.textContent = '● Trực tuyến'; signal.className = 'online'; }
            if (failures || signal || document.querySelector('[data-current-door]')) schedule();
            failures = 0;
        };
        ws.onmessage = ({data}) => {
            if (/^opened:\d+$/.test(data)) notifyOpened(data.split(':')[1]);
            schedule();
        };
        ws.onclose = () => {
            if (!active || socket !== ws) return;
            if (signal) { signal.textContent = 'Đang kết nối lại…'; signal.className = ''; }
            reconnect = setTimeout(connect, Math.min(15000,1000 * 2 ** failures++));
        };
    }
    window.addEventListener('pagehide', () => {
        active = false;
        clearTimeout(timer); clearTimeout(reconnect); pending?.abort(); socket?.close();
    });
    window.addEventListener('pageshow', e => { if (e.persisted) { active = true; failures++; connect(); } });
    connect();
})();

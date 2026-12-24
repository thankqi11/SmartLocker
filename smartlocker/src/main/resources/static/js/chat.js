(() => {
    const dialog = document.getElementById('guide-chat');
    const form = document.getElementById('chat-form');
    const log = document.getElementById('chat-log');
    const input = form.elements.question;
    const prompts = log.querySelector('.chat-prompts');
    const controls = [input, form.querySelector('[type=submit]'), ...prompts.children];
    let pending;
    function append(parent, tag, text, css = '') {
        const node = document.createElement(tag);
        node.className = css;
        node.textContent = text;
        parent.append(node);
        return node;
    }
    function showReply(response) {
        const box = append(log, 'div', '', 'chat-bubble chat-turn');
        append(box, 'div', response.answer);
        if (response.mode === 'rag') {
            const ref = append(box, 'details', '');
            append(ref, 'summary', 'Nguồn · ' + response.source);
            append(ref, 'p', response.excerpt);
        } else if (response.source) {
            append(box, 'small', 'Trích hướng dẫn · ' + response.source);
        }
    }
    async function ask(text) {
        const question = text.trim();
        if (pending || !question) return;
        input.value = question;
        const data = new URLSearchParams(new FormData(form));
        input.value = '';
        const request = pending = new AbortController();
        const timeout = setTimeout(() => request.abort(), 32000);
        controls.forEach(c => c.disabled = true);
        append(log, 'div', question, 'chat-bubble chat-turn chat-mine');
        const status = append(log, 'small', 'Đang tra cứu hướng dẫn…', 'chat-turn');
        log.scrollTop = log.scrollHeight;
        try {
            const reply = await fetch(form.action, {method:'POST', body:data, signal:request.signal});
            if (reply.redirected || !reply.ok) throw new Error('Request failed');
            const result = await reply.json();
            if (pending === request) showReply(result);
        } catch {
            if (pending === request) showReply({answer:'Chưa lấy được hướng dẫn. Hãy thử lại hoặc tải lại trang nếu phiên đã hết hạn.'});
        } finally {
            clearTimeout(timeout);
            status.remove();
            if (pending === request) {
                pending = null;
                controls.forEach(c => c.disabled = false);
                log.scrollTop = log.scrollHeight;
                if (dialog.open) input.focus({preventScroll:true});
            }
        }
    }
    document.getElementById('chat-launch').onclick = () => dialog.showModal();
    document.getElementById('chat-close').onclick = () => dialog.close();
    document.getElementById('chat-clear').onclick = () => {
        pending?.abort();
        pending = null;
        controls.forEach(c => c.disabled = false);
        log.querySelectorAll('.chat-turn').forEach(node => node.remove());
        input.value = '';
        input.focus();
    };
    prompts.addEventListener('click', e => {
        if (e.target.matches('button')) ask(e.target.textContent);
    });
    form.addEventListener('submit', e => {
        e.preventDefault();
        ask(input.value);
    });
})();

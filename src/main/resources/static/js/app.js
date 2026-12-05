(() => {
  const $ = id => document.getElementById(id);
  const list = $('chatList'), threadIn = $('threadIn'), thread = $('thread'),
        input = $('input'), sendBtn = $('send');
  let chats = [], currentId = null, busy = false;

  async function api(url, opts = {}) {
    const res = await fetch(url, opts);
    if (res.status === 401) { location.href = '/login.html'; throw new Error('Not logged in'); }
    if (!res.ok) {
      let m = 'Something went wrong (' + res.status + ').';
      try { const j = await res.json(); m = j.message || m; } catch (e) {}
      throw new Error(m);
    }
    const text = await res.text();
    return text ? JSON.parse(text) : null;
  }
  const json = body => ({ method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });

  /* ---- tiny, safe markdown: escape first, then format ---- */
  const esc = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  function inline(s) {
    return s.replace(/`([^`\n]+)`/g, '<code>$1</code>')
            .replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')
            .replace(/(^|[^*])\*([^*\n]+)\*/g, '$1<em>$2</em>');
  }
  function md(src) {
    const parts = esc(src).split(/```/);
    let out = '';
    parts.forEach((part, i) => {
      if (i % 2) { out += '<pre><code>' + part.replace(/^[^\n]*\n/, '') .replace(/\n$/, '') + '</code></pre>'; return; }
      const lines = part.split('\n'); let html = '', listType = null, para = [];
      const flush = () => { if (para.length) { html += '<p>' + inline(para.join('<br>')) + '</p>'; para = []; } };
      const close = () => { if (listType) { html += '</' + listType + '>'; listType = null; } };
      lines.forEach(l => {
        let m;
        if ((m = l.match(/^\s*[-*]\s+(.*)/))) { flush(); if (listType !== 'ul') { close(); html += '<ul>'; listType = 'ul'; } html += '<li>' + inline(m[1]) + '</li>'; }
        else if ((m = l.match(/^\s*\d+[.)]\s+(.*)/))) { flush(); if (listType !== 'ol') { close(); html += '<ol>'; listType = 'ol'; } html += '<li>' + inline(m[1]) + '</li>'; }
        else if ((m = l.match(/^#{1,4}\s+(.*)/))) { flush(); close(); html += '<h3>' + inline(m[1]) + '</h3>'; }
        else if (!l.trim()) { flush(); close(); }
        else { close(); para.push(l); }
      });
      flush(); close(); out += html;
    });
    return out;
  }

  /* ---- rendering ---- */
  function scrollDown() { thread.scrollTop = thread.scrollHeight; }
  function addMsg(role, content, isErr) {
    const d = document.createElement('div');
    if (role === 'user') { d.className = 'row-u'; d.textContent = content; }
    else { d.className = 'row-a' + (isErr ? ' err' : ''); d.innerHTML = md(content); }
    threadIn.appendChild(d); scrollDown(); return d;
  }
  function showWelcome() {
    threadIn.innerHTML = '<div class="welcome"><h2>What can I help with?</h2><p>Ask a question, paste some code, or just say hi. Replies come in your language, Hinglish included.</p></div>';
  }
  function renderList() {
    list.innerHTML = '';
    if (!chats.length) { list.innerHTML = '<div class="empty-list">No chats yet. Start one with New chat.</div>'; return; }
    chats.forEach(c => {
      const row = document.createElement('div');
      row.className = 'chat-item' + (c.id === currentId ? ' active' : '');
      const t = document.createElement('button'); t.className = 't'; t.type = 'button'; t.textContent = c.title; t.title = c.title;
      t.onclick = () => openChat(c.id);
      const x = document.createElement('button'); x.className = 'x'; x.type = 'button'; x.textContent = '×';
      x.setAttribute('aria-label', 'Delete chat: ' + c.title);
      x.onclick = () => removeChat(c.id);
      row.append(t, x); list.appendChild(row);
    });
  }
  function setTitle(id, title) {
    const c = chats.find(c => c.id === id); if (c) c.title = title;
    if (id === currentId) $('topTitle').textContent = title;
    renderList();
  }

  /* ---- actions ---- */
  async function loadChats() { chats = await api('/api/chats'); renderList(); }

  async function openChat(id) {
    closeSide();
    currentId = id; renderList();
    const c = chats.find(c => c.id === id); $('topTitle').textContent = c ? c.title : 'Chatbot';
    threadIn.innerHTML = '';
    try {
      const msgs = await api('/api/chats/' + id + '/messages');
      if (!msgs.length) showWelcome(); else msgs.forEach(m => addMsg(m.role, m.content));
    } catch (e) { addMsg('assistant', e.message, true); }
    input.focus();
  }

  async function newChat() {
    closeSide();
    const c = await api('/api/chats', { method: 'POST' });
    chats.unshift(c); currentId = c.id; renderList();
    $('topTitle').textContent = c.title; showWelcome(); input.focus();
    return c;
  }

  async function removeChat(id) {
    if (!confirm('Delete this chat? This cannot be undone.')) return;
    try { await api('/api/chats/' + id, { method: 'DELETE' }); } catch (e) { alert(e.message); return; }
    chats = chats.filter(c => c.id !== id);
    if (id === currentId) { currentId = null; $('topTitle').textContent = 'Chatbot'; chats.length ? openChat(chats[0].id) : (renderList(), showWelcome()); }
    else renderList();
  }

  async function send() {
    const text = input.value.trim();
    if (!text || busy) return;
    busy = true; sendBtn.disabled = true;
    try {
      if (currentId === null) await newChat();
      const id = currentId;
      const w = threadIn.querySelector('.welcome'); if (w) w.remove();
      addMsg('user', text); input.value = ''; autosize();
      const typing = document.createElement('div'); typing.className = 'row-a';
      typing.innerHTML = '<span class="typing" aria-label="Chatbot is typing"><i></i><i></i><i></i></span>';
      threadIn.appendChild(typing); scrollDown();
      try {
        const r = await api('/api/chats/' + id + '/messages', json({ content: text }));
        typing.remove();
        if (id === currentId) addMsg('assistant', r.reply.content);
        setTitle(id, r.title);
      } catch (e) { typing.remove(); addMsg('assistant', e.message, true); }
    } catch (e) { addMsg('assistant', e.message, true); }
    busy = false; sendBtn.disabled = false; input.focus();
  }

  /* ---- ui wiring ---- */
  function autosize() { input.style.height = 'auto'; input.style.height = Math.min(input.scrollHeight, 180) + 'px'; }
  function openSide() { $('side').classList.add('open'); $('scrim').classList.add('show'); }
  function closeSide() { $('side').classList.remove('open'); $('scrim').classList.remove('show'); }
  input.addEventListener('input', autosize);
  input.addEventListener('keydown', e => { if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) { e.preventDefault(); send(); } });
  sendBtn.onclick = send;
  $('newChat').onclick = () => newChat().catch(e => alert(e.message));
  $('menu').onclick = openSide; $('scrim').onclick = closeSide;
  $('logout').onclick = async () => { try { await fetch('/api/auth/logout', { method: 'POST' }); } catch (e) {} location.href = '/login.html'; };

  (async () => {
    try {
      const me = await api('/api/auth/me'); $('who').textContent = me.username;
      await loadChats();
      if (chats.length) openChat(chats[0].id); else showWelcome();
    } catch (e) { /* redirect handled in api() */ }
  })();
})();
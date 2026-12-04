package com.example.devtools

/**
 * Self-contained Chrome DevTools / Eruda-grade offline Web Inspector injected directly into WebView.
 * Zero external CDN requests so it works cleanly inside Tor / .onion v3 hidden services.
 */
object WebInspectorInjector {

    fun buildEarlyHooksScript(): String = """
(function() {
  if (window.__hextorHooksInstalled) return;
  window.__hextorHooksInstalled = true;
  window.__hextorLogs = window.__hextorLogs || [];
  window.__hextorNet = window.__hextorNet || [];

  const fmtVal = (a) => {
    if (typeof a === 'string') return a;
    if (a instanceof Error) return a.name + ': ' + a.message;
    try { return JSON.stringify(a, null, 2); } catch (_) { return String(a); }
  };

  const pushLog = (lvl, args) => {
    try {
      const msg = Array.prototype.slice.call(args).map(fmtVal).join(' ');
      window.__hextorLogs.push({
        t: new Date().toISOString().slice(11, 19),
        lvl: lvl,
        msg: msg.slice(0, 1400)
      });
      if (window.__hextorLogs.length > 250) window.__hextorLogs.shift();
      if (window.__hextorRefresh) window.__hextorRefresh();
    } catch (_) {}
  };

  ['log', 'info', 'warn', 'error'].forEach(lvl => {
    const orig = console[lvl];
    console[lvl] = function() {
      pushLog(lvl.toUpperCase(), arguments);
      if (orig) return orig.apply(console, arguments);
    };
  });

  window.addEventListener('error', (e) => {
    pushLog('ERROR', [(e.message || 'Uncaught Error') + (e.filename ? ' (' + e.filename + ':' + e.lineno + ')' : '')]);
  });

  window.addEventListener('unhandledrejection', (e) => {
    pushLog('ERROR', ['Unhandled Promise: ' + String(e.reason)]);
  });

  const shortName = (u) => {
    try {
      const parsed = new URL(u, location.href);
      const seg = parsed.pathname.split('/').filter(Boolean).pop();
      return (seg || parsed.hostname || u).slice(0, 42);
    } catch (_) {
      return String(u).slice(0, 42);
    }
  };

  if (window.fetch) {
    const origFetch = window.fetch;
    window.fetch = function(input, init) {
      const url = typeof input === 'string' ? input : (input && input.url) || '';
      const method = ((init && init.method) || 'GET').toUpperCase();
      const t0 = performance.now();
      return origFetch.apply(this, arguments).then(res => {
        const entry = {
          name: shortName(url),
          url: url,
          method: method,
          status: res.status,
          type: 'fetch',
          size: res.headers.get('content-length') || '-',
          time: Math.round(performance.now() - t0) + 'ms',
          preview: ''
        };
        try {
          res.clone().text().then(txt => {
            entry.preview = txt.slice(0, 1200);
            if (entry.size === '-') entry.size = txt.length + 'B';
          }).catch(() => {});
        } catch (_) {}
        window.__hextorNet.push(entry);
        if (window.__hextorNet.length > 180) window.__hextorNet.shift();
        if (window.__hextorRefresh) window.__hextorRefresh();
        return res;
      }).catch(err => {
        window.__hextorNet.push({
          name: shortName(url),
          url: url,
          method: method,
          status: 'ERR',
          type: 'fetch',
          size: '0',
          time: Math.round(performance.now() - t0) + 'ms',
          preview: String(err)
        });
        if (window.__hextorRefresh) window.__hextorRefresh();
        throw err;
      });
    };
  }

  if (window.XMLHttpRequest) {
    const origOpen = XMLHttpRequest.prototype.open;
    const origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function(m, u) {
      this.__hxM = (m || 'GET').toUpperCase();
      this.__hxU = String(u || '');
      return origOpen.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function() {
      const t0 = performance.now();
      this.addEventListener('loadend', () => {
        const respTxt = typeof this.responseText === 'string' ? this.responseText : '';
        window.__hextorNet.push({
          name: shortName(this.__hxU),
          url: this.__hxU,
          method: this.__hxM || 'XHR',
          status: this.status || 0,
          type: 'xhr',
          size: respTxt ? respTxt.length + 'B' : '-',
          time: Math.round(performance.now() - t0) + 'ms',
          preview: respTxt.slice(0, 1200)
        });
        if (window.__hextorNet.length > 180) window.__hextorNet.shift();
        if (window.__hextorRefresh) window.__hextorRefresh();
      });
      return origSend.apply(this, arguments);
    };
  }
})();
    """.trimIndent()

    fun toggleInspectorScript(): String = """
(function() {
  const existing = document.getElementById('__hextor_eruda_root');
  if (existing) {
    existing.remove();
    const mini = document.getElementById('__hextor_eruda_mini');
    if (mini) mini.remove();
    return;
  }

  const state = {
    tab: 'Elements',
    heightVh: 56,
    opacity: 0.98,
    picking: false,
    selectedEl: document.body || document.documentElement,
    consoleFilter: 'ALL',
    netFilter: '',
    selectedNetIdx: -1,
    expandedEls: new WeakSet()
  };
  if (document.documentElement) state.expandedEls.add(document.documentElement);
  if (document.body) state.expandedEls.add(document.body);

  const root = document.createElement('div');
  root.id = '__hextor_eruda_root';
  root.style.cssText = 'position:fixed;left:0;right:0;bottom:0;height:56vh;z-index:2147483647;background:#202124;color:#E8EAED;border-top:2px solid #8AB4F8;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:12px;display:flex;flex-direction:column;box-shadow:0 -8px 28px rgba(0,0,0,0.85);';

  const miniBtn = document.createElement('button');
  miniBtn.id = '__hextor_eruda_mini';
  miniBtn.textContent = '{ }';
  miniBtn.style.cssText = 'display:none;position:fixed;right:12px;bottom:14px;z-index:2147483647;width:44px;height:44px;border-radius:8px;background:#292A2D;color:#8AB4F8;border:1px solid #5F6368;font-weight:bold;font-size:14px;box-shadow:0 4px 14px rgba(0,0,0,0.6);';
  miniBtn.onclick = () => {
    miniBtn.style.display = 'none';
    root.style.display = 'flex';
  };
  document.body.appendChild(miniBtn);

  // Top Tab Strip (Chrome DevTools style)
  const tabBar = document.createElement('div');
  tabBar.style.cssText = 'display:flex;align-items:center;background:#292A2D;border-bottom:1px solid #3C4043;overflow-x:auto;white-space:nowrap;flex-shrink:0;';

  const tabsContainer = document.createElement('div');
  tabsContainer.style.cssText = 'display:flex;flex:1;overflow-x:auto;';

  const winControls = document.createElement('div');
  winControls.style.cssText = 'display:flex;align-items:center;gap:2px;padding:0 6px;border-left:1px solid #3C4043;background:#292A2D;';

  const minWinBtn = document.createElement('button');
  minWinBtn.textContent = '—';
  minWinBtn.style.cssText = 'background:transparent;color:#9AA0A6;border:none;padding:8px 8px;font-size:13px;';
  minWinBtn.onclick = () => {
    root.style.display = 'none';
    miniBtn.style.display = 'block';
  };

  const closeBtn = document.createElement('button');
  closeBtn.textContent = '✕';
  closeBtn.style.cssText = 'background:transparent;color:#F28B82;border:none;padding:8px 8px;font-size:13px;font-weight:bold;';

  winControls.appendChild(minWinBtn);
  winControls.appendChild(closeBtn);
  tabBar.appendChild(tabsContainer);
  tabBar.appendChild(winControls);

  const subBar = document.createElement('div');
  subBar.style.cssText = 'display:flex;align-items:center;gap:6px;padding:6px 8px;background:#242528;border-bottom:1px solid #3C4043;flex-shrink:0;overflow-x:auto;';

  const content = document.createElement('div');
  content.style.cssText = 'flex:1;overflow:auto;padding:0;background:#202124;';

  const footerBar = document.createElement('div');
  footerBar.style.cssText = 'background:#292A2D;border-top:1px solid #3C4043;flex-shrink:0;';

  const mkBtn = (txt, bg, fg) => {
    const b = document.createElement('button');
    b.textContent = txt;
    b.style.cssText = 'background:' + (bg || '#303134') + ';color:' + (fg || '#E8EAED') + ';border:1px solid #3C4043;border-radius:3px;padding:4px 8px;font-family:inherit;font-size:11px;cursor:pointer;';
    return b;
  };

  const esc = (s) => String(s == null ? '' : s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');

  const mkTable = (headers, rows) => {
    let h = '<table style="width:100%;border-collapse:collapse;font-size:11px;"><thead><tr style="background:#292A2D;color:#9AA0A6;text-align:left;">';
    headers.forEach(hd => { h += '<th style="padding:6px 8px;border-bottom:1px solid #3C4043;border-right:1px solid #3C4043;">' + esc(hd) + '</th>'; });
    h += '</tr></thead><tbody>';
    rows.forEach((r, idx) => {
      h += '<tr data-row="' + idx + '" style="border-bottom:1px solid #2D2E30;background:' + (idx % 2 ? '#242528' : '#202124') + ';">';
      r.forEach(cell => {
        h += '<td style="padding:5px 8px;border-right:1px solid #2D2E30;vertical-align:top;word-break:break-all;">' + cell + '</td>';
      });
      h += '</tr>';
    });
    h += '</tbody></table>';
    return h;
  };

  const renderDomNode = (el, depth) => {
    if (!el || el.nodeType !== 1 || el.id === '__hextor_eruda_root' || el.id === '__hextor_eruda_mini') return '';
    if (depth > 8) return '';
    const tag = el.tagName.toLowerCase();
    const children = Array.from(el.children || []).filter(c => c.id !== '__hextor_eruda_root' && c.id !== '__hextor_eruda_mini');
    const isSel = state.selectedEl === el;
    const isExp = state.expandedEls.has(el);
    let attrs = '';
    if (el.attributes) {
      for (let i = 0; i < Math.min(el.attributes.length, 4); i++) {
        const a = el.attributes[i];
        attrs += ' <span style="color:#9AA0A6;">' + esc(a.name) + '=</span><span style="color:#8AB4F8;">"' + esc(a.value.slice(0, 32)) + '"</span>';
      }
    }
    const arrow = children.length ? (isExp ? '▾ ' : '▸ ') : '  ';
    const pad = depth * 12;
    let out = '<div data-el-uid="' + (el.__hxUid || (el.__hxUid = Math.random().toString(36).slice(2))) + '" style="padding:2px 6px 2px ' + (6 + pad) + 'px;cursor:pointer;background:' + (isSel ? '#1A3A5C' : 'transparent') + ';">';
    out += '<span style="color:#9AA0A6;">' + arrow + '</span>';
    out += '<span style="color:#F28B82;">&lt;' + esc(tag) + '</span>' + attrs + '<span style="color:#F28B82;">&gt;</span>';
    if (!children.length) {
      const txt = (el.textContent || '').trim().slice(0, 42);
      if (txt) out += '<span style="color:#E8EAED;">' + esc(txt) + '</span>';
      out += '<span style="color:#F28B82;">&lt;/' + esc(tag) + '&gt;</span>';
      out += '</div>';
      return out;
    }
    if (!isExp) {
      out += '<span style="color:#9AA0A6;">...</span><span style="color:#F28B82;">&lt;/' + esc(tag) + '&gt;</span></div>';
      return out;
    }
    out += '</div>';
    children.slice(0, 40).forEach(ch => { out += renderDomNode(ch, depth + 1); });
    out += '<div style="padding:1px 6px 1px ' + (18 + pad) + 'px;"><span style="color:#F28B82;">&lt;/' + esc(tag) + '&gt;</span></div>';
    return out;
  };

  const findElByUid = (node, uid) => {
    if (!node || node.nodeType !== 1) return null;
    if (node.__hxUid === uid) return node;
    const ch = node.children || [];
    for (let i = 0; i < ch.length; i++) {
      const hit = findElByUid(ch[i], uid);
      if (hit) return hit;
    }
    return null;
  };

  const render = () => {
    root.style.height = state.heightVh + 'vh';
    root.style.opacity = String(state.opacity);

    Array.from(tabsContainer.children).forEach(b => {
      const active = b.dataset.tab === state.tab;
      b.style.color = active ? '#8AB4F8' : '#9AA0A6';
      b.style.borderBottom = active ? '2px solid #8AB4F8' : '2px solid transparent';
      b.style.background = active ? '#202124' : 'transparent';
    });

    subBar.innerHTML = '';
    footerBar.innerHTML = '';
    content.innerHTML = '';

    if (state.tab === 'Elements') {
      subBar.style.display = 'flex';
      const pickBtn = mkBtn(state.picking ? 'PICKING...' : 'Pick Element', state.picking ? '#8AB4F8' : '#303134', state.picking ? '#202124' : '#8AB4F8');
      pickBtn.onclick = () => { state.picking = !state.picking; render(); };

      const expBtn = mkBtn('Expand Selected');
      expBtn.onclick = () => {
        if (state.selectedEl) state.expandedEls.add(state.selectedEl);
        render();
      };

      const copyElBtn = mkBtn('Copy outerHTML');
      copyElBtn.onclick = () => {
        if (state.selectedEl && navigator.clipboard) {
          navigator.clipboard.writeText(state.selectedEl.outerHTML).catch(() => {});
        }
      };

      subBar.appendChild(pickBtn);
      subBar.appendChild(expBtn);
      subBar.appendChild(copyElBtn);

      const treeWrap = document.createElement('div');
      treeWrap.style.cssText = 'padding:6px 0;line-height:1.5;';
      treeWrap.innerHTML = renderDomNode(document.documentElement, 0);
      treeWrap.onclick = (ev) => {
        const row = ev.target.closest('[data-el-uid]');
        if (!row) return;
        const found = findElByUid(document.documentElement, row.dataset.elUid);
        if (!found) return;
        state.selectedEl = found;
        if (state.expandedEls.has(found)) state.expandedEls.delete(found);
        else state.expandedEls.add(found);
        render();
      };
      content.appendChild(treeWrap);

      if (state.selectedEl) {
        const cs = getComputedStyle(state.selectedEl);
        const stylesDiv = document.createElement('div');
        stylesDiv.style.cssText = 'border-top:1px solid #3C4043;padding:8px 10px;background:#242528;font-size:11px;';
        stylesDiv.innerHTML =
          '<div style="color:#8AB4F8;margin-bottom:4px;font-weight:bold;">Computed Styles (&lt;' + esc(state.selectedEl.tagName.toLowerCase()) + '&gt;)</div>' +
          '<div>display: <span style="color:#FDD663;">' + esc(cs.display) + '</span> | position: <span style="color:#FDD663;">' + esc(cs.position) + '</span></div>' +
          '<div>width x height: <span style="color:#81C995;">' + esc(cs.width) + ' x ' + esc(cs.height) + '</span> | font: <span style="color:#FDD663;">' + esc(cs.fontSize) + '</span></div>' +
          '<div>color: <span style="color:#FDD663;">' + esc(cs.color) + '</span> | bg: <span style="color:#FDD663;">' + esc(cs.backgroundColor) + '</span></div>';
        content.appendChild(stylesDiv);

        // Breadcrumb bar like Chrome DevTools
        const crumbs = [];
        let cur = state.selectedEl;
        while (cur && cur.nodeType === 1 && crumbs.length < 6) {
          let label = cur.tagName.toLowerCase();
          if (cur.id) label += '#' + cur.id;
          else if (cur.className && typeof cur.className === 'string') {
            const cls = cur.className.trim().split(/\s+/)[0];
            if (cls) label += '.' + cls;
          }
          crumbs.unshift(label);
          cur = cur.parentElement;
        }
        footerBar.innerHTML = '<div style="padding:4px 8px;display:flex;gap:6px;overflow-x:auto;font-size:11px;color:#9AA0A6;">' +
          crumbs.map((c, idx) => '<span style="' + (idx === crumbs.length - 1 ? 'color:#8AB4F8;font-weight:bold;' : '') + '">' + esc(c) + '</span>').join('<span>›</span>') +
          '</div>';
      }
    } else if (state.tab === 'Console') {
      subBar.style.display = 'flex';
      ['ALL', 'LOG', 'WARN', 'ERROR'].forEach(f => {
        const act = state.consoleFilter === f;
        const b = mkBtn(f, act ? '#1A3A5C' : '#303134', act ? '#8AB4F8' : '#E8EAED');
        b.onclick = () => { state.consoleFilter = f; render(); };
        subBar.appendChild(b);
      });
      const clr = mkBtn('Clear');
      clr.onclick = () => { window.__hextorLogs = []; render(); };
      subBar.appendChild(clr);

      const logs = (window.__hextorLogs || []).filter(l => state.consoleFilter === 'ALL' || l.lvl === state.consoleFilter);
      if (!logs.length) {
        content.innerHTML = '<div style="padding:14px;color:#9AA0A6;">Console ready. Run any JS expression below.</div>';
      } else {
        logs.forEach(l => {
          const row = document.createElement('div');
          const bg = l.lvl === 'ERROR' ? '#3B1E1E' : (l.lvl === 'WARN' ? '#362F1A' : 'transparent');
          const fg = l.lvl === 'ERROR' ? '#F28B82' : (l.lvl === 'WARN' ? '#FDD663' : (l.lvl === 'OUT' ? '#81C995' : '#E8EAED'));
          row.style.cssText = 'padding:5px 8px;border-bottom:1px solid #2D2E30;background:' + bg + ';color:' + fg + ';white-space:pre-wrap;word-break:break-all;';
          row.textContent = '[' + l.t + '][' + l.lvl + '] ' + l.msg;
          content.appendChild(row);
        });
      }

      const repl = document.createElement('div');
      repl.style.cssText = 'display:flex;padding:5px 8px;gap:6px;align-items:center;';
      const prompt = document.createElement('span');
      prompt.textContent = '>';
      prompt.style.cssText = 'color:#8AB4F8;font-weight:bold;';
      const inp = document.createElement('input');
      inp.placeholder = 'Evaluate JavaScript in page context...';
      inp.style.cssText = 'flex:1;background:#202124;color:#E8EAED;border:1px solid #3C4043;border-radius:3px;padding:6px 8px;font-family:inherit;font-size:12px;';
      const execBtn = mkBtn('EXEC', '#8AB4F8', '#202124');
      const runJs = () => {
        const code = inp.value.trim();
        if (!code) return;
        inp.value = '';
        try {
          const res = (0, eval)(code);
          const out = typeof res === 'object' ? JSON.stringify(res, null, 2) : String(res);
          window.__hextorLogs.push({ t: new Date().toISOString().slice(11, 19), lvl: 'OUT', msg: out });
        } catch (err) {
          window.__hextorLogs.push({ t: new Date().toISOString().slice(11, 19), lvl: 'ERROR', msg: String(err) });
        }
        render();
      };
      execBtn.onclick = runJs;
      inp.onkeydown = (e) => { if (e.key === 'Enter') runJs(); };
      repl.appendChild(prompt);
      repl.appendChild(inp);
      repl.appendChild(execBtn);
      footerBar.appendChild(repl);
    } else if (state.tab === 'Network') {
      subBar.style.display = 'flex';
      const rec = document.createElement('span');
      rec.textContent = '● REC';
      rec.style.cssText = 'color:#F28B82;font-weight:bold;font-size:11px;';
      const clr = mkBtn('Clear');
      clr.onclick = () => { window.__hextorNet = []; state.selectedNetIdx = -1; render(); };
      const fInp = document.createElement('input');
      fInp.placeholder = 'Filter URL...';
      fInp.value = state.netFilter;
      fInp.style.cssText = 'flex:1;background:#202124;color:#E8EAED;border:1px solid #3C4043;border-radius:3px;padding:4px 8px;font-family:inherit;font-size:11px;';
      fInp.oninput = () => { state.netFilter = fInp.value; render(); };
      subBar.appendChild(rec);
      subBar.appendChild(clr);
      subBar.appendChild(fInp);

      const perfItems = (performance.getEntriesByType ? performance.getEntriesByType('resource') : []).map(r => ({
        name: (r.name.split('/').filter(Boolean).pop() || r.name).slice(0, 34),
        url: r.name,
        method: 'GET',
        status: r.responseStatus || 200,
        type: r.initiatorType || 'res',
        size: r.transferSize ? (r.transferSize + 'B') : '-',
        time: Math.round(r.duration || 0) + 'ms',
        preview: 'Loaded resource via ' + (r.initiatorType || 'document')
      }));

      const allNet = (window.__hextorNet || []).concat(perfItems).filter(n =>
        !state.netFilter || String(n.url).toLowerCase().includes(state.netFilter.toLowerCase())
      );

      const rows = allNet.map(n => {
        const stColor = (n.status === 'ERR' || n.status >= 400 || n.status === 0) ? '#F28B82' : '#81C995';
        return [
          '<span style="color:#E8EAED;">' + esc(n.name) + '</span>',
          '<span style="color:#8AB4F8;">' + esc(n.method) + '</span>',
          '<span style="color:' + stColor + ';">' + esc(n.status) + '</span>',
          '<span style="color:#9AA0A6;">' + esc(n.type) + '</span>',
          '<span style="color:#9AA0A6;">' + esc(n.size) + '</span>',
          '<span style="color:#FDD663;">' + esc(n.time) + '</span>'
        ];
      });

      const wrap = document.createElement('div');
      wrap.innerHTML = rows.length ? mkTable(['Name', 'Method', 'Status', 'Type', 'Size', 'Time'], rows)
        : '<div style="padding:14px;color:#9AA0A6;">No network requests recorded yet.</div>';
      wrap.onclick = (ev) => {
        const tr = ev.target.closest('tr[data-row]');
        if (!tr) return;
        state.selectedNetIdx = Number(tr.dataset.row);
        render();
      };
      content.appendChild(wrap);

      if (state.selectedNetIdx >= 0 && allNet[state.selectedNetIdx]) {
        const item = allNet[state.selectedNetIdx];
        const det = document.createElement('div');
        det.style.cssText = 'padding:8px 10px;border-top:2px solid #8AB4F8;background:#292A2D;';
        det.innerHTML =
          '<div style="color:#8AB4F8;font-weight:bold;margin-bottom:4px;">' + esc(item.method) + ' ' + esc(item.status) + ' • ' + esc(item.url) + '</div>' +
          '<pre style="margin:0;white-space:pre-wrap;color:#E8EAED;font-size:11px;">' + esc(item.preview || '(Binary or opaque resource)') + '</pre>';
        content.appendChild(det);
      }
    } else if (state.tab === 'Resources') {
      subBar.style.display = 'flex';
      const clrCookies = mkBtn('Clear Cookies/Storage', '#3B1E1E', '#F28B82');
      clrCookies.onclick = () => {
        try { localStorage.clear(); sessionStorage.clear(); } catch (_) {}
        document.cookie.split(';').forEach(c => {
          const k = c.split('=')[0].trim();
          if (k) document.cookie = k + '=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/';
        });
        render();
      };
      subBar.appendChild(clrCookies);

      const extractStorage = (store) => {
        const rows = [];
        try {
          for (let i = 0; i < store.length; i++) {
            const k = store.key(i);
            rows.push(['<span style="color:#8AB4F8;">' + esc(k) + '</span>', esc(String(store.getItem(k)).slice(0, 220))]);
          }
        } catch (_) {}
        return rows.length ? rows : [['<span style="color:#9AA0A6;">(empty)</span>', '']];
      };

      const cookieRows = document.cookie ? document.cookie.split(';').map(c => {
        const idx = c.indexOf('=');
        const k = idx >= 0 ? c.slice(0, idx).trim() : c.trim();
        const v = idx >= 0 ? c.slice(idx + 1).trim() : '';
        return ['<span style="color:#8AB4F8;">' + esc(k) + '</span>', esc(v.slice(0, 220))];
      }) : [['<span style="color:#9AA0A6;">(none)</span>', '']];

      const scripts = Array.from(document.scripts || []).map(s => s.src || '[inline script (' + (s.textContent || '').length + ' chars)]');
      const styles = Array.from(document.querySelectorAll('link[rel="stylesheet"]')).map(l => l.href);

      content.innerHTML =
        '<div style="padding:8px;font-weight:bold;color:#81C995;background:#292A2D;">Local Storage</div>' +
        mkTable(['Key', 'Value'], extractStorage(localStorage)) +
        '<div style="padding:8px;font-weight:bold;color:#81C995;background:#292A2D;margin-top:6px;">Session Storage</div>' +
        mkTable(['Key', 'Value'], extractStorage(sessionStorage)) +
        '<div style="padding:8px;font-weight:bold;color:#FDD663;background:#292A2D;margin-top:6px;">Cookies</div>' +
        mkTable(['Key', 'Value'], cookieRows) +
        '<div style="padding:8px;font-weight:bold;color:#8AB4F8;background:#292A2D;margin-top:6px;">Scripts (' + scripts.length + ')</div>' +
        '<div style="padding:8px;line-height:1.6;">' + scripts.map(u => '<div style="color:#8AB4F8;">' + esc(u) + '</div>').join('') + '</div>' +
        '<div style="padding:8px;font-weight:bold;color:#8AB4F8;background:#292A2D;margin-top:6px;">Stylesheets (' + styles.length + ')</div>' +
        '<div style="padding:8px;line-height:1.6;">' + styles.map(u => '<div style="color:#8AB4F8;">' + esc(u) + '</div>').join('') + '</div>';
    } else if (state.tab === 'Sources') {
      subBar.style.display = 'flex';
      const copySrc = mkBtn('Copy HTML Source');
      copySrc.onclick = () => {
        if (navigator.clipboard && document.documentElement) {
          navigator.clipboard.writeText(document.documentElement.outerHTML).catch(() => {});
        }
      };
      subBar.appendChild(copySrc);
      const pre = document.createElement('pre');
      pre.style.cssText = 'margin:0;padding:10px;white-space:pre-wrap;word-break:break-all;font-size:11px;line-height:1.45;color:#E8EAED;';
      pre.textContent = document.documentElement ? document.documentElement.outerHTML.slice(0, 14000) : '';
      content.appendChild(pre);
    } else if (state.tab === 'Info') {
      subBar.style.display = 'none';
      let glV = 'n/a', glR = 'n/a';
      try {
        const c = document.createElement('canvas');
        const gl = c.getContext('webgl') || c.getContext('experimental-webgl');
        if (gl) { glV = gl.getParameter(37445); glR = gl.getParameter(37446); }
      } catch (_) {}
      const dtf = Intl.DateTimeFormat().resolvedOptions();
      const cards = [
        ['Location', location.href],
        ['User Agent', navigator.userAgent],
        ['Client Hints (userAgentData)', navigator.userAgentData ? JSON.stringify(navigator.userAgentData.toJSON()) : 'Disabled / Undefined'],
        ['Device', 'screen: ' + screen.width + 'x' + screen.height + '\nviewport: ' + window.innerWidth + 'x' + window.innerHeight + '\npixelRatio: ' + window.devicePixelRatio + '\ntouchPoints: ' + navigator.maxTouchPoints],
        ['System & Hardware', 'platform: ' + navigator.platform + '\ncores: ' + navigator.hardwareConcurrency + ' | memory: ' + navigator.deviceMemory + ' GB\nlanguage: ' + navigator.language + ' (' + (navigator.languages || []).join(', ') + ')'],
        ['Timezone & Date', 'Date.toString(): ' + new Date().toString() + '\nIntl.timeZone: ' + dtf.timeZone + '\noffset: ' + new Date().getTimezoneOffset() + ' min'],
        ['WebGL GPU', 'vendor: ' + glV + '\nrenderer: ' + glR],
        ['Leak Checks', 'RTCPeerConnection: ' + (typeof window.RTCPeerConnection) + '\nmediaDevices: ' + (typeof navigator.mediaDevices) + '\ngetBattery: ' + (typeof navigator.getBattery) + '\ndocument.referrer: ' + (document.referrer || '(stripped)')]
      ];
      content.innerHTML = '<div style="padding:8px;display:flex;flex-direction:column;gap:8px;">' +
        cards.map(c =>
          '<div style="background:#292A2D;border:1px solid #3C4043;border-radius:4px;padding:8px 10px;">' +
          '<div style="color:#8AB4F8;font-weight:bold;margin-bottom:4px;">' + esc(c[0]) + '</div>' +
          '<div style="white-space:pre-wrap;word-break:break-all;color:#E8EAED;">' + esc(c[1]) + '</div>' +
          '</div>'
        ).join('') + '</div>';
    } else if (state.tab === 'Snippets') {
      subBar.style.display = 'none';
      const snippets = [
        ['Extract All Links', () => {
          const urls = Array.from(document.querySelectorAll('a[href]')).map(a => a.href);
          window.__hextorLogs.push({ t: 'SNIP', lvl: 'OUT', msg: 'Links (' + urls.length + '):\n' + urls.slice(0, 60).join('\n') });
          state.tab = 'Console';
          render();
        }],
        ['Find .onion URLs on Page', () => {
          const txt = document.documentElement.innerHTML;
          const matches = Array.from(new Set(txt.match(/[a-z2-7]{16,56}\.onion[^\s"'<>]*/gi) || []));
          window.__hextorLogs.push({ t: 'SNIP', lvl: 'OUT', msg: '.onion links (' + matches.length + '):\n' + (matches.join('\n') || 'None found') });
          state.tab = 'Console';
          render();
        }],
        ['Audit Forms & Hidden Inputs', () => {
          const forms = Array.from(document.querySelectorAll('form')).map(f => {
            const inputs = Array.from(f.querySelectorAll('input')).map(i => i.type + ':' + (i.name || i.id || 'unnamed'));
            return 'FORM action=' + (f.action || '(self)') + ' [' + inputs.join(', ') + ']';
          });
          window.__hextorLogs.push({ t: 'SNIP', lvl: 'OUT', msg: forms.join('\n') || 'No forms found' });
          state.tab = 'Console';
          render();
        }],
        ['Highlight All Page Borders', () => {
          document.querySelectorAll('*').forEach(el => {
            if (!root.contains(el)) el.style.outline = '1px solid rgba(138,180,248,0.35)';
          });
        }]
      ];
      const list = document.createElement('div');
      list.style.cssText = 'padding:10px;display:flex;flex-direction:column;gap:8px;';
      snippets.forEach(([title, fn]) => {
        const b = mkBtn('▶  ' + title, '#292A2D', '#8AB4F8');
        b.style.textAlign = 'left';
        b.style.padding = '10px 12px';
        b.onclick = fn;
        list.appendChild(b);
      });
      content.appendChild(list);
    } else if (state.tab === 'Settings') {
      subBar.style.display = 'none';
      content.innerHTML =
        '<div style="padding:12px;display:flex;flex-direction:column;gap:12px;">' +
        '<div><div style="margin-bottom:4px;">Panel Height (' + state.heightVh + 'vh)</div><input id="__hx_set_h" type="range" min="30" max="85" value="' + state.heightVh + '" style="width:100%;"></div>' +
        '<div><div style="margin-bottom:4px;">Transparency (' + Math.round(state.opacity * 100) + '%)</div><input id="__hx_set_o" type="range" min="40" max="100" value="' + Math.round(state.opacity * 100) + '" style="width:100%;"></div>' +
        '<button id="__hx_set_reset" style="background:#303134;color:#E8EAED;border:1px solid #3C4043;padding:8px;">Restore Inspector Defaults</button>' +
        '</div>';
      content.querySelector('#__hx_set_h').oninput = (e) => { state.heightVh = Number(e.target.value); root.style.height = state.heightVh + 'vh'; };
      content.querySelector('#__hx_set_o').oninput = (e) => { state.opacity = Number(e.target.value) / 100; root.style.opacity = String(state.opacity); };
      content.querySelector('#__hx_set_reset').onclick = () => { state.heightVh = 56; state.opacity = 0.98; render(); };
    }
  };

  window.__hextorRefresh = render;

  ['Elements', 'Console', 'Network', 'Resources', 'Sources', 'Info', 'Snippets', 'Settings'].forEach(name => {
    const b = document.createElement('button');
    b.textContent = name;
    b.dataset.tab = name;
    b.style.cssText = 'border:none;padding:8px 10px;font-family:inherit;font-size:11px;font-weight:bold;background:transparent;cursor:pointer;';
    b.onclick = () => { state.tab = name; render(); };
    tabsContainer.appendChild(b);
  });

  const onPagePick = (ev) => {
    if (!state.picking || root.contains(ev.target) || ev.target === miniBtn) return;
    ev.preventDefault();
    ev.stopPropagation();
    state.picking = false;
    state.selectedEl = ev.target;
    let p = ev.target;
    while (p && p.nodeType === 1) { state.expandedEls.add(p); p = p.parentElement; }
    state.tab = 'Elements';
    render();
  };
  document.addEventListener('click', onPagePick, true);

  closeBtn.onclick = () => {
    document.removeEventListener('click', onPagePick, true);
    miniBtn.remove();
    root.remove();
  };

  root.appendChild(tabBar);
  root.appendChild(subBar);
  root.appendChild(content);
  root.appendChild(footerBar);
  document.body.appendChild(root);
  render();
})();
    """.trimIndent()
}

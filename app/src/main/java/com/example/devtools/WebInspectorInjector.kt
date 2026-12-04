package com.example.devtools

/**
 * Self-contained Eruda-style offline Web Inspector injected directly into WebView DOM/V8.
 * Zero external CDN requests so it works cleanly on strict .onion hidden services without leaking traffic.
 */
object WebInspectorInjector {

    fun buildEarlyHooksScript(): String = """
(function() {
  if (window.__hextorHooksInstalled) return;
  window.__hextorHooksInstalled = true;
  window.__hextorLogs = window.__hextorLogs || [];
  window.__hextorNet = window.__hextorNet || [];

  const pushLog = (lvl, args) => {
    try {
      const msg = Array.prototype.slice.call(args).map(a => {
        if (typeof a === 'string') return a;
        try { return JSON.stringify(a); } catch (_) { return String(a); }
      }).join(' ');
      window.__hextorLogs.push({ t: new Date().toISOString().slice(11,19), lvl, msg: msg.slice(0, 600) });
      if (window.__hextorLogs.length > 150) window.__hextorLogs.shift();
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
    pushLog('ERR', [e.message || 'Script error']);
  });

  if (window.fetch) {
    const origFetch = window.fetch;
    window.fetch = function(input, init) {
      const url = typeof input === 'string' ? input : (input && input.url) || '';
      const method = (init && init.method) || 'GET';
      const t0 = Date.now();
      return origFetch.apply(this, arguments).then(res => {
        window.__hextorNet.push({ m: method, u: url, s: res.status, ms: Date.now() - t0 });
        if (window.__hextorNet.length > 100) window.__hextorNet.shift();
        if (window.__hextorRefresh) window.__hextorRefresh();
        return res;
      }).catch(err => {
        window.__hextorNet.push({ m: method, u: url, s: 'FAIL', ms: Date.now() - t0 });
        if (window.__hextorRefresh) window.__hextorRefresh();
        throw err;
      });
    };
  }

  if (window.XMLHttpRequest) {
    const origOpen = XMLHttpRequest.prototype.open;
    const origSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function(m, u) {
      this.__hxM = m;
      this.__hxU = u;
      return origOpen.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function() {
      const t0 = Date.now();
      this.addEventListener('loadend', () => {
        window.__hextorNet.push({ m: this.__hxM || 'XHR', u: this.__hxU || '', s: this.status || 0, ms: Date.now() - t0 });
        if (window.__hextorNet.length > 100) window.__hextorNet.shift();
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
    window.__hextorInspecting = false;
    return;
  }

  const root = document.createElement('div');
  root.id = '__hextor_eruda_root';
  root.style.cssText = 'position:fixed;left:0;right:0;bottom:0;height:46vh;z-index:2147483647;background:#0D0F14;color:#E6EDF3;border-top:2px solid #00DC82;font-family:monospace;font-size:12px;display:flex;flex-direction:column;box-shadow:0 -4px 20px rgba(0,0,0,0.8);';

  const header = document.createElement('div');
  header.style.cssText = 'display:flex;align-items:center;justify-content:space-between;background:#131720;border-bottom:1px solid #262C3B;padding:4px 8px;gap:4px;overflow-x:auto;';

  const tabsWrap = document.createElement('div');
  tabsWrap.style.cssText = 'display:flex;gap:4px;';

  const body = document.createElement('div');
  body.style.cssText = 'flex:1;overflow:auto;padding:8px;white-space:pre-wrap;word-break:break-all;line-height:1.45;';

  const cmdBar = document.createElement('div');
  cmdBar.style.cssText = 'display:flex;border-top:1px solid #262C3B;background:#07080B;padding:4px;gap:4px;';
  const cmdInput = document.createElement('input');
  cmdInput.placeholder = 'Run JS expression...';
  cmdInput.style.cssText = 'flex:1;background:#131720;color:#00DC82;border:1px solid #262C3B;padding:6px;font-family:monospace;font-size:12px;';
  const runBtn = document.createElement('button');
  runBtn.textContent = 'EXEC';
  runBtn.style.cssText = 'background:#00DC82;color:#031A10;border:none;padding:6px 10px;font-weight:bold;font-family:monospace;';

  let activeTab = 'Console';
  let picking = false;

  const render = () => {
    Array.from(tabsWrap.children).forEach(btn => {
      const act = btn.dataset.tab === activeTab;
      btn.style.background = act ? '#00DC82' : '#1B202C';
      btn.style.color = act ? '#031A10' : '#E6EDF3';
    });
    cmdBar.style.display = activeTab === 'Console' ? 'flex' : 'none';

    if (activeTab === 'Console') {
      const logs = window.__hextorLogs || [];
      body.textContent = logs.length ? logs.map(l => '[' + l.t + '][' + l.lvl + '] ' + l.msg).join('\n') : 'No console logs yet. Execute JS below.';
    } else if (activeTab === 'DOM') {
      const links = document.querySelectorAll('a[href]').length;
      const forms = document.querySelectorAll('form').length;
      const scripts = document.querySelectorAll('script').length;
      const nodes = document.querySelectorAll('*').length;
      const picked = window.__hextorPickedHtml || '(Tap PICK and touch any element on page to inspect)';
      body.textContent =
        'TITLE: ' + document.title + '\n' +
        'NODES: ' + nodes + ' | LINKS: ' + links + ' | FORMS: ' + forms + ' | SCRIPTS: ' + scripts + '\n\n' +
        '--- PICKED ELEMENT ---\n' + picked + '\n\n' +
        '--- BODY HTML SNIPPET ---\n' + (document.documentElement ? document.documentElement.outerHTML.slice(0, 2200) : '');
    } else if (activeTab === 'Network') {
      const net = window.__hextorNet || [];
      body.textContent = net.length ? net.map(n => n.m + ' [' + n.s + '] ' + n.ms + 'ms -> ' + n.u).join('\n') : 'Monitoring fetch() and XHR requests...';
    } else if (activeTab === 'Storage') {
      let ls = '';
      try {
        for (let i = 0; i < localStorage.length; i++) {
          const k = localStorage.key(i);
          ls += k + '=' + localStorage.getItem(k) + '\n';
        }
      } catch (_) { ls = '(blocked)\n'; }
      body.textContent = 'COOKIES:\n' + (document.cookie || '(none)') + '\n\nLOCAL STORAGE:\n' + (ls || '(empty)');
    } else if (activeTab === 'Spoof') {
      let glV = 'n/a', glR = 'n/a';
      try {
        const c = document.createElement('canvas');
        const gl = c.getContext('webgl') || c.getContext('experimental-webgl');
        if (gl) { glV = gl.getParameter(37445); glR = gl.getParameter(37446); }
      } catch (_) {}
      body.textContent =
        'UA: ' + navigator.userAgent + '\n' +
        'PLATFORM: ' + navigator.platform + '\n' +
        'USER_AGENT_DATA: ' + String(navigator.userAgentData) + '\n' +
        'CORES / RAM: ' + navigator.hardwareConcurrency + ' / ' + navigator.deviceMemory + 'GB\n' +
        'SCREEN / DPR: ' + screen.width + 'x' + screen.height + ' @ ' + window.devicePixelRatio + '\n' +
        'TIMEZONE: ' + Intl.DateTimeFormat().resolvedOptions().timeZone + ' (offset ' + new Date().getTimezoneOffset() + ')\n' +
        'WEBGL VENDOR: ' + glV + '\n' +
        'WEBGL RENDERER: ' + glR + '\n' +
        'WEBRTC: ' + (typeof window.RTCPeerConnection);
    }
  };

  window.__hextorRefresh = render;

  ['Console', 'DOM', 'Network', 'Storage', 'Spoof'].forEach(name => {
    const b = document.createElement('button');
    b.textContent = name;
    b.dataset.tab = name;
    b.style.cssText = 'border:1px solid #262C3B;padding:4px 8px;font-family:monospace;font-size:11px;font-weight:bold;';
    b.onclick = () => { activeTab = name; render(); };
    tabsWrap.appendChild(b);
  });

  const rightBtns = document.createElement('div');
  rightBtns.style.cssText = 'display:flex;gap:4px;';

  const pickBtn = document.createElement('button');
  pickBtn.textContent = 'PICK';
  pickBtn.style.cssText = 'background:#1B202C;color:#38BDF8;border:1px solid #262C3B;padding:4px 8px;font-family:monospace;font-size:11px;';
  pickBtn.onclick = () => {
    picking = !picking;
    pickBtn.style.background = picking ? '#38BDF8' : '#1B202C';
    pickBtn.style.color = picking ? '#031A10' : '#38BDF8';
  };

  const onPageClick = (ev) => {
    if (!picking || root.contains(ev.target)) return;
    ev.preventDefault();
    ev.stopPropagation();
    picking = false;
    pickBtn.style.background = '#1B202C';
    pickBtn.style.color = '#38BDF8';
    const el = ev.target;
    const cs = getComputedStyle(el);
    window.__hextorPickedHtml =
      'TAG: <' + el.tagName.toLowerCase() + (el.id ? '#' + el.id : '') + (el.className ? '.' + String(el.className).trim().replace(/\s+/g, '.') : '') + '>\n' +
      'DISPLAY: ' + cs.display + ' | COLOR: ' + cs.color + ' | BG: ' + cs.backgroundColor + '\n' +
      'HTML:\n' + el.outerHTML.slice(0, 1200);
    activeTab = 'DOM';
    render();
  };
  document.addEventListener('click', onPageClick, true);

  const closeBtn = document.createElement('button');
  closeBtn.textContent = 'X';
  closeBtn.style.cssText = 'background:#EF4444;color:#FFF;border:none;padding:4px 8px;font-weight:bold;font-family:monospace;';
  closeBtn.onclick = () => {
    document.removeEventListener('click', onPageClick, true);
    root.remove();
  };

  runBtn.onclick = () => {
    const code = cmdInput.value.trim();
    if (!code) return;
    cmdInput.value = '';
    try {
      const res = (0, eval)(code);
      window.__hextorLogs.push({ t: new Date().toISOString().slice(11,19), lvl: 'OUT', msg: String(res) });
    } catch (err) {
      window.__hextorLogs.push({ t: new Date().toISOString().slice(11,19), lvl: 'ERR', msg: String(err) });
    }
    render();
  };

  rightBtns.appendChild(pickBtn);
  rightBtns.appendChild(closeBtn);
  header.appendChild(tabsWrap);
  header.appendChild(rightBtns);
  cmdBar.appendChild(cmdInput);
  cmdBar.appendChild(runBtn);
  root.appendChild(header);
  root.appendChild(body);
  root.appendChild(cmdBar);
  document.body.appendChild(root);
  render();
})();
    """.trimIndent()
}

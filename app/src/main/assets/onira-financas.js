/* Finanças: the screen of the money. It draws what the tablet sends ({op,...}, the protocol of core/fin) and adds nothing up
   on its own: every total comes from the book. Text always enters as text. Long lists are drawn only where they are seen. */
(function () {
  'use strict';
  var NX = window.NX, UI = window.NXui, view = document.getElementById('financasView'); if (!NX || !UI || !view) return;

  var CSS = '#financasView{color:var(--onira-text,#F4F5F2);font:15px/1.4 Inter,system-ui,sans-serif;overscroll-behavior:contain}' +
    'body[data-screen="financas"] #financasView.active{display:flex;flex-direction:column;gap:8px;overflow:hidden;padding-bottom:6px}' +
    '.fn *{box-sizing:border-box}.fn h2,.fn h3,.fn p{margin:0}#financasView h2{font:600 22px/1.2 Manrope,Inter,sans-serif;margin:0}.fn h3{font:600 16px/1.3 Manrope,Inter,sans-serif}' +
    '.fn .m{color:var(--onira-text-muted,#AAB7C8)}.fn .sim{color:var(--onira-success,#65D9AD)}.fn .nao{color:var(--onira-error,#FF9F9F)}.fn .av{color:var(--onira-warning,#F7C76A)}' +
    '.fn button,.fn select,.fn input{font:inherit;color:var(--onira-text,#F4F5F2);background:var(--onira-surface-raised,#202B3B);border:1px solid var(--onira-outline,#354256);border-radius:10px;min-height:44px;padding:0 12px;margin:0}' +
    '.fn button{cursor:pointer;white-space:nowrap}.fn button:disabled{opacity:.45;cursor:default}.fn :focus-visible{outline:3px solid var(--onira-focus,#8CC4FF);outline-offset:1px}' +
    '.fn input[type=checkbox]{width:26px;height:26px;min-height:0;padding:0;accent-color:var(--onira-primary,#FF6B57)}.fn input[type=date]{color-scheme:dark}' +
    '.fn .p{background:var(--onira-primary,#FF6B57);border-color:transparent;color:var(--onira-on-primary,#0B1018);font-weight:600}' +
    '.fn .fn-held{margin-bottom:8px}.fn .row{display:flex;gap:8px;align-items:center;flex-wrap:wrap}.fn .grow{flex:1;min-width:0}' +
    '.fn-top{display:flex;gap:10px;align-items:center;flex-wrap:wrap;flex:none}.fn-top h2{flex:1}.fn-top button{min-width:44px}.fn-top .mes{min-width:150px;text-align:center;font-weight:600}' +
    '.fn-tabs{display:flex;gap:6px;flex:none;overflow-x:auto;scrollbar-width:none}.fn-tabs button{flex:1 0 auto;min-height:46px}.fn-tabs button[aria-selected=true]{background:var(--onira-text,#F4F5F2);color:var(--onira-background,#0B1018);border-color:transparent;font-weight:600}' +
    '.fn-tabs i{font-style:normal;margin-left:6px;padding:1px 7px;border-radius:9px;background:var(--onira-warning,#F7C76A);color:#0B1018;font-size:12px;font-weight:700}' +
    '.fn-bar{flex:none;display:flex;gap:10px;align-items:center;flex-wrap:wrap;padding:8px 12px;border:1px solid var(--onira-warning,#F7C76A);border-radius:10px;background:#151d2a}' +
    '.fn-body{flex:1;min-height:0;display:flex;flex-direction:column;gap:8px}.fn-scroll{flex:1;min-height:0;overflow:auto;overscroll-behavior:contain;scrollbar-width:thin}' +
    '.fn-tiles{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:10px}.fn-tile{display:grid;gap:2px;padding:12px 14px;border:1px solid var(--onira-outline,#354256);border-radius:12px;background:#151d2ab8}.fn-tile b{font:600 23px/1.25 Manrope,Inter,sans-serif;font-variant-numeric:tabular-nums}.fn-tile small{font-size:13px}' +
    '.fn-two{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,420px),1fr));gap:22px;margin-top:16px}.fn-two>*{min-width:0}' +
    '.fn ul{list-style:none;margin:6px 0 0;padding:0}.fn li{padding:8px 0;border-top:1px solid var(--onira-outline,#354256);overflow-wrap:anywhere}.fn li:first-child{border-top:0}' +
    '.fn-bars li{display:grid;gap:5px}.fn-bars .row{justify-content:space-between}.fn-track{height:10px;border-radius:5px;background:var(--onira-surface-raised,#202B3B);overflow:hidden}.fn-track i{display:block;height:100%;border-radius:5px;background:var(--onira-info,#8CC4FF)}' +
    '.fn-empty{margin:auto;text-align:center;display:grid;gap:12px;justify-items:center;max-width:560px;padding:20px}' +
    '.fn-grid{display:grid;grid-template-columns:146px 108px minmax(120px,1.2fr) minmax(110px,1fr) 160px 122px 52px;gap:4px;align-items:center}.fn.emp .fn-grid{grid-template-columns:140px 100px minmax(110px,1.2fr) minmax(96px,1fr) 138px 134px 142px 108px 50px}.fn-onde{flex:none}.fn-share td{white-space:nowrap}.fn-share td button{white-space:normal;text-align:left;line-height:1.2}.fn-onde select{min-width:180px}.fn-onde select.on{border-color:var(--onira-primary,#FF6B57)}' +
    '.fn-grid input,.fn-grid select{width:100%;min-width:0;padding:0 8px;background:transparent;border-color:transparent}.fn-grid input:focus,.fn-grid select:focus{background:var(--onira-surface-raised,#202B3B);border-color:var(--onira-focus,#8CC4FF)}.fn select option{background:#202B3B}' +
    '.fn-head{flex:none;border-bottom:1px solid var(--onira-outline,#354256)}.fn-head button{min-height:40px;background:transparent;border-color:transparent;text-align:left;padding:0 8px;color:var(--onira-text-muted,#AAB7C8);overflow:hidden;text-overflow:ellipsis}' +
    '.fn-new{flex:none;padding:3px 0;border-bottom:2px solid var(--onira-primary,#FF6B57)}.fn-new input,.fn-new select{background:var(--onira-surface-raised,#202B3B);border-color:var(--onira-outline,#354256)}.fn-new button{padding:0;font-size:24px}' +
    '.fn-v{position:relative}.fn-v>.fn-r{position:absolute;left:0;right:0;top:0;border-bottom:1px solid #35425680}.fn-r.on{background:#202b3b66}' +
    '.fn input.money{text-align:right;font-variant-numeric:tabular-nums;font-weight:600}.fn .in input.money,.fn b.in{color:var(--onira-success,#65D9AD)}.fn .out input.money,.fn b.out{color:var(--onira-primary,#FF8A7A)}.fn .flag{color:var(--onira-warning,#F7C76A);border-color:var(--onira-warning,#F7C76A);font-weight:700}' +
    '.fn-imp{display:grid;grid-template-columns:52px 100px minmax(160px,1fr) 190px 130px;gap:8px;align-items:center}.fn-imp label{display:flex;justify-content:center;align-items:center;height:48px}.fn-imp p{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.fn-imp .val{text-align:right;font-weight:600;font-variant-numeric:tabular-nums}.fn-imp.rep{background:#f7c76a1f}.fn-imp.ja{opacity:.5}' +
    '.fn-split{flex:1;min-height:0;display:grid;grid-template-columns:minmax(260px,340px) minmax(0,1fr);gap:16px}.fn-split>*{min-height:0;display:flex;flex-direction:column;gap:8px}' +
    '.fn-who{display:block;width:100%;text-align:left;height:58px;overflow:hidden;line-height:1.25}.fn-who small{display:block;overflow:hidden;text-overflow:ellipsis}.fn-who[aria-pressed=true]{border-color:var(--onira-primary,#FF6B57)}' +
    '.fn-form{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px}.fn label.f{display:grid;gap:3px;font-size:13px;color:var(--onira-text-muted,#AAB7C8);min-width:0}.fn label.f input,.fn label.f select{width:100%;font-size:15px}.fn .wide{grid-column:1/-1}' +
    '.fn-pair{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px;margin:8px 0}.fn-card{border:1px solid var(--onira-outline,#354256);border-radius:12px;padding:12px 14px;background:#151d2ab8;margin-bottom:10px}' +
    '.fn table{border-collapse:collapse;width:100%;font-variant-numeric:tabular-nums}.fn th,.fn td{text-align:right;padding:7px 8px;border-top:1px solid var(--onira-outline,#354256)}.fn th:first-child,.fn td:first-child{text-align:left}.fn th{color:var(--onira-text-muted,#AAB7C8);font-weight:500}' +
    '.fn dialog{color:inherit;background:var(--onira-surface,#151D2A);border:1px solid var(--onira-outline,#354256);border-radius:14px;padding:18px;width:min(760px,94vw);max-height:88vh;overflow:auto;font:inherit}.fn dialog::backdrop{background:rgba(5,8,13,.72)}.fn dialog>.row:last-child{position:sticky;bottom:-18px;margin-bottom:-18px;padding:10px 0;background:var(--onira-surface,#151D2A)}.fn dialog>.row{margin-top:14px}.fn dialog h3{margin-bottom:12px;font-size:20px}' +
    '.fn-part{display:grid;grid-template-columns:1fr 1fr 1fr 52px;gap:6px;margin-top:6px}.fn-part input{width:100%;min-width:0}' +
    '@media(max-width:900px){.fn-grid{min-width:860px}.fn.emp .fn-grid{min-width:1090px}.fn-sheet{overflow-x:auto}.fn-split{grid-template-columns:1fr}.fn-imp{grid-template-columns:44px 80px minmax(100px,1fr) 130px 100px}}';

  /* ---------- small things ---------- */
  function el(tag, cls, text) { var e = document.createElement(tag); if (cls) e.className = cls; if (text !== undefined && text !== null) e.textContent = text; for (var i = 3; i < arguments.length; i++) if (arguments[i]) e.appendChild(arguments[i]); return e; }
  function add(box) { for (var i = 1; i < arguments.length; i++) if (arguments[i]) box.appendChild(arguments[i]); return box; }
  function btn(text, fn, cls) { var b = el('button', cls || '', text); b.type = 'button'; b.onclick = fn; return b; }
  function input(type, value, label) { var i = el('input'); i.type = type; i.value = value == null ? '' : value; if (label) i.setAttribute('aria-label', label); i.autocomplete = 'off'; return i; }
  function select(list, value, label) { var s = el('select'); list.forEach(function (o) { var x = el('option', '', o[1]); x.value = o[0]; s.appendChild(x); }); s.value = value == null ? '' : value; if (label) s.setAttribute('aria-label', label); return s; }
  function field(name, control, wide) { return el('label', wide ? 'f wide' : 'f', name, control); }
  function cents(n) { n = Math.round(Number(n) || 0); var a = Math.abs(n), r = String(Math.floor(a / 100)).replace(/\B(?=(\d{3})+(?!\d))/g, '.'), c = a % 100; return (n < 0 ? '-' : '') + r + ',' + (c < 10 ? '0' : '') + c; }
  function money(n) { return (n < 0 ? '-R$ ' : 'R$ ') + cents(Math.abs(n || 0)); }
  /** "1.250,90", "1250.9", "R$ 80" → centavos; null when it is not money. */
  function parse(s) { var t = String(s || '').replace(/r\$|\s/gi, ''); if (t.indexOf(',') >= 0) t = t.replace(/\./g, '').replace(',', '.'); else if (/^\d{1,3}(\.\d{3})+$/.test(t)) t = t.replace(/\./g, ''); if (!/^\d{1,10}(\.\d{0,2})?$/.test(t)) return null; var p = t.split('.'); return Number(p[0]) * 100 + Number(((p[1] || '') + '00').slice(0, 2)); }
  function iso(d) { return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); }
  function br(s) { return s && s.length === 10 ? s.slice(8) + '/' + s.slice(5, 7) + '/' + s.slice(0, 4) : ''; }
  var MONTHS = ['Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho', 'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro'];
  function monthName(m) { return MONTHS[Number(m.slice(5, 7)) - 1] + ' ' + m.slice(0, 4); }
  function shift(m, by) { var d = new Date(Number(m.slice(0, 4)), Number(m.slice(5, 7)) - 1 + by, 1); return iso(d).slice(0, 7); }
  function range(m) { return { de: m + '-01', ate: iso(new Date(Number(m.slice(0, 4)), Number(m.slice(5, 7)), 0)) }; }
  function thisMonth() { return iso(new Date()).slice(0, 7); }
  var send = function (op, extra) { var o = { op: op }; for (var k in extra) o[k] = extra[k]; if (NX.nativeSend('fin', o)) return true; NX.toast('Abra a OFOM no tablet para usar Finanças.'); return false; };

  /* ---------- a list that only builds the rows in sight ---------- */
  function vlist(scroller, height, count, key, make, update, near, reuse) {
    var box = el('div', 'fn-v'), live = new Map(); scroller.appendChild(box);
    function draw() {
      var n = count(), tall = (n * height) + 'px'; if (box.style.height !== tall) box.style.height = tall;
      var first = Math.max(0, Math.floor(scroller.scrollTop / height) - 6), last = Math.min(n, Math.ceil((scroller.scrollTop + (scroller.clientHeight || 600)) / height) + 6), keep = new Map(), order = [], i, k, node;
      var active = document.activeElement, pool = [];
      /* Rows that left the screen are filled again with the new ones: making controls is what costs on a weak tablet. */
      if (reuse) { var wanted = new Set(); for (i = first; i < last; i++) wanted.add(key(i)); live.forEach(function (node, k) { if (!wanted.has(k) && !node.contains(active)) { pool.push(node); live.delete(k); } }); }
      for (i = first; i < last; i++) { k = key(i); node = live.get(k); if (node) update(node, i); else if (pool.length) { node = pool.pop(); update(node, i); } else { node = make(i); node.style.height = height + 'px'; } node.style.transform = 'translateY(' + (i * height) + 'px)'; node.dataset.i = i; keep.set(k, node); order.push(node); }
      pool.forEach(function (node) { node.remove(); });
      live.forEach(function (node, k) { if (!keep.has(k)) { if (node.contains(active) && k < n) { keep.set(k, node); } else node.remove(); } });
      /* The keyboard walks the page in document order, so the rows stay in it; the one being typed in is never moved. */
      var next = null; for (i = order.length - 1; i >= 0; i--) { node = order[i]; if (node.parentNode !== box || node.nextSibling !== next && !node.contains(active)) box.insertBefore(node, next); next = node; }
      live = keep; if (near && last >= n - 40) near();
    }
    var waiting = 0; scroller.addEventListener('scroll', function () { if (!waiting) waiting = requestAnimationFrame(function () { waiting = 0; draw(); }); }, { passive: true });
    return { draw: draw, clear: function () { live.forEach(function (n) { n.remove(); }); live.clear(); },
      node: function (i) { var f = null; live.forEach(function (n) { if (Number(n.dataset.i) === i) f = n; }); return f; },
      show: function (i) { var top = i * height; if (top < scroller.scrollTop) scroller.scrollTop = top; else if (top + height > scroller.scrollTop + scroller.clientHeight) scroller.scrollTop = top + height - scroller.clientHeight; draw(); } };
  }

  /* ---------- state ---------- */
  var TABS = [['resumo', 'Resumo'], ['lancamentos', 'Lançamentos'], ['contas', 'A receber e a pagar'], ['clientes', 'Clientes e fornecedores'], ['importar', 'Importar extrato'], ['relatorio', 'Relatório do mês'], ['conferir', 'Conferir']];
  var CHUNK = 2000, tab = 'resumo', month = thisMonth(), allMonths = false, data = null, state = null, n = 0, asked = 0, waitingFor = new Map();
  var filter = { categoria: '', tipo: '', busca: '', empresa: '', canal: '' }, SEM = '(sem)', sort = { k: 'data', dir: -1 }, lines = [], total = 0, loading = null, ids = [];
  var busy = false, pending = 0, bills = null, pix = null, sources = null, preview = null, chosen = null, importing = '', done = null, person = '', history = null, peopleSearch = '', trash = '', importFor = '';

  var root = el('div', 'fn'); root.style.cssText = 'display:contents';
  var top = el('div', 'fn-top'), tabs = el('div', 'fn-tabs'), bar = el('div'), body = el('div', 'fn-body'), dialogs = el('div'), names = el('datalist');
  bar.style.display = 'contents'; names.id = 'fnNames'; add(root, top, tabs, bar, body, names, dialogs); view.appendChild(root); var known = null;
  var style = el('style', '', CSS); document.head.appendChild(style); tabs.setAttribute('role', 'tablist'); tabs.setAttribute('aria-label', 'Finanças');

  function showing() { return document.body.dataset.screen === 'financas'; }
  /* ---------- company and sales channel: registered in the company's DNA ---------- */
  function where() { return tab === 'resumo' || tab === 'lancamentos' || tab === 'relatorio'; }
  function companies() { return (known && known.empresas) || []; }
  function company(id) { return companies().filter(function (e) { return e.id === id; })[0]; }
  function channels(id) { var c = id && company(id); return (c ? c.canais : (known && known.canais)) || []; }
  function options(s, list, value) { var sig = JSON.stringify(list); if (s._sig !== sig) { s._sig = sig; s.textContent = ''; list.forEach(function (o) { var x = el('option', '', o[1]); x.value = o[0]; s.appendChild(x); }); } if (s.value !== value) s.value = value; }
  function companyList(first) { return [['', first]].concat(companies().map(function (e) { return [e.id, e.nome]; })); }
  function channelList(first, id, now) { var l = channels(id).slice(); if (now && l.indexOf(now) < 0) l.push(now); return [['', first]].concat(l.map(function (c) { return [c, c]; })); }
  var onde = el('div', 'row fn-onde'), whichCompany = select([], '', 'Empresa'), whichChannel = select([], '', 'Canal de venda'), ondeSoma = el('span', 'm'), toDna = btn('Canais no DNA', function () { if (window.OniraBusiness) OniraBusiness.open(filter.empresa && filter.empresa !== SEM ? filter.empresa : (companies()[0] || {}).id || '', 'dna'); });
  function again() { lines = []; ids = []; frame(); ask(); }
  whichCompany.onchange = function () { filter.empresa = whichCompany.value; if (filter.empresa && filter.canal && filter.canal !== SEM && channels(filter.empresa).indexOf(filter.canal) < 0) filter.canal = ''; again(); };
  whichChannel.onchange = function () { filter.canal = whichChannel.value; again(); };
  add(onde, whichCompany, whichChannel, ondeSoma, el('span', 'grow'), toDna);
  root.insertBefore(onde, bar);
  function drawWhere() {
    var has = companies().length > 0; root.classList.toggle('emp', has); onde.style.display = has && where() ? '' : 'none'; if (!has) return;
    options(whichCompany, companyList('Todas as empresas').concat([[SEM, 'Sem empresa']]), filter.empresa); options(whichChannel, channelList('Todos os canais', filter.empresa === SEM ? '' : filter.empresa, filter.canal === SEM ? '' : filter.canal).concat([[SEM, 'Sem canal']]), filter.canal);
    whichCompany.className = filter.empresa ? 'on' : ''; whichChannel.className = filter.canal ? 'on' : ''; ondeSoma.textContent = filter.empresa || filter.canal ? 'Só o que está marcado assim entra nos totais.' : '';
  }

  /** What the current page needs from the book. */
  function query() {
    var f = {};
    if (tab === 'lancamentos') { if (!allMonths) f = range(month); f.categoria = filter.categoria; f.tipo = filter.tipo; f.busca = filter.busca; }
    else { if (month !== thisMonth()) f = range(month); f.limite = 0; }
    if (where()) { f.empresa = filter.empresa; f.canal = filter.canal; }
    f.aba = tab; return f;
  }
  function ask() {
    var f = query(), id = ++n; asked = id; busy = true; working();
    if (tab === 'lancamentos') { f.limite = CHUNK; f.pular = 0; loading = { n: id, lines: [], want: Math.max(CHUNK, lines.length), fresh: !ids.length }; }
    send('view', { filtro: f, n: id });
    if (tab === 'contas') send('due', { dias: 36500, n: ++n });
    if (tab === 'clientes' && person) askHistory();
    if (tab === 'conferir') send('pix');
  }
  /** The first sum of a big book takes seconds on the tablet: say it is being worked out. */
  function working() { var w = top.querySelector('.fn-busy'); if (w) w.textContent = busy ? 'Calculando…' : ''; }
  var later = 0; function refresh() { if (!showing()) { data = null; return; } clearTimeout(later); later = setTimeout(ask, 60); }
  function more() { if (loading || tab !== 'lancamentos' || lines.length >= total) return; var f = query(); f.limite = CHUNK; f.pular = lines.length; asked = ++n; loading = { n: asked, lines: lines.slice(), want: lines.length + 1, append: true }; send('view', { filtro: f, n: asked }); }
  function askHistory() { var id = ++n; waitingFor.set(id, 'history'); send('view', { filtro: { busca: person, limite: 200 }, n: id }); }

  /* ---------- the frame ---------- */
  function frame() {
    top.textContent = ''; var h = el('h2', '', 'Finanças'), w = el('span', 'fn-busy m'); w.setAttribute('role', 'status'); add(top, h, w); working();
    if (tab === 'resumo' || tab === 'lancamentos' || tab === 'relatorio') {
      var go = function (by) { month = shift(month, by); allMonths = false; reset(); };
      var prev = btn('‹', function () { go(-1); }), next = btn('›', function () { go(1); }); prev.setAttribute('aria-label', 'Mês anterior'); next.setAttribute('aria-label', 'Próximo mês');
      add(top, prev, el('span', 'mes', allMonths && tab === 'lancamentos' ? 'Todos os meses' : monthName(month)), next);
      if (tab === 'lancamentos') { var all = btn('Tudo', function () { allMonths = !allMonths; reset(); }); all.setAttribute('aria-pressed', allMonths); if (allMonths) all.className = 'p'; top.appendChild(all); }
    }
    drawWhere(); tabs.textContent = ''; if (data && data.pendencias) pending = data.pendencias.length; var pend = pending;
    TABS.forEach(function (t) { var b = btn(t[1], function () { if (tab !== t[0]) { tab = t[0]; reset(); } }); b.setAttribute('role', 'tab'); b.setAttribute('aria-selected', t[0] === tab); if (t[0] === 'conferir' && pend) b.appendChild(el('i', '', pend)); tabs.appendChild(b); });
    var on = tabs.querySelector('[aria-selected=true]'); if (on && tabs.scrollWidth > tabs.clientWidth) tabs.scrollLeft = on.offsetLeft - tabs.clientWidth / 2;
  }
  function note() {
    bar.textContent = '';
    if (trash) { var id = trash; bar.appendChild(el('div', 'fn-bar', null, el('span', 'grow', 'Lançamento excluído. Fica na lixeira.'), btn('Desfazer exclusão', function () { trash = ''; send('restore', { id: id }); note(); }), btn('Fechar', function () { trash = ''; note(); }))); }
    if (state && (tab === 'resumo' || tab === 'conferir') && (!state.agenda || !state.notificar)) {
      var box = el('div', 'fn-bar', null, el('span', 'grow', !state.agenda && !state.notificar ? 'Para lembrar vencimentos, libere a agenda e as notificações.' : !state.agenda ? 'Para marcar vencimentos na agenda, libere a agenda.' : 'Para o alarme do vencimento tocar, libere as notificações.'));
      if (!state.agenda) box.appendChild(btn('Liberar agenda', function () { NX.nativeSend('permission', { which: 'calendar' }); })); if (!state.notificar) box.appendChild(btn('Liberar notificações', function () { NX.nativeSend('permission', { which: 'notify' }); })); bar.appendChild(box);
    }
  }
  var drawn = '', list = null, sheet = null;
  function reset() { drawn = ''; data = null; bills = null; lines = []; ids = []; total = 0; loading = null; done = null; frame(); note(); render(); ask(); }
  function render() {
    if (tab === 'lancamentos' && drawn === 'lancamentos') { updateSheet(); return; }
    var was = drawn === tab ? body.querySelector('.fn-scroll') : null, at = was ? was.scrollTop : 0;
    drawn = tab; body.textContent = ''; list = null;
    ({ resumo: summary, lancamentos: buildSheet, contas: dues, clientes: people, importar: statement, relatorio: report, conferir: check })[tab]();
    var now = body.querySelector('.fn-scroll'); if (now && at) now.scrollTop = at;
  }
  function empty(title, text) { var b = el('div', 'fn-empty', null, el('h3', '', title), el('p', 'm', text)), row = el('div', 'row'); for (var i = 2; i < arguments.length; i++) row.appendChild(arguments[i]); if (arguments.length > 2) b.appendChild(row); return b; }
  function scroll() { var s = el('div', 'fn-scroll'); body.appendChild(s); return s; }
  function goto(t) { tab = t; reset(); }

  /** Lines that look repeated stay out of every total until the person decides: said next to the totals, not only in Conferir. */
  function held(r) {
    var q = r && r.repetidas_quantas; if (!q) return null;
    var box = el('div', 'fn-bar fn-held', null, el('span', 'grow', 'Fora destes totais: ' + q + (q === 1 ? ' lançamento que parece repetido' : ' lançamentos que parecem repetidos') + ', ' + money(r.repetidas_fora_da_soma) + ', até você decidir.'), btn('Conferir', function () { goto('conferir'); }));
    return box;
  }

  /* ---------- Resumo ---------- */
  function tile(name, value, cls, small) { return el('div', 'fn-tile', null, el('span', 'm', name), el('b', cls || '', value), small ? el('small', 'm', small) : null); }
  function bars(rows) {
    var ul = el('ul', 'fn-bars'), max = 1; rows.forEach(function (r) { max = Math.max(max, r.valor); });
    rows.forEach(function (r) { var i = el('i'); i.style.width = Math.max(2, r.valor * 100 / max) + '%'; var diff = r.valor - (r.antes || 0);
      ul.appendChild(el('li', '', null, el('div', 'row', null, el('span', '', r.categoria), el('strong', '', money(r.valor) + ' · ' + r.pct + '%')), el('div', 'fn-track', null, i), el('small', 'm', !r.antes ? 'Sem gasto no período anterior' : diff === 0 ? 'Igual ao período anterior' : money(Math.abs(diff)) + (diff > 0 ? ' a mais' : ' a menos') + ' que no período anterior'))); });
    return ul;
  }
  function summary() {
    if (!data) { body.appendChild(el('p', 'm', 'Carregando…')); return; }
    var r = data.resumo, s = scroll();
    if (!data.total_linhas && month === thisMonth() && !(data.clientes || []).length) { s.appendChild(empty('Comece pelas suas contas', 'Lance a primeira venda, traga o extrato do banco ou diga: “FOM, vendi 100 reais para o Fulano”.', btn('Lançar agora', function () { goto('lancamentos'); }, 'p'), btn('Importar extrato', function () { goto('importar'); }))); return; }
    add(s, held(r));
    s.appendChild(el('div', 'fn-tiles', null, tile('Recebido', money(r.recebido), 'sim'), tile('A receber', money(r.a_receber), '', r.atrasado_receber ? money(r.atrasado_receber) + ' atrasado' : ''), tile('Pago', money(r.pago)), tile('A pagar', money(r.a_pagar), '', r.atrasado_pagar ? money(r.atrasado_pagar) + ' atrasado' : ''), tile('Resultado do mês', money(r.resultado), r.resultado < 0 ? 'nao' : 'sim', 'Vendas e receitas menos custos da empresa')));
    var cats = el('div', '', null, el('h3', '', 'Para onde foi o dinheiro')); cats.appendChild((r.por_categoria || []).length ? bars(r.por_categoria) : el('p', 'm', 'Nenhuma saída neste mês.'));
    var warn = el('div', '', null, el('h3', '', 'Atenção')), ul = el('ul'); (data.avisos || []).forEach(function (a) { ul.appendChild(el('li', '', a)); });
    warn.appendChild(ul.children.length ? ul : el('p', 'm', 'Nada pendente.'));
    var row = el('div', 'row'); row.style.marginTop = '10px'; add(row, btn('Novo lançamento', function () { goto('lancamentos'); }, 'p'), (data.pendencias || []).length ? btn('Conferir', function () { goto('conferir'); }) : null); warn.appendChild(row);
    s.appendChild(el('div', 'fn-two', null, cats, warn));
  }

  /* ---------- Lançamentos: the sheet ---------- */
  var COLS = [['data', 'Data'], ['tipo', 'Tipo'], ['descricao', 'Descrição'], ['pessoa', 'Cliente ou fornecedor'], ['empresa', 'Empresa'], ['canal', 'Canal de venda'], ['categoria', 'Categoria'], ['valor', 'Valor (R$)']];
  function shownCols() { return companies().length > 0; }
  function onlyWith(node, name) { if (name === 'empresa' || name === 'canal') node.style.display = shownCols() ? '' : 'none'; }
  function categories() { return ((data && data.opcoes && data.opcoes.categorias) || []).map(function (c) { return [c, c]; }); }
  function byId(id) { for (var i = 0; i < lines.length; i++) if (lines[i].id === id) return lines[i]; return null; }
  var index = new Map();
  function buildSheet() {
    var tools = el('div', 'row'), q = input('search', filter.busca, 'Buscar'); q.placeholder = 'Buscar nome, descrição ou ID'; q.className = 'grow';
    var typing = 0; q.oninput = function () { clearTimeout(typing); typing = setTimeout(function () { filter.busca = q.value.trim(); lines = []; ids = []; ask(); }, 250); };
    var cat = select([['', 'Todas as categorias']], '', 'Categoria'), type = select([['', 'Entradas e saídas'], ['entrada', 'Só entradas'], ['saida', 'Só saídas']], filter.tipo, 'Tipo');
    cat.onchange = function () { filter.categoria = cat.value; lines = []; ids = []; ask(); }; type.onchange = function () { filter.tipo = type.value; lines = []; ids = []; ask(); };
    var count = el('span', 'm'); add(tools, q, cat, type, count, btn('Desfazer', function () { send('undo'); }), btn('Exportar', exportSheet)); body.appendChild(tools);
    var warn = el('div'), wrap = el('div', 'fn-body fn-sheet'), head = el('div', 'fn-grid fn-head'); warn.style.display = 'contents'; add(body, warn, wrap);
    COLS.forEach(function (c) { var b = btn(c[1], function () { sort = { k: c[0], dir: sort.k === c[0] ? -sort.dir : c[0] === 'data' || c[0] === 'valor' ? -1 : 1 }; ids = []; if (lines.length < total) more(); updateSheet(); }); b.dataset.k = c[0]; onlyWith(b, c[0]); head.appendChild(b); }); head.appendChild(el('span'));
    var fresh = newRow(), scroller = el('div', 'fn-scroll'), none = el('div'); add(wrap, head, fresh.node, scroller); scroller.appendChild(none);
    list = vlist(scroller, 50, function () { return ids.length; }, function (i) { return ids[i]; }, function (i) { return row(index.get(ids[i])); }, function (node, i) { fill(node, index.get(ids[i])); }, more, true);
    sheet = { warn: warn, cat: cat, count: count, head: head, none: none, fresh: fresh, scroller: scroller };
    updateSheet();
  }
  function sorted() {
    var k = sort.k, d = sort.dir;
    return lines.slice().sort(function (a, b) {
      var x = a[k] == null ? '' : a[k], y = b[k] == null ? '' : b[k], c = k === 'valor' ? x - y : k === 'data' ? (x < y ? -1 : x > y ? 1 : 0) : String(x).localeCompare(String(y), 'pt-BR');
      return (c || (a.id < b.id ? -1 : a.id > b.id ? 1 : 0)) * d;
    });
  }
  function updateSheet() {
    if (!sheet) return;
    index = new Map(); lines.forEach(function (l) { index.set(l.id, l); });
    /* After an edit the rows stay where they are; a new one comes on top. A new sort or filter orders everything again. */
    if (ids.length) { var had = new Set(ids); ids = lines.filter(function (l) { return !had.has(l.id); }).map(function (l) { return l.id; }).concat(ids.filter(function (id) { return index.has(id); })); }
    else ids = sorted().map(function (l) { return l.id; });
    var cats = [['', 'Todas as categorias']].concat(categories()); if (sheet.cat.options.length !== cats.length) { sheet.cat.textContent = ''; cats.forEach(function (o) { var x = el('option', '', o[1]); x.value = o[0]; sheet.cat.appendChild(x); }); } sheet.cat.value = filter.categoria;
    sheet.fresh.categories();
    sheet.head.querySelectorAll('button').forEach(function (b) { var c = COLS.filter(function (x) { return x[0] === b.dataset.k; })[0]; onlyWith(b, c[0]); b.textContent = c[1] + (sort.k === c[0] ? (sort.dir > 0 ? ' ▲' : ' ▼') : ''); });
    sheet.count.textContent = data ? total.toLocaleString('pt-BR') + (total === 1 ? ' lançamento' : ' lançamentos') + (lines.length < total && loading ? ' (lendo…)' : '') : 'Carregando…';
    sheet.warn.textContent = ''; add(sheet.warn, data && !allMonths ? held(data.resumo) : null);
    sheet.none.textContent = ''; if (data && !total) sheet.none.appendChild(empty('Nada aqui', filter.busca || filter.categoria || filter.tipo ? 'Nenhum lançamento com esses filtros.' : 'Preencha a linha de cima e toque em + para lançar.'));
    list.draw();
  }
  function cells(l) {
    var date = input('date', l.data, 'Data'), type = select([['entrada', 'Entrada'], ['saida', 'Saída']], l.tipo, 'Tipo'), desc = input('text', l.descricao, 'Descrição'), who = input('text', l.pessoa, 'Cliente ou fornecedor'),
      cat = select(categories(), l.categoria, 'Categoria'), value = input('text', l.valor ? cents(l.valor) : '', 'Valor em reais'), emp = select([], '', 'Empresa'), canal = select([], '', 'Canal de venda');
    value.inputMode = 'decimal'; value.className = 'money'; value.maxLength = 16; desc.maxLength = 200; who.maxLength = 80; who.setAttribute('list', 'fnNames');
    var c = { data: date, tipo: type, descricao: desc, pessoa: who, empresa: emp, canal: canal, categoria: cat, valor: value }; place(c, l.empresa || '', l.canal || '', l.tipo || 'entrada'); return c;
  }
  /** The only company that sells through this channel, or ''. */
  function owner(k) { var o = companies().filter(function (e) { return e.canais.indexOf(k) >= 0; }); return o.length === 1 ? o[0].id : ''; }
  /** Every channel is offered: choosing one of another company takes the line there. A cost has no sales channel. */
  function place(c, e, k, type) { options(c.empresa, companyList('Empresa'), e); options(c.canal, channelList(type === 'saida' ? '—' : 'Canal de venda', '', k), k); c.canal.disabled = type === 'saida'; onlyWith(c.empresa, 'empresa'); onlyWith(c.canal, 'canal'); }
  var NAMES = ['data', 'tipo', 'descricao', 'pessoa', 'empresa', 'canal', 'categoria', 'valor'];
  function row(l) {
    var node = el('div', 'fn-grid fn-r'), c = cells(l), extra = btn('⋯', function () { detail(node._line); }); node._cells = c; node._line = l;
    NAMES.forEach(function (name) {
      var i = c[name]; node.appendChild(i);
      i.onchange = function () { change(node, name); };
      i.onfocus = function () { node.classList.add('on'); if (name === 'valor') i.select(); };
      i.onblur = function () { node.classList.remove('on'); };
      i.onkeydown = function (e) {
        if (e.key === 'Escape') { i.value = name === 'valor' ? cents(node._line.valor) : node._line[name] || ''; i.blur(); }
        if (e.key !== 'Enter') return; e.preventDefault(); change(node, name);
        var at = Number(node.dataset.i) + (e.shiftKey ? -1 : 1); if (at < 0 || at >= ids.length) { i.blur(); return; } list.show(at); var next = list.node(at); if (next) next._cells[name].focus();
      };
    });
    node.appendChild(extra); fill(node, l); return node;
  }
  function fill(node, l) {
    node._line = l; var c = node._cells; if (c.empresa !== document.activeElement && c.canal !== document.activeElement) place(c, l.empresa || '', l.canal || '', l.tipo);
    NAMES.forEach(function (name) { var i = c[name], v = name === 'valor' ? cents(l.valor) : l[name] || ''; if (i !== document.activeElement && i.value !== v) i.value = v; });
    node.classList.toggle('in', l.tipo === 'entrada'); node.classList.toggle('out', l.tipo === 'saida');
    var extra = node.lastChild, open = (l.parcelas || []).filter(function (p) { return !p.paga_em; }).length, flag = l.possivel_repetida || l.conferir;
    extra.className = flag ? 'flag' : ''; extra.textContent = flag ? '!' : open ? open + 'x' : '⋯';
    extra.setAttribute('aria-label', (l.possivel_repetida ? 'Possível repetida. ' : l.conferir ? 'A conferir. ' : open ? open + ' parcelas em aberto. ' : '') + 'Detalhes de ' + l.descricao);
  }
  function change(node, name) {
    var l = node._line, i = node._cells[name], v = i.value;
    if (name === 'valor') { v = parse(v); if (v === null || v <= 0) { if (i.value !== cents(l.valor)) NX.toast('Escreva o valor assim: 1.250,90'); i.value = cents(l.valor); return; } i.value = cents(v); }
    else if (name === 'data' && !v) { i.value = l.data; return; }
    if ((l[name] == null ? '' : l[name]) === v) return;
    var patch = { id: l.id }; patch[name] = v; l[name] = v;
    if (name === 'empresa' && v && l.canal && channels(v).indexOf(l.canal) < 0) patch.canal = l.canal = ''; if (name === 'canal' && v && owner(v) && channels(l.empresa).indexOf(v) < 0) patch.empresa = l.empresa = owner(v); if (name === 'tipo' && v === 'saida') l.canal = ''; if (name === 'empresa' || name === 'canal' || name === 'tipo') place(node._cells, l.empresa || '', l.canal || '', l.tipo); var id = ++n; waitingFor.set(id, 'save'); send('save', { linha: patch, n: id });
    node.classList.toggle('in', l.tipo === 'entrada'); node.classList.toggle('out', l.tipo === 'saida');
  }
  var draft = null;
  function newRow() {
    var node = el('div', 'fn-grid fn-new'), c = cells(draft || { data: iso(new Date()), tipo: 'entrada' });
    c.categoria.textContent = ''; var plus = btn('+', save, 'p'); plus.setAttribute('aria-label', 'Adicionar lançamento'); c.descricao.placeholder = 'Novo: o que foi'; c.pessoa.placeholder = 'Nome'; c.valor.placeholder = '0,00';
    function cats() { var want = [['', 'Categoria']].concat(categories()); if (c.categoria.options.length === want.length) return; var v = c.categoria.value || (draft && draft.categoria) || ''; c.categoria.textContent = ''; want.forEach(function (o) { var x = el('option', '', o[1]); x.value = o[0]; c.categoria.appendChild(x); }); c.categoria.value = v; }
    function where1() { place(c, c.empresa.value || (filter.empresa !== SEM ? filter.empresa : ''), c.canal.value || (filter.canal !== SEM ? filter.canal : ''), c.tipo.value); if (c.canal.value && owner(c.canal.value) && (!c.empresa.value || channels(c.empresa.value).indexOf(c.canal.value) < 0)) c.empresa.value = owner(c.canal.value); }
    c.tipo.addEventListener('change', function () { if (c.tipo.value === 'saida') c.canal.value = ''; where1(); }); c.canal.addEventListener('change', where1); c.empresa.addEventListener('change', function () { var k = c.canal.value; place(c, c.empresa.value, channels(c.empresa.value).indexOf(k) >= 0 ? k : '', c.tipo.value); });
    function keep() { draft = {}; NAMES.forEach(function (name) { draft[name] = c[name].value; }); draft.valor = parse(c.valor.value) || 0; }
    function save() {
      var v = parse(c.valor.value); if (v === null || v <= 0) { NX.toast('Coloque o valor. Assim: 1.250,90'); c.valor.focus(); return; }
      keep(); var id = ++n; waitingFor.set(id, 'new'); plus.disabled = true;
      if (!send('save', { linha: { id: '', tipo: c.tipo.value, data: c.data.value, descricao: c.descricao.value.trim(), pessoa: c.pessoa.value.trim(), categoria: c.categoria.value, empresa: c.empresa.value, canal: c.canal.value, valor: v }, n: id })) plus.disabled = false;
    }
    NAMES.forEach(function (name, at) { var i = c[name]; node.appendChild(i); i.addEventListener('change', keep); i.addEventListener('input', keep);
      i.onkeydown = function (e) { if (e.key !== 'Enter') return; e.preventDefault(); if (name === 'valor') { save(); return; } for (var j = at + 1; j < NAMES.length; j++) if (c[NAMES[j]].offsetParent && !c[NAMES[j]].disabled) { c[NAMES[j]].focus(); return; } }; });
    node.appendChild(plus); cats(); where1();
    return { node: node, categories: function () { cats(); where1(); }, saved: function (ok) { plus.disabled = false; if (!ok) return; c.descricao.value = c.pessoa.value = c.valor.value = ''; c.categoria.value = ''; draft = null; if (showing()) c.descricao.focus(); } };
  }
  function exportSheet() {
    var f = {}; if (tab === 'relatorio') f = range(month); else { if (!allMonths) f = range(month); f.categoria = filter.categoria; f.tipo = filter.tipo; f.busca = filter.busca; }
    f.empresa = filter.empresa; f.canal = filter.canal;
    send('export', { filtro: f, nome: 'financas-' + (f.de ? f.de.slice(0, 7) : 'tudo') });
  }

  /* ---------- windows ---------- */
  function dialog(title) { dialogs.textContent = ''; var g = el('dialog', '', null, el('h3', '', title)); dialogs.appendChild(g); g.showModal(); g.close_ = function () { g.close(); g.remove(); }; return g; }
  function detail(l) {
    var g = dialog('Lançamento ' + l.id), c = cells(l), form = el('div', 'fn-form'), items = input('text', l.itens, 'O que comprou'), obs = input('text', l.obs, 'Observação'); items.maxLength = obs.maxLength = 500;
    add(form, field('Data', c.data), field('Tipo', c.tipo), field('Descrição', c.descricao, true), field('Cliente ou fornecedor', c.pessoa), shownCols() ? field('Empresa', c.empresa) : null, shownCols() ? field('Canal de venda', c.canal) : null, field('Categoria', c.categoria), field('Valor total (R$)', c.valor), field('O que comprou ou vendeu', items), field('Observação', obs, true));
    g.appendChild(form); c.empresa.onchange = function () { var k = c.canal.value; place(c, c.empresa.value, channels(c.empresa.value).indexOf(k) >= 0 ? k : '', c.tipo.value); }; c.canal.onchange = function () { var o = owner(c.canal.value); if (o && channels(c.empresa.value).indexOf(c.canal.value) < 0) c.empresa.value = o; }; c.tipo.onchange = function () { place(c, c.empresa.value, c.tipo.value === 'saida' ? '' : c.canal.value, c.tipo.value); };
    var parts = el('div'), rows = [];
    function part(p) {
      var v = input('text', p.valor ? cents(p.valor) : '', 'Valor da parcela'), due = input('date', p.vence, 'Vence em'), paid = input('date', p.paga_em, 'Paga em'), x = btn('×', function () { rows.splice(rows.indexOf(r), 1); line.remove(); }); v.inputMode = 'decimal'; x.setAttribute('aria-label', 'Tirar parcela');
      var line = el('div', 'fn-part', null, v, due, paid, x), r = { v: v, due: due, paid: paid, was: p }; rows.push(r); parts.appendChild(line);
    }
    var ph = el('div', 'fn-part m', null, el('span', '', 'Parcela (R$)'), el('span', '', 'Vence em'), el('span', '', 'Paga em'));
    add(g, el('h3', '', 'Parcelas'), ph, parts, el('div', 'row', null, btn('Adicionar parcela', function () { part({ vence: c.data.value }); })));
    g.children[g.children.length - 4].style.marginTop = '14px'; (l.parcelas || []).forEach(part);
    var from = { manual: 'Lançado à mão ou por voz', extrato: 'Veio do extrato', pix: 'Veio de uma notificação de Pix', nuvemshop: 'Pedido da Nuvemshop', bling: 'Pedido do Bling' };
    g.appendChild(el('p', 'm', (from[l.origem] || '') + (l.ligado ? '. Ligado a ' + l.ligado + ': não soma duas vezes.' : '')));
    if (l.possivel_repetida) { var d = l.possivel_repetida; g.appendChild(el('div', 'fn-bar', null, el('span', 'grow', 'Possível repetida de ' + d.id + ': ' + d.porque), btn('É a mesma', function () { g.close_(); send('same', { id: l.id, outro: d.id }); }), btn('São diferentes', function () { g.close_(); send('distinct', { id: l.id, outro: d.id }); }))); }
    g.appendChild(el('div', 'row', null, btn('Salvar', function () {
      var v = parse(c.valor.value); if (v === null || v <= 0) { NX.toast('Coloque o valor. Assim: 1.250,90'); return; }
      var out = []; for (var i = 0; i < rows.length; i++) { var r = rows[i], pv = parse(r.v.value); if (pv === null || pv <= 0 || !r.due.value) { NX.toast('Cada parcela precisa de valor e vencimento.'); return; } out.push({ valor: pv, vence: r.due.value, paga_em: r.paid.value, lembrete: r.was.lembrete || '' }); }
      var patch = { id: l.id, data: c.data.value, tipo: c.tipo.value, descricao: c.descricao.value.trim(), categoria: c.categoria.value, valor: v, itens: items.value.trim(), obs: obs.value.trim(), parcelas: out }; if (shownCols()) { patch.empresa = c.empresa.value; patch.canal = c.canal.value; } if (c.pessoa.value !== (l.pessoa || '')) patch.pessoa = c.pessoa.value.trim(); if (l.conferir) patch.conferir = false;
      var id = ++n; waitingFor.set(id, 'detail'); send('save', { linha: patch, n: id });
    }, 'p'), btn('Fechar', function () { g.close_(); }), el('span', 'grow'), btn('Excluir', function () { g.close_(); trash = l.id; send('remove', { id: l.id }); note(); })));
  }

  /* ---------- A receber e a pagar ---------- */
  function lateDays(d) { return Math.round((new Date(iso(new Date())) - new Date(d)) / 864e5); }
  function dues() {
    if (!bills) { body.appendChild(el('p', 'm', 'Carregando…')); return; }
    if (!bills.length) { body.appendChild(empty('Nada em aberto', 'Vendas e compras a prazo aparecem aqui, com o dia de cada parcela. Diga, por exemplo: “FOM, vendi 500 para o Fulano, 40% agora e o resto em 15 dias”.', btn('Lançar', function () { goto('lancamentos'); }, 'p'))); return; }
    var s = scroll(), two = el('div', 'fn-two'); two.style.marginTop = '0';
    [['entrada', 'A receber', 'Recebi'], ['saida', 'A pagar', 'Paguei']].forEach(function (k) {
      var mine = bills.filter(function (b) { return b.tipo === k[0]; }), sum = 0, late = 0; mine.forEach(function (b) { sum += b.valor; if (b.atrasada) late += b.valor; });
      var box = el('div', '', null, el('h3', '', k[1] + ': ' + money(sum)), late ? el('p', 'nao', 'Atrasado: ' + money(late)) : null), ul = el('ul'), shown = 0;
      function fillMore() { mine.slice(shown, shown + 100).forEach(function (b) {
        ul.appendChild(el('li', 'row', null, el('div', 'grow', null, el('strong', '', b.titulo), el('p', b.atrasada ? 'nao' : 'm', (b.atrasada ? 'Atrasado há ' + lateDays(b.vence) + (lateDays(b.vence) === 1 ? ' dia' : ' dias') + ', venceu ' : 'Vence ') + br(b.vence))), el('b', '', money(b.valor)), btn(k[2], function () { settle(b, k[2]); })));
      }); shown += 100; }
      fillMore(); box.appendChild(mine.length ? ul : el('p', 'm', 'Nada.')); if (mine.length > 100) { var b = btn('Mostrar mais', function () { fillMore(); if (shown >= mine.length) b.remove(); }); box.appendChild(b); } two.appendChild(box);
    });
    s.appendChild(two);
  }
  function settle(b, verb) {
    var g = dialog(verb + ' ' + money(b.valor) + '?'), day = input('date', iso(new Date()), 'Em que dia'); g.appendChild(el('p', '', b.titulo + ', vencimento ' + br(b.vence))); g.appendChild(field('Em que dia foi', day));
    g.appendChild(el('div', 'row', null, btn('Dar baixa', function () { g.close_(); send('settle', { id: b.id, parcela: b.parcela, dia: day.value }); }, 'p'), btn('Cancelar', function () { g.close_(); })));
  }

  /* ---------- Clientes e fornecedores ---------- */
  function people() {
    if (!data) { body.appendChild(el('p', 'm', 'Carregando…')); return; }
    var all = data.clientes || [], split = el('div', 'fn-split'), left = el('div'), right = el('div'); add(split, left, right); body.appendChild(split);
    var q = input('search', peopleSearch, 'Buscar cliente'), hits = [], scroller = el('div', 'fn-scroll');
    q.placeholder = 'Buscar nome, ID, telefone ou CNPJ';
    add(left, el('div', 'row', null, btn('Novo cliente', function () { person = 'novo:cliente'; history = null; render(); }, 'p'), btn('Novo fornecedor', function () { person = 'novo:fornecedor'; history = null; render(); })), q, scroller);
    var low = function (s) { return String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase(); };
    function find() { var w = low(peopleSearch); hits = all.filter(function (p) { return !w || low([p.nome, p.id, p.telefone, p.email, p.documento].join(' ')).indexOf(w) >= 0; }); }
    var v = vlist(scroller, 62, function () { return hits.length; }, function (i) { return hits[i].id; }, function (i) {
      var p = hits[i], b = btn('', function () { person = p.id; history = null; render(); askHistory(); }, 'fn-who fn-r'); b.style.position = 'absolute'; add(b, el('strong', '', p.nome), el('small', 'm', p.id + (p.a_receber ? ' · deve ' + money(p.a_receber) : p.a_pagar ? ' · você deve ' + money(p.a_pagar) : p.telefone ? ' · ' + p.telefone : ''))); b.setAttribute('aria-pressed', p.id === person); return b; }, function (node, i) { node.setAttribute('aria-pressed', hits[i].id === person); });
    q.oninput = function () { peopleSearch = q.value; find(); scroller.scrollTop = 0; v.clear(); v.draw(); };
    find(); v.draw();
    var cur = all.filter(function (p) { return p.id === person; })[0];
    if (!cur && person.indexOf('novo:') !== 0) { right.appendChild(all.length ? empty('Escolha um nome', 'Toque em um nome para ver e editar os dados e o histórico.') : empty('Nenhum cadastro ainda', 'Quem compra ou vende entra sozinho quando você lança com o nome. Ou cadastre agora.')); return; }
    var p = cur || {}, s = el('div', 'fn-scroll'), name = input('text', p.nome, 'Nome'), phone = input('tel', p.telefone, 'Telefone'), mail = input('email', p.email, 'E-mail'), doc = input('text', p.documento, 'CNPJ ou CPF'), obs = input('text', p.obs, 'Observação');
    var form = el('div', 'fn-form', null, field('Nome', name, true), field('Telefone', phone), field('E-mail', mail), field('CNPJ ou CPF', doc), field('Observação', obs));
    add(s, el('h3', '', cur ? p.id : person === 'novo:fornecedor' ? 'Novo fornecedor' : 'Novo cliente'), form);
    var save = el('div', 'row', null, btn('Salvar cadastro', function () { if (!name.value.trim()) { NX.toast('Escreva o nome.'); return; } var id = ++n; waitingFor.set(id, 'client'); send('saveClient', { pessoa: { id: cur ? p.id : '', tipo: person === 'novo:fornecedor' ? 'fornecedor' : 'cliente', nome: name.value.trim(), telefone: phone.value.trim(), email: mail.value.trim(), documento: doc.value.trim(), obs: obs.value.trim() }, n: id }); }, 'p')); save.style.marginTop = '10px'; s.appendChild(save);
    if (cur) {
      var t = el('div', 'fn-tiles', null, tile('Comprou de você', money(p.comprou)), tile('Deve a você', money(p.a_receber)), tile('Você gastou', money(p.gasto)), tile('Você deve', money(p.a_pagar))); t.style.marginTop = '14px'; s.appendChild(t);
      var out = (history || []).filter(function (l) { return l.possivel_repetida && l.origem !== 'manual'; });
      if (out.length) s.appendChild(el('p', 'av', 'Fora destes totais por parecer repetido: ' + out.length + ', ' + money(out.reduce(function (a, l) { return a + l.valor; }, 0)) + '. Decida em Conferir.'));
      var h = el('div', '', null, el('h3', '', 'Histórico')); h.style.marginTop = '14px';
      if (!history) h.appendChild(el('p', 'm', 'Carregando…')); else if (!history.length) h.appendChild(el('p', 'm', 'Nenhum lançamento.')); else { var ul = el('ul'); history.forEach(function (l) { ul.appendChild(el('li', 'row', null, el('span', 'm', br(l.data)), el('span', 'grow', l.descricao + (l.itens && l.descricao.indexOf(l.itens) < 0 ? ' (' + l.itens + ')' : '')), el('b', l.tipo === 'entrada' ? 'in' : 'out', money(l.valor)))); }); h.appendChild(ul); }
      s.appendChild(h);
    }
    right.appendChild(s);
  }

  /* ---------- Importar extrato ---------- */
  function pickFile() { done = null; preview = null; chosen = null; importing = ''; send('pick'); }
  function statement() {
    if (importing) { body.appendChild(empty('Lendo o arquivo…', 'O texto é lido aqui no tablet, sem internet.')); return; }
    if (done) { body.appendChild(empty(done.gravadas + (done.gravadas === 1 ? ' linha lançada' : ' linhas lançadas'), [done.ja_existiam ? done.ja_existiam + ' já estavam lançadas e não entraram de novo.' : '', done.repetidas ? done.repetidas + ' possíveis repetidas: confira antes de contar.' : '', done.baixas_sugeridas ? done.baixas_sugeridas + ' parecem pagamento de parcela em aberto.' : ''].join(' ').trim() || 'Tudo certo.', done.repetidas || done.baixas_sugeridas ? btn('Conferir', function () { done = null; goto('conferir'); }, 'p') : btn('Ver lançamentos', function () { done = null; goto('lancamentos'); }, 'p'), btn('Desfazer importação', function () { send('undo'); done = null; render(); }), btn('Outro arquivo', pickFile))); return; }
    if (!preview || preview.erro) { body.appendChild(empty(preview ? 'Não deu para usar este arquivo' : 'Traga o extrato do banco', preview ? preview.erro : 'Aceito PDF, OFX, CSV e XLSX. Baixe o extrato no site ou aplicativo do banco. Antes de lançar, você confere linha por linha.', btn(preview ? 'Escolher outro arquivo' : 'Escolher arquivo', pickFile, 'p'))); body.appendChild(sourcesBox()); return; }
    var p = preview.data, rows = p.linhas || [];
    if (!rows.length) { body.appendChild(empty('Não achei lançamentos neste arquivo', (p.problemas || []).join(' ') || 'Tente o extrato em OFX ou CSV.', btn('Escolher outro arquivo', pickFile, 'p'))); return; }
    var go = btn('', function () { var out = []; rows.forEach(function (r) { if (chosen.has(r.i)) out.push({ i: r.i, categoria: r.categoria }); }); go.disabled = true; var id = ++n; waitingFor.set(id, 'commit'); send('commit', { id: p.id, escolhidas: out, empresa: whose.value, n: id }); }, 'p');
    var whose = select(companyList('De qual empresa?'), importFor, 'Empresa do extrato'); whose.onchange = function () { importFor = whose.value; }; whose.style.display = shownCols() ? '' : 'none';
    function count() { go.textContent = 'Lançar selecionadas (' + chosen.size + ')'; go.disabled = !chosen.size; }
    var bal = p.saldo || {}, info = [preview.nome, p.banco, p.periodo && p.periodo.de ? br(p.periodo.de) + ' a ' + br(p.periodo.ate) : '', bal.final != null ? 'saldo final ' + money(bal.final) : ''].filter(Boolean).join(' · ');
    body.appendChild(el('div', 'row', null, el('p', 'grow', info), whose, btn('Marcar novas', function () { fresh(); v.clear(); v.draw(); count(); }), btn('Desmarcar', function () { chosen.clear(); v.clear(); v.draw(); count(); }), btn('Cancelar', function () { preview = null; render(); }), go));
    if (bal.fecha === false) body.appendChild(el('p', 'av', 'Atenção: o saldo não fecha com as linhas lidas. Pode faltar alguma; confira com o banco.'));
    (p.problemas || []).forEach(function (x) { body.appendChild(el('p', 'av', x)); });
    var scroller = scroll();
    function fresh() { chosen = new Set(); rows.forEach(function (r) { if (!r.ja_importada && !r.possivel_repetida) chosen.add(r.i); }); }
    if (!chosen) fresh();
    var v = vlist(scroller, 56, function () { return rows.length; }, function (i) { return rows[i].i; }, function (i) {
      var r = rows[i], box = input('checkbox', '', 'Lançar ' + r.descricao), cat = select(categories(), r.categoria, 'Categoria'), why = r.ja_importada ? 'Já importada antes' : r.possivel_repetida ? 'Parece repetida: ' + r.possivel_repetida.porque : r.certeza !== 'certa' ? 'Confira o valor e o sinal' : '';
      box.checked = chosen.has(r.i); box.disabled = !!r.ja_importada; cat.disabled = !!r.ja_importada;
      box.onchange = function () { if (box.checked) chosen.add(r.i); else chosen.delete(r.i); count(); }; cat.onchange = function () { r.categoria = cat.value; };
      var text = el('div', '', null, el('p', '', r.descricao), why ? el('p', r.ja_importada ? 'm' : 'av', why) : null); text.style.minWidth = 0; text.title = r.descricao + (why ? '. ' + why : '');
      return el('div', 'fn-imp fn-r' + (r.ja_importada ? ' ja' : r.possivel_repetida ? ' rep' : ''), null, el('label', '', null, box), el('span', '', br(r.data).slice(0, 5)), text, cat, el('span', 'val ' + (r.tipo === 'entrada' ? 'sim' : ''), (r.tipo === 'entrada' ? '+ ' : '- ') + cents(r.valor)));
    }, function (node, i) { var box = node.querySelector('input'); box.checked = chosen.has(rows[i].i); });
    count(); v.draw();
  }

  /* ---------- Relatório do mês ---------- */
  function report() {
    if (!data || !data.relatorio) { body.appendChild(el('p', 'm', 'Carregando…')); return; }
    var r = data.relatorio, a = r.antes || {}, s = scroll();
    s.appendChild(el('div', 'row', null, btn('Ler em voz alta', function () { NX.nativeSend('speak', { text: String(r.texto || '').slice(0, 3500) }); }, 'p'), btn('Parar leitura', function () { NX.nativeSend('speak_stop', {}); }), btn('Exportar planilha', exportSheet)));
    add(s, held(r));
    var t = el('div', 'fn-tiles', null, tile('Faturamento', money(r.faturamento), '', (r.vendas || 0) + (r.vendas === 1 ? ' venda' : ' vendas')), tile('Custos da empresa', money(r.custos)), tile('Resultado', money(r.lucro), r.lucro < 0 ? 'nao' : 'sim', r.margem_pct == null ? '' : 'Margem de ' + r.margem_pct + '%'), tile('Ticket médio', money(r.ticket_medio)), tile('Gasto pessoal', money(r.pessoal))); t.style.marginTop = '10px'; s.appendChild(t);
    var table = el('table'), head = el('tr'); ['Comparação', monthName(r.mes), monthName(shift(r.mes, -1)), 'Diferença'].forEach(function (x) { head.appendChild(el('th', '', x)); }); table.appendChild(head);
    [['Faturamento', 'faturamento'], ['Recebido', 'recebido'], ['Pago', 'pago'], ['Custos da empresa', 'custos'], ['Gasto pessoal', 'pessoal'], ['Resultado', 'lucro']].forEach(function (k) { var now = r[k[1]] || 0, was = a[k[1]] || 0; table.appendChild(el('tr', '', null, el('td', '', k[0]), el('td', '', money(now)), el('td', 'm', money(was)), el('td', '', (now > was ? '+' : '') + money(now - was)))); });
    var cats = el('div', '', null, el('h3', '', 'Saídas por categoria'), (r.por_categoria || []).length ? bars(r.por_categoria) : el('p', 'm', 'Nenhuma saída.'));
    s.appendChild(el('div', 'fn-two', null, el('div', '', null, table), cats));
    function share(title, rows, key) {
      var box = el('div', 'fn-share', null, el('h3', '', title)); rows = (rows || []).filter(function (x) { return x.valor || x.custos; }); if (!rows.length) { box.appendChild(el('p', 'm', 'Nenhuma venda marcada.')); return box; }
      var t = el('table'), h = el('tr'); [key === 'empresa' ? 'Empresa' : 'Canal', 'Vendas', 'Valor'].concat(key === 'empresa' ? ['Custos', 'Resultado'] : ['%']).forEach(function (x) { h.appendChild(el('th', '', x)); }); t.appendChild(h);
      rows.forEach(function (x) { var b = btn(x.nome, function () { filter[key] = x.id; again(); }), tr = el('tr', '', null, el('td', '', null, b), el('td', '', x.quantos), el('td', '', money(x.valor))); b.setAttribute('aria-label', 'Ver só ' + x.nome); if (key === 'empresa') add(tr, el('td', '', money(x.custos)), el('td', x.resultado < 0 ? 'nao' : 'sim', money(x.resultado))); else tr.appendChild(el('td', 'm', x.pct + '%')); t.appendChild(tr); });
      box.appendChild(t); return box;
    }
    if (shownCols()) s.appendChild(el('div', 'fn-two', null, share('Vendas por empresa', r.por_empresa, 'empresa'), share('Vendas por canal', r.por_canal, 'canal')));
    function lines(title, items, text, none) { var ul = el('ul'); (items || []).forEach(function (x) { ul.appendChild(el('li', '', text(x))); }); return el('div', '', null, el('h3', '', title), ul.children.length ? ul : el('p', 'm', none)); }
    s.appendChild(el('div', 'fn-two', null, das(r.das), lines('Maiores saídas', r.maiores_gastos, function (x) { return br(x.data).slice(0, 5) + ' · ' + x.descricao + (x.pessoa ? ' · ' + x.pessoa : '') + ' · ' + money(x.valor); }, 'Nenhuma.')));
    var next = r.proximos_30_dias || {};
    s.appendChild(el('div', 'fn-two', null, lines('Atrasados', r.atrasados, function (x) { return x.titulo + ' · ' + money(x.valor) + ' · venceu ' + br(x.vence); }, 'Nada atrasado.'), lines('Contas que se repetem', r.recorrentes, function (x) { return x.descricao + ' · perto do dia ' + x.dia + ' · ' + money(x.valor); }, 'Ainda não vi três meses iguais.')));
    s.appendChild(el('p', 'm', 'Próximos 30 dias: entra ' + money(next.entra) + ', sai ' + money(next.sai) + '.'));
  }
  function das(d) {
    var box = el('div', '', null, el('h3', '', 'DAS (imposto do mês)')); if (!d) return box;
    if ((d.falta || []).length) box.appendChild(el('p', 'av', d.falta.join(' ')));
    else box.appendChild(el('div', 'fn-tiles', null, tile('Estimativa', money(d.valor), '', 'Vence ' + br(d.vence) + (d.aliquota_efetiva ? ' · alíquota ' + d.aliquota_efetiva + '%' : ''))));
    box.appendChild(el('p', 'av', d.aviso || '')); (d.observacoes || []).forEach(function (x) { box.appendChild(el('p', 'm', x)); });
    var b = btn('Dados do DAS', function () { dasForm(d); }); b.style.marginTop = '8px'; box.appendChild(b); return box;
  }
  function dasForm(d) {
    var cfg = (data.opcoes && data.opcoes.das) || {}, g = dialog('Dados para estimar o DAS'), regime = select([['', 'Escolher'], ['mei', 'MEI'], ['simples', 'Simples Nacional']], cfg.regime || '', 'Regime'), what = select([['comercio', 'Comércio'], ['servico', 'Serviço'], ['comercio_servico', 'Comércio e serviço']], cfg.atividade || 'comercio', 'Atividade'), start = input('month', cfg.inicio || '', 'Início da empresa');
    g.appendChild(el('div', 'fn-form', null, field('Regime', regime), field('Atividade', what), field('Mês de abertura (se tiver menos de 1 ano)', start, true)));
    var old = el('div', 'fn-form'), months = [], known = cfg.historico || {};
    for (var i = 12; i >= 1; i--) { var m = shift(d.competencia || month, -i), v = input('text', known[m] != null ? cents(known[m]) : '', 'Faturamento de ' + monthName(m)); v.inputMode = 'decimal'; v.placeholder = d.meses && d.meses[m] != null ? cents(d.meses[m]) + ' (do livro)' : 'não informado'; months.push([m, v, known[m] != null]); old.appendChild(field(monthName(m), v)); }
    add(g, el('p', 'm', 'Faturamento de meses anteriores ao uso do aplicativo (R$). Em branco, vale o que está nos lançamentos.'), old);
    g.appendChild(el('div', 'row', null, btn('Salvar', function () {
      var h = {}; for (var j = 0; j < months.length; j++) { var x = months[j]; if (x[1].value.trim()) { var c = parse(x[1].value); if (c === null) { NX.toast('Valor inválido em ' + monthName(x[0])); return; } h[x[0]] = c; } else if (x[2]) h[x[0]] = null; }
      g.close_(); send('das', { dados: { regime: regime.value, atividade: what.value, inicio: start.value, historico: h } });
    }, 'p'), btn('Cancelar', function () { g.close_(); })));
  }

  /* ---------- Conferir e Pix ---------- */
  function side(l) { return el('div', 'fn-card', null, el('strong', '', l.descricao), el('p', '', money(l.valor) + ' · ' + br(l.data)), el('p', 'm', [l.pessoa, { manual: 'lançado à mão ou por voz', extrato: 'extrato', pix: 'notificação de Pix', nuvemshop: 'Nuvemshop', bling: 'Bling' }[l.origem], l.id].filter(Boolean).join(' · '))); }
  function check() {
    if (!data) { body.appendChild(el('p', 'm', 'Carregando…')); return; }
    var s = scroll(), all = data.pendencias || [];
    var twice = all.filter(function (x) { return x.tipo === 'repetida' || x.tipo === 'baixa'; }), read = all.filter(function (x) { return x.tipo === 'conferir'; }), loose = all.filter(function (x) { return x.tipo === 'classificar'; });
    if (!all.length) s.appendChild(el('p', 'sim', 'Nada para conferir.'));
    if (twice.length) { s.appendChild(el('h3', '', 'Pode ser o mesmo dinheiro')); twice.slice(0, 50).forEach(function (x) { var c = el('div', 'fn-card', null, el('p', 'av', x.porque), el('div', 'fn-pair', null, side(x.linha), side(x.linha_outra)), el('div', 'row', null, btn(x.tipo === 'baixa' ? 'É o pagamento dela' : 'É a mesma', function () { send('same', { id: x.id, outro: x.outro }); }, 'p'), btn('São diferentes', function () { send('distinct', { id: x.id, outro: x.outro }); }))); s.appendChild(c); }); }
    function ask1(title, items, verb) {
      if (!items.length) return; s.appendChild(el('h3', '', title));
      items.slice(0, 50).forEach(function (x) {
        var l = x.linha, cat = select(categories(), l.categoria, 'Categoria'), learn = input('checkbox', '', 'Usar sempre esta categoria'), label = el('label', 'row', null, learn, el('span', '', 'Sempre para este nome'));
        s.appendChild(el('div', 'fn-card row', null, el('div', 'grow', null, el('strong', '', (l.tipo === 'entrada' ? 'Recebido ' : 'Pago ') + money(l.valor) + (l.pessoa ? (l.tipo === 'entrada' ? ' de ' : ' para ') + l.pessoa : '')), el('p', 'm', br(l.data) + ' · ' + l.descricao)), cat, l.pessoa ? label : null,
          btn(verb, function () { send('confirm', { id: x.id, categoria: cat.value, aprender: learn.checked }); }, 'p'), btn('Excluir', function () { trash = x.id; send('remove', { id: x.id }); note(); })));
      });
    }
    ask1('Pix lidos', read, 'Está certo'); ask1('Sem categoria', loose, 'Guardar');
    s.appendChild(pixBox());
  }
  /** The bank and the Google account, connected once. The codes are typed in Android's own window and never pass through this page. */
  function sourcesBox() {
    var box = el('div', 'fn-card', null, el('h3', '', 'Sem baixar arquivo')); box.style.marginTop = '12px'; box.id = 'fnFontes';
    if (!sources) { box.appendChild(el('p', 'm', 'Carregando…')); send('fontes'); return box; }
    function line(which, name, text, on, say, extra) {
      var row = el('div', 'row', null, el('div', 'grow', null, el('strong', '', name + (on ? ': conectado' : '')), el('p', 'm', on && extra ? extra : text))); row.style.padding = '8px 0';
      if (on) { row.appendChild(btn(which === 'banco' ? 'Ler extrato agora' : 'Procurar agora', function () { NX.submitDirect(say); }, 'p')); row.appendChild(btn('Desligar', function () { send('fonte_desligar', { qual: which }); })); }
      else { row.appendChild(btn(which === 'banco' ? 'Conectar banco' : 'Conectar Google', function () { send('fonte_conectar', { qual: which }); }, 'p')); row.appendChild(btn('Abrir o site', function () { send('fonte_site', { qual: which }); })); }
      return row;
    }
    box.appendChild(line('banco', 'Banco, pelo Open Finance', 'Traz o extrato direto do banco. Só leitura: não faz Pix nem pagamento. Você autoriza no site da Pluggy.', sources.banco, 'atualize meu extrato do banco', sources.dias > 0 ? 'O segredo de acesso vence em cerca de ' + sources.dias + (sources.dias === 1 ? ' dia.' : ' dias.') : 'O segredo de acesso já deve ter vencido. Gere outro no site e conecte de novo.'));
    box.appendChild(line('google', 'Gmail e Drive', 'Procura boletos, faturas e notas em PDF. Só leitura, e cada conta só entra com o seu sim.', sources.google, 'procure boletos no meu e-mail', ''));
    return box;
  }
  function pixBox() {
    var box = el('div', 'fn-card', null, el('h3', '', 'Ler Pix das notificações')); box.style.marginTop = '12px'; box.id = 'fnPix';
    if (!pix) { box.appendChild(el('p', 'm', 'Carregando…')); return box; }
    var on = btn(pix.ligado ? 'Ligado' : 'Desligado', function () { send('pix_set', { on: !pix.ligado }); }, pix.ligado ? 'p' : ''); on.setAttribute('role', 'switch'); on.setAttribute('aria-checked', !!pix.ligado); on.setAttribute('aria-label', 'Ler Pix das notificações');
    box.appendChild(el('div', 'row', null, el('p', 'grow m', 'Só o texto do aviso de Pix concluído, e só dos aplicativos que você marcar. Guardo banco, valor, nome, data e hora. Não abro nem leio a tela do banco.'), on));
    if (!pix.ligado) return box;
    var auto = btn(pix.sozinho ? 'Ligado' : 'Desligado', function () { send('pix_auto', { on: !pix.sozinho }); }, pix.sozinho ? 'p' : ''); auto.setAttribute('role', 'switch'); auto.setAttribute('aria-checked', !!pix.sozinho); auto.setAttribute('aria-label', 'Lançar sozinha');
    box.appendChild(el('div', 'row', null, el('p', 'grow m', pix.sozinho ? 'Lançar sozinha: o Pix entra direto nas contas. O que parecer repetido espera você.' : 'Lançar sozinha: desligado, cada Pix espera você dizer que está certo.'), auto));
    if (!pix.acesso) box.appendChild(el('div', 'fn-bar', null, el('span', 'grow', 'Falta liberar o “Acesso às notificações” da OFOM no Android.'), btn('Liberar', function () { NX.nativeSend('permission', { which: 'notes' }); })));
    var ul = el('ul'); (pix.apps || []).forEach(function (a) { var c = input('checkbox', '', a.nome); c.checked = !!a.marcado; c.onchange = function () { send('pix_app', { app: a.id, on: c.checked }); }; var l = el('label', 'row', null, c, el('span', '', a.nome)); l.style.minHeight = '46px'; ul.appendChild(el('li', '', null, l)); });
    box.appendChild(ul.children.length ? ul : el('p', 'm', 'Não achei aplicativo de banco instalado.'));
    return box;
  }

  /* ---------- what arrives ---------- */
  function fail(text) { if (text) NX.toast(text); }
  /** Something arrived while the person types in a form: the page is not drawn over it. */
  function typing() { var a = document.activeElement; return tab === 'clientes' && !!a && a.tagName === 'INPUT' && body.contains(a); }
  function arrived(v) {
    var kind = waitingFor.get(v.n); if (v.n !== undefined) waitingFor.delete(v.n);
    switch (v.op) {
      case 'view':
        if (v.n === asked) { busy = false; working(); }
        if (v.erro) { fail(v.erro); if (v.n === asked) loading = null; return; }
        if (kind === 'history') { history = v.linhas || []; if (tab === 'clientes' && !typing()) render(); return; }
        if (v.n !== asked || (tab === 'lancamentos' && !loading)) return;
        data = v; known = v.opcoes || known; drawWhere(); total = v.total_linhas || 0; names.textContent = ''; (v.clientes || []).slice(0, 2000).forEach(function (p) { var o = el('option'); o.value = p.nome; names.appendChild(o); });
        if (tab === 'lancamentos') {
          var got = loading; got.lines = got.lines.concat(v.linhas || []);
          /* A sort by another column, or a refresh of a long list, needs the other pieces too. */
          var need = got.lines.length < total && (v.linhas || []).length && (got.lines.length < got.want && !got.append || !(sort.k === 'data' && sort.dir < 0));
          if (got.append) { if (sort.k === 'data' && sort.dir < 0) ids = ids.concat((v.linhas || []).map(function (l) { return l.id; })); else got.fresh = true; }
          /* While a long list is being read again, what is on the screen stays until the last piece. */
          if (!need || got.fresh || got.append) { lines = got.lines; if (got.fresh) ids = []; }
          if (need) { var f = query(); f.limite = CHUNK; f.pular = got.lines.length; asked = ++n; loading = { n: asked, lines: got.lines, want: got.want, fresh: got.fresh, append: got.append }; send('view', { filtro: f, n: asked }); } else loading = null;
          if (loading) { busy = true; working(); }
          updateSheet();
        } else { loading = null; if (!typing() && (tab !== 'importar' || !preview)) render(); }
        frame(); note(); return;
      case 'estado': state = v; note(); return;
      case 'due': bills = v.contas || []; if (tab === 'contas') render(); return;
      case 'fontes': sources = v; var was = document.getElementById('fnFontes'); if (was) was.replaceWith(sourcesBox()); return;
      case 'pix_novo': { var pl = v.linha || {}, inn = pl.tipo === 'entrada'; window.NXui && NXui.push({ kind: 'pix', source: 'Finanças', title: (inn ? 'Pix recebido, ' : 'Pix enviado, ') + money(pl.valor), text: [pl.banco, pl.pessoa ? (inn ? 'De ' : 'Para ') + pl.pessoa : '', br(pl.data) + ' às ' + pl.hora, pl.possivel_repetida ? 'Parece repetido: confira em Finanças' : pl.conferir ? 'Anotado para você conferir' : 'Lançado em Finanças'].filter(Boolean).join('. ') + '.', status: 'done' }, true); if (document.body.dataset.screen === 'financas' && !typing()) refresh(); return; }
      case 'pix': pix = v; var old = document.getElementById('fnPix'); if (old) old.replaceWith(pixBox()); return;
      case 'save':
        if (kind === 'new') { sheet && sheet.fresh.saved(!v.erro); if (!v.erro) { sheet && (sheet.scroller.scrollTop = 0); } }
        if (kind === 'detail' && !v.erro) { var g = dialogs.firstChild; if (g) g.close_(); }
        fail(v.erro); refresh(); return;
      case 'client': case 'saveClient':
        fail(v.erro); if (!v.erro) { NX.toast('Cadastro salvo.'); if (person.indexOf('novo:') === 0) person = ''; history = null; } refresh(); return;
      case 'commit':
        if (v.erro) { fail(v.erro); render(); return; } done = v; preview = null; chosen = null; if (tab === 'importar') render(); refresh(); return;
      case 'remove': if (v.erro) { trash = ''; note(); } fail(v.erro); refresh(); return;
      case 'undo': if (v.erro) fail(v.erro); else NX.toast('Desfeito.'); ids = []; refresh(); return;
      case 'previa':
        importing = ''; preview = v; chosen = null; done = null; if (tab !== 'importar') { tab = 'importar'; reset(); } else render(); if (v.abrir && !showing()) open('importar'); return;
      case 'lendo': importing = '1'; if (tab === 'importar') render(); return;
      case 'exportado': if (v.erro) fail(v.erro); else NX.toast('Planilha salva.'); return;
      case 'mudou': refresh(); return;
      default: fail(v.erro); refresh();
    }
  }
  UI.hooks.push(function (t, v) {
    if (t === 'fin') { arrived(v || {}); return true; }
    if (t === 'fin_go') { open('contas'); return true; }
    if (t === 'resumed' && showing()) refresh();
    return false;
  });
  function open(to) { if (to === 'pix') to = 'conferir'; if (to) tab = to; var was = showing(); NX.showView('financas'); if (was) reset(); }
  new MutationObserver(function () {
    if (showing()) { frame(); note(); render(); ask(); } else { dialogs.textContent = ''; }
  }).observe(document.body, { attributes: true, attributeFilter: ['data-screen'] });
  window.OniraFinancas = { open: open, parse: parse, cents: cents };
})();

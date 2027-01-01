/* OFOM Action Center: "Ações recomendadas" on the Painel screen. Draws what the tablet sends ("acoes"), sends back the
   person's decision ("acao_decidir") and decides nothing: every text is data, written with textContent, never run.
   Contract: docs/acao/TELA.md. Nothing is drawn while the Painel is closed; nothing here is animated. */
(function () {
  'use strict';
  var NX = window.NX, UI = window.NXui, view = document.getElementById('dashboardView');
  if (!NX || !UI || !view) return;

  /* Settings, "Respostas aos agentes": the fields are native windows; the page only learns the name and whether a key is stored. */
  var repoBtn = document.getElementById('respRepoBtn'), keyBtn = document.getElementById('respKeyBtn');
  if (repoBtn) repoBtn.onclick = function () { NX.nativeSend('resp_repo'); };
  if (keyBtn) keyBtn.onclick = function () { NX.nativeSend('resp_key'); };
  UI.hooks.push(function (type, v) {
    if (type === 'status' && v && repoBtn && keyBtn) {
      document.getElementById('respRepo').textContent = v.respRepo ? String(v.respRepo) : 'Não definido';
      document.getElementById('respKey').textContent = v.respKey ? 'Guardada neste tablet (oculta)' : 'Não guardada';
    }
    return false;
  });

  var GROUPS = [['URGENTES', 'Urgentes'], ['IMPORTANTES', 'Importantes'], ['AUTORIZACAO', 'Aguardando autorização'], ['ATENDIMENTO', 'Atendimento'], ['ORCAMENTOS', 'Orçamentos'], ['FINANCEIRO', 'Financeiro'], ['COMPROMISSOS', 'Compromissos'], ['OPERACIONAIS', 'Operacionais'], ['OPORTUNIDADES', 'Oportunidades'], ['ACOMPANHAMENTO', 'Acompanhamento']];
  var STATES = { NOVO: 'Novo', PENDENTE: 'Pendente', AGUARDANDO_AUTORIZACAO: 'Aguardando autorização', EM_EXECUCAO: 'Em execução', AGUARDANDO_TERCEIROS: 'Aguardando terceiros', ADIADO: 'Adiado', RESOLVIDO: 'Resolvido', NEGADO: 'Negado', FALHOU: 'Falhou', EXPIRADO: 'Expirado' };
  var CLOSED = { RESOLVIDO: 1, NEGADO: 1, EXPIRADO: 1 }, TASK = /^(ACOMPANHAR|RESPONDER|AUTORIZAR|ACAO_EXTERNA|OPORTUNIDADE|RISCO|URGENCIA|AGUARDANDO_OUTRO)$/;
  var ORIGINS = { agente: 'Agente', whatsapp: 'WhatsApp', email: 'E-mail', agenda: 'Agenda', android: 'Notificação do Android', painel: 'Painel', onira: 'OFOM' };
  /* a decision locks the card until the app answers, so that a second touch never sends it twice */
  var LOCKS = { confirmar: 1, negar: 1, responder: 1, reenviar: 1, resolvido: 1, cancelar: 1 };
  var PER_GROUP = 4, STEP = 12, MAX_FOLD = 12;

  var items = null, local = {}, cache = {}, shown = {}, folds = { done: false, info: false }, full = null, lastSaid = '';

  var css = '#nxAcoes{margin:0 0 18px;color:var(--mineral,#F4F5F2);font:15px/1.45 Inter,system-ui,sans-serif;text-align:left}#nxAcoes[hidden]{display:none}' +
    '#nxAcoes h2{font:700 22px/1.25 Manrope,Inter,sans-serif;margin:0 0 4px}#nxAcoes h3{font:700 15px/1.3 Manrope,Inter,sans-serif;margin:0;display:flex;justify-content:space-between;gap:8px}' +
    '.ac-sum{margin:0 0 12px;color:var(--mist,#AAB7C8)}.ac-groups{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,320px),1fr));gap:12px;align-items:start}' +
    '.ac-group{min-width:0;display:flex;flex-direction:column;gap:10px;padding:12px 10px;border:1px solid var(--outline,#354256);border-radius:20px}' +
    '.ac-card{position:relative;touch-action:pan-y;min-width:0;background:var(--graphite,#151D2A);border:1px solid var(--outline,#354256);border-radius:14px;padding:12px;overflow-wrap:anywhere}' +
    '.ac-card.ac-hot{border-color:var(--warn,#F7C76A)}.ac-card h4{margin:0;font:700 16px/1.3 Manrope,Inter,sans-serif;padding-right:48px}.ac-card p{margin:6px 0 0}.ac-card span.ac-k{font-size:13px;color:var(--mist,#AAB7C8)}' +
    '.ac-meta,.ac-note{font-size:13px;color:var(--mist,#AAB7C8)}.ac-warn{color:var(--warn,#F7C76A)}.ac-bad{color:var(--err,#FF9F9F)}' +
    '.ac-state{display:inline-block;margin-top:6px;margin-right:6px;padding:2px 10px;border:1px solid var(--outline,#354256);border-radius:20px;font-size:13px}' +
    '.ac-row{display:flex;flex-wrap:wrap;gap:8px;margin-top:10px}' +
    '#nxAcoes button,.ac-x button,.ac-x input,.ac-x textarea,#nxAcoes input,#nxAcoes textarea{font:inherit;color:var(--mineral,#F4F5F2);background:var(--raised,#202B3B);border:1px solid var(--outline,#354256);border-radius:12px;min-height:44px;min-width:44px;padding:8px 14px}' +
    '#nxAcoes button,.ac-x button{cursor:pointer}#nxAcoes button:focus-visible,.ac-x :focus-visible,#nxAcoes :focus-visible{outline:3px solid var(--info,#8CC4FF);outline-offset:2px}' +
    '#nxAcoes button.ac-yes,.ac-x button.ac-yes{background:var(--ember,#FF6B57);border-color:transparent;color:var(--void,#0B1018);font-weight:700}' +
    '#nxAcoes button:disabled,.ac-x button:disabled{opacity:.5;cursor:default}' +
    '#nxAcoes .ac-open{position:absolute;top:6px;right:6px;width:44px;height:44px;padding:0}' +
    '.ac-ask{margin-top:10px;padding:10px;border:1px solid var(--warn,#F7C76A);border-radius:12px}.ac-ask textarea,.ac-ask input{width:100%;box-sizing:border-box;margin-top:6px}' +
    '.ac-x{color:var(--mineral,#F4F5F2);font-size:15px}.ac-x .ac-card{border:0;padding:0;background:none}.ac-x h4{display:none}' +
    '.ac-fold{margin-top:12px}.ac-fold .ac-groups{margin-top:10px}.ac-sr{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);white-space:nowrap}';

  function el(tag, cls, text) { var e = document.createElement(tag); if (cls) e.className = cls; if (text !== undefined && text !== null && text !== '') e.textContent = text; return e; }
  function put(parent) { for (var i = 1; i < arguments.length; i++) if (arguments[i]) parent.appendChild(arguments[i]); return parent; }
  function btn(text, fn, cls, key) { var b = el('button', cls, text); b.type = 'button'; b.onclick = fn; b.dataset.k = key || text; return b; }
  function two(n) { return (n < 10 ? '0' : '') + n; }
  function iso(d) { return d.getFullYear() + '-' + two(d.getMonth() + 1) + '-' + two(d.getDate()) + 'T' + two(d.getHours()) + ':' + two(d.getMinutes()); }
  function when(t) { var m = /^(\d{4})-(\d\d)-(\d\d)(?:T(\d\d:\d\d))?/.exec(t || ''); return m ? m[3] + '/' + m[2] + (m[4] ? ' às ' + m[4] : '') : String(t || ''); }
  /* a date without time lasts until the end of the day */
  function past(t) { if (!t) return false; var d = new Date(String(t).length === 10 ? t + 'T23:59:59' : t); return !isNaN(d) && d.getTime() < Date.now(); }
  function level(p) { return p >= 80 ? 'urgente' : p >= 60 ? 'alta' : p >= 30 ? 'normal' : 'baixa'; }
  function title(e) { return e.assunto || e.resumo || e.acao || 'Sem título'; }
  function isTask(e) { return !!e.precisaAutorizacao || !!e.recado || (e.tipos || []).some(function (t) { return TASK.test(t); }); }
  /* what a confirmation was given to: if any of it changes, the pending confirmation is dropped */
  /* stable text of a value (keys sorted), used only to notice that a card changed */
  function stable(v) {
    if (v === null || v === undefined) return "null";
    if (Array.isArray(v)) return "[" + v.map(stable).join(",") + "]";
    if (typeof v === "object") return "{" + Object.keys(v).sort().map(function (k) { return stable(k) + ":" + stable(v[k]); }).join(",") + "}";
    if (typeof v === "string") return '"' + v.replace(/["\\]/g, "\\$&") + '"';
    return String(v);
  }
  function scope(e) { return stable([e.revisao, e.resumo, e.acao, e.botoes, e.recado]); }
  function state(e) {
    var s = local[e.id], now = scope(e), json = stable(e), mark = stable([e.estado, e.entrega, e.evidencia]);
    if (!s) s = local[e.id] = { scope: now, json: json, mark: mark };
    if (s.scope !== now) { s = local[e.id] = { scope: now, json: json, mark: mark, changed: !!(s.mode || s.sent) }; }
    else if (s.json !== json) {
      /* only a change of state, delivery or proof answers a decision: a new priority does not unlock the buttons */
      if (s.mark !== mark) { s.sent = false; s.note = ''; } else if (!s.sent) s.note = '';
      s.json = json; s.mark = mark;
    }
    return s;
  }
  function find(id) { return (items || []).filter(function (e) { return e.id === id; })[0]; }
  function say(text) { live.textContent = ''; live.textContent = text; }

  function send(e, decision, text) {
    var s = state(e);
    if (s.sent && LOCKS[decision]) return;
    var ok = NX.nativeSend('acao_decidir', { id: e.id, decisao: decision, texto: text || '', revisao: e.revisao || '' });
    s.mode = ''; s.draft = ''; s.changed = false;
    if (ok && LOCKS[decision]) s.sent = true;
    s.note = !ok ? 'Sem ligação com o aplicativo: nada foi enviado.' : decision === 'abrir_origem' ? 'Pedi para abrir a origem.' : 'Enviado ao aplicativo. Aguardando retorno.';
    refresh(e.id); say(title(e) + '. ' + s.note);
  }

  /* ---- one card ---- */
  function step(e, mode) { var s = state(e); s.mode = s.mode === mode ? '' : mode; s.draft = ''; s.note = ''; s.changed = false; refresh(e.id, s.mode ? '.ac-ask' : '[data-k="' + mode + '"]'); }

  function askBox(e, s) {
    var box = el('div', 'ac-ask'), mode = s.mode, b = e.botoes || {}, row = el('div', 'ac-row');
    box.tabIndex = -1; box.setAttribute('role', 'group');
    var back = btn('Voltar', function () { step(e, mode); }, '', 'voltar');
    var input = function (tag, label, max) { var i = el(tag); i.maxLength = max; i.value = s.draft || ''; i.setAttribute('aria-label', label); i.dataset.k = 'texto'; i.oninput = function () { s.draft = i.value; }; return i; };
    var text = function (label, decision, button, tag, max) {
      var i = input(tag, label, max), go = btn(button, function () { if (i.value.trim()) send(e, decision, i.value.trim()); else i.focus(); }, 'ac-yes');
      put(box, el('p', '', label), i); put(row, go, back);
    };
    var head = '';
    if (mode === 'confirmar' || mode === 'negar') {
      var o = b[mode] || {}, label = o.rotulo || (mode === 'confirmar' ? 'Confirmar' : 'Negar');
      head = label + '?'; put(box, el('p', '', head), el('p', 'ac-warn', 'Efeito: ' + o.efeito));
      put(row, btn('Sim, ' + label.charAt(0).toLowerCase() + label.slice(1), function () { send(e, mode, ''); }, 'ac-yes', 'sim'), back);
    } else if (mode === 'resolvido' || mode === 'cancelar') {
      head = mode === 'resolvido' ? 'Marcar como resolvido?' : 'Cancelar esta ação?';
      put(box, el('p', '', head), el('p', 'ac-warn', 'Efeito: ' + (mode === 'resolvido' ? 'fica registrado que você diz que foi resolvido. Nada é pago, enviado ou autorizado.' : (e.entrega ? 'o card é fechado. Se a sua resposta já saiu para o agente, cancelar não a desfaz.' : 'a ação sai da lista. Nada é respondido nem executado.'))));
      put(row, btn(mode === 'resolvido' ? 'Sim, está resolvido' : 'Sim, cancelar a ação', function () { send(e, mode, ''); }, 'ac-yes', 'sim'), back);
    } else if (mode === 'responder') { head = 'Responder'; text('Sua resposta para ' + (e.remetente || 'a origem'), 'responder', 'Enviar resposta', 'textarea', 1000); }
    else if (mode === 'anotacao') { head = 'Anotação'; text('Anotação (só para você)', 'anotacao', 'Guardar anotação', 'textarea', 600); }
    else if (mode === 'delegar') { head = 'Delegar'; text('Delegar para quem', 'delegar', 'Delegar', 'input', 80); put(box, el('p', 'ac-note', 'Só registra o responsável. Nenhuma mensagem é enviada.')); }
    else if (mode === 'adiar' || mode === 'lembrete') {
      head = mode === 'adiar' ? 'Adiar até quando?' : 'Lembrar quando?'; put(box, el('p', '', head));
      var now = new Date(), at = function (days, h) { var d = new Date(now); d.setDate(d.getDate() + days); d.setHours(h, 0, 0, 0); return d; }, soon = new Date(now.getTime() + 3600000);
      var opts = [['Em 1 hora', soon], now.getHours() < 17 ? ['Hoje às 18h', at(0, 18)] : null, ['Amanhã às 9h', at(1, 9)], ['Segunda às 9h', at((8 - now.getDay()) % 7 || 7, 9)]], quick = el('div', 'ac-row');
      opts.forEach(function (o) { if (o) quick.appendChild(btn(o[0], function () { send(e, mode, iso(o[1])); })); });
      var i = input('input', 'Outro dia e horário', 16); i.type = 'datetime-local';
      put(box, quick, i); put(row, btn('Usar este horário', function () { if (i.value) send(e, mode, i.value); else i.focus(); }, 'ac-yes'), back);
    } else if (mode === 'prioridade') {
      head = 'Mudar prioridade'; put(box, el('p', '', head));
      [['Urgente', '90'], ['Alta', '70'], ['Normal', '45'], ['Baixa', '15']].forEach(function (o) { var x = btn(o[0], function () { send(e, 'prioridade', o[1]); }); x.setAttribute('aria-pressed', String(level(e.prioridade) === o[0].toLowerCase())); row.appendChild(x); });
      row.appendChild(back);
    }
    box.setAttribute('aria-label', head);
    return put(box, row);
  }

  function card(e, big) {
    var s = state(e), r = e.recado, b = e.botoes || {}, closed = !!CLOSED[e.estado], task = isTask(e), sent = e.entrega && e.entrega.situacao;
    var a = el('article', 'ac-card'), uid = (big ? 'acx-' : 'ac-') + String(e.id).replace(/[^\w-]/g, '_'), h = el('h4', '', title(e));
    a.dataset.id = e.id; h.id = uid; a.setAttribute('aria-labelledby', uid); a.tabIndex = -1;
    if (!big) { a.dataset.x = 'acao'; a._detail = function () { expand(e.id, a); }; var x = btn('⤢', a._detail, 'ac-open', 'expandir'); x.setAttribute('aria-label', 'Expandir detalhes'); x.setAttribute('aria-describedby', uid); a.appendChild(x); }
    if (task && !closed && (e.prioridade >= 80 || e.estado === 'AGUARDANDO_AUTORIZACAO')) a.classList.add('ac-hot');
    put(a, h, el('p', 'ac-meta', [ORIGINS[e.origem] || e.origem, e.empresa, r ? '' : e.projeto, r ? '' : e.remetente].filter(Boolean).join(' · ')));
    put(a, el('span', 'ac-state', STATES[e.estado] || 'Novo'), task ? el('span', 'ac-state', 'Prioridade ' + level(e.prioridade)) : null, e.prazo ? el('span', 'ac-state' + (!closed && past(e.prazo) ? ' ac-bad' : ''), 'Prazo ' + when(e.prazo) + (!closed && past(e.prazo) ? ' (vencido)' : '')) : null);
    var facts = function (list) { list.forEach(function (p) { if (p[1]) a.appendChild(put(el('p'), el('span', 'ac-k', p[0] + ': '), document.createTextNode(String(p[1])))); }); };
    if (r) facts([['Agente', e.remetente], ['Projeto', e.projeto], ['Pedido', r.pedido || e.resumo], ['Contexto', r.contexto], ['Consequência', r.consequencia], ['Vale até', r.validade ? when(r.validade) : '']]);
    else if (e.resumo && e.resumo !== h.textContent) a.appendChild(el('p', '', e.resumo));
    if (e.sugestao) a.appendChild(el('p', '', 'Sugestão da OFOM: ' + e.sugestao));
    if (e.acao && !r) a.appendChild(el('p', 'ac-meta', 'Ação: ' + e.acao));
    var unsure = e.remetenteConferido === false && (!!r || e.precisaAutorizacao);
    if (unsure) a.appendChild(el('p', 'ac-bad', 'Remetente não conferido: não dá para autorizar por aqui.'));
    if (e.aviso && !closed) a.appendChild(el('p', 'ac-warn', e.aviso));
    (e.alertas || []).forEach(function (t) { a.appendChild(el('p', 'ac-warn', 'Atenção: ' + t)); });
    if (big) {
      var conf = typeof e.confianca === 'number' && e.confianca ? Math.round(e.confianca * 100) + '%' : '';
      facts([['Remetente', e.remetente], ['Recebido em', e.quando ? when(iso(new Date(e.quando))) : ''], ['Ferramentas', (e.ferramentas || []).join(', ')], ['Certeza da leitura', conf], ['Prova do estado', e.evidencia], ['Sessão de origem', r && r.sessao], ['Identificador', e.id]]);
    } else if (e.evidencia) a.appendChild(el('p', 'ac-meta', 'Prova: ' + e.evidencia));
    if (e.anotacao) a.appendChild(el('p', 'ac-meta', 'Sua anotação: ' + e.anotacao));
    if (e.delegado) a.appendChild(el('p', 'ac-meta', 'Delegado a: ' + e.delegado));
    if (e.lembrete) a.appendChild(el('p', 'ac-meta', 'Lembrete: ' + when(e.lembrete)));
    if (e.adiadoAte) a.appendChild(el('p', 'ac-meta', 'Adiado até ' + when(e.adiadoAte)));
    /* a reply is only "delivered" when the other side confirmed it */
    if (sent) {
      var ok = sent === 'recebida';
      a.appendChild(el('p', ok ? 'ac-meta' : sent === 'falhou' ? 'ac-bad' : 'ac-warn', (ok ? 'Recebimento confirmado' : sent === 'falhou' ? 'Pendente de entrega: o envio falhou' : 'Pendente de entrega: sem confirmação de recebimento') + (!ok && e.entrega.motivo ? ': ' + e.entrega.motivo : '') + (e.entrega.quando ? ' (' + when(e.entrega.quando) + ')' : '') + (e.entrega.texto ? '. Resposta: “' + e.entrega.texto + '”' : '')));
    }
    if (!task) return a; // praise, opinion and news: nothing to decide

    var row = el('div', 'ac-row'), busy = !!s.sent, late = r && past(r.validade), answered = sent && sent !== 'falhou';
    var decide = !closed && !answered && e.estado !== 'EM_EXECUCAO';
    var add = function (text, fn, cls, key, lock) { var x = btn(text, fn, cls, key); x.setAttribute('aria-describedby', uid); if (lock && busy) x.disabled = true; row.appendChild(x); return x; };
    var mode = function (text, m, cls, lock) { return add(text, function () { step(e, m); }, cls, m, lock); };
    if (decide) {
      /* no button without its effect written on the card */
      ['confirmar', 'negar'].forEach(function (k) {
        var o = b[k]; if (!o || !o.efeito || (k === 'confirmar' && (unsure || late))) return;
        a.appendChild(el('p', 'ac-note', 'Se ' + (o.rotulo || (k === 'confirmar' ? 'Confirmar' : 'Negar')).toLowerCase() + ': ' + o.efeito));
        mode(o.rotulo || (k === 'confirmar' ? 'Confirmar' : 'Negar'), k, k === 'confirmar' ? 'ac-yes' : '', true);
      });
      if (late) a.appendChild(el('p', 'ac-bad', 'O prazo desta autorização passou. É preciso um pedido novo.'));
      else if (e.precisaAutorizacao && !unsure && !(b.confirmar && b.confirmar.efeito)) a.appendChild(el('p', 'ac-note', 'O efeito não foi descrito, então não há botão de autorizar.'));
      if (b.responder) mode('Responder', 'responder', '', true);
    }
    if (sent === 'falhou' && !closed) add('Enviar de novo', function () { send(e, 'reenviar', ''); }, '', 'reenviar', true);
    if (e.abreOrigem) add('Abrir origem', function () { send(e, 'abrir_origem', ''); }, '', 'abrir_origem');
    if (!closed) {
      var open = add(s.more ? 'Menos ações' : 'Mais ações', function () { s.more = !s.more; refresh(e.id, '[data-k="mais"]'); }, '', 'mais');
      open.setAttribute('aria-expanded', String(!!s.more));
    }
    a.appendChild(row);
    if (s.more && !closed) {
      row = el('div', 'ac-row');
      mode('Adiar', 'adiar'); mode('Criar lembrete', 'lembrete'); mode('Prioridade', 'prioridade'); mode('Anotação', 'anotacao'); mode('Delegar', 'delegar'); mode('Marcar resolvido', 'resolvido', '', true); mode('Cancelar ação', 'cancelar', '', true);
      a.appendChild(row);
    }
    if (s.mode) a.appendChild(askBox(e, s));
    if (s.changed) a.appendChild(el('p', 'ac-warn', 'Este pedido mudou. Confira de novo antes de decidir.'));
    if (s.note) a.appendChild(el('p', 'ac-note', s.note));
    return a;
  }

  /* ---- the section ---- */
  var box = el('section'), live = el('p', 'ac-sr'), body = el('div'), head = el('h2', '', 'Ações recomendadas');
  box.id = 'nxAcoes'; box.hidden = true; head.id = 'ac-head'; box.setAttribute('aria-labelledby', head.id); live.setAttribute('role', 'status');
  put(box, head, body, live);
  document.head.appendChild(put(el('style'), document.createTextNode(css)));
  function place() { var t = view.querySelector('.dash-title'); if (t) { if (t.nextElementSibling !== box) t.after(box); } else if (view.firstChild !== box) view.prepend(box); }
  place();
  new MutationObserver(place).observe(view, { childList: true }); // the older board creates itself right under the title

  /* a card that did not change keeps its element: what is being typed and the focus stay */
  function node(e) {
    var s = state(e), key = stable([e, s.mode, s.more, s.sent, s.note, s.changed, past(e.prazo), e.recado && past(e.recado.validade)]), c = cache[e.id];
    if (!c || c.key !== key) c = cache[e.id] = { key: key, el: card(e, false) };
    return c.el;
  }
  function order(a, b) { return (b.prioridade || 0) - (a.prioridade || 0) || (b.quando || 0) - (a.quando || 0); }
  function fold(key, label, list) {
    if (!list.length) return null;
    var w = el('div', 'ac-fold'), b = btn(label + ' (' + list.length + ')', function () { folds[key] = !folds[key]; render(); }, '', 'fold-' + key);
    b.setAttribute('aria-expanded', String(folds[key])); w.appendChild(b);
    if (folds[key]) { var g = el('div', 'ac-groups'); list.slice(0, MAX_FOLD).forEach(function (e) { g.appendChild(node(e)); }); w.appendChild(g); if (list.length > MAX_FOLD) w.appendChild(el('p', 'ac-note', 'Mostrando as ' + MAX_FOLD + ' primeiras.')); }
    return w;
  }
  function visible() { return NX.view === 'dashboard' && !document.hidden; }
  function render() {
    if (items === null) return;
    box.hidden = false; place();
    var held = document.activeElement, inCard = held && box.contains(held) ? held.closest('.ac-card') : null, key = held && held.dataset ? held.dataset.k : '';
    var open = [], done = [], info = [];
    items.forEach(function (e) { (!isTask(e) ? info : CLOSED[e.estado] ? done : open).push(e); });
    var auth = open.filter(function (e) { return e.estado === 'AGUARDANDO_AUTORIZACAO'; }).length;
    var sum = !open.length ? 'Nada para resolver agora.' : open.length + (open.length === 1 ? ' ação aberta' : ' ações abertas') + (auth ? ', ' + auth + ' aguardando sua autorização' : '') + '.';
    var out = document.createDocumentFragment(), grid = el('div', 'ac-groups');
    out.appendChild(el('p', 'ac-sum', sum));
    GROUPS.forEach(function (g) {
      var list = open.filter(function (e) { return (GROUPS.some(function (x) { return x[0] === e.categoria; }) ? e.categoria : 'ACOMPANHAMENTO') === g[0]; }).sort(order);
      if (!list.length) return;
      var sec = el('section', 'ac-group'), h = el('h3'), max = shown[g[0]] || PER_GROUP;
      h.id = 'ac-g-' + g[0]; put(h, el('span', '', g[1]), el('span', 'ac-meta', String(list.length))); sec.setAttribute('aria-labelledby', h.id); sec.appendChild(h);
      list.slice(0, max).forEach(function (e) { sec.appendChild(node(e)); });
      if (list.length > max) sec.appendChild(btn('Mostrar mais (' + (list.length - max) + ')', function () { shown[g[0]] = max + STEP; render(); }, '', 'mais-' + g[0]));
      grid.appendChild(sec);
    });
    put(out, grid, fold('info', 'Só para saber', info.sort(order)), fold('done', 'Encerradas', done.sort(order)));
    var scroll = view.scrollTop;
    body.replaceChildren(out);
    view.scrollTop = scroll;
    if (held && !held.isConnected && key) { var from = inCard ? body.querySelector('.ac-card[data-id="' + CSS.escape(inCard.dataset.id) + '"]') : body; var again = from && from.querySelector('[data-k="' + CSS.escape(key) + '"]'); if (again) again.focus(); }
    else if (held && held.isConnected && body.contains(held) && document.activeElement !== held) held.focus();
    if (sum !== lastSaid) { lastSaid = sum; say(sum); }
  }
  /* after a touch: redraw, and take the focus to where the person has to look */
  function refresh(id, focus) {
    render(); fill();
    if (!focus) return;
    var root = full && full.host.isConnected && NXui_open() ? full.host : body, c = root.querySelector('.ac-card[data-id="' + CSS.escape(id) + '"]'), t = c && c.querySelector(focus);
    if (t) { t.focus({ preventScroll: true }); t.scrollIntoView({ block: 'nearest' }); }
  }

  /* ---- expanded view: the same overlay every card of OFOM uses, so the pinch that closes it is the same ---- */
  function NXui_open() { return !!(window.NXexpand && window.NXexpand.open_); }
  function fill() {
    if (!full || !full.host.isConnected || !NXui_open()) return;
    var e = find(full.id);
    var held = document.activeElement, key = held && full.host.contains(held) ? held.dataset.k : '';
    var sig = e ? stable([e, state(e).mode, state(e).more, state(e).sent, state(e).note, state(e).changed]) : '';
    if (sig === full.sig) return; // what is being typed in an unchanged card stays
    full.sig = sig;
    full.host.replaceChildren(e ? card(e, true) : el('p', '', 'Esta ação saiu da lista.'));
    if (key) { var again = full.host.querySelector('[data-k="' + CSS.escape(key) + '"]'); if (again) again.focus(); }
  }
  function expand(id, from) {
    var e = find(id); if (!e || !window.NXexpand) return;
    var ov = window.NXexpand.open(from, e.origem === 'agente' ? 'Agente' : ORIGINS[e.origem] || 'OFOM', title(e), '', []), host = el('div', 'ac-x');
    ov.querySelector('.nx-x-body').replaceChildren(host); ov.setAttribute('aria-label', title(e));
    full = { id: id, host: host, sig: '' }; fill();
    var close = ov.querySelector('.nx-x-close'); close.style.minHeight = '44px'; close.focus();
  }
  var overlay = document.getElementById('nxExpand');
  if (overlay) new MutationObserver(function () {
    if (!overlay.hidden || !full) return;
    var id = full.id; full = null;
    var c = body.querySelector('.ac-card[data-id="' + CSS.escape(id) + '"] .ac-open'); if (c) c.focus({ preventScroll: true });
  }).observe(overlay, { attributes: true, attributeFilter: ['hidden'] });

  /* ---- messages ---- */
  /* news from the app never redraws the field being written in: it is shown after the field loses the focus */
  function paint() { if (UI.later(box, 'acoes', paint) || (full && UI.later(full.host, 'acoes', paint))) return; if (visible()) render(); fill(); }
  function take(v) {
    var list = Array.isArray(v) ? v : v && v.itens; if (!Array.isArray(list)) return;
    var seen = {};
    items = list.filter(function (e) { if (!e || !e.id || seen[e.id]) return false; return (seen[e.id] = true); });
    Object.keys(local).forEach(function (id) { if (!seen[id]) delete local[id]; });
    Object.keys(cache).forEach(function (id) { if (!seen[id]) delete cache[id]; });
    paint();
  }
  UI.hooks.push(function (type, v) {
    if (type === 'acoes') { take(v); return true; }
    if (type === 'acao_retorno') { var e = v && find(v.id); if (e) { var s = state(e); s.sent = false; s.note = String(v.texto || (v.ok ? 'Feito.' : 'Não deu certo.')); paint(); say(title(e) + '. ' + s.note); } return true; }
    return false;
  });
  function enter() { if (NX.view !== 'dashboard') return; place(); NX.nativeSend('acao_listar'); render(); }
  var before = window.NXonView;
  window.NXonView = function (v) { if (before) before(v); enter(); };
  document.addEventListener('visibilitychange', function () { if (visible()) paint(); });
  window.OniraAcoes = { take: take };
  enter();
})();

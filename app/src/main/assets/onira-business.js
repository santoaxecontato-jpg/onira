/* ONIRA Business: the screen "Empresas". Draws what the tablet sends and calculates nothing. Keys are never typed here: Android shows its own fields. */
(function () {
  'use strict';
  var CSS = '.ob{color:var(--onira-text,#F4F5F2);font:15px/1.45 Inter,system-ui,sans-serif;display:grid;gap:20px;padding:20px;max-width:1240px;margin:0 auto}' +
    '.ob *{box-sizing:border-box}.ob>*,.ob .two>*{min-width:0}.ob table{overflow-wrap:anywhere}.ob h2,.ob h3,.ob p{margin:0}.ob h2{font:600 26px/1.2 Manrope,Inter,sans-serif}.ob h3{font:600 17px/1.3 Manrope,Inter,sans-serif;margin-bottom:10px}' +
    '.ob header{display:flex;gap:16px;align-items:center;justify-content:space-between;flex-wrap:wrap}.ob .m{color:var(--onira-text-muted,#AAB7C8)}' +
    '.ob select,.ob button{font:inherit;color:inherit;background:var(--onira-surface-raised,#202B3B);border:1px solid var(--onira-outline,#354256);border-radius:12px;min-height:48px;padding:0 16px}' +
    '.ob button{cursor:pointer;text-align:left}.ob :focus-visible{outline:3px solid var(--onira-focus,#8CC4FF);outline-offset:2px}' +
    '.ob .g{display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:12px}.ob .k{display:grid;gap:2px;padding:14px 16px;align-content:start;width:100%}.ob .k b{font:600 23px/1.25 Manrope,Inter,sans-serif;font-variant-numeric:tabular-nums}.ob .k small{font-size:13px}' +
    '.ob .two{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,420px),1fr));gap:28px}.ob ol,.ob ul{margin:0;padding:0;list-style:none}.ob li{padding:12px 0;border-top:1px solid var(--onira-outline,#354256)}.ob li:first-child{border-top:0;padding-top:0}' +
    '.ob .sim{color:var(--onira-success,#65D9AD)}.ob .nao,.ob .g3{color:var(--onira-error,#FF9F9F)}.ob .g2,.ob .av{color:var(--onira-warning,#F7C76A)}' +
    '.ob table{border-collapse:collapse;width:100%;font-variant-numeric:tabular-nums}.ob th,.ob td{text-align:left;padding:10px 12px 10px 0;border-top:1px solid var(--onira-outline,#354256);vertical-align:top}.ob th{border-top:0;font-weight:500;color:var(--onira-text-muted,#AAB7C8)}.ob .w{overflow-x:auto}' +
    '.ob .row{display:flex;gap:10px;flex-wrap:wrap;align-items:end}.ob label{display:grid;gap:4px;font-size:13px;color:var(--onira-text-muted,#AAB7C8)}.ob label select,.ob input{font:inherit;font-size:15px;color:var(--onira-text,#F4F5F2);background:var(--onira-surface-raised,#202B3B);border:1px solid var(--onira-outline,#354256);border-radius:12px;min-height:48px;padding:0 12px;max-width:230px}.ob .p{background:var(--onira-primary,#FF6B57);border-color:transparent;color:var(--onira-on-primary,#0B1018);font-weight:600}.ob .note{margin:4px 0}.ob [aria-pressed=true]{border-color:var(--onira-primary,#FF6B57);color:var(--onira-primary,#FF6B57)}' +
    '.ob .bars{display:flex;align-items:flex-end;gap:2px;height:150px}.ob .bars i{flex:1;min-width:2px;background:var(--onira-info,#8CC4FF);border-radius:4px 4px 0 0}.ob .bars i.z{background:var(--onira-outline,#354256)}.ob .bars i.on{background:var(--onira-text,#F4F5F2)}.ob .axis{display:flex;justify-content:space-between;font-size:13px}.ob .set1{display:flex;gap:14px;align-items:center;justify-content:space-between;flex-wrap:wrap}.ob .set1>div:first-child{flex:1 1 320px;min-width:0}' +
    '.ob .cash li{display:grid;gap:6px}.ob .track{height:8px;background:var(--onira-surface-raised,#202B3B);border-radius:4px;overflow:hidden}.ob .track i{display:block;height:100%;background:var(--onira-info,#8CC4FF);border-radius:4px}.ob .track.out i{background:var(--onira-primary,#FF6B57)}.ob .track.q i{background:var(--onira-warning,#F7C76A)}.ob h4{margin:14px 0 6px;font:600 15px/1.3 Manrope,Inter,sans-serif}' +
    '.ob dialog{color:inherit;background:var(--onira-surface,#151D2A);border:1px solid var(--onira-outline,#354256);border-radius:12px;padding:24px;width:min(560px,92vw);max-height:86vh;overflow:auto}.ob dialog::backdrop{background:rgba(5,8,13,.7)}.ob dialog p{margin:0 0 12px}.ob dialog h3{font-size:21px}';
  /** Text always enters as text: a campaign name can never become page code. */
  function el(tag, cls, text) { var e = document.createElement(tag); if (cls) e.className = cls; if (text !== undefined && text !== null) e.textContent = text; for (var i = 3; i < arguments.length; i++) if (arguments[i]) e.appendChild(arguments[i]); return e; }
  function line(name, text) { var p = el('p'); if (!text || !text.length) return null; p.appendChild(el('strong', '', name + ': ')); p.appendChild(document.createTextNode(Array.isArray(text) ? text.join('; ') : text)); return p; }
  function newer(on) { var i = el('input'); i.placeholder = 'Nome da empresa'; i.maxLength = 40; i.setAttribute('aria-label', 'Nome da empresa'); return el('div', 'row', null, i, btn('Cadastrar', function () { if (i.value.trim()) on.send('biz_new', { nome: i.value.trim() }); })); }
  var KIND = { perda: ['nao', 'Não se paga'], lucro: ['sim', 'Se paga'], sem_margem: ['av', 'Falta custo'], sem_gasto: ['m', 'Sem gasto'] };

  function day(x) { return x ? x.slice(8, 10) + '/' + x.slice(5, 7) : ''; }
  function btn(text, fn, cls) { var b = el('button', cls || '', text); b.type = 'button'; b.onclick = fn; return b; }
  function choose(label, list, value, fn) { var s = el('select'); list.forEach(function (o) { var x = el('option', '', o[1]); x.value = o[0]; x.selected = o[0] === value; s.appendChild(x); }); s.onchange = function () { fn(s.value); }; return el('label', '', label, s); }
  var TIMES = [['7d', '7 dias'], ['30d', '30 dias'], ['90d', '90 dias'], ['mes', 'Este mês'], ['mes_passado', 'Mês passado'], ['outro', 'Escolher datas']];
  function filters(d, on) {
    var f = d.filtro, o = d.opcoes, go = function (k, v) { var n = {}; Object.keys(f).forEach(function (x) { if (x !== 'fonte') n[x] = f[x]; }); n[k] = v; if (k === 'periodo' && v !== 'outro') { delete n.de; delete n.ate; } on.filter(n); }, all = [['', 'Todos']], row = el('div', 'row');
    row.appendChild(choose('Período', TIMES, f.periodo, function (v) { go('periodo', v); }));
    if (f.periodo === 'outro') ['de', 'ate'].forEach(function (k) { var i = el('input'); i.type = 'date'; i.value = f[k]; i.onchange = function () { if (i.value) go(k, i.value); }; row.appendChild(el('label', '', k === 'de' ? 'De' : 'Até', i)); });
    row.appendChild(choose('Canal', all.concat(o.canais.map(function (x) { return [x, x]; })), f.canal, function (v) { go('canal', v); }));
    row.appendChild(choose('Produto', all.concat(o.produtos.map(function (x) { return [x.id, x.nome]; })), f.produto, function (v) { go('produto', v); }));
    row.appendChild(choose('Campanha', [['', 'Todas']].concat(o.campanhas.map(function (x) { return [x.id, x.nome]; })), f.campanha, function (v) { go('campanha', v); }));
    if (f.canal || f.produto || f.campanha) row.appendChild(btn('Limpar filtros', function () { on.filter({ periodo: f.periodo, de: f.de, ate: f.ate }); }));
    var box = el('div', '', null, row); (d.notas || []).forEach(function (n) { box.appendChild(el('p', 'm note', n)); }); return box;
  }
  function chart(d) {
    var s = d.serie, max = 0; s.forEach(function (x) { max = Math.max(max, x.v); }); if (!max) return null; var week = s.length > 1 && (new Date(s[1].dia) - new Date(s[0].dia)) > 864e5, title = 'Vendas por ' + (week ? 'semana' : 'dia'), say = el('p', 'm', 'Toque em uma barra para ver o valor.'), bars = el('div', 'bars'), last = null; bars.setAttribute('role', 'group'); bars.setAttribute('aria-label', title + ', maior valor ' + s.reduce(function (a, b) { return b.v > a.v ? b : a; }).texto);
    s.forEach(function (x) { var i = el('i', x.v ? '' : 'z'); i.style.height = (x.v ? Math.max(3, x.v / max * 100) : 1.5) + '%'; i.title = (week ? 'Semana de ' : '') + day(x.dia) + ': ' + x.texto; bars.appendChild(i); });
    bars.onclick = bars.onpointermove = function (e) { var r = bars.getBoundingClientRect(), i = Math.max(0, Math.min(s.length - 1, Math.floor((e.clientX - r.left) / r.width * s.length))); if (last) last.classList.remove('on'); last = bars.children[i]; last.classList.add('on'); say.textContent = last.title; };
    return el('div', '', null, el('h3', '', title), bars, el('div', 'axis m', null, el('span', '', day(s[0].dia)), el('span', '', day(s[s.length - 1].dia))), say);
  }
  function cash(x, on) {
    var box = el('div', '', null, el('h3', '', 'Entradas e saídas do banco'), el('p', '', x.resumo));
    [['Entradas', x.entradas, ''], ['Saídas', x.saidas, 'out']].forEach(function (p) { if (!p[1].length) return; var ul = el('ul', 'cash'); p[1].forEach(function (r) { var bar = el('i'); bar.style.width = Math.max(2, r.parte) + '%'; ul.appendChild(el('li', '', null, el('div', 'set1', null, el('span', '', r.nome + (r.grupo === 'fixo' ? ' · fixo' : '')), el('strong', '', r.valor + ' · ' + r.parte + '%')), el('div', 'track ' + (r.id === '?-' ? 'q' : p[2]), null, bar))); }); box.appendChild(el('h4', '', p[0])); box.appendChild(ul); });
    if (x.a_classificar.length) { var ul = el('ul'); x.a_classificar.forEach(function (r) { var cats = r.entrada ? x.categorias_entrada : x.categorias_saida; ul.appendChild(el('li', 'set1', null, el('div', '', null, el('strong', '', r.texto), el('p', 'm', day(r.dia) + ' · ' + r.valor)), choose('Categoria', [['', 'Escolher']].concat(cats), '', function (v) { if (v) on.send('biz_category', { id: r.id, categoria: v }); }))); }); box.appendChild(el('h4', '', 'A classificar')); box.appendChild(el('p', 'm', 'Escolha uma vez: os próximos lançamentos com o mesmo texto entram sozinhos na categoria.')); box.appendChild(ul); }
    (x.notas || []).forEach(function (n) { box.appendChild(el('p', 'm note', n)); }); return box;
  }
  function setup(d, on) {
    var box = el('div', '', null, el('h3', '', 'De onde vêm os números')), ul = el('ul'); ul.appendChild(el('li', 'set1', null, el('div', '', null, el('strong', '', 'Planilha ou extrato'), el('p', 'm', 'Vendas ou produtos em .xlsx ou .csv, e extrato do banco em .ofx. Você vê o resumo antes de guardar.')), btn('Escolher arquivo', function () { on.send('biz_file'); }, 'p')));
    (d.conexoes || []).forEach(function (c) { var act = el('div', 'row'); if (c.lendo) act.appendChild(el('span', 'm', 'Lendo…')); else if (c.ligado) { act.appendChild(btn('Atualizar', function () { on.send('biz_sync', { sistema: c.id }); })); act.appendChild(btn('Desconectar', function () { on.send('biz_forget', { sistema: c.id }); })); } else { act.appendChild(btn(c.meio ? 'Trocar chave' : c.id === 'revenda' ? 'Usar meu app Santo Axé Revenda (recomendado)' : c.id === 'nuvemshop' ? 'Aplicativo sob medida' : 'Conectar', function () { on.send('biz_key', { sistema: c.id }); }, c.id === 'revenda' ? 'p' : '')); if (c.meio) { act.appendChild(btn('Autorizar', function () { on.send('biz_login'); }, 'p')); act.appendChild(btn('Colar endereço', function () { on.send('biz_login_paste'); })); } } ul.appendChild(el('li', 'set1', null, el('div', '', null, el('strong', '', c.nome), el('p', 'm', c.ultimo || (c.ligado ? 'Conectado, ainda sem leitura.' : c.meio ? 'Chave guardada. Falta autorizar no site do Bling.' : 'Não conectado. Só leitura: nunca muda pedido, preço ou estoque.'))), act)); }); box.appendChild(ul); return box;
  }
  /** What the owner's Revenda app told. An unknown number is said as unknown, never as zero. */
  function resale(r) {
    if (!r || !r.em) return null; var box = el('div', '', null, el('h3', '', 'Santo Axé Revenda')), s = r.loja, v = r.vendas, money = function (x) { return 'R$ ' + Number(x || 0).toFixed(2).replace('.', ',').replace(/\B(?=(\d{3})+(?!\d))/g, '.'); };
    box.appendChild(el('p', '', s ? s.publicados + ' produtos publicados, ' + s.esgotados + ' itens esgotados, ' + s.semFoto + ' sem foto' : 'Produtos não lidos: ' + (r.lojaMotivo || 'sem dado')));
    box.appendChild(el('p', '', v ? 'Pagos: hoje ' + v.hoje.quantidade + ' (' + money(v.hoje.total) + '), 7 dias ' + v.dias7.quantidade + ' (' + money(v.dias7.total) + '), 30 dias ' + v.dias30.quantidade + ' (' + money(v.dias30.total) + ')' : 'Vendas não lidas: ' + (r.vendasMotivo === 'sem permissão' ? 'o app não tem permissão de ver pedidos' : r.vendasMotivo || 'sem dado')));
    var ul = el('ul'); (r.revendedores || []).forEach(function (x) { ul.appendChild(el('li', '', null, el('strong', '', x.loja), el('p', 'm', [x.ativo ? 'Ativa' : 'Pausada', x.montada ? 'montada' : 'não montada', x.conectada ? '' : 'sem acesso', x.status, x.em].filter(Boolean).join(' · ')))); }); box.appendChild(el('h4', '', 'Revendedores')); box.appendChild(ul.children.length ? ul : el('p', 'm', 'Nenhum revendedor conectado.')); return box;
  }
  /** Step by step to connect the store. Each button opens a fixed page; the key is typed only in Android's own window. */
  function guide(d, on) {
    var box = el('div', '', null, el('h3', '', 'Ligar a Nuvemshop, passo a passo')), ol = el('ol');
    [['1. Entre no painel da loja', 'No navegador do tablet, com a conta principal da loja. O aplicativo Nuvemshop não precisa estar aberto.', 'Abrir o painel', 'painel'],
     ['2. Crie o aplicativo sob medida', 'No menu, Aplicativos, Aplicativos sob medida, Criar aplicativo sob medida. Nome: ONIRA leitura. Essa opção não existe no plano Começo.', 'Abrir a ajuda oficial', 'criar'],
     ['3. Marque só leitura', 'Em Perfis de acesso, escolha leitura de Produtos e leitura de Pedidos. Não use Acesso total. Toque em Salvar.', 'Ajuda sobre permissões', 'gerenciar'],
     ['4. Copie a chave', 'Abra o aplicativo criado, toque em Revelar e depois em Copiar token. A chave aparece inteira uma única vez.'],
     ['5. Cole na ONIRA', 'Escreva o endereço da loja, cole a chave e informe seu e-mail. A ONIRA testa na hora e diz o que estiver errado.', 'Informar loja e chave', '']
    ].forEach(function (s) { var li = el('li', 'set1', null, el('div', '', null, el('strong', '', s[0]), el('p', 'm', s[1]))); if (s[2]) li.appendChild(btn(s[2], function () { if (s[3]) on.send('biz_web', { pagina: s[3] }); else on.send('biz_key', { sistema: 'nuvemshop' }); }, s[3] ? '' : 'p')); ol.appendChild(li); });
    box.appendChild(ol); return box;
  }
  function alerts(d, on) {
    var a = d.avisos, off = a.fora || {}, hours = [], send = function (k, v) { on.send('biz_alert', { ajuste: k, valor: String(v) }); }, sw = function (on1, k) { var b = btn(on1 ? 'Ligado' : 'Desligado', function () { send(k, !on1); }); b.setAttribute('aria-pressed', on1); return b; }; for (var h = 7; h <= 20; h++) hours.push([String(h), h + ' horas']);
    var ul = el('ul'); ul.appendChild(el('li', 'set1', null, el('div', '', null, el('strong', '', 'Alertas automáticos'), el('p', 'm', d.notificar === false ? 'As notificações da ONIRA estão desligadas no Android.' : 'Uma olhada por dia. Não repete o que já avisou, e fica em silêncio à noite.')), sw(!!a.ligado, 'ligado')));
    if (a.ligado) { var r = el('div', 'row', null, choose('A partir das', hours, String(a.hora), function (v) { send('hora', v); }), choose('Avisar sobre', [['1', 'Tudo'], ['2', 'Importante e grave'], ['3', 'Só o que é grave']], String(a.gravidade), function (v) { send('gravidade', v); })); ul.appendChild(el('li', '', null, r)); ul.appendChild(el('li', 'set1', null, el('div', '', null, el('strong', '', 'Alertas de ' + d.nome)), sw(!off[d.empresa], 'empresa:' + d.empresa))); }
    return el('div', '', null, el('h3', '', 'Alertas'), ul);
  }

  function mount(root, data, on) {
    on = on || {}; var d = typeof data === 'string' ? JSON.parse(data) : data; root.textContent = '';
    if (!document.getElementById('ob-css')) { var st = el('style', '', CSS); st.id = 'ob-css'; document.head.appendChild(st); }
    var box = el('section', 'ob'); root.appendChild(box);
    if (!d.empresas || !d.empresas.length) { box.appendChild(el('h2', '', 'Nenhuma empresa cadastrada')); box.appendChild(el('p', 'm', 'Escreva o nome ou diga: “ONI, cadastre a empresa”, e o nome.')); if (on.send) box.appendChild(newer(on)); return; }
    var pick = el('select'); pick.setAttribute('aria-label', 'Empresa'); d.empresas.forEach(function (x) { var o = el('option', '', x.nome); o.value = x.id; o.selected = x.id === d.empresa; pick.appendChild(o); }); pick.onchange = function () { if (on.company) on.company(pick.value); };
    box.appendChild(el('header', '', null, el('div', '', null, el('h2', '', d.nome), el('p', 'm', 'Cadastro ' + d.cadastro + '% preenchido')), pick));

    var ready = d.cartoes.filter(function (c) { return c.valor; }), miss = d.cartoes.filter(function (c) { return !c.valor; });
    var dlg = el('dialog'); function open(c) {
      dlg.textContent = ''; [el('h3', '', c.nome), el('p', '', c.valor ? c.valor + ', ' + c.periodo : 'Ainda não dá para calcular'), line('Falta', c.falta), line('Origem', c.fonte ? c.fonte + ' (' + c.estado + ')' : ''), line('Atenção', c.aviso), line('O que é', c.explica), line('Conta', c.conta), line('Como ler', c.le), line('Cuidado', c.cuidado), line('Causas possíveis de mudança', c.causas), line('O que fazer', c.melhora)].forEach(function (x) { if (x) dlg.appendChild(x); });
      var b = el('button', '', 'Fechar'); b.onclick = function () { dlg.close(); }; dlg.appendChild(b); dlg.showModal();
    }
    if (d.filtro && on.filter) box.appendChild(filters(d, on));
    if (ready.length) { var g = el('div', 'g'); ready.forEach(function (c) { var b = el('button', 'k', null, el('span', 'm', c.nome), el('b', '', c.valor), el('small', c.bom === 'sim' ? 'sim' : c.bom === 'nao' ? 'nao' : 'm', c.mudou ? c.mudou + ' sobre o período anterior' : c.periodo), c.estado !== 'confirmado' || c.aviso ? el('small', 'av', c.aviso ? 'Fontes divergem' : c.estado === 'estimado' ? 'Estimado' : 'Desatualizado') : null); b.onclick = function () { open(c); }; g.appendChild(b); }); box.appendChild(g); }
    else box.appendChild(el('p', '', 'Ainda não há números desta empresa. ' + (d.perguntas || []).join(' ')));

    var ch = d.serie ? chart(d) : null; if (ch) box.appendChild(ch);
    if (d.mais_vendidos && d.mais_vendidos.length) { var pt = el('table'), ph = el('tr'); ['Produto', 'Vendidos', 'Receita', 'Sobra antes de taxas'].forEach(function (x) { ph.appendChild(el('th', '', x)); }); pt.appendChild(ph); d.mais_vendidos.forEach(function (p) { pt.appendChild(el('tr', '', null, el('td', '', p.nome), el('td', '', p.vendidos), el('td', '', p.receita), el('td', '', p.sobra || 'Falta o custo'))); }); box.appendChild(el('div', '', null, el('h3', '', 'Mais vendidos no período'), el('div', 'w', null, pt))); }
    if (d.caixa) box.appendChild(cash(d.caixa, on)); var rv = resale(d.revenda); if (rv) box.appendChild(rv);
    var todo = el('div', '', null, el('h3', '', 'O que fazer primeiro')), ol = el('ol'); (d.fazer || []).slice(0, 3).forEach(function (t, i) { ol.appendChild(el('li', '', null, el('strong', '', (i + 1) + '. ' + t.titulo), el('p', 'm', t.tipo.charAt(0).toUpperCase() + t.tipo.slice(1) + '. ' + t.porque + (t.impacto ? '. Cerca de ' + t.impacto + ' em jogo' : '')))); }); todo.appendChild(ol.children.length ? ol : el('p', 'm', 'Nada com prova suficiente nos dados.'));
    var warn = el('div', '', null, el('h3', '', 'Alertas')), ul = el('ul'); (d.alertas || []).slice(0, 5).forEach(function (a) { ul.appendChild(el('li', '', null, el('strong', 'g' + a.gravidade, a.o_que), el('p', 'm', 'Sugestão: ' + a.acao + (a.aprovacao === 'sua' ? '. Depende da sua aprovação' : '')))); }); warn.appendChild(ul.children.length ? ul : el('p', 'm', 'Nenhum alerta com os dados que existem.')); box.appendChild(el('div', 'two', null, todo, warn));

    if (d.campanhas && d.campanhas.length) { var tb = el('table'), h = el('tr'); ['Campanha', 'Gasto', 'ROAS', 'Precisa de', 'Situação'].forEach(function (x) { h.appendChild(el('th', '', x)); }); tb.appendChild(h); d.campanhas.forEach(function (c) { var s = KIND[c.estado] || ['m', '']; tb.appendChild(el('tr', '', null, el('td', '', c.nome), el('td', '', c.gasto), el('td', '', c.roas || '–'), el('td', '', c.equilibrio || '–'), el('td', '', null, el('span', s[0], s[1]), el('div', 'm', c.porque)))); }); box.appendChild(el('div', '', null, el('h3', '', 'Campanhas'), el('div', 'w', null, tb), el('p', 'm', 'ROAS pela receita que a plataforma atribui a si.'))); }
    if (d.agenda && d.agenda.length) { var al = el('ul'); d.agenda.forEach(function (e) { function day(x) { return x.slice(8) + '/' + x.slice(5, 7); } al.appendChild(el('li', '', null, el('strong', '', e.nome + ', ' + day(e.inicio) + ' a ' + day(e.fim)), el('p', e.problemas.length ? 'av' : 'm', e.problemas.length ? e.problemas.join('. ') : 'Tudo combina'))); }); box.appendChild(el('div', '', null, el('h3', '', 'Calendário comercial'), al)); }
    if (miss.length) { var mb = el('button', '', 'Ver o que falta para medir (' + miss.length + ')'); mb.onclick = function () { dlg.textContent = ''; dlg.appendChild(el('h3', '', 'O que falta para medir')); miss.forEach(function (c) { dlg.appendChild(line(c.nome, c.falta)); }); var b = el('button', '', 'Fechar'); b.onclick = function () { dlg.close(); }; dlg.appendChild(b); dlg.showModal(); }; box.appendChild(el('div', '', null, mb)); }
    if (on.send && d.conexoes) box.appendChild(setup(d, on)); if (on.send && (d.conexoes || []).some(function (c) { return c.id === 'nuvemshop' && !c.ligado; }) && !(d.conexoes || []).some(function (c) { return c.id === 'revenda' && c.ligado; })) box.appendChild(guide(d, on)); if (on.send && d.avisos) box.appendChild(alerts(d, on)); if (on.send) box.appendChild(el('div', '', null, el('h3', '', 'Outra empresa'), newer(on)));
    box.appendChild(dlg);
  }
  /** What the file has, before anything is saved. */
  function preview(root, v, d, on) { var old = document.getElementById('ob-file'); if (old) old.remove(); var g = el('dialog'); g.id = 'ob-file'; var close = function () { g.close(); g.remove(); }; g.appendChild(el('h3', '', v.erro ? 'Não deu para usar este arquivo' : 'Guardar em ' + d.nome + '?')); if (v.nome) g.appendChild(el('p', 'm', v.nome)); g.appendChild(el('p', '', v.erro || v.resumo)); var row = el('div', 'row'); if (v.erro) row.appendChild(btn('Escolher outro', function () { close(); on.send('biz_file'); }, 'p')); else row.appendChild(btn('Guardar em ' + d.nome, function () { close(); on.send('biz_file_save'); }, 'p')); row.appendChild(btn('Cancelar', function () { close(); on.send('biz_file_drop'); })); g.appendChild(row); g.oncancel = function () { on.send('biz_file_drop'); }; root.querySelector('.ob').appendChild(g); g.showModal(); }
  window.OniraBusiness = { mount: mount, preview: preview };

  /* ---- inside ONIRA ---- */
  var NX = window.NX, UI = window.NXui, view = document.getElementById('businessView'); if (!NX || !UI || !view) return;
  var root = el('div'), now = null, filter = { periodo: '30d' }, company = '', style = el('style', '', '#businessView .ob{padding:4px 0 24px}'); document.head.appendChild(style); view.appendChild(root);
  var ask = function () { NX.nativeSend('biz_open', { empresa: company, filtro: filter }); }, on = { company: function (id) { company = id; filter = { periodo: filter.periodo, de: filter.de, ate: filter.ate }; ask(); }, filter: function (f) { filter = f; ask(); }, send: function (a, x) { x = x || {}; x.empresa = company; if (a === 'biz_category') x.filtro = filter; NX.nativeSend(a, x); } };
  function open(id) { if (id) company = id; NX.showView('business'); if (!now) { root.textContent = ''; root.appendChild(el('p', 'sub', 'Abrindo…')); } ask(); }
  window.OniraBusiness.open = open;
  UI.hooks.push(function (t, v) {
    if (t === 'biz_panel') { var same = now && now.empresa === v.empresa, top = view.scrollTop; now = v; company = v.empresa || ''; if (v.filtro) filter = { periodo: v.filtro.periodo, de: v.filtro.de, ate: v.filtro.ate, canal: v.filtro.canal, produto: v.filtro.produto, campanha: v.filtro.campanha }; mount(root, v, on); if (same) view.scrollTop = top; return true; }
    if (t === 'biz_file') { if (now) preview(root, v, now, on); return true; }
    if (t === 'biz_go') { open(v); return true; }
    if (t === 'biz_alerts') { v.forEach(function (a) { UI.push({ kind: 'notify', source: 'Empresas', title: a.titulo, text: a.texto, status: 'info', actions: [{ label: 'Ver', primary: true, fn: function () { open(a.empresa); } }] }, true); }); return true; }
    return false; });
  var board = document.getElementById('dashboardView'); if (board) { var b = el('button', 'btn', 'Empresas'); b.type = 'button'; b.id = 'openBusiness'; b.style.minHeight = '48px'; b.onclick = function () { open(); }; var head = board.querySelector('.panel-top') || board; head.insertBefore(b, head === board ? board.firstChild : null); }
})();

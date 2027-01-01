// Finanças on Chromium at the tablet's size, answered by the real book (core/fin) on a pretend Android. Invented data only.
// FIN_SHOTS=<folder> keeps the pictures there; QA_PORT picks the Chrome port.
import { spawn, spawnSync, execFileSync } from 'node:child_process';
import { writeFileSync, mkdirSync, mkdtempSync, rmSync, readdirSync } from 'node:fs';
import { resolve, join } from 'node:path'; import { tmpdir } from 'node:os'; import { pathToFileURL } from 'node:url';
import { createInterface } from 'node:readline';

const wait = ms => new Promise(r => setTimeout(r, ms)), chrome = ['google-chrome', 'chromium', 'chromium-browser'].find(c => spawnSync('which', [c]).status === 0),
  dir = mkdtempSync(tmpdir() + '/fin-tela-'), port = +(process.env.QA_PORT || 9344), shots = resolve(process.env.FIN_SHOTS || 'qa-results');
const javas = d => readdirSync(d, { withFileTypes: true }).flatMap(e => e.isDirectory() ? javas(join(d, e.name)) : e.name.endsWith('.java') ? [join(d, e.name)] : []);
const env = { ...process.env }; delete env.JAVA_TOOL_OPTIONS; delete env._JAVA_OPTIONS;
execFileSync('javac', ['-encoding', 'UTF-8', '-nowarn', '-d', dir + '/classes', 'qa/fin-tela/Servidor.java', ...javas('app/src/main/java/com/aiuniverse/nexus/core')], { env, stdio: 'inherit' });
const java = spawn('java', ['-Xmx600m', '-cp', dir + '/classes:app/src/main/resources', 'Servidor'], { env, stdio: ['pipe', 'pipe', 'inherit'] });
const answers = []; createInterface({ input: java.stdout }).on('line', l => answers.shift()(l));
const book = o => new Promise(r => { answers.push(l => r(JSON.parse(l))); java.stdin.write(JSON.stringify(o) + '\n'); });

const proc = spawn(chrome, ['--headless=new', '--no-sandbox', '--disable-dev-shm-usage', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--remote-debugging-port=' + port, '--user-data-dir=' + dir + '/perfil', 'about:blank'], { stdio: 'ignore' });
let code = 0;
try {
  let tab; for (let i = 0; i < 600 && !tab; i++) { try { tab = (await (await fetch('http://127.0.0.1:' + port + '/json/list')).json()).find(x => x.type === 'page'); } catch { } if (!tab) await wait(100); }
  const socket = new WebSocket(tab.webSocketDebuggerUrl); await new Promise((r, j) => { socket.onopen = r; socket.onerror = j; });
  let id = 0; const pending = new Map(), errors = [], sent = [];
  const send = (method, params = {}) => new Promise((r, j) => { pending.set(++id, [r, j]); socket.send(JSON.stringify({ id, method, params })); });
  const run = async x => { const o = await send('Runtime.evaluate', { expression: x, returnByValue: true, awaitPromise: true }); if (o.exceptionDetails) throw Error(o.exceptionDetails.exception?.description + ' em ' + x); return o.result.value; };
  const native = (type, payload) => run(`native(${JSON.stringify(type)},${JSON.stringify(payload)})`);

  // ---- the pretend tablet ----
  const pix = { op: 'pix', ligado: false, acesso: false, apps: [{ id: 'br.exemplo.banco', nome: 'Banco Exemplo', marcado: false }, { id: 'br.exemplo.conta', nome: 'Conta Exemplo', marcado: false }] };
  const sources = { banco: false, google: false };
  let file = null, bytes = 0, slow = 0;
  async function android(m) {
    sent.push(m); if (m.action !== 'fin') return;
    const { action, ...ask } = m;
    if (ask.op === 'view') await native('fin', { op: 'estado', agenda: true, notificar: true });
    if (ask.op === 'pix_set') pix.ligado = ask.on;
    if (ask.op === 'pix_app') pix.apps.find(a => a.id === ask.app).marcado = ask.on;
    if (ask.op.startsWith('pix')) return native('fin', pix);
    if (ask.op === 'fonte_conectar') sources[ask.qual] = true;
    if (ask.op === 'fonte_desligar') sources[ask.qual] = false;
    if (ask.op === 'fonte_site') return;
    if (ask.op.startsWith('fonte')) return native('fin', { op: 'fontes', dias: sources.banco ? 172 : 0, ...sources });
    if (ask.op === 'pick') { await native('fin', { op: 'lendo' }); const data = await book({ op: 'preview', nome: file.nome, texto: file.texto }); return native('fin', { op: 'previa', nome: file.nome, ...(data.erro ? { erro: data.erro } : { data }) }); }
    if (ask.op === 'export') return native('fin', { op: 'exportado', erro: '' });
    if (slow) await wait(slow);
    const reply = await book(ask); bytes = Math.max(bytes, JSON.stringify(reply).length); return native('fin', reply);
  }
  let queue = Promise.resolve();
  socket.onmessage = e => {
    const m = JSON.parse(e.data);
    if (m.id) { const c = pending.get(m.id); pending.delete(m.id); m.error ? c[1](Error(m.error.message)) : c[0](m.result); }
    else if (m.method === 'Runtime.exceptionThrown') errors.push(m.params.exceptionDetails.exception?.description);
    else if (m.method === 'Runtime.bindingCalled') queue = queue.then(() => android(JSON.parse(m.params.payload))).catch(x => errors.push('android: ' + x.message));
  };
  const ok = (c, m) => { if (!c) throw Error('FAIL ' + m); console.log('PASS', m); };
  const until = async (x, m, n = 80) => { for (let i = 0; i < n; i++) { if (await run(x)) return console.log('PASS', m); await wait(100); } throw Error('FAIL ' + m + ' ' + errors.join(' | ')); };
  const settle = async () => { await wait(250); await queue; await wait(150); };
  mkdirSync(shots, { recursive: true });
  const shot = async n => { await wait(350); writeFileSync(join(shots, 'financas-' + n + '.png'), Buffer.from((await send('Page.captureScreenshot', { format: 'png' })).data, 'base64')); };
  const V = '#financasView';
  const click = (text, scope = V) => run(`(()=>{const b=[...document.querySelectorAll('${scope} button')].find(x=>x.textContent.trim().startsWith(${JSON.stringify(text)})&&!x.disabled&&x.offsetParent);if(!b)return false;b.click();return true})()`);
  const tabTo = async name => { ok(await click(name, V + ' .fn-tabs'), 'aba ' + name); await settle(); };
  const text = () => run(`document.querySelector('${V}').innerText`);
  const key = async (k, more = {}) => { const codes = { Enter: 13, Tab: 9 }; await send('Input.dispatchKeyEvent', { type: 'rawKeyDown', key: k, windowsVirtualKeyCode: codes[k], ...more }); if (k === 'Enter') await send('Input.dispatchKeyEvent', { type: 'char', text: '\r' }); await send('Input.dispatchKeyEvent', { type: 'keyUp', key: k, windowsVirtualKeyCode: codes[k] }); };
  const type = async t => send('Input.insertText', { text: t });

  await send('Runtime.enable'); await send('Page.enable'); await send('Runtime.addBinding', { name: '__out' });
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 800, deviceScaleFactor: 1, mobile: false }); await send('Emulation.setTouchEmulationEnabled', { enabled: true, maxTouchPoints: 5 });
  await send('Page.navigate', { url: pathToFileURL(resolve('app/src/main/assets/index.html')).href }); await wait(600);
  await until("!!window.OniraFinancas&&!!window.NXajustes&&document.querySelector('#planet').classList.contains('globe-ready')&&document.readyState==='complete'", 'tela pronta');
  await run("(()=>{localStorage.setItem('nexus-wake','off');const ch=new MessageChannel();window.native=(type,payload)=>ch.port1.postMessage(JSON.stringify({type,payload}));ch.port1.onmessage=e=>__out(typeof e.data==='string'?e.data:JSON.stringify(e.data));window.postMessage('NEXUS_CONNECT','*',[ch.port2])})()"); await wait(400);

  // ---- empty, with an invitation; while the book is being worked out the screen says so ----
  slow = 1500; await run("OniraFinancas.open()"); await wait(400);
  ok(/Calculando…[\s\S]*Carregando…/.test(await text()), 'mostra que está carregando'); slow = 0; await wait(1500); await settle();
  ok(!(await text()).includes('Calculando…'), 'o aviso de carregando some');
  ok(await run("NX.view==='financas'&&financasView.classList.contains('active')"), 'a página abre');
  ok((await text()).includes('Comece pelas suas contas'), 'vazio com convite'); await shot('vazio');

  // ---- the sheet ----
  await tabTo('Lançamentos');
  const fresh = V + ' .fn-new';
  const fillNew = async (who, what, value, kind = 'entrada') => { await run(`(()=>{const r=document.querySelector('${fresh}');r.querySelector('[aria-label=Tipo]').value='${kind}';r.querySelector('[aria-label=Descrição]').focus()})()`); await type(what); await key('Enter'); await type(who); await key('Enter'); await key('Enter'); await type(value); await key('Enter'); await settle(); };
  await fillNew('Fulano Teste', 'Venda de camisetas', '1.250,90');
  await fillNew('Beltrana Exemplo', 'Venda de canecas', '80');
  await fillNew('Fornecedor Fictício', 'Compra de tecido', '300,5', 'saida');
  const rows = () => run(`[...document.querySelectorAll('${V} .fn-r')].sort((a,b)=>a.dataset.i-b.dataset.i).map(r=>[...r.querySelectorAll('input,select')].filter(i=>i.style.display!=='none').map(i=>i.value))`);
  let r = await rows(); ok(r.length === 3 && r.some(x => x[5] === '1.250,90') && r.some(x => x[5] === '300,50'), 'três lançamentos pela linha nova, só com o teclado');
  ok(await run(`document.querySelector('${fresh} [aria-label=Descrição]').value===''&&document.activeElement.getAttribute('aria-label')==='Descrição'`), 'linha nova limpa e pronta');
  ok(await run(`[...document.querySelectorAll('${V} input.money')].every(i=>i.inputMode==='decimal')`), 'teclado numérico no valor');
  // edit in the cell, Enter goes down, Tab goes right
  await run(`document.querySelector('${V} .fn-r[data-i="0"] input.money').focus()`); await type('99,90'); await key('Enter'); await settle();
  r = await rows(); ok(r[0][5] === '99,90' && await run("document.activeElement.classList.contains('money')&&document.activeElement.closest('.fn-r').dataset.i==='1'"), 'Enter grava a célula e desce');
  await run(`document.querySelector('${V} .fn-r[data-i="0"] [aria-label=Descrição]').focus()`); await key('Tab'); ok(await run("document.activeElement.getAttribute('aria-label')==='Cliente ou fornecedor'"), 'Tab anda para a direita');
  await run(`document.querySelector('${V} .fn-r[data-i="0"] input.money').focus()`); await type('abc'); await key('Enter'); await settle(); ok((await rows())[0][5] === '99,90', 'valor que não é dinheiro não entra');
  await run('document.activeElement.blur()');
  // HTML stays text
  await run(`(()=>{const i=document.querySelector('${V} .fn-r[data-i="2"] [aria-label=Descrição]');i.value='<img src=x onerror=window.hacked=1>';i.onchange()})()`); await settle();
  ok(await run(`!window.hacked&&!document.querySelector('${V} img')`), 'texto entra como texto, nunca como HTML');
  await click('Desfazer'); await settle(); ok(!(await rows()).some(x => x[2].includes('<img')), 'desfazer volta a última gravação');
  await click('Valor', V + ' .fn-head'); await settle(); r = await rows(); const cents = s => Number(s.replace(/\D/g, ''));
  ok(cents(r[0][5]) >= cents(r[1][5]) && cents(r[1][5]) >= cents(r[2][5]), 'ordena por coluna');
  await run(`(()=>{const s=document.querySelector('${V} [aria-label=Tipo]');s.value='saida';s.onchange()})()`); await settle(); ok((await rows()).length === 1, 'filtro por tipo');
  await run(`(()=>{const s=document.querySelector('${V} [aria-label=Tipo]');s.value='';s.onchange();const q=document.querySelector('${V} [aria-label=Buscar]');q.value='Beltrana';q.oninput()})()`); await wait(400); await settle(); ok((await rows()).length === 1, 'busca');
  await run(`(()=>{const q=document.querySelector('${V} [aria-label=Buscar]');q.value='';q.oninput()})()`); await wait(400); await settle();
  await shot('lancamentos');
  // the window of one line: installments
  const day = d => { const x = new Date(Date.now() + d * 864e5); return x.getFullYear() + '-' + String(x.getMonth() + 1).padStart(2, '0') + '-' + String(x.getDate()).padStart(2, '0'); };
  await run(`document.querySelector('${V} .fn-r[data-i="0"]').lastChild.click()`); await wait(200);
  await click('Adicionar parcela', V + ' dialog'); await click('Adicionar parcela', V + ' dialog');
  const total = await run(`OniraFinancas.parse(document.querySelector('${V} dialog [aria-label="Valor em reais"]').value)`), first = Math.round(total * .4);
  await run(`(()=>{const p=[...document.querySelectorAll('${V} dialog .fn-part input')];const c=OniraFinancas.cents;p[0].value=c(${first});p[1].value='${day(0)}';p[2].value='${day(0)}';p[3].value=c(${total - first});p[4].value='${day(-3)}';p[5].value=''})()`);
  await shot('detalhe'); await click('Salvar', V + ' dialog'); await settle(); ok(await run(`!document.querySelector('${V} dialog')`), 'parcelas salvas pela janela');

  // ---- to receive and to pay ----
  await tabTo('A receber e a pagar'); let t = await text();
  ok(/Atrasado há 3 dias/.test(t), 'atrasado aparece'); await shot('contas');
  ok(await click('Recebi'), 'botão de baixa'); await wait(150); await click('Dar baixa', V + ' dialog'); await settle(); ok((await text()).includes('Nada em aberto'), 'baixa dada');

  // ---- clients ----
  await tabTo('Clientes e fornecedores'); await click('Fulano Teste'); await settle();
  await run(`(()=>{const f=document.querySelector('${V} .fn-form');f.querySelector('[type=tel]').value='11 90000-0000';f.querySelector('[type=email]').value='fulano@exemplo.invalid'})()`);
  await click('Salvar cadastro'); await settle(); await click('Fulano Teste'); await settle();
  t = await text(); ok(t.includes('C-') && t.includes('Histórico') && await run(`document.querySelector('${V} [type=tel]').value==='11 90000-0000'`), 'cadastro com ID, telefone e histórico'); await shot('clientes');

  // ---- statement ----
  await tabTo('Importar extrato'); ok((await text()).includes('Traga o extrato'), 'importar vazio explica o que fazer');
  await settle(); ok(/Banco, pelo Open Finance/.test(await text()) && /Gmail e Drive/.test(await text()), 'fontes sem baixar arquivo aparecem'); await shot('fontes');
  await click('Conectar banco'); await settle(); ok(/Banco, pelo Open Finance: conectado/.test(await text()) && /172 dias/.test(await text()) && sent.some(m => m.op === 'fonte_conectar' && m.qual === 'banco') && !sent.some(m => m.segredo || m.codigo), 'conectar passa só o nome da fonte, nunca um código');
  await click('Desligar'); await settle(); ok(!/conectado/.test(await text()), 'desligar a fonte');
  file = { nome: 'extrato.csv', texto: '' }; await click('Escolher arquivo'); await settle(); ok(/Não deu|Não achei/.test(await text()), 'arquivo ruim diz o que fazer');
  const br = s => s.slice(8) + '/' + s.slice(5, 7) + '/' + s.slice(0, 4);
  file.texto = 'Data;Descrição;Valor\n' + [['Pix recebido Fulano Teste', '1.250,90', 0], ['Pix recebido Sicrano Modelo', '45,00', -1], ['Compra de tecido Fornecedor Fictício', '-300,50', 0], ['Conta de luz Companhia Exemplo', '-180,00', -2], ['Tarifa', '-12,90', -2]].map(x => br(day(x[2])) + ';' + x[0] + ';' + x[1]).join('\n') + '\n';
  await click('Escolher'); await settle(); const picked = await run(`[...document.querySelectorAll('${V} .fn-imp input')].map(i=>i.checked)`);
  ok(picked.length === 5 && picked.filter(Boolean).length < 5, 'prévia com caixas; repetidas vêm desmarcadas (' + picked.filter(Boolean).length + ' de 5)'); await shot('importar');
  await run(`[...document.querySelectorAll('${V} .fn-imp input')].forEach(i=>{if(!i.checked)i.click()})`);
  await click('Lançar selecionadas'); await settle(); ok(/linhas? lançadas?/.test(await text()), 'lançar selecionadas');

  // ---- what looks repeated is out of the sums: said next to the total ----
  await tabTo('Resumo'); const heldText = () => run(`document.querySelector('${V} .fn-held')?.innerText||''`);
  ok(/Fora destes totais: \d+ lançamentos? que parecem? repetidos?, R\$ [\d.,]+/.test(await heldText()), 'repetidas fora da soma ditas junto do total: ' + (await heldText()).split('\n')[0]); await shot('resumo-repetidas');
  await tabTo('Conferir'); t = await text(); ok(t.includes('É a mesma') || t.includes('É o pagamento dela'), 'possíveis repetidas lado a lado'); await shot('conferir');
  const before = await run(`document.querySelectorAll('${V} .fn-pair').length`); await click('São diferentes'); await settle();
  ok(await run(`document.querySelectorAll('${V} .fn-pair').length`) < before, 'São diferentes resolve');
  await run(`document.querySelector('${V} [role=switch]').click()`); await settle();
  await run(`document.querySelector('${V} #fnPix input').click()`); await settle();
  ok(pix.ligado && pix.apps[0].marcado && !pix.apps[1].marcado, 'Pix ligado e um banco marcado, um a um');
  await run(`document.querySelector('${V} #fnPix').scrollIntoView()`); await shot('pix');

  // ---- report and summary ----
  await tabTo('Relatório do mês'); t = await text(); ok(t.includes('DAS') && t.includes('Comparação') && t.includes('Saídas por categoria'), 'relatório completo'); await shot('relatorio');
  await click('Ler em voz alta'); await settle(); ok(sent.some(m => m.action === 'speak' && m.text.startsWith('Fechamento')), 'ler em voz alta');
  await click('Exportar planilha'); await settle(); ok(sent.some(m => m.op === 'export' && /^financas-\d{4}-\d{2}$/.test(m.nome)), 'exportar planilha');
  await click('Dados do DAS'); await wait(200); await run(`(()=>{const s=document.querySelector('${V} dialog select');s.value='mei'})()`); await click('Salvar', V + ' dialog'); await settle(); ok(/Estimativa/.test(await text()), 'DAS estimado depois dos dados');
  await run(`document.querySelector('${V} .fn-scroll').scrollTop=420`); await shot('relatorio-das');
  await tabTo('Resumo'); ok((await text()).includes('Para onde foi o dinheiro'), 'resumo'); await shot('resumo');
  const fits = () => run(`(()=>{const v=financasView,s=v.querySelector('.fn-scroll'),b=s.getBoundingClientRect(),o=v.getBoundingClientRect();return v.scrollHeight<=v.clientHeight+1&&v.scrollWidth<=v.clientWidth+1&&b.bottom<=o.bottom+1&&b.height>150})()`);
  ok(await fits(), 'só a área de dentro rola, sem barra para o lado');
  ok(await run(`[...document.querySelectorAll('${V} button,${V} select')].filter(b=>b.offsetParent).every(b=>b.getBoundingClientRect().height>=40)`), 'alvos grandes para o dedo');

  // ---- 20 thousand lines ----
  const n = 20000; let t0 = Date.now();
  for (let part = 0; part < 4; part++) {
    const big = ['Data;Descrição;Valor'];
    for (let i = part * 5000; i < (part + 1) * 5000 - (part === 3 ? 8 : 0); i++) big.push(br(day(-(i % 300) - 40)) + ';Lançamento de teste ' + i + ';' + (i % 3 ? '-' : '') + (10 + i % 900) + ',' + String(i % 100).padStart(2, '0'));
    const pre = await book({ op: 'preview', nome: 'grande.csv', texto: big.join('\n') }); await book({ op: 'commit', id: pre.id });
  }
  const made = (await book({ op: 'view', filtro: { limite: 0 } })).total_linhas;
  console.log('INFO livro com ' + made + ' linhas, montado em ' + (Date.now() - t0) + ' ms');
  { const a = Date.now(); await book({ op: 'view', filtro: { limite: 2000 } }); console.log('INFO o livro responde um pedaço de 2000 em ' + (Date.now() - a) + ' ms (neste computador, não no tablet)'); }
  if (made > 2500) {
    await tabTo('Lançamentos'); t0 = Date.now(); await click('Tudo'); await until(`document.querySelector('${V}').innerText.includes(${JSON.stringify(made.toLocaleString('pt-BR') + ' lançamentos')})&&document.querySelectorAll('${V} .fn-r').length>5`, 'lista grande abre', 200); console.log('INFO primeira tela em ' + (Date.now() - t0) + ' ms (' + Math.round(bytes / 1e3) + ' kB no maior pacote)');
    ok(await run(`document.querySelectorAll('${V} .fn-r').length`) < 40, 'só as linhas à vista existem na tela');
    await send('Emulation.setCPUThrottlingRate', { rate: 4 });
    await send('Performance.enable');
    const met = async () => { const m = Object.fromEntries((await send('Performance.getMetrics')).metrics.map(x => [x.name, x.value])); return { js: m.ScriptDuration, layout: m.LayoutDuration + m.RecalcStyleDuration }; };
    const m0 = await met();
    await run(`(async()=>{const s=document.querySelector('${V} .fn-scroll');for(let i=0;i<30;i++){s.scrollTop+=330;await new Promise(r=>setTimeout(r,80))}})()`);
    const m1 = await met();
    console.log('INFO rolagem com processador 4x mais lento: ' + ((m1.js - m0.js) * 1000 / 30).toFixed(1) + ' ms de código e ' + ((m1.layout - m0.layout) * 1000 / 30).toFixed(1) + ' ms de leiaute por passo de 6 linhas (no simulador)');
    await send('Emulation.setCPUThrottlingRate', { rate: 1 });
    await run(`(async()=>{const s=document.querySelector('${V} .fn-scroll');for(let i=0;i<14;i++){s.scrollTop=s.scrollHeight;await new Promise(r=>setTimeout(r,500))}})()`); await settle(); await settle();
    ok(await run(`document.querySelector('${V} .fn-v').offsetHeight`) > 2000 * 50, 'chegando ao fim, lê o pedaço seguinte');
    t0 = Date.now(); await click('Valor', V + ' .fn-head'); for (let i = 0; i < 300 && (await run(`document.querySelector('${V} .fn-v').offsetHeight`)) < made * 50; i++) await wait(100);
    ok(await run(`document.querySelector('${V} .fn-v').offsetHeight`) === made * 50, 'ordenar as 20 mil já lidas (' + (Date.now() - t0) + ' ms)');
    await shot('20mil');
    await run(`document.querySelector('${V} .fn-scroll').scrollTop=0`); await wait(200);
    const top3 = () => run(`[...document.querySelectorAll('${V} .fn-r')].sort((a,b)=>a.dataset.i-b.dataset.i).slice(0,3).map(r=>r.querySelector('input.money').value)`), was = await top3();
    await run(`document.querySelector('${V} .fn-r[data-i="1"] input.money').focus()`); await type('7,77'); await key('Enter'); await run('document.activeElement.blur()'); for (let i = 0; i < 20; i++) await settle();
    const now = await top3(); ok(now[0] === was[0] && now[1] === '7,77' && now[2] === was[2] && await run(`document.querySelector('${V} .fn-v').offsetHeight`) === made * 50, 'editar na lista grande não embaralha as linhas');
  }
  // ---- company and sales channel: two invented companies, registered in the DNA page ----
  {
    await book({ op: 'empresas', lista: [{ id: 'velassolar', nome: 'Velas Solar Distribuidora', apelidos: ['Velas Solar'], canais: ['Nuvemshop', 'Loja física'] }, { id: 'solardrop', nome: 'SolarDrop', apelidos: [], canais: ['Kiwify'] }] });
    await tabTo('Resumo'); await settle(); await tabTo('Lançamentos'); await settle(); if (await run(`[...document.querySelectorAll('${V} .fn-top button')].some(b=>b.textContent==='Tudo'&&b.className==='p')`)) { await click('Tudo'); await settle(); }
    const pick = (label, value, scope = '.fn-new') => run(`(()=>{const s=document.querySelector('${V} ${scope} [aria-label="${label}"]');s.value=${JSON.stringify(value)};s.dispatchEvent(new Event('change',{bubbles:true}));return s.value})()`);
    const sale = async (what, value, channel) => { await run(`document.querySelector('${V} .fn-new [aria-label=Descrição]').focus()`); await type(what); await pick('Tipo', 'entrada'); await pick('Canal de venda', channel); await run(`document.querySelector('${V} .fn-new input.money').focus()`); await type(value); await key('Enter'); await settle(); await settle(); };
    ok(await run(`[...document.querySelectorAll('${V} .fn-head button')].filter(b=>b.offsetParent).map(b=>b.textContent.replace(/ [▲▼]/,'')).join('|')`) === 'Data|Tipo|Descrição|Cliente ou fornecedor|Empresa|Canal de venda|Categoria|Valor (R$)', 'colunas Empresa e Canal de venda');
    await sale('Venda de altar', '500', 'Loja física'); await sale('Assinatura', '129,90', 'Kiwify'); await sale('Kit de velas', '200', 'Nuvemshop');
    const mine = await run(`[...document.querySelectorAll('${V} .fn-r')].filter(r=>/altar|Assinatura|Kit de velas/.test(r.querySelector('[aria-label=Descrição]').value)).map(r=>r.querySelector('[aria-label=Descrição]').value+'|'+r.querySelector('[aria-label=Empresa]').value+'|'+r.querySelector('[aria-label="Canal de venda"]').value).sort().join(';')`);
    ok(mine === 'Assinatura|solardrop|Kiwify;Kit de velas|velassolar|Nuvemshop;Venda de altar|velassolar|Loja física', 'o canal escolhe a empresa sozinho: ' + mine); await shot('canais');
    ok(await run(`[...document.querySelectorAll('${V} .fn-grid')].every(g=>g.scrollWidth<=g.clientWidth+1)&&document.querySelector('${V} .fn-new').getBoundingClientRect().right<=innerWidth`), 'as oito colunas cabem na tela do tablet');
    await pick('Empresa', 'velassolar', '.fn-onde'); await settle(); await settle(); ok(await run(`document.querySelectorAll('${V} .fn-r').length`) === 2, 'filtro por empresa'); ok(await run(`[...document.querySelectorAll('${V} .fn-onde [aria-label="Canal de venda"] option')].map(o=>o.textContent).join('|')`) === 'Todos os canais|Nuvemshop|Loja física|Sem canal', 'só os canais daquela empresa');
    await tabTo('Relatório do mês'); await settle(); ok(/Faturamento\s*R\$ 700,00/.test(await text()), 'relatório só da empresa'); await pick('Empresa', '', '.fn-onde'); await settle(); await settle();
    ok(/Vendas por empresa[\s\S]*Velas Solar Distribuidora[\s\S]*SolarDrop[\s\S]*Vendas por canal/.test(await text()), 'relatório geral, por empresa e por canal'); await run(`document.querySelector('${V} .fn-scroll').scrollTop=330`); await shot('relatorio-canais');
    await click('Kiwify'); await settle(); await settle(); ok(/Faturamento\s*R\$ 129,90/.test(await text()), 'tocar num canal mostra só ele'); await pick('Canal de venda', '', '.fn-onde'); await settle();
  }
  ok(errors.length === 0, 'sem erros de página ' + errors.join(' | '));
  console.log('FIN_TELA_OK');
} catch (e) { console.error(e.message); code = 1; } finally { proc.kill(); java.kill(); await wait(400); try { rmSync(dir, { recursive: true, force: true }); } catch { } }
process.exit(code);

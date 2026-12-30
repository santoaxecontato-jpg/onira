// Onira.gs with a pretend Google and a pretend Nuvemshop: no network. node qa/business/conector.mjs [Code.gs]
import fs from 'node:fs'; import vm from 'node:vm'; import crypto from 'node:crypto'; import assert from 'node:assert/strict'; import path from 'node:path';
const root = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../..');
const onira = fs.readFileSync(path.join(root, 'companion/conector-onira/Onira.gs'), 'utf8');
const TOKEN = 'a1b2c3d4'.repeat(5), TOKEN2 = '9f8e7d6c'.repeat(5);
const store = { ORIGEM_ID: '111', tok_111: TOKEN, tok_222: TOKEN2, CHAVE_ROBO: 'robo-secreto', CLIENT_SECRET: 'cliente-secreto', PLANILHA_ID: 'p' };
const rows = [['111', 'Loja Origem', 'x', 'dono@exemplo.com', '', 'SIM', '', 'ORIGEM', '', ''], ['222', 'Luz Inventada', 'luz.exemplo', 'maria@exemplo.com', '', 'SIM', '', 'SIM', 'Erro: token ' + TOKEN2 + ' de maria@exemplo.com (13) 99999-1234', new Date('2027-01-04T12:00:00Z')], ['333', 'Casa Inventada', 'c', 'j@exemplo.com', '', 'NÃO', '', 'NÃO', 'App desinstalado', '03/01/2027 10:00']];
const product = i => ({ id: i, name: { pt: 'Vela ' + i }, images: i % 2 ? [] : [{ src: 'x' }], cost: '7.77', supplier: 'Fornecedor Secreto', variants: [{ sku: 'V' + i, stock: i <= 230 ? 0 : 5, stock_management: true, cost: '7.77', values: [] }] });
let calls = [], cache = {}, ordersCode = 200, limited = 1;
function answer(req) {
  calls.push(req); assert.equal(req.method, 'get', 'só leitura'); assert.ok(req.url.startsWith('https://api.nuvemshop.com.br/2025-03/111/'), req.url); assert.equal(req.headers.Authentication, 'bearer ' + TOKEN);
  const u = new URL(req.url), page = +u.searchParams.get('page'), res = (c, b, h = {}) => ({ getResponseCode: () => c, getContentText: () => JSON.stringify(b), getHeaders: () => h });
  if (u.pathname.endsWith('/products')) { if (page === 2 && limited-- > 0) return res(429, {}); return res(200, Array.from({ length: page < 3 ? 200 : 50 }, (_, k) => product((page - 1) * 200 + k + 1)), { 'X-Total-Count': '450' }); }
  if (ordersCode !== 200) return res(ordersCode, { description: 'no' });
  const now = new Date().toISOString();
  return res(200, [{ number: 1, status: 'open', payment_status: 'paid', total: '50.00', currency: 'BRL', created_at: now, customer: { name: 'Cliente Secreto', phone: '13999991234' }, contact_email: 'cliente@exemplo.com' }, { number: 2, status: 'cancelled', payment_status: 'voided', total: '90.00', currency: 'BRL', created_at: now }]);
}
const g = {
  props: () => ({ getProperty: k => store[k] ?? null, setProperty: (k, v) => { assert.equal(k, 'CHAVE_ONIRA', 'só grava a própria chave'); store[k] = v; } }),
  json: o => ({ body: JSON.stringify(o) }), UA: 'teste', COLS: new Array(10), Logger: { log: t => g.logged.push(t) }, logged: [],
  Utilities: { getUuid: () => crypto.randomUUID(), sleep: () => {}, formatDate: (d, tz, f) => { const s = new Date(d.getTime() - 3 * 3600e3).toISOString(); return f === 'yyyy-MM-dd' ? s.slice(0, 10) : f.startsWith('dd/') ? `${s.slice(8, 10)}/${s.slice(5, 7)}/${s.slice(0, 4)} ${s.slice(11, 16)}` : s.slice(0, 16); } },
  ScriptApp: { getService: () => ({ getUrl: () => 'https://script.google.com/macros/s/AKfy_inventado/exec' }) },
  CacheService: { getScriptCache: () => ({ get: k => cache[k] ?? null, put: (k, v) => { cache[k] = v; } }) },
  SpreadsheetApp: { openById: () => ({ getSheetByName: () => ({ getLastRow: () => rows.length + 1, getRange: () => ({ getValues: () => rows }) }) }) },
  UrlFetchApp: { fetchAll: l => l.map(answer), fetch: () => { throw new Error('não usado'); } },
};
g.Date = Date;
vm.createContext(g); vm.runInContext(onira, g);
const ask = body => JSON.parse(g.onira(body).body);
assert.deepEqual(ask({ acao: 'onira' }), { erro: 'recusado' }, 'sem chave criada recusa');
g.gerarCodigoOnira(); const key = store.CHAVE_ONIRA; assert.match(key, /^[a-f0-9]{64}$/); assert.ok(g.logged[0].includes('ONIRA1|https://script.google.com/macros/s/AKfy_inventado/exec|' + key));
for (const bad of [undefined, '', 'x', store.CHAVE_ROBO, key.slice(0, -1) + (key.endsWith('0') ? '1' : '0'), key + '0', [key]]) assert.deepEqual(ask({ chave: bad }), { erro: 'recusado' });
assert.equal(calls.length, 0, 'chave errada não lê nada'); console.log('PASS chave errada é recusada sem dizer o motivo e sem ler a loja');
const r = ask({ chave: key }), out = JSON.stringify(r);
for (const secret of [TOKEN, TOKEN2, key, 'robo-secreto', 'cliente-secreto', '@exemplo.com', 'Cliente Secreto', '99999', '7.77', 'Fornecedor']) assert.ok(!out.includes(secret), 'vazou ' + secret);
assert.equal(r.loja.publicados, 450); assert.equal(r.loja.esgotados, 230); assert.equal(r.loja.itensEsgotados.length, 200); assert.equal(r.loja.semFoto, 225);
assert.deepEqual(r.vendas.hoje, { quantidade: 1, total: 50 }); assert.equal(r.pedidos.length, 2); assert.equal(r.revendedores.length, 2); assert.equal(r.revendedores[0].em, '04/01/2027 09:00'); assert.equal(r.revendedores[1].conectada, false); assert.ok(out.length < 90000);
console.log('PASS nenhum token, e-mail, cliente, telefone, custo ou fornecedor sai; 450 produtos em páginas, com espera no 429');
const n = calls.length; ask({ chave: key }); assert.equal(calls.length, n, 'usa o guardado'); console.log('PASS segunda pergunta usa a resposta guardada por 10 minutos');
for (const code of [401, 403]) { cache = {}; ordersCode = code; const x = ask({ chave: key }); assert.equal(x.vendas, null); assert.equal(x.pedidos, null); assert.equal(x.vendasMotivo, 'sem permissão'); }
console.log('PASS sem permissão de pedidos devolve vazio com motivo, nunca zero');
g.gerarCodigoOnira(); assert.deepEqual(ask({ chave: key }), { erro: 'recusado' }); console.log('PASS gerar de novo troca a chave');
if (process.argv[2]) { const code = fs.readFileSync(process.argv[2], 'utf8'), line = "try { body = JSON.parse(e.postData.contents || '{}'); } catch (err) {}"; assert.ok(code.includes(line));
  const h = { PropertiesService: { getScriptProperties: () => ({ getProperty: () => null }) }, ContentService: { MimeType: { JSON: 1 }, createTextOutput: t => ({ setMimeType: () => ({ body: t }) }) } }; vm.createContext(h);
  vm.runInContext(code.replace(line, line + "\n  if (body.acao === 'onira') return onira(body);") + '\n' + onira, h); assert.equal(h.doPost({ postData: { contents: '{"acao":"onira","chave":"x"}' } }).body, '{"erro":"recusado"}'); console.log('PASS junto com o Code.gs de verdade, a linha no doPost funciona'); }

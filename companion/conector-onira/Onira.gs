/**
 * ONIRA: leitura do conector Santo Axé Revenda. SÓ LEITURA.
 * Arquivo à parte no MESMO projeto do Code.gs (usa props(), json(), UA e COLS de lá).
 * No doPost do Code.gs, logo abaixo da linha que lê o "body", entra:
 *   if (body.acao === 'onira') return onira(body);
 * Nunca sai daqui: chave de loja, e-mail, dado de cliente, custo ou fornecedor.
 */
var ONIRA_CACHE = 'onira_v1';
var ONIRA_MAX_ESGOTADOS = 200;
var ONIRA_MAX_PEDIDOS = 800;

/** Rode uma vez pelo editor. Rodar de novo troca a chave e desliga o tablet antigo. */
function gerarCodigoOnira() {
  var chave = (Utilities.getUuid() + Utilities.getUuid()).replace(/-/g, '');
  props().setProperty('CHAVE_ONIRA', chave);
  var url = '';
  try { url = ScriptApp.getService().getUrl() || ''; } catch (err) {}
  if (/^https:\/\/script\.google\.com\/macros\/s\/[A-Za-z0-9_-]+\/exec$/.test(url)) {
    Logger.log('Cole no tablet este código inteiro (não mande para ninguém):\nONIRA1|' + url + '|' + chave);
  } else {
    Logger.log('Cole no tablet este código (não mande para ninguém):\nONIRA1||' + chave +
      '\nE no campo do endereço cole a "URL do app da Web" que termina em /exec (Implantar > Gerenciar implantações).');
  }
}

function oniraChaveCerta(dada) {
  var certa = props().getProperty('CHAVE_ONIRA') || '';
  if (certa.length < 32 || typeof dada !== 'string' || dada.length !== certa.length) return false;
  var dif = 0;
  for (var i = 0; i < certa.length; i++) dif |= certa.charCodeAt(i) ^ dada.charCodeAt(i);
  return dif === 0;
}

function onira(body) {
  if (!oniraChaveCerta(body && body.chave)) return json({ erro: 'recusado' });
  var cache = CacheService.getScriptCache(), pronto = cache.get(ONIRA_CACHE);
  if (pronto) return json(JSON.parse(pronto));
  var r;
  try { r = oniraLer(); } catch (err) { return json({ formato: 'onira-revenda-1', erro: 'falha na leitura' }); }
  var texto = JSON.stringify(r);
  if (texto.length < 90000) cache.put(ONIRA_CACHE, texto, 600);
  return json(r);
}

function oniraLer() {
  var p = props(), origem = String(p.getProperty('ORIGEM_ID') || ''), token = p.getProperty('tok_' + origem);
  var r = { formato: 'onira-revenda-1', em: Utilities.formatDate(new Date(), 'America/Sao_Paulo', "yyyy-MM-dd'T'HH:mm"),
            loja: null, lojaMotivo: '', revendedores: oniraRevendedores(origem), vendas: null, pedidos: null, vendasMotivo: '' };
  if (!origem || !token) { r.lojaMotivo = 'loja não conectada'; r.vendasMotivo = 'loja não conectada'; return r; }
  var limite = Date.now() + 4 * 60 * 1000;
  var produtos = oniraPaginas(origem, token, '/products?published=true&fields=id,name,variants,images', limite);
  if (produtos.motivo) r.lojaMotivo = produtos.motivo;
  else r.loja = oniraLoja(produtos.itens, produtos.parcial);
  var desde = Utilities.formatDate(new Date(Date.now() - 29 * 86400000), 'America/Sao_Paulo', 'yyyy-MM-dd');
  var pedidos = oniraPaginas(origem, token, '/orders?fields=number,status,payment_status,total,currency,created_at&created_at_min=' +
    desde + 'T00:00:00-03:00', limite);
  if (pedidos.motivo) r.vendasMotivo = pedidos.motivo;
  else if (pedidos.parcial) r.vendasMotivo = 'pedidos demais para ler de uma vez';
  else oniraVendas(r, pedidos.itens, desde);
  return r;
}

/** Só GET. 404 é lista vazia; 401/403 é falta de permissão (ou chave que deixou de valer). */
function oniraPaginas(loja, token, caminho, limite) {
  var base = 'https://api.nuvemshop.com.br/2025-03/' + loja + caminho + '&per_page=200&page=';
  function pedido(n) { return { url: base + n, method: 'get', muteHttpExceptions: true,
    headers: { 'Authentication': 'bearer ' + token, 'User-Agent': UA } }; }
  function um(n, resposta) {
    var r = resposta || UrlFetchApp.fetchAll([pedido(n)])[0];
    for (var t = 0; t < 3 && r.getResponseCode() === 429; t++) { Utilities.sleep(3000 * (t + 1)); r = UrlFetchApp.fetchAll([pedido(n)])[0]; }
    var c = r.getResponseCode();
    if (c === 404) return { itens: [] };
    if (c === 401 || c === 403) return { motivo: 'sem permissão' };
    if (c !== 200) return { motivo: 'Nuvemshop respondeu ' + c };
    var total = 0, h = r.getHeaders();
    Object.keys(h).forEach(function (k) { if (k.toLowerCase() === 'x-total-count') total = Number(h[k]) || 0; });
    return { itens: JSON.parse(r.getContentText() || '[]'), total: total };
  }
  var primeira = um(1);
  if (primeira.motivo) return primeira;
  var itens = primeira.itens, paginas = primeira.total ? Math.ceil(primeira.total / 200) : (itens.length === 200 ? 60 : 1);
  for (var n = 2; n <= Math.min(paginas, 60); n += 4) {
    if (Date.now() > limite) return { itens: itens, parcial: true };
    var lote = [];
    for (var i = n; i < n + 4 && i <= Math.min(paginas, 60); i++) lote.push(i);
    var respostas = UrlFetchApp.fetchAll(lote.map(pedido));
    for (var j = 0; j < lote.length; j++) {
      var x = um(lote[j], respostas[j]);
      if (x.motivo) return x;
      itens = itens.concat(x.itens);
      if (x.itens.length < 200) return { itens: itens, parcial: false };
    }
    Utilities.sleep(2000); // a Nuvemshop libera 2 pedidos por segundo
  }
  return { itens: itens, parcial: paginas > 60 };
}

function oniraTexto(v) {
  if (v && typeof v === 'object') v = v.pt || v.es || v.en || '';
  return oniraLimpo(v);
}

/** Tira de qualquer texto o que pareça e-mail, chave ou telefone. */
function oniraLimpo(v) {
  return String(v === null || v === undefined ? '' : v)
    .replace(/[^\s<>()"']+@[^\s<>()"']+/g, '(oculto)')
    .replace(/[A-Za-z0-9_\-]{28,}/g, '(oculto)')
    .replace(/\+?\d[\d ().\-]{8,}\d/g, '(oculto)')
    .slice(0, 120);
}

function oniraLoja(produtos, parcial) {
  var semFoto = 0, total = 0, itens = [];
  produtos.forEach(function (p) {
    if (!p.images || !p.images.length) semFoto++;
    var nome = oniraTexto(p.name);
    (p.variants || []).forEach(function (v) {
      if (v.stock_management === false || v.stock === null || v.stock === undefined || Number(v.stock) > 0) return;
      total++;
      if (itens.length >= ONIRA_MAX_ESGOTADOS) return;
      var opcao = (v.values || []).map(oniraTexto).join(' ');
      itens.push({ id: String(v.sku || '').trim() ? oniraLimpo(v.sku) : 'loja' + p.id, nome: (nome + ' ' + opcao).trim().slice(0, 120),
                   sku: oniraLimpo(v.sku) });
    });
  });
  return { publicados: produtos.length, esgotados: total, semFoto: semFoto, itensEsgotados: itens, parcial: !!parcial };
}

/** Só número do pedido, dia, total e situação. Nada do cliente. */
function oniraVendas(r, pedidos, desde) {
  function dia(t) { return Utilities.formatDate(new Date(t), 'America/Sao_Paulo', 'yyyy-MM-dd'); }
  var hoje = dia(Date.now()), sete = dia(Date.now() - 6 * 86400000);
  var v = { hoje: { quantidade: 0, total: 0 }, dias7: { quantidade: 0, total: 0 }, dias30: { quantidade: 0, total: 0 } }, lista = [];
  pedidos.forEach(function (o) {
    if (o.currency && o.currency !== 'BRL') return;
    var d = dia(String(o.created_at).replace(/([+-]\d\d)(\d\d)$/, '$1:$2')), total = Number(o.total) || 0;
    if (d < desde) return;
    var situacao = o.status === 'cancelled' ? 'cancelled' : String(o.payment_status || '');
    if (lista.length < ONIRA_MAX_PEDIDOS) lista.push({ n: Number(o.number) || 0, d: d, t: total, s: situacao });
    if (situacao !== 'paid') return;
    [['hoje', hoje], ['dias7', sete], ['dias30', desde]].forEach(function (f) {
      if (d >= f[1]) { v[f[0]].quantidade++; v[f[0]].total = Math.round((v[f[0]].total + total) * 100) / 100; }
    });
  });
  r.vendas = v;
  r.pedidos = pedidos.length <= ONIRA_MAX_PEDIDOS ? lista : null;
}

/** Só o que o dono precisa ver: nome da loja e situação. A planilha não é criada nem alterada aqui. */
function oniraRevendedores(origem) {
  var id = props().getProperty('PLANILHA_ID');
  if (!id) return [];
  var sh = SpreadsheetApp.openById(id).getSheetByName('Revendedores');
  if (!sh || sh.getLastRow() < 2) return [];
  return sh.getRange(2, 1, sh.getLastRow() - 1, COLS.length).getValues()
    .filter(function (v) { return v[0] && String(v[0]) !== origem; })
    .slice(0, 300)
    .map(function (v) {
      var em = v[9] instanceof Date ? Utilities.formatDate(v[9], 'America/Sao_Paulo', 'dd/MM/yyyy HH:mm') : String(v[9] || '');
      return { loja: oniraLimpo(v[1]) || 'Loja sem nome', ativo: String(v[5]).toUpperCase() !== 'NÃO',
               montada: String(v[7]).toUpperCase() === 'SIM', conectada: !!props().getProperty('tok_' + v[0]),
               status: oniraLimpo(v[8]), em: em };
    });
}

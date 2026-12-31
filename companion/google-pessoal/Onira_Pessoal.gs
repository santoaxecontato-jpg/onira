/**
 * ONIRA: boletos, faturas e notas do SEU Gmail e do SEU Drive. SÓ LEITURA.
 * Projeto separado, na sua conta. As permissões ficam em appsscript.json: ler Gmail e ler Drive, mais nada.
 * Só entrega PDF que apareceu na última lista. Nunca envia, apaga, marca ou move. Nunca devolve o texto dos e-mails.
 */
var P_FORMATO = 'onira-pessoal-1';
var P_MAX_BYTES = 5 * 1024 * 1024;
var P_PALAVRAS = ['boleto', 'fatura', 'nota fiscal', 'danfe', 'nfe', 'cobranca', 'cobrança', '2 via', 'segunda via', 'das mei', 'pgdas'];

/** Rode uma vez pelo editor. Rodar de novo troca a chave e desliga o tablet até colar o código novo. */
function gerarCodigoGoogle() {
  var chave = (Utilities.getUuid() + Utilities.getUuid()).replace(/-/g, '');
  PropertiesService.getScriptProperties().setProperty('CHAVE', chave);
  var url = '';
  try { url = ScriptApp.getService().getUrl() || ''; } catch (err) {}
  if (!/^https:\/\/script\.google\.com\/macros\/s\/[A-Za-z0-9_-]+\/exec$/.test(url)) url = '';
  Logger.log('Cole no tablet este código inteiro (não mande para ninguém):\nONIRA2|' + url + '|' + chave +
    (url ? '' : '\nE no segundo campo cole a "URL do app da Web", que termina em /exec (Implantar > Gerenciar implantações).'));
}

function doGet() { return responder({ erro: 'recusado' }); }
function doPost(e) {
  var pedido;
  try { pedido = JSON.parse(e.postData.contents); } catch (err) { return responder({ erro: 'recusado' }); }
  if (!chaveCerta(pedido && pedido.chave)) return responder({ erro: 'recusado' });
  try {
    if (pedido.acao === 'lista') return responder({ itens: listar(pedido.dias) });
    if (pedido.acao === 'arquivo') return responder({ dados: arquivo(String(pedido.id || '')) });
    return responder({ erro: 'pedido desconhecido' });
  } catch (err) { return responder({ erro: err && err.oniraDiz ? err.oniraDiz : 'falha na leitura' }); }
}
function responder(o) { o.formato = P_FORMATO; return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
function dizer(texto) { var e = new Error(texto); e.oniraDiz = texto; return e; }
function chaveCerta(dada) {
  var certa = PropertiesService.getScriptProperties().getProperty('CHAVE') || '';
  if (certa.length < 32 || typeof dada !== 'string' || dada.length !== certa.length) return false;
  var dif = 0;
  for (var i = 0; i < certa.length; i++) dif |= certa.charCodeAt(i) ^ dada.charCodeAt(i);
  return dif === 0;
}

function listar(dias) {
  dias = Math.max(1, Math.min(90, Number(dias) || 45));
  var itens = doGmail(dias).concat(doDrive(dias));
  itens.sort(function (a, b) { return a.dia < b.dia ? 1 : a.dia > b.dia ? -1 : 0; });
  itens = itens.slice(0, 60);
  // Só o que foi mostrado pode ser pedido depois, por 6 horas.
  CacheService.getScriptCache().put('mostrados', JSON.stringify(itens.map(function (i) { return i.id; })), 21600);
  return itens;
}
function doGmail(dias) {
  var q = 'has:attachment filename:pdf newer_than:' + dias + 'd -in:spam -in:trash {' + P_PALAVRAS.map(function (p) { return '"' + p + '"'; }).join(' ') + '}';
  var achadas = (Gmail.Users.Messages.list('me', { q: q, maxResults: 40 }).messages) || [], itens = [];
  achadas.forEach(function (m) {
    var msg = Gmail.Users.Messages.get('me', m.id, { format: 'full' }), de = '';
    ((msg.payload && msg.payload.headers) || []).forEach(function (h) { if (h.name.toLowerCase() === 'from') de = h.value; });
    de = de.replace(/<[^>]*>/g, '').replace(/"/g, '').trim(); // só o nome, sem o endereço
    pdfs(msg.payload).forEach(function (p) {
      itens.push({ id: 'g:' + m.id + ':' + p.partId, nome: p.filename, de: de, dia: dia(new Date(Number(msg.internalDate))) });
    });
  });
  return itens;
}
/** As partes em PDF de uma mensagem, em qualquer nível, até o tamanho máximo. */
function pdfs(parte) {
  if (!parte) return [];
  var r = [];
  if (parte.filename && /\.pdf$/i.test(parte.filename) && parte.body && parte.body.attachmentId && parte.body.size <= P_MAX_BYTES) r.push(parte);
  (parte.parts || []).forEach(function (p) { r = r.concat(pdfs(p)); });
  return r;
}
function doDrive(dias) {
  var desde = new Date(Date.now() - dias * 86400000).toISOString();
  var nomes = P_PALAVRAS.map(function (p) { return "name contains '" + p.replace(/'/g, "\\'") + "'"; }).join(' or ');
  var r = Drive.Files.list({ q: "mimeType = 'application/pdf' and trashed = false and modifiedTime > '" + desde + "' and (" + nomes + ')', pageSize: 40, orderBy: 'modifiedTime desc', fields: 'files(id,name,modifiedTime,size)' });
  return (r.files || []).filter(function (f) { return Number(f.size) <= P_MAX_BYTES; }).map(function (f) { return { id: 'd:' + f.id, nome: f.name, de: 'Drive', dia: dia(new Date(f.modifiedTime)) }; });
}
function dia(d) { return Utilities.formatDate(d, 'America/Sao_Paulo', 'yyyy-MM-dd'); }

function arquivo(id) {
  var mostrados = JSON.parse(CacheService.getScriptCache().get('mostrados') || '[]');
  if (mostrados.indexOf(id) < 0) throw dizer('esse arquivo não está na última lista');
  var bytes;
  if (id.charAt(0) === 'd') bytes = DriveApp.getFileById(id.substring(2)).getBlob().getBytes();
  else {
    var p = id.split(':'), msg = Gmail.Users.Messages.get('me', p[1], { format: 'full' });
    var parte = pdfs(msg.payload).filter(function (x) { return x.partId === p[2]; })[0];
    if (!parte) throw dizer('o anexo não está mais no e-mail');
    var dados = Gmail.Users.Messages.Attachments.get('me', p[1], parte.body.attachmentId).data;
    bytes = typeof dados === 'string' ? Utilities.base64DecodeWebSafe(dados) : dados; // o serviço devolve de um jeito ou do outro
  }
  if (bytes.length > P_MAX_BYTES) throw dizer('o arquivo passa de 5 MB');
  return Utilities.base64Encode(bytes);
}

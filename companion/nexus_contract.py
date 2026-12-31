"""Read-only operational snapshot and strictly allowlisted, explicitly enabled actions.
No external package, shell command, model output execution or provider access."""
import datetime as dt
import json, os, re, subprocess, math
from pathlib import Path

MAX_SNAPSHOT=180_000
ACTIONS={
    "open_calculator":"calc.exe",
    "open_notepad":"notepad.exe",
    "open_explorer":"explorer.exe",
}
QUEUED={"calendar_create","task_create"}
def text(v,n):
    return v.strip()[:n] if isinstance(v,str) else ""
def number(v):
    return v if type(v) in (int,float) and 0<=v<=1_000_000_000 and math.isfinite(v) else None
def date(v):
    try:return dt.date.fromisoformat(v).isoformat() if isinstance(v,str) and re.fullmatch(r"\d{4}-\d{2}-\d{2}",v) else ""
    except ValueError:return ""
def time(v):
    return v if isinstance(v,str) and re.fullmatch(r"(?:[01]\d|2[0-3]):[0-5]\d",v) else ""
def rows(raw,key,limit=30):
    return [x for x in raw.get(key,[])[:limit] if isinstance(x,dict)] if isinstance(raw.get(key),list) else []
def load_snapshot(root):
    path=Path(root)/"dashboard.json"
    if not path.is_file():return {"ok":False,"error":"Aguardando dashboard.json do Santo-MasterBrain no PC."}
    with path.open("rb") as f: buf=f.read(MAX_SNAPSHOT+1)
    if len(buf)>MAX_SNAPSHOT:raise ValueError("Exportação muito grande")
    raw=json.loads(buf)
    if not isinstance(raw,dict) or raw.get("version")!=1 or not text(raw.get("updated_at"),60):raise ValueError("Exportação inválida: use contrato versão 1")
    metric=raw.get("metrics",{})
    metric=metric if isinstance(metric,dict) else {}
    output={"version":1,"updated_at":text(raw["updated_at"],60),"metrics":{}}
    for k in ("messages","posts_today","instagram_comments","important_emails","cost_changes"):
        v=metric.get(k)
        if type(v) is int and 0<=v<=1_000_000:output["metrics"][k]=v
    if number(metric.get("sales_today")) is not None:output["metrics"]["sales_today"]=metric["sales_today"]
    output["sales"]=[{"date":date(r.get("date")),"value":number(r.get("value"))} for r in rows(raw,"sales",14) if date(r.get("date")) and number(r.get("value")) is not None]
    output["campaigns"]=[{"name":text(r.get("name"),120),"spend":number(r.get("spend")),"roas":number(r.get("roas")),"results":number(r.get("results"))} for r in rows(raw,"campaigns",20) if text(r.get("name"),120)]
    for key in ("emails","instagram","costs","posts","notifications","actions"):
        output[key]=[{"id":text(r.get("id"),90),"title":text(r.get("title"),120),"text":text(r.get("text"),400),"source":text(r.get("source"),80)} for r in rows(raw,key,20) if text(r.get("title"),120) and (key!="notifications" or text(r.get("id"),90))]
    if raw.get("calendar_account")=="santoaxe.contato@gmail.com":
        output["calendar_account"]=raw["calendar_account"]
        output["calendar"]=[{"title":text(r.get("title"),120),"date":date(r.get("date")),"time":time(r.get("time"))} for r in rows(raw,"calendar",100) if text(r.get("title"),120) and date(r.get("date"))]
    else:output["calendar"]=[]
    return {"ok":True,"snapshot":output}
def execute_action(root,body,enabled=False):
    if not enabled:raise ValueError("Ações do PC desativadas. Autorize na inicialização da ponte.")
    if not isinstance(body,dict) or set(body)!={"action_id","params","request_id"}:raise ValueError("Formato de ação inválido")
    action=body["action_id"];params=body["params"];rid=body["request_id"]
    if not isinstance(action,str) or action not in set(ACTIONS)|QUEUED or not isinstance(params,dict) or not isinstance(rid,str) or not re.fullmatch(r"[A-Za-z0-9_-]{8,100}",rid):raise ValueError("Ação fora da lista permitida")
    if action in ACTIONS:
        if params:raise ValueError("Esta ação não aceita parâmetros")
        if os.name!="nt":raise ValueError("A ação requer Windows")
        exe=Path(os.environ.get("SystemRoot",r"C:\Windows"))/"System32"/ACTIONS[action]
        if not exe.is_file():raise ValueError("Aplicativo não localizado")
        # Explicit user-selected fixed program; no shell, arguments, paths supplied by model.
        subprocess.Popen([str(exe)],shell=False,cwd=str(exe.parent))  # nosemgrep: dangerous-subprocess-use-tainted-env-args -- programa fixo de System32, sem argumentos e sem shell
        return {"ok":True,"request_id":rid,"message":"Windows recebeu a solicitação para abrir "+ACTIONS[action]+". Verifique a tela do PC."}
    if set(params)!={"title","date","time"} or not text(params.get("title"),120) or not date(params.get("date")) or (params.get("time")!="" and not time(params.get("time"))):raise ValueError("Informe título, data e horário válido")
    # Only signal; never silently claim Google execution. Consumer must dedupe and authorize.
    outbox=Path(root)/"outbox";outbox.mkdir(exist_ok=True)
    record={"version":1,"request_id":rid,"action_id":action,"params":{"title":text(params["title"],120),"date":date(params["date"]),"time":time(params["time"])},"account":"santoaxe.contato@gmail.com","status":"pending","created_at":dt.datetime.now(dt.timezone.utc).isoformat()}
    path=outbox/(rid+".json")
    try:
        with path.open("x",encoding="utf-8") as f:json.dump(record,f,ensure_ascii=False)
    except FileExistsError: return {"ok":True,"request_id":rid,"message":"Este pedido já foi registrado. Aguarde retorno do MasterBrain."}
    return {"ok":True,"request_id":rid,"message":"Pedido registrado no PC, aguardando execução e confirmação pelo Santo-MasterBrain. Ainda não foi criado no Google."}

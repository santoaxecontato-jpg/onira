import http.server, json, tempfile, threading, urllib.request, urllib.error, sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"companion"))
from nexus_bridge import Bridge, handler, FREE_OR, DAILY_CALLS, private
MODEL="nvidia_nim/nvidia/nemotron-test"
seen=[]
class FCC(http.server.BaseHTTPRequestHandler):
    def log_message(self,*args):pass
    def do_GET(self):
        b=json.dumps({"data":[{"id":MODEL},{"id":FREE_OR}]}).encode();self.send_response(200);self.end_headers();self.wfile.write(b)
    def do_POST(self):
        data=json.loads(self.rfile.read(int(self.headers["Content-Length"])));seen.append(data)
        b=json.dumps({"model":data["model"],"choices":[{"message":{"content":"RESPOSTA DE TESTE SINTÉTICA"}}],"usage":{"total_tokens":22}}).encode()
        self.send_response(200);self.end_headers();self.wfile.write(b)
with tempfile.TemporaryDirectory() as d:
    fcc=http.server.ThreadingHTTPServer(("127.0.0.1",0),FCC);threading.Thread(target=fcc.serve_forever,daemon=True).start()
    b=Bridge(fcc.server_port,"",MODEL,Path(d),token="unit-test-secret")
    srv=http.server.ThreadingHTTPServer(("127.0.0.1",0),handler(b));threading.Thread(target=srv.serve_forever,daemon=True).start()
    def req(path,payload=None,auth=True):
        body=None if payload is None else json.dumps(payload).encode()
        rq=urllib.request.Request("http://127.0.0.1:"+str(srv.server_port)+path,data=body,headers={"Content-Type":"application/json",**({"Authorization":"Bearer unit-test-secret"} if auth else {})})
        try:
            with urllib.request.urlopen(rq) as r:return r.status,json.load(r)
        except urllib.error.HTTPError as e:return e.code,json.load(e)
    assert req("/status",auth=False)[0]==401;print("PASS authentication required")
    assert req("/status")[1]["listed"]=={"NVIDIA":True,"OpenRouter":True};assert not seen;print("PASS connection status consumes no inference")
    def ask(p="NVIDIA",prompt="Synthetic task"):return req("/ask",{"provider":p,"prompt":prompt,"request_id":"test123456"})
    assert ask("ChatGPT")[0]==400 and ask(prompt="x"*4801)[0]==400 and not seen;print("PASS rejects unapproved providers and oversized prompts")
    assert req("/admin")[0]==404;print("PASS admin route unavailable")
    for p,model in [("NVIDIA",MODEL),("OpenRouter",FREE_OR)]:
        code,res=ask(p);assert code==200 and res["reported_model"]==model and res["usage"]["total_tokens"]==22
        assert seen[-1]["model"]==model and seen[-1]["max_tokens"]==600 and "models" not in seen[-1] and "tools" not in seen[-1]
    print("PASS both free routes, provenance and bounded output; no paid fallback parameter")
    for _ in range(DAILY_CALLS-2): assert ask()[0]==200
    assert ask()[0]==400 and len(seen)==DAILY_CALLS;print("PASS persistent daily cap enforced before call")
    assert private("192.168.1.5") and not private("8.8.8.8");print("PASS private IPv4 policy")
    assert req("/dashboard",auth=False)[0]==401 and not req("/dashboard")[1]["ok"]
    (Path(d)/"dashboard.json").write_text(json.dumps({"version":1,"updated_at":"QA","metrics":{"sales_today":10,"messages":3,"cost_changes":-1},"secret":"NEVER","notifications":[{"id":"qa-1","title":"QA","text":"Synthetic","source":"QA"}],"calendar_account":"wrong","calendar":[{"title":"Secret","date":"2026-12-28"}]}))
    snapshot=req("/dashboard")[1]["snapshot"]
    assert snapshot["metrics"]=={"sales_today":10,"messages":3} and "secret" not in snapshot and snapshot["calendar"]==[]
    action={"action_id":"calendar_create","params":{"title":"QA only","date":"2026-12-28","time":"14:00"},"request_id":"safe-request-123"}
    assert req("/action",action,auth=False)[0]==401 and req("/action",action)[0]==400
    b.actions_enabled=True
    assert req("/action",{**action,"action_id":"run_shell"})[0]==400
    assert req("/action",{**action,"params":{"title":"QA","date":"bad","time":"14:00"}})[0]==400
    assert req("/action",action)[0]==200 and req("/action",action)[0]==200
    assert len(list((Path(d)/"outbox").glob("*.json")))==1 and len(seen)==DAILY_CALLS
    print("PASS snapshot auth, minimized fields, account restriction, action deny by default, allowlist, queue idempotency and no inference")
    talk={"messages":[{"role":"system","content":"QA"},{"role":"user","content":"oi"}],"kind":"rapida","request_id":"agent-123456"}
    before=len(seen);assert req("/agent",talk)[0]==400 and len(seen)==before
    b.agent_limit=2;code,res=req("/agent",talk);assert code==200 and res["provider"]=="NVIDIA" and "tools" not in seen[-1]
    assert req("/agent",talk)[0]==200 and req("/agent",talk)[0]==400 and req("/agent",talk,auth=False)[0]==401
    assert req("/agent",{**talk,"messages":[{"role":"tool","content":"x"}]})[0]==400;print("PASS agent route off by default, user-set daily cap, validated messages")
    srv.shutdown();fcc.shutdown()

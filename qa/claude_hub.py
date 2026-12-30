"""PC hub contracts with a stand-in for Claude Code: no account, no network, no cost."""
import http.server,json,os,sys,tempfile,threading,time,urllib.request,urllib.error
from pathlib import Path
sys.dont_write_bytecode=True;sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"companion"))
import nexus_claude as nc
from nexus_bridge import Bridge,handler
FAKE=r'''#!/usr/bin/env python3
import json,os,subprocess,sys,time
a=sys.argv[1:]
if a[:2]==["auth","status"]:print(json.dumps(json.load(open(os.environ["FAKE_AUTH"]))));sys.exit()
if a==["--version"]:print("2.1.358 (Claude Code)");sys.exit()
def out(o):print(json.dumps(o),flush=True)
prompt=sys.stdin.read();val=lambda k:a[a.index(k)+1] if k in a else ""
assert not [k for k in os.environ if k.startswith("ANTHROPIC_")],"API variables reached Claude"
assert "bypassPermissions" not in a and "--dangerously-skip-permissions" not in a
sid=val("--resume") or "11111111-2222-3333-4444-555555555555"
out({"type":"system","subtype":"init","session_id":sid,"model":"claude-sonnet-x","apiKeySource":"ANTHROPIC_API_KEY" if "CHAVE" in prompt else "none"})
if "CHAVE" in prompt:time.sleep(20)
out({"type":"rate_limit_event","rate_limit_info":{"status":"allowed","rateLimitType":"five_hour","utilization":.4,"resetsAt":1800000000,"isUsingOverage":"EXTRA" in prompt}})
if "EXTRA" in prompt:time.sleep(20)
if "LENTO" in prompt:time.sleep(20)
say=lambda *c:out({"type":"assistant","message":{"content":list(c)}})
say({"type":"tool_use","id":"0","name":"TodoWrite","input":{"todos":[{"content":"Criar tela","status":"in_progress"},{"content":"Testar","status":"pending"}]}})
if "TABLET" in prompt:
    c=json.load(open(val("--mcp-config")))["mcpServers"]["nexus"];p=subprocess.Popen([c["command"],*c["args"]],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
    assert val("--tools")=="" and "mcp__nexus__tablet" in val("--allowedTools") and "abrir_app{nome}" in open(val("--append-system-prompt-file"),encoding="utf-8").read()
    def rpc(i,m,params):p.stdin.write(json.dumps({"jsonrpc":"2.0","id":i,"method":m,"params":params})+"\n");p.stdin.flush();return json.loads(p.stdout.readline())["result"]
    assert [t["name"] for t in rpc(2,"tools/list",{})["tools"]]==["approve","tablet","delegar"]
    r=rpc(3,"tools/call",{"name":"tablet","arguments":{"ferramenta":"abrir_app","args":{"nome":"YouTube"}}})["content"][0]["text"];q=rpc(4,"tools/call",{"name":"delegar","arguments":{"texto":"resuma"}})["content"][0]["text"];p.kill()
    out({"type":"result","subtype":"success","is_error":False,"session_id":sid,"result":r+" / "+q,"usage":{}});sys.exit()
if "PERGUNTE" in prompt:
    c=json.load(open(val("--mcp-config")))["mcpServers"]["nexus"];p=subprocess.Popen([c["command"],*c["args"]],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
    def rpc(i,m,params):p.stdin.write(json.dumps({"jsonrpc":"2.0","id":i,"method":m,"params":params})+"\n");p.stdin.flush();return json.loads(p.stdout.readline())["result"]
    rpc(1,"initialize",{"protocolVersion":"2025-06-18"});assert rpc(2,"tools/list",{})["tools"][0]["name"]=="approve"
    r=json.loads(rpc(3,"tools/call",{"name":"approve","arguments":{"tool_name":"Bash","input":{"command":"npm publish"}}})["content"][0]["text"]);p.kill()
    say({"type":"text","text":"resposta: "+r["behavior"]})
else:
    open("tela.html","w").write("<p>oi</p>");say({"type":"tool_use","id":"1","name":"Write","input":{"file_path":os.path.abspath("tela.html"),"content":"x"}})
out({"type":"result","subtype":"success","is_error":False,"session_id":sid,"result":"Feito: "+prompt[:40],"duration_ms":2000,"usage":{"input_tokens":5,"output_tokens":7}})
'''
d=Path(tempfile.mkdtemp());exe=d/"claude";exe.write_text(FAKE);exe.chmod(0o755);proj=d/"Parverso App";proj.mkdir();home=d/"home";(home/".claude").mkdir(parents=True)
auth=d/"auth.json";os.environ["FAKE_AUTH"]=str(auth);os.environ["ANTHROPIC_BASE_URL"]="http://127.0.0.1:8082";os.environ["ANTHROPIC_API_KEY"]="x"
login=lambda **k:auth.write_text(json.dumps({"loggedIn":True,"authMethod":"claude.ai","subscriptionType":"max",**k}));login()
hub=nc.ClaudeHub(d/"root",exe=str(exe),home=home);b=Bridge(1,"","nvidia_nim/nvidia/nemotron-none",d/"b",token="t"*43);b.claude=hub
srv=http.server.ThreadingHTTPServer(("127.0.0.1",0),handler(b));threading.Thread(target=srv.serve_forever,daemon=True).start()
def req(body,token="t"*43):
    q=urllib.request.Request(f"http://127.0.0.1:{srv.server_port}/claude",data=json.dumps(body).encode(),headers={"Content-Type":"application/json","Authorization":"Bearer "+token})
    try:return json.load(urllib.request.urlopen(q))
    except urllib.error.HTTPError as e:return json.load(e)|{"code":e.code}
def until(mid,*st):
    for _ in range(150):
        m=req({"op":"detail","mission":mid})["mission"]
        if m["status"] in st:return m
        time.sleep(.1)
    raise AssertionError("parou em "+json.dumps(m))
assert req({"op":"summary"},"errado")["code"]==401;print("PASS só o tablet pareado fala com o Claude")
assert req({"op":"start","project":"parverso","text":"oi"})["code"]==400;print("PASS projeto não cadastrado é recusado")
for bad in (Path(d.anchor),Path.home()):
    try:hub.add_project("tudo",str(bad));raise SystemExit("aceitou "+str(bad))
    except ValueError:pass
hub.add_project("Parverso",str(proj),aliases=["par verso"],notes="App de cadastro");print("PASS disco inteiro não pode virar projeto")
s=req({"op":"summary"});assert s["account"]=={"ok":True,"plan":"max","error":""} and s["projects"][0]["name"]=="Parverso" and "path" not in s["projects"][0];print("PASS conta da assinatura reconhecida, sem expor pastas")
txt="Nexus, abra meu projeto Parverso no Claude e continue o cadastro"
m=req({"op":"start","project":txt,"text":txt,"rid":"r1"})["mission"];assert req({"op":"start","project":txt,"text":txt,"rid":"r1"})["mission"]["id"]==m["id"]
f=until(m["id"],"done");assert f["file_list"]==["tela.html"] and f["steps"][0]["t"]=="Criar tela" and f["usage"]["out"]==7 and req({"op":"file","mission":m["id"],"name":"tela.html"})["file"]["text"]=="<p>oi</p>"
print("PASS missão completa, etapas, arquivo e pedido repetido não duplica")
assert req({"op":"file","mission":m["id"],"name":"../auth.json"})["code"]==400 and req({"op":"shell","text":"dir"})["code"]==400 and req({"op":"start","project":"parverso","text":"x","model":"gpt"})["code"]==400;print("PASS sem comando livre e sem arquivo fora da missão")
c=req({"op":"start","project":txt,"text":"continue","follow":True})["mission"];assert c["id"]==m["id"] and until(m["id"],"done")["turns"]==2;print("PASS continua a mesma conversa do projeto")
for allow in (True,False):
    q=req({"op":"start","project":"parverso","text":"PERGUNTE antes"})["mission"]["id"];w=until(q,"waiting");assert "npm publish" in w["pending"][0]["text"]
    req({"op":"answer","mission":q,"item":w["pending"][0]["id"],"allow":allow});e=until(q,"done");assert any(x["text"]=="resposta: "+("allow" if allow else "deny") for x in e["events"])
print("PASS ação sensível espera o sim do tablet e respeita o não")
q=req({"op":"start","project":"parverso","text":"LENTO"})["mission"]["id"];until(q,"running");time.sleep(.6);req({"op":"pause","mission":q});assert until(q,"paused");req({"op":"resume","mission":q});assert until(q,"done")["result"].startswith("Feito: Continue");print("PASS pausa e retoma")
q=req({"op":"start","project":"parverso","text":"LENTO"})["mission"]["id"];until(q,"running");req({"op":"cancel","mission":q});until(q,"cancelled");print("PASS cancela")
for word in ("CHAVE","EXTRA"):
    q=req({"op":"start","project":"parverso","text":word})["mission"]["id"];n=until(q,"paused")["note"];assert ("chave" if word=="CHAVE" else "custo") in n
print("PASS para sozinho se aparecer chave de API ou uso extra pago")
assert req({"op":"summary"})["limits"]["type"]=="five_hour"
t=req({"op":"start","kind":"tablet","text":"TABLET abra o YouTube","guide":"abrir_app{nome}","rid":"t1"})["mission"]["id"]
def call(mid):
    for _ in range(100):
        c=req({"op":"detail","mission":mid})["mission"]["calls"]
        if c:return c[0]
        time.sleep(.1)
    raise AssertionError("sem ordem")
c=call(t);assert c["tool"]=="abrir_app" and c["args"]=={"nome":"YouTube"};assert req({"op":"tool_result","mission":t,"item":c["id"],"text":"Abri o YouTube."})["ok"] and req({"op":"tool_result","mission":t,"item":c["id"],"text":"de novo"})["code"]==400
c=call(t);assert c["tool"]=="delegar" and c["args"]=={"texto":"resuma"};req({"op":"tool_result","mission":t,"item":c["id"],"text":"resumo"});f=until(t,"done");assert f["result"]=="Abri o YouTube. / resumo" and f["file_list"]==[] and f["resumable"]
assert req({"op":"start","kind":"tablet","mission":t,"text":"PERGUNTE nada"})["ok"];until(t,"waiting","done","failed");req({"op":"cancel","mission":t});assert req({"op":"start","mission":t,"text":"x"})["code"]==400
print("PASS conversa do Claude no tablet: usa as ferramentas do tablet, delega texto, continua e não toca nos arquivos do PC")
for info in ({"authMethod":"api_key"},{"loggedIn":False}):login(**info);hub.auth={"at":0};assert not req({"op":"summary"})["account"]["ok"] and req({"op":"start","project":"parverso","text":"oi"})["code"]==400
login();(home/".claude/settings.json").write_text(json.dumps({"env":{"ANTHROPIC_BASE_URL":"http://127.0.0.1:8082"}}));hub.auth={"at":0};assert "USAR_CONTA_MAX" in req({"op":"summary"})["account"]["error"];(home/".claude/settings.json").unlink();hub.auth={"at":0}
print("PASS não começa com chave de API, sem login ou com o Free Claude Code no caminho")
q=req({"op":"start","project":"parverso","text":"LENTO"})["mission"]["id"];until(q,"running");time.sleep(.5);again=nc.ClaudeHub(d/"root",exe=str(exe),home=home);assert again.missions[q]["status"]=="interrupted" and again.missions[m["id"]]["result"];print("PASS resultados sobrevivem a desligar o PC")
req({"op":"cancel","mission":q});srv.shutdown()

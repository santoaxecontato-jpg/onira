"""A conexão inteira, de ponta a ponta, em 127.0.0.x: a ponte de verdade (companion/) e o lado do tablet de verdade
(core/EnlaceRede.java, o mesmo código do aplicativo) falando por TLS. Sem conta, sem rede externa, sem custo.
A checagem de "rede privada" é trocada só aqui, para aceitar 127.0.0.x. Precisa de Python com cryptography e de um JDK.
Não cobre: Windows (DPAPI, firewall, suspensão) nem Android (Wi-Fi, Keystore)."""
import datetime as dt,http.server,json,os,re,shutil,socket,ssl,subprocess,sys,tempfile,threading,time
from pathlib import Path
sys.dont_write_bytecode=True;R=Path(__file__).resolve().parents[2];sys.path.insert(0,str(R/"companion"))
import nexus_bridge as nb
from cryptography import x509
from cryptography.hazmat.primitives import hashes
T=Path(tempfile.mkdtemp());J=R/"app/src/main/java/com/aiuniverse/nexus"
casa=lambda ip:isinstance(ip,str) and ip.startswith("127.0.0.")
def ok(c,m,x=""):
    if not c:print("FALHOU "+m,x);os._exit(1)
    print("PASS "+m)
def ate(f,s=10):
    fim=time.time()+s
    while time.time()<fim:
        if f():return True
        time.sleep(.05)
    return False
def porta():
    with socket.socket() as s:s.bind(("127.0.0.1",0));return s.getsockname()[1]
subprocess.run(["javac","-encoding","UTF-8","-d",str(T/"o"),*map(str,(J/"core").glob("*.java")),str(J/"AgentLogic.java"),*map(str,(R/"qa/conexao/com").rglob("*.java"))],check=True,stderr=subprocess.DEVNULL)
subprocess.run(["java","-Dstdout.encoding=UTF-8","-cp",str(T/"o"),"com.aiuniverse.nexus.core.EnlaceTest"],check=True,stderr=subprocess.DEVNULL)

class PC:
    """O computador: pasta de dados, endereço que muda, janela que abre e fecha."""
    def __init__(self,ip="127.0.0.20",root=None,cofre=None,p=None):
        self.root=Path(root or tempfile.mkdtemp(dir=T));self.ip=ip;self.p=p or porta();self.cofre=cofre;self.falas=[];self.abrir()
    def abrir(self):
        nb.PORT=self.p;self.id=nb.Identidade(self.root,self.cofre);self.b=nb.Bridge(1,"","nvidia_nim/nvidia/nemotron-none",self.root);self.b.actions_enabled=True;self.b.claude=self
        self.g=nb.Guardiao(self.b,self.id,ip=lambda:self.ip,porta=self.p,privado=casa,cada=.15,avisar=self.falas.append,arquivo=self.root/"NEXUS_PAREAMENTO.json");self.g.passo();self.vida=threading.Thread(target=self.g.rodar,daemon=True);self.vida.start();self.feitos=[];self.demora=0
    def fechar(self):self.g.parar();self.vida.join(3)
    def handle(self,b): # no lugar do Claude Code
        self.feitos.append(b);time.sleep(self.demora);return {"ok":True,"mission":{"id":str(len(self.feitos))}}
    def cortar(self,vezes=1):
        """O pedido chega e é atendido, mas a resposta não volta."""
        h=self.g.servidor.RequestHandlerClass;certo=h.reply;resta=[vezes]
        def reply(s,*a,**k):
            if resta[0]>0:resta[0]-=1;socket.socket.shutdown(s.connection,socket.SHUT_RDWR);raise OSError("cortado pelo teste")
            return certo(s,*a,**k)
        h.reply=reply
    def par(self):return self.id.par()
class Tablet:
    def __init__(self,par,**extra):
        self.f=Path(tempfile.mktemp(dir=T));self.f.write_text(json.dumps({"id":"p1","novo":"","giro":0,"servidor":0,"spki":"",**par,**extra}))
        self.j=subprocess.Popen(["java","-Dhttps.protocols=TLSv1.2,TLSv1.3","-cp",str(T/"o"),"com.aiuniverse.nexus.core.Tablet",str(self.f)],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,text=True,encoding="utf-8")
    def __call__(self,op,**k):self.j.stdin.write(json.dumps({"op":op,**k})+"\n");self.j.stdin.flush();return json.loads(self.j.stdout.readline())
    def ola(self):return self("enviar",caminho="/ola",repete=True)
    def par(self):return json.loads(self.f.read_text())
    def manda(self,caminho,corpo,repete=True,**k):return self("enviar",caminho=caminho,corpo=json.dumps(corpo),repete=repete,**k)
antigo=lambda p:{k:v for k,v in p.items() if k!="spki"} # como o arquivo era, e como um tablet já pareado o guardou

# --- migração sem reparear, renovação e troca de endereço
pc=PC();t=Tablet(antigo(pc.par()));ok(t.par()["spki"]=="","tablet antigo começa só com o certificado")
r=t.ola();ok(r.get("status")==200 and r["par"]["spki"]==pc.par()["spki"] and r["par"]["servidor"]==2,"migração: aprende a chave numa conversa conferida pelo certificado antigo",r);ok(pc.id.estado["tablet"] is True,"o PC sabe que o tablet já conhece a chave")
def quase(pc,horas,desde=30):
    """Troca o certificado em disco por um que vence logo, com a mesma chave."""
    c=x509.load_pem_x509_certificate(pc.id.cp.read_bytes());n=dt.datetime.now(dt.timezone.utc);v=x509.CertificateBuilder().subject_name(c.subject).issuer_name(c.issuer).public_key(c.public_key()).serial_number(5).not_valid_before(n-dt.timedelta(days=desde)).not_valid_after(n+dt.timedelta(hours=horas)).add_extension(c.extensions[0].value,False).sign(pc.id.key,hashes.SHA256());pc.id.cp.write_bytes(v.public_bytes(nb._x()[2].Encoding.PEM));return v.fingerprint(hashes.SHA256()).hex()
fp=pc.par()["fingerprint"];tk=pc.par()["token"];quase(pc,5);ok(ate(lambda:any("renovado" in x for x in pc.falas)),"certificado perto do fim é renovado com a janela aberta");r=t.ola();ok(r.get("status")==200 and r["par"]["fingerprint"] not in (fp,"") and r["par"]["fingerprint"]==pc.par()["fingerprint"] and pc.par()["token"]==tk,"renovação do certificado: mesma chave, mesmo token, sem reparear",r)
pc.ip="127.0.0.77";ok(ate(lambda:pc.g.atual=="127.0.0.77"),"o PC percebe o endereço novo com a janela aberta");r=t.ola();ok(r["falha"]=="RECUSOU" and not r["enviado"],"no endereço velho não há mais ninguém: recusado, nada enviado",r)
r=t("procurar");ok(r["achou"]=="127.0.0.77" and r["ms"]<20000,"o tablet encontra o PC no endereço novo",r);r=t.ola();ok(r["status"]==200 and r["par"]["host"]=="127.0.0.77","e volta a conversar sem reparear",r)
pc.fechar();r=t.ola();ok(r["falha"]=="RECUSOU","janela fechada: conexão recusada",r);tk=pc.par()["token"];pc.abrir();r=t.ola();ok(r["status"]==200 and pc.par()["token"]==tk,"reinício do programa: volta sozinho",r)

# --- impostor
recebido=[]
class Falso:
    """Outra máquina na porta certa, com um certificado perfeito para o endereço, menos a chave."""
    def __init__(self,ip,p,dias=30):
        d=Path(tempfile.mkdtemp(dir=T));cp,kp,self.fp=nb.certificate(ip,d);self.ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);self.ctx.load_cert_chain(cp,kp);self.s=socket.create_server((ip,p));self.toques=0;threading.Thread(target=self.laco,daemon=True).start()
    def laco(self):
        while True:
            try:c,_=self.s.accept()
            except OSError:return
            self.toques+=1
            try:
                c.settimeout(3);w=self.ctx.wrap_socket(c,server_side=True);b=w.recv(4096)
                if b:recebido.append(b)
                w.close()
            except OSError:pass
pc.fechar();casa_velha=pc.ip;f=Falso(casa_velha,pc.p);r=t.ola();ok(r["falha"]=="OUTRA_CHAVE" and not r["enviado"] and f.toques>0 and not recebido,"impostor com outra chave: recusado sem receber nem um byte do pedido ou do token",(r,recebido))
f2=Falso("127.0.0.78",pc.p);r=t("procurar");ok(r["achou"]=="null" and f2.toques>0 and not recebido,"na procura, quem não prova a chave não conta e não recebe nada",(r,recebido));f3=Falso("127.0.0.79",pc.p);pc.ip="127.0.0.90";pc.abrir();r=t("procurar");ok(r["achou"]=="127.0.0.90" and not recebido,"com impostores na rede, acha o PC verdadeiro",r);[x.s.close() for x in (f,f2,f3)]
m=Tablet({**antigo(pc.par()),"fingerprint":"0"*64});r=m.ola();ok(r["falha"]=="OUTRA_CHAVE","sem a chave conhecida, só o certificado exato do pareamento serve",r);ok(m("procurar")["achou"]=="null","sem a chave conhecida, não procura")

# --- validade e nome continuam conferidos
class Cru(Falso):
    def __init__(self,ip,p,ident):self.ctx=ident.tls();self.s=socket.create_server((ip,p));self.toques=0;threading.Thread(target=self.laco,daemon=True).start()
velho=PC("127.0.0.30");tv=Tablet(velho.par());velho.fechar();quase(velho,-1);c=Cru("127.0.0.30",velho.p,velho.id);r=tv.ola();ok(r["falha"]=="DATA" and not recebido,"certificado vencido é recusado, mesmo com a chave certa",r);c.s.close()
c=Cru("127.0.0.31",velho.p,velho.id);velho.id.garantir("127.0.0.30");c.ctx=velho.id.tls();r=Tablet({**velho.par(),"host":"127.0.0.31"}).ola();ok(r["falha"]=="OUTRO_ENDERECO" and not recebido,"certificado de outro endereço é recusado, mesmo com a chave certa",r);c.s.close()

# --- tokens
def cru(pc,caminho="/dashboard",token="",corpo=None,crus=None):
    """Um cliente qualquer, sem conferir nada."""
    x=ssl.create_default_context();x.check_hostname=False;x.verify_mode=ssl.CERT_NONE
    with socket.create_connection((pc.ip,pc.p),5) as s,x.wrap_socket(s) as w:
        b=json.dumps(corpo).encode() if corpo is not None else b"";w.sendall(crus or (("POST " if corpo is not None else "GET ")+caminho+" HTTP/1.1\r\n"+("Authorization: Bearer "+token+"\r\n" if token else "")+"Content-Type: application/json\r\nContent-Length: "+str(len(b))+"\r\n\r\n").encode()+b);r=b""
        while True:
            y=w.recv(65536)
            if not y:break
            r+=y
    return int(r.split(b" ")[1]),json.loads(r.split(b"\r\n\r\n",1)[1])
a0=pc.par()["token"];nb.entregar(pc.id,pc.root/"NEXUS_PAREAMENTO.json");r=t("girar");a1=t.par()["token"];ok(r["girou"] and a1!=a0 and pc.par()["token"]==a1 and t.par()["novo"]=="","troca do token pela conexão já autenticada",r);ok(not (pc.root/"NEXUS_PAREAMENTO.json").exists(),"a cópia de transferência some quando deixa de valer")
ok(cru(pc,token=a0)[0]==200,"o anterior vale por uma janela curta");nb.Acesso.JANELA=0;pc.id.estado["anterior_ate"]=0;r=cru(pc,token=a0);ok(r[0]==401 and r[1]["codigo"]=="nao_pareado","depois da janela, o token antigo não entra",r);nb.Acesso.JANELA=120
pc.cortar(2);r=t("girar");ok(r.get("falha")=="CAIU" and t.par()["token"]==a1 and pc.id.estado["novo"],"a resposta com o token novo se perdeu",r);ok(t.ola()["status"]==200,"e o tablet continua entrando com o atual");r=t("girar");a2=t.par()["token"];ok(r["girou"] and a2 not in (a0,a1),"a próxima tentativa conclui a mesma troca",r)
t("enviar",caminho="/token",corpo='{"op":"novo"}',repete=True);n=pc.id.estado["novo"];j=t.par();j["novo"]=n;t.f.write_text(json.dumps(j));cru(pc,token=n);pc.id.estado["anterior_ate"]=0;r=t.ola();ok(r["status"]==200 and t.par()["token"]==n and t.par()["novo"]=="","o PC já adotou o novo e a confirmação se perdeu: o tablet entra com o que guardou",r)
r=t("cheio",sim=True);r=t("girar");ok(not r["girou"],"tablet sem espaço para guardar o token novo não o usa",r);t("cheio",sim=False);ok(t.ola()["status"]==200,"e continua entrando");pc.fechar();pc.abrir();ok(t.ola()["status"]==200 and t("girar")["girou"],"troca pela metade sobrevive a reiniciar o PC")
s=nb.Acesso.DESUSO;pc.id.estado["visto"]=time.time()-91*86400;r=t.ola();ok(r["falha"]=="EXPIRADO","91 dias sem uso: vence, com o motivo certo",r);pc.id.estado["visto"]=time.time()-89*86400;ok(t.ola()["status"]==200 and time.time()-pc.id.estado["visto"]<60,"89 dias: vale, e o uso renova o prazo")
x=Tablet(pc.par());p0=pc.par()["token"];ok(x("revogar")["ok"] and pc.par()["token"]!=p0 and t.ola()["falha"]=="NAO_PAREADO","Desvincular revoga no PC, e o tablet sabe que foi o pareamento");k=pc.par()["spki"];pc.fechar();nb.revogar_tudo(pc.root);pc.abrir();ok(pc.id.nova and pc.par()["spki"]!=k and t.ola()["falha"]=="OUTRA_CHAVE","RENOVAR_PAREAMENTO troca chave e token");t=Tablet(pc.par())

# --- nada acontece duas vezes
vezes=[];certo=nb.execute_action;nb.execute_action=lambda root,b,e=False:vezes.append(b["request_id"]) or time.sleep(pc.demora) or {"ok":True,"request_id":b["request_id"]}
a=lambda i,**k:{"action_id":"open_calculator","params":{},"request_id":i,**k}
t.ola();pc.cortar();r=t.manda("/action",a("acao-00000001"));ok(r["status"]==200 and vezes==["acao-00000001"] and json.loads(r["corpo"])["repetido"],"resposta perdida: reenvia com o mesmo número e o PC faz uma vez só",(r,vezes))
pc.cortar();r=t.manda("/action",a("acao-00000002"),repete=False);ok(r["falha"]=="CAIU" and r["enviado"] and vezes.count("acao-00000002")==1,"o que não pode repetir não é reenviado",r)
pc.fechar();pc.abrir();r=t.manda("/action",a("acao-00000001"));ok(r["status"]==200 and vezes.count("acao-00000001")==1,"mesmo número depois de reiniciar o PC: resposta guardada, sem repetir",r);r=t.manda("/action",a("acao-00000001",action_id="open_notepad"));ok(r["status"]==400 and "outro pedido" in r["corpo"],"mesmo número com outro conteúdo é recusado",r)
pc.demora=.6;l=[threading.Thread(target=cru,args=(pc,"/claude",pc.par()["token"],{"op":"start","rid":"missao-0001","text":"x"})) for _ in range(5)];[x.start() for x in l];[x.join() for x in l];ok(len(pc.feitos)==1,"cinco pedidos iguais ao mesmo tempo: uma missão",pc.feitos);pc.demora=0
t.manda("/claude",{"op":"summary"});t.manda("/claude",{"op":"summary"});ok(len(pc.feitos)==3,"leituras não são guardadas")
pc.b.repetidos.d["action:acao-morta-01"]={"em":time.time(),"marca":nb.hashlib.sha256(json.dumps(a("acao-morta-01"),sort_keys=True,ensure_ascii=False).encode()).hexdigest(),"dono":"antes"};r=t.manda("/action",a("acao-morta-01"));ok(r["status"]==400 and "não sei se ele terminou" in r["corpo"] and "acao-morta-01" not in vezes,"PC desligou no meio da ação: avisa em vez de repetir",r)
for i in range(230):pc.b.repetidos.fazer("k%d"%i,{},lambda:{"ok":True})
ok(len(pc.b.repetidos.d)<=201,"respostas guardadas têm limite",len(pc.b.repetidos.d))
def falha():raise ValueError("não deu")
for _ in range(2):
    try:pc.b.repetidos.fazer("erro",{},falha);ok(False,"")
    except ValueError as e:ok(str(e)=="não deu","pedido que falhou pode ser tentado de novo") if _ else None
nb.execute_action=certo

# --- abuso e mudez
s=pc.g.servidor;s.prazo=1;mudos=[socket.create_connection((pc.ip,pc.p)) for _ in range(12)];r=t.ola();ok(r["status"]==200 and r["ms"]<2500,"12 clientes mudos não atrasam o tablet",r);ok(ate(lambda:not s.vivos,12),"e são desligados no prazo",s.vivos);[m.close() for m in mudos]
def gota():
    c=ssl.create_default_context();c.check_hostname=False;c.verify_mode=ssl.CERT_NONE;w=c.wrap_socket(socket.create_connection((pc.ip,pc.p)));t0=time.time()
    try:
        while time.time()-t0<8:w.sendall(b"G");time.sleep(.1)
    except OSError:pass
    return time.time()-t0
ok(gota()<5,"quem manda um byte por vez também tem prazo");s.prazo=15
muitos=[socket.create_connection((pc.ip,pc.p)) for _ in range(60)];time.sleep(.4);ok(len(s.vivos)<=s.por_ip,"limite de conexões por endereço",len(s.vivos));[m.close() for m in muitos];ok(ate(lambda:not s.vivos),"vagas voltam")
ok(cru(pc,"/ola")==(200,{"ok":True,"enlace":2}),"sem token só dá para conferir a chave");ok(cru(pc,crus=b"POST /claude HTTP/1.1\r\nAuthorization: Bearer "+pc.par()["token"].encode()+b"\r\nContent-Type: application/json\r\nContent-Length: 0\r\n\r\n")[0]==400,"pedido vazio é recusado")
cod=[cru(pc,"/claude","x"*43,{"op":"start","text":"y"*100000})[0] for _ in range(12)];ok(cod[:10]==[401]*10 and cod[10:]==[429]*2,"dez tokens errados: espera obrigatória, e a recusa sempre chega inteira",cod);r=t.ola();ok(r["falha"]=="ESPERE","o tablet entende que é espera, não pareamento perdido",r)
fr=nb.Freio(agora=lambda:rel[0]);rel=[0.]
def leva():
    for _ in range(10):fr.errou("a")
    return fr.espera("a")
e1=leva();rel[0]+=61;ok(fr.espera("a")==0,"a espera acaba");e2=leva();ok(e1==60 and e2==120 and fr.espera("b")==0,"a espera dobra e não atinge os outros",(e1,e2));[fr.errou(str(i)) for i in range(600)];ok(len(fr.d)<=256,"lista de endereços tem limite")
pc.b.freio.d.clear()

# --- rede que some
ok(t.ola()["status"]==200,"tablet conectado");g=pc.g;pc.ip="";time.sleep(.5);ok(g.servidor is not None and any("Sem rede" in x for x in pc.falas),"sem rede, o programa espera em vez de fechar");pc.ip=g.atual;time.sleep(.4);ok(t.ola()["status"]==200,"a rede volta no mesmo endereço")
g.servidor.socket.close();ok(ate(lambda:t.ola().get("status")==200,15),"escuta morta (como ao acordar o PC) é reaberta sozinha")
pc.fechar()

# --- proteção em repouso, com uma cifra de mentira no lugar do Windows
from onira_cofre import Cofre
class Cifra:
    quebrada=False
    def fechar(self,d,f):
        if self.quebrada:raise OSError("DPAPI")
        return f.encode()+b"\0"+bytes(x^90 for x in d)
    def abrir(self,d,f):
        if self.quebrada:raise OSError("DPAPI")
        a,b=d.split(b"\0",1);assert a==f.encode();return bytes(x^90 for x in b)
def pasta():d=Path(tempfile.mkdtemp(dir=T));i=nb.Identidade(d,None);i.garantir("127.0.0.40");return d,i.par()
def conferir(d,cifra,p,nome):
    i=nb.Identidade(d,Cofre(d/"c",cifra) if cifra else None);i.garantir("127.0.0.40");i.tls();ok({k:i.par()[k] for k in ("spki","token")}=={k:p[k] for k in ("spki","token")} and not i.nova,nome);return i
d,p=pasta();i=conferir(d,Cifra(),p,"migração para o cofre mantém chave e token");tudo=b"".join(f.read_bytes() for f in d.rglob("*") if f.is_file());ok(i.protegida and p["token"].encode() not in tudo and b"BEGIN PRIVATE KEY" not in tudo and b"ENCRYPTED PRIVATE KEY" in tudo,"depois dela, nem token nem chave ficam legíveis na pasta");conferir(d,Cifra(),p,"e reabre na próxima vez")
i=nb.Identidade(d,Cofre(d/"c",Cifra()));a=nb.Acesso(i.estado,i.salvar);v=a.propor();a.conferir(v);ok(nb.Identidade(d,Cofre(d/"c",Cifra())).par()["token"]==v and not (d/"pair-private.json").exists(),"token trocado é gravado dentro do cofre")
q=Cifra();q.quebrada=True
try:nb.Identidade(d,Cofre(d/"c",q));ok(False,"cofre fechado")
except RuntimeError as e:ok("RENOVAR_PAREAMENTO" in str(e) and (d/"server-key.pem").exists(),"cofre que não abre: explica e não apaga nada")
i=nb.Identidade(d,Cofre(d/"c",Cifra()));p2=i.par();i.abrir_cofre();conferir(d,None,p2,"--sem-cofre volta ao formato aberto sem reparear");conferir(d,Cifra(),p2,"e não se fecha de novo sozinho");ok((d/"pair-private.json").exists(),"o arquivo antigo está lá para uma ponte antiga")
d,p=pasta();conferir(d,q,p,"cofre com defeito: continua como antes, em arquivo");ok((d/"pair-private.json").exists(),"nada foi apagado")
class Queda(BaseException):pass
passos=0
for n in range(1,12): # energia que cai em cada gravação da migração
    d,p=pasta();cont=[0];g0,u0,c0=nb.gravar,Path.unlink,Cofre.guardar
    def conta(f):
        def w(*a,**k):
            cont[0]+=1
            if cont[0]==n:raise Queda()
            r=f(*a,**k)
            return r
        return w
    nb.gravar=conta(g0);Cofre.guardar=conta(c0);uu=conta(u0);Path.unlink=lambda s,*a,**k:uu(s,*a,**k) if s.name=="pair-private.json" else u0(s,*a,**k)
    try:nb.Identidade(d,Cofre(d/"c",Cifra())).garantir("127.0.0.40");caiu=False
    except Queda:caiu=True
    finally:nb.gravar,Path.unlink,Cofre.guardar=g0,u0,c0
    if not caiu:break
    passos+=1;i=nb.Identidade(d,Cofre(d/"c",Cifra()));i.garantir("127.0.0.40");i.tls()
    if i.nova or i.par()["token"]!=p["token"] or i.par()["spki"]!=p["spki"]:ok(False,"queda no passo "+str(n))
ok(passos>=3,"queda de energia em qualquer passo da migração ("+str(passos)+") não perde o pareamento")

# --- versões antigas, nas duas direções
base="84dd1ee";tem=subprocess.run(["git","-C",str(R),"cat-file","-e",base+":companion/nexus_pc.py"],capture_output=True).returncode==0
if not tem:print("PULADO versões antigas: o commit "+base+" não está neste clone")
else:
    velha=T/"velha";velha.mkdir()
    for n in ("nexus_bridge.py","nexus_pc.py","nexus_claude.py","nexus_contract.py"):(velha/n).write_bytes(subprocess.run(["git","-C",str(R),"show",base+":companion/"+n],check=True,capture_output=True).stdout)
    (velha/"s.py").write_text('''import sys,ssl,json,threading
from pathlib import Path
from http.server import ThreadingHTTPServer
import nexus_bridge as nb,nexus_pc as pc
ip,porta,d=sys.argv[1],int(sys.argv[2]),Path(sys.argv[3]);cp,kp,p,novo=pc.identity(ip,d);b=nb.Bridge(1,"","nvidia_nim/nvidia/nemotron-none",d,token=p["token"])
s=ThreadingHTTPServer((ip,porta),nb.handler(b));s.daemon_threads=True;x=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);x.load_cert_chain(cp,kp);s.socket=x.wrap_socket(s.socket,server_side=True,do_handshake_on_connect=False);print(json.dumps([p,novo]),flush=True);s.serve_forever()''')
    def ponte_velha(ip,p,d):
        j=subprocess.Popen([sys.executable,"-B",str(velha/"s.py"),ip,str(p),str(d)],stdout=subprocess.PIPE,text=True);par,novo=json.loads(j.stdout.readline());return j,par,novo
    d=Path(tempfile.mkdtemp(dir=T));p=porta();j,par,_=ponte_velha("127.0.0.50",p,d);t=Tablet({**par,"port":p});r=t.ola();ok(r["status"]==404 and r["par"]["servidor"]==1 and r["par"]["spki"],"aplicativo novo com ponte antiga: conecta e já aprende a chave",r);ok(t("girar")["girou"] is False and t.par()["token"]==par["token"],"e não tenta trocar o token");j.kill();j.wait()
    pc=PC("127.0.0.50",d,None,p);r=t.ola();ok(r["status"]==200 and not pc.id.nova and r["par"]["servidor"]==2,"o PC é atualizado depois: mesmo pareamento",r);pc.ip="127.0.0.51";ate(lambda:pc.g.atual==pc.ip);ok(t("procurar")["achou"]=="127.0.0.51","e a troca de endereço já funciona")
    def app_antigo(par):
        """As regras do aplicativo antigo: versão 1, certificado exato, token."""
        assert par["version"]==1 and re.fullmatch("[a-f0-9]{64}",par["fingerprint"]) and re.fullmatch("[A-Za-z0-9_-]{40,100}",par["token"]) and len(json.dumps(par,indent=2))<=4096
        x=ssl.create_default_context();x.check_hostname=False;x.verify_mode=ssl.CERT_NONE
        with socket.create_connection((pc.ip,pc.p)) as s,x.wrap_socket(s) as w:
            if nb.hashlib.sha256(w.getpeercert(True)).hexdigest()!=par["fingerprint"]:return "certificado"
        return cru(pc,token=par["token"])[0]
    ok(app_antigo(json.loads(nb.entregar(pc.id,d/"arq.json").read_text()))==200,"aplicativo antigo com ponte nova: o arquivo serve")
    pc.ip="127.0.0.50";ate(lambda:pc.g.atual==pc.ip);t("procurar");t("girar");pc.fechar();certo=pc.par();j,par,novo=ponte_velha("127.0.0.50",p,d);ok(not novo and par["token"]==certo["token"]==t.par()["token"] and t.ola()["status"]==404,"volta para a ponte antiga: mesmo pareamento, sem adb",(novo,));j.kill()
print("PASS conexão de ponta a ponta");os._exit(0)

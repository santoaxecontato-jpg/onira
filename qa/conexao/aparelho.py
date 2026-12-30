"""O BridgeClient do aplicativo, num Android de mentira (qa/conexao/fakes), falando com a ponte de verdade em endereços privados criados
só nesta máquina de teste (precisa de root em Linux; sem isso, é pulado). Cobre a cola: batimento, tela escondida, rede que some e volta,
procura, troca de token, Desvincular. NÃO é teste no Android."""
import fcntl,json,os,queue,socket,struct,subprocess,sys,tempfile,threading,time
from pathlib import Path
sys.dont_write_bytecode=True;R=Path(__file__).resolve().parents[2];sys.path.insert(0,str(R/"companion"));import nexus_bridge as nb
T=Path(tempfile.mkdtemp());J=R/"app/src/main/java/com/aiuniverse/nexus";EU="192.168.77.2";A="192.168.77.20";B="192.168.77.31"
s=socket.socket(socket.AF_INET,socket.SOCK_DGRAM)
try:
    for i,ip in enumerate((EU,A,B)):fcntl.ioctl(s,0x8916,struct.pack("16sH2s4s8s",("lo:%d"%(i+1)).encode(),socket.AF_INET,b"\0\0",socket.inet_aton(ip),b"\0"*8))
    socket.create_server((A,nb.PORT)).close()
except OSError as e:print("PULADO: esta máquina não deixa criar os endereços de teste ("+str(e)+")");sys.exit()
subprocess.run(["javac","-encoding","UTF-8","-nowarn","-d",str(T/"o"),*map(str,(R/"qa/conexao/fakes").rglob("*.java")),str(J/"BridgeClient.java"),*map(str,(J/"core").glob("*.java")),str(J/"AgentLogic.java")],check=True,stderr=subprocess.DEVNULL)
log=open(T/"erros.txt","w");j=subprocess.Popen(["java","-cp",str(T/"o"),"com.aiuniverse.nexus.Aparelho",EU],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=log,text=True,encoding="utf-8");tudo=[]
def ler():
    for l in j.stdout:
        t,v=l.rstrip("\n").split("\t",1);tudo.append((time.time(),t,json.loads(v) if v[:1]=="{" else v))
threading.Thread(target=ler,daemon=True).start()
def ok(c,m,x=""):
    if not c:print("FALHOU "+m,x,"\núltimos: "+"\n".join(map(str,tudo[-14:])),"\n"+(T/"erros.txt").read_text()[-3000:]);os._exit(1)
    print("PASS "+m)
def manda(c,v=None):n=len(tudo);j.stdin.write(c+("" if v is None else "\t"+(v if isinstance(v,str) else json.dumps(v)))+"\n");j.stdin.flush();return n
def chega(tipo,cond=lambda v:True,s=15,de=None):
    de=len(tudo) if de is None else de;fim=time.time()+s
    while time.time()<fim:
        for t,k,v in tudo[de:]:
            if k==tipo and cond(v):return v
        time.sleep(.03)
estado=lambda e,s=15,de=None:chega("bridge_link",lambda v:v["estado"]==e,s,de)
def guardado():return chega("guardado",de=manda("guardado"))
class PC:
    def __init__(self):self.root=T/"pc";self.ip=A;self.toques=[];self.feitos=[];self.abrir()
    def abrir(self):
        self.id=nb.Identidade(self.root,None);self.b=nb.Bridge(1,"","nvidia_nim/nvidia/nemotron-none",self.root);self.b.claude=self;self.g=nb.Guardiao(self.b,self.id,ip=lambda:self.ip,cada=.15,avisar=lambda x:None,arquivo=T/"par.json");self.g.passo();threading.Thread(target=self.g.rodar,daemon=True).start()
        f=self.b.acesso.conferir;self.b.acesso.conferir=lambda *a:self.toques.append(time.time()) or f(*a)
    def fechar(self):self.g.parar();time.sleep(.3)
    def handle(self,b):self.feitos.append(b);return {"ok":True,"mission":{"id":"1"},"missions":[]}
pc=PC();n=manda("verificar");ok(chega("bridge_link",de=n)["estado"]=="sem_par","sem par: diz isso, e não bate em ninguém")
n=manda("frente");n=manda("parear",{k:v for k,v in pc.id.par().items() if k!="spki"});t0=pc.id.estado["token"];ok(estado("conectado",de=n),"pareou com arquivo antigo e conectou");time.sleep(1.5);g=guardado();ok(g["spki"]==pc.id.estado["spki"] and pc.id.estado["token"]!=t0 and g["giro"]>0 and g["novo"]=="","aprendeu a chave e trocou o token sozinho",g);ok(t0 not in json.dumps(tudo) and pc.id.estado["token"] not in json.dumps(tudo) and all(A not in json.dumps(v) for _,k,v in tudo if k=="bridge_link"),"nem token nem endereço chegam à tela")
v=chega("claude",de=manda("claude",{"op":"start","text":"x"}));ok(v["ok"] and len(pc.feitos[-1]["rid"])>20,"pedido sem número ganha um",v)
pc.ip=B;time.sleep(1);n=manda("claude",{"op":"summary"});v=chega("claude",de=n);ok(v["offline"] and "Reconectando" in v["error"],"PC mudou de endereço: o pedido falha com o motivo",v);ok(estado("conectado",40,n) and guardado()["host"]==B,"e o tablet o reencontra sozinho");ok(chega("bridge_state",de=n),"as outras telas são avisadas")
n=len(tudo);pc.fechar()
for _ in range(6):manda("claude",{"op":"summary"});time.sleep(.5) # telas que insistem não podem adiar o batimento para sempre
ok(estado("interrompido",5,n),"janela fechada: serviço interrompido");n=len(tudo);pc.abrir();ok(estado("conectado",60,n),"janela reaberta: volta sozinho, sem tocar em nada")
n=manda("sem_rede");ok(estado("sem_rede",3,n),"sem Wi-Fi: rede indisponível na hora");time.sleep(1);q=len(pc.toques);time.sleep(3);ok(len(pc.toques)==q,"e nenhuma tentativa enquanto isso");t=time.time();n=manda("rede");ok(estado("conectado",5,n) and time.time()-t<3,"o Wi-Fi volta: reconecta em segundos")
manda("fundo");time.sleep(1);pc.fechar();n=len(tudo);time.sleep(4);ok(not chega("bridge_link",s=.1,de=n),"tela escondida: nenhum batimento");pc.abrir();q=len(pc.toques);n=manda("frente");ok(estado("conectado",6,n) or len(pc.toques)>q,"volta para a frente: confere na hora")
n=manda("fechar");manda("abrir");n=manda("frente");ok(estado("conectado",10,n),"aplicativo reaberto: mesmo pareamento")
pc.b.acesso.revogar();n=manda("claude",{"op":"summary"});v=chega("claude",de=n);ok(v.get("paired") is False and "Autenticação necessária" in v["error"] and "PAREAR_TABLET" in v["error"],"pareamento desfeito no PC: explica e diz o que fazer",v);q=len(pc.toques)
for _ in range(15):manda("claude",{"op":"summary"})
time.sleep(1.5);ok(len(pc.toques)-q<=1,"e as telas não ficam martelando o PC",len(pc.toques)-q);n=manda("parear",pc.id.par());ok(estado("conectado",de=n),"pareou de novo")
time.sleep(1.5);tk=pc.id.estado["token"];n=manda("esquecer");ok(estado("sem_par",de=n),"Desvincular");time.sleep(1.5);ok(pc.id.estado["token"]!=tk,"o PC deixa de aceitar este tablet");q=len(pc.toques);time.sleep(3);ok(len(pc.toques)==q,"e ninguém mais bate nele")
print("PASS aplicativo e ponte, com Android de mentira");os._exit(0)

"""Causas das quedas, uma a uma, na versão do programa do PC que você indicar.
  python3 qa/conexao/antes.py            confere a versão atual (tudo precisa estar resolvido)
  python3 qa/conexao/antes.py 84dd1ee    mostra os defeitos na versão antiga, tirada do git
Tudo em 127.0.0.x, com TLS de verdade e sem conta, rede externa ou custo."""
import datetime as dt,importlib,json,os,socket,ssl,subprocess,sys,tempfile,threading,time
from http.server import ThreadingHTTPServer
from pathlib import Path
sys.dont_write_bytecode=True;R=Path(__file__).resolve().parents[2];velha=sys.argv[1] if len(sys.argv)>1 else ""
pasta=R/"companion"
if velha:
    pasta=Path(tempfile.mkdtemp())
    for n in ("nexus_bridge.py","nexus_pc.py","nexus_claude.py","nexus_contract.py"):(pasta/n).write_bytes(subprocess.run(["git","-C",str(R),"show",velha+":companion/"+n],check=True,capture_output=True).stdout)
sys.path.insert(0,str(pasta));import nexus_bridge as nb,nexus_pc as pc,nexus_claude as nc
from cryptography import x509
from cryptography.hazmat.primitives import hashes,serialization
def chave(cp):return x509.load_pem_x509_certificate(Path(cp).read_bytes()).public_key().public_bytes(serialization.Encoding.DER,serialization.PublicFormat.SubjectPublicKeyInfo)
ruins=[]
def causa(nome,defeito,detalhe=""):print(("DEFEITO " if defeito else "ok      ")+nome+(" · "+detalhe if detalhe else ""));defeito and ruins.append(nome)
def tmp():return Path(tempfile.mkdtemp())

d=tmp();cp,_,a,_=pc.identity("192.168.0.10",d);k=chave(cp);cp,_,b,_=pc.identity("192.168.0.11",d)
causa("o endereço do PC muda e o pareamento é jogado fora",a["token"]!=b["token"] or chave(cp)!=k,"token "+("trocado" if a["token"]!=b["token"] else "mantido")+", chave "+("trocada" if chave(cp)!=k else "mantida"))

d=tmp();cp,kp,a,_=pc.identity("192.168.0.10",d);k=chave(cp) # um certificado que vence em 12 horas, assinado pela mesma chave
c=x509.load_pem_x509_certificate(Path(cp).read_bytes());senha=(getattr(nb,"Identidade",None) and nb.Identidade(d).estado.get("senha","") or "").encode() or None;priv=serialization.load_pem_private_key(Path(kp).read_bytes(),senha);n=dt.datetime.now(dt.timezone.utc)
v=x509.CertificateBuilder().subject_name(c.subject).issuer_name(c.issuer).public_key(c.public_key()).serial_number(1).not_valid_before(n-dt.timedelta(days=29)).not_valid_after(n+dt.timedelta(hours=12)).add_extension(c.extensions[0].value,False).sign(priv,hashes.SHA256());Path(cp).write_bytes(v.public_bytes(serialization.Encoding.PEM))
f=d/"pair-private.json";j=json.loads(f.read_text());j["fingerprint"]=v.fingerprint(hashes.SHA256()).hex();f.write_text(json.dumps(j))
cp,_,b,_=pc.identity("192.168.0.10",d);causa("falta 1 dia para o certificado vencer e o pareamento é jogado fora",a["token"]!=b["token"] or chave(cp)!=k)

def servir(modo):
    """O servidor montado do mesmo jeito que cada programa monta."""
    d=tmp();cp,kp,p,_=pc.identity("127.0.0.1",d);b=nb.Bridge(1,"","nvidia_nim/nvidia/nemotron-none",d,token=p["token"])
    if hasattr(nb,"Servidor"):s=nb.Servidor(("127.0.0.1",0),b,nb.Identidade(d).tls())
    else:
        s=ThreadingHTTPServer(("127.0.0.1",0),nb.handler(b));s.daemon_threads=True;x=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);x.load_cert_chain(cp,kp);s.socket=x.wrap_socket(s.socket,server_side=True,**({} if modo=="bridge" else {"do_handshake_on_connect":False}))
    threading.Thread(target=s.serve_forever,daemon=True).start();return s,p,b
def pedir(porta,token,espera=3,corpo=None):
    x=ssl.create_default_context();x.check_hostname=False;x.verify_mode=ssl.CERT_NONE
    with socket.create_connection(("127.0.0.1",porta),espera) as s,x.wrap_socket(s) as t:
        c=corpo or b"";t.sendall((("POST /claude" if corpo else "GET /dashboard")+" HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\nAuthorization: Bearer "+token+"\r\nContent-Length: "+str(len(c))+"\r\n\r\n").encode()+c);r=b""
        while True:
            b=t.recv(65536)
            if not b:break
            r+=b
        return r.split(b" ")[1].decode()
for modo in ("bridge","pc"):
    s,p,_=servir(modo);mudo=socket.create_connection(("127.0.0.1",s.server_port));time.sleep(.3)
    try:r=pedir(s.server_port,p["token"]);preso=r not in ("200","400")
    except OSError as e:preso=True;r=type(e).__name__
    causa("nexus_"+modo+".py: um cliente que conecta e fica mudo trava todos",preso,r);mudo.close()
s,p,_=servir("pc");muitos=[]
for _ in range(80):
    try:muitos.append(socket.create_connection(("127.0.0.1",s.server_port),2))
    except OSError:break
time.sleep(.6);linhas=threading.active_count();causa("conexões sem limite: cada curioso ganha uma linha de execução",linhas>60,str(linhas)+" linhas com 80 conexões mudas");[m.close() for m in muitos]
s,p,_=servir("pc");n=0
for _ in range(25):n+=pedir(s.server_port,"x"*43)=="401"
causa("tentativas de token sem limite",n==25,str(n)+" de 25 avaliadas")
s,p,_=servir("pc");s.handle_error=lambda *_:None
try:r=pedir(s.server_port,p["token"][:-1]+"é")
except (OSError,IndexError):r="sem resposta"
causa("token com letra acentuada derruba a conexão em vez de responder",r!="401",r)

# duas vezes o mesmo começo de missão, com a conta demorando para responder
hub=nc.ClaudeHub(tmp(),exe="x");hub.parallel=0;hub.account=lambda force=False:time.sleep(.4) or {"ok":True,"plan":"","error":""};proj=tmp();hub.add_project("Loja",str(proj))
s,p,b=servir("pc");b.claude=hub;corpo=json.dumps({"op":"start","project":"Loja","text":"faça","rid":"t-repetido-1"}).encode();l=[threading.Thread(target=lambda:pedir(s.server_port,p["token"],8,corpo)) for _ in range(2)];[x.start() for x in l];[x.join() for x in l]
causa("o mesmo pedido, repetido enquanto o primeiro ainda começa, vira duas missões",len(hub.missions)!=1,str(len(hub.missions))+" missões")
causa("endereço ou certificado que mudam com a janela aberta não são percebidos",not hasattr(nb,"Guardiao"))
print("\n"+(str(len(ruins))+" defeitos nesta versão" if ruins else "nenhuma das causas acontece nesta versão"));os._exit(1 if ruins and not velha else 0)

#!/usr/bin/env python3
"""NEXUS on the PC: keeps the paired, encrypted connection open so the tablet can use Claude Code with the owner's plan."""
import datetime as dt, json, re, ssl, sys
from pathlib import Path
from http.server import ThreadingHTTPServer
import nexus_bridge as nb
from nexus_claude import ClaudeHub

def ask(q,default=""):
    try:return input(q).strip() or default
    except EOFError:return default
def pick_folder():
    try:
        import tkinter as tk
        from tkinter import filedialog
        w=tk.Tk();w.withdraw();w.attributes("-topmost",True);p=filedialog.askdirectory(title="Escolha a pasta do projeto");w.destroy();return p
    except Exception:return ask("Arraste a pasta do projeto para esta janela e aperte Enter: ").strip('" ')
def register(hub):
    while True:
        rows=hub.projects();print("\nProjetos que o tablet pode usar:")
        for p in rows:print("  - "+p["name"]+"   ("+p["path"]+")")
        if not rows:print("  (nenhum ainda)")
        name=ask("\nNome de um projeto novo, ex.: Parverso (Enter para terminar): ")
        if not name:return
        print("Escolha a pasta na janela que abriu (ela pode aparecer atrás desta).");path=pick_folder()
        if not path:
            novo=Path.home()/"Documents"/"Projetos NEXUS"/name.strip()
            if ask("Nenhuma pasta escolhida. Criar uma pasta nova em "+str(novo)+"? Digite S: ").upper()!="S":continue
            novo.mkdir(parents=True,exist_ok=True);path=str(novo)
        notes=ask("Algo que o Claude deve sempre saber sobre este projeto? (Enter para pular; não escreva senhas nem dados de clientes): ")
        try:hub.add_project(name,path,notes=notes);print("Cadastrado.")
        except ValueError as e:print("Não deu: "+str(e))

def identity(ip,root):
    """Reuses the pairing the tablet already has while the address and certificate are still valid."""
    f=root/"pair-private.json";cp=root/"server-cert.pem";kp=root/"server-key.pem"
    try:
        from cryptography import x509
        from cryptography.hazmat.primitives import hashes
        old=json.loads(f.read_text("utf-8"));c=x509.load_pem_x509_certificate(cp.read_bytes());exp=getattr(c,"not_valid_after_utc",None) or c.not_valid_after.replace(tzinfo=dt.timezone.utc)
        if old["host"]==ip and old["fingerprint"]==c.fingerprint(hashes.SHA256()).hex() and exp>dt.datetime.now(dt.timezone.utc)+dt.timedelta(days=1) and re.fullmatch(r"[A-Za-z0-9_-]{40,100}",old["token"]) and kp.is_file():return cp,kp,old,False
    except ImportError:raise RuntimeError("Falta um componente gratuito. Rode: py -3 -m pip install cryptography")
    except Exception:pass
    import secrets
    cp,kp,fp=nb.certificate(ip,root);pair={"version":1,"host":ip,"port":nb.PORT,"fingerprint":fp,"token":secrets.token_urlsafe(32)};f.write_text(json.dumps(pair),"utf-8");return cp,kp,pair,True

def main():
    print("\nNEXUS no PC | Claude Code com a sua assinatura\n");nb.ROOT.mkdir(parents=True,exist_ok=True)
    hub=ClaudeHub(nb.ROOT);a=hub.account(True)
    if a["ok"]:print("Conta Claude: conectada"+(" (plano "+a["plan"]+")" if a["plan"] else "")+". Nenhuma chave de API será usada.")
    else:print("ATENÇÃO: "+a["error"])
    if "--projetos" in sys.argv:
        register(hub);print("\nProjetos salvos. Se a janela principal do NEXUS já está aberta, não precisa reiniciar: o tablet já enxerga.");return
    if not hub.projects():
        register(hub)
        if not hub.projects():print("\nATENÇÃO: nenhum projeto cadastrado. O tablet só consegue usar o Claude depois que você cadastrar pelo menos uma pasta (PROJETOS_NEXUS_PC.cmd).")
    ip=nb.local_ip()
    if not nb.private(ip):raise RuntimeError("Este PC não está em uma rede Wi-Fi ou cabo de casa.")
    cp,kp,pair,new=identity(ip,nb.ROOT);b=nb.Bridge(8082,"","nvidia_nim/nvidia/nemotron-none",token=pair["token"]);b.claude=hub
    try:server=ThreadingHTTPServer((ip,nb.PORT),nb.handler(b))
    except OSError:raise RuntimeError("A porta já está em uso: feche a outra janela da ponte do NEXUS e abra de novo.")
    server.daemon_threads=True;ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);ctx.minimum_version=ssl.TLSVersion.TLSv1_2;ctx.load_cert_chain(cp,kp);server.socket=ctx.wrap_socket(server.socket,server_side=True,do_handshake_on_connect=False)
    if new:
        f=Path(__file__).resolve().parent/"NEXUS_PAREAMENTO.json";f.write_text(json.dumps(pair,indent=2),"utf-8")
        print("\nPRIMEIRA VEZ (ou o endereço do PC mudou): o tablet precisa ser pareado. Rode PAREAR_TABLET.cmd nesta mesma pasta.")
    print("\nPronto em https://"+ip+":"+str(nb.PORT)+". Deixe esta janela aberta (pode minimizar).\nPara cadastrar mais projetos, feche e abra PROJETOS_NEXUS_PC.cmd. Para desligar, feche a janela.")
    try:server.serve_forever()
    except KeyboardInterrupt:pass
if __name__=="__main__":
    try:main()
    except Exception as e:print("\nERRO: "+str(e)[:300]);sys.exit(1)

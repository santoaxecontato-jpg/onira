#!/usr/bin/env python3
"""NEXUS on the PC: keeps the paired, encrypted connection open so the tablet can use Claude Code with the owner's plan."""
import sys, time
from pathlib import Path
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

def identity(ip,root,cofre="auto"):
    """A chave e o token ficam; só o certificado acompanha o endereço e a validade."""
    i=nb.Identidade(root,cofre);cp,kp=i.garantir(ip);return cp,kp,i.par(),i.nova
def opcoes():
    """Tarefas rápidas que não abrem a ponte. Devolve True quando já terminou."""
    if "--arquivo" in sys.argv:
        i=nb.Identidade()
        if not i.estado:raise RuntimeError("Abra primeiro ABRIR_NEXUS_PC.cmd e espere aparecer \"Pronto\".")
        print("Arquivo de pareamento criado: "+str(nb.entregar(i)));return True
    if "--sem-cofre" in sys.argv:
        ip=nb.local_ip()
        if nb.private(ip):nb.livre(ip)
        nb.Identidade().abrir_cofre();print("Conexão guardada no formato antigo, sem a proteção do Windows. O pareamento continua valendo.");return True
    return False

def main():
    print("\nNEXUS no PC | Claude Code com a sua assinatura\n");nb.ROOT.mkdir(parents=True,exist_ok=True)
    if opcoes():return
    sozinho="--auto" in sys.argv # aberto pelo Windows: ninguém na frente para responder perguntas
    hub=ClaudeHub(nb.ROOT);a=hub.account(True)
    if a["ok"]:print("Conta Claude: conectada"+(" (plano "+a["plan"]+")" if a["plan"] else "")+". Nenhuma chave de API será usada.")
    else:print("ATENÇÃO: "+a["error"])
    if "--projetos" in sys.argv:
        register(hub);print("\nProjetos salvos. Se a janela principal do NEXUS já está aberta, não precisa reiniciar: o tablet já enxerga.");return
    if not hub.projects():
        if not sozinho:register(hub)
        if not hub.projects():print("\nATENÇÃO: nenhum projeto cadastrado. O tablet só consegue usar o Claude depois que você cadastrar pelo menos uma pasta (PROJETOS_NEXUS_PC.cmd).")
    ip=nb.local_ip()
    if not nb.private(ip):print("\nAinda sem rede Wi-Fi ou cabo de casa. Espero ela aparecer; pode deixar aberto.")
    while not nb.private(ip):time.sleep(5);ip=nb.local_ip()
    if "--rotate" in sys.argv:nb.livre(ip);nb.revogar_tudo();print("Pareamento anterior revogado: chave e token antigos não valem mais.")
    ident=nb.Identidade();b=nb.Bridge(8082,"","nvidia_nim/nvidia/nemotron-none");b.claude=hub;g=nb.Guardiao(b,ident)
    g.comecar(ip)
    if ident.nova:
        nb.entregar(ident);print("\nPRIMEIRA VEZ: o tablet precisa ser pareado. Rode PAREAR_TABLET.cmd nesta mesma pasta.")
    elif ident.trocou and not ident.estado.get("tablet"):print("\nO certificado mudou. Se o tablet não reconectar, rode PAREAR_TABLET.cmd (só desta vez).")
    print("Chave e token: "+("protegidos pela sua conta do Windows." if ident.protegida else "guardados na sua pasta de usuário."))
    print("\nPronto em https://"+ip+":"+str(nb.PORT)+". Deixe esta janela aberta (pode minimizar).\nPara cadastrar mais projetos, feche e abra PROJETOS_NEXUS_PC.cmd. Para desligar, feche a janela.")
    try:g.rodar()
    except KeyboardInterrupt:pass
    finally:g.parar()
if __name__=="__main__":
    try:main()
    except Exception as e:print("\nERRO: "+str(e)[:300]);sys.exit(1)

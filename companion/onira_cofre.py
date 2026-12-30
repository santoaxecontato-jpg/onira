"""Cofre da ONIRA no Windows: cada segredo é cifrado pelo próprio Windows (DPAPI) e só abre na conta de quem o guardou.
Protege contra cópia do arquivo, backup, sincronização e outro usuário do PC. Não protege contra um programa malicioso que já
rode na mesma conta: nenhum cofre local protege. Fora do Windows não existe modo sem cifra: o cofre simplesmente não abre."""
import base64, contextlib, json, os, re, time, uuid
from pathlib import Path

class CofreIndisponivel(RuntimeError):pass

class Dpapi:
    """CryptProtectData, escopo do usuário, sem janela. `finalidade` impede abrir um segredo no lugar de outro."""
    def __init__(self):
        if os.name!="nt":raise CofreIndisponivel("O cofre usa a proteção do Windows e só funciona no computador.")
        import ctypes
        from ctypes import wintypes
        class Blob(ctypes.Structure):_fields_=[("n",wintypes.DWORD),("p",ctypes.POINTER(ctypes.c_char))]
        self.c=ctypes;self.Blob=Blob;self.crypt=ctypes.WinDLL("crypt32",use_last_error=True);self.k=ctypes.WinDLL("kernel32",use_last_error=True)
        ptr=ctypes.POINTER(Blob)
        self.crypt.CryptProtectData.argtypes=[ptr,wintypes.LPCWSTR,ptr,ctypes.c_void_p,ctypes.c_void_p,wintypes.DWORD,ptr];self.crypt.CryptProtectData.restype=wintypes.BOOL
        self.crypt.CryptUnprotectData.argtypes=[ptr,ctypes.c_void_p,ptr,ctypes.c_void_p,ctypes.c_void_p,wintypes.DWORD,ptr];self.crypt.CryptUnprotectData.restype=wintypes.BOOL
        self.k.LocalFree.argtypes=[ctypes.c_void_p];self.k.LocalFree.restype=ctypes.c_void_p
    def _run(self,fn,data,finalidade):
        c=self.c;a=c.create_string_buffer(data,len(data));e=finalidade.encode();b=c.create_string_buffer(e,len(e));out=self.Blob()
        ia=self.Blob(len(data),c.cast(a,c.POINTER(c.c_char)));ie=self.Blob(len(e),c.cast(b,c.POINTER(c.c_char)))
        if not fn(c.byref(ia),None,c.byref(ie),None,None,1,c.byref(out)):raise CofreIndisponivel("O Windows não abriu o cofre (código "+str(c.get_last_error())+").")
        try:return c.string_at(out.p,out.n)
        finally:self.k.LocalFree(out.p)
    def fechar(self,data,finalidade):return self._run(self.crypt.CryptProtectData,data,finalidade)
    def abrir(self,data,finalidade):return self._run(self.crypt.CryptUnprotectData,data,finalidade)

def gravar(path,data):
    """Troca o arquivo inteiro de uma vez: uma queda de energia deixa o antigo ou o novo, nunca metade."""
    path=Path(path);tmp=path.with_name("."+path.name+"."+uuid.uuid4().hex+".tmp")
    try:
        with open(os.open(tmp,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600),"wb") as f:f.write(data);f.flush();os.fsync(f.fileno())
        for i in range(40):
            try:os.replace(tmp,path);return
            except PermissionError:
                if i==39:raise
                time.sleep(.05)
    finally:
        with contextlib.suppress(OSError):tmp.unlink()

@contextlib.contextmanager
def trava(path,espera=30):
    """Uma renovação por vez, mesmo com duas janelas da ponte abertas."""
    f=open(path,"a+b");fim=time.monotonic()+espera
    try:
        while True:
            try:
                if os.name=="nt":
                    import msvcrt
                    f.seek(0);msvcrt.locking(f.fileno(),msvcrt.LK_NBLCK,1)
                else:
                    import fcntl
                    fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB)
                break
            except OSError:
                if time.monotonic()>fim:raise CofreIndisponivel("O cofre está em uso por outra janela.")
                time.sleep(.05)
        try:yield
        finally:
            if os.name=="nt":
                import msvcrt
                f.seek(0);msvcrt.locking(f.fileno(),msvcrt.LK_UNLCK,1)
    finally:f.close()

class Cofre:
    def __init__(self,pasta,cifra=None):
        self.pasta=Path(pasta);self.pasta.mkdir(parents=True,exist_ok=True,mode=0o700);self.cifra=cifra or Dpapi()
    def _arq(self,nome):
        if not re.fullmatch(r"[a-z0-9_-]{1,60}",nome):raise ValueError("Nome de segredo inválido")
        return self.pasta/(nome+".cofre")
    def guardar(self,nome,valor):
        dados=self.cifra.fechar(json.dumps(valor,ensure_ascii=False).encode(),"ONIRA:"+nome);gravar(self._arq(nome),b"ONIRA1\n"+base64.b64encode(dados))
    def ler(self,nome):
        try:bruto=self._arq(nome).read_bytes()
        except FileNotFoundError:return None
        if not bruto.startswith(b"ONIRA1\n"):raise CofreIndisponivel("Arquivo do cofre não reconhecido.")
        return json.loads(self.cifra.abrir(base64.b64decode(bruto[7:]),"ONIRA:"+nome))
    def apagar(self,nome):
        with contextlib.suppress(FileNotFoundError):self._arq(nome).unlink()
    def trava(self,nome,espera=30):self._arq(nome);return trava(self.pasta/(nome+".trava"),espera)

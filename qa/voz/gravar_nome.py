"""Gera app/src/androidTest/assets/nome.wav: uma chamada "Fom, abre a agenda" que o detector de Wake.java ouve. Voz sintética (Piper)."""
import re,json,os,wave,subprocess,urllib.request,base64
import numpy as np,vosk
from piper import PiperVoice,SynthesisConfig
np.random.seed(5);H='https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/'
def get(u,f):
    if not os.path.exists(f):urllib.request.urlretrieve(u,f)
get('https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip','v.zip');subprocess.run('unzip -q -o v.zip',shell=True);vosk.SetLogLevel(-1);vm=vosk.Model('vosk-model-small-pt-0.3')
src=open('app/src/main/java/com/aiuniverse/nexus/Wake.java',encoding='utf8').read();f=lambda k:re.search(k+r' = "([^"]+)"',src).group(1).split();N=re.findall(r'"(\w+)"',re.search(r'NAMES = \{([^}]*)\}',src).group(1))
G=json.dumps(N+list(dict.fromkeys(f('REST')+f('CLOSE')))+['[unk]'],ensure_ascii=False)
def fire(b):
    r=vosk.KaldiRecognizer(vm,16000,G);h=0
    for i in range(0,len(b)-959,960):
        e=r.AcceptWaveform(b[i:i+960]);t=json.loads(r.Result() if e else r.PartialResult()).get('text' if e else 'partial','')
        if any(f' {n} ' in f' {t} ' for n in N):
            h+=1
            if h>=3 or e:return True
        else:h=0
    return False
best=None
for voz in ('faber','cadu','jeff'):
    n=f'pt_BR-{voz}-medium.onnx'
    for x in (n,n+'.json'):get(H+f'{voz}/medium/{x}',x)
    v=PiperVoice.load(n)
    for frase in ('Fom, abre a agenda.','Ei, Fom.','Ofom, abre a agenda.'):
        for s in (.9,1.0,1.1):
            w=wave.open('t.wav','wb');v.synthesize_wav(frase,w,syn_config=SynthesisConfig(length_scale=s));w.close();w=wave.open('t.wav');x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32);k=int(len(x)*16000/w.getframerate());x=np.interp(np.linspace(0,len(x)-1,k),np.arange(len(x)),x);x=np.concatenate([np.zeros(6400),x,np.zeros(9600)])+np.random.randn(k+16000)*20
            b=np.clip(x,-32768,32767).astype('<i2').tobytes();y=fire(b);print('TESTE',voz,frase,s,y,flush=True)
            if y and frase.startswith('Fom') and (best is None or len(b)<len(best)):best=b
with open('app/src/androidTest/assets/outra.wav','rb') as g:print('OUTRA',fire(g.read()[44:]))
w=wave.open('nome.wav','wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(16000);w.writeframes(best);w.close()
s=base64.b64encode(open('nome.wav','rb').read()).decode()
for i in range(0,len(s),4000):print('WAV64 '+s[i:i+4000])

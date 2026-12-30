"""Grava a amostra usada no teste do Android (nome.wav): uma chamada que o detector, com a gramática exata de Wake.java, ouve; e confere que outra.wav não dispara."""
import json,os,re,subprocess,urllib.request,wave
import numpy as np
def get(u,f):
    if not os.path.exists(f):urllib.request.urlretrieve(u,f)
get('https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip','v.zip');subprocess.run('unzip -q -o v.zip',shell=True)
P='https://huggingface.co/rhasspy/piper-voices/resolve/main/pt/pt_BR/faber/medium/pt_BR-faber-medium.onnx';get(P,'f.onnx');get(P+'.json','f.onnx.json')
import vosk;from piper import PiperVoice;vosk.SetLogLevel(-1);vm=vosk.Model('vosk-model-small-pt-0.3');v=PiperVoice.load('f.onnx')
src=open('app/src/main/java/com/aiuniverse/nexus/Wake.java',encoding='utf8').read();pega=lambda n:re.search(n+r' = "([^"]+)"',src).group(1).split();N=re.findall(r'"(\w+)"',re.search(r'NAMES = \{([^}]+)\}',src).group(1))
g=json.dumps(N+list(dict.fromkeys(pega('REST')+pega('CLOSE')))+['[unk]'],ensure_ascii=False);print('NOMES',N)
def fire(b):
    r=vosk.KaldiRecognizer(vm,16000,g);h=0
    for i in range(0,len(b),960):
        e=r.AcceptWaveform(b[i:i+960]);t=json.loads(r.Result() if e else r.PartialResult())['text' if e else 'partial']
        if any(f' {n} ' in f' {t} ' for n in N):
            h+=1
            if h>=3 or e:return True
        else:h=0
    return False
A='app/src/androidTest/assets/';w=wave.open(A+'outra.wav');print('OUTRA dispara:',fire(w.readframes(w.getnframes())))
for t in ('Ôni, abre a agenda.','Ôni, que horas são?','Ôni, relatório do dia.'):
    w=wave.open('t.wav','wb');v.synthesize_wav(t,w);w.close();w=wave.open('t.wav');x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(float);n=int(len(x)*16000/w.getframerate());x=np.interp(np.linspace(0,len(x)-1,n),np.arange(len(x)),x);b=np.concatenate([np.zeros(8000),x,np.zeros(8000)]).astype(np.int16).tobytes()
    ok=fire(b);print('AMOSTRA',t,ok)
    if ok:
        o=wave.open(A+'nome.wav','wb');o.setnchannels(1);o.setsampwidth(2);o.setframerate(16000);o.writeframes(b);o.close();break

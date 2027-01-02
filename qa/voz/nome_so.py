"""O nome dito sozinho ("Fom."): qual gramática pequena separa de outras palavras curtas ditas sozinhas. Só vozes sintéticas."""
import json,os,subprocess,urllib.request,wave,random,collections,itertools
import numpy as np
random.seed(5);np.random.seed(5);H='https://huggingface.co/'
def get(u,f):
    if not os.path.exists(f):urllib.request.urlretrieve(u,f)
def rd(f):
    w=wave.open(f);x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
    if w.getframerate()!=16000:n=int(len(x)*16000/w.getframerate());x=np.interp(np.linspace(0,len(x)-1,n),np.arange(len(x)),x)
    return x
get('https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip','v.zip');subprocess.run('unzip -q -o v.zip',shell=True)
import vosk;vosk.SetLogLevel(-1);vm=vosk.Model('vosk-model-small-pt-0.3')
from piper import PiperVoice,SynthesisConfig
V=[]
for n in ('faber/medium/pt_BR-faber-medium','cadu/medium/pt_BR-cadu-medium','jeff/medium/pt_BR-jeff-medium','edresen/low/pt_BR-edresen-low'):
    p=n.split('/')[-1]
    try:get(H+f'rhasspy/piper-voices/resolve/main/pt/pt_BR/{n}.onnx',p+'.onnx');get(H+f'rhasspy/piper-voices/resolve/main/pt/pt_BR/{n}.onnx.json',p+'.onnx.json');V.append(PiperVoice.load(p+'.onnx'))
    except Exception as e:print('sem voz',n,e)
def tts(t,v,s):
    w=wave.open('t.wav','wb');v.synthesize_wav(t,w,syn_config=SynthesisConfig(length_scale=s));w.close();return rd('t.wav')
def pad(x):
    x=np.concatenate([np.zeros(6000),x*random.uniform(.25,.9),np.zeros(11500)]);return x+np.random.randn(len(x))*random.choice([.0008,.003])
YES=['Fom.','Fom!','Fom?','Fóm.','Fôm.','Fon.','Ofom.','Ó Fom.','Ei, Fom.','Oi, Fom.']
NO=['Bom.','Som.','Tom.','Com.','Foi.','Não.','Sim.','Oi.','Tá.','Ok.','Homem.','Quem?','Bem.','Um.','Fone.','Fome.','Fim.','Vou.','Sou.','Pão.','Fala.','Fogo.','Foto.','Hum.','Dom.','Nome.','Pronto.','Certo.','Isso.','Boa.','Vamos.','Ontem.','Onde?','Hoje.','Mãe.','Amor.','Gente.','Calma.','Olha.','Espera.']

os.makedirs('w',exist_ok=True)
def wav(f,x):
    w=wave.open(f,'wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(16000);w.writeframes((np.clip(x,-1,1)*32767).astype(np.int16).tobytes());w.close()
for vi,v in enumerate(V):
    for i in range(24):wav(f'w/s_{vi}_{i}.wav',pad(tts(['Fom.','Fom!','Fom?','Fom.'][i%4],v,random.uniform(.85,1.4))))
    for t in NO:
        for k in range(3):wav(f'w/n_{vi}_{t.strip("?!.")}_{k}.wav',pad(tts(t,v,random.uniform(.85,1.4))))
subprocess.run('javac -d o qa/voz/VozNome.java qa/voz/NomeVoz.java && java -cp o com.aiuniverse.nexus.NomeVoz',shell=True,check=True)

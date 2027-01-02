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
yes=[(t,pad(tts(t,v,s))) for t in YES for v in V for s in (.9,1.1,1.35)];no=[(t,pad(tts(t,v,s))) for t in NO for v in V for s in (.95,1.2)]
print('sozinho',len(yes),'outras',len(no),flush=True)
B=lambda x:(np.clip(x,-1,1)*32767).astype(np.int16).tobytes()
def hear(x,g=None):
    r=vosk.KaldiRecognizer(vm,16000,g) if g else vosk.KaldiRecognizer(vm,16000);r.SetWords(True);b=B(x)
    o=[]
    for i in range(0,len(b),1920):
        if r.AcceptWaveform(b[i:i+1920]):o+=json.loads(r.Result()).get('result',[])
    o+=json.loads(r.FinalResult()).get('result',[]);return [(w['word'],round(w['conf'],2)) for w in o]
by=collections.defaultdict(collections.Counter)
for t,x in yes:by[t][' '.join(w for w,_ in hear(x))]+=1
for t,c in by.items():print('ABERTO',t,c.most_common(8),flush=True)
OTHER='bom som tom com foi não sim oi tá ok homem quem bem um fone fim vou sou pão fala fogo foto hum dom nome pronto certo isso boa vamos ontem onde hoje mãe amor gente calma olha espera é a o e que já vai ai ei lá'.split()
F='fon fome vom von fã fons fun fum phon foam fonte fó fo fora força fomos vão font fones'.split();F=[w for w in F if vm.vosk_model_find_word(w)>=0];print('FORMAS',F)
for names in (['fon'],['fon','fome'],['fon','fome','fã'],['fon','fome','vão'],['fon','fome','fã','vão','fomos','fonte'],F):
    names=[n for n in names if n in F]
    for rot,rest in (('pequena',OTHER),('sem parecidas',[w for w in OTHER if w not in('bom','som','tom','dom','com')])):
        g=json.dumps(names+[w for w in rest if vm.vosk_model_find_word(w)>=0 and w not in names]+['[unk]'],ensure_ascii=False)
        a=[(t,hear(x,g)) for t,x in yes];b=[(t,hear(x,g)) for t,x in no]
        for c in (0,.5,.7,.9):
            k=lambda h:any(w in names and p>=c for w,p in h) and len([w for w,_ in h if w!='[unk]'])<=2
            bad=collections.Counter(t for t,h in b if k(h));print(names,rot,'conf',c,'ouviu',sum(k(h) for _,h in a),'/',len(a),'| perdeu',collections.Counter(t for t,h in a if not k(h)).most_common(4),'| falsos',sum(bad.values()),'/',len(b),bad.most_common(7),flush=True)

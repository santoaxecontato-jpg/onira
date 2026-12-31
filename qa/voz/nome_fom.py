"""Laboratório do nome: quais palavras do Vosk pequeno ouvem "ONI", quantas chamadas pega e quantos alarmes falsos dá.
Vozes reais: FLEURS (CC BY 4.0). Vozes sintéticas: Piper. Mesma regra de Wake.java: quadros de 30 ms, três parciais seguidas ou o fim da frase."""
import json,os,re,subprocess,tarfile,urllib.request,wave,random,collections
import numpy as np
random.seed(11);np.random.seed(11);H='https://huggingface.co/'
def get(u,f):
    if not os.path.exists(f):urllib.request.urlretrieve(u,f)
    return f
def rd(f):
    w=wave.open(f);x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768;x=x.reshape(-1,w.getnchannels())[:,0]
    if w.getframerate()!=16000:n=int(len(x)*16000/w.getframerate());x=np.interp(np.linspace(0,len(x)-1,n),np.arange(len(x)),x)
    return x
get('https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip','v.zip');subprocess.run('unzip -q -o v.zip',shell=True);M='vosk-model-small-pt-0.3'
print(subprocess.run(f"find {M} -type f",shell=True,capture_output=True,text=True).stdout)
import vosk;vosk.SetLogLevel(-1);vm=vosk.Model(M)
CAND='fom fon fone fones fome fomos foi fã fãs fonte fundo fundos som bom com tom dom nom pom vom von vão font forma foto fogo fora afã ofo ofó refém fam fan fum funk fónix phone ofon off omni home oi ei olá ok'.split()
print('NO VOCABULARIO:',[w for w in CAND if '+' not in w and vm.vosk_model_find_word(w)>=0],flush=True)
from piper import PiperVoice
from piper import SynthesisConfig
V=[]
for n in ('faber/medium/pt_BR-faber-medium','cadu/medium/pt_BR-cadu-medium','jeff/medium/pt_BR-jeff-medium','edresen/low/pt_BR-edresen-low'):
    p=n.split('/')[-1]
    try:get(H+f'rhasspy/piper-voices/resolve/main/pt/pt_BR/{n}.onnx',p+'.onnx');get(H+f'rhasspy/piper-voices/resolve/main/pt/pt_BR/{n}.onnx.json',p+'.onnx.json');V.append(PiperVoice.load(p+'.onnx'))
    except Exception as e:print('sem voz',n,e)
def tts(t,v,s=1.0):
    w=wave.open('t.wav','wb');v.synthesize_wav(t,w,syn_config=SynthesisConfig(length_scale=s));w.close();return rd('t.wav')
def pad(x):x=np.concatenate([np.zeros(8000),x,np.zeros(8000)]);return x+np.random.randn(len(x))*.0008
CALLS=['Fom.','Fom, abre a agenda.','Fom, que horas são?','Ei, Fom.','Fom, relatório do dia.','Oi, Fom, dicas de melhorias.','Ei, Fom, me conta as novidades.','Ofom.','Ofom, abre a agenda.','Ofom, que horas são?','Ok, Ofom.','Ofom, relatório do dia.']
calls=[(CALLS[i%len(CALLS)],pad(tts(CALLS[i%len(CALLS)],V[(i//len(CALLS))%len(V)],random.uniform(.85,1.15)))) for i in range(144)]
get(H+'datasets/google/fleurs/resolve/main/data/pt_br/test.tsv','fl.tsv');get(H+'datasets/google/fleurs/resolve/main/data/pt_br/audio/test.tar.gz','fl.tgz')
rows=[l.rstrip('\n').split('\t') for l in open('fl.tsv',encoding='utf8')];random.shuffle(rows);want={r[1] for r in rows[:70]};other=[]
with tarfile.open('fl.tgz') as t:
    for m in t:
        if os.path.basename(m.name) in want:
            open('ti','wb').write(t.extractfile(m).read());subprocess.run(['ffmpeg','-y','-loglevel','error','-i','ti','-ar','16000','-ac','1','to.wav'],check=True);other.append(('real',pad(rd('to.wav'))))
NEAR=['Estou com fome, vamos almoçar.','Meu fone de ouvido quebrou.','O som está muito bom.','Ele foi com o irmão.','A fonte da praça secou.','Qual o tom dessa música?','Bom dia, tudo bem com você?','No fundo eu gosto.','Fomos ao mercado ontem.','A foto ficou boa.','Quero uma guia de Oxum e uma de Iemanjá.','O funk tocou a noite toda.']
for i in range(48):other.append((NEAR[i%12],pad(tts(NEAR[i%12],V[(i//12)%len(V)],random.uniform(.85,1.15)))))
sec=sum(len(x) for _,x in other)/16000;print('chamadas',len(calls),'outras',len(other),round(sec/60,1),'min',flush=True)
# o que o modelo aberto escreve
free=collections.Counter()
for t,x in calls:
    r=vosk.KaldiRecognizer(vm,16000);r.AcceptWaveform((np.clip(x,-1,1)*32767).astype(np.int16).tobytes());free[json.loads(r.FinalResult())['text'][:26]]+=1
print('ABERTO:',free.most_common(45),flush=True)
src=open('app/src/main/java/com/aiuniverse/nexus/Wake.java',encoding='utf8').read();REST=re.search(r'REST = "([^"]+)"',src).group(1).split()
APOIO='ônibus onde ontem hoje homem homens onça tony toni rony sony johnny ione tome some como nome fome uni une unir único a+minha mini menino ele ali aqui daí oi olá ou ok ano ani anne bom som tom com dono sono cone fone'.split()
V2=None
def fire(a):
    x,names,g,need=a
    r=vosk.KaldiRecognizer(vm,16000,g);b=(np.clip(x,-1,1)*32767).astype(np.int16).tobytes();h=0
    for i in range(0,len(b),1920):
        e=r.AcceptWaveform(b[i:i+1920]);t=json.loads(r.Result() if e else r.PartialResult()).get('text' if e else 'partial','')
        if any(f' {n} ' in f' {t} ' for n in names):
            h+=2
            if h>=need or e:return True
        else:h=0
    return any(f' {n} ' in ' '+json.loads(r.FinalResult())['text']+' ' for n in names)
import multiprocessing as mp
del V
pool=mp.get_context('fork').Pool(os.cpu_count())
def test(names,rest,need=3):
    names=[n for n in names if vm.vosk_model_find_word(n)>=0]
    if not names:return
    g=json.dumps(names+[w for w in dict.fromkeys(rest) if w not in names and vm.vosk_model_find_word(w)>=0]+['[unk]'],ensure_ascii=False)
    ok=pool.map(fire,[(x,names,g,need) for _,x in calls]);bad=pool.map(fire,[(x,names,g,need) for _,x in other]);bad=[t for (t,_),z in zip(other,bad) if z]
    miss=collections.Counter(t for (t,_),o in zip(calls,ok) if not o)
    print('NOMES',names,'apoio',len(rest),'n',need,'-> ouviu',sum(ok),'/',len(ok),'| falsos',len(bad),'/',len(other),collections.Counter(bad).most_common(8),'| perdeu',miss.most_common(5),flush=True)
def wav(f,x):
    w=wave.open(f,'wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(16000);w.writeframes((np.clip(x,-1,1)*32767).astype(np.int16).tobytes());w.close()
A=[w for w in APOIO]+'foi fomos fonte fundo forma foto fogo fora vão funk'.split()
# o que o modelo aberto escreve, por tipo de chamada
by=collections.defaultdict(collections.Counter)
for t,x in calls:
    r=vosk.KaldiRecognizer(vm,16000);r.AcceptWaveform((np.clip(x,-1,1)*32767).astype(np.int16).tobytes());by[t][json.loads(r.FinalResult())['text'][:30]]+=1
for t,c in by.items():print('ESCREVE',t,c.most_common(6),flush=True)
SEM=lambda *w:[x for x in REST+A if x not in w]
for rot,names,rest in (('fon, apoio cheio',['fon'],REST+A),('fon, sem fone no apoio',['fon'],SEM('fone')),('fon, sem som/bom/com/tom/dom',['fon'],SEM('som','bom','com','tom','dono','dom')),
    ('fon+fome',['fon','fome'],REST+A),('fon+fome sem fone',['fon','fome'],SEM('fone')),('fon+fonte',['fon','fonte'],SEM('fonte')),('fon+von',['fon','von'],REST+A),('fon+omni+home',['fon','omni','home'],REST+A),('fon+fom antigo',['fon','fome','omni','home'],REST+A)):
    for need in (3,8):print(rot,end=' ');test(names,rest,need)

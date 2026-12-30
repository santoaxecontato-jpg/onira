"""Benchmark dos motores em português do Brasil. Vozes reais: FLEURS (Google, CC BY 4.0). Vozes sintéticas: Piper."""
import json,os,re,subprocess,sys,tarfile,time,urllib.request,wave,random
import numpy as np
random.seed(7);np.random.seed(7);OUT='lab';os.makedirs(OUT+'/wav',exist_ok=True)
def get(u,f):
    if not os.path.exists(f):urllib.request.urlretrieve(u,f)
    return f
def rd(f):
    w=wave.open(f);x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768;x=x.reshape(-1,w.getnchannels())[:,0]
    if w.getframerate()!=16000:n=int(len(x)*16000/w.getframerate());x=np.interp(np.linspace(0,len(x)-1,n),np.arange(len(x)),x)
    return x
def wr(f,x):
    w=wave.open(f,'wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(16000);w.writeframes((np.clip(x,-1,1)*32767).astype(np.int16).tobytes());w.close()
H='https://huggingface.co/';items=[]
# 1. vozes reais
get(H+'datasets/google/fleurs/resolve/main/data/pt_br/test.tsv','fl.tsv');get(H+'datasets/google/fleurs/resolve/main/data/pt_br/audio/test.tar.gz','fl.tgz')
rows=[l.rstrip('\n').split('\t') for l in open('fl.tsv',encoding='utf8')];random.shuffle(rows);want={r[1]:r for r in rows[:70]}
with tarfile.open('fl.tgz') as t:
    for m in t:
        b=os.path.basename(m.name)
        if b in want:
            open('tmp_in','wb').write(t.extractfile(m).read());subprocess.run(['ffmpeg','-y','-loglevel','error','-i','tmp_in','-ar','16000','-ac','1','tmp.wav'],check=True);f=f'real_{len(items):03d}.wav';wr(f'{OUT}/wav/{f}',rd('tmp.wav'));items.append(dict(f=f,tipo='real',ref=want[b][2],nomes=''))
real=[rd(f'{OUT}/wav/'+i['f']) for i in items];print('reais',len(items),flush=True)
# 2. as 50 frases do NEXUS
from piper import PiperVoice
try:from piper import SynthesisConfig
except Exception:SynthesisConfig=None
V=[]
for n in ('faber/medium/pt_BR-faber-medium','cadu/medium/pt_BR-cadu-medium','jeff/medium/pt_BR-jeff-medium','edresen/low/pt_BR-edresen-low'):
    p=n.split('/')[-1]
    try:get(H+f'rhasspy/piper-voices/resolve/main/pt/pt_BR/{n}.onnx',p+'.onnx');get(H+f'rhasspy/piper-voices/resolve/main/pt/pt_BR/{n}.onnx.json',p+'.onnx.json');V.append(PiperVoice.load(p+'.onnx'))
    except Exception as e:print('sem voz',n,e)
def tts(text,v,speed=1.0):
    w=wave.open('t.wav','wb')
    if SynthesisConfig:v.synthesize_wav(text,w,syn_config=SynthesisConfig(length_scale=speed))
    else:v.synthesize(text,w,length_scale=speed)
    w.close();return rd('t.wav')
def noise(x,snr):
    n=np.zeros(len(x))
    for r in random.sample(real,5):r=np.tile(r,len(x)//len(r)+1)[:len(x)];n+=r
    n+=np.cumsum(np.random.randn(len(x)))*0;e=np.sqrt((x**2).mean()/((n**2).mean()+1e-9))/10**(snr/20);return x+n*e
F=json.loads(re.search(r'\[\n.*\n\]',open('app/src/main/assets/nexus-frases.js',encoding='utf8').read(),re.S).group(0))
fala={'SantoDrop':'Santo Drop','Ruvets':'Ruvéts','Nuvemshop':'Nuvem Xóp','MasterBrain':'Máster Brêin','Claude':'Clód','Groq':'Gróki','Gemini':'Jêminai','NVIDIA':'Envídia','Free Claude Code':'Frí Clód Côud','MCP':'eme cê pê','feedback':'fídbéque','checklist':'tchéquelist','briefing':'brífin','call to action':'cól tu équixon','template':'têmpleit','landing page':'lândin peidge','deadline':'dédilaine','Axé':'Aché'}
for k,(tipo,ref,nomes,_) in enumerate(F):
    say=ref.split('#')[0]
    for a,b in sorted(fala.items(),key=lambda z:-len(z[0])):say=say.replace(a,b)
    v=V[k%len(V)];sp=.72 if tipo=='rapida' else 1.0
    parts=[tts(s.strip(),v,sp) for s in say.split('|')];x=parts[0]
    for y in parts[1:]:x=np.concatenate([x,np.zeros(int(16000*random.uniform(.9,1.3))),y])
    x=np.concatenate([np.zeros(6400),x,np.zeros(9600)])+np.random.randn(len(x)+16000)*.0006
    if tipo=='ruido':x=noise(x,8)
    f=f'nx_{k:03d}.wav';wr(f'{OUT}/wav/{f}',x);items.append(dict(f=f,tipo=tipo,ref=ref.replace(' | ',' '),nomes=nomes))
print('frases',len(F),'vozes',len(V),flush=True)
# 3. chamado pelo nome
wake=[]
for i in range(48):
    t=random.choice(['Néksus.','Néksus, abre a agenda.','Néksus, que horas são?','Ei, Néksus.','Néksus, me conta as novidades.','Nécsus, toca uma música.']);x=tts(t,V[i%len(V)],random.uniform(.85,1.15));x=np.concatenate([np.zeros(8000),x,np.zeros(8000)])+np.random.randn(len(x)+16000)*.0008
    if i%3==0:x=noise(x,10)
    f=f'wake_{i:03d}.wav';wr(f'{OUT}/wav/{f}',x);wake.append(f)
json.dump(dict(itens=items,wake=wake),open(OUT+'/itens.json','w'),ensure_ascii=False,indent=1)
# 4. motores
get('https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip',OUT+'/vosk.zip');subprocess.run(['sha256sum',OUT+'/vosk.zip']);subprocess.run(['unzip','-q','-o',OUT+'/vosk.zip'])
subprocess.run("find vosk-model-small-pt-0.3 -type f | head -40; W=$(find vosk-model-small-pt-0.3 -name words.txt); grep -iE '^(nexus|nexos|lexus|n.xus|complexos|anexos|axé|claude) ' $W",shell=True)
import vosk;vosk.SetLogLevel(-1);vm=vosk.Model('vosk-model-small-pt-0.3');res={}
def run_vosk(x,g=None):
    r=vosk.KaldiRecognizer(vm,16000,g) if g else vosk.KaldiRecognizer(vm,16000);b=(np.clip(x,-1,1)*32767).astype(np.int16).tobytes();o=[]
    for i in range(0,len(b),8000):
        if r.AcceptWaveform(b[i:i+8000]):o.append(json.loads(r.Result())['text'])
    o.append(json.loads(r.FinalResult())['text']);return ' '.join(z for z in o if z)
def engine(name,fn,its):
    d={};t=0
    for it in its:
        a=time.time();s=fn(rd(f'{OUT}/wav/'+it['f']));dt=time.time()-a;t+=dt;d[it['f']]=dict(t=s,s=round(dt,2))
    res[name]=d;json.dump(res,open(OUT+'/resultados.json','w'),ensure_ascii=False,indent=1);print(name,round(t,1),'s para',len(its),flush=True)
engine('vosk-pequeno',run_vosk,items)
from faster_whisper import WhisperModel
P='Santo Axé, SantoDrop, Parverso, Glam Criativa, Ruvets, Visite Guarujá, NEXUS, Claude, Opus, Groq, Gemini, NVIDIA, Nuvemshop, MasterBrain, Free Claude Code, MCP.'
def wh(m,prompt):
    def f(x):
        s,_=m.transcribe(x.astype(np.float32),language='pt',beam_size=5,temperature=0,initial_prompt=prompt,condition_on_previous_text=False);return ' '.join(z.text.strip() for z in s)
    return f
for n in ('base','small','large-v3-turbo'):
    m=WhisperModel(n,device='cpu',compute_type='int8',cpu_threads=4)
    if n!='base':engine(n+' sem dica',wh(m,None),items)
    engine(n+' com dica',wh(m,P),items)
    if n=='small':
        m2=WhisperModel(n,device='cpu',compute_type='int8',cpu_threads=2);engine('small 2 nucleos',wh(m2,P),items[:12])
    del m
m=WhisperModel('large-v3',device='cpu',compute_type='int8',cpu_threads=4);engine('large-v3 com dica',wh(m,P),items[70:])

"""Large models over the recordings already made by lab.py. Usage: grande.py <model> <hint:0|1> <real sentences> <NEXUS sentences>"""
import json,os,sys,time,wave
import numpy as np
from faster_whisper import WhisperModel
n,dica,R,K=sys.argv[1],sys.argv[2]=='1',int(sys.argv[3]),int(sys.argv[4]);P='Santo Axé, SantoDrop, Parverso, Glam Criativa, Ruvets, Visite Guarujá, NEXUS, Claude, Opus, Groq, Gemini, NVIDIA, Nuvemshop, MasterBrain, Free Claude Code, MCP.'
it=json.load(open('lab/itens.json'))['itens'];real=[i for i in it if i['tipo']=='real'][:R];nx=[i for i in it if i['tipo']!='real'];nx=nx if K>=len(nx) else nx[::len(nx)//K][:K]
m=WhisperModel(n,device='cpu',compute_type='int8',cpu_threads=4);d={}
for i in nx+real:
    w=wave.open('lab/wav/'+i['f']);x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768;a=time.time();s,_=m.transcribe(x,language='pt',beam_size=5,temperature=0,initial_prompt=P if dica else None,condition_on_previous_text=False);t=' '.join(z.text.strip() for z in s);d[i['f']]=dict(t=t,s=round(time.time()-a,2));json.dump({n+(' com dica' if dica else ' sem dica'):d},open(f'{n}-{int(dica)}.json','w'),ensure_ascii=False)
print(len(d),flush=True)

#!/usr/bin/env python3
"""Liga o ONIRA Business ao aplicativo. Rodar só depois do sim do Lucca, já com as outras frentes juntas:
  python3 onira-business/ligar.py            aplica
  python3 onira-business/ligar.py --conferir só diz se todos os pontos de encaixe existem
Rodar duas vezes não repete nada. Se um ponto mudou de lugar, para sem alterar nenhum arquivo."""
import pathlib,sys
R=pathlib.Path(__file__).resolve().parents[1]; A='app/src/main/'; M=A+'java/com/aiuniverse/nexus/MainActivity.java'
# arquivo, âncora, texto novo, antes ou depois, marca de que já foi feito
STEPS=[
 (A+'AndroidManifest.xml','        <service android:name=".Feed$Job"','        <service android:name=".BusinessLink$Job" android:exported="false" android:permission="android.permission.BIND_JOB_SERVICE"/>\n','antes','.BusinessLink$Job'),
 (M,'        Updater.schedule(this); Feed.schedule(this);','        BusinessLink.screen = (t, v) -> runOnUiThread(() -> send(t, v)); aux.execute(() -> { try { BusinessLink.get(this); } catch (Throwable e) { ErrLog.add("empresas", e); } });\n','antes','BusinessLink.screen = (t'),
 (M,'        if (action.startsWith("core_"))','        if (action.startsWith("biz_")) { aux.execute(() -> { try { BusinessLink.get(this).ui(this, action, m); } catch (Throwable e) { ErrLog.add("empresas " + action, e); } }); return; }\n','antes','startsWith("biz_")'),
 (M,'        if (request==HOME_REQUEST) sendStatus();\n','        if (request==BusinessLink.FILE && result==RESULT_OK && data!=null && data.getData()!=null) BusinessLink.get(this).file(data.getData());\n','depois','BusinessLink.FILE'),
 (M,'        super.onNewIntent(intent);\n','        if (intent.getStringExtra("biz") != null) send("biz_go", intent.getStringExtra("biz"));\n','depois','"biz_go"'),
 (M,'        if (agent != null) { agent.sink = null;','BusinessLink.screen = null; ','dentro','BusinessLink.screen = null'),
 (A+'assets/index.html','<section class="workspace" id="settingsView">','<section class="workspace" id="businessView"><div class="panel-top"><h2>Empresas</h2></div></section>\n','antes','id="businessView"'),
 (A+'assets/index.html','<script src="nexus-core.js"></script>\n','<script src="onira-business.js"></script>\n','depois','onira-business.js'),
]
def main(check):
    text={}; todo=0; bad=[]
    for f,anchor,new,where,mark in STEPS:
        s=text.setdefault(f,(R/f).read_text('utf-8'))
        if mark in s: continue
        n=s.count(anchor)
        if where=='dentro': # a linha existe com ou sem outras limpezas antes dela
            anchor='agent.sink = null;'; n=s.count(anchor); new=anchor+' '+new.strip()
            if n==1: text[f]=s.replace(anchor,new); todo+=1; continue
        elif n==1: text[f]=s.replace(anchor,new+anchor if where=='antes' else anchor+new); todo+=1; continue
        bad.append(f+': '+anchor.strip()+(' não encontrado' if n==0 else ' aparece %d vezes'%n))
    if bad: print('PAROU, nada foi alterado:\n'+'\n'.join(bad)); return 1
    if not check:
        for f,s in text.items(): (R/f).write_text(s,'utf-8')
    print(('Pronto para ligar: ' if check else 'Ligado: ')+str(todo)+' encaixes'+('' if todo else ' (já estava)')); return 0
sys.exit(main('--conferir' in sys.argv))

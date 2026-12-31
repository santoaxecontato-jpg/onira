"""Tela de concorrentes no Chromium, com a empresa inventada de RivalsTest: mapa, cards por botão, ponto e pinça, plano, três larguras, texto de fora inofensivo.
Uso: python3 qa/business/concorrentes.py [pasta das capturas]"""
import json,pathlib,subprocess,sys,tempfile
from playwright.sync_api import sync_playwright
r=pathlib.Path(__file__).resolve().parents[2]; t=pathlib.Path(tempfile.mkdtemp()); shots=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else t
J='app/src/main/java/com/aiuniverse/nexus'; o=t/'c'; o.mkdir()
src=[str(p) for d in ('core','core/academia','core/acao','core/business','core/business/link','core/fin','core/fontes') for p in (r/J/d).glob('*.java')]+[str(r/J/'AgentLogic.java')]+[str(p) for p in (r/'qa/core/com/aiuniverse/nexus').glob('*.java')]+[str(p) for p in (r/'qa/business/com/aiuniverse/nexus').glob('*.java')]
subprocess.run(['javac','-encoding','UTF-8','-nowarn','-d',str(o)]+src,check=True,cwd=r,stderr=subprocess.DEVNULL)
subprocess.run(['java','-cp',f'{o}:app/src/main/resources','com.aiuniverse.nexus.RivalsTest',str(t/'painel.json')],check=True,cwd=r,stdout=subprocess.DEVNULL)
d=json.loads((t/'painel.json').read_text('utf-8')); assert d['concorrencia']['regionais'],d
page=t/'p.html'; subprocess.run([sys.executable,str(r/'onira-business/prototipo/gerar.py'),str(page)],check=True)
bad='<img src=x onerror=alert(1)>'
with sync_playwright() as p:
    b=p.chromium.launch(); g=b.new_page(viewport={'width':1280,'height':800},has_touch=True); err=[]; sent=[]; g.on('pageerror',lambda e:err.append(str(e))); g.on('dialog',lambda x:(err.append('texto virou código'),x.dismiss())); g.goto(page.as_uri())
    g.evaluate('d=>{window.SENT=[];OniraBusiness.mount(document.getElementById("p"),d,{send:function(a,x){SENT.push([a,x])},company:function(){},filter:function(){}})}',d)
    rv=g.locator('.rv'); rv.scroll_into_view_if_needed(); assert g.locator('.rv-map circle.p').count()==len(d['concorrencia']['regionais'])
    assert 'Concorrentes' in rv.inner_text() and 'Plano de ação' in rv.inner_text() and 'Pontos fracos' in rv.inner_text()
    first=g.locator('.rv-card').first; assert first.get_attribute('data-open')=='false'
    g.locator('.rv-map circle.p').first.dispatch_event('click'); assert first.get_attribute('data-open')=='true'; assert g.locator('.rv-map circle.p').first.get_attribute('aria-pressed')=='true'
    first.locator('button').first.click(); assert first.get_attribute('data-open')=='false'
    first.locator('button').first.focus(); g.keyboard.press('Enter'); assert first.get_attribute('data-open')=='true'
    first.get_by_text('Abrir no mapa').click(); sent=g.evaluate('SENT'); assert sent[-1][0]=='biz_link' and sent[-1][1]['url'].startswith('https://www.openstreetmap.org/?mlat='),sent
    rv.screenshot(path=str(shots/'smart-concorrentes.png'))
    # pinch: two pointers spreading apart open the second card; closing them shuts it
    sec=g.locator('.rv-card').nth(1); bb=sec.bounding_box(); cx,cy=bb['x']+bb['width']/2,bb['y']+20
    def pinch(a,b2):
        g.evaluate('''([sel,cx,cy,a,b])=>{const el=document.querySelectorAll('.rv-card')[1];const ev=(t,id,x)=>el.dispatchEvent(new PointerEvent(t,{pointerId:id,clientX:x,clientY:cy,bubbles:true,pointerType:'touch'}));ev('pointerdown',1,cx-a);ev('pointerdown',2,cx+a);for(let i=1;i<=5;i++){const d=a+(b-a)*i/5;ev('pointermove',1,cx-d);ev('pointermove',2,cx+d);}ev('pointerup',1,cx-b);ev('pointerup',2,cx+b);}''',['',cx,cy,a,b2])
    pinch(10,90); assert sec.get_attribute('data-open')=='true','pinça abre'; pinch(90,10); assert sec.get_attribute('data-open')=='false','pinça fecha'
    # the DNA page: edit sends only the field
    mountdna='d=>{const on={tab:"dna",folds:{},send:function(a,x){SENT.push([a,x])},company:function(){},filter:function(){},again:function(){}};OniraBusiness.mount(document.getElementById("p"),d,on)}'; g.evaluate(mountdna,d)
    li=g.locator('.dna li[data-campo=nicho]'); li.locator('button').click(); li.locator('textarea').fill('velas artesanais'); li.get_by_text('Salvar').click(); s2=g.evaluate('SENT'); assert s2[-1]==['biz_dna',{'campo':'nicho','valor':'velas artesanais'}],s2
    g.locator('.dna-page').screenshot(path=str(shots/'smart-perfil.png'))
    for w in (1280,800,360):
        g.set_viewport_size({'width':w,'height':800}); assert g.evaluate('document.documentElement.scrollWidth')<=w,w
    g.set_viewport_size({'width':1280,'height':800}); d3=json.loads(json.dumps(d)); d3['dna'][1]['valor']=bad; d3['leitura'][0]['texto']=bad; g.evaluate(mountdna,d3); assert g.locator('.ob img').count()==0 and bad in g.locator('.dna-page').inner_text()
    g.evaluate('d=>{OniraBusiness.mount(document.getElementById("p"),d,{send:function(a,x){SENT.push([a,x])},company:function(){},filter:function(){}})}',d); assert g.locator('.dna-page').count()==0
    g.get_by_text('Buscar de novo').click(); assert g.evaluate('SENT')[-1][0]=='biz_rivals'
    for w in (1280,800,360):
        g.set_viewport_size({'width':w,'height':800}); assert g.evaluate('document.documentElement.scrollWidth')<=w,w
    g.locator('.rv').screenshot(path=str(shots/'smart-concorrentes-360.png'))
    v=d['concorrencia']; v['regionais'][0]['nome']=bad; v['regionais'][0]['trecho']=bad; v['nacionais'][0]['nome']=bad; v['benchmark'][0]['texto']=bad; v['resumo']=bad
    g.evaluate('d=>OniraBusiness.mount(document.getElementById("p"),d,{})',d); assert g.locator('.ob img').count()==0 and bad in g.locator('.rv').inner_text()
    d2=dict(d); d2.pop('concorrencia'); g.evaluate('d=>OniraBusiness.mount(document.getElementById("p"),d,{send:function(){}})',d2); assert 'Ainda não buscou' in g.locator('.rv').inner_text()
    assert not err,err
print('PASS concorrentes na tela: mapa, card por ponto, botão, teclado e pinça, link só pelo Android, perfil editável, 1280/800/360, texto de fora inofensivo')

"""Painel do ONIRA Business no navegador: sem erro, sem estouro de largura e sem executar texto vindo de fora."""
import json,pathlib,subprocess,sys,tempfile
from playwright.sync_api import sync_playwright
r=pathlib.Path(__file__).resolve().parents[2]; out=pathlib.Path(tempfile.mkdtemp())/'p.html'; subprocess.run([sys.executable,str(r/'onira-business/prototipo/gerar.py'),str(out)],check=True)
bad='<img src=x onerror=alert(1)>'
with sync_playwright() as p:
    b=p.chromium.launch(); g=b.new_page(viewport={'width':1280,'height':800}); err=[]; g.on('pageerror',lambda e:err.append(str(e))); g.on('dialog',lambda d:err.append('texto virou código')); g.goto(out.as_uri())
    assert g.locator('.ob .k').count()>3; g.locator('.ob .k').nth(3).click(); assert all(x in g.locator('dialog').inner_text() for x in ('Origem','Cálculo','Tendência','Plano de ação')); g.get_by_text('Fechar').click()
    for w in (1280,800,360): g.set_viewport_size({'width':w,'height':800}); assert g.evaluate('document.documentElement.scrollWidth')<=w,w
    d=json.loads((r/'onira-business/prototipo/exemplo-ficticio.json').read_text('utf-8')); d['nome']=bad; d['campanhas'][0]['nome']=bad; d['diagnostico']['o_que']=bad; d['cartoes'][0]['nome']=bad; d['alertas'][0]['o_que']=bad; g.evaluate('d=>OniraBusiness.mount(document.getElementById("p"),d)',d); assert g.locator('.ob img').count()==0 and bad in g.locator('.ob').inner_text()
    g.evaluate('OniraBusiness.mount(document.getElementById("p"),{empresas:[]})'); assert 'Nenhuma empresa' in g.locator('.ob').inner_text(); assert not err,err
print('PASS painel: detalhes, três larguras, texto malicioso inofensivo, sem empresa')

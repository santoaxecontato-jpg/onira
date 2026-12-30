"""Identidade sonora da ONIRA. Todos os sons nascem aqui, por cálculo: nenhuma gravação ou som de terceiros.
Mesmo timbre (vidro macio) e mesma escala (lá maior pentatônica). Subir = abrir. Descer = fechar. Grave e áspero = falha."""
import wave,os,numpy as np
SR=24000;OUT=os.path.join(os.path.dirname(__file__),'../../app/src/main/res/raw');N={'A4':440,'B4':493.88,'E4':329.63,'Cs5':554.37,'E5':659.26,'Fs5':739.99,'A5':880,'B5':987.77,'Cs6':1108.73,'E6':1318.51,'C4':261.63,'Ds4':311.13}
def tone(f,ms,g=1,dec=5.5,to=None,att=6):
    n=int(SR*ms/1000);t=np.arange(n)/SR;fr=np.linspace(f,to or f,n);ph=2*np.pi*np.cumsum(fr)/SR
    x=np.sin(ph)+.22*np.sin(2*ph)*np.exp(-t*30)+.07*np.sin(3.01*ph)*np.exp(-t*55);a=np.minimum(1,t/(att/1000));e=np.exp(-dec*t/(ms/1000));r=np.minimum(1,(n-np.arange(n))/(SR*.012));return g*x*a*e*r
def mix(total,*p):
    y=np.zeros(int(SR*total/1000))
    for at,x in p:i=int(SR*at/1000);k=min(len(x),len(y)-i);y[i:i+k]+=x[:k]
    return y
S={'abre':mix(150,(0,tone(N['E5'],90,.8)),(45,tone(N['B5'],105,.9))),
 'volta':mix(95,(0,tone(N['B5'],95,.6))),
 'fecha':mix(150,(0,tone(N['B5'],90,.7)),(45,tone(N['E5'],105,.85))),
 'nome':mix(190,(0,tone(N['A5'],90,.7)),(50,tone(N['Cs6'],90,.75)),(100,tone(N['E6'],90,.7))),
 'ouvi':mix(110,(0,tone(N['Cs5'],110,.95,6.5))),
 'envia':mix(130,(0,tone(N['A4'],130,.75,4.5,N['A5'],14))),
 'fala':mix(120,(0,tone(N['E5'],120,.5,4,None,30)),(0,tone(N['A5'],120,.28,4,None,36))),
 'corta':mix(90,(0,tone(N['A5'],90,.8,7,N['E4']))),
 'cancela':mix(190,(0,tone(N['Fs5'],80,.8)),(85,tone(N['Cs5'],105,.8))),
 'falha':mix(300,(0,tone(N['Ds4'],130,.85,4)),(0,tone(N['C4'],130,.6,4)),(140,tone(N['C4'],160,.95,4)),(140,tone(N['Ds4']/2,160,.4,4))),
 'fim':mix(330,(0,tone(N['E6'],100,.55)),(80,tone(N['B5'],110,.65)),(160,tone(N['E5'],170,.8)))}
for n,x in S.items():
    x=x/np.abs(x).max()*.62
    with wave.open(f'{OUT}/som_{n}.wav','wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes((x*32767).astype('<i2').tobytes())
    print(n,len(x)*1000//SR,'ms',len(x)*2+44,'bytes')

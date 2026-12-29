"""Gera o MP3 do resumo. Uso: falar.py roteiro.txt saida.mp3 voz (cadu-medium ou faber-medium, modelos Piper pt_BR) (um parágrafo por linha)"""
import re,sys,os,json,unicodedata,subprocess,numpy as np,soundfile as sf,onnxruntime as ort,espeakng_loader
from phonemizer.backend.espeak.wrapper import EspeakWrapper
from phonemizer import phonemize
from num2words import num2words
D=os.path.dirname(os.path.abspath(__file__))
def n(s):
    neg=s.startswith('-');s=s.lstrip('+-').replace('.','')
    i,_,d=s.partition(',');o=num2words(int(i),lang='pt_BR')
    if d:o+=' vírgula '+' '.join(['zero']*(len(d)-len(d.lstrip('0'))))+(' ' if d[0]=='0' else '')+(num2words(int(d),lang='pt_BR') if int(d) else '')
    return ('menos ' if neg else '')+re.sub(' +',' ',o).strip()
N=r'[+-]?\d{1,3}(?:\.\d{3})+(?:,\d+)?|[+-]?\d+(?:,\d+)?'
MES='janeiro fevereiro março abril maio junho julho agosto setembro outubro novembro dezembro'.split()
def din(m):
    v,esc,cur=m[2],m[3] or '',m[1]
    u='reais' if cur=='R$' else 'dólares'
    if esc:return f'{n(v)} {esc} de {u}'
    i,_,d=v.partition(',');sg={'reais':'real','dólares':'dólar'}[u]
    o=f"{n(i)} {sg if i=='1' else u}"
    if d and int(d[:2]):o+=f" e {n(str(int(d[:2])))} centavos"
    return o
LET=dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ','á bê cê dê é éfe gê agá í jota cá éle ême êne ó pê quê érre ésse tê ú vê dáblio xis ípsilon zê'.split()))
# Pronúncias extras, só suas: motor-audio/pronuncias.json, uma lista de pares ["como se escreve","como se fala"].
PL=os.path.join(os.path.dirname(os.path.abspath(__file__)),'pronuncias.json');LOCAIS=[tuple(x) for x in json.load(open(PL,encoding='utf8'))] if os.path.exists(PL) else []
def norm(t):
    t=re.sub(r'\b([A-Z]{4})(\d{1,2})\b',lambda m:' '.join(LET[c] for c in m[1])+' '+n(m[2]),t)
    for a,b in [('CSLL','cê ésse éle éle'),('JCP','juros sobre capital próprio'),('IPCA','ípca'),('PIB','píb'),('LCI','éle cê í'),('LCA','éle cê á'),('FII','fundo imobiliário'),('EUA','Estados Unidos'),('BTG','bê tê gê'),('BB ','bê bê '),('P/VP','preço sobre patrimônio'),('P/L','preço sobre lucro'),('ROE','retorno sobre patrimônio'),('ON:','ordinária:'),('PN:','preferencial:'),('NewsInvest','Níus Invést')]+LOCAIS:t=t.replace(a,b)
    t=re.sub(r'(R\$|US\$) ?('+N+r')(?: (milhões|bilhões|milhão|bilhão|trilhões))?',din,t)
    t=re.sub(r'\b(\d{1,2})/(\d{1,2})(?:/(\d{4}))?\b',lambda m:f"{'primeiro' if int(m[1])==1 else n(m[1])} de {MES[int(m[2])-1]}"+(f' de {n(m[3])}' if m[3] else '') if 1<=int(m[2])<=12 else m[0],t)
    t=re.sub('('+N+')%',lambda m:n(m[1])+' por cento',t);t=re.sub(r'(\d+)º',lambda m:num2words(int(m[1]),lang='pt_BR',to='ordinal'),t)
    return re.sub(N,lambda m:n(m[0]),t)
if __name__=='__main__':
    EspeakWrapper.set_library(espeakng_loader.get_library_path());EspeakWrapper.set_data_path(espeakng_loader.get_data_path())
    m=os.path.join(D,'vits-piper-pt_BR-'+sys.argv[3],'pt_BR-'+sys.argv[3]+'.onnx');c=json.load(open(m+'.json'));I=c['phoneme_id_map'];sr=c['audio']['sample_rate']
    o=ort.SessionOptions();o.intra_op_num_threads=2;S=ort.InferenceSession(m,o,providers=['CPUExecutionProvider']);nomes=[x.name for x in S.get_inputs()]
    def fala(t):
        ph=unicodedata.normalize('NFD',phonemize(t,language='pt-br',backend='espeak',preserve_punctuation=True,with_stress=True,language_switch='remove-flags').strip())
        falta={x for x in ph if x not in I}
        if falta:print('sem token:',falta)
        ids=I['^']+I['_']+[y for x in ph if x in I for y in I[x]+I['_']]+I['$']
        q={'input':np.array([ids],np.int64),'input_lengths':np.array([len(ids)],np.int64),'scales':np.array([.667,1.05,.8],np.float32)}
        if 'sid' in nomes:q['sid']=np.array([0],np.int64)
        return S.run(None,q)[0].reshape(-1)
    out=[]
    for l in open(sys.argv[1],encoding='utf8'):
        l=l.strip()
        if not l:continue
        print(norm(l))
        for f in re.split(r'(?<=[.!?])\s+',norm(l)):out+=[fala(f),np.zeros(int(sr*.25),np.float32)]
        out.append(np.zeros(int(sr*.4),np.float32))
    sf.write(sys.argv[2]+'.wav',np.concatenate(out),sr)
    subprocess.run(['ffmpeg','-y','-loglevel','error','-i',sys.argv[2]+'.wav','-af','loudnorm=I=-16:TP=-1.5','-ar','44100','-b:a','64k','-metadata','title=Resumo NewsInvest','-metadata','artist=NewsInvest',sys.argv[2]],check=True);os.remove(sys.argv[2]+'.wav')

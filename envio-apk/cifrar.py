"""Monta o pacote cifrado do APK. Uso: cifrar.py brief.json ativos.json pasta_com_curta.txt_e_completa.txt segredos.properties saida.bin
Rode com o Python da pasta motor/v (o mesmo do áudio). Os valores em reais não entram: só o peso de cada ativo."""
import sys, json, gzip, os
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'motor-audio')); sys.path.insert(0, sys.argv[3])
import re, unicodedata, espeakng_loader
from falar import norm
from phonemizer.backend.espeak.wrapper import EspeakWrapper
from phonemizer import phonemize
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
brief, ativos = (json.load(open(p, encoding='utf8')) for p in sys.argv[1:3])
EspeakWrapper.set_library(espeakng_loader.get_library_path()); EspeakWrapper.set_data_path(espeakng_loader.get_data_path())
# Tabela de fonemas das vozes Cadu e Faber (a mesma nas duas), que vai dentro do app como vozes/*.onnx.
I = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fonemas.json')))
def ids(frase):
    ph = unicodedata.normalize('NFD', phonemize(frase, language='pt-br', backend='espeak', preserve_punctuation=True, with_stress=True, language_switch='remove-flags').strip())
    falta = {x for x in ph if x not in I}
    if falta: print('sem token:', falta)
    return I['^'] + I['_'] + [y for x in ph if x in I for y in I[x] + I['_']] + I['$']
# Por parágrafo, uma lista de frases já em números, prontas para a voz no celular.
fala = lambda l: [ids(f) for f in re.split(r'(?<=[.!?])\s+', norm(l)) if f.strip()]
chave = dict(l.strip().split('=', 1) for l in open(sys.argv[4]) if '=' in l)['chave']
tot = sum(float(a.get('value') or 0) for a in ativos if a['mode'] == 'carteira')
assets = [{'t': a['t'], 'mode': a['mode'], 'peso': round(float(a.get('value') or 0) / tot, 4) if tot and a['mode'] == 'carteira' else 0} for a in sorted(ativos, key=lambda a: a.get('added') or 0)]
brief.pop('audio', None)
textos = {k: [l.strip() for l in open(os.path.join(sys.argv[3], k + '.txt'), encoding='utf8') if l.strip()] for k in ('curta', 'completa')}
p = {'v': 1, 'brief': brief, 'assets': assets, 'textos': textos, 'fala': {k: [fala(l) for l in v] for k, v in textos.items()}}
assert brief['at'] > 1e12 and all(textos.values())
n = os.urandom(12)
b = n + AESGCM(bytes.fromhex(chave)).encrypt(n, gzip.compress(json.dumps(p, ensure_ascii=False).encode(), mtime=0), None)
open(sys.argv[5], 'wb').write(b)
print('ok', len(b), 'bytes;', len(assets), 'ativos;', {k: len(v) for k, v in textos.items()})

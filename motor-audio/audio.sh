#!/bin/bash
# Gera os quatro MP3 (vozes Cadu e Faber, treinadas com brasileiros) do resumo. Uso: audio.sh brief.json ativos.json AAAA-MM-DD pasta_de_trabalho
# brief.json: dados do documento do resumo. ativos.json: lista de {t,mode,value,added}. Rodar em segundo plano: leva cerca de 3 minutos.
set -e
AQUI=$(cd "$(dirname "$0")" && pwd); W=$4; mkdir -p "$W/audio" "$W/motor"; M=$W/motor
cp "$AQUI/falar.py" "$AQUI/roteiro.js" "$M/"; [ ! -f "$AQUI/pronuncias.json" ] || cp "$AQUI/pronuncias.json" "$M/"
[ -x "$M/v/bin/python" ] || { python3 -m venv "$M/v"; "$M/v/bin/pip" -q install onnxruntime numpy soundfile num2words phonemizer-fork espeakng-loader; }
for v in cadu faber; do [ -f "$M/vits-piper-pt_BR-$v-medium/tokens.txt" ] || curl -fsSL https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-pt_BR-$v-medium.tar.bz2 | tar xj -C "$M"; done
node "$M/roteiro.js" "$AQUI/../index.html" "$1" "$2" "$M"
faz(){ "$M/v/bin/python" "$M/falar.py" "$M/$1.txt" "$W/audio/$DIA-$1$2.mp3" $3 > "$M/$1$2.log" 2>&1; }
DIA=$3; (faz curta -cadu cadu-medium; faz completa -cadu cadu-medium) & a=$!; (faz curta -faber faber-medium; faz completa -faber faber-medium) & b=$!; wait $a; wait $b
for x in curta-cadu completa-cadu curta-faber completa-faber; do echo "$x $(ffprobe -v error -show_entries format=duration,size -of csv=p=0 "$W/audio/$DIA-$x.mp3")"; done

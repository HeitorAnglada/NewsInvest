#!/bin/bash
# Monta o APK. Uso: montar.sh [emulador]. Precisa de Android SDK, segredos.properties e newsinvest.jks nesta pasta.
set -e
cd "$(dirname "$0")"; A=app/src/main/assets;
PAGINA=${PAGINA:-../index.html}
G=https://github.com/k2-fsa/sherpa-onnx/releases/download; mkdir -p $A/vozes $A/fontes baixados
for v in cadu faber; do [ -f $A/vozes/$v.onnx ] && continue; D=baixados/vits-piper-pt_BR-$v-medium-int8
 [ -d $D ] || curl -fsSL $G/tts-models/vits-piper-pt_BR-$v-medium-int8.tar.bz2 | tar xj -C baixados
 cp $D/pt_BR-$v-medium.onnx $A/vozes/$v.onnx
done
cp web/app.html $A/; cp web/fontes/* $A/fontes/
node web/dados.cjs "$PAGINA" $A/conteudo.js
if [ "$1" = emulador ]; then gradle -q assembleDebug -Pemulador $TESTE; ls -la app/build/outputs/apk/debug/*.apk; else gradle -q assembleRelease; ls -la app/build/outputs/apk/release/*.apk; fi

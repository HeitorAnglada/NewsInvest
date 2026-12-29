#!/bin/bash
# Manda o resumo do dia, cifrado, para o APK do NewsInvest (Cloudflare). Uso: enviar.sh brief.json ativos.json pasta_de_trabalho
# Rodar depois do audio.sh, com a mesma pasta de trabalho: usa motor/v e os textos motor/curta.txt e motor/completa.txt.
set -e
AQUI=$(cd "$(dirname "$0")" && pwd); M=$3/motor; S=$AQUI/segredos.properties
le(){ grep "^$1=" "$S" | cut -d= -f2-; }
"$M/v/bin/python" -c 'import cryptography' 2>/dev/null || "$M/v/bin/pip" -q install cryptography
PYTHONDONTWRITEBYTECODE=1 "$M/v/bin/python" "$AQUI/cifrar.py" "$1" "$2" "$M" "$S" "$M/resumo.bin"
U=$(le url)
curl -fsS -m 30 --retry 3 -X PUT --data-binary @"$M/resumo.bin" -H @<(echo "Authorization: Bearer $(le envio)") "$U" >/dev/null
# A cópia da Cloudflare pode levar até um minuto para mudar em todos os lugares.
for i in 1 2 3 4 5 6; do curl -fsS -m 30 -H @<(echo "Authorization: Bearer $(le token)") -o "$M/volta.bin" "$U" && cmp -s "$M/volta.bin" "$M/resumo.bin" && { echo "enviado e conferido"; exit 0; }; sleep 12; done
echo "enviado, mas a conferência não bateu"; exit 1

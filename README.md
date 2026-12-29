# NewsInvest

Resumo diário das notícias que mais afetam uma carteira de ações da B3, com visão por ativo, indicadores, uma aba para aprender a analisar ações e áudio em português.

| Pasta | O que é |
|---|---|
| `index.html` | O app, que roda como artifact do Claude (busca, resumo e carteira ficam lá) |
| `motor-audio/` | Transforma o resumo em texto falado e gera os MP3 com as vozes Cadu e Faber (Piper). Pronúncias próprias podem ir em `motor-audio/pronuncias.json`. |
| `apk/` | App Android simples que mostra e toca o resumo, também com a tela apagada |
| `envio-apk/` | Cifra o resumo e o envia ao Worker da Cloudflare, de onde o APK baixa |
| `logos/` | Logos estudados; o escolhido é `juncao-A.svg` |

## Como o APK recebe o resumo

`enviar.sh` monta o pacote (resumo, textos, fonemas e o peso de cada ativo, sem valores em reais), cifra com AES-256-GCM e grava no Worker. O app baixa, decifra e gera a voz no próprio celular com ONNX Runtime.

## Montar o APK

Precisa de JDK 21, Android SDK 36, Gradle 8.14 e Node.

1. Publique `envio-apk/worker.js` na Cloudflare com um KV ligado como `KV` e os segredos `LER` e `ENVIAR` (o SHA-256 de cada senha).
2. Copie `segredos.exemplo.properties` para `apk/segredos.properties` e `envio-apk/segredos.properties` e preencha.
3. Crie a chave de assinatura: `keytool -genkeypair -keystore apk/newsinvest.jks -alias newsinvest -keyalg RSA -validity 10000`.
4. Crie `apk/local.properties` com `sdk.dir=/caminho/do/android-sdk`.
5. Rode `bash apk/montar.sh`.

O APK montado leva a chave que abre o resumo. Não o publique nem o coloque no Git.

## Aviso

O conteúdo é informativo e não é recomendação de investimento.

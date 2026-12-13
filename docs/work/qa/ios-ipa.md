# .ipa do iOS para testar no iPhone (sem pagar)

Pedido do Tássio (12/12), AC-REL-12, issue #915. O `.ipa` sai **não assinado**; quem assina é a ferramenta de instalação, com Apple ID grátis.

## Disparar

```
gh workflow run ios-ipa.yml --ref <tag|branch>
# ou, disparando, esperando e baixando de uma vez:
scripts/ci/ios-ipa.sh <tag|branch> [pasta]
```

Só manual (`workflow_dispatch`), em macOS hospedado do GitHub. Vários disparos viram fila (`concurrency: ios-ipa`, sem cancelar). Não precisa de segredo nem de `GoogleService-Info.plist` (o app roda sem Firebase, como o Android sem `google-services.json`).

## Onde baixar

Repositório > **Releases** (pré-lançamento `ios-<sha curto>`, título "iOS <sha> (Debug|Release)"): o asset é `ChessTier-<sha>.ipa`. Fica só nos **3 últimos** releases `ios-*`: o próprio job apaga os mais antigos (e a tag). Pela linha de comando: `gh release download ios-<sha> --pattern '*.ipa'` (o `scripts/ci/ios-ipa.sh` faz isso sozinho).

Por que release e não artefato: a cota de artefatos da conta é mensal e já estourou ("Artifact storage quota has been hit", run 49068398510, que compilou e empacotou o `.ipa` mas não conseguiu guardá-lo). Asset de release não conta nessa cota. O job tem `permissions: contents: write` só para criar e apagar esses releases.

## Instalar com Apple ID grátis

1. **Sideloadly** (Windows/Mac): conecte o iPhone por cabo, arraste o `.ipa`, entre com o Apple ID e clique em Start. No iPhone: Ajustes > Geral > VPN e Gerenciamento de Dispositivo > confie no seu Apple ID. Modo Desenvolvedor ligado (iOS 16+).
2. **AltStore**: instale o AltServer no computador, instale a AltStore no iPhone e abra o `.ipa` pela AltStore (My Apps > +).

Limites da conta grátis: o app **expira em 7 dias** e precisa ser reassinado (Sideloadly ou AltStore refaz); no máximo **3 apps** sideloaded ao mesmo tempo por Apple ID.

## Custo em minutos

Plano grátis: ~2000 min/mês de cota, e cada minuto de macOS gasta 10 da cota, ou seja, ~200 min de macOS reais por mês. Estimativas (macOS 15, 3 núcleos; **não medidas**, o workflow ainda não publicou):

| Configuração (input `configuracao`) | 1º build, cache frio | Builds seguintes, `~/.konan` e Gradle quentes |
|---|---|---|
| **Debug** (padrão): Kotlin/Native sem otimização, link bem mais curto | ~15 a 22 min (150 a 220 da cota) | ~8 a 14 min (80 a 140 da cota) |
| Release: app otimizado, link longo | ~25 a 35 min (250 a 350 da cota) | ~12 a 20 min (120 a 200 da cota) |

O padrão é Debug para caber no mês com folga (o 1º build frio é o mais caro: baixa ~1 GB de Kotlin/Native). O app Debug é mais lento e maior; serve para testar o jogo. Para Release: `gh workflow run ios-ipa.yml --ref <ref> -f configuracao=Release` (ou `IOS_IPA_CONFIGURACAO=Release scripts/ci/ios-ipa.sh <ref>`). O limite do job é 40 min (`timeout-minutes`) e o cache do `~/.konan` é gravado mesmo se o build falhar. Por isso não há gatilho automático: enfileire um build por versão. A medida real entra no PR do #915 depois do 1º disparo.

O Gradle roda uma vez só, dentro do `xcodebuild` (`preBuildScripts` de `iosApp/project.yml` chama `:composeApp:embedAndSignAppleFrameworkForXcode`, que também copia os `composeResources` para o `.app`). A compilação Kotlin do iOS é provada antes, no Linux, sem gastar macOS: `./gradlew :shared:compileKotlinIosArm64 :composeApp:compileKotlinIosArm64 -Pkotlin.native.enableKlibsCrossCompilation=true`.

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

Actions > iOS ipa > o run > Artifacts: `ios-ipa-<sha curto>` (zip com `ChessTier-<sha>.ipa`). Fica **3 dias**. Pela linha de comando: `gh run download <run-id> -n ios-ipa-<sha>`.

## Instalar com Apple ID grátis

1. **Sideloadly** (Windows/Mac): conecte o iPhone por cabo, arraste o `.ipa`, entre com o Apple ID e clique em Start. No iPhone: Ajustes > Geral > VPN e Gerenciamento de Dispositivo > confie no seu Apple ID. Modo Desenvolvedor ligado (iOS 16+).
2. **AltStore**: instale o AltServer no computador, instale a AltStore no iPhone e abra o `.ipa` pela AltStore (My Apps > +).

Limites da conta grátis: o app **expira em 7 dias** e precisa ser reassinado (Sideloadly ou AltStore refaz); no máximo **3 apps** sideloaded ao mesmo tempo por Apple ID.

## Custo em minutos

Plano grátis: ~2000 min/mês, e macOS conta 10x, ou seja, ~200 min de macOS por mês. Estimativa (macOS 15, 3 núcleos; **não medida**, o workflow ainda não rodou): 1º build ~30 a 40 min com o cache frio (download do Kotlin/Native + compilação do Kotlin/Native em Release), builds seguintes ~15 a 25 min com `~/.konan` e cache do Gradle quentes. Ou seja, **o 1º build pode consumir quase todo o mês**. O limite do job é 40 min (`timeout-minutes`). Por isso não há gatilho automático: enfileire um build por versão quando houver minutos. A medida real entra no PR do #915 depois do 1º disparo.

O Gradle roda uma vez só, dentro do `xcodebuild` (`preBuildScripts` de `iosApp/project.yml` chama `:composeApp:embedAndSignAppleFrameworkForXcode`, que também copia os `composeResources` para o `.app`). A compilação Kotlin do iOS é provada antes, no Linux, sem gastar macOS: `./gradlew :shared:compileKotlinIosArm64 :composeApp:compileKotlinIosArm64 -Pkotlin.native.enableKlibsCrossCompilation=true`.

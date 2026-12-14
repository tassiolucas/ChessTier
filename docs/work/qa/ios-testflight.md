# iOS no TestFlight pelo GitHub

Pedido do Tássio (13/12), AC-REL-13, issue #927. A conta Apple Developer paga foi ativada; o workflow `ios-testflight.yml` compila o app em **Release**, assina com **assinatura manual** (certificado Apple Distribution + perfil) e envia direto ao TestFlight. O `ios-ipa.yml` (Debug, sem assinatura, Sideloadly/AltStore, ver [ios-ipa.md](ios-ipa.md)) continua como está.

Nada foi disparado ainda. O primeiro disparo depende dos passos 1 a 4 abaixo, que só o Tássio pode fazer (o certificado e o perfil do passo 5 já foram criados pela API).

## O que o Tássio faz na Apple (uma vez)

1. **Criar o app no App Store Connect** (appstoreconnect.apple.com > Apps > **+** > Novo app): plataforma iOS, nome ChessTier, idioma principal Português (Brasil), **Bundle ID `app.chesstier.ios`** (se não aparecer na lista, registre antes em developer.apple.com > Certificates, Identifiers & Profiles > Identifiers > **+** > App IDs > App), SKU livre (ex.: `chesstier-ios`).
2. **Criar a chave da API**: App Store Connect > **Users and Access** > **Integrations** > **App Store Connect API** > aba Team Keys > **+**. Nome `github-testflight`, papel **App Manager**. Baixe o `.p8` (**só dá para baixar uma vez**) e guarde fora do repositório.
3. **Anotar três valores**:
   - **Key ID**: na linha da chave (10 caracteres).
   - **Issuer ID**: no topo da mesma página (UUID).
   - **Team ID**: developer.apple.com > Account > Membership details (10 caracteres).
4. **Certificado e perfil de distribuição** (já criados pela API da Apple, time `98T4E2TVNR`): certificado **Apple Distribution** e perfil **IOS_APP_STORE** `ChessTier App Store CI` (uuid `c0f42741-dc5d-4181-b606-4159dd929e86`) para `app.chesstier.ios`. Por que manual: a conta não tinha certificado de distribuição, então a assinatura automática exportava com certificado de desenvolvimento e a Apple recusava (*Invalid Signature*).
5. **Pôr os secrets no GitHub** (abaixo) e disparar.

## Secrets que o workflow espera

Repositório > **Settings > Secrets and variables > Actions > New repository secret**. Nomes exatos:

| Secret | Conteúdo |
|---|---|
| `ASC_KEY_ID` | Key ID da chave de API |
| `ASC_ISSUER_ID` | Issuer ID |
| `ASC_KEY_P8` | o conteúdo **inteiro** do arquivo `.p8`, incluindo a primeira e a última linha (as de BEGIN e END) |
| `APPLE_TEAM_ID` | Team ID |
| `IOS_DIST_P12` | o `.p12` do certificado Apple Distribution (com a chave privada), **em base64** (`base64 -i dist.p12`) |
| `IOS_DIST_P12_PASSWORD` | a senha do `.p12` |
| `IOS_APPSTORE_PROFILE` | o `.mobileprovision` do perfil `ChessTier App Store CI`, **em base64** |

Pela linha de comando, sem o valor passar pelo histórico do shell:

```
gh secret set ASC_KEY_ID
gh secret set ASC_ISSUER_ID
gh secret set APPLE_TEAM_ID
gh secret set ASC_KEY_P8 < AuthKey_XXXXXXXXXX.p8
gh secret set IOS_DIST_P12_PASSWORD
base64 -i dist.p12 | gh secret set IOS_DIST_P12
base64 -i ChessTier_App_Store_CI.mobileprovision | gh secret set IOS_APPSTORE_PROFILE
```

Os valores nunca são impressos: o primeiro passo só lista os **nomes** dos que faltam; o `.p8` vai para um arquivo temporário (permissão 600) no runner, usado só pelo `altool`, e o `.p12` e o perfil entram num keychain temporário e na pasta de perfis do runner; tudo é apagado no último passo do job (`if: always()`: keychain, perfil, `.p12` e `.p8`). Nada de certificado, perfil ou `.p8` entra no repositório, e a senha do keychain é mascarada no log.

## Disparar

```
gh workflow run ios-testflight.yml -f ref=rc-20261213a    # tag rc-*
gh workflow run ios-testflight.yml -f ref=main
```

Só `workflow_dispatch`. A `ref` aceita apenas `main` ou tag `rc-*` (validada antes do checkout). Vários disparos viram fila (`concurrency: ios-testflight`, sem cancelar). macOS 26 (Xcode 26), limite de 40 min, mesmo cache do `~/.konan` do `ios-ipa.yml`. Depois do envio, a Apple processa o build (alguns minutos) e ele aparece em App Store Connect > app > TestFlight; testadores internos (usuários do App Store Connect) recebem sem revisão.

## Como funciona

- **xcodebuild, não fastlane.** Escolha: mesma ferramenta do `ios-ipa.yml`, nenhuma dependência para instalar (cada minuto de macOS conta 10x) e o envio é do `xcrun altool`, em passo separado do `-exportArchive` (`destination: export`). O fastlane (`pilot`) só compensaria se o pipeline precisasse gerenciar notas de versão ou grupos de testadores; hoje não.
- **Assinatura manual**: o passo "Instalar certificado e perfil de distribuição" cria um keychain temporário (`security create-keychain`, `unlock-keychain`, `set-keychain-settings`, `list-keychains`), importa o `.p12` (`-T /usr/bin/codesign`, `set-key-partition-list`) e grava o perfil em `~/Library/MobileDevice/Provisioning Profiles/<uuid>.mobileprovision` (o uuid é lido do próprio perfil, que precisa se chamar `ChessTier App Store CI`). O `xcodebuild archive` usa `CODE_SIGN_STYLE=Manual CODE_SIGN_IDENTITY='Apple Distribution' PROVISIONING_PROFILE_SPECIFIER='ChessTier App Store CI' DEVELOPMENT_TEAM` do secret, **sem** `-allowProvisioningUpdates` (não cria mais certificados de desenvolvimento nem de distribuição na nuvem). A chave da API só serve ao envio.
- **`iosApp/ExportOptions.plist`**: `method app-store-connect`, `destination export` (só gera o `.ipa`; o envio é do `altool`), `signingStyle manual`, `signingCertificate Apple Distribution`, `provisioningProfiles {app.chesstier.ios: ChessTier App Store CI}`, `manageAppVersionAndBuildNumber false` (o número é o nosso). O `teamID` é acrescentado pelo workflow numa cópia temporária, para o time não ficar no repositório.
- **Exportar, conferir, enviar (3 passos)**: (1) `-exportArchive` gera o `.ipa`; se falhar, o passo "Log da exportação" imprime o `IDEDistribution*.log` filtrado (sign/requirement/error). (2) `scripts/ci/ios-verifica-ipa.sh` (antes do envio) imprime `codesign -dvvv`, `-d -r-`, `--verify --deep --strict --verbose=4`, entitlements e o perfil embutido (Name, TeamIdentifier, application-identifier, get-task-allow) e **falha** se o `Authority` do binário não for `Apple Distribution`, se o `get-task-allow` for `true` ou se o `codesign --verify --strict` não passar. (3) `xcrun altool --upload-app --type ios --apiKey --apiIssuer` envia; a `.p8` é copiada para `~/private_keys/AuthKey_<id>.p8` e apagada no último passo.
- **Erro 4 da Apple (`Invalid Signature ... Code failed to satisfy specified code requirement(s)` em `ChessTier.app/ChessTier`)**: causas conhecidas conferidas no projeto: framework Kotlin estático (vai no link, nada em `Frameworks/` para assinar à parte); sem `OTHER_CODE_SIGN_FLAGS`; sem `CODE_SIGN_IDENTITY` no `project.yml`; sem bitcode/strip pós-build; só há `preBuildScripts` (roda antes do CodeSign), sem `postBuildScripts`. Nenhuma explica a falha; a causa achada (pelo Gestor) é que a conta não tinha certificado de distribuição e o export assinava com desenvolvimento; resolvido com a assinatura manual acima. O passo 2 confirma no próximo run.
- **Build number** = 100 + `github.run_number` (`scripts/ci/ios-version.sh`): cresce a cada disparo e nunca repete. Atenção: *Re-run* de um run que já enviou repete o número e a Apple recusa; dispare de novo em vez de re-executar. **Versão de marketing** = a do Android (`0.1.0`, padrão de `versionName` em `composeApp/build.gradle.kts`). A Apple só aceita inteiros separados por ponto, então a tag `rc-*` (que o Android usa como `versionName`) **não** vira versão do iOS; só uma tag no formato `v1.2.3` mudaria a versão.
- **Antes do envio**, o workflow confere no `.app` do archive: `ITSAppUsesNonExemptEncryption=false`, `CADisableMinimumFrameDurationOnPhone=true`, bundle id, versão, build number e `PrivacyInfo.xcprivacy`. Falha cedo em vez de a Apple rejeitar depois.

## O que a App Store exige (já no `iosApp`)

- `ITSAppUsesNonExemptEncryption = false` (em `iosApp/project.yml`, `info.properties`): o app só usa HTTPS e criptografia do sistema.
- Ícone 1024x1024 sem alfa: `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png` já é PNG RGB sem canal alfa (o teste confere).
- `iosApp/iosApp/PrivacyInfo.xcprivacy`: sem rastreio nem coleta; *required reason APIs* declaradas: UserDefaults `CA92.1` (`UserDefaultsStore`), timestamp de arquivo `C617.1` e `0A2A.1` (`NSFileManager` no armazenamento de assets/voz; `stat`/`fstat` do Kotlin/Native e do Compose), system boot time `35F9.1` (`mach_absolute_time` do runtime). Espaço em disco: nenhuma chamada no código do app e não declarado. **Não foi possível medir o binário no Linux**: se o App Store Connect mandar e-mail "ITMS-91053 Missing API declaration" após o 1º envio, ele lista a categoria que falta (provável: `NSPrivacyAccessedAPICategoryDiskSpace`, motivo `E174.1`); acrescente em `PrivacyInfo.xcprivacy`.
- Orientações e launch screen já existiam; bundle id `app.chesstier.ios`.
- Na ficha do app no App Store Connect (não é do pipeline): política de privacidade (URL) e questionário de privacidade do app são exigidos para testadores **externos** e para a loja; testadores internos não pedem.

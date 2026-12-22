# Infra de release e QA

Área do livro de aceite do ChessTier. Formato e status: [README](README.md). Estado por item: [status.json](status.json).

### AC-REL-01: um APK único de integração por rodada
- **Pedido:** "Tudo o que foi entregue é melhor fazer um app unico … junta tudo numa branch paralela e gere um novo apk" (2026-11-14)
- **Critério:** cada rodada entrega um único build com todas as entregas dela.
- **Prova:** log (relatório da versão listando os PRs).
- **Roteiro:** unit (script)
- **Issue/PR:** PR #225 e #258 (integração)
- **Status conhecido:** entregue. Foi substituído pela Play interna.

### AC-REL-02: APK de teste em pasta por data e hora, com roteiro
- **Pedido:** "Eh vai criando por data e hora pra eu saber" (2026-11-14)
- **Critério:** a pasta se chama `Testes APKs/ChessTier <data> <HHhMM>/` e tem um `ROTEIRO-DE-TESTE.md`.
- **Prova:** listagem da pasta.
- **Roteiro:** unit
- **Issue/PR:** — (processo)
- **Status conhecido:** entregue.

### AC-REL-03: envio automático para o teste interno da Google Play, com o pacote `chesstier.app` e targetSdk 36
- **Pedido:**
  - "vamos configurar o envio automático para a area de testes da google play" (2026-11-18)
  - "precisa ter o nome de pacote chesstier.app" (2026-11-18)
  - o erro do nível de API 35 (2026-11-18)
- **Critério:** depois do gate verde, o workflow `play-internal.yml` sobe o AAB com versionCode crescente no track interno. A Play aceita o envio, sem erro de targetSdk.
- **Prova:** log do workflow e da versão no console.
- **Roteiro:** unit (workflow)
- **Issue/PR:** #470 (PR #471–#474)
- **Status conhecido:** entregue. As versões 1101 a 1115 foram publicadas.

### AC-REL-04: a versão só sobe depois do walk aprovado no mesmo SHA
- **Pedido:** "Se tudo der certo ele gera uma versao geral e vai perpassanso para o regressivo em uma quinta máquina" (2026-11-23)
- **Critério:** a Play só recebe um SHA cujo walk da qabox-reg foi aprovado.
- **Prova:** log (o relatório da versão cita o walk e o SHA).
- **Roteiro:** unit
- **Issue/PR:** #593 (PR #594); regra do Gestor
- **Status conhecido:** entregue. Houve uma falha na 1112, que saiu antes do walk.

### AC-REL-05: QA por emulador fora dos devboxes, testando só o escopo do PR
- **Pedido:** "a gente abre outras 4 VMs com emuladores para testar … nelas os QAs só testam o escopo desenvolvidos" (2026-11-23)
- **Critério:** todo PR com UI tem um comentário de QA de uma qabox, com o vídeo e os prints em `/qa/pr-N/`.
- **Prova:** log (comentário no PR).
- **Roteiro:** —
- **Issue/PR:** processo (qabox-1..4)
- **Status conhecido:** entregue.

### AC-REL-06: QA visual com prints e vídeo, entregues e limpos no fim
- **Pedido:** "estamos testando com prints das telas … Importante ir limpando o resultado desses testes … Se quiser pode gravar vídeo também" (2026-11-19)
- **Critério:** cada cenário gera prints e um vídeo no servidor, e a pasta é limpa ao fechar a tarefa.
- **Prova:** listagem da pasta.
- **Roteiro:** —
- **Issue/PR:** #507 (PR #513)
- **Status conhecido:** entregue.

### AC-REL-07: o QA percorre em Dev Mode todas as telas já liberadas
- **Pedido:** "Por que a gente não tem um esquema de testes que próprio QA passa pelos fluxos em Dev Mode e vai testanto todas as telas já liberada?" (2026-11-19)
- **Critério:** o mapa de telas (`docs/qa/mapa-de-telas`) é percorrido inteiro no walk, sem crash nem ANR.
- **Prova:** log do walk.
- **Roteiro:** maestro
- **Issue/PR:** #593 (PR #594)
- **Status conhecido:** entregue.

### AC-REL-08: relatório da fábrica ao Dono a cada versão da Play interna
- **Pedido:**
  - "A gente tá fazendo relatório da Fábrica de Software em si pro Dono?"
  - "Pra cada versão rodada no teste interno" (2026-11-19)
- **Critério:** cada versão tem uma página com o que foi entregue, o que aguarda o Dono e as aprovações.
- **Prova:** link da página por versionCode.
- **Roteiro:** —
- **Issue/PR:** processo
- **Status conhecido:** entregue.

### AC-REL-09: livro de aceite, roteiros reproduzíveis e gate de regressão por item
- **Pedido:** "Vamos criar um processo de testes que seja por emulador ou pela web … para voce revisar o que foi feito gerar imagens … e você mesmo fazer a regressão disso para nao entregar nada mais de ponta solta." (2026-11-27)
- **Critério:**
  - Cada item deste livro tem um roteiro.
  - O gate da qabox-reg roda o livro inteiro, e um item que estava verde e ficou vermelho bloqueia a versão.
- **Prova:** relatório "pedido × entregue × evidência".
- **Roteiro:** —
- **Issue/PR:** `fabrica/AGENTS.md` §4.1
- **Status conhecido:** em andamento (este rascunho é o passo 1).

### AC-REL-10: app leve, com os assets pesados no R2 e o motor sob demanda
- **Pedido:**
  - "Sobre onde essas partes pesadas, audios videos a gente pode subir pro meu Cloud Flare" (2026-11-15)
  - "verifica os assets também. Às vezes vale a pena a gente cadastrar e subir os assets para o Cloudflare." (2026-11-19)
- **Critério:**
  - O AAB não leva vídeo, nem as redes Maia e NNUE, nem as vozes.
  - O R8 está ligado.
  - O tamanho é informado no relatório da versão.
- **Prova:** log (tamanho do AAB).
- **Roteiro:** unit
- **Issue/PR:** #509 (aberta; PR #514, #540, #542; R8 no PR desta entrega), #311 (aberta)
- **Status conhecido:** entregue em parte (2026-12-21, faxina do board). O PR #540 (motor sob demanda, APK 112 → 82 MB) está mesclado desde 2026-11-28 e não aguarda mais OK. #509 e #311 seguem abertas; falta confirmar o AAB no relatório da versão.

### AC-REL-11: download pesado só no Wi-Fi por padrão; o usuário escolhe Wi-Fi ou Wi-Fi e dados móveis
- **Pedido:** "Pode colocar tudo que for pesado no CloudFlare e aí, caso o usuário permita, ele escolhe se vai ser no 5G ou no Wi-Fi." (2026-11-28, Mesa de aprovação)
- **Critério:**
  - Nas Opções há "Baixar conteúdo pesado": "Só no Wi-Fi" ou "Wi-Fi e dados móveis". O padrão é "Só no Wi-Fi".
  - A escolha vale para todo download pesado: redes do motor (#509), pacotes de voz, vídeos e pacotes de treino.
  - Em dados móveis com "Só no Wi-Fi", nada pesado é baixado, o app avisa e usa o fallback (motor básico, texto no lugar da voz, sem vídeo) sem travar.
  - Com "Wi-Fi e dados móveis", os mesmos downloads acontecem em dados móveis.
  - O que não é essencial na primeira abertura e é pesado fica no R2, não no APK; o pacote inicial de voz (#687) fica no APK. O inventário por item está em `docs/specs/peso-do-app.md`.
- **Prova:** print (Opções em retrato, paisagem e fonte 1,3) e log (testes de rede bloqueada em dados móveis).
- **Roteiro:** unit e desktop-print
- **Issue/PR:** PR desta entrega
- **Status conhecido:** entregue no PR (aguarda CI e o Dono no aparelho); iOS sem detector de rede (ver `docs/specs/peso-do-app.md`).

### AC-REL-12: .ipa do iOS não assinado, gerado no GitHub, para instalar no iPhone sem pagar
- **Pedido:** "gerar no GitHub o pacote .ipa do iOS para eu instalar manualmente no iPhone e testar o jogo, sem pagar nada" (2026-12-12)
- **Critério:**
  - O workflow `ios-ipa.yml` só roda por `workflow_dispatch` (nunca por push/PR/agenda), em macOS hospedado, em fila (sem cancelar), sem segredos e sem Firebase.
  - Publica o `.ipa` não assinado como asset de um release pré-lançamento `ios-<sha curto>` (não como artefato, cuja cota mensal estourou); ficam só os 3 últimos releases `ios-*`.
  - `docs/work/qa/ios-ipa.md` diz como disparar, onde baixar, como instalar com Apple ID grátis e quantos minutos cada build gasta.
  - `scripts/ci/ios-ipa.sh <tag|branch>` dispara e baixa o .ipa do release.
  - O app abre no iPhone: o `Info.plist` do app tem `CADisableMinimumFrameDurationOnPhone = true` (sem a chave o Compose iOS derruba o app ao abrir em iPhone com ProMotion), mantendo nome, orientações, launch screen e ícone.
- **Prova:** log (link do run, duração e tamanho do `.ipa` no PR).
- **Roteiro:** unit (workflow, script e política de retenção)
- **Issue/PR:** #915
- **Status conhecido:** em andamento.

### AC-REL-13: iOS Release assinado e enviado ao TestFlight pelo GitHub
- **Pedido:** "a conta Apple Developer (paga) foi ativada; ligar o pipeline do GitHub às versões do TestFlight" (2026-12-13)
- **Critério:**
  - O workflow `ios-testflight.yml` só roda por `workflow_dispatch` (input `ref`: `main` ou tag `rc-*`), em `macos-15` com o Xcode 26 selecionado (o `macos-26` ficou sem máquina em 15/12; SDK do iOS 26 exigido pela App Store), 40 min, em fila sem cancelar, configuração Release.
  - Assina de forma manual (certificado `Apple Distribution` e perfil `ChessTier App Store CI` em keychain temporário, sem `-allowProvisioningUpdates`) e sobe ao TestFlight em três passos: `-exportArchive` (`app-store-connect` + `export`), conferência do `.ipa` (`Apple Distribution`, `get-task-allow` falso, `codesign --verify --strict`) e `xcrun altool --upload-app` com a chave da API.
  - Usa só os secrets `ASC_KEY_ID`, `ASC_ISSUER_ID`, `ASC_KEY_P8`, `APPLE_TEAM_ID`, `IOS_DIST_P12`, `IOS_DIST_P12_PASSWORD` e `IOS_APPSTORE_PROFILE`; nunca os imprime; a chave `.p8`, o keychain e o perfil são apagados no fim (`if: always()`); nada de segredo no repositório.
  - O build number é `100 + run_number` (não repete); a versão de marketing é a do Android.
  - O `iosApp` tem `ITSAppUsesNonExemptEncryption=false`, ícone 1024 sem alfa e `PrivacyInfo.xcprivacy` com as required reason APIs.
  - `docs/work/qa/ios-testflight.md` traz o passo a passo do Tássio na Apple e dos secrets no GitHub.
  - O archive sai assinado de verdade (`project.yml` não desliga a assinatura; `Apple Distribution` já no archive e na exportação) e o iPad declara as 4 orientações; o workflow confere SDK, assinatura e orientações antes do upload.
  - O `ios-ipa.yml` (Debug, sem assinatura pela linha de comando) usa o mesmo runner `macos-15` com o Xcode 26.
- **Prova:** log (link do run, build visível no TestFlight).
- **Roteiro:** unit (workflow, script de versão, plist e doc)
- **Issue/PR:** #927
- **Status conhecido:** em andamento. Preparado, **não disparado**: falta o Tássio criar o app e a chave na Apple e pôr os secrets.

### AC-REL-14: o app do TestFlight abre sem fechar e o vídeo aparece (iOS 26, Release)
- **Pedido:** "o build 0.1.0 (105) abre, mostra a Início por um instante e fecha; os vídeos mostram tela branca e só o som toca" (2026-12-14)
- **Critério:**
  - Um crash no iOS deixa a causa registrada: hook de exceção Kotlin não tratada e `NSSetUncaughtExceptionHandler` escrevem no log do sistema (tag `ChessTier/iOS`, via `NSLog`) e em `Library/Caches/crash-last.txt`; na abertura seguinte, se o arquivo existir, o app mostra a tela "O app fechou na última vez" com o texto rolável e os botões Copiar (área de transferência) e Continuar (apaga o arquivo). Só no iOS, sem rede. Os ganchos entram antes do facade; exceção da inicialização em segundo plano vai para o log e não derruba o app.
  - O vídeo usa uma `UIView` cuja layer é o `AVPlayerLayer` (`layerClass`), com fundo preto; a layer não é posicionada à mão (`layer.frame = rect` em `onResize` deixava o filme fora da view).
  - Versões de Kotlin, Compose Multiplatform e bibliotecas compatíveis com o Xcode 26 (ver o PR).
- **Prova:** teste unitário (`scripts/ci/test_ios_crash.py`, `CrashReportTest`) e o Tássio no iPhone (abrir 3 vezes, ver o vídeo).
- **Roteiro:** unit
- **Issue/PR:** PR desta entrega
- **Status conhecido:** em andamento. A causa exata do fechamento ainda não foi confirmada sem o log do aparelho; o relatório de crash existe para isso.


### AC-REL-15: a tela "O app fechou na última vez" mostra o texto no iPad (modo escuro)
- **Pedido:** "Essa tela de início está mostrando nada ao abrir no iOS" (Tássio, iPad, TestFlight build 111, 2026-12-19, print 3.jpg: tela toda preta, sem texto, "Copiar" apagado, só "Continuar")
- **Critério:** na abertura seguinte a um crash, a tela mostra o título, o texto do relatório (rolável) e os botões Copiar e Continuar legíveis, também com a janela preta do iOS em modo escuro (cores próprias, sem depender de tema). Arquivo de crash vazio, só com espaços, BOM ou NUL não mostra tela. Android e iOS (código comum em `commonMain`).
- **Prova:** print antes/depois (`docs/qa/prints-ios-crash-tela`) e o Tássio no iPad.
- **Roteiro:** desktop-print
- **Issue/PR:** #943
- **Status conhecido:** causa do preto: `Text` sem `Surface`/`MaterialTheme` usa conteúdo preto sobre a janela preta. Corrigido com cores fixas. O motivo do crash gravado ainda não é conhecido (o texto estava invisível); ver o PR.

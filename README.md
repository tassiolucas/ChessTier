# ChessTier

Aplicativo **iOS + Android** (Kotlin Multiplatform) para treinar xadrez com:

- Tabuleiro físico **Chessnut Go** (BLE) ou **simulador** integrado
- Oponente **humano** via **Maia / Lc0** (rede AlphaZero treinada em partidas reais — não confundir com “AlphaBit”; ver nota abaixo)
- **Stockfish** opcional para análise forte
- **Coach LLM** comentando abertura, meio-jogo e final conforme a partida avança
- **Firebase** (Auth + Firestore + Functions) para perfil, histórico e proxy seguro da LLM

> Protótipo web/Python anterior: pasta [`desktop-prototype/`](desktop-prototype/) (útil para validar protocolo BLE no PC).

## Por que KMP?

| Camada | Onde roda |
|--------|-----------|
| Xadrez, protocolo Chessnut, loop de jogo, coach | `shared` (commonMain) |
| UI Compose Multiplatform | `composeApp` (Android + iOS) |
| BLE real | `androidMain` / `iosMain` (CoreBluetooth — roadmap) |
| Motor nativo (Lc0/Maia, Stockfish) | binários por plataforma + UCI |

Um único código de regras e treino; lojas iOS/Android com a mesma experiência em português.

## Motor “humano” (Maia / AlphaZero)

Você mencionou **AlphaBit** — na prática, o que entrega jogo **estilo humano** hoje é a família **AlphaZero → Leela Chess Zero → Maia**:

- **Maia** prevê lances que humanos do seu rating fariam (faixas ~1100–1900 no Maia clássico; **Maia-2** unifica níveis).
- **Stockfish** continua ideal para **análise** e detecção de erros graves.

Configuração desktop/JVM (testes):

```bash
export LC0_PATH=/caminho/lc0
export MAIA_WEIGHTS_PATH=/caminho/maia-1500.pb.gz
```

No Android, **Lc0 + Maia (1100–1900)** e **Stockfish 16.1** vêm **dentro do APK** (só arm64). A tarefa Gradle `prepareEngines` baixa tudo uma vez no build (cache em `~/.gradle/chesstier-engines`) e empacota os binários como bibliotecas nativas — o único lugar de onde o Android permite executar.

## Nuvem e APK

O repositório na GitHub é a cópia para continuar de qualquer máquina (clone SSH e abra no Android Studio / Cursor).

Cada push na `main` (e o botão **Run workflow** em Actions) gera o APK:

1. GitHub → **Actions** → **Android APK** → baixe o artefato `ChessTier-debug`
2. Ou **Releases** → tag `apk-latest`

No aparelho: permitir origem desconhecida, instalar o APK, fechar o app oficial do Chessnut e conectar o tabuleiro.

## Firebase (escala e segurança)

```
App (KMP)
  ├─ Firebase Auth        → login (Google/Apple)
  ├─ Firestore            → users/{uid}/profile, games, notes
  └─ Callable Function    → coachChat (LLM sem expor API key)
```

Dependências GitLive já estão no módulo `shared` (`firebaseMain`). O repositório `FirebaseProgressRepository` hoje faz fallback em memória até você adicionar `google-services.json` / `GoogleService-Info.plist`.

Veja [`firebase/functions/README.md`](firebase/functions/README.md).

## Chessnut Go (BLE)

Protocolo oficial: [Chessnut_eBoards](https://github.com/chessnutech/Chessnut_eBoards)

- FEN notify: serviço `...8261...`, char `...8262...`, pacote **36 bytes**
- Comandos: write `...8272...`, resposta `...8273...`
- Habilitar posição: `[0x21, 0x01, 0x00]`
- LEDs: `[0x0a, 0x08]` + 8 bytes
- **MTU 500** após conectar; feche o app oficial (uma conexão só)

Implementação Kotlin: `shared/.../board/ChessnutProtocol.kt`  
Simulador: `MockChessnutBoard`

### Validar no hardware (nRF Connect)

1. Escaneie `Chessnut (*)`
2. Confirme UUIDs acima
3. Write `21 01 00` → notificações 36 bytes na char FEN

## Clone

Passo a passo no Windows: [`SETUP-WINDOWS.md`](SETUP-WINDOWS.md).

```powershell
git clone <url-ssh-do-repositorio> ChessTier
```

## Como abrir o projeto

1. **Android Studio** Ladybug+ ou **IntelliJ** com plugin KMP
2. JDK **17+**
3. Para iOS: macOS + Xcode 15+ (`iosApp` gerado pelo wizard ou abra `composeApp` no Xcode via framework)
4. Sync Gradle na raiz

### Rodar

- **Android**: run configuration `composeApp` → emulador/dispositivo
- **iOS**: `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64` e target Xcode (ou Run no Android Studio em Mac)

### Versão de PC (simulador) e capturas de tela

```bash
./gradlew :composeApp:run           # abre o app no PC com o tabuleiro simulado
./gradlew :composeApp:desktopTest   # gera PNGs das telas em composeApp/build/screenshots
```

Créditos de peças e fonte: [`CREDITS.md`](CREDITS.md).

### Testes (sem SDK Android)

```bash
chmod +x gradlew
./gradlew :shared:jvmTest
```

Cobrem: regras (perft de referência, roque, en passant, promoção, SAN/PGN), protocolo FEN Chessnut, tabuleiro físico em etapas (capturas, roque com torre ou rei primeiro, lance errado do motor, tabuleiro girado), fim de partida (mate, afogamento, repetição tripla, material insuficiente), persistência local e Elo.

## Coach LLM

Interface: `CoachProvider` (`MockCoachProvider` offline, `LlmCoachProvider` HTTP OpenAI-compatible).

**Produção:** chame uma **Firebase Callable Function** com o FEN, lista de lances e fase (`OPENING` / `MIDDLEGAME` / `ENDGAME`). O app mostra dicas ao vivo em `TrainingFacade`.

Variáveis sugeridas (Functions, não no app):

- `OPENAI_API_KEY` ou provedor compatível
- `COACH_MODEL`

## Estrutura do repositório

```
composeApp/          # UI Compose (Android + iOS)
shared/              # Domínio compartilhado
desktop-prototype/   # MVP Python + web (referência BLE)
firebase/functions/  # Proxy LLM (roadmap)
```

## Roadmap

- [x] Chessnut Go no Android (BLE)
- [x] Lc0 + Maia 1100–1900 e Stockfish no aparelho
- [ ] iOS CoreBluetooth
- [ ] Callable Function `coachChat` + regras Firestore
- [ ] Sincronização offline-first (cache local + sync)
- [ ] Revisão multiponto com Stockfish na Function
- [ ] Widget de opening repertoire ligado aos erros recorrentes

## Licenças

Respeite licenças de **Stockfish** (GPL), **Lc0/Maia** (pesos/modelo) e do SDK Chessnut. Este código app é independente; não copiamos código GPL de conectores de terceiros.

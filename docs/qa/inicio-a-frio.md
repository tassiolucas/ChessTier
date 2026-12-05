# Início a frio: como medir (#707)

Meta: **< 2 s até o primeiro quadro com o app** no aparelho do Tássio.

## Passo a passo (emulador ou aparelho, APK debug)

```
adb shell am force-stop app.chesstier
adb logcat -c
adb shell am start -W -n app.chesstier/.MainActivity     # TotalTime = janela em branco (não é a meta)
sleep 5
adb logcat -d | grep -E "Startup |Fully drawn app.chesstier"
```

- `am start -W` (`TotalTime`/`WaitTime`) só vê o primeiro desenho da Activity, que é a **janela em branco** (a mesma marca `first-frame`).
- A meta é a linha `Fully drawn app.chesstier/.MainActivity: +Nms` (do `reportFullyDrawn`, chamado no primeiro desenho depois de publicar o facade) ou a marca `Startup first-content-frame +N ms`.
- Frio de verdade: `force-stop` antes (ou `pm clear` para o caso com semente). Anote 5 medidas e a mediana.

## Marcas do trace (`adb logcat -s ChessTier | grep Startup`, ms desde o início do processo)

| Marca | Thread | O que é |
|---|---|---|
| `application:onCreate` | main | processo pronto; nada além do trace |
| `activity:onCreate` | main | janela criada |
| `first-frame` | main | janela em branco desenhada |
| `firebase:start/end`, `facade:start/end`, `initialize:start/end` | `DefaultDispatcher-worker` | `AppStartup`, fora da Main |
| `facade-published` | main | a Activity recebe o facade e compõe o app |
| `first-content-frame` | main | primeiro quadro com o app (= `Fully drawn`) |

`first-content-frame − facade-published` é o que ainda cabe na Main (composição e primeiro layout). Se passar de ~300 ms no aparelho, o próximo suspeito é a primeira composição (fontes, imagens).

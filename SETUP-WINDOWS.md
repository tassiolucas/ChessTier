# Setup no Windows — ChessTier

Clone o repositório ChessTier na sua máquina.

## 1. Pré-requisitos

- [Git for Windows](https://git-scm.com/download/win)
- [Android Studio](https://developer.android.com/studio) (Ladybug ou mais recente) com **Kotlin Multiplatform** e **JDK 17+**
- (Opcional) [Stockfish](https://stockfishchess.org/download/) no PATH — só para testes JVM com motor real

## 2. Clonar nesta pasta

Abra **PowerShell** ou **Terminal**:

```powershell
New-Item -ItemType Directory -Force -Path "D:\Projetos"
Set-Location "D:\Projetos"

git clone <url-ssh-do-repositorio> ChessTier

Set-Location ".\ChessTier"
```

A autenticação usa a chave SSH já configurada para `github.com`.

## 3. Abrir no Android Studio

1. **File → Open**
2. Selecione a pasta **`ChessTier`** (a que contém `settings.gradle.kts`)
3. Aguarde o **Gradle Sync**
4. Run configuration **`composeApp`** → emulador ou celular USB

## 4. Testes rápidos (terminal na pasta do projeto)

```powershell
.\gradlew.bat :shared:jvmTest
```

## 5. Protótipo web/Python (PC, opcional)

```powershell
cd desktop-prototype
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
copy .env.example .env
python -m chesstier
```

Navegador: http://127.0.0.1:8765

## 6. Trabalhar com o Cursor nesta pasta

Depois do clone, no Cursor: **File → Open Folder** → a pasta `ChessTier` e continue pedindo alterações no chat (modo Agent).

## Firebase (issue #13)

O app roda sem Firebase. Para ligar:

1. No console do Firebase, crie o projeto **ChessTier** (plano Spark) e registre o app Android `chesstier.app` com o SHA-1/SHA-256 de debug (`./gradlew :composeApp:signingReport`).
2. Baixe o `google-services.json` e coloque em `composeApp/google-services.json` (fica fora do Git).
3. CI: crie o secret `GOOGLE_SERVICES_JSON` com o arquivo em base64 (`[Convert]::ToBase64String([IO.File]::ReadAllBytes("composeApp\google-services.json"))` no PowerShell). Os workflows decodificam o secret antes do build.
4. Remote Config: crie o parâmetro `config_test` com qualquer valor; o log mostra `Remote Config: config_test=…` ao abrir o app.

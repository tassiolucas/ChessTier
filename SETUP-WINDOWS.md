# Setup no Windows — ChessTer

Clone o repositório ChessTer na sua máquina.

## 1. Pré-requisitos

- [Git for Windows](https://git-scm.com/download/win)
- [Android Studio](https://developer.android.com/studio) (Ladybug ou mais recente) com **Kotlin Multiplatform** e **JDK 17+**
- (Opcional) [Stockfish](https://stockfishchess.org/download/) no PATH — só para testes JVM com motor real

## 2. Clonar nesta pasta

Abra **PowerShell** ou **Terminal**:

```powershell
New-Item -ItemType Directory -Force -Path "D:\Projetos"
Set-Location "D:\Projetos"

git clone <url-ssh-do-repositorio> ChessTer

Set-Location ".\ChessTer"
```

A autenticação usa a chave SSH já configurada para `github.com`.

## 3. Abrir no Android Studio

1. **File → Open**
2. Selecione a pasta **`ChessTer`** (a que contém `settings.gradle.kts`)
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
python -m chesster
```

Navegador: http://127.0.0.1:8765

## 6. Trabalhar com o Cursor nesta pasta

Depois do clone, no Cursor: **File → Open Folder** → a pasta `ChessTer` e continue pedindo alterações no chat (modo Agent).

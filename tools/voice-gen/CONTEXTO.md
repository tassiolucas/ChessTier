# Contexto: voz do coach do ChessTier (handoff de 06/11/2026)

Resumo da sessão no claude.ai (05–06/11/2026) para continuar no Claude Code local.
**Leia tudo antes de agir.** Regras do projeto continuam valendo (AGENTS.md, CLAUDE.md, ub-mode, código em inglês).

## Objetivo
Pré-gerar as falas do coach em MP3 com um modelo de voz **aberto** (Hugging Face), rodando **nesta máquina**
(oissatpc, Windows, **AMD RX 7900 XTX 24 GB**), subir os MP3 para o **Cloudflare R2** e o app baixar sob demanda.
Regra do Tássio: tudo que for pesado de processamento roda aqui no PC local, não na nuvem.

## Decisões já tomadas
- Hospedagem: **Cloudflare R2**, free tier (10 GB, 1M escritas, 10M leituras/mês, egress grátis).
  Conta e bucket já criados; alerta de uso por bytes de storage configurado (~9 GB).
  **Migração (02/12/2026, pedido do Tássio)**: todo o conteúdo do bucket `chesstier-videos` (2755 objetos, tamanho+ETag conferidos)
  foi copiado para o bucket **`chesstier-content`**, com as mesmas chaves (`assets.json`, `sarah/1`, `sarah/2`, `v1/...`).
  URL pública nova: `https://pub-8c0c94397695464aaca3878ae54a5c04.r2.dev` (a antiga, `https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev`,
  fica só como fallback por UMA versão do app: `R2Hosts.LEGACY`). `publish_pack.py` publica em `chesstier-content` pela variável
  **`R2_BUCKET_CONTENT`** (não lê mais `R2_BUCKET`).
  Não usar a URL `r2.dev` em produção (rate limited); usar Worker em `*.workers.dev` ou domínio próprio.
- Formato final: **MP3 mono, 24 kHz, 96 kbps** (64 kbps gerava estridência), com tratamento suave:
  `highpass=f=70,equalizer=f=250:t=q:w=1.0:g=2,equalizer=f=3500:t=q:w=1.2:g=-3,deesser=i=0.7,highshelf=f=5000:g=-7,lowpass=f=7000,loudnorm=I=-19:TP=-3:LRA=11`
  (**tratamento B**, escolha do Tássio em 30/11/2026, issue #652, AC-VOZ-09; fonte: `MP3_FILTER` em `generate_pack.py`, travado por teste.
  O filtro antigo, `highpass=f=70,equalizer=f=3500:t=q:w=1.2:g=-3,deesser=i=0.4,highshelf=f=7000:g=-5,lowpass=f=10000,loudnorm=...`, gerou o pacote `sarah/1`.
  Trocar o filtro muda os hashes (o hash leva a versão): sempre uma `voiceVersion` nova; a `sarah/2` é a da B.)
- Nome do arquivo = hash do conteúdo (coachId|voiceVersion|texto) + `manifest.json` versionado (ver issues).
- `coachId` só aceita `^[a-z0-9-]+$` (mesma regra do Worker e do `publish_pack.py`; `generate_pack.py` rejeita o resto).
- **Voz desejada**: garoto de ~19 anos, **masculino**, mineiro de BH, confiante, simpático, calmo e paciente,
  casual como amigo, voz clara com leve rouquidão, **não pode soar robótica nem estridente, nem sotaque de Portugal**.
- Texto **coloquial** ajuda muito ("Ih, Tássio...", "tá", "pra", "né", "pô").
- Pendente de decisão do Tássio: a coach atual é a **Lia** (mulher). Com voz masculina, criar um coach homem novo
  no registro (Coaches.kt) ou manter a Lia só em texto.
- ElevenLabs foi descartado por enquanto: ele quer modelos abertos.
- **Atualização (épico #562)**: o épico volta a usar o **ElevenLabs** (voz da Sarah). A linha acima fica como histórico da decisão de modelos abertos. O catálogo de falas (etapa 1, `catalog_falas.py`) não chama a API nem gasta créditos.

## O que foi testado (na VM da nuvem, só CPU, por isso qualidade/velocidade inferiores)
| Modelo | Licença | Resultado |
|---|---|---|
| Kokoro-82M (pf_dora, pm_alex) | Apache-2.0 | Metálico, robótico. Descartado. |
| Qwen3-TTS CustomVoice (Serena) | Apache-2.0 | Expressivo, mas sotaque de Portugal. Descartado. |
| Qwen3-TTS **VoiceDesign 1.7B** | Apache-2.0 | O 1º "garoto" agradou; versões BH ainda robóticas/estridentes (rodou em bf16 na CPU). |
| Chatterbox Multilingual | MIT | Ok com referência; referência sintética passa "cara de IA". |
| **F5-TTS pt-BR** (firstpixel) | CC-BY-NC-4.0 | **Escolhido para clonar.** Treinado só em pt-BR (~330 h). Funcionou (model `F5TTS_Base`). |
| Fish Audio S2 Pro | research/non-commercial | Não testado (5B, gated). Possível nesta GPU; testar em fish.audio. |
| Voxtral 4B TTS | CC-BY-NC-4.0 | Não clona voz na versão aberta; precisa vLLM (Linux). Descartado. |

Conclusão: o que mais tira a "cara de robô" é **clonar uma gravação humana real** (com autorização), não inventar a voz.

## Próximos passos (nesta máquina)
1. Instalar o driver **AMD Software: PyTorch on Windows Edition 7.2** (Adrenalin) e o PyTorch da AMD
   num env conda `chesstier-voz` (guia "ROCm for Radeon" para Windows). A placa aparece como `cuda` no PyTorch.
2. Rodar `setup_voz.ps1` (cria env se faltar, checa GPU, instala F5-TTS sem trocar o torch da AMD).
3. Tássio grava a referência: `refs/neutro.wav` (8–15 s, natural, sem eco) + `refs/neutro.txt` (texto exato).
   Opcional: `refs/animado.*` e `refs/brincando.*` (o script escolhe a referência pelo clima da fala).
4. `conda run -n chesstier-voz python clone_voice.py f5 out_f5` → ouvir `out_f5/_todas.mp3`.
   Comparar com `python clone_voice.py chatterbox out_cb` (pip install chatterbox-tts "setuptools<81").
5. Com a voz aprovada: seguir as issues de voz (catálogo de falas, pipeline com hash/manifest, upload R2, app).

## Detalhes técnicos que já custaram tempo
- F5 pt-BR: carregar com `F5TTS(model="F5TTS_Base", ckpt_file=hf_hub_download("firstpixel/F5-TTS-pt-br","pt-br/model_last.safetensors"))`.
  Texto em minúsculas e números por extenso (`clone_voice.py` já faz; "f3" → "f três").
- Chatterbox: o pacote `resemble-perth` quebra sem `setuptools<81`. Fine-tune pt-BR dedicado: `ResembleAI/Chatterbox-Multilingual-pt-br`.
- Qwen3-TTS VoiceDesign recria o timbre a cada chamada; para voz fixa, usar o clipe escolhido como referência
  de clonagem (Qwen3-TTS-1.7B-Base `generate_voice_clone`, F5 ou Chatterbox). `torch.manual_seed` deixa reproduzível.

## Backlog de issues (ainda não criadas no GitHub)
O script `create-voice-issues.sh` (enviado no chat) cria 7 issues: spike de modelo, catálogo de falas,
pipeline offline, infra R2, VoiceRepository KMP, sincronização fala/balão, falas dinâmicas.
Atualizar a issue 1 com a decisão: **F5-TTS pt-BR com referência humana**.

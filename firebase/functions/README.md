# Firebase Functions — proxy do coach LLM

Deploy recomendado para **não embutir API keys** no app mobile.

## `coachChat` (Callable)

Entrada:

```json
{ "fen": "...", "phase": "OPENING", "moveList": ["e2e4"], "profileSummary": "..." }
```

Saída:

```json
{ "text": "..." }
```

Configure secretos:

```bash
firebase functions:secrets:set OPENAI_API_KEY
```

Roadmap: gravar resumos no Firestore em `users/{uid}/notes`.

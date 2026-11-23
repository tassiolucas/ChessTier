#!/usr/bin/env python3
"""Catálogo de falas dos tutores para a voz da Sarah (épico #562, etapa 1).

Só lê arquivos do repositório; não usa rede, chave nem API (custo zero de créditos).
Reaproveita as regras de texto do app em ``voice_text.py`` (mesmo texto limpo do generate_pack).

    python tools/voice-gen/catalog_falas.py            # grava docs/voz/catalogo-falas.{json,md}
    python tools/voice-gen/catalog_falas.py --check    # falha se os arquivos gravados estão velhos

Fontes: bancos de frases (files/coach/<id>/pt-BR.json), tutor_lines.xml, strings.xml (falas de tutor e de NPC)
e as falas escritas em Kotlin (CoachLines, OpeningLines, TrainingFacade, TeachingMoment, razões, ideias de abertura).
A frequência é uma ESTIMATIVA pelo ritmo do diretor (não há telemetria): veja ``EVENTS_PER_GAME`` e o .md.
"""
from __future__ import annotations

import argparse
import html
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import voice_text as vt  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "composeApp/src/commonMain/composeResources"
KT = ROOT / "shared/src/commonMain/kotlin/app/chesstier"
OUT = ROOT / "docs/voz"

SCHEMA = 1
BASE_COVERAGE = 0.80  # o pacote base cobre ~80% dos usos esperados das falas pré-geráveis

# Ordem do andar (Roster); sarah é o andar 1. lia e phael são coaches escolhíveis, sem andar.
FLOOR_TUTORS = ["sarah", "raffi", "carol", "roberto", "lygia", "vitor", "kamila", "laura", "thiele", "igor", "raphael", "fabiano"]
PICKABLE = ["phael", "lia"]
PLAYER_COACH = {"phael", "lia"}

# Eventos esperados por partida (~30 lances do jogador). Estimativa pelas regras do CoachDirector
# (opinião a cada ~3 lances, elogio a cada 3, ensino a cada ~6, dica de fase a cada ~8, etc.).
EVENTS_PER_GAME = {
    "OPINION": 7.0, "CORRECT_FIRST": 2.0, "CORRECT_AGAIN": 1.0, "CORRECT_ACK": 1.5, "HANGING": 1.5,
    "PRAISE": 5.0, "EXPLAIN_CONCEPT": 3.0, "NAME_OPENING": 1.0, "WARN": 1.5, "MISSED": 1.0, "TEACH": 0.8,
    "BANTER": 0.5, "EXPLAIN_WHY": 2.0, "PHASE_TIP": 3.0, "PLAIN_COMMENT": 2.0,
    "OPPONENT_INTENT": 3.0, "OPPONENT_THREAT": 1.5, "OPPONENT_SLIP": 0.5,
    "START": 1.0, "RESUME": 0.15, "TAKEBACK": 0.2, "GAME_OVER": 1.0,
    "RECURRING_MISTAKE": 0.3, "IMPROVEMENT": 0.2, "SESSION_FOCUS": 0.3,
    "INTRODUCE_KNOWLEDGE": 0.8, "KNOWLEDGE_MASTERED": 0.2, "TIER_UP": 0.05,
    "REVIEW_RESULT": 1.0, "REVIEW_BEST": 0.8, "REVIEW_TURNING": 0.8, "REVIEW_FOCUS": 0.8, "REVIEW_MOMENT": 1.5,
}

# (tela, evento) de cada intenção do banco de frases.
INTENT_CONTEXT = {
    "OPINION": ("Partida", "comentário do lance a cada ~3 lances"),
    "CORRECT_FIRST": ("Partida", "1ª correção de um erro"),
    "CORRECT_AGAIN": ("Partida", "erro repetido (correção de novo)"),
    "CORRECT_ACK": ("Partida", "jogador corrigiu o erro"),
    "HANGING": ("Partida", "peça pendurada (aviso imediato)"),
    "PRAISE": ("Partida", "elogio ao lance"),
    "EXPLAIN_CONCEPT": ("Partida", "explica o conceito do lance"),
    "NAME_OPENING": ("Partida", "nome da abertura"),
    "WARN": ("Partida", "aviso de perigo"),
    "MISSED": ("Partida", "lance bom perdido"),
    "TEACH": ("Partida", "momento de ensino"),
    "BANTER": ("Partida", "brincadeira"),
    "EXPLAIN_WHY": ("Partida", "porquê de um lance fraco ou do melhor"),
    "PHASE_TIP": ("Partida", "dica da fase (abertura/meio/final)"),
    "PLAIN_COMMENT": ("Partida", "comentário simples sem análise"),
    "OPPONENT_INTENT": ("Partida", "lance do oponente (intenção)"),
    "OPPONENT_THREAT": ("Partida", "lance do oponente (ameaça)"),
    "OPPONENT_SLIP": ("Partida", "oponente errou"),
    "START": ("Partida", "início da partida"),
    "RESUME": ("Partida", "partida retomada"),
    "TAKEBACK": ("Partida", "lance desfeito"),
    "GAME_OVER": ("Partida", "fim da partida"),
    "RECURRING_MISTAKE": ("Partida", "erro recorrente (memória entre partidas)"),
    "IMPROVEMENT": ("Partida", "melhora em relação a partidas anteriores"),
    "SESSION_FOCUS": ("Partida", "foco da sessão"),
    "INTRODUCE_KNOWLEDGE": ("Partida", "apresenta um conhecimento novo"),
    "KNOWLEDGE_MASTERED": ("Partida", "conhecimento dominado"),
    "TIER_UP": ("Partida", "subiu de nível na árvore de conhecimentos"),
    "REVIEW_RESULT": ("Revisão", "resumo: resultado"),
    "REVIEW_BEST": ("Revisão", "resumo: melhor momento"),
    "REVIEW_TURNING": ("Revisão", "resumo: virada"),
    "REVIEW_FOCUS": ("Revisão", "resumo: foco para treinar"),
    "REVIEW_MOMENT": ("Revisão", "lance-chave da partida"),
}

# Espaços dinâmicos (Slots.kt) -> o que são.
SLOT_KIND = {"casa": "casa", "peca_art": "peça", "peca": "peça", "nome": "nome do jogador", "g": "gênero",
             "lance": "lance", "no_lance": "lance", "melhor": "lance", "numero": "número", "reason": "motivo",
             "why": "motivo", "motivo": "motivo", "reply": "lance", "target": "peça/casa", "best": "lance"}


def sha(text: str) -> str:
    import hashlib
    return hashlib.sha256(text.encode("utf-8")).hexdigest()[:10]


def freq_class(uses_per_100_games: float) -> str:
    if uses_per_100_games >= 40:
        return "alta"
    if uses_per_100_games >= 10:
        return "média"
    return "baixa"


class Line(dict):
    pass


def make(tutor, speaker, source, screen, event, text, *, kind="line", slots=(), dynamic=None, pack_kind=None,
         spoken_today=False, frequency=None, uses=None, group=None, role=None, once=False):
    spoken = vt.clean_for_speech(text)
    slots = sorted(set(slots))
    non_name = [s for s in slots if s != "nome"]
    if dynamic is None:
        dynamic = pack_kind == "outside" if pack_kind else bool(non_name)
    return Line(
        id="", tutor=tutor, speaker=speaker, role=role or ("coach" if tutor in PLAYER_COACH else "tutor"),
        kind=kind, source=source, screen=screen, event=event, text=text, spoken_text=spoken, chars=len(spoken),
        dynamic=bool(dynamic), slots=slots, slot_kinds=sorted({SLOT_KIND.get(s, s) for s in slots}),
        pack_kind=pack_kind, spoken_today=spoken_today, frequency=frequency, uses_per_100_games=uses,
        once=once, group=group,
    )


# ------------------------------------------------------------------ 1. bancos de frases

def bank_lines():
    spoken_intents = set(INTENT_CONTEXT)
    out = []
    for path in sorted((RES / "files/coach").glob("*/pt-BR.json")):
        coach, phrases = vt.load_bank(path)
        per_intent = Counter(p.intent for p in phrases)
        for p in phrases:
            screen, event = INTENT_CONTEXT[p.intent]
            slots = vt.slot_names(p.template)
            kind, _ = vt.spoken_text(p.template)
            events = EVENTS_PER_GAME[p.intent]
            uses = round(100 * events / per_intent[p.intent], 2)
            # Hoje só a Lia e o Phael falam em voz alta; no banco de opinião (Sarah e tutores) é só texto no balão (#259).
            spoken_today = coach in PLAYER_COACH
            line = make(coach, coach, f"files/coach/{coach}/pt-BR.json", screen, f"{event} [{p.intent}/{p.key}"
                        + ("" if p.tone == "_" else f"/{p.tone}") + "]", p.template,
                        slots=slots, pack_kind=kind, spoken_today=spoken_today, frequency=freq_class(uses), uses=uses,
                        group=f"bank:{p.intent}")
            line["intent"], line["key"], line["tone"] = p.intent, p.key, p.tone
            # O texto do catálogo é o que o app fala sem nome cadastrado (como no generate_pack) quando dá.
            if kind != vt.KIND_OUTSIDE:
                line["spoken_text"] = vt.spoken_text(p.template)[1]
                line["chars"] = len(line["spoken_text"])
            out.append(line)
    assert spoken_intents >= {i for l in out for i in [l["intent"]]}
    return out


# ------------------------------------------------------------------ 2. strings.xml / tutor_lines.xml

def read_strings():
    d = {}
    for f in ("strings.xml", "tutor_lines.xml"):
        raw = (RES / "values" / f).read_text(encoding="utf-8")
        for m in re.finditer(r'<string name="([^"]+)"[^>]*>(.*?)</string>', raw, re.S):
            text = html.unescape(m[2]).strip()
            if len(text) > 1 and text[0] == text[-1] == '"':
                text = text[1:-1]
            d[m[1]] = text.replace("\\'", "'").replace("\\n", " ")
    return d


def fmt_slots(text):
    """%1$s / %2$d -> espaços do catálogo (nome/número)."""
    kinds = []
    for m in re.finditer(r"%(\d+)\$([sd])", text):
        kinds.append("número" if m[2] == "d" else "nome/texto")
    return kinds


def string_lines(strings):
    out = []

    def add(key, tutor, speaker, screen, event, *, spoken_today=False, frequency, once=True, group, role=None):
        text = strings[key]
        fk = fmt_slots(text)
        line = make(tutor, speaker, f"values/{'tutor_lines' if key.startswith(('tutor_', 'intro_greeting_exam_', 'intro_greeting_') ) and key.split('_')[-1] in {n for n in FLOOR_TUTORS} | {'win','lose','challenge'} else 'strings'}.xml#{key}",
                    screen, event, text, slots=[f"%{i}" for i in range(len(fk))], dynamic=bool(fk), pack_kind="outside" if fk else "no_slot",
                    spoken_today=spoken_today, frequency=frequency, group=group, once=once, role=role)
        line["slot_kinds"] = sorted(set(fk))
        line["key"] = key
        out.append(line)

    # Apresentação do tutor (tela Intro): primeira vez e dia do desafio.
    for t in FLOOR_TUTORS:
        add(f"intro_greeting_{t}", t, t, "Apresentação do tutor", "abre o andar (1ª vez)", frequency="média", group="intro")
        add(f"intro_greeting_exam_{t}", t, t, "Apresentação do tutor", "dia do desafio (exame)", frequency="média", group="intro")
    for t in FLOOR_TUTORS[1:]:
        for ev, k in (("início do desafio", "challenge"), ("venceu o tutor", "win"), ("perdeu para o tutor", "lose")):
            add(f"tutor_{t}_{k}", t, t, "Desafio do tutor", ev, frequency="média", group="challenge")
    # Sarah: tutorial "Primeiros passos" (fala dela, Composable `Sarah(...)`), 1x por jogador novo.
    for key in sorted(strings):
        if re.match(r"fs_.*speech", key) or key in ("fs_capture_wrong", "fs_capture_right") or re.match(r"fs_setup_hint_", key) \
                or re.match(r"fs_capture_hint_\d_body", key) or key in ("fs_test_wrong_speech",):
            add(key, "sarah", "sarah", "Lições: Primeiros passos", key.replace("fs_", "").replace("_", " "), frequency="alta", group="first-steps")
    # Sarah: treino e lições (frases curtas de enunciado).
    for key in sorted(strings):
        m = re.match(r"opponent_(\w+)_training_line$", key)
        if m:
            add(key, m[1], m[1], "Treino", "frase do tutor na tela de treino", frequency="média", group="training")
        m = re.match(r"lesson_(\w+?)_\d_prompt$", key)
        if m:
            add(key, m[1], m[1], "Lições", "enunciado da lição", frequency="média", group="lesson-prompt")
    for key, ev in (("lesson_puzzle_prompt", "enunciado do quebra-cabeça"), ("lesson_hint", "dica na lição")):
        add(key, "all", "all", "Lições", ev, frequency="alta" if key == "lesson_puzzle_prompt" else "média", once=False, group="lesson-prompt")
    for key in ("lesson_puzzle_hint_theme", "lesson_puzzle_hint_piece", "lesson_puzzle_hint_path"):
        add(key, "all", "all", "Lições", "dica do quebra-cabeça", frequency="média", once=False, group="lesson-hint")
    # Despedida da insígnia.
    for key in sorted(strings):
        m = re.match(r"badge_farewell_(\w+)$", key)
        if m:
            tutor = m[1] if m[1] in FLOOR_TUTORS else "all"
            add(key, tutor, tutor, "Insígnia", "despedida ao vencer o tutor", frequency="baixa", group="badge")
    add("elo_celebration_ceiling", "all", "all", "Partida", "teto de Elo (precisa vencer o tutor)", frequency="baixa", once=False, group="elo")
    # NPCs: moradores de cada andar (challenge/win/lose). Falam como o NPC, não como o tutor.
    for floor, tutor in enumerate(FLOOR_TUTORS, start=1):
        for slot in "abcd":
            name = strings.get(f"npc_f{floor}_{slot}_name", slot)
            for ev, k in (("início da partida do NPC", "challenge"), ("jogador venceu o NPC", "win"), ("jogador perdeu para o NPC", "lose")):
                key = f"npc_f{floor}_{slot}_{k}"
                add(key, tutor, f"{tutor}_{slot}", f"Lições: partida com NPC ({name})", ev, frequency="baixa", group="npc", role="npc")
    return out


# ------------------------------------------------------------------ 3. falas escritas em Kotlin

# (arquivo, trecho que precisa existir no fonte, tutor, tela, evento, texto, slots, spoken_today, frequência, uma_vez)
# Os trechos são conferidos contra o fonte a cada execução: se alguém mudar a fala, o script avisa.
KOTLIN = [
    ("coach/director/CoachLines.kt", "Olhe para $article de $square.", "Lições/Partida", "tentar de novo: dica 1 (qual peça)",
     "Olhe para {peca_art} de {casa}.", ["peca_art", "casa"], True, "média"),
    ("coach/director/CoachLines.kt", "Pense num lance que $it.", "Lições/Partida", "tentar de novo: dica 2 (ideia)",
     "Pense num lance que {motivo}.", ["motivo"], True, "média"),
    ("coach/director/CoachLines.kt", "Procure um lance que ajude mais as suas peças.", "Lições/Partida", "tentar de novo: dica 2 sem motivo",
     "Procure um lance que ajude mais as suas peças.", [], True, "baixa"),
    ("coach/director/CoachLines.kt", "Veja a seta: é este lance.", "Lições/Partida", "tentar de novo: dica 3 (seta)",
     "Veja a seta: é este lance.", [], True, "média"),
    ("coach/director/CoachLines.kt", "Isso! Você achou sozinho um lance bom.", "Partida", "tentar de novo: acertou sem dica",
     "Isso! Você achou sozinho um lance bom.", [], True, "média"),
    ("coach/director/CoachLines.kt", "Muito bem! Com a dica, você achou um lance bom.", "Partida", "tentar de novo: acertou com dica",
     "Muito bem! Com a dica, você achou um lance bom.", [], True, "média"),
    ("coach/director/CoachLines.kt", "Ainda não foi esse. O melhor era $bestSan, porque", "Partida", "tentar de novo: errou de novo",
     "Ainda não foi esse. O melhor era {melhor}, porque {motivo}.", ["melhor", "motivo"], True, "baixa"),
    ("coach/director/CoachLines.kt", "Cuidado! O adversário ameaça dar mate no seu rei, em ${t.target}.", "Partida", "alerta de ameaça: mate",
     "Cuidado! O adversário ameaça dar mate no seu rei, em {casa}.", ["casa"], True, "baixa"),
    ("coach/director/CoachLines.kt", "Cuidado! O adversário ameaça levar a peça em ${t.target}.", "Partida", "alerta de ameaça: peça",
     "Cuidado! O adversário ameaça levar a peça em {casa}.", ["casa"], True, "média"),
    ("coach/director/CoachLines.kt", "Calma, ele não ameaça nada agora.", "Partida", "pergunta \"o que ele ameaça?\": nada",
     "Calma, ele não ameaça nada agora.", [], True, "baixa"),
    ("coach/director/CoachLines.kt", "Ele ameaça dar mate no seu rei, em ${t.target}.", "Partida", "pergunta \"o que ele ameaça?\": mate",
     "Ele ameaça dar mate no seu rei, em {casa}.", ["casa"], True, "baixa"),
    ("coach/director/CoachLines.kt", "Ele ameaça levar a peça em ${t.target}.", "Partida", "pergunta \"o que ele ameaça?\": peça",
     "Ele ameaça levar a peça em {casa}.", ["casa"], True, "baixa"),
    ("coach/director/CoachLines.kt", "Isso! Ele não ameaça nada agora.", "Partida", "adivinhar a ameaça: certo (nada)",
     "Isso! Ele não ameaça nada agora.", [], True, "baixa"),
    ("coach/director/CoachLines.kt", "Isso! É em ${t.target} mesmo que ele ameaça.", "Partida", "adivinhar a ameaça: certo",
     "Isso! É em {casa} mesmo que ele ameaça.", ["casa"], True, "baixa"),
    ("coach/director/CoachLines.kt", "Não é aí. ", "Partida", "adivinhar a ameaça: errado (+ resposta)",
     "Não é aí. {resposta da ameaça}", ["resposta"], True, "baixa"),
    ("coach/director/TeachingMoment.kt", "Com ${sans[0]}, eu capturo ${article(captured)} que ficou sem defesa em ${first.to}.", "Partida",
     "momento de ensino: a resposta que pune (captura de peça solta)", "Com {lance}, eu capturo {peca_art} que ficou sem defesa em {casa}.",
     ["lance", "peca_art", "casa"], True, "média"),
    ("coach/director/TeachingMoment.kt", "Com ${sans[0]}, eu ganho ${article(captured)} em ${first.to}.", "Partida",
     "momento de ensino: a resposta que pune (ganha peça)", "Com {lance}, eu ganho {peca_art} em {casa}.", ["lance", "peca_art", "casa"], True, "média"),
    ("coach/director/TeachingMoment.kt", "Com ${sans[0]}, é xeque-mate.", "Partida", "momento de ensino: mate",
     "Com {lance}, é xeque-mate.", ["lance"], True, "baixa"),
    ("coach/director/TeachingMoment.kt", "Eu respondo ${sans[0]} e depois ${sans[1]}, e sua posição fica difícil.", "Partida",
     "momento de ensino: sequência de 2 lances", "Eu respondo {lance} e depois {lance}, e sua posição fica difícil.", ["lance"], True, "média"),
    ("coach/director/TeachingMoment.kt", "Eu respondo ${sans[0]} e sua posição fica difícil.", "Partida",
     "momento de ensino: 1 lance", "Eu respondo {lance} e sua posição fica difícil.", ["lance"], True, "média"),
    ("coach/director/TeachingMoment.kt", "O melhor era ${article(better.best.piece)} para ${better.best.to}, que $reason.", "Partida",
     "momento de ensino: o melhor lance (+ explicação)", "O melhor era {peca_art} para {casa}, que {motivo}.", ["peca_art", "casa", "motivo"], True, "média"),
    ("TrainingFacade.kt", "Tabuleiro conectado.", "Partida", "tabuleiro Chessnut conectado (posição inicial)",
     "Tabuleiro conectado. Já está na posição inicial: escolha a cor e começamos.", [], True, "baixa"),
    ("TrainingFacade.kt", "Arrume a posição inicial nas casas acesas e escolha a cor.", "Partida", "tabuleiro Chessnut conectado (a arrumar)",
     "Tabuleiro conectado. Arrume a posição inicial nas casas acesas e escolha a cor.", [], True, "baixa"),
    ("TrainingFacade.kt", "Tudo pronto. Escolha a cor e começamos.", "Partida", "tabuleiro arrumado", "Tudo pronto. Escolha a cor e começamos.", [], True, "baixa"),
    ("TrainingFacade.kt", "O tabuleiro desconectou. Seguimos na tela: toque na peça e depois na casa.", "Partida", "tabuleiro desconectou",
     "O tabuleiro desconectou. Seguimos na tela: toque na peça e depois na casa.", [], True, "baixa"),
    ("TrainingFacade.kt", "Coloque as peças nas casas acesas e a gente continua.", "Partida", "tabuleiro fora de sincronia",
     "Coloque as peças nas casas acesas e a gente continua.", [], True, "baixa"),
    ("TrainingFacade.kt", "Comece uma partida pelo menu e eu te dou dicas a cada lance.", "Partida", "sem partida em andamento",
     "Comece uma partida pelo menu e eu te dou dicas a cada lance.", [], True, "baixa"),
    ("TrainingFacade.kt", "Agora não dá para voltar. Espere a sua vez ou o oponente terminar o lance.", "Partida", "voltar lance fora da vez",
     "Agora não dá para voltar. Espere a sua vez ou o oponente terminar o lance.", [], True, "baixa"),
    ("TrainingFacade.kt", "Bom te ver de volta. Pronto para mais uma?", "Partida", "abrir o app (jogador que já conhece o tutor)",
     "Bom te ver de volta. Pronto para mais uma?", [], False, "alta"),
    ("TrainingFacade.kt", "Prazer em te conhecer. Faça qualquer lance e eu vou ensinando no caminho.", "Partida", "1ª partida com o tutor (apresentação)",
     "Prazer em te conhecer. Faça qualquer lance e eu vou ensinando no caminho.", [], False, "média"),
    ("TrainingFacade.kt", "Mova a peça indicada.", "Partida", "lance do oponente no tabuleiro físico",
     "Mova a peça indicada.", [], True, "alta"),
    ("TrainingFacade.kt", "Lance desfeito.", "Partida", "lance desfeito", "Lance desfeito.", [], True, "baixa"),
    ("TrainingFacade.kt", "Confira a posição no tabuleiro.", "Partida", "peça não reconhecida / vez errada", "Confira a posição no tabuleiro.", [], True, "baixa"),
    ("TrainingFacade.kt", "Última partida terminada (${session.result ?: \"*\"}). Escolha a cor e começamos outra.", "Partida",
     "abrir o app com a última partida já terminada", "Última partida terminada ({resultado}). Escolha a cor e começamos outra.", ["resultado"], True, "baixa"),
    ("TrainingFacade.kt", "Fim de partida: $result", "Partida", "fim da partida (resultado)", "Fim de partida: {resultado} ({motivo}).", ["resultado", "motivo"], True, "alta"),
    ("coach/LessonCoach.kt", "A partida acabou. Revise se o rei ficou seguro", "Revisão", "revisão simples (sem banco de frases)",
     "A partida acabou. Revise se o rei ficou seguro, se as peças menores saíram e se algum peão podia correr.", [], True, "baixa"),
]

# Sarah: banco de abertura de partida (OpeningLines.kt). Lido do próprio fonte.
FRAGMENTS = [
    # (arquivo, trecho, descrição, texto)  -- peças que entram dentro de outras falas ({motivo}, {peca_art}...)
]


def kotlin_lines():
    out, missing = [], []
    for (rel, needle, screen, event, text, slots, spoken, freq) in KOTLIN:
        if needle not in (KT / rel).read_text(encoding="utf-8"):
            missing.append((rel, needle))
        line = make("all", "all", f"shared/.../{rel}", screen, event, text, slots=slots, spoken_today=spoken,
                    frequency=freq, pack_kind="outside" if [s for s in slots] else "no_slot", group="kotlin")
        out.append(line)
    # Sarah: falas de abertura da partida.
    src = (KT / "coach/director/OpeningLines.kt").read_text(encoding="utf-8")
    block = re.search(r"private val sarah = listOf\((.*?)\n    \)", src, re.S)
    sarah_lines = re.findall(r'"([^"]+)"', block[1])
    for i, text in enumerate(sarah_lines):
        out.append(make("sarah", "sarah", "shared/.../coach/director/OpeningLines.kt", "Partida", "início da partida (depois da apresentação)", text,
                        pack_kind="no_slot", spoken_today=False, frequency="alta", uses=round(100 / len(sarah_lines), 2), group="opening-lines"))
    # Fragmentos que entram dentro de outras falas (não são falas sozinhas).
    frag_src = {
        "coach/writer/BetterReasons.kt": r'Concept\.\w+ to "([^"]+)"',
        "coach/writer/SpokenReasons.kt": r'-> "([^"$]+)"',
        "coach/director/CoachLines.kt": r'PieceType\.\w+ -> "([^"]+)"',
    }
    for rel, rx in frag_src.items():
        for text in re.findall(rx, (KT / rel).read_text(encoding="utf-8")):
            out.append(make("all", "all", f"shared/.../{rel}", "Partida", "trecho que preenche {motivo}/{peca_art} de outra fala", text,
                            kind="fragment", pack_kind="no_slot", dynamic=True, frequency="média", group="fragment"))
    ideas = json.loads((RES / "files/openings/ideas.json").read_text(encoding="utf-8"))
    for fam in ideas["families"]:
        for side in ("white", "black"):
            out.append(make("all", "all", "files/openings/ideas.json", "Partida", f"ideia da abertura ({fam['family']}, {side}) anexada ao nome",
                            fam[side], kind="fragment", pack_kind="no_slot", dynamic=False, frequency="baixa", group="opening-ideas"))
    if missing:
        raise SystemExit("Fala mudou no Kotlin; atualize KOTLIN em catalog_falas.py:\n" + "\n".join(f"  {r}: {n}" for r, n in missing))
    return out


# ------------------------------------------------------------------ montagem

def assign_ids_and_frequency(lines):
    counters = Counter()
    for l in lines:
        base = f"{l['tutor']}.{l['group'].replace(':', '.')}"
        if "key" in l and l.get("intent"):
            base = f"{l['tutor']}.bank.{l['intent'].lower()}.{l['key']}" + ("" if l["tone"] == "_" else f".{l['tone']}")
        elif "key" in l:
            base = f"{l['tutor']}.{l['key']}" if l["tutor"] in l["key"] else f"{l['tutor']}.{l['group']}.{l['key']}"
        counters[base] += 1
        l["id"] = f"{base}.{counters[base]:02d}"
    ids = [l["id"] for l in lines]
    assert len(ids) == len(set(ids)), "ids duplicados"


def assign_packs(lines):
    """Pacote por tutor: dinâmicas à parte; pré-gerável por uso esperado (Pareto) = base; o resto, sob demanda."""
    by_tutor = defaultdict(list)
    for l in lines:
        if l["kind"] == "line":
            by_tutor[l["tutor"]].append(l)
    for tutor, ls in by_tutor.items():
        pre = [l for l in ls if not l["dynamic"]]
        for l in ls:
            l["pack"] = "dinamica" if l["dynamic"] else None
        # Falas únicas por jogador (apresentação, tutorial, abertura) entram no base do tutor: tocam logo no 1º contato.
        once_groups = {"intro", "first-steps", "opening-lines", "challenge"}
        for l in pre:
            if l["group"] in once_groups:
                l["pack"] = "base"
        game = [l for l in pre if l["pack"] is None and l["uses_per_100_games"] is not None]
        groups = defaultdict(list)
        for l in game:
            groups[l["group"]].append(l)
        ranked = sorted(groups.items(), key=lambda kv: -kv[1][0]["uses_per_100_games"])
        total = sum(l["uses_per_100_games"] for l in game) or 1
        acc = 0.0
        for g, gl in ranked:
            for l in gl:
                l["pack"] = "base" if acc / total < BASE_COVERAGE else "sob_demanda"
            acc += sum(l["uses_per_100_games"] for l in gl)
        for l in pre:
            if l["pack"] is None:
                l["pack"] = "sob_demanda"
    return lines


def build():
    strings = read_strings()
    lines = bank_lines() + string_lines(strings) + kotlin_lines()
    # Falas comuns (tutor "all") valem para a voz de qualquer tutor: contadas à parte e somadas ao pacote da Sarah.
    for l in lines:
        if l["frequency"] is None:
            l["frequency"] = freq_class(l["uses_per_100_games"] or 0)
    assign_ids_and_frequency(lines)
    assign_packs(lines)
    return lines


def n(x):
    return f"{x:,}".replace(",", ".")


def pct(a, b):
    return f"{100 * a / b:.0f}%" if b else "0%"


def summarize(lines):
    real = [l for l in lines if l["kind"] == "line"]
    frags = [l for l in lines if l["kind"] == "fragment"]

    def agg(ls):
        dyn = [l for l in ls if l["dynamic"]]
        return {
            "falas": len(ls), "caracteres": sum(l["chars"] for l in ls),
            "dinamicas": len(dyn), "caracteres_dinamicas": sum(l["chars"] for l in dyn),
            "estaticas": len(ls) - len(dyn),
            "base": sum(1 for l in ls if l.get("pack") == "base"),
            "caracteres_base": sum(l["chars"] for l in ls if l.get("pack") == "base"),
            "sob_demanda": sum(1 for l in ls if l.get("pack") == "sob_demanda"),
            "caracteres_sob_demanda": sum(l["chars"] for l in ls if l.get("pack") == "sob_demanda"),
            "vocativo_sem_nome": sum(1 for l in ls if l.get("pack_kind") == "vocative_free"),
            "ja_falada_hoje": sum(1 for l in ls if l["spoken_today"]),
        }

    per = {}
    for t in ["all"] + FLOOR_TUTORS + PICKABLE:
        tl = [l for l in real if l["tutor"] == t and l["role"] != "npc"]
        if tl:
            per[t] = agg(tl)
    npcs = {}
    for t in FLOOR_TUTORS:
        nl = [l for l in real if l["tutor"] == t and l["role"] == "npc"]
        npcs[t] = agg(nl)
    sarah_plus_common = agg([l for l in real if l["tutor"] in ("sarah", "all") and l["role"] != "npc"])
    return {
        "total": agg(real), "por_tutor": per, "npcs_por_andar": npcs,
        "npcs_total": agg([l for l in real if l["role"] == "npc"]), "sarah_mais_comuns": sarah_plus_common,
        "fragmentos": {"total": len(frags), "caracteres": sum(l["chars"] for l in frags)},
        "frequencia": dict(Counter(l["frequency"] for l in real)),
        "por_fonte": {g: {"falas": len(ls), "caracteres": sum(l["chars"] for l in ls)}
                      for g, ls in sorted(group_by(real, "group").items())},
    }


def group_by(ls, key):
    d = defaultdict(list)
    for l in ls:
        d[l[key]].append(l)
    return d


def git_head():
    import subprocess
    try:
        return subprocess.run(["git", "-C", str(ROOT), "rev-parse", "--short", "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
    except Exception:
        return "?"


def render_md(data):
    s, per = data["summary"], data["summary"]["por_tutor"]
    t = s["total"]
    sp, sc = per["sarah"], s["sarah_mais_comuns"]
    L = []
    w = L.append
    w("# Catálogo de falas dos tutores (voz da Sarah, épico #562, etapa 1)\n")
    w(f"Gerado por `tools/voice-gen/catalog_falas.py` a partir do commit `{data['sourceCommit']}`. "
      "**Não chama o ElevenLabs nem gasta créditos**: só lê o repositório. Dados completos em `catalogo-falas.json` "
      "(uma entrada por fala: id, tutor, contexto, texto, dinâmica, frequência).\n")
    w("## Resumo\n")
    w(f"- **{t['falas']} falas** e **{n(t['caracteres'])} caracteres** no total (texto limpo como o app fala; dinâmicas contadas pelo molde, sem os espaços preenchidos).")
    w(f"- **Dinâmicas** (com casa, peça, lance, número, motivo etc.): {t['dinamicas']} falas ({pct(t['dinamicas'], t['falas'])}), "
      f"{n(t['caracteres_dinamicas'])} caracteres ({pct(t['caracteres_dinamicas'], t['caracteres'])}). "
      f"Fixas: {t['estaticas']}. Vocativo `{{nome}}` sozinho conta como fixa (versão sem nome, como no `generate_pack`): {t['vocativo_sem_nome']} falas.")
    w(f"- **Falas hoje em voz alta (TTS)**: {t['ja_falada_hoje']}; o resto só aparece no balão ou na tela. "
      "Hoje o banco de opinião (Sarah e os 11 tutores) é só texto (#259); só Lia e Phael falam em voz alta.")
    w(f"- **Sarah** (própria): {sp['falas']} falas, {n(sp['caracteres'])} caracteres; com as {per['all']['falas']} falas comuns a todos os tutores: "
      f"**{sc['falas']} falas, {n(sc['caracteres'])} caracteres**.")
    w(f"- Fragmentos que entram dentro de outras falas (razões, nomes de peça, ideias de abertura): {s['fragmentos']['total']} trechos, "
      f"{n(s['fragmentos']['caracteres'])} caracteres, fora da conta acima.")
    w(f"- Frequência estimada: {', '.join(f'{k} {v}' for k, v in sorted(s['frequencia'].items()))}.\n")
    w("## Por tutor\n")
    w("| Tutor | Falas | Caracteres | Dinâmicas | Chars dinâmicas | Fixas | Base | Chars base | Sob demanda | Chars sob demanda |")
    w("|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|")
    for name, a in per.items():
        label = "comuns (todos os tutores)" if name == "all" else name.capitalize() + (" (coach)" if name in PICKABLE else "")
        w(f"| {label} | {a['falas']} | {a['caracteres']} | {a['dinamicas']} | {a['caracteres_dinamicas']} | {a['estaticas']} | "
          f"{a['base']} | {a['caracteres_base']} | {a['sob_demanda']} | {a['caracteres_sob_demanda']} |")
    npc_all = s["npcs_total"]
    w(f"| NPCs (12 andares, voz do NPC) | {npc_all['falas']} | {npc_all['caracteres']} | {npc_all['dinamicas']} | {npc_all['caracteres_dinamicas']} | {npc_all['estaticas']} | "
      f"{npc_all['base']} | {npc_all['caracteres_base']} | {npc_all['sob_demanda']} | {npc_all['caracteres_sob_demanda']} |")
    w(f"| **Total** | **{t['falas']}** | **{t['caracteres']}** | **{t['dinamicas']}** | **{t['caracteres_dinamicas']}** | **{t['estaticas']}** | "
      f"**{t['base']}** | **{t['caracteres_base']}** | **{t['sob_demanda']}** | **{t['caracteres_sob_demanda']}** |\n")
    w("A linha NPCs entra no total da tabela. Detalhe por andar (moradores, 4 por andar; `challenge`/`win`/`lose` cada um; falam com a voz do NPC, não a do tutor):\n")
    w("| Andar (tutor) | Falas de NPC | Caracteres |")
    w("|---|---:|---:|")
    for tname, a in s["npcs_por_andar"].items():
        w(f"| {tname.capitalize()} | {a['falas']} | {a['caracteres']} |")
    npc_total = (sum(a["falas"] for a in s["npcs_por_andar"].values()), sum(a["caracteres"] for a in s["npcs_por_andar"].values()))
    w(f"| **Total** | **{npc_total[0]}** | **{npc_total[1]}** |\n")
    w("## Proposta de pacotes\n")
    w("Regras (aplicadas por tutor, em `assign_packs`):\n")
    w("1. **Dinâmicas** (peça, casa, lance, número, motivo, gênero, nome no meio da frase): não dá para pré-gerar uma por uma; ficam em texto até decidirmos como falar (veja \"Decisões em aberto\").")
    w("2. **Base**: falas fixas que todo jogador ouve cedo (apresentação, desafio, tutorial da Sarah, abertura de partida) mais as fixas de partida/revisão "
      f"mais usadas, em ordem de uso esperado por partida, até cobrir **{int(BASE_COVERAGE * 100)}%** dos usos esperados. O app pré-baixa só isso do tutor atual.")
    w("Os bancos dos tutores (exceto Lia e Phael) são pequenos (~100 falas): quase tudo vira base; o corte só separa o que quase nunca toca.")
    w("3. **Sob demanda**: o resto das fixas, baixado na primeira vez que a fala é pedida (cai para texto sem rede).\n")
    w(f"**Sarah**: base = {sp['base']} falas / {sp['caracteres_base']} caracteres; sob demanda = {sp['sob_demanda']} falas / {sp['caracteres_sob_demanda']} caracteres; "
      f"dinâmicas = {sp['dinamicas']} falas / {sp['caracteres_dinamicas']} caracteres. "
      f"Somando as comuns: base {sc['base']} falas / {sc['caracteres_base']} caracteres; sob demanda {sc['sob_demanda']} / {sc['caracteres_sob_demanda']}.\n")
    w("Por origem (todos os tutores):\n")
    w("| Origem | Falas | Caracteres |")
    w("|---|---:|---:|")
    for g, a in s["por_fonte"].items():
        w(f"| `{g}` | {a['falas']} | {a['caracteres']} |")
    w("\n## Custo de créditos (estimativa, sem gastar nada)\n")
    w("O ElevenLabs cobra por caractere gerado. Como ordem de grandeza, 1 caractere ≈ 1 crédito nos modelos padrão (**confirmar no plano e no modelo do eleven_v4**; "
      "as tags de expressão também contam). Pelos números acima:\n")
    w("- Amostra de 10 falas da Sarah: depende da escolha das 10 (etapa 2); cada fala custa seus caracteres, em média ~64.")
    w(f"- Pacote base da Sarah: ~{sc['caracteres_base']} caracteres (≈ {sc['caracteres_base']} créditos, com as comuns).")
    w(f"- Sarah inteira pré-gerável (base + sob demanda): ~{sc['caracteres_base'] + sc['caracteres_sob_demanda']} caracteres.")
    w(f"- Os 11 tutores restantes + Lia + Phael pré-gerável: ver tabela (colunas Base e Sob demanda).\n")
    w("## Onde o TTS é chamado hoje\n")
    w("Uma única porta: `TrainingFacade.say()` (`shared/.../TrainingFacade.kt`, ~linha 1485) chama `speech.speak(text, priority)` quando `aloud` é verdadeiro. Daí:\n")
    w("1. `SpeechQueue.speak()` (`shared/.../speech/SpeechQueue.kt`): limpa o texto (`cleanForSpeech`), respeita mudo e prioridade, e chama o motor.")
    w("2. `PackSpeechEngine.speak()` (`shared/.../speech/pack/PackSpeechEngine.kt`): se a fala está no pacote de MP3 baixado do R2 (`VoicePackRepository.lookup`), toca o MP3; senão delega ao TTS da plataforma. "
      "É o encaixe natural da voz da Sarah (etapa 4).")
    w("3. Motores de plataforma: `AndroidSpeechEngine` (`TextToSpeech`, `shared/src/androidMain/.../speech/AndroidSpeechEngine.kt`), "
      "`IosSpeechEngine` (`AVSpeechSynthesizer`, `shared/src/iosMain/.../speech/IosSpeechEngine.kt`) e `NoopSpeechEngine` (desktop e testes).")
    w("4. Montagem: `AndroidFacade.kt` e `IosFacade.kt` criam `SpeechQueue(PackSpeechEngine(<motor da plataforma>, voicePack, <player>))` (`composeApp/src/androidMain|iosMain/.../ui/`).")
    w("5. Quem decide **o que** falar: `TrainingFacade.speak(spec)` (diretor + redator) e `say(...)` com textos fixos; `CoachPersona.speaksAloud(intent)` (`coach/CoachVoice.kt`) "
      "deixa o banco de opinião só em texto (#259). Fala em voz alta hoje: Lia e Phael (pacote do Phael no R2) e as falas fixas acima marcadas `spoken_today`.")
    w("6. Fora do `say()` (só texto, sem TTS): apresentação do tutor (`IntroScreen`), tutorial Primeiros passos (`Sarah(...)` em `FirstStepsScreen`), "
      "falas de treino/lições e de NPC. Elas entram no catálogo porque o épico quer a voz da Sarah nelas também.\n")
    w("Para remover o TTS (etapa 6): `AndroidSpeechEngine`, `IosSpeechEngine`, `NoopSpeechEngine` como fallback, `VoiceSpec`/`CoachVoice.toVoiceSpec` (tom e velocidade só existem para o TTS) e o `delegate` do `PackSpeechEngine`.\n")
    w("## Decisões em aberto (para o Tássio, etapa 2)\n")
    w(f"- **Falas dinâmicas** ({t['dinamicas']} falas, {pct(t['dinamicas'], t['falas'])}): ficam em texto, ou geramos em tempo real pela API (custo recorrente), "
      "ou montamos a fala por segmentos (frase + peça + casa pré-gerados)? Hoje 64 casas × 6 peças cobrem peça e casa, mas lance, número e motivo não.")
    w("- **Voz**: o `voice_id` RGymW84CSmfVugnA5tvA do épico é provável, não confirmado. Não foi usado.")
    w("- **Tutores além da Sarah**: o épico fala em pacote por tutor; a voz dos outros 11 e dos NPCs é a mesma da Sarah ou outra? Muda o custo (tabela acima).")
    w("- **Lia e Phael** têm bancos grandes (~700 falas, mais de 80% dos caracteres de tutores) e hoje são os únicos com TTS em partida. Entram na voz da Sarah?")
    w("- `tools/voice-gen/CONTEXTO.md` diz que o ElevenLabs foi descartado e o `README.md` documenta o fluxo ElevenLabs; o épico #562 reverte isso. Vale alinhar a documentação.\n")
    w("## Como a frequência foi estimada\n")
    w("Não há telemetria de falas. Cada intenção tem um número de eventos por partida de ~30 lances do jogador (`EVENTS_PER_GAME`, derivado das regras do `CoachDirector`: "
      "opinião a cada ~3 lances, elogio a cada 3, ensino a cada ~6, dica de fase a cada ~8, uma abertura e um fim por partida). "
      "A chance de uma fala é o número de eventos dividido pelo número de falas da mesma intenção do tutor (sorteio uniforme). "
      "Alta ≥ 40 usos por 100 partidas, média ≥ 10, baixa abaixo disso. Falas únicas por jogador (apresentação, tutorial, desafio) têm frequência atribuída à mão. "
      "Troque os números se houver telemetria.\n")
    w("## Fora do catálogo (e por quê)\n")
    w("- Títulos, botões, rótulos e descrições de tela em `strings.xml` (não são falas do tutor).")
    w("- Textos da Academia (`academy_*_strings.xml`, `fichas.json`): conteúdo de leitura, não fala de tutor. Se o Tássio quiser a Sarah lendo, vira outra etapa.")
    w("- `MockCoachProvider` e `LlmCoachProvider` (textos de teste ou gerados por LLM em tempo real).")
    w("- Mensagens de status do motor (`event.detail[\"message\"]`) e `Lance X recebido`: vêm do motor, não de texto fixo do tutor.")
    w("- Vídeos de apresentação dos tutores (áudio dentro do filme).")
    return "\n".join(L) + "\n"


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="não grava; sai com 1 se os arquivos estão desatualizados")
    args = ap.parse_args()
    lines = build()
    summary = summarize(lines)
    for l in lines:
        l.pop("group_key", None)
    data = {"schema": SCHEMA, "sourceCommit": git_head(), "baseCoverage": BASE_COVERAGE, "eventsPerGame": EVENTS_PER_GAME,
            "summary": summary, "lines": [dict(l) for l in lines]}
    js = json.dumps(data, ensure_ascii=False, indent=1) + "\n"
    md = render_md(data)
    if args.check:
        same = (OUT / "catalogo-falas.json").exists() and (OUT / "catalogo-falas.json").read_text(encoding="utf-8").replace(data["sourceCommit"], "") == js.replace(data["sourceCommit"], "")
        sys.exit(0 if same else 1)
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "catalogo-falas.json").write_text(js, encoding="utf-8")
    (OUT / "catalogo-falas.md").write_text(md, encoding="utf-8")
    t = summary["total"]
    print(f"{t['falas']} falas, {t['caracteres']} caracteres, {t['dinamicas']} dinâmicas -> {OUT}")


if __name__ == "__main__":
    main()

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import voice_text as vt  # noqa: E402


class CleanForSpeechParityTest(unittest.TestCase):
    """Vectors written by hand from cleanForSpeech in SpeechQueue.kt (not produced by this port)."""

    VECTORS = [
        ("Controle o [[centro]] do tabuleiro.", "Controle o centro do tabuleiro."),
        ("Um [[garfo|fork]] aqui.", "Um garfo aqui."),
        ("[[a|b|c]] e [[]]x", "a e x"),
        ("**Atenção**: _cuidado_ com `isso` #1 ~ok", "Atenção: cuidado com isso 1 ok"),
        ("snake_case", "snakecase"),
        ("Boa jogada 🎉!", "Boa jogada !"),
        ("Isso → aquilo ★ ok ❤️", "Isso aquilo ok"),
        ("Olá 👨‍👩 mundo", "Olá mundo"),
        ("  muitos   espaços\n\taqui  ", "muitos espaços aqui"),
        ("Isso [[quebrado", "Isso [[quebrado"),
        ("Ação: ⚠ cuidado", "Ação: cuidado"),
        ("", ""),
    ]

    def test_vectors(self):
        for raw, expected in self.VECTORS:
            with self.subTest(raw=raw):
                self.assertEqual(vt.clean_for_speech(raw), expected)


class RenderParityTest(unittest.TestCase):
    """capitalizeSentences / withoutVocative vectors, hand-derived from TemplateWriter.kt."""

    def test_capitalize_sentences(self):
        cases = [
            ("oi. tudo bem? sim! 3 gatos… ok", "Oi. Tudo bem? Sim! 3 gatos… Ok"),
            ("[[centro]] é bom", "[[Centro]] é bom"),
            ("ótimo lance", "Ótimo lance"),
            ("sem ponto,  vírgula", "Sem ponto,  vírgula"),
        ]
        for raw, expected in cases:
            with self.subTest(raw=raw):
                self.assertEqual(vt.capitalize_sentences(raw), expected)

    def test_without_vocative(self):
        cases = [
            ("Boa partida, {nome}!", "Boa partida!"),
            ("{nome}, vamos lá.", "vamos lá."),
            ("Vamos, {nome} , com calma.", "Vamos , com calma."),  # faithful: the app leaves the stray space
            ("Bora , {nome}. Bora, {nome}!", "Bora. Bora!"),
            ("O {nome} jogou bem.", None),
            ("{nome} jogou bem.", None),
        ]
        for template, expected in cases:
            with self.subTest(template=template):
                self.assertEqual(vt.without_vocative(template), expected)

    def test_vocative_phrase_is_rendered_like_the_app_without_a_name(self):
        self.assertEqual(vt.spoken_text("Tabuleiro pronto. boa partida, {nome}!"),
                         (vt.KIND_VOCATIVE_FREE, "Tabuleiro pronto. Boa partida!"))
        self.assertEqual(vt.spoken_text("{nome}, [[garfo]] à vista."),
                         (vt.KIND_VOCATIVE_FREE, "Garfo à vista."))


class ClassificationTest(unittest.TestCase):
    def test_no_slot(self):
        self.assertEqual(vt.spoken_text("Peças no lugar."), (vt.KIND_NO_SLOT, "Peças no lugar."))

    def test_other_slots_are_outside(self):
        for template in ("Mova a {peca} para {casa}.", "{g:Pronta|Pronto} para jogar?",
                         "Oi, {nome}! {g:Pronta|Pronto}?", "Você é {titulo}.", "O {nome} é bom."):
            with self.subTest(template=template):
                self.assertEqual(vt.spoken_text(template), (vt.KIND_OUTSIDE, None))

    def test_unknown_braces_are_not_slots(self):
        self.assertEqual(vt.slot_names("Use { chaves } e {A}"), set())


class BankParsingTest(unittest.TestCase):
    def test_parses_lists_tones_and_strips_tags(self):
        coach, phrases = vt.parse_bank({"coach": "x", "frases": {
            "START": {"_": ["@warm @funny Oi!", "Olá."], "FORK": {"WARM": ["@dry Ei."]}}}})
        self.assertEqual(coach, "x")
        self.assertEqual([(p.intent, p.key, p.tone, p.template) for p in phrases],
                         [("START", "_", "_", "Oi!"), ("START", "_", "_", "Olá."), ("START", "FORK", "WARM", "Ei.")])

    def test_invalid_banks_raise_bank_error(self):
        for data in ([], {"frases": {}}, {"coach": "x"}, {"coach": "x", "frases": {"A": []}},
                     {"coach": "x", "frases": {"A": {"k": 3}}}, {"coach": "x", "frases": {"A": {"k": ["@nope Oi"]}}},
                     {"coach": "x", "frases": {"A": {"k": [1]}}}):
            with self.subTest(data=data):
                with self.assertRaises(vt.BankError):
                    vt.parse_bank(data)

    def test_real_sarah_bank_loads(self):
        path = Path(__file__).resolve().parents[3] / "composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json"
        coach, phrases = vt.load_bank(path)
        self.assertEqual(coach, "sarah")
        self.assertGreater(len(phrases), 100)


if __name__ == "__main__":
    unittest.main()

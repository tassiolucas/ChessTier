"""#446: legalidade (FEN e SAN), porquê por lance e pt-BR do `validate`.

Sem id AC-… no livro de aceite para a ferramenta; o critério é o da issue #446:
"valida esquema e legalidade, exige o porquê em todo lance do aluno, checa o pt-BR".
"""
import copy
import json
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))

import chess_rules as cr  # noqa: E402
import ptbr_check as pt  # noqa: E402
import training_pack as tp  # noqa: E402

SHIPPED = HERE.parents[2] / "composeApp/src/commonMain/composeResources/files/training"
WHY = "O peão ocupa o centro e abre caminho para o bispo e a dama."
STUDENT = {"why": WHY, "plan": "Ocupar o centro cedo.", "tags": ["centro"]}


def pack(**over):
    p = {"schema": 1, "id": "italiana", "title": "Italiana", "phase": "opening", "eloMin": 800, "eloMax": 1400,
         "side": "white", "eco": "C50", "intro": {"why": "A Italiana mira o ponto f7 com o bispo e disputa o centro."},
         "lines": [{"id": "main", "name": "Linha principal", "moves": [
             dict(san="e4", **STUDENT), {"san": "e5"}, dict(san="Nf3", **STUDENT), {"san": "Nc6"}, dict(san="Bc4", **STUDENT)]}]}
    p.update(over)
    return p


def moves_of(p):
    return p["lines"][0]["moves"]


class ChessRulesTest(unittest.TestCase):
    def test_start_position_has_twenty_legal_moves(self):
        self.assertEqual(len(cr.Board.from_fen(cr.START_FEN).legal_moves()), 20)

    def test_san_applies_and_rejects(self):
        b = cr.Board.from_fen(cr.START_FEN)
        self.assertTrue(b.play_san("e4"))
        self.assertFalse(b.play_san("e4"))  # agora é a vez do preto
        self.assertTrue(b.play_san("e5"))
        self.assertFalse(cr.Board.from_fen(cr.START_FEN).play_san("Nf6"))
        self.assertFalse(cr.Board.from_fen(cr.START_FEN).play_san("e5"))

    def test_special_moves(self):
        b = cr.Board.from_fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        self.assertTrue(b.play_san("O-O"))
        self.assertTrue(b.play_san("O-O-O"))  # roque grande do preto
        ep = cr.Board.from_fen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        self.assertTrue(ep.play_san("exd6"))
        promo = cr.Board.from_fen("8/P6k/8/8/8/8/8/K7 w - - 0 1")
        self.assertTrue(promo.play_san("a8=Q"))

    def test_disambiguation_is_required(self):
        b = cr.Board.from_fen("4k3/8/8/8/8/8/4K3/R6R w - - 0 1")
        self.assertFalse(b.copy().play_san("Rd1"))  # ambíguo: as duas torres chegam
        self.assertTrue(b.copy().play_san("Rad1"))

    def test_pinned_piece_cannot_move_and_check_must_be_answered(self):
        pinned = cr.Board.from_fen("4k3/4r3/8/8/8/8/4N3/4K3 w - - 0 1")
        self.assertFalse(pinned.play_san("Nc3"))
        check = cr.Board.from_fen("4k3/8/8/8/8/8/4r3/4K3 w - - 0 1")
        self.assertFalse(check.copy().play_san("Kd2"))  # a torre ainda cobre a segunda fileira
        self.assertTrue(check.copy().play_san("Kxe2"))

    def test_fen_problems(self):
        self.assertEqual(cr.fen_problems(cr.START_FEN), [])
        for bad in ("", "8/8/8 w - - 0 1", "4k3/8/8/8/8/8/8/8 w - - 0 1", "4k3/8/8/8/8/8/8/4K3 x - - 0 1",
                    "rnbqkbnr/pppppppp/9/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", "4k3/8/8/8/8/8/8/4K2P w - - 0 1"):
            self.assertTrue(cr.fen_problems(bad), bad)


class LegalityTest(unittest.TestCase):
    def test_valid_pack_is_clean(self):
        self.assertEqual(tp.validate_pack(pack()), [])

    def test_illegal_move_names_line_and_ply(self):
        p = pack()
        moves_of(p)[1]["san"] = "e4"  # preto não pode jogar e4
        text = " ".join(tp.validate_pack(p))
        self.assertIn("illegal move e4", text)
        self.assertIn("main", text)
        self.assertIn("ply 2", text)

    def test_invalid_start_fen(self):
        p = pack()
        p["lines"][0]["startFen"] = "isto não é fen"
        self.assertTrue(any("startFen" in x for x in tp.validate_pack(p)))

    def test_custom_start_fen_is_used(self):
        p = pack(phase="endgame", eco=None, lines=[{"id": "a", "name": "A", "startFen": "8/8/8/3k4/8/8/R7/R3K3 w - - 0 1",
                                                      "moves": [dict(san="Rd1+", **STUDENT), {"san": "Kc4"}]}])
        self.assertEqual(tp.validate_pack(p), [])

    def test_duplicate_line_ids(self):
        p = pack()
        p["lines"].append(copy.deepcopy(p["lines"][0]))
        self.assertTrue(any("duplicate line id" in x for x in tp.validate_pack(p)))


class WhyTest(unittest.TestCase):
    def test_student_move_needs_why_plan_and_tags(self):
        for field, value in (("why", None), ("why", "curto."), ("why", "Sem ponto final no fim da frase longa"),
                             ("plan", ""), ("tags", [])):
            p = pack()
            if value is None:
                del moves_of(p)[0][field]
            else:
                moves_of(p)[0][field] = value
            self.assertTrue(any("ply 1" in x and field in x for x in tp.validate_pack(p)), (field, value))

    def test_opponent_move_needs_no_why(self):
        self.assertEqual(tp.validate_pack(pack()), [])

    def test_black_student_moves_are_the_even_plies(self):
        p = pack(side="black")
        text = " ".join(tp.validate_pack(p))
        self.assertIn("ply 2", text)
        self.assertNotIn("ply 1 ", text)

    def test_intro_why_too_short(self):
        self.assertTrue(any("intro" in x for x in tp.validate_pack(pack(intro={"why": "curto"}))))

    def test_phase_wording_survives_old_sample(self):
        self.assertTrue(tp.validate_pack(pack(eco="Z99")))


class PtBrTest(unittest.TestCase):
    def issues(self, text):
        return pt.text_problems(text)

    def test_clean_text(self):
        self.assertEqual(self.issues(WHY), [])

    def test_app_voice_and_registers(self):
        for t in ("Joga pra o centro.", "Cê deve proteger o peão.", "Né, o bispo ataca f7.", "Tá bom, o centro é do branco.",
                  "Vamo jogar o cavalo para f3."):
            self.assertTrue(self.issues(t), t)
        self.assertEqual(self.issues("A praça central fica livre."), [])  # "pra" dentro de "praça"

    def test_first_person_and_character(self):
        for t in ("Eu jogo o cavalo para f3 e ataco o centro.", "Vamos jogar o bispo para c4 agora.", "A Sarah recomenda o roque."):
            self.assertTrue(self.issues(t), t)
        self.assertEqual(self.issues("Seminário e vouga não são pessoas."), [])

    def test_english_notation_and_placeholders(self):
        self.assertTrue(self.issues("Jogue Nf3 para atacar o centro."))
        self.assertTrue(self.issues("TODO escrever o porquê deste lance."))
        self.assertTrue(self.issues("O bispo  vai para c4 em seguida."))

    def test_basic_spelling(self):
        for t in ("Você não deve mover a dama cedo", "Voce deve desenvolver as peças.", "A operacao termina em mate.",
                  "O bispo ataca f7 ,e o cavalo ajuda.", "O cavalo ajuda ajuda o ataque ao centro.",
                  "O centro e importante.entao jogue com calma.", "o bispo ataca o centro."):
            problems = self.issues(t)
            if t.startswith("Você não deve mover a dama cedo"):
                self.assertEqual(problems, [], t)  # sem erro de ortografia; só falta o ponto, que é regra do porquê
            else:
                self.assertTrue(problems, t)

    def test_tone_never_humiliates(self):
        for t in ("Só um idiota joga a dama tão cedo.", "Esse lance burro perde o peão.", "Foi um erro ridículo de quem joga mal."):
            self.assertTrue(self.issues(t), t)

    def test_pack_with_bad_ptbr_fails_validate_and_names_the_field(self):
        p = pack()
        moves_of(p)[0]["why"] = "Pra que serve o centro? Cê precisa ocupar o centro com calma."
        text = " ".join(tp.validate_pack(p))
        self.assertIn("main", text)
        self.assertIn("ply 1", text)
        self.assertIn("why", text)

    def test_check_text_runs_on_title_and_intro(self):
        self.assertTrue(any("title" in x for x in tp.validate_pack(pack(title="Eu e a Italiana"))))
        self.assertTrue(any("intro" in x for x in tp.validate_pack(pack(intro={"why": "Pra jogar a Italiana, cê ocupa o centro."}))))


class ShippedPacksTest(unittest.TestCase):
    """A ferramenta e o gate Kotlin (TrainingPackCheck) têm de concordar: todo pacote embarcado passa. TODO(#443) fechado."""

    def test_every_shipped_pack_passes(self):
        files = sorted(SHIPPED.glob("*/*.json"))
        self.assertGreaterEqual(len(files), 60)
        bad = {f.name: tp.validate_pack(json.loads(f.read_text(encoding="utf-8"))) for f in files}
        self.assertEqual({k: v for k, v in bad.items() if v}, {})


if __name__ == "__main__":
    unittest.main()

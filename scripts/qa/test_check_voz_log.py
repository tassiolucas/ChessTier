"""check-voz-log.sh mostra onde os ms entram entre o toque e a próxima fala (AC-VOZ-05, limite 300 ms; linhas `tempo` do VoiceTrace)."""
import os
import subprocess
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "check-voz-log.sh")


def L(msg):
    return f"11-29 10:00:00.100 I/ChessTier/Voice( 4242): {msg}"


def run(lines):
    with tempfile.TemporaryDirectory() as d:
        path = os.path.join(d, "logcat.txt")
        with open(path, "w", encoding="utf-8") as f:
            f.write("\n".join(L(m) for m in lines) + "\n")
        return subprocess.run(["bash", SCRIPT, path], capture_output=True, text=True)


def tempo(stage, dt):
    return f"tempo {stage} acao=proxima-posicao dt={dt}"


class CheckVozLogTempoTest(unittest.TestCase):
    def test_names_the_stage_that_takes_the_ms_and_flags_the_overrun(self):
        r = run([tempo("toque", 0), tempo("corte", 6), tempo("posicao", 290), tempo("pedido", 340), tempo("fala", 345), tempo("play", 350)])
        self.assertIn("posicao +284ms", r.stdout)
        self.assertIn("toque→play 350ms (depois da espera: posição, pedido e clipe 344ms, só informativo)", r.stdout)
        self.assertIn("toque→fim da espera 6ms (dentro de 300 ms)", r.stdout)
        self.assertNotIn("ESTOUROU", r.stdout)  # AC-VOZ-14: o clipe lento não reprova o que o PR controla
        self.assertIn("maior etapa: posicao <<<", r.stdout)

    def test_within_the_limit(self):
        r = run([tempo("toque", 0), tempo("corte", 4), tempo("pedido", 20), tempo("fala", 22), tempo("play", 188)])
        self.assertIn("toque→play 188ms", r.stdout)
        self.assertIn("maior etapa: play <<<", r.stdout)

    # AC-VOZ-14: o limite de 300 ms vale para o fim da espera da legenda (linha `espera`), não para o clipe.
    def test_ac_voz_14_the_limit_applies_to_the_end_of_the_caption_wait(self):
        ok = run([tempo("toque", 0), tempo("espera", 12), tempo("corte", 12), tempo("fala", 900), tempo("play", 2032)])
        self.assertIn("toque→fim da espera 12ms (dentro de 300 ms)", ok.stdout)
        self.assertIn("toque→play 2032ms", ok.stdout)
        self.assertNotIn("ESTOUROU", ok.stdout)
        late = run([tempo("toque", 0), tempo("espera", 410), tempo("corte", 410), tempo("play", 500)])
        self.assertIn("toque→fim da espera 410ms (limite 300 ms: ESTOUROU)", late.stdout)

    def test_tap_without_play_is_reported(self):
        r = run([tempo("toque", 0), tempo("corte", 3)])
        self.assertIn("sem play depois deste toque", r.stdout)

    def test_each_tap_gets_its_own_line_and_the_old_checks_still_run(self):
        r = run([tempo("toque", 0), tempo("play", 100), tempo("toque", 0), tempo("play", 400),
                 "fala owner=sarah ids=- motor=pack pacote=true available=true motivo=ok"])
        self.assertEqual(2, r.stdout.count("  tempo proxima-posicao:"))
        self.assertIn("REPROVADO: fala sem id do catálogo", r.stdout)
        self.assertEqual(1, r.returncode)

    def test_log_without_tempo_lines_is_unchanged(self):
        r = run(["balão sarah com áudio [LICAO.l01.1] 1/1"])
        self.assertNotIn("tempo", r.stdout)
        self.assertEqual(0, r.returncode)


class CheckVozLogFalaDescartadaTest(unittest.TestCase):
    """AC-VOZ-13: fala descartada da fila nunca foi dita nem mostrada: não conta como texto mudo (QA #754, 'MEMORIA.novo.1 motor=texto')."""

    DESCARTADA = ("fala owner=sarah ids=MEMORIA.novo.1 motor=texto available=true "
                  "motivo=fila com mais de 3 falas: a mais antiga de baixa prioridade foi descartada")

    def test_ac_voz_13_discarded_from_the_queue_is_not_mute_text(self):
        r = run([self.DESCARTADA, "balão sarah trocado antes de aparecer [MEMORIA.novo.1]"])
        self.assertNotIn("REPROVADO", r.stdout)
        self.assertEqual(0, r.returncode)

    def test_ac_voz_13_discarded_reason_alone_is_enough(self):
        r = run([self.DESCARTADA])
        self.assertEqual(0, r.returncode, r.stdout)

    def test_ac_voz_13_swapped_before_showing_is_not_mute_text(self):
        r = run(["fala owner=sarah ids=MEMORIA.novo.1 motor=texto available=true motivo=sem pacote",
                 "balão sarah trocado antes de aparecer [MEMORIA.novo.1]"])
        self.assertEqual(0, r.returncode, r.stdout)

    def test_real_mute_text_still_fails(self):
        r = run(["fala owner=sarah ids=MEMORIA.novo.1 motor=texto available=true motivo=sem pacote"])
        self.assertIn("REPROVADO: fala do pacote inicial em texto mudo", r.stdout)
        self.assertEqual(1, r.returncode)

    def test_discarded_one_does_not_hide_another_mute_text(self):
        r = run([self.DESCARTADA, "balão sarah trocado antes de aparecer [MEMORIA.novo.1]",
                 "fala owner=sarah ids=MEMORIA.velho.2 motor=texto available=true motivo=sem pacote"])
        self.assertIn("MEMORIA.velho.2", r.stdout)
        self.assertNotIn("MEMORIA.novo.1 motor", r.stdout)
        self.assertEqual(1, r.returncode)


if __name__ == "__main__":
    unittest.main()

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


if __name__ == "__main__":
    unittest.main()

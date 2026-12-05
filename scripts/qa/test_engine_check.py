"""engine_check.py (#839, AC-REV-01): o gate separa 'rede sem Wi-Fi', 'sem rede' e 'analista pronto' pelo logcat."""
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import engine_check as e  # noqa: E402


def L(msg, tag="ChessTier/Engine"):
    return f"12-04 06:00:00.000 I/{tag}(1): {msg}\n"


class CheckTest(unittest.TestCase):
    def test_analyst_ready_with_both_nets_is_ok_AC_REV_01(self):
        self.assertTrue(e.check(L("rede pronta stockfish/nn-b1a57edbea57") + L("analista pronto redes=2") + L("Análise d=12 +0.3 e2e4", "ChessTier"))[0])

    def test_analyst_ready_but_no_move_analysed_is_not_ok_AC_REV_01(self):
        ok, why = e.check(L("analista pronto redes=2"))
        self.assertFalse(ok); self.assertIn("Análise d=", why)

    def test_analyst_with_fewer_nets_is_not_ok(self):
        self.assertFalse(e.check(L("analista pronto redes=0"))[0])

    def test_below_minimum_says_so_instead_of_no_signal_AC_REV_01(self):
        ok, why = e.check(L("analista pronto redes=0"))
        self.assertFalse(ok); self.assertIn("redes=0", why); self.assertIn("mínimo 2", why); self.assertNotIn("nenhum sinal", why)

    def test_full_stockfish_apk_ready_with_zero_nets_is_ok_when_min_is_zero_AC_REV_01(self):
        log = L("analista pronto redes=0") + L("Análise d=12 +0.3 e2e4", "ChessTier")
        self.assertTrue(e.check(log, min_nets=0)[0])
        self.assertFalse(e.check(log)[0])
        self.assertFalse(e.check(L("analista pronto redes=0"), min_nets=0)[0])  # sem lance analisado continua falhando

    def test_cli_min_redes(self):
        import subprocess, tempfile
        with tempfile.NamedTemporaryFile("w", suffix=".txt") as f:
            f.write(L("analista pronto redes=0") + L("Análise d=12 +0.3 e2e4", "ChessTier")); f.flush()
            run = lambda *a: subprocess.run([sys.executable, "-I", os.path.join(os.path.dirname(os.path.abspath(__file__)), "engine_check.py"), "check", f.name, *a],
                                            capture_output=True, text=True, timeout=30)
            self.assertEqual(run().returncode, 1)
            self.assertEqual(run("--min-redes", "0").returncode, 0)

    def test_wifi_only_waiting_is_reported(self):
        ok, why = e.check(L("rede aguardando wifi stockfish/nn-b1a57edbea57 (Opções)"))
        self.assertFalse(ok); self.assertIn("Wi-Fi", why)

    def test_download_failure_reason_is_reported(self):
        ok, why = e.check(L("rede falhou stockfish/nn-b1a57edbea57: manifest unavailable"))
        self.assertFalse(ok); self.assertIn("manifest unavailable", why)

    def test_analyst_without_net_is_reported(self):
        ok, why = e.check(L("analista sem rede: A rede stockfish/nn-b1a57edbea57 ainda não foi baixada."))
        self.assertFalse(ok); self.assertIn("ainda não foi baixada", why)

    def test_no_signal_fails(self):
        self.assertFalse(e.check("")[0])
        self.assertFalse(e.check(L("rede pronta x", tag="Outra"))[0])

    def test_engine_failure_without_engine_lines(self):
        self.assertIn("falhou", e.check(L("O motor de análise falhou", tag="ChessTier"))[1])


class ManifestPrefTest(unittest.TestCase):
    def test_manifest_line(self):
        m = json.dumps({"engines": {"stockfish/nn-1": {"path": "v1/engines/stockfish/nn-1.nnue", "size": 5, "sha256": "ab"}}})
        self.assertEqual(e.manifest(m, "stockfish/nn-1"), "v1/engines/stockfish/nn-1.nnue 5 ab")
        self.assertIsNone(e.manifest(m, "stockfish/nn-2"))

    def test_pref_new_existing_and_empty_map(self):
        self.assertIn('assets.heavyMode.v1">wifi+mobile<', e.pref("", "wifi+mobile"))
        old = "<map>\n    <string name=\"assets.heavyMode.v1\">wifi</string>\n    <string name=\"x\">1</string>\n</map>"
        new = e.pref(old, "wifi+mobile")
        self.assertIn(">wifi+mobile<", new); self.assertIn('name="x"', new); self.assertEqual(new.count("heavyMode"), 1)
        self.assertIn("wifi+mobile", e.pref("<map>\n    <string name=\"x\">1</string>\n</map>", "wifi+mobile"))
        self.assertIn("wifi+mobile", e.pref("<map />", "wifi+mobile"))


if __name__ == "__main__":
    unittest.main()

import os
import re
import unittest

WORKFLOW = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".github", "workflows", "regression.yml")


class RegressionCronTest(unittest.TestCase):
    """Varredura noturna do regressivo. Pedido do Dono em 02/12 (sem id AC- no livro): o schedule das
    06:00 UTC não disparou; o GitHub atrasa/descarta schedules no minuto :00 sob carga."""

    def crons(self):
        with open(WORKFLOW, encoding="utf-8") as f:
            return re.findall(r'^\s*-\s*cron:\s*"([^"]+)"', f.read(), re.M)

    def test_ha_um_agendamento_diario(self):
        crons = self.crons()
        self.assertEqual(1, len(crons), crons)
        self.assertEqual(["*", "*", "*"], crons[0].split()[2:])

    def test_minuto_fora_do_zero(self):
        minuto = self.crons()[0].split()[0]
        self.assertTrue(minuto.isdigit(), minuto)
        self.assertNotIn(int(minuto), (0, 30), "minutos redondos (:00/:30) são os mais congestionados")

    def test_continua_as_06_utc_03_brt(self):
        self.assertEqual("6", self.crons()[0].split()[1])


if __name__ == "__main__":
    unittest.main()

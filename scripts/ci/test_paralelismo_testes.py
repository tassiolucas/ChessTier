"""#554: o desktopTest do compose-unit roda em vários forks da JVM (antes: um só, ~10 min sequenciais).

Sem id AC-… no livro de aceite (docs/aceite): infraestrutura de CI, não comportamento do app (a issue pede o OK do Dono no PR).
Critério: o build declara maxParallelForks > 1 por padrão, com teto, e dá para forçar com -PtestForks (1 desliga),
sem tocar na cobertura (filtro de telas intacto) e sem declarar tarefa compile* nova.
"""
import os
import re
import unittest

GRADLE = os.path.join(os.path.dirname(__file__), "..", "..", "composeApp", "build.gradle.kts")


class ParalelismoDoDesktopTest(unittest.TestCase):
    def setUp(self):
        with open(GRADLE, encoding="utf-8") as f:
            self.src = f.read()

    def test_declara_maxParallelForks(self):
        self.assertRegex(self.src, r"maxParallelForks\s*=")

    def test_padrao_derivado_dos_nucleos_com_teto_e_piso(self):
        self.assertIn("availableProcessors()", self.src)
        self.assertRegex(self.src, r"coerceIn\(1,\s*\d+\)")

    def test_pode_ser_forcado_por_propriedade(self):
        self.assertIn('gradleProperty("testForks")', self.src)

    def test_filtro_de_telas_continua_o_mesmo(self):
        for modo in ('"exclude" ->', '"only" ->', '"all" ->'):
            self.assertIn(modo, self.src)


if __name__ == "__main__":
    unittest.main()

import os
import re
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def apk_job():
    text = open(os.path.join(ROOT, ".github/workflows/tests.yml"), encoding="utf-8").read()
    m = re.search(r"^  apk:\n(.*?)(?=^  \S|\Z)", text, re.S | re.M)
    assert m, "job apk não encontrado em tests.yml"
    return m.group(1)


class ApkArtifactTest(unittest.TestCase):
    """#815: o job apk publica o APK debug para o QA não recompilar (pedido do Dono; infra de CI, sem id AC- no livro)."""

    def test_publica_apk_debug_como_artefato(self):
        job = apk_job()
        self.assertIn("actions/upload-artifact@v4", job)
        self.assertRegex(job, r"name:\s*apk-debug\b")
        self.assertRegex(job, r"retention-days:\s*3\b")

    def test_so_o_apk_debug_sem_segredos(self):
        job = apk_job()
        m = re.search(r"uses: actions/upload-artifact@v4\n(.*?)(?=\n      - |\Z)", job, re.S)
        self.assertIsNotNone(m)
        step = "\n".join(l for l in m.group(1).splitlines() if not l.lstrip().startswith("#"))
        self.assertRegex(step, r"(?m)^\s*path:\s*composeApp/build/outputs/apk/debug/\*\.apk\s*$")
        self.assertNotIn("secrets.", step)
        self.assertNotIn("release", step)

    def test_upload_vem_antes_do_build_release(self):
        job = apk_job()
        self.assertLess(job.index("upload-artifact"), job.index("assembleRelease"))
        self.assertGreater(job.index("upload-artifact"), job.index("assembleDebug"))


if __name__ == "__main__":
    unittest.main()

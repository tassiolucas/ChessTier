import os
import tempfile
import unittest
from unittest import mock

import qa_report
import qa_store

TSV = ("menus\t1\tmenus-start\tOK\t\tInício|Aulas\n"
       "menus\t2\ttab-licoes\tFALHOU\tLições\tInício\n"
       "free\t3\tfree-start\tPULADO\t\t\n")


def png(w, h, rgb):
    return qa_report.encode_png(w, h, [bytes(rgb) * w] * h)


class ReportTest(unittest.TestCase):
    def test_parse_and_resumo(self):
        s = qa_report.parse_steps(TSV)
        self.assertEqual(list(s), ["menus", "free"])
        txt = qa_report.resumo(s)
        self.assertIn("1 passo(s) falharam", txt)
        self.assertIn("✗ menus / tab-licoes", txt)
        self.assertIn("✓ 1 menus-start | lido: Início|Aulas", txt)
        self.assertIn("✗ 2 tab-licoes | esperado: Lições | lido: Início", txt)

    def test_resumo_all_ok(self):
        self.assertIn("TUDO OK", qa_report.resumo(qa_report.parse_steps("a\t1\tx\tOK\t\t\n")))

    def test_png_roundtrip(self):
        w, h, rows = qa_report.decode_png(png(3, 2, (10, 20, 30)))
        self.assertEqual((w, h, rows[0][:3]), (3, 2, bytes((10, 20, 30))))

    def test_contact_sheet_width_limit(self):
        shots = [png(72, 160, (i * 20, 0, 0)) for i in range(8)]
        w, h, rows = qa_report.decode_png(qa_report.contact_sheet(shots))
        self.assertLessEqual(w, 1600)
        self.assertGreater(h, 160)  # 8 shots, 6 per row: two rows
        self.assertEqual(qa_report.contact_sheet([]), None)

    def test_index_lists_steps_and_media(self):
        s = qa_report.parse_steps(TSV)
        page = qa_report.index_html(s, lambda n: (["shots/%s/01-a.png" % n], ["video/%s-0.mp4" % n]), "T <1>")
        self.assertIn("T &lt;1&gt;", page)
        self.assertIn("shots/menus/01-a.png", page)
        self.assertIn("video/free-0.mp4", page)
        self.assertIn("✗", page)

    def test_build_writes_files(self):
        with tempfile.TemporaryDirectory() as out:
            os.makedirs(os.path.join(out, "shots", "menus"))
            open(os.path.join(out, "shots", "menus", "01-a.png"), "wb").write(png(10, 20, (1, 2, 3)))
            open(os.path.join(out, "steps.tsv"), "w").write(TSV)
            qa_report.build(out)
            for f in ("resumo.txt", "index.html", "contact-menus.png"):
                self.assertTrue(os.path.exists(os.path.join(out, f)), f)

    def test_build_survives_truncated_utf8(self):
        # `cut -c1-300` in scenarios.sh can split a multibyte character (run 44946640887).
        with tempfile.TemporaryDirectory() as out:
            open(os.path.join(out, "steps.tsv"), "wb").write(TSV.encode("utf-8") + "x\tÃ".encode("utf-8")[:-1] + b"\n")
            qa_report.build(out)
            self.assertTrue(os.path.exists(os.path.join(out, "resumo.txt")))


class StoreTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = os.path.join(self.tmp.name, "qa")
        os.makedirs(self.root)
        p = mock.patch.dict(os.environ, {"QA_ROOT": self.root})
        p.start()
        self.addCleanup(p.stop)
        self.addCleanup(self.tmp.cleanup)
        self.out = os.path.join(self.tmp.name, "out")
        os.makedirs(os.path.join(self.out, "video"))
        open(os.path.join(self.out, "video", "a-0.mp4"), "w").write("v")
        open(os.path.join(self.out, "raw.bin"), "w").write("junk")

    def test_missing_mount_fails_clearly(self):
        with mock.patch.dict(os.environ, {"QA_ROOT": os.path.join(self.tmp.name, "nope")}):
            with self.assertRaisesRegex(qa_store.QaError, "not mounted"):
                qa_store.publish(self.out, "pr", "7", "100")

    def test_publish_pr_and_clean(self):
        d = qa_store.publish(self.out, "pr", "7", "100")
        self.assertEqual(d, os.path.join(self.root, "pr-7", "100"))
        self.assertTrue(os.path.exists(os.path.join(d, "video", "a-0.mp4")))
        self.assertFalse(os.path.exists(os.path.join(d, "raw.bin")))
        self.assertTrue(qa_store.clean_pr("7"))
        self.assertFalse(os.path.exists(os.path.join(self.root, "pr-7")))
        self.assertFalse(qa_store.clean_pr("7"))

    def test_branch_publish_never_touches_main(self):
        with tempfile.TemporaryDirectory() as root, tempfile.TemporaryDirectory() as out:
            open(os.path.join(out, "resumo.txt"), "w").write("x")
            with mock.patch.dict(os.environ, {"QA_ROOT": root}):
                for run in ("1", "2", "3", "4", "5"):
                    qa_store.publish(out, "main", "2026-11-21", run)
                d = qa_store.publish(out, "branch", "feat/507-visual-qa", "10")
                qa_store.publish(out, "branch", "feat/507-visual-qa", "11")
                self.assertEqual(os.path.relpath(d, root), "branch-feat-507-visual-qa/10")
                self.assertEqual(os.listdir(os.path.join(root, "branch-feat-507-visual-qa")), ["11"])
                self.assertEqual(len(os.listdir(os.path.join(root, "main"))), 5)
                with self.assertRaises(qa_store.QaError):
                    qa_store.publish(out, "branch", "main", "12")
                with self.assertRaises(qa_store.QaError):
                    qa_store.publish(out, "branch", "..", "12")

    def test_rejects_path_tricks(self):
        for args in (("pr", "../x", "1"), ("pr", "7", "1/../.."), ("main", "today", "1")):
            with self.assertRaises(qa_store.QaError):
                qa_store.run_dir(*args)
        with self.assertRaises(qa_store.QaError):
            qa_store.clean_pr("../etc")

    def test_main_keeps_five_latest(self):
        for i in range(8):
            d = qa_store.publish(self.out, "main", "2026-11-19", str(100 + i))
            os.utime(d, (1000 + i, 1000 + i))
        qa_store.prune_main(self.root)
        self.assertEqual(sorted(os.listdir(os.path.join(self.root, "main"))),
                         ["2026-11-19-103", "2026-11-19-104", "2026-11-19-105", "2026-11-19-106", "2026-11-19-107"])

    def test_promo_falls_back_inside_qa(self):
        d = qa_store.publish(self.out, "main", "2026-11-19", "1")
        with mock.patch.dict(os.environ, {"QA_PROMO_DIR": os.path.join(self.tmp.name, "absent")}):
            dest = qa_store.promo("0.1.0-abc1234")
        self.assertEqual(dest, os.path.join(self.root, "promo", "0.1.0-abc1234"))
        self.assertTrue(os.path.exists(os.path.join(dest, "a-0.mp4")))
        self.assertTrue(os.path.isdir(d))

    def test_promo_uses_outer_folder_when_mounted(self):
        qa_store.publish(self.out, "main", "2026-11-19", "1")
        outer = os.path.join(self.tmp.name, "promo-out")
        os.makedirs(outer)
        with mock.patch.dict(os.environ, {"QA_PROMO_DIR": outer}):
            dest = qa_store.promo("1.0")
        self.assertEqual(dest, os.path.join(outer, "1.0"))

    def test_promo_finds_the_gate_videos_folder_and_skips_newer_runs_without_video_826(self):
        # #826: o gate curto grava em videos/telas.mp4; um run mais novo sem vídeo não derruba o promo.
        gate_out = os.path.join(self.tmp.name, "gate-out")
        os.makedirs(os.path.join(gate_out, "videos"))
        open(os.path.join(gate_out, "videos", "telas.mp4"), "wb").write(b"MP4")
        old = qa_store.publish(gate_out, "main", "2026-11-19", "1")
        os.utime(old, (1000, 1000))
        empty = os.path.join(self.tmp.name, "sem-video"); os.makedirs(empty)
        new = qa_store.publish(empty, "main", "2026-11-20", "2")
        os.utime(new, (2000, 2000))
        with mock.patch.dict(os.environ, {"QA_PROMO_DIR": os.path.join(self.tmp.name, "absent")}):
            dest = qa_store.promo("2.0")
        self.assertTrue(os.path.exists(os.path.join(dest, "telas.mp4")))

    def test_promo_without_main_run(self):
        with self.assertRaisesRegex(qa_store.QaError, "no main run"):
            qa_store.promo("1.0")


if __name__ == "__main__":
    unittest.main()

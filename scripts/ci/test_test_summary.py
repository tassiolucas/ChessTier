"""Teste do resumo de falhas do regressivo (.github/scripts/test-summary.py).

Sem id AC-… no livro de aceite (docs/aceite): é infraestrutura de CI aprovada pelo Dono (Tássio, 01/12), não comportamento do app.
Critério: o Step Summary do regressivo lista TODAS as falhas de TODOS os shards (classe, teste e mensagem).
"""
import importlib.util
import os
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(__file__), "..", "..", ".github", "scripts", "test-summary.py")
spec = importlib.util.spec_from_file_location("test_summary", SCRIPT)
ts = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ts)


def escreve(raiz, shard, classe, casos):
    """casos: lista de (nome, None | ('failure'|'error', mensagem))."""
    d = os.path.join(raiz, shard, "composeApp", "build", "test-results", "desktopTest")
    os.makedirs(d, exist_ok=True)
    xml = [f'<testsuite name="{classe}" tests="{len(casos)}" skipped="0" failures="0" errors="0">']
    for nome, falha in casos:
        if falha:
            xml.append(f'<testcase name="{nome}" classname="{classe}"><{falha[0]} message="{falha[1]}">stack</{falha[0]}></testcase>')
        else:
            xml.append(f'<testcase name="{nome}" classname="{classe}"/>')
    xml.append("</testsuite>")
    with open(os.path.join(d, f"TEST-{classe}.xml"), "w") as f:
        f.write("\n".join(xml))


class ResumoDeFalhas(unittest.TestCase):
    def test_lista_cada_teste_que_falhou_com_classe_e_mensagem(self):
        with tempfile.TemporaryDirectory() as raiz:
            escreve(raiz, "regression-desktop-0", "a.A", [("ok", None), ("quebra1", ("failure", "esperava 1 mas veio 2")), ("quebra2", ("error", "NPE"))])
            texto, tot, falhas = ts.render(raiz)
        self.assertEqual(tot[:2], [3, 2])
        self.assertIn("`quebra1`", texto)
        self.assertIn("`quebra2`", texto)
        self.assertIn("esperava 1 mas veio 2", texto)
        self.assertIn("`a.A`", texto)

    def test_agrupa_falhas_de_todos_os_shards(self):
        with tempfile.TemporaryDirectory() as raiz:
            escreve(raiz, "relatorios-regression-desktop-0", "a.A", [("t0", ("failure", "m0"))])
            escreve(raiz, "relatorios-regression-desktop-1", "b.B", [("t1", ("failure", "m1")), ("t1ok", None)])
            escreve(raiz, "relatorios-regression-desktop-2", "c.C", [("t2", None)])
            ts_out = []
            import io, contextlib
            buf = io.StringIO()
            with contextlib.redirect_stdout(buf):
                ts.main(["--por-grupo", raiz])
            ts_out = buf.getvalue()
        for esperado in ("2 falha(s)", "`t0`", "m0", "`t1`", "m1", "relatorios-regression-desktop-2"):
            self.assertIn(esperado, ts_out)
        self.assertNotIn("`t1ok`", ts_out)

    def test_sem_relatorio_avisa(self):
        with tempfile.TemporaryDirectory() as raiz:
            import io, contextlib
            buf = io.StringIO()
            with contextlib.redirect_stdout(buf):
                ts.main(["--por-grupo", raiz])
        self.assertIn("Nenhum relatório", buf.getvalue())


if __name__ == "__main__":
    unittest.main()

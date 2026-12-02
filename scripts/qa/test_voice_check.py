"""voice_check.py e os roteiros `ac-*` (livro de aceite: AC-VOZ-01/03/04/05/06/07/08/11/12, AC-REV-02, AC-JOG-01/07).

Cada teste de log monta o logcat com o DEFEITO que o item descreve (deve reprovar) e com o log correto (deve passar).
"""
import json
import os
import re
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, HERE)
import voice_check as vc  # noqa: E402


def L(t, msg):  # t = "12:00:00.100"
    return f"11-27 {t} I/ChessTier/Voice( 4242): {msg}"


def fala(t, ids, motor="pack", owner="sarah", extra="hasPack=true motivo=ok"):
    return L(t, f"fala owner={owner} ids={ids} motor={motor} pacote=true available=true {extra}")


def run(lines, *tokens):
    return vc.check("\n".join(lines), list(tokens))


class VoiceCheckTest(unittest.TestCase):
    # AC-VOZ-01 / AC-VOZ-07: nenhuma fala da Sarah pelo TTS.
    def test_ac_voz_01_sarah_tts_fails_and_pack_passes(self):
        self.assertTrue(run([fala("12:00:00.000", "PARTIDA.inicio.1", motor="tts")], "sem-tts-sarah"))
        self.assertFalse(run([fala("12:00:00.000", "PARTIDA.inicio.1")], "sem-tts-sarah"))
        self.assertFalse(run([fala("12:00:00.000", "X", motor="tts", owner="phael")], "sem-tts-sarah"))  # outro dono pode usar TTS

    def test_ac_voz_07_miss_fails(self):
        self.assertTrue(run([L("12:00:00.000", "miss Barnes Opening")], "sem-miss"))
        self.assertFalse(run([fala("12:00:00.000", "A")], "sem-miss"))

    # AC-VOZ-04: primeira fala com motor=pack e play.
    def test_ac_voz_04_first_fala_needs_pack_and_play(self):
        self.assertTrue(run([fala("12:00:00.000", "A", motor="texto")], "primeiras-pack=1"))
        self.assertTrue(run([fala("12:00:00.000", "A")], "primeiras-pack=1"))  # sem play
        self.assertFalse(run([fala("12:00:00.000", "A"), L("12:00:00.200", "play A 1234")], "primeiras-pack=1"))
        self.assertTrue(run([], "primeiras-pack=1"))  # nenhuma fala

    # AC-VOZ-03: balão/áudio em até 1,2 s (4 s na primeira).
    def test_ac_voz_03_play_delay(self):
        ok = [fala("12:00:00.000", "A"), L("12:00:00.900", "play A 1"), fala("12:00:05.000", "B"), L("12:00:05.800", "play B 1")]
        self.assertFalse(run(ok, "fala-play-ms=1200"))
        slow = [fala("12:00:00.000", "A"), L("12:00:00.900", "play A 1"), fala("12:00:05.000", "B"), L("12:00:07.000", "play B 1")]
        self.assertTrue(run(slow, "fala-play-ms=1200"))
        first = [fala("12:00:00.000", "A"), L("12:00:03.500", "play A 1")]  # 3,5 s: vale só na primeira
        self.assertFalse(run(first, "fala-play-ms=1200"))

    # AC-VOZ-05: tocar em avançar corta e a próxima toca em até 300 ms; sem toque, nada é cortado.
    def test_ac_voz_05_cut_then_play_within_300ms(self):
        good = [L("12:00:00.000", "balão sarah cortada [A] 0/1 (cortadas 1)"), L("12:00:00.200", "play B 1")]
        bad = [L("12:00:00.000", "balão sarah cortada [A] 0/1 (cortadas 1)"), L("12:00:00.900", "play B 1")]
        self.assertFalse(run(good, "cortada-play-ms=300", "min-cortada=1"))
        self.assertTrue(run(bad, "cortada-play-ms=300"))
        self.assertTrue(run([L("12:00:00.000", "play A 1")], "min-cortada=1"))  # o toque não cortou nada
        self.assertTrue(run(good, "sem-cortada"))
        self.assertFalse(run([L("12:00:00.000", "play A 1")], "sem-cortada"))

    # AC-VOZ-05 (critério 1), medido no que o app controla: toque→corte em até 300 ms; a demora de pedido→fala→play sob carga é só informativa.
    def test_ac_voz_05_tap_to_cut_is_the_gated_number_and_the_clip_load_is_informative(self):
        def tap(cut_dt, play_dt):
            return [fala("12:00:00.000", "A"), L("12:00:00.100", "play A 1"),
                    L("12:00:02.000", "tempo toque acao=proxima-posicao dt=0"),
                    L("12:00:02.050", f"tempo corte acao=proxima-posicao dt={cut_dt}"),
                    L("12:00:02.900", "tempo posicao acao=proxima-posicao dt=900"),
                    L("12:00:03.200", "tempo pedido acao=proxima-posicao dt=1200"),
                    L("12:00:03.300", "tempo fala acao=proxima-posicao dt=1300"),
                    L("12:00:04.000", f"tempo play acao=proxima-posicao dt={play_dt}")]
        info = []
        # Emulador sobrecarregado: o clipe só toca 2,0 s depois do toque, mas o corte foi em 50 ms: passa (antes reprovava por cortada→play).
        self.assertFalse(vc.check("\n".join(tap(50, 2000)), ["toque-corte-ms=300"], info))
        self.assertTrue(any("toque→corte 50 ms" in i and "play=2000ms" in i for i in info))
        # O app demorando para cortar (defeito que o critério pega): reprova.
        self.assertTrue(run(tap(450, 2000), "toque-corte-ms=300"))
        self.assertTrue(run([fala("12:00:00.000", "A")], "toque-corte-ms=300"))  # o app nem registrou o toque
        # Com `espera` da legenda (AC-VOZ-14) é o fim da espera que conta.
        waited = tap(50, 900)
        waited.insert(3, L("12:00:02.100", "tempo espera acao=proxima-posicao dt=100"))
        self.assertFalse(run(waited, "toque-corte-ms=300"))

    # AC-VOZ-05: o toque tem de pegar uma fala EM CURSO; senão o roteiro é inconclusivo (carga), não regressão.
    def test_ac_voz_05_tap_must_hit_a_speech_in_progress(self):
        toque = L("12:00:02.000", "tempo toque acao=proxima-posicao dt=0")
        self.assertFalse(run([L("12:00:00.100", "play A 1"), toque], "toque-em-fala"))
        self.assertTrue(run([toque], "toque-em-fala"))  # a fala ainda nem tinha tocado
        done = [L("12:00:00.100", "play A 1"), L("12:00:01.500", "balão sarah com áudio [A] 1/1"), toque]
        self.assertTrue(run(done, "toque-em-fala"))  # a fala já tinha acabado: nada a cortar

    # AC-VOZ-13: o erro grave corta a fala de rotina (`por: erro grave`); qualquer outro corte sem toque reprova.
    def test_ac_voz_13_alert_cut_is_the_only_cut(self):
        alert = [L("12:00:00.000", "balão sarah cortada [OPINIAO.x.1] 0/1 (cortadas 1) por: erro grave")]
        other = [L("12:00:00.000", "balão sarah cortada [OPINIAO.x.1] 0/1 (cortadas 1) por: balão novo")]
        self.assertFalse(run(alert, "cortada-por=erro-grave", "cortadas-so-por=erro-grave"))
        self.assertTrue(run([L("12:00:00.000", "play A 1")], "cortada-por=erro-grave"))  # o alerta não cortou
        self.assertTrue(run(other, "cortada-por=erro-grave"))
        self.assertTrue(run(other, "cortadas-so-por=erro-grave"))

    # AC-VOZ-13: a fala da treinadora e a narração do adversário saem nessa ordem (balão concluído de cada uma), mesmo sem clipe em disco.
    def test_ac_voz_13_balloon_order(self):
        ok = [L("12:00:00.000", "balão sarah sem áudio [OPINIAO.queen_early_poor.1] 1/1"), L("12:00:03.000", "balão sarah com áudio [PARTIDA.mova.1] 2/2")]
        self.assertFalse(run(ok, "ordem-balao=OPINIAO,PARTIDA.mova"))
        self.assertTrue(run(ok[::-1], "ordem-balao=OPINIAO,PARTIDA.mova"))
        self.assertTrue(run(ok[:1], "ordem-balao=OPINIAO,PARTIDA.mova"))  # a narração nunca saiu

    # AC-VOZ-07 (aberturas): a Sarah diz o nome de cada abertura (NOME.27 Vienense, NOME.37 Londres, NOME.09 Caro-Kann), nessa ordem; id exato, sem prefixo (NOME.09 != NOME.090).
    def test_ac_voz_07_opening_names_spoken_in_order(self):
        ok = [fala("12:00:00.000", "NOME.27"), fala("12:00:30.000", "PARTIDA.mova.1"), fala("12:01:00.000", "NOME.37"), fala("12:02:00.000", "NOME.09")]
        self.assertFalse(run(ok, "fala-id=NOME.27,NOME.37,NOME.09"))
        self.assertTrue(run(ok[:2] + ok[3:], "fala-id=NOME.27,NOME.37,NOME.09"))  # Londres sem nome
        self.assertTrue(run([fala("12:00:00.000", "NOME.090")], "fala-id=NOME.09"))  # prefixo não vale
        self.assertTrue(run([fala("12:00:00.000", "NOME.37", owner="phael")], "fala-id=NOME.37"))  # só a Sarah conta
        self.assertTrue(run(ok[::-1], "fala-id=NOME.27,NOME.37,NOME.09"))  # fora de ordem

    # AC-REV-02: cena, porquê e lição em sequência, sem corte (o defeito do walk de 27/11: só a lição tocava).
    # AC-REV-02 (reteste #685): MAPA.volta.1 cortada ao abrir a revisão não reprova; cortada de REV.* reprova; sem prefixo o rigor é geral.
    def test_ac_rev_02_cut_check_scoped_to_review_prefix(self):
        mapa = [L("12:00:00.000", "balão sarah cortada [MAPA.volta.1] 0/1 (cortadas 1)")]
        rev = [L("12:00:00.000", "balão sarah cortada [REV.porque.geral.2] 0/1 (cortadas 1)")]
        self.assertFalse(run(mapa, "sem-cortada=REV"))
        self.assertTrue(run(rev, "sem-cortada=REV"))
        self.assertTrue(run(mapa, "sem-cortada"))  # a regra geral não foi afrouxada

    def test_ac_rev_02_three_plays_in_order(self):
        ok = [L("12:00:00.0" + "00", "play REV.cena.custou.1 a"), L("12:00:05.000", "play REV.porque.mate1.1 b"), L("12:00:10.000", "play REV.licao.11 c")]
        self.assertFalse(run(ok, "ordem=REV.cena,REV.porque,REV.licao", "sem-cortada"))
        only_licao = [L("12:00:10.000", "play REV.licao.11 c")]
        self.assertTrue(run(only_licao, "ordem=REV.cena,REV.porque,REV.licao"))
        cut = ok + [L("12:00:01.000", "balão sarah cortada [REV.cena.custou.1] 0/1 (cortadas 1)")]
        self.assertTrue(run(cut, "sem-cortada"))
        swapped = [ok[2], ok[0], ok[1]]
        self.assertTrue(run(swapped, "ordem=REV.cena,REV.porque,REV.licao"))

    # AC-VOZ-06 / AC-VOZ-11 / AC-VOZ-08 / AC-VOZ-12
    def test_ac_voz_06_first_fala_needs_pack_loaded(self):
        self.assertTrue(run([fala("12:00:00.000", "A", extra="hasPack=false motivo=x")], "primeira-fala-haspack"))
        self.assertFalse(run([fala("12:00:00.000", "A")], "primeira-fala-haspack"))

    def test_ac_voz_11_first_fala_not_tts(self):
        self.assertTrue(run([fala("12:00:00.000", "PARTIDA.inicio.1", motor="tts", owner="coach")], "primeira-fala-sem-tts"))
        self.assertFalse(run([fala("12:00:00.000", "PARTIDA.inicio.1"), fala("12:00:01.000", "B", motor="tts")], "primeira-fala-sem-tts"))

    def test_ac_voz_08_no_uncovered_or_dropped_balloon(self):
        self.assertTrue(run([L("12:00:00.000", "balão sarah sem áudio [X] 0/1")], "sem-balao-sem-audio-sarah"))
        self.assertTrue(run([L("12:00:00.000", "balão sarah trocado antes de aparecer [X]")], "sem-descartada"))
        self.assertFalse(run([L("12:00:00.000", "balão sarah com áudio [X] 1/1")], "sem-balao-sem-audio-sarah", "sem-descartada"))

    def test_ac_voz_12_play_after_mute_fails(self):
        muted = fala("12:00:01.000", "A", motor="texto", extra="hasPack=true motivo=mudo")
        self.assertFalse(run([L("12:00:00.000", "play A 1"), muted], "mudo-sem-play"))  # play antes de desligar é normal
        self.assertTrue(run([muted, L("12:00:02.000", "play B 1")], "mudo-sem-play"))
        self.assertTrue(run([L("12:00:00.000", "play A 1")], "mudo-sem-play"))  # a voz nunca ficou desligada

    def test_unknown_token_and_non_voice_lines_ignored(self):
        self.assertTrue(run([], "inventado"))
        noise = ["11-27 12:00:00.000 I/ChessTier( 1): fala owner=sarah motor=tts", "garbage"]
        self.assertFalse(run(noise, "sem-tts-sarah"))  # outra tag não conta


class AcScriptsTest(unittest.TestCase):
    ac = sorted(f for f in os.listdir(os.path.join(ROOT, ".maestro")) if f.startswith("ac-"))
    book = {k: v for k, v in json.load(open(os.path.join(ROOT, "docs", "aceite", "status.json"))).items()}

    def test_scripts_exist_and_each_voice_token_is_known(self):
        self.assertEqual(len(self.ac), 16)
        for f in self.ac:
            toks = vc.tokens_of_script(os.path.join(ROOT, ".maestro", f))
            for t in toks:  # token desconhecido reprova com a mensagem "token desconhecido"
                self.assertFalse(any("desconhecido" in m for m in vc.check("", [t])), f"{f}: {t}")

    def test_every_script_is_listed_in_status_json_for_its_id(self):
        for f in self.ac:
            ac_id = re.match(r"(ac-[a-z]+-\d+)", f).group(1).upper()
            self.assertIn(ac_id, self.book)
            self.assertIn(f[:-5], self.book[ac_id]["roteiro"], f"{ac_id}: status.json não cita {f[:-5]}")

    def test_asserted_balloon_texts_exist_in_the_sarah_catalog(self):
        cat = json.load(open(os.path.join(ROOT, "composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json")))
        texts = [x["texto"] for k in cat.values() if isinstance(k, list) for x in k if isinstance(x, dict) and "texto" in x]
        for f in self.ac:
            for m in re.finditer(r'visible:\s*"([^"]*\.\*[^"]*)"', open(os.path.join(ROOT, ".maestro", f), encoding="utf-8").read()):
                alts = m.group(1).split("|")
                # "Jogo livre contra Sarah.*" é o aviso de abertura (match_free_notice, strings.xml), não fala do catálogo (#792, gate v9).
                if not any(a.startswith(("Posição", "Lance-chave", "Lição", "Jogo livre contra")) for a in alts):
                    for a in alts:
                        self.assertTrue(any(re.fullmatch(a, t, re.S) for t in texts), f"{f}: nenhuma fala do catálogo casa com {a!r}")

    def test_free_match_opening_notice_asserted_by_scripts_is_the_app_string(self):
        # AC-VOZ-01/03/04/06/07/11/12 (gate v9): os roteiros esperam "Jogo livre contra Sarah.*"; o texto vem de match_free_notice.
        xml = open(os.path.join(ROOT, "composeApp/src/commonMain/composeResources/values/strings.xml"), encoding="utf-8").read()
        self.assertRegex(xml, r'name="match_free_notice">Jogo livre contra %1\$s ')
        for n in ("01", "03", "04", "06", "07", "11", "12"):
            self.assertIn('visible: "Jogo livre contra Sarah.*"', open(os.path.join(ROOT, ".maestro", f"ac-voz-{n}.yaml"), encoding="utf-8").read())

    def test_asserted_ui_texts_exist_in_strings_xml(self):
        xml = open(os.path.join(ROOT, "composeApp/src/commonMain/composeResources/values/strings.xml"), encoding="utf-8").read()
        for f in self.ac:
            for m in re.finditer(r'(?:visible|tapOn|assertVisible|text):\s*"([^"]+)"', open(os.path.join(ROOT, ".maestro", f), encoding="utf-8").read()):
                t = m.group(1)
                if ".*" in t or t in ("§espera§", "ANDAR 1 · SARAH") or "|" in t or "[" in t:  # "[" = seletor regex (relógio m:ss)  # a placa da partida é montada por match_plate
                    continue
                self.assertIn(">" + t + "<", xml.replace("&amp;", "&"), f"{f}: texto fora do strings.xml: {t!r}")


if __name__ == "__main__":
    unittest.main()

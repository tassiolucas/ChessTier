"""Guarda do roteiro do emulador (scripts/emulator/scenarios.sh) contra o app e contra a cota de artefatos.

Pedido do Dono (07/12): o job `emulador` falhava em toda rodada (runs 47752446137 e 146433327936 do #892) e a cota de artefatos
encheu de novo. Infra de CI: sem id próprio no livro de aceite. Os textos que o roteiro espera vêm do app:
 - AC-JOG-13: "Começar a partida" abre a bottom sheet "Contra quem você joga?"; a partida só começa em "Jogar".
 - AC-JOG-11: a partida livre não mostra mais o aviso "Primeira partida" (botão "Começar" saiu).
Cada teste lê o texto de strings.xml (fonte da verdade) em vez de repetir o literal, então uma renomeação no app reprova aqui,
antes de custar uma rodada de 50 min no emulador.
"""
import os
import re
import unittest
from xml.etree import ElementTree

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
SCEN = open(os.path.join(ROOT, "scripts/emulator/scenarios.sh"), encoding="utf-8").read()
GH = os.path.join(ROOT, ".github")


def string(nome):
    xml = os.path.join(ROOT, "composeApp/src/commonMain/composeResources/values/strings.xml")
    for e in ElementTree.parse(xml).getroot().iter("string"):
        if e.get("name") == nome:
            return e.text
    raise KeyError(nome)


def corpo_do_body(nome):
    m = re.search(r"^%s\(\) \{[^\n]*\n(.*?)^\}" % nome, SCEN, re.S | re.M)
    assert m, nome
    return m.group(1)


class RoteiroEmuladorTest(unittest.TestCase):
    def test_step_nao_recebe_flag_de_obrigatorio(self):
        # `step <nome> <comando...>`: o "1" legado virava o comando (`1: command not found`) e derrubava free-review.
        ruins = re.findall(r"^\s*step\s+\S+\s+[01]\s", SCEN, re.M)
        self.assertEqual([], ruins)

    def test_contador_de_posicao_e_o_do_app(self):
        # academy e tactics-motives esperavam "Puzzle 1 de"; o app mostra "Posição 1 de N".
        prefixo = string("lesson_puzzle_counter").split("%")[0].strip() + " 1 de"
        self.assertEqual("Posição 1 de", prefixo)
        self.assertNotIn("Puzzle 1 de", SCEN)
        self.assertIn('wait_text "%s"' % prefixo, SCEN)

    def test_texto_da_seta_guiada_e_o_do_app(self):
        # bird-guided esperava "Siga a seta verde"; o app diz só "Siga a seta" (a seta não é verde, #735).
        seta = string("academy_training_follow_arrow")
        self.assertIn('bird_run "%s"' % seta, SCEN)
        self.assertNotIn("seta verde", SCEN)

    def test_partida_livre_confirma_na_sheet_do_adversario(self):
        # AC-JOG-13 e AC-JOG-11: depois de "Começar a partida" vem a sheet com "Jogar"; não há mais o diálogo "Começar".
        jogar = string("free_opp_play")
        for body in ("body_free_play", "body_free_resume"):
            self.assertRegex(corpo_do_body(body), r'step free-intro wait_tap "%s"' % re.escape(jogar), body)
            self.assertNotRegex(corpo_do_body(body), r'wait_tap "Começar"', body)


    def test_revisao_abre_pela_lista_de_temas(self):
        # #694: o Treino livre abre na lista "Seus erros por tema"; a primeira posição ("Dica") só vem depois de "Revisar tudo (n)".
        revisar = string("mistake_review_all").split("(")[0].strip()
        self.assertEqual("Revisar tudo", revisar)
        corpo = corpo_do_body("body_free_review")
        self.assertRegex(corpo, r'step review-all wait_tap "%s"' % revisar)
        self.assertLess(corpo.index("review-all"), corpo.index("review-open"))

    def test_erro_no_treino_bird_nao_depende_de_tocar_a_tempo(self):
        # #589: depois do erro a posição volta sozinha (AUTO_RETRY_MS); "Jogar de novo" só some a tempo de quem corre.
        corpo = corpo_do_body("bird_alone_with_error")
        self.assertNotRegex(corpo, r'wait_tap "Jogar de novo" 20 \|\| return 1')
        self.assertIn("posição voltou", corpo)


    def test_dica_da_revisao_e_o_caminho_do_lance(self):
        # A dica final da revisão é "De e2 para e4." (lesson_puzzle_detail_path), não mais "casa e2".
        self.assertEqual("De %1$s para %2$s.", string("lesson_puzzle_detail_path"))
        corpo = corpo_do_body("review_play_one")
        self.assertIn("De [a-h][1-8] para", corpo)
        self.assertNotIn("casa [a-h][1-8]", corpo)

    def test_comentario_nao_engole_o_break_da_dica(self):
        # Um comentário no fim da linha `sq=$(...); [ -n "$sq" ] && break` comentava o break (run 47787341594, academy-move).
        for nome in ("academy_move_by_hint", "review_play_one"):
            linha = [l for l in corpo_do_body(nome).splitlines() if "sq=$(UI texts" in l]
            self.assertEqual(1, len(linha), nome)
            self.assertNotIn(" #", linha[0], nome)
            self.assertIn('[ -n "$sq" ] && break', linha[0], nome)

    def test_dica_da_academia_segue_com_casa(self):
        self.assertIn("casa [a-h][1-8]", corpo_do_body("academy_move_by_hint"))

    def test_resposta_certa_da_revisao_nao_depende_da_fala_sorteada(self):
        # A fala depois do acerto sai de um sorteio da Sarah ("Muito bem. Errar faz parte..."): o sinal estável é o botão.
        self.assertEqual("Próxima posição", string("lesson_puzzle_next"))
        corpo = corpo_do_body("review_play_one")
        self.assertIn("review_solved", corpo)
        self.assertIn('"Próxima posição"', corpo_do_body("review_solved"))

    def test_carta_virada_espera_o_porque_e_nao_a_faixa_abaixo_da_dobra(self):
        # Com a carta virada o porquê ocupa a tela e a faixa "Agora jogue esse lance no tabuleiro" fica fora da vista, onde o
        # uiautomator não a lista (bird-pile, run 47780284787). O que prova a carta virada é o título "Por que".
        corpo = corpo_do_body("bird_card")
        self.assertNotIn('wait_text "Agora jogue esse lance', corpo)
        self.assertIn('wait_text "%s"' % string("academy_training_why_title"), corpo)

    def test_resposta_do_motor_espera_o_download_da_rede(self):
        # A rede do Stockfish baixa no primeiro uso ("A rede ... ainda não foi baixada"): 30 s não bastam num runner lento.
        corpo = corpo_do_body("reply_after_move")
        self.assertIn("ainda não foi baixada", corpo)
        self.assertRegex(corpo, r"for i in \$\(seq 1 (\d+)\)")
        self.assertGreaterEqual(int(re.search(r"seq 1 (\d+)", corpo).group(1)) * 2, 90)


class CotaDeArtefatosTest(unittest.TestCase):
    def wf(self, nome):
        return open(os.path.join(GH, "workflows", nome), encoding="utf-8").read()

    def test_apk_debug_so_sobe_como_artefato_sem_ci_share(self):
        # O APK de cada SHA já fica em /ci-share/apk (#885); subir os ~39 MB também a cada push era o maior consumo da cota.
        for nome in ("tests.yml", "regression.yml"):
            t = self.wf(nome)
            guarda = re.search(r"- name: Guardar APK do SHA em /ci-share\n(?:\s+if:.*\n)?\s+id: (\w+)\n(?:.*\n)*?\s+run: (.*)", t)
            self.assertTrue(guarda, nome + ": o passo de /ci-share precisa de id")
            self.assertIn('>> "$GITHUB_OUTPUT"', guarda.group(2), nome)
            up = re.search(r"- name: Publicar APK debug\n(.*?)(?=\n      - |\n\S|\Z)", t, re.S).group(1)
            self.assertIn("steps.%s.outputs.local != 'true'" % guarda.group(1), up, nome)

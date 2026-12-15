import os
import re
import stat
import subprocess
import tempfile
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
WF = os.path.join(ROOT, ".github/workflows/ios-ipa.yml")
SH = os.path.join(ROOT, "scripts/ci/ios-ipa.sh")
DOC = os.path.join(ROOT, "docs/work/qa/ios-ipa.md")
PROJECT_YML = os.path.join(ROOT, "iosApp/project.yml")


def ler(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


class WorkflowIosIpaTest(unittest.TestCase):
    """AC-REL-12: .ipa iOS não assinado, sob demanda, sem segredos, na cota grátis (macOS conta 10x)."""

    def setUp(self):
        self.t = ler(WF)

    def test_gatilho_so_manual(self):
        # Sem push/pull_request/schedule: macOS gasta 10x e o plano grátis tem ~200 min de macOS por mês.
        bloco = re.search(r"^on:\n(.*?)(?=^\S)", self.t, re.S | re.M).group(1)
        self.assertRegex(bloco, r"^  workflow_dispatch:", "falta workflow_dispatch")
        for g in ("push", "pull_request", "schedule", "workflow_run", "pull_request_target"):
            self.assertNotRegex(bloco, r"^  %s:" % g, "gatilho automático proibido: " + g)
        self.assertRegex(bloco, r"(?m)^    inputs:\n      ref:", "input opcional 'ref'")

    def test_macos_hospedado(self):
        self.assertRegex(self.t, r"(?m)runs-on:\s*macos-15\s*$")  # AC-REL-13: macos-15 com o Xcode 26 selecionado também no .ipa
        self.assertIn("Xcode_26", self.t)
        self.assertNotRegex(self.t, r"runs-on:\s*macos-(14|latest)\b")
        self.assertNotIn("vars.CI_RUNNER", self.t)  # nossos runners são Linux

    def test_xcode_26_selecionado_antes_do_archive(self):
        # AC-REL-13: mesmo Xcode 26 do TestFlight, para o .ipa de teste compilar com o mesmo SDK.
        i = self.t.index("- name: Selecionar o Xcode 26")
        self.assertLess(i, self.t.index("xcodebuild archive"))
        self.assertIn("/Applications/Xcode_26", self.t[i:i + 900])

    def test_assinatura_desligada_so_na_linha_de_comando(self):
        # AC-REL-13: o project.yml não desliga a assinatura (quebrava o TestFlight); o .ipa sem assinatura a desliga aqui.
        y = "\n".join(l for l in ler(PROJECT_YML).splitlines() if not l.lstrip().startswith("#"))
        self.assertNotIn("CODE_SIGNING_ALLOWED", y)
        self.assertRegex(self.t, r"xcodebuild archive[^\n]*\\\n(?:[^\n]*\\\n)*[^\n]*CODE_SIGNING_ALLOWED=NO")

    def test_fila_sem_cancelar(self):
        m = re.search(r"^concurrency:\n(.*?)(?=^\S)", self.t, re.S | re.M)
        self.assertIsNotNone(m, "falta concurrency")
        self.assertRegex(m.group(1), r"(?m)group:\s*ios-ipa\s*$")
        self.assertRegex(m.group(1), r"cancel-in-progress:\s*false")

    def test_sem_segredos_e_sem_assinatura(self):
        self.assertNotIn("secrets.", self.t)
        self.assertIn("CODE_SIGNING_ALLOWED=NO", self.t)
        self.assertIn("CODE_SIGNING_REQUIRED=NO", self.t)
        self.assertIn("xcodebuild", self.t)
        self.assertIn("archive", self.t)
        self.assertRegex(self.t, r"Payload")

    def test_ipa_vai_para_release_pre_lancamento_e_nao_para_artefato(self):
        # AC-REL-12: a cota de artefatos da conta é mensal e estourou (run 49068398510: "Artifact storage quota has been hit");
        # asset de release não conta nessa cota.
        self.assertNotIn("upload-artifact", self.t)
        self.assertRegex(self.t, r"(?m)^    permissions:\n      contents:\s*write\s*$")
        self.assertRegex(self.t, r"(?m)^permissions:\n  contents:\s*read\s*$")  # o padrão do workflow continua só leitura
        self.assertRegex(self.t, r'gh release create "ios-\$\{?SHA\}?" .*--prerelease')
        self.assertRegex(self.t, r"--title ")
        self.assertRegex(self.t, r"ChessTier-\$\{?SHA\}?\.ipa")
        self.assertRegex(self.t, r"gh release upload .*--clobber")  # re-disparo do mesmo sha não falha
        self.assertRegex(self.t, r"GH_TOKEN:\s*\$\{\{\s*github\.token\s*\}\}")
        self.assertNotIn("secrets.", self.t)

    def test_retencao_curta_mantem_so_os_3_ultimos_releases_ios(self):
        m = re.search(r"- name: Apagar releases ios-\* antigos\n(.*?)(?=\n      - |\Z)", self.t, re.S)
        self.assertIsNotNone(m, "falta o passo que apaga releases antigos")
        b = m.group(1)
        self.assertIn("gh release list", b)
        self.assertIn("ios-", b)
        self.assertRegex(b, r"tail -n \+4")  # pula os 3 mais novos
        self.assertIn("gh release delete", b)
        self.assertIn("--cleanup-tag", b)  # a tag ios-<sha> também some

    def test_tem_cache_e_timeout(self):
        self.assertRegex(self.t, r"(?m)^    timeout-minutes:\s*40\s*$")
        self.assertRegex(self.t, r"path:\s*~/\.konan")
        self.assertRegex(self.t, r"gradle/actions/setup-gradle@")
        self.assertNotRegex(self.t, r"cache-read-only:\s*true")  # o primeiro run precisa gravar o cache

    def test_gasta_o_minimo_de_macos(self):
        # O Android SDK (~1 GB) não é necessário para compilar o alvo iOS: a configuração do Gradle passa sem ele.
        self.assertNotIn("setup-android", self.t)
        self.assertNotIn("android-actions", self.t)
        # Sem testes no job (o CI de PR é quem testa) e só o aparelho (iosArm64), nunca o simulador.
        self.assertNotRegex(self.t, r"jvmTest|desktopTest|connectedCheck|testDebug|\btest\b.*gradlew")
        self.assertNotIn("SimulatorArm64", self.t)
        self.assertNotIn("iosX64", self.t)

    def test_um_unico_build_do_framework_pelo_xcode(self):
        # O Gradle roda uma vez, dentro do xcodebuild (preBuildScript); um passo separado de link compilaria duas vezes.
        self.assertNotRegex(self.t, r"gradlew")
        self.assertNotIn("linkReleaseFramework", self.t)
        self.assertEqual(1, len(re.findall(r"xcodebuild archive", self.t)))

    def test_configuracao_debug_por_padrao_para_caber_na_cota(self):
        # AC-REL-12: Debug (sem otimização do Kotlin/Native) liga o framework em bem menos minutos de macOS.
        bloco = re.search(r"(?m)^      configuracao:\n((?:        .*\n)+)", self.t)
        self.assertIsNotNone(bloco, "falta o input 'configuracao'")
        b = bloco.group(1)
        self.assertRegex(b, r"(?m)^        type:\s*choice\s*$")
        self.assertRegex(b, r"(?m)^        default:\s*Debug\s*$")
        self.assertRegex(b, r"(?ms)options:\s*\n\s+- Debug\s*\n\s+- Release\s*$")

    def test_xcodebuild_usa_a_configuracao_escolhida(self):
        # Nada de "-configuration Release" fixo: o valor vem do input, via env (sem interpolar no script).
        self.assertNotRegex(self.t, r"-configuration\s+Release")
        self.assertRegex(self.t, r"(?m)^\s+CONFIGURACAO:\s*\$\{\{\s*inputs\.configuracao\s*\|\|\s*'Debug'\s*\}\}\s*$")
        self.assertRegex(self.t, r'-configuration "\$CONFIGURACAO"')
        self.assertNotRegex(self.t, r"run:.*\$\{\{\s*inputs\.configuracao")

    def test_cache_do_konan_e_gravado_mesmo_em_falha(self):
        m = re.search(r"- name: Konan \(gravar cache\)\n(.*?)(?=\n      - |\Z)", self.t, re.S)
        self.assertIsNotNone(m)
        self.assertRegex(m.group(1), r"if:\s*always\(\)\s*&&\s*steps\.konan\.outputs\.cache-hit != 'true'")

    def test_yaml_sem_tabs_e_passos_com_nome_ou_uses(self):
        self.assertNotIn("\t", self.t)
        passos = re.search(r"^    steps:\n(.*)\Z", self.t, re.S | re.M).group(1)
        for bloco in re.split(r"(?m)^      - ", passos)[1:]:
            self.assertRegex(bloco, r"^(uses:|name:|id:|run:)")


class ProjetoXcodeIosTest(unittest.TestCase):
    """AC-REL-12: framework e recursos do Compose entram no .app pela integração padrão do KMP."""

    def setUp(self):
        self.y = ler(os.path.join(ROOT, "iosApp/project.yml"))

    def test_prebuild_chama_embed_and_sign(self):
        self.assertRegex(self.y, r"(?m)^    preBuildScripts:")
        self.assertIn(":composeApp:embedAndSignAppleFrameworkForXcode", self.y)
        self.assertRegex(self.y, r"(?m)^\s+ENABLE_USER_SCRIPT_SANDBOXING:\s*\"?NO\"?")  # senão o Xcode bloqueia o Gradle

    def test_framework_vem_da_pasta_do_xcode_e_nao_do_link_manual(self):
        self.assertIn("composeApp/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)", self.y)
        self.assertNotIn("releaseFramework", self.y)

    def test_prebuild_so_aceita_debug_ou_release(self):
        # AC-REL-12: o embedAndSign deriva Debug/Release de CONFIGURATION (do -configuration do xcodebuild);
        # qualquer outro valor falha cedo em vez de gastar minutos de macOS com o framework errado.
        self.assertRegex(self.y, r"case \"\$CONFIGURATION\" in\s*\n\s*Debug\|Release\)")

    def test_nome_do_framework_bate_com_o_gradle(self):
        g = ler(os.path.join(ROOT, "composeApp/build.gradle.kts"))
        nome = re.search(r'baseName = "(\w+)"', g).group(1)
        self.assertIn("-framework " + nome, self.y)
        self.assertIn("import " + nome, ler(os.path.join(ROOT, "iosApp/iosApp/iOSApp.swift")))

    def test_swift_chama_o_main_view_controller_que_existe_no_ios_main(self):
        kt = ler(os.path.join(ROOT, "composeApp/src/iosMain/kotlin/app/chesstier/MainViewController.kt"))
        self.assertRegex(kt, r"(?m)^fun MainViewController\(\)")
        # Função de topo em MainViewController.kt vira MainViewControllerKt no Objective-C/Swift.
        self.assertIn("MainViewControllerKt.MainViewController()", ler(os.path.join(ROOT, "iosApp/iosApp/iOSApp.swift")))


class CommonMainSemJvmTest(unittest.TestCase):
    """AC-REL-12: o app nunca compilou para iOS porque commonMain usava API só da JVM (Kotlin/Native não tem)."""

    PROIBIDO = [
        (r"\bsortedMapOf\(", "sortedMapOf é java.util"),
        (r"\.toSortedMap\(", "toSortedMap é JVM"),
        (r"\.putIfAbsent\(", "putIfAbsent é java.util.Map"),
        (r"\"\.format\(|\)\.format\(", "String.format é JVM; use padStart/formatação própria"),
    ]

    def arquivos(self):
        for modulo in ("shared", "composeApp"):
            base = os.path.join(ROOT, modulo, "src/commonMain/kotlin")
            for dp, _, fs in os.walk(base):
                for f in fs:
                    if f.endswith(".kt"):
                        yield os.path.join(dp, f)

    def test_sem_api_so_da_jvm(self):
        erros = []
        for p in self.arquivos():
            for n, linha in enumerate(ler(p).splitlines(), 1):
                cod = linha.split("//")[0]
                for rx, porque in self.PROIBIDO:
                    if re.search(rx, cod):
                        erros.append("%s:%d %s" % (os.path.relpath(p, ROOT), n, porque))
        self.assertEqual([], erros)

    def test_volatile_importa_kotlin_concurrent(self):
        erros = []
        for p in self.arquivos():
            t = ler(p)
            if re.search(r"(?m)^\s*@Volatile\b|\s@Volatile\s", t) and "import kotlin.concurrent.Volatile" not in t:
                erros.append(os.path.relpath(p, ROOT))
        self.assertEqual([], erros)

    def test_ios_sem_dependencia_do_firebase(self):
        g = ler(os.path.join(ROOT, "shared/build.gradle.kts"))
        bloco = re.search(r"iosMain\.dependencies \{(.*?)\n        \}", g, re.S).group(1)
        self.assertNotIn("firebase", bloco)


class PoliticaRetencaoIosTest(unittest.TestCase):
    def test_ios_ipa_fora_da_politica_de_artefatos(self):
        # AC-REL-12: o .ipa é asset de release (retenção: 3 últimos), então a política de retenção de artefatos
        # não lista ios-ipa e nenhum passo upload-artifact do workflow pode existir (seria reprovado lá).
        pol = ler(os.path.join(ROOT, "scripts/ci/test_retencao_artefatos.py"))
        self.assertNotIn("ios-ipa", pol)
        self.assertNotIn("upload-artifact", ler(WF))


class ScriptIosIpaTest(unittest.TestCase):
    def test_executavel_e_sintaxe(self):
        self.assertTrue(os.stat(SH).st_mode & stat.S_IXUSR)
        subprocess.run(["bash", "-n", SH], check=True)

    def test_dispara_espera_e_baixa_com_gh_falso(self):
        with tempfile.TemporaryDirectory() as d:
            bin_, out, log = os.path.join(d, "bin"), os.path.join(d, "out"), os.path.join(d, "gh.log")
            os.makedirs(bin_)
            gh = os.path.join(bin_, "gh")
            with open(gh, "w") as f:
                f.write(
                    '#!/usr/bin/env bash\necho "$*" >> "%s"\n'
                    'case "$1 $2" in\n'
                    '  "run list") echo 4242;;\n'
                    '  "run view") echo abcd1234;;\n'
                    '  "release download") mkdir -p "${@: -1}"; echo ipa > "${@: -1}/app.ipa";;\n'
                    "esac\n" % log
                )
            os.chmod(gh, 0o755)
            env = {**os.environ, "PATH": bin_ + ":" + os.environ["PATH"], "IOS_IPA_POLL": "0"}
            r = subprocess.run(["bash", SH, "v1.2.3", out], capture_output=True, text=True, env=env)
            self.assertEqual(0, r.returncode, r.stderr)
            chamadas = ler(log)
            self.assertIn("workflow run ios-ipa.yml --ref v1.2.3", chamadas)
            self.assertIn("run watch 4242", chamadas)
            self.assertIn("run view 4242", chamadas)
            self.assertIn("release download ios-abcd1234", chamadas)
            self.assertNotIn("run download", chamadas)
            self.assertTrue(os.path.exists(os.path.join(out, "app.ipa")))

    def test_configuracao_opcional_vai_como_input(self):
        # AC-REL-12: sem IOS_IPA_CONFIGURACAO o script não manda input (vale o padrão Debug do workflow).
        with tempfile.TemporaryDirectory() as d:
            bin_, log = os.path.join(d, "bin"), os.path.join(d, "gh.log")
            os.makedirs(bin_)
            gh = os.path.join(bin_, "gh")
            with open(gh, "w") as f:
                f.write('#!/usr/bin/env bash\necho "$*" >> "%s"\n[ "$1 $2" = "run list" ] && echo 7\n'
                        '[ "$1 $2" = "run view" ] && echo abcd1234\n[ "$1 $2" = "release download" ] && mkdir -p "${@: -1}"\nexit 0\n' % log)
            os.chmod(gh, 0o755)
            base = {**os.environ, "PATH": bin_ + ":" + os.environ["PATH"], "IOS_IPA_POLL": "0"}
            base.pop("IOS_IPA_CONFIGURACAO", None)
            subprocess.run(["bash", SH, "v1", os.path.join(d, "o1")], capture_output=True, env=base)
            self.assertNotIn("configuracao=", ler(log))
            os.remove(log)
            subprocess.run(["bash", SH, "v1", os.path.join(d, "o2")], capture_output=True,
                           env={**base, "IOS_IPA_CONFIGURACAO": "Release"})
            self.assertIn("-f configuracao=Release", ler(log))

    def test_sem_argumento_falha(self):
        r = subprocess.run(["bash", SH], capture_output=True, text=True)
        self.assertNotEqual(0, r.returncode)


class DocIosIpaTest(unittest.TestCase):
    def test_doc_cobre_o_essencial(self):
        t = ler(DOC)
        for k in ("gh workflow run ios-ipa.yml --ref", "Releases", "pré-lançamento", "ios-<sha curto>", "3 últimos", "Sideloadly", "AltStore", "7 dias", "3 apps", "minutos",
                  "configuracao", "Debug"):
            self.assertIn(k, t)


class InfoPlistIosTest(unittest.TestCase):
    """AC-REL-12 (o app abre no iPhone): o Compose Multiplatform iOS derruba o app ao abrir se o Info.plist
    não tiver CADisableMinimumFrameDurationOnPhone = true (checagem estrita em iPhone com ProMotion).
    INFOPLIST_KEY_* não cobre essa chave: ela vai em `info.properties` do XcodeGen."""

    def setUp(self):
        self.t = ler(PROJECT_YML)

    def test_chave_de_frame_rate_no_info_plist(self):
        m = re.search(r"(?m)^    info:\n((?:      .*\n|\n)+)", self.t)
        self.assertIsNotNone(m, "falta `info:` no target iosApp (sem ele o plist não recebe a chave)")
        info = m.group(1)
        self.assertRegex(info, r"(?m)^      path:\s*\S*Info\.plist\s*$")
        self.assertRegex(info, r"(?m)^      properties:\s*$")
        self.assertRegex(info, r"(?m)^        CADisableMinimumFrameDurationOnPhone:\s*true\s*$")

    def test_mantem_nome_orientacoes_launch_screen_e_icone(self):
        for k in (
            "INFOPLIST_KEY_CFBundleDisplayName: ChessTier",
            "INFOPLIST_KEY_UILaunchScreen_Generation: YES",
            "INFOPLIST_KEY_UISupportedInterfaceOrientations:",
            "UIInterfaceOrientationLandscapeLeft",
            "ASSETCATALOG_COMPILER_APPICON_NAME: AppIcon",
            "GENERATE_INFOPLIST_FILE: YES",
        ):
            self.assertIn(k, self.t)

    def test_workflow_confere_a_chave_no_app_gerado(self):
        # Rede de segurança no macOS: se o plist final perder a chave, o build falha antes de empacotar o .ipa.
        t = ler(WF)
        self.assertIn("CADisableMinimumFrameDurationOnPhone", t)


class LivroDeAceiteTest(unittest.TestCase):
    def test_item_ac_rel_12_no_livro_e_no_status(self):
        self.assertIn("### AC-REL-12", ler(os.path.join(ROOT, "docs/aceite/release.md")))
        self.assertIn('"AC-REL-12"', ler(os.path.join(ROOT, "docs/aceite/status.json")))


if __name__ == "__main__":
    unittest.main()

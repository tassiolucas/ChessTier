import os
import plistlib
import re
import stat
import struct
import subprocess
import tempfile
import unittest
import zipfile

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
WF = os.path.join(ROOT, ".github/workflows/ios-testflight.yml")
VER = os.path.join(ROOT, "scripts/ci/ios-version.sh")
VERIFICA = os.path.join(ROOT, "scripts/ci/ios-verifica-ipa.sh")
DOC = os.path.join(ROOT, "docs/work/qa/ios-testflight.md")
PROJECT_YML = os.path.join(ROOT, "iosApp/project.yml")
EXPORT = os.path.join(ROOT, "iosApp/ExportOptions.plist")
PRIVACY = os.path.join(ROOT, "iosApp/iosApp/PrivacyInfo.xcprivacy")
ICON = os.path.join(ROOT, "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png")
SEGREDOS_ASC = ("ASC_KEY_ID", "ASC_ISSUER_ID", "ASC_KEY_P8", "APPLE_TEAM_ID")
SEGREDOS_ASSINATURA = ("IOS_DIST_P12", "IOS_DIST_P12_PASSWORD", "IOS_APPSTORE_PROFILE")
SEGREDOS = SEGREDOS_ASC + SEGREDOS_ASSINATURA
PERFIL = "ChessTier App Store CI"


def ler(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


class WorkflowTestFlightTest(unittest.TestCase):
    """AC-REL-13: iOS Release assinado com certificado e perfil de distribuição (assinatura manual) e enviado ao TestFlight, só sob demanda."""

    def setUp(self):
        self.t = ler(WF)
        # sem as linhas de comentário: contagens e proibições valem para o que executa
        self.code = "\n".join(l for l in self.t.splitlines() if not l.lstrip().startswith("#"))

    def test_gatilho_so_manual_com_input_ref(self):
        bloco = re.search(r"^on:\n(.*?)(?=^\S)", self.t, re.S | re.M).group(1)
        self.assertRegex(bloco, r"^  workflow_dispatch:", "falta workflow_dispatch")
        for g in ("push", "pull_request", "schedule", "workflow_run", "pull_request_target"):
            self.assertNotRegex(bloco, r"^  %s:" % g, "gatilho automático proibido: " + g)
        self.assertRegex(bloco, r"(?m)^    inputs:\n      ref:")

    def test_ref_validada_antes_do_checkout_e_so_rc_ou_main(self):
        # A ref vem do usuário: só 'main' ou tag rc-*, validada via env (nunca interpolada no script) antes de baixar o código.
        i_val = self.t.index("- name: Validar a ref")
        i_co = self.t.index("actions/checkout")
        self.assertLess(i_val, i_co, "validar a ref antes do checkout")
        self.assertRegex(self.t, r"(?m)^\s+REF:\s*\$\{\{\s*inputs\.ref\s*\}\}\s*$")
        self.assertNotRegex(self.t, r"run:[^\n]*\$\{\{\s*inputs\.ref")
        self.assertRegex(self.t, r"\^\(main\|rc-")

    def test_runner_timeout_e_fila(self):
        self.assertRegex(self.t, r"(?m)runs-on:\s*macos-15\s*$")  # AC-REL-13: macos-15 com o Xcode 26 selecionado; SDK do iOS 26 exigido pela App Store
        self.assertRegex(self.t, r"(?m)^    timeout-minutes:\s*40\s*$")
        m = re.search(r"^concurrency:\n(.*?)(?=^\S)", self.t, re.S | re.M)
        self.assertIsNotNone(m)
        self.assertRegex(m.group(1), r"cancel-in-progress:\s*false")
        self.assertNotIn("ios-ipa", m.group(1))  # grupo próprio: não enfileira atrás do .ipa de debug

    def test_permissao_so_leitura(self):
        self.assertRegex(self.t, r"(?m)^permissions:\n  contents:\s*read\s*$")
        self.assertNotRegex(self.t, r"contents:\s*write")

    def test_release_com_assinatura_manual_sem_criar_certificados(self):
        # AC-REL-13: a conta não tinha certificado de distribuição e o export assinava com desenvolvimento. Agora a assinatura é
        # manual (Apple Distribution + perfil 'ChessTier App Store CI') e o xcodebuild NÃO cria mais certificados na nuvem.
        self.assertRegex(self.t, r'-configuration Release')
        self.assertEqual(1, len(re.findall(r"xcodebuild archive", self.code)))
        self.assertEqual(1, len(re.findall(r"xcodebuild -exportArchive", self.code)))
        self.assertNotIn("-allowProvisioningUpdates", self.code)
        self.assertNotIn("-authenticationKey", self.code)
        arch = self.passo("Archive assinado (Release)")
        self.assertIn("CODE_SIGN_STYLE=Manual", arch)
        self.assertIn('CODE_SIGN_IDENTITY="Apple Distribution"', arch)
        self.assertIn('PROVISIONING_PROFILE_SPECIFIER="%s"' % PERFIL, arch)
        self.assertIn('DEVELOPMENT_TEAM="$APPLE_TEAM_ID"', arch)
        self.assertNotIn("CODE_SIGN_STYLE=Automatic", self.t)
        self.assertNotIn("Apple Development", self.code)
        self.assertIn("CODE_SIGNING_ALLOWED=YES", self.t)
        self.assertNotIn("CODE_SIGNING_ALLOWED=NO", self.t)

    def test_keychain_temporario_com_p12_e_perfil_instalados_antes_do_archive(self):
        # AC-REL-13: keychain só do job, p12 liberado ao codesign, perfil em ~/Library/Developer/Xcode/UserData/Provisioning Profiles (Xcode 16+) e cópia no caminho antigo.
        inst = self.passo("Instalar certificado e perfil de distribuição")
        for k in ("security create-keychain", "security unlock-keychain", "security set-keychain-settings",
                  "security list-keychains", "security import", "-T /usr/bin/codesign", "security set-key-partition-list",
                  "apple-tool:,apple:,codesign:", "Library/MobileDevice/Provisioning Profiles", "Library/Developer/Xcode/UserData/Provisioning Profiles", ".mobileprovision", "base64 --decode"):
            self.assertIn(k, inst, k)
        # AC-REL-13: o PlistBuddy não lê de /dev/stdin; o perfil decodificado vai para um arquivo (run 49211059318).
        self.assertNotIn("/dev/stdin", inst)
        self.assertIn("perfil.plist", inst)
        for s in SEGREDOS_ASSINATURA:
            self.assertIn("secrets." + s, inst)
        self.assertIn(PERFIL, inst)  # confere o nome do perfil instalado
        self.assertLess(self.t.index("- name: Instalar certificado e perfil"), self.t.index("xcodebuild archive"))
        # o keychain é o do job, não o login do runner: entra na frente da lista de busca
        self.assertRegex(inst, r"security list-keychains -d user -s .*login\.keychain")

    def test_exporta_com_app_store_connect_sem_enviar(self):
        # AC-REL-13 (erro 4 da Apple, "Invalid Signature"): exportar e enviar são passos separados, para conferir o .ipa antes do envio.
        self.assertIn("-exportOptionsPlist", self.t)
        p = plistlib.loads(open(EXPORT, "rb").read())
        self.assertEqual("app-store-connect", p["method"])
        self.assertEqual("export", p["destination"])
        self.assertEqual("manual", p["signingStyle"])
        self.assertEqual("Apple Distribution", p["signingCertificate"])
        self.assertEqual({"app.chesstier.ios": PERFIL}, p["provisioningProfiles"])
        self.assertIs(False, p["manageAppVersionAndBuildNumber"])  # o número é o nosso (run_number)
        self.assertNotIn("teamID", p)  # o time vem do secret em tempo de execução, não do repositório
        self.assertIn("teamID", self.t)
        exp = self.passo("Exportar o .ipa")
        self.assertNotIn("-allowProvisioningUpdates", exp)

    def test_segredos_exatos_e_nunca_impressos(self):
        usados = set(re.findall(r"secrets\.(\w+)", self.t))
        self.assertEqual(set(SEGREDOS), usados)  # os 4 da API do ASC + os 3 da assinatura manual
        self.assertNotRegex(self.t, r"(?m)^\s*set -[a-z]*x")
        for linha in self.t.splitlines():
            if re.match(r"\s*(echo|printf|cat)\b", linha):
                for s in SEGREDOS:
                    self.assertNotRegex(linha.replace("printf '%s' \"$ASC_KEY_P8\" >", ""), r"\$\{?%s\b" % s, linha)
        # segredo só por env de passo, nunca interpolado no script
        self.assertNotRegex(self.t, r"run:[^\n]*\$\{\{\s*secrets")
        self.assertNotRegex(self.t, r"(?m)^env:")  # nada no nível do workflow

    def test_chave_p8_em_arquivo_temporario_apagado_sempre(self):
        self.assertRegex(self.t, r'printf \'%s\' "\$ASC_KEY_P8" > "\$RUNNER_TEMP/')
        self.assertIn("chmod 600", self.t)
        m = re.search(r"- name: Apagar .*?\n(.*?)(?=\n      - |\Z)", self.t, re.S)
        self.assertIsNotNone(m, "falta o passo que apaga a chave")
        self.assertRegex(m.group(0), r"if:\s*always\(\)")
        self.assertRegex(m.group(1), r"rm -[rf]+ ")
        # o passo de limpeza é o último: nada depois dele pode ler a chave
        self.assertEqual(self.t.rindex("- name: Apagar "), self.t.rindex("- name:"))

    def test_limpeza_sempre_apaga_keychain_perfil_p12_e_p8(self):
        # AC-REL-13: if: always(), último passo; nada de certificado, perfil ou chave sobra no runner.
        lim = self.passo("Apagar chave, perfil e keychain")
        self.assertRegex(lim, r"if:\s*always\(\)")
        self.assertIn("security delete-keychain", lim)
        self.assertIn("$KEYCHAIN_PATH", lim)
        self.assertIn("$PROFILE_PATH", lim)
        self.assertIn("perfil.mobileprovision", lim)
        self.assertIn("private_keys/AuthKey_", lim)
        self.assertIn("$RUNNER_TEMP/asc", lim)
        self.assertIn("dist.p12", lim)
        self.assertEqual(self.t.rindex("- name: Apagar "), self.t.rindex("- name:"))

    def test_verificacao_do_archive_antes_do_envio_e_sem_senha_no_log(self):
        # senha do keychain mascarada; nenhum segredo de assinatura em echo/printf; sem set -x
        inst = self.passo("Instalar certificado e perfil de distribuição")
        self.assertIn("::add-mask::", inst)
        self.assertNotRegex(self.t, r"(?m)^\s*set -[a-z]*x")

    def test_confere_secrets_pelo_nome_sem_valor(self):
        self.assertRegex(self.t, r'\$\{!n\}')
        self.assertIn("::error::", self.t)

    def test_build_number_unico_e_versao_do_android(self):
        self.assertIn("scripts/ci/ios-version.sh", self.t)
        self.assertRegex(self.code, r'ios-version\.sh "\$GITHUB_RUN_NUMBER"')  # = github.run_number
        self.assertRegex(self.t, r"CURRENT_PROJECT_VERSION=")
        self.assertRegex(self.t, r"MARKETING_VERSION=")

    def test_confere_requisitos_da_app_store_antes_do_upload(self):
        # Falha no archive (macOS conta 10x) em vez de uma rejeição só depois do upload.
        i_ex = self.t.index("xcodebuild -exportArchive")
        antes = self.t[:i_ex]
        for k in ("ITSAppUsesNonExemptEncryption", "PrivacyInfo.xcprivacy", "CADisableMinimumFrameDurationOnPhone"):
            self.assertIn(k, antes, k)

    def test_cache_konan_e_sem_android(self):
        self.assertRegex(self.t, r"path:\s*~/\.konan")
        self.assertRegex(self.t, r"if:\s*always\(\)\s*&&\s*steps\.konan\.outputs\.cache-hit != 'true'")
        self.assertNotIn("setup-android", self.t)
        self.assertNotIn("upload-artifact", self.t)

    def test_yaml_sem_tabs_e_passos_com_nome_ou_uses(self):
        self.assertNotIn("\t", self.t)
        passos = re.search(r"^    steps:\n(.*)\Z", self.t, re.S | re.M).group(1)
        for bloco in re.split(r"(?m)^      - ", passos)[1:]:
            self.assertRegex(bloco, r"^(uses:|name:|id:|run:)")

    def test_xcode_26_selecionado_e_conferido_antes_do_build(self):
        # AC-REL-13 (erro 1 da Apple: "built with the iOS 18.5 SDK"): o Xcode 26 é escolhido e conferido antes do archive.
        i_sel = self.t.index("- name: Selecionar o Xcode 26")
        self.assertLess(i_sel, self.t.index("xcodebuild archive"))
        passo = self.t[i_sel:self.t.index("      - ", i_sel + 10)]
        self.assertRegex(passo, r"/Applications/Xcode_26")
        self.assertIn("xcode-select", passo)
        self.assertRegex(passo, r"-ge 26")

    def test_confere_sdk_26_assinatura_real_e_orientacoes_do_ipad(self):
        # AC-REL-13 (erros 1, 2 e 3 da Apple): falha no archive, antes do upload, se algum dos três voltar.
        i_ex = self.t.index("xcodebuild -exportArchive")
        antes = self.t[:i_ex]
        self.assertIn("DTPlatformVersion", antes)  # SDK do iOS 26
        self.assertRegex(antes, r"codesign -dv")  # existe assinatura e não é ad hoc
        self.assertIn("adhoc", antes)
        self.assertIn("UISupportedInterfaceOrientations~ipad", antes)
        self.assertIn("UIInterfaceOrientationPortraitUpsideDown", antes)

    def test_archive_nao_desliga_a_assinatura(self):
        # AC-REL-13 (erro 2): o archive é assinado de verdade (agora já com 'Apple Distribution').
        self.assertNotIn("CODE_SIGNING_REQUIRED=NO", self.t)
        self.assertNotRegex(self.t, r'CODE_SIGN_IDENTITY=""')

    def passo(self, nome):
        i = self.t.index("- name: " + nome)
        j = self.t.find("\n      - ", i + 10)
        return self.t[i:j if j > 0 else len(self.t)]

    def test_envio_separado_com_altool_e_chave_da_api(self):
        # AC-REL-13: o upload é do altool (--apiKey/--apiIssuer), com a .p8 em ~/private_keys, nunca pelo -exportArchive.
        envio = self.passo("Enviar ao TestFlight")
        self.assertRegex(envio, r"xcrun altool --upload-(app|package)")
        self.assertNotIn("-allowProvisioningUpdates", envio)
        self.assertRegex(envio, r"(--type|-t) ios")
        self.assertIn('--apiKey "$ASC_KEY_ID"', envio)
        self.assertIn('--apiIssuer "$ASC_ISSUER_ID"', envio)
        self.assertIn("$HOME/private_keys/AuthKey_${ASC_KEY_ID}.p8", envio)
        self.assertNotIn("-exportArchive", envio)
        # ordem: exporta, confere a assinatura do .ipa, só então envia
        i_ex = self.t.index("- name: Exportar o .ipa")
        i_cf = self.t.index("- name: Conferir a assinatura do .ipa")
        i_up = self.t.index("- name: Enviar ao TestFlight")
        self.assertLess(i_ex, i_cf)
        self.assertLess(i_cf, i_up)
        self.assertIn("scripts/ci/ios-verifica-ipa.sh", self.passo("Conferir a assinatura do .ipa"))

    def test_chave_do_altool_apagada_no_fim(self):
        limpeza = self.passo("Apagar chave, perfil e keychain")
        self.assertIn("private_keys/AuthKey_", limpeza)
        self.assertRegex(limpeza, r"if:\s*always\(\)")

    def test_falha_do_export_imprime_o_log_de_distribuicao(self):
        # AC-REL-13: o erro da Apple vem num .xcdistributionlogs; sem ele o diagnóstico custa outro run de macOS.
        i_ex = self.t.index("- name: Exportar o .ipa")
        diag = self.passo("Log da exportação (só se falhou)")
        self.assertRegex(diag, r"if:\s*failure\(\)")
        self.assertIn("xcdistributionlogs", diag)
        self.assertIn("IDEDistribution", diag)
        self.assertRegex(diag, r"grep -[a-zA-Z]*i[a-zA-Z]*E? .*sign.*requirement.*error")
        self.assertGreater(self.t.index("- name: Log da exportação"), i_ex)
        self.assertIn("id: export", self.passo("Exportar o .ipa"))

    def test_ios_ipa_de_debug_continua_sem_assinatura_e_sem_segredos(self):
        t = ler(os.path.join(ROOT, ".github/workflows/ios-ipa.yml"))
        self.assertNotIn("secrets.", t)
        self.assertIn("CODE_SIGNING_ALLOWED=NO", t)
        self.assertNotIn("allowProvisioningUpdates", t)


class VerificaIpaTest(unittest.TestCase):
    """AC-REL-13 (erro 4 da Apple): o .ipa exportado tem de estar assinado com 'Apple Distribution' e verificar; senão o job falha antes do upload.
    Roda o script real com codesign/security de mentira (no PATH) para os cenários."""

    CODESIGN = """#!/usr/bin/env bash
case "$*" in
  *-dvvv*) echo "Executable=/x/ChessTier" >&2; echo "Authority=$STUB_AUTH" >&2; echo "Authority=Apple Worldwide Developer Relations Certification Authority" >&2; echo "TeamIdentifier=TEAM123456" >&2 ;;
  *-r-*) echo "Executable=/x/ChessTier" >&2; echo "designated => anchor apple generic and certificate leaf[subject.CN] = \\"$STUB_AUTH\\"" ;;
  *--entitlements*) echo '<plist><dict><key>application-identifier</key><string>TEAM123456.app.chesstier.ios</string><key>get-task-allow</key><'"$STUB_TASK_ALLOW"'/></dict></plist>' ;;
  *--verify*) echo "--verify rodou" >&2; exit "${STUB_VERIFY_RC:-0}" ;;
esac
"""
    SECURITY = """#!/usr/bin/env bash
echo '<dict><key>Name</key><string>iOS Team Store Provisioning Profile: app.chesstier.ios</string><key>TeamIdentifier</key><array><string>TEAM123456</string></array><key>get-task-allow</key><false/><key>application-identifier</key><string>TEAM123456.app.chesstier.ios</string></dict>'
"""

    def roda(self, auth, verify_rc="0", task_allow="false"):
        with tempfile.TemporaryDirectory() as d:
            os.makedirs(os.path.join(d, "bin"))
            for nome, corpo in (("codesign", self.CODESIGN), ("security", self.SECURITY)):
                f = os.path.join(d, "bin", nome)
                open(f, "w").write(corpo)
                os.chmod(f, 0o755)
            ipa = os.path.join(d, "ChessTier.ipa")
            with zipfile.ZipFile(ipa, "w") as z:
                z.writestr("Payload/ChessTier.app/ChessTier", "bin")
                z.writestr("Payload/ChessTier.app/embedded.mobileprovision", "perfil")
            env = dict(os.environ, PATH=os.path.join(d, "bin") + os.pathsep + os.environ["PATH"], STUB_AUTH=auth, STUB_VERIFY_RC=verify_rc, STUB_TASK_ALLOW=task_allow)
            return subprocess.run(["bash", VERIFICA, ipa], capture_output=True, text=True, env=env)

    def test_script_executavel_e_sintaxe(self):
        self.assertTrue(os.stat(VERIFICA).st_mode & stat.S_IXUSR)
        subprocess.run(["bash", "-n", VERIFICA], check=True)

    def test_apple_distribution_passa_e_imprime_o_diagnostico(self):
        r = self.roda("Apple Distribution: Fulano (TEAM123456)")
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)
        for k in ("Authority=Apple Distribution", "designated =>", "--verify rodou", "get-task-allow", "application-identifier", "TeamIdentifier", "Name"):
            self.assertIn(k, r.stdout + r.stderr, k)

    def test_apple_development_no_ipa_falha_com_mensagem_clara(self):
        r = self.roda("Apple Development: Created via API (ABC)")
        self.assertNotEqual(0, r.returncode)
        self.assertIn("::error::", r.stdout + r.stderr)
        self.assertIn("Apple Distribution", r.stdout + r.stderr)

    def test_verify_que_falha_derruba_o_job(self):
        r = self.roda("Apple Distribution: Fulano (TEAM123456)", verify_rc="1")
        self.assertNotEqual(0, r.returncode)
        self.assertIn("::error::", r.stdout + r.stderr)

    def test_get_task_allow_verdadeiro_derruba_o_job(self):
        # AC-REL-13: build de distribuição não pode ter get-task-allow=true (isso é assinatura de desenvolvimento).
        r = self.roda("Apple Distribution: Fulano (TEAM123456)", task_allow="true")
        self.assertNotEqual(0, r.returncode)
        self.assertIn("::error::", r.stdout + r.stderr)
        self.assertIn("get-task-allow", r.stdout + r.stderr)

    def test_sem_ipa_falha(self):
        self.assertNotEqual(0, subprocess.run(["bash", VERIFICA, "/nao/existe.ipa"], capture_output=True, text=True).returncode)


class VersaoIosTest(unittest.TestCase):
    """AC-REL-13: build number nunca repete (base + run_number); MARKETING_VERSION parte da versão do Android."""

    def roda(self, *args):
        return subprocess.run(["bash", VER, *args], capture_output=True, text=True)

    def kv(self, r):
        return dict(l.split("=", 1) for l in r.stdout.splitlines() if "=" in l)

    def test_executavel_e_sintaxe(self):
        self.assertTrue(os.stat(VER).st_mode & stat.S_IXUSR)
        subprocess.run(["bash", "-n", VER], check=True)

    def test_build_number_cresce_com_o_run(self):
        a, b = self.kv(self.roda("7")), self.kv(self.roda("8"))
        self.assertEqual(int(a["IOS_BUILD_NUMBER"]) + 1, int(b["IOS_BUILD_NUMBER"]))
        self.assertGreater(int(a["IOS_BUILD_NUMBER"]), 7)  # há base

    def test_versao_de_marketing_e_a_do_android_e_so_numerica(self):
        gradle = ler(os.path.join(ROOT, "composeApp/build.gradle.kts"))
        android = re.search(r'ANDROID_VERSION_NAME"\)\?\.takeIf \{ it\.isNotBlank\(\) \} \?: "([\d.]+)"', gradle).group(1)
        self.assertEqual(android, self.kv(self.roda("1"))["IOS_MARKETING_VERSION"])
        # tag rc-* não é versão válida na Apple (só inteiros separados por ponto): cai na base
        self.assertEqual(android, self.kv(self.roda("1", "rc-20261213a"))["IOS_MARKETING_VERSION"])
        self.assertEqual("1.2.3", self.kv(self.roda("1", "v1.2.3"))["IOS_MARKETING_VERSION"])

    def test_run_invalido_falha(self):
        self.assertNotEqual(0, self.roda("abc").returncode)
        self.assertNotEqual(0, self.roda().returncode)


class RequisitosAppStoreTest(unittest.TestCase):
    """AC-REL-13: o que a App Store exige e faltava no iosApp."""

    def setUp(self):
        self.y = ler(PROJECT_YML)

    def test_criptografia_isenta_declarada(self):
        self.assertRegex(self.y, r"(?m)^        ITSAppUsesNonExemptEncryption:\s*false\s*$")

    def test_project_yml_nao_desliga_a_assinatura(self):
        # AC-REL-13 (erro 2 da Apple, "Invalid Signature"): CODE_SIGNING_ALLOWED/REQUIRED: NO nas settings base fazia o
        # archive sair com assinatura local/ad hoc. Quem não quer assinar (ios-ipa.yml) passa NO na linha de comando.
        sem_comentarios = "\n".join(l for l in self.y.splitlines() if not l.lstrip().startswith("#"))
        self.assertNotRegex(sem_comentarios, r"CODE_SIGNING_ALLOWED")
        self.assertNotRegex(sem_comentarios, r"CODE_SIGNING_REQUIRED")
        self.assertNotRegex(sem_comentarios, r"CODE_SIGN_IDENTITY")

    def test_nenhum_script_escreve_no_app_depois_do_codesign(self):
        # AC-REL-13 (erro 4 da Apple): causa descartada por leitura do projeto. O único script do target é o preBuildScript (roda antes de
        # Compile/Link/CodeSign) e não há postBuildScripts; assim nada altera o .app depois de assinado.
        self.assertIn("preBuildScripts:", self.y)
        self.assertNotIn("postBuildScripts", self.y)
        self.assertNotIn("postCompileScripts", self.y)
        self.assertNotIn("OTHER_CODE_SIGN_FLAGS", self.y)

    def test_framework_kotlin_e_estatico_e_nao_precisa_de_assinatura_propria(self):
        # AC-REL-13: ComposeApp é estático e entra no link do app; nada é embutido em Frameworks/ para assinar à parte.
        g = ler(os.path.join(ROOT, "composeApp/build.gradle.kts"))
        self.assertRegex(g, r"isStatic\s*=\s*true")
        self.assertNotIn("embed: true", self.y)
        self.assertNotRegex(self.y, r"(?m)^    dependencies:")

    def test_ipad_com_as_4_orientacoes_e_iphone_com_3(self):
        # AC-REL-13 (erro 3 da Apple): com iPad na família, a App Store exige as 4 orientações no iPad (ou UIRequiresFullScreen).
        ipad = re.search(r'(?m)^        INFOPLIST_KEY_UISupportedInterfaceOrientations_iPad:\s*"([^"]+)"', self.y)
        self.assertIsNotNone(ipad, "falta INFOPLIST_KEY_UISupportedInterfaceOrientations_iPad")
        self.assertEqual({"UIInterfaceOrientationPortrait", "UIInterfaceOrientationPortraitUpsideDown",
                          "UIInterfaceOrientationLandscapeLeft", "UIInterfaceOrientationLandscapeRight"}, set(ipad.group(1).split()))
        iphone = re.search(r'(?m)^        INFOPLIST_KEY_UISupportedInterfaceOrientations:\s*"([^"]+)"', self.y)
        self.assertEqual({"UIInterfaceOrientationPortrait", "UIInterfaceOrientationLandscapeLeft",
                          "UIInterfaceOrientationLandscapeRight"}, set(iphone.group(1).split()))

    def test_kotlin_native_nao_avisa_do_xcode_26(self):
        # AC-REL-13: o Kotlin 2.1.0 não conhece o Xcode 26; o aviso de versão é silenciado (a compilação real é conferida no run).
        self.assertRegex(ler(os.path.join(ROOT, "gradle.properties")), r"(?m)^kotlin\.apple\.xcodeCompatibility\.nowarn=true\s*$")

    def test_mantem_o_que_ja_existia(self):
        for k in ("PRODUCT_BUNDLE_IDENTIFIER: app.chesstier.ios", "CADisableMinimumFrameDurationOnPhone: true",
                  "INFOPLIST_KEY_UILaunchScreen_Generation: YES", "UIInterfaceOrientationLandscapeLeft",
                  "ASSETCATALOG_COMPILER_APPICON_NAME: AppIcon"):
            self.assertIn(k, self.y)

    def test_icone_1024_sem_alfa(self):
        b = open(ICON, "rb").read()
        self.assertEqual(b"\x89PNG\r\n\x1a\n", b[:8])
        w, h, prof, tipo = struct.unpack(">IIBB", b[16:26])
        self.assertEqual((1024, 1024), (w, h))
        self.assertIn(tipo, (0, 2), "PNG com canal alfa (tipo %d) é rejeitado pela App Store" % tipo)
        self.assertNotIn(b"tRNS", b)
        self.assertIn("icon-1024.png", ler(os.path.dirname(ICON) + "/Contents.json"))

    def test_privacy_manifest_com_os_required_reason_apis(self):
        p = plistlib.loads(open(PRIVACY, "rb").read())
        self.assertIs(False, p["NSPrivacyTracking"])
        self.assertEqual([], p["NSPrivacyTrackingDomains"])
        self.assertEqual([], p["NSPrivacyCollectedDataTypes"])
        apis = {a["NSPrivacyAccessedAPIType"]: a["NSPrivacyAccessedAPITypeReasons"] for a in p["NSPrivacyAccessedAPITypes"]}
        self.assertIn("CA92.1", apis["NSPrivacyAccessedAPICategoryUserDefaults"])  # UserDefaultsStore
        self.assertIn("C617.1", apis["NSPrivacyAccessedAPICategoryFileTimestamp"])  # NSFileManager + stat/fstat do K/N
        self.assertIn("35F9.1", apis["NSPrivacyAccessedAPICategorySystemBootTime"])  # mach_absolute_time (Compose/K/N)
        self.assertEqual(3, len(apis))

    def test_privacy_manifest_vai_no_bundle(self):
        # XcodeGen põe em Resources todo arquivo não-código sob sources; precisa estar nessa pasta e não excluído.
        self.assertTrue(PRIVACY.startswith(os.path.join(ROOT, "iosApp/iosApp")))
        self.assertNotIn("excludes", self.y)


class DocTestFlightTest(unittest.TestCase):
    def test_doc_cobre_o_passo_a_passo_e_os_secrets(self):
        t = ler(DOC)
        for k in SEGREDOS + ("app.chesstier.ios", "App Manager", "Users and Access", "Integrations", "gh workflow run ios-testflight.yml",
                             "rc-", "TestFlight", "Settings > Secrets", "gh secret set", "Team ID", "Issuer ID", "Key ID",
                             PERFIL, "Apple Distribution", "c0f42741-dc5d-4181-b606-4159dd929e86", "assinatura manual", "base64"):
            self.assertIn(k, t)
        self.assertNotRegex(t, r"BEGIN PRIVATE KEY")
        self.assertIn("Xcode 26", t)  # o runner é o macos-15 com o Xcode 26 selecionado


class LivroDeAceiteTest(unittest.TestCase):
    def test_item_ac_rel_13_no_livro_e_no_status(self):
        self.assertIn("### AC-REL-13", ler(os.path.join(ROOT, "docs/aceite/release.md")))
        self.assertIn('"AC-REL-13"', ler(os.path.join(ROOT, "docs/aceite/status.json")))


class SemSegredoNoRepositorioTest(unittest.TestCase):
    def test_nenhum_p8_nem_chave_privada_versionados(self):
        ls = subprocess.run(["git", "ls-files"], cwd=ROOT, capture_output=True, text=True).stdout.splitlines()
        self.assertEqual([], [f for f in ls if f.endswith((".p8", ".p12", ".mobileprovision"))])
        for f in ("iosApp/ExportOptions.plist", ".github/workflows/ios-testflight.yml", "docs/work/qa/ios-testflight.md"):
            if os.path.exists(os.path.join(ROOT, f)):
                self.assertNotIn("PRIVATE KEY", ler(os.path.join(ROOT, f)))


if __name__ == "__main__":
    unittest.main()

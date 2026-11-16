// Quality gates for the `shared` module (ub-mode gates, issue #33). Informative: never fails the build.
//
//   ./gradlew :shared:qualityGates                 CRAP + duplication + mutation (diff against main)
//   ./gradlew :shared:crapReport                   CRAP only (needs jvmTest, via Kover)
//   ./gradlew :shared:duplicationReport            duplication only (PMD CPD)
//   ./gradlew :shared:mutationReport               mutation only (PIT), packages changed against origin/main
//   -PmutationAll=true                             mutation over the whole module (slow)
//   -PcrapThreshold=10                             CRAP limit used by the report
//
// Reports land in shared/build/reports/quality/.
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

val pmdVersion = "7.7.0"
val pitVersion = "1.17.1"
val pitJunit5Version = "1.2.1"
val junitPlatformVersion = "1.10.1"
val cpdMinimumTokens = (findProperty("cpdMinimumTokens") as String?)?.toInt() ?: 50

val reportDir = layout.buildDirectory.dir("reports/quality")
val crapThreshold = (findProperty("crapThreshold") as String?)?.toDouble() ?: 10.0

val cpdTool by configurations.creating
val pitTool by configurations.creating
dependencies {
    cpdTool("net.sourceforge.pmd:pmd-cli:$pmdVersion")
    cpdTool("net.sourceforge.pmd:pmd-kotlin:$pmdVersion")
    pitTool("org.pitest:pitest-command-line:$pitVersion")
    pitTool("org.pitest:pitest-junit5-plugin:$pitJunit5Version")
    // Must match the JUnit platform the tests resolve (kotlin-test-junit5 brings 1.10.x), or discovery fails.
    pitTool("org.junit.platform:junit-platform-launcher:$junitPlatformVersion")
}
pitTool.resolutionStrategy.eachDependency {
    if (requested.group == "org.junit.platform") useVersion(junitPlatformVersion)
}

data class MethodCrap(val owner: String, val name: String, val complexity: Int, val coverage: Double) {
    val crap: Double get() = complexity * complexity * Math.pow(1 - coverage, 3.0) + complexity
}

fun counter(method: Element, type: String): Pair<Int, Int>? {
    val nodes = method.childNodes
    for (i in 0 until nodes.length) {
        val node = nodes.item(i) as? Element ?: continue
        if (node.tagName == "counter" && node.getAttribute("type") == type) {
            return node.getAttribute("missed").toInt() to node.getAttribute("covered").toInt()
        }
    }
    return null
}

fun readMethods(xml: File): List<MethodCrap> {
    val factory = DocumentBuilderFactory.newInstance()
    factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
    val doc = factory.newDocumentBuilder().parse(xml)
    val result = mutableListOf<MethodCrap>()
    val classes = doc.getElementsByTagName("class")
    for (c in 0 until classes.length) {
        val cls = classes.item(c) as Element
        val methods = cls.getElementsByTagName("method")
        for (m in 0 until methods.length) {
            val method = methods.item(m) as Element
            // Kover has no COMPLEXITY counter: each decision has 2 branch outcomes, so CC = branches / 2 + 1.
            if ('$' in method.getAttribute("name")) continue // compiler/serialization generated members
            val (missedBr, coveredBr) = counter(method, "BRANCH") ?: continue
            val (missedIns, coveredIns) = counter(method, "INSTRUCTION") ?: continue
            val total = missedIns + coveredIns
            val coverage = if (total == 0) 1.0 else coveredIns.toDouble() / total
            result += MethodCrap(
                cls.getAttribute("name").replace('/', '.'),
                method.getAttribute("name"),
                (missedBr + coveredBr) / 2 + 1,
                coverage,
            )
        }
    }
    return result
}

fun renderCrapMarkdown(methods: List<MethodCrap>, threshold: Double): String {
    val above = methods.filter { it.crap > threshold }.sortedByDescending { it.crap }
    val sb = StringBuilder()
    sb.appendLine("# CRAP report (informative)")
    sb.appendLine()
    sb.appendLine("CRAP = CC^2 * (1 - coverage)^3 + CC, limit $threshold. Methods analysed: ${methods.size}; above the limit: ${above.size}.")
    sb.appendLine()
    sb.appendLine("| CRAP | CC | Coverage | Function |")
    sb.appendLine("|---:|---:|---:|---|")
    above.take(50).forEach {
        sb.appendLine("| %.1f | %d | %.0f%% | `%s.%s` |".format(Locale.ROOT, it.crap, it.complexity, it.coverage * 100, it.owner, it.name))
    }
    if (above.size > 50) sb.appendLine("\n... ${above.size - 50} more (see crap.csv).")
    return sb.toString()
}

val crapReport = tasks.register("crapReport") {
    group = "verification"
    description = "CRAP per function (Kover complexity + coverage). Informative."
    dependsOn("koverXmlReportJvmOnly")
    val xml = layout.buildDirectory.file("reports/kover/reportJvmOnly.xml")
    val out = reportDir
    doLast {
        val methods = readMethods(xml.get().asFile)
        val dir = out.get().asFile.also { it.mkdirs() }
        val markdown = renderCrapMarkdown(methods, crapThreshold)
        File(dir, "crap.md").writeText(markdown)
        File(dir, "crap.csv").writeText(
            "crap,cc,coverage,function\n" + methods.sortedByDescending { it.crap }.joinToString("\n") {
                "%.2f,%d,%.3f,%s.%s".format(Locale.ROOT, it.crap, it.complexity, it.coverage, it.owner, it.name)
            },
        )
        println(markdown.lines().take(16).joinToString("\n"))
        println("Full report: ${File(dir, "crap.md")}")
    }
}

val duplicationReport = tasks.register<JavaExec>("duplicationReport") {
    group = "verification"
    description = "Duplicated token blocks (PMD CPD, identifiers and literals ignored). Informative."
    classpath = cpdTool
    mainClass.set("net.sourceforge.pmd.cli.PmdCli")
    isIgnoreExitValue = true
    val out = reportDir
    val sources = layout.projectDirectory.dir("src/commonMain/kotlin").asFile
    doFirst {
        out.get().asFile.mkdirs()
        standardOutput = out.get().file("duplication.txt").asFile.outputStream()
    }
    args(
        "cpd", "--language", "kotlin",
        "--minimum-tokens", "$cpdMinimumTokens",
        "--ignore-identifiers", "--ignore-literals",
        "--dir", sources.absolutePath,
        "--format", "text",
        "--no-fail-on-violation",
    )
    doLast {
        val file = out.get().file("duplication.txt").asFile
        val count = if (file.exists()) file.readLines().count { it.startsWith("Found a ") } else 0
        println("Duplication: $count duplicated block(s) of >= $cpdMinimumTokens tokens. Report: $file")
    }
}

fun gitLines(vararg args: String): List<String> = try {
    val proc = ProcessBuilder(listOf("git") + args).directory(rootDir).redirectErrorStream(true).start()
    val lines = proc.inputStream.bufferedReader().readLines()
    if (proc.waitFor() == 0) lines else emptyList()
} catch (e: Exception) {
    emptyList()
}

fun changedProductionPackages(): Set<String> {
    val base = gitLines("merge-base", "HEAD", "origin/main").firstOrNull()
        ?: gitLines("merge-base", "HEAD", "main").firstOrNull()
        ?: return emptySet()
    val changed = gitLines("diff", "--name-only", base) + gitLines("ls-files", "--others", "--exclude-standard")
    return changed
        .filter { it.startsWith("shared/src/commonMain/kotlin/") || it.startsWith("shared/src/jvmMain/kotlin/") }
        .filter { it.endsWith(".kt") }
        .map { it.substringAfter("/kotlin/").substringBeforeLast('/').replace('/', '.') }
        .toSet()
}

val mutationReport = tasks.register<JavaExec>("mutationReport") {
    group = "verification"
    description = "PIT mutation testing on packages changed against main (-PmutationAll=true for everything). Informative."
    dependsOn("jvmTestClasses", "jvmMainClasses")
    classpath = pitTool
    mainClass.set("org.pitest.mutationtest.commandline.MutationCoverageReport")
    isIgnoreExitValue = true
    val out = reportDir
    val all = findProperty("mutationAll") == "true"
    val testClasspath = tasks.named<Test>("jvmTest").map { it.classpath }
    val mainClasses = layout.buildDirectory.dir("classes/kotlin/jvm/main")
    onlyIf {
        (all || findProperty("mutationPackages") != null || changedProductionPackages().isNotEmpty()).also {
            if (!it) println("Mutation: no production file changed against main; skipping (-PmutationAll=true runs everything).")
        }
    }
    val sourceDirs = listOf("src/commonMain/kotlin", "src/jvmMain/kotlin").map { layout.projectDirectory.dir(it).asFile }
    doFirst {
        val override = (findProperty("mutationPackages") as String?)?.split(",")?.toSet()
        val globs = (override ?: if (all) setOf("app.chesstier") else changedProductionPackages()).map { "$it.*" }
        println("Mutation targets: $globs")
        val reports = out.get().dir("mutation").asFile.also { it.mkdirs() }
        args(
            "--reportDir", reports.absolutePath,
            "--targetClasses", globs.joinToString(","),
            "--targetTests", "app.chesstier.*Test",
            "--sourceDirs", sourceDirs.joinToString(",") { it.absolutePath },
            "--classPath", (testClasspath.get().files + mainClasses.get().asFile).joinToString(",") { it.absolutePath },
            "--outputFormats", "HTML,XML",
            "--timestampedReports", "false",
            "--threads", "4",
            "--failWhenNoMutations", "false",
            "--mutators", "DEFAULTS",
        )
        if (findProperty("pitVerbose") == "true") args("--verbose")
    }
}

tasks.register("qualityGates") {
    group = "verification"
    description = "CRAP + duplication + mutation over `shared`, informative (never fails). Reports in build/reports/quality."
    dependsOn(crapReport, duplicationReport, mutationReport)
}
// Fixed order: coverage first, then the cheap scan, then mutation.
duplicationReport.configure { mustRunAfter(crapReport) }
mutationReport.configure { mustRunAfter(duplicationReport) }

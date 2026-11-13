package app.chesstier.tour

import java.io.File

/** Builds `index.html` for QA and the PO: one row per step, day and night side by side. */
object TourGallery {
    private val modes = listOf("day" to "Dia", "night" to "Noite")

    fun read(dir: File): List<TourStep> {
        val file = File(dir, "steps.tsv")
        if (!file.exists()) return emptyList()
        return file.readLines().filter { it.isNotBlank() }.map { line ->
            val p = line.split("\t")
            TourStep(p[0].toInt(), p[1], p[2], StepStatus.valueOf(p[3]), p.getOrElse(4) { "" })
        }
    }

    fun render(byMode: Map<String, List<TourStep>>, timing: String = ""): String {
        val numbers = byMode.values.flatten().map { it.number }.distinct().sorted()
        val rows = numbers.joinToString("\n") { n ->
            val cells = modes.joinToString("") { (key, label) -> cell(key, label, byMode[key].orEmpty().firstOrNull { it.number == n }) }
            "<section><div class=\"pair\">$cells</div></section>"
        }
        val failed = byMode.values.flatten().count { it.status == StepStatus.FAILED }
        val known = byMode.values.flatten().count { it.status == StepStatus.KNOWN_DEFECT }
        return """<!doctype html>
<html lang="pt-BR"><head><meta charset="utf-8"><title>ChessTier tour</title>
<style>
body{font-family:sans-serif;margin:16px;background:#fafafa;color:#222}
.pair{display:flex;gap:16px;margin-bottom:24px}
figure{margin:0;flex:1;max-width:420px}
img{width:100%;border:1px solid #ccc}
figcaption{font-size:13px;margin-top:4px}
.FAILED{color:#b00020;font-weight:bold}.KNOWN_DEFECT{color:#b26a00;font-weight:bold}.OK{color:#1b7f3b}
</style></head><body>
<h1>Tour do app</h1>
<p>$failed falha(s), $known defeito(s) conhecido(s). ${esc(timing)}</p>
$rows
</body></html>"""
    }

    private fun cell(key: String, label: String, step: TourStep?): String {
        if (step == null) return "<figure><figcaption>$label: sem registro</figcaption></figure>"
        val note = if (step.detail.isEmpty()) "" else " &middot; ${esc(step.detail)}"
        return "<figure><img src=\"$key/${step.fileName}\" alt=\"${esc(step.title)}\"><figcaption>" +
            "$label ${step.number}. ${esc(step.title)} <span class=\"${step.status}\">${step.status}</span>$note</figcaption></figure>"
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun write(root: File, timing: String = "") {
        val byMode = modes.associate { (key, _) -> key to read(File(root, key)) }
        File(root, "index.html").writeText(render(byMode, timing))
    }
}

package app.chesstier.gate

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult

/** Geometry checks on the semantics tree, shared by the landscape test and the print gate (`docs/qa/mapa-de-telas`). */
object LayoutChecks {
    const val MIN_TOUCH_DP = 48f

    fun intersect(a: Rect, b: Rect) = a.intersect(b).let { if (it.width > 0f && it.height > 0f) it else null }

    fun ancestors(node: SemanticsNode) = generateSequence(node.parent) { it.parent }

    /** The node's real rect (position + size): boundsInRoot is already clipped by every parent. */
    fun real(node: SemanticsNode) = Rect(node.positionInRoot, Size(node.size.width.toFloat(), node.size.height.toFloat()))

    fun verticalScrolls(node: SemanticsNode) = ancestors(node).filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }.toList()

    private fun related(a: SemanticsNode, b: SemanticsNode) =
        a.id == b.id || ancestors(a).any { it.id == b.id } || ancestors(b).any { it.id == a.id }

    private fun label(node: SemanticsNode): String =
        (node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
            ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
            ?: collectText(node)).take(40).ifBlank { "sem rótulo" }

    private fun collectText(node: SemanticsNode): String =
        node.children.joinToString(" ") { c -> c.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } ?: collectText(c) }.trim()

    /** Text that is cut in the current frame, as readable lines. */
    fun cutTexts(nodes: List<SemanticsNode>, root: Rect, modal: Boolean): List<String> {
        val problems = mutableListOf<String>()
        val textNodes = nodes.filter { it.config.contains(SemanticsActions.GetTextLayoutResult) }
        val buttons = nodes.filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
        for (node in textNodes) {
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.firstOrNull() ?: continue
            val text = layout.layoutInput.text.text.take(40)
            // The part of the text a person can see: inside the screen and inside every scrolling parent.
            val scrolls = verticalScrolls(node)
            var visible: Rect? = intersect(node.boundsInRoot, root)
            for (s in scrolls) visible = visible?.let { intersect(it, s.boundsInRoot) }
            if (visible == null) continue // scrolled out: not on screen
            // Clipped by something that is not a scroll or the screen (a bar of fixed height, a clipped box): boundsInRoot is
            // the part left after every parent clip, the real rect is position + size. Less than the real one = cut.
            var expected: Rect? = intersect(real(node), root)
            for (s in scrolls) expected = expected?.let { intersect(it, s.boundsInRoot) }
            val sidewaysScroll = ancestors(node).any { it.config.contains(SemanticsProperties.HorizontalScrollAxisRange) }
            if (!sidewaysScroll && expected != null && expected.width * expected.height - visible.width * visible.height > 4f) {
                problems += "\"$text\": cortado por um contêiner pai (visível ${visible.width.toInt()}x${visible.height.toInt()} de ${expected.width.toInt()}x${expected.height.toInt()}px)"
            }
            // didOverflow* fires on plain texts here, so the cut is measured: widest line vs its box, text height vs its box, "…".
            val widest = (0 until layout.lineCount).maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
            val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            val textBottom = if (layout.lineCount > 0) layout.getLineBottom(layout.lineCount - 1) else 0f
            if (widest > node.size.width + 1f || textBottom > node.size.height + 1f || ellipsized) {
                problems += "\"$text\": o texto não cabe na própria caixa (linha ${widest.toInt()} de ${node.size.width}px, altura ${textBottom.toInt()} de ${node.size.height}px, reticências=$ellipsized)"
            }
            // Any word cut across two lines, in a single-word text or inside a phrase ("Bul/let", "jogand/o").
            for (word in midWordBreaks(layout)) problems += "\"$text\": palavra quebrada no meio: $word"
            val b = node.boundsInRoot
            if (b.left < root.left - 1f || b.right > root.right + 1f) problems += "\"$text\": passa da borda lateral da tela"
            if (scrolls.isEmpty() && (b.top < root.top - 1f || b.bottom > root.bottom + 1f)) problems += "\"$text\": passa da borda de cima ou de baixo da tela"
            if (!modal) for (button in buttons) {
                if (related(button, node)) continue
                val covered = intersect(visible, button.boundsInRoot) ?: continue
                if (covered.width * covered.height > 4f) problems += "\"$text\": um botão cobre o texto"
            }
        }
        return problems.distinct()
    }

    /**
     * Words the layout cut across two lines, as `jogand/o`. A line ends mid-word when the last char of the line and the first
     * of the next are both letters or digits; a break at a space or hyphen (`guarda-/chuva`) is a normal wrap.
     */
    fun midWordBreaks(layout: TextLayoutResult): List<String> {
        val text = layout.layoutInput.text.text
        return (0 until layout.lineCount - 1).mapNotNull { line ->
            val end = layout.getLineEnd(line)
            if (end <= 0 || end >= text.length || !text[end - 1].isLetterOrDigit() || !text[end].isLetterOrDigit()) return@mapNotNull null
            val start = (end - 1 downTo 0).firstOrNull { !text[it].isLetterOrDigit() }?.plus(1) ?: 0
            val stop = (end until text.length).firstOrNull { !text[it].isLetterOrDigit() } ?: text.length
            "\"${text.substring(start, end)}/${text.substring(end, stop)}\""
        }
    }

    /** Every tappable element on screen must be at least 48dp on both sides (the real layout size, not the padded hit area). */
    fun touchTargets(nodes: List<SemanticsNode>, root: Rect, density: Float): List<String> = nodes
        .filter { it.config.contains(SemanticsActions.OnClick) && !it.config.contains(SemanticsProperties.Disabled) }
        .mapNotNull { n ->
            var visible = intersect(real(n), root) ?: return@mapNotNull null
            for (s in verticalScrolls(n)) visible = intersect(visible, s.boundsInRoot) ?: return@mapNotNull null
            val w = n.size.width / density
            val h = n.size.height / density
            // Only what a finger can hit: a target that is mostly off screen is judged when it is scrolled into view.
            if (visible.width * visible.height < 0.5f * n.size.width * n.size.height) return@mapNotNull null
            if (w + 0.5f < MIN_TOUCH_DP || h + 0.5f < MIN_TOUCH_DP) "alvo de toque pequeno: \"${label(n)}\" ${w.toInt()}x${h.toInt()}dp (mínimo ${MIN_TOUCH_DP.toInt()}dp)" else null
        }.distinct()

    /**
     * Run with every vertical scroll at its end: the last content must be fully inside its scroll area and not under a
     * fixed button or bar (any tappable that is not a parent/child of it).
     */
    fun endOfScroll(nodes: List<SemanticsNode>, root: Rect, modal: Boolean = false): List<String> {
        val problems = mutableListOf<String>()
        val tappables = nodes.filter { it.config.contains(SemanticsActions.OnClick) }
        val scrolls = nodes.filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
        for (scroll in scrolls) {
            val range = scroll.config[SemanticsProperties.VerticalScrollAxisRange]
            if (range.maxValue() > 0f && range.value() < range.maxValue() - 1f) { if (!modal) problems += "a rolagem não chegou ao fim (${range.value().toInt()} de ${range.maxValue().toInt()})"; continue }
            val area = intersect(scroll.boundsInRoot, root) ?: continue
            val content = nodes.filter { n ->
                ancestors(n).any { it.id == scroll.id } &&
                    (n.config.contains(SemanticsActions.GetTextLayoutResult) || n.config.contains(SemanticsActions.OnClick))
            }
            for (n in content) {
                val r = real(n)
                val lbl = label(n)
                if (r.height > 1f && r.bottom > area.bottom + 1f && range.value() >= range.maxValue() - 1f && range.maxValue() > 0f)
                    problems += "no fim da rolagem \"$lbl\" fica abaixo da área visível (${r.bottom.toInt()} > ${area.bottom.toInt()}px)"
                val shown = intersect(r, area) ?: continue
                // A modal (dialog, bottom sheet #790) covers the screen behind it on purpose: only what stays under a fixed bar outside the modal counts.
                for (t in tappables) {
                    if (modal) break
                    if (related(t, n)) continue
                    if (ancestors(t).any { it.id == scroll.id }) continue // a sibling inside the same list, not a fixed element
                    val covered = intersect(shown, t.boundsInRoot) ?: continue
                    if (covered.width * covered.height > 4f) problems += "no fim da rolagem \"$lbl\" fica sob \"${label(t)}\" (botão ou barra fixa)"
                }
            }
        }
        return problems.distinct()
    }

    /**
     * #832 / AC-LAY-01: in landscape the board must fit the useful height, at any font scale. [boards] are the board rects
     * (root coordinates) of the screen at the top of its scroll; one under the bottom, over the top or past a side is cut.
     */
    fun boardFits(boards: List<Rect>, root: Rect, tolerancePx: Float = 1f): List<String> = boards.lastOrNull()?.let { b ->
        buildList {
            if (b.bottom > root.bottom + tolerancePx || b.top < root.top - tolerancePx)
                add("o tabuleiro passa da altura da tela (${b.top.toInt()}..${b.bottom.toInt()}px de ${root.height.toInt()}px)")
            if (b.right > root.right + tolerancePx || b.left < root.left - tolerancePx) add("o tabuleiro passa da largura da tela")
        }
    }.orEmpty()
}

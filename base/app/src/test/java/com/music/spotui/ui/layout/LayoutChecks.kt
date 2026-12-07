/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import com.music.spotui.ui.immersive.shell.LocalImmersiveBackdrop
import com.music.spotui.ui.immersive.shell.LocalImmersiveChrome
import com.music.spotui.ui.immersive.shell.LocalImmersiveHaze
import com.music.spotui.ui.immersive.shell.rememberImmersiveBackdrop
import com.music.spotui.ui.immersive.shell.rememberImmersiveChromeState
import com.music.spotui.ui.immersive.shell.rememberImmersiveHazeState
import org.junit.Assert.fail

/**
 * What "the layout is sane" means in the layout-check tests, read off the rendered semantics tree
 * instead of a screenshot: no node with a zero side, no node entirely outside the window, and the
 * controls a screen must show present, on screen and with a real size.
 *
 * Only nodes that carry semantics are looked at — a layout that collapses an empty spacer is not a
 * bug — and a node inside a scroller is expected to be clipped by the window, so a node only has to
 * reach the window, not fit inside it. A LazyLayout's prefetched item (composed, never placed) and
 * the floating top bar's folded chrome (drawn above the window as it collapses) are not faults.
 */
internal object LayoutChecks {

    /**
     * The app's own environment for a page: the haze the bars sample, the page recording the
     * glass refracts, and the chrome fold — what [com.music.spotui.App] provides around the nav
     * host. Without them most of the Immersive chrome draws its flat fallback.
     */
    @Composable
    fun host(content: @Composable () -> Unit) {
        val haze = rememberImmersiveHazeState()
        val page = rememberImmersiveBackdrop()
        val chrome = rememberImmersiveChromeState()
        CompositionLocalProvider(
            LocalImmersiveHaze provides haze,
            LocalImmersiveBackdrop provides page,
            LocalImmersiveChrome provides chrome,
        ) {
            Box(Modifier.fillMaxSize()) { content() }
        }
    }

    /** The tree, unmerged (one box per composable that draws or describes something). */
    fun root(rule: ComposeContentTestRule): SemanticsNode = rule.onRoot(useUnmergedTree = true).fetchSemanticsNode()

    /** A one-line name for a node, for a failure message: its words, else its description. */
    fun describe(node: SemanticsNode): String {
        val words = node.config.getOrNull(SemanticsProperties.Text)
            ?.joinToString(" ") { it.text.trim() }?.take(80).orEmpty()
        val said = node.config.getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString(" ") { it.trim() }?.take(80).orEmpty()
        val role = node.config.getOrNull(SemanticsProperties.Role)?.toString().orEmpty()
        val label = listOf(words, said).filter { it.isNotBlank() }.joinToString(" / ")
        return listOf(label.ifBlank { "<no label>" }, role).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun SemanticsNode.walk(): Sequence<SemanticsNode> = sequence {
        yield(this@walk)
        children.forEach { yieldAll(it.walk()) }
    }

    /**
     * A text with nothing in it — the collapsing top bar's title before there is a title, a line
     * with no words. It is drawn, and its width is honestly 0.
     */
    private fun SemanticsNode.isEmptyText(): Boolean {
        val text = config.getOrNull(SemanticsProperties.Text) ?: return false
        return text.all { it.text.isBlank() } && config.getOrNull(SemanticsProperties.ContentDescription).isNullOrEmpty()
    }

    /**
     * Composed but never placed: a LazyLayout's prefetched item, or content that an animation has
     * hidden. It has no position to be off, so it is not a layout fault — but a node with a *size*
     * and no place is different from a node whose size is 0, which is what a collapsed column is.
     */
    private fun SemanticsNode.isUnplaced(): Boolean {
        if (size.width <= 0 || size.height <= 0) return false
        val b = boundsInRoot
        return b.left == 0f && b.top == 0f && b.right == 0f && b.bottom == 0f
    }

    /**
     * Asserts the whole tree lies on the window and nothing in it has been collapsed: no side of a
     * semantics node is 0, and every node reaches into the window. Returns every node, so a test can
     * go on to name what must be there.
     */
    fun check(rule: ComposeContentTestRule, label: String): List<SemanticsNode> {
        val root = root(rule)
        val window = root.size
        val all = root.walk().toList()
        val problems = mutableListOf<String>()
        all.filter { it !== root && !it.isEmptyText() && !it.isUnplaced() }.forEach { node ->
            val b = node.boundsInRoot
            val zero = node.size.width <= 0 || node.size.height <= 0
            // The floating top bar folds up over the status bar: its own chrome is drawn above the
            // window as it goes, so only a node off to a side or below the page is a fault.
            val above = b.top < 0f && b.bottom <= 0f
            val outside = !above && (b.right < 0f || b.left > window.width || b.top > window.height)
            if (zero) {
                problems += "zero size ${node.size}: ${describe(node)} at $b"
            } else if (outside) {
                problems += "off screen: ${describe(node)} at $b (window ${window.width}x${window.height})"
            }
        }
        val dump = rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 60)
        if (problems.isNotEmpty()) {
            fail(
                "$label: ${problems.size} layout problem(s)\n" +
                    problems.take(20).joinToString("\n", prefix = "  ", postfix = "\n") +
                    "\n--- tree ---\n$dump",
            )
        }
        return all
    }

    /** At least one text node with [text], on screen and with a size: the screen says what it is. */
    fun assertShowsText(rule: ComposeContentTestRule, text: String) {
        val found = rule.onAllNodes(
            hasText(text, substring = true),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        if (found.isEmpty()) fail("no text \"$text\" on screen\n${rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 60)}")
        val window = root(rule).size
        if (found.none { it.isOnScreen(window) }) fail("text \"$text\" found, but with no room on screen: ${found.map { it.size to it.boundsInRoot }}")
    }

    /** A control with [description], on screen and with a size: the transport, the scrub bar, a panel's toggle. */
    fun assertShowsControl(rule: ComposeContentTestRule, description: String) {
        val found = rule.onAllNodes(
            hasContentDescription(description),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        if (found.isEmpty()) fail("no control \"$description\" on screen\n${rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 60)}")
        val window = root(rule).size
        if (found.none { it.isOnScreen(window) }) fail("control \"$description\" found, but with no room on screen: ${found.map { it.size to it.boundsInRoot }}")
    }

    /** Placed on the window with a real size on both sides. */
    private fun SemanticsNode.isOnScreen(window: IntSize): Boolean {
        if (size.width <= 0 || size.height <= 0 || isUnplaced()) return false
        val b = boundsInRoot
        return b.right > 0f && b.bottom > 0f && b.left < window.width && b.top < window.height
    }

    /** Something with a size is drawn in this window: the page did not come up empty. */
    fun assertSomethingDrawn(rule: ComposeContentTestRule, what: String) {
        val root = root(rule)
        val window = root.size
        val drawn = root.walk().drop(1).any { it.size.width > 0 && it.size.height > 0 && it.isOnScreen(window) }
        if (!drawn) fail("$what drew nothing on screen\n${rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 60)}")
    }
}

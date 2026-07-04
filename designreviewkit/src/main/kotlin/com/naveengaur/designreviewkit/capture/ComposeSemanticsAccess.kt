//
//  ComposeSemanticsAccess.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.capture

import android.view.View
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode

/**
 * The single place the kit touches Compose's semantics internals.
 *
 * Compose exposes its runtime semantics through [RootForTest], a public
 * interface implemented by every Compose root view. The "ForTest" name means
 * Google may reshape it, so every access is guarded and every caller treats
 * an empty result as "semantics unavailable" — measurement falls back to the
 * View tier and typography shows its banner instead of failing.
 */
internal object ComposeSemanticsAccess {

    /** Whether [view] is a Compose root whose semantics tree can be read. */
    fun isComposeRoot(view: View): Boolean = view is RootForTest

    /**
     * Every unmerged semantics node under a Compose root, parents before
     * children. Empty when [view] is not a Compose root or the tree is
     * unreadable in this Compose version.
     */
    fun semanticsNodes(view: View): List<SemanticsNode> = runCatching {
        val root = (view as? RootForTest)?.semanticsOwner?.unmergedRootSemanticsNode
            ?: return emptyList()
        val nodes = mutableListOf<SemanticsNode>()
        collect(root, nodes, depth = 0)
        nodes
    }.getOrDefault(emptyList())

    private const val MAXIMUM_DEPTH = 50
    private const val MAXIMUM_NODES = 1000

    private fun collect(node: SemanticsNode, into: MutableList<SemanticsNode>, depth: Int) {
        if (depth >= MAXIMUM_DEPTH || into.size >= MAXIMUM_NODES) return
        into.add(node)
        for (child in node.children) {
            collect(child, into, depth + 1)
        }
    }
}

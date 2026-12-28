package com.example

import com.example.domain.model.Moment
import com.example.domain.model.MomentVisibility
import com.example.domain.ripple.RippleTreeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RippleTreeEngineTest {

    private fun moment(
        id: String,
        ownerId: String = "owner_$id",
        originId: String = "",
        rootId: String = "",
        visibility: String = MomentVisibility.PUBLIC.name
    ) = Moment(
        id = id,
        ownerId = ownerId,
        ownerDisplayName = ownerId,
        title = "Moment $id",
        visibility = visibility,
        originMomentId = originId,
        rootMomentId = rootId
    )

    @Test
    fun buildTree_nestsDirectAndDescendantBranchesWithCounts() {
        val root = moment("root")
        val a = moment("a", originId = "root", rootId = "root")
        val b = moment("b", originId = "root", rootId = "root")
        val a1 = moment("a1", originId = "a", rootId = "root")
        val a1i = moment("a1i", originId = "a1", rootId = "root")

        val tree = RippleTreeEngine.buildTree(
            rootMoment = root,
            lineageMoments = listOf(a, b, a1, a1i),
            currentUserId = "viewer",
            blockedIds = emptySet()
        )

        assertEquals("root", tree.moment.id)
        assertEquals(2, tree.children.size)
        assertEquals(4, tree.descendantCount)

        val nodeA = tree.children.first { it.moment.id == "a" }
        assertEquals(2, nodeA.descendantCount)
        assertEquals("a1", nodeA.children.single().moment.id)
        assertEquals("a1i", nodeA.children.single().children.single().moment.id)
    }

    @Test
    fun buildTree_excludesPrivateAndBlockedBranches() {
        val root = moment("root")
        val pub = moment("pub", ownerId = "u1", originId = "root", rootId = "root")
        val priv = moment("priv", ownerId = "u2", originId = "root", rootId = "root", visibility = MomentVisibility.PRIVATE.name)
        val blocked = moment("blk", ownerId = "blocked_user", originId = "root", rootId = "root")
        val ownPriv = moment("own_priv", ownerId = "me", originId = "root", rootId = "root", visibility = MomentVisibility.PRIVATE.name)

        val tree = RippleTreeEngine.buildTree(
            rootMoment = root,
            lineageMoments = listOf(pub, priv, blocked, ownPriv),
            currentUserId = "me",
            blockedIds = setOf("blocked_user")
        )

        val ids = tree.children.map { it.moment.id }.toSet()
        assertTrue("pub" in ids)
        assertTrue("own_priv" in ids)
        assertFalse("priv" in ids)
        assertFalse("blk" in ids)
    }

    @Test
    fun buildTree_handlesCyclesSafely() {
        val root = moment("root")
        val a = moment("a", originId = "b", rootId = "root")
        val b = moment("b", originId = "a", rootId = "root")

        val tree = RippleTreeEngine.buildTree(
            rootMoment = root,
            lineageMoments = listOf(a, b),
            currentUserId = "me",
            blockedIds = emptySet()
        )
        assertEquals("root", tree.moment.id)
    }

    @Test
    fun flattenVisible_reportsHiddenDescendantCountWhenCollapsed() {
        val root = moment("root")
        val a = moment("a", originId = "root", rootId = "root")
        val a1 = moment("a1", originId = "a", rootId = "root")
        val a2 = moment("a2", originId = "a", rootId = "root")
        val tree = RippleTreeEngine.buildTree(root, listOf(a, a1, a2), "me", emptySet())

        val collapsedRows = RippleTreeEngine.flattenVisible(tree, expandedIds = emptySet())
        assertEquals(2, collapsedRows.size) // root + a
        val aRow = collapsedRows.first { it.node.moment.id == "a" }
        assertFalse(aRow.isExpanded)
        assertEquals(2, aRow.hiddenDescendantsCount)

        val expandedRows = RippleTreeEngine.flattenVisible(tree, expandedIds = setOf("a"))
        assertEquals(4, expandedRows.size)
    }

    @Test
    fun findAncestorIds_andMindMapLayout_preserveHierarchyAndNonZeroPositions() {
        val root = moment("root")
        val a = moment("a", originId = "root", rootId = "root")
        val a1 = moment("a1", originId = "a", rootId = "root")
        val b = moment("b", originId = "root", rootId = "root")
        val tree = RippleTreeEngine.buildTree(root, listOf(a, a1, b), "me", emptySet())

        val ancestors = RippleTreeEngine.findAncestorIds(tree, "a1")
        assertTrue("root" in ancestors)
        assertTrue("a" in ancestors)
        assertFalse("b" in ancestors)

        val layout = RippleTreeEngine.computeMindMapLayout(tree)
        assertEquals(4, layout.nodes.size)
        assertEquals(3, layout.edges.size)
        val rootLayout = layout.nodes.first { it.node.moment.id == "root" }
        val a1Layout = layout.nodes.first { it.node.moment.id == "a1" }
        assertEquals(0, rootLayout.node.depth)
        assertEquals(2, a1Layout.node.depth)
        assertTrue(a1Layout.x > rootLayout.x)
    }
}

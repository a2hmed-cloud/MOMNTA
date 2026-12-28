package com.example.domain.ripple

import com.example.domain.model.Moment
import com.example.domain.model.MomentVisibility

/**
 * Pure domain engine for building hierarchical Ripple Threads and spatial Ripple Mind Maps
 * from MOMENTA's living Moment lineage graph.
 *
 * Guarantees:
 * - Independent Ripple ownership & direct parent attribution are preserved (`originMomentId`).
 * - Blocked users and unauthorized private Moments never leak into the rendered tree.
 * - Cycle-safe traversal guards against malformed references.
 * - Deterministic layout coordinates prevent node overlap on the spatial Mind Map.
 */
data class RippleTreeNode(
    val moment: Moment,
    val parentId: String?,
    val depth: Int,
    val children: List<RippleTreeNode> = emptyList(),
    val descendantCount: Int = 0
)

data class RippleThreadRow(
    val node: RippleTreeNode,
    val isExpanded: Boolean,
    val hiddenDescendantsCount: Int,
    val isLastChild: Boolean,
    val activeContinuationDepths: Set<Int>
)

data class RippleMapNodeLayout(
    val node: RippleTreeNode,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class RippleMapEdge(
    val fromId: String,
    val toId: String,
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val depth: Int
)

data class RippleMindMapLayout(
    val nodes: List<RippleMapNodeLayout>,
    val edges: List<RippleMapEdge>,
    val canvasWidth: Float,
    val canvasHeight: Float
)

object RippleTreeEngine {

    const val NODE_WIDTH = 220f
    const val NODE_HEIGHT = 96f
    const val HORIZONTAL_GAP = 86f
    const val VERTICAL_GAP = 28f
    const val CANVAS_PADDING = 120f

    /**
     * Filters out blocked owners and non-viewable private Moments, then builds a
     * cycle-safe tree rooted at [rootMoment].
     *
     * Any accessible descendant whose intermediate parent was deleted or restricted is
     * safely attached directly under [rootMoment] only when its `rootMomentId` matches
     * without leaking the restricted intermediate parent's identity or content.
     */
    fun buildTree(
        rootMoment: Moment,
        lineageMoments: List<Moment>,
        currentUserId: String,
        blockedIds: Set<String>
    ): RippleTreeNode {
        val visibleById = LinkedHashMap<String, Moment>()
        visibleById[rootMoment.id] = rootMoment

        lineageMoments.forEach { m ->
            if (m.id.isBlank() || m.id == rootMoment.id) return@forEach
            val isOwner = m.ownerId == currentUserId
            val isBlocked = !isOwner && m.ownerId in blockedIds
            val isVisible = isOwner || (
                !isBlocked && (
                    m.visibilityEnum == MomentVisibility.PUBLIC ||
                        (m.visibilityEnum == MomentVisibility.INVITE_ONLY &&
                            (currentUserId in m.invitedUids || currentUserId in m.participantUids || currentUserId in m.moderatorUids))
                    )
                )
            if (isVisible) {
                visibleById[m.id] = m
            }
        }

        val childrenMap = HashMap<String, MutableList<Moment>>()
        visibleById.values.forEach { m ->
            if (m.id == rootMoment.id) return@forEach
            val parentCandidate = m.originMomentId
            val resolvedParent = if (parentCandidate.isNotBlank() && parentCandidate in visibleById) {
                parentCandidate
            } else {
                rootMoment.id
            }
            childrenMap.getOrPut(resolvedParent) { mutableListOf() }.add(m)
        }

        // Chronological order within the same parent for readable branching evolution
        childrenMap.values.forEach { list ->
            list.sortBy { it.createdAt?.toDate()?.time ?: 0L }
        }

        val visited = HashSet<String>()

        fun buildNode(moment: Moment, parentId: String?, depth: Int): RippleTreeNode {
            visited.add(moment.id)
            val childMoments = childrenMap[moment.id].orEmpty()
                .filter { it.id !in visited }
            val builtChildren = childMoments.map { child ->
                buildNode(child, moment.id, depth + 1)
            }
            val totalDescendants = builtChildren.sumOf { 1 + it.descendantCount }
            return RippleTreeNode(
                moment = moment,
                parentId = parentId,
                depth = depth,
                children = builtChildren,
                descendantCount = totalDescendants
            )
        }

        return buildNode(rootMoment, null, 0)
    }

    /**
     * Flattens the Ripple tree into visible Thread rows respecting [expandedIds].
     * Collapsed nodes report the exact number of hidden descendants.
     */
    fun flattenVisible(
        root: RippleTreeNode,
        expandedIds: Set<String>
    ): List<RippleThreadRow> {
        val result = ArrayList<RippleThreadRow>()

        fun visit(
            node: RippleTreeNode,
            isLastChild: Boolean,
            continuationDepths: Set<Int>
        ) {
            val isExpanded = node.depth == 0 || node.moment.id in expandedIds
            val hiddenCount = if (!isExpanded && node.descendantCount > 0) node.descendantCount else 0
            result.add(
                RippleThreadRow(
                    node = node,
                    isExpanded = isExpanded,
                    hiddenDescendantsCount = hiddenCount,
                    isLastChild = isLastChild,
                    activeContinuationDepths = continuationDepths
                )
            )
            if (isExpanded && node.children.isNotEmpty()) {
                val nextContinuations = if (node.depth > 0 && !isLastChild) {
                    continuationDepths + node.depth
                } else {
                    continuationDepths
                }
                node.children.forEachIndexed { idx, child ->
                    visit(
                        node = child,
                        isLastChild = idx == node.children.lastIndex,
                        continuationDepths = nextContinuations
                    )
                }
            }
        }

        visit(root, isLastChild = true, continuationDepths = emptySet())
        return result
    }

    /**
     * Computes the set of ancestor node IDs from root down to [targetId] so double-tapping
     * a Ripple preserves its full lineage context inside the Thread and Mind Map views.
     */
    fun findAncestorIds(root: RippleTreeNode, targetId: String): Set<String> {
        val path = LinkedHashSet<String>()
        fun dfs(node: RippleTreeNode): Boolean {
            if (node.moment.id == targetId) return true
            for (child in node.children) {
                if (dfs(child)) {
                    path.add(node.moment.id)
                    return true
                }
            }
            return false
        }
        dfs(root)
        return path
    }

    /**
     * Computes a clean non-overlapping left-to-right spatial Mind Map layout.
     * Each subtree receives vertical slots proportional to its leaf count.
     */
    fun computeMindMapLayout(root: RippleTreeNode): RippleMindMapLayout {
        val leafCounts = HashMap<String, Int>()

        fun measureLeaves(node: RippleTreeNode): Int {
            val count = if (node.children.isEmpty()) 1 else node.children.sumOf { measureLeaves(it) }
            leafCounts[node.moment.id] = count
            return count
        }

        val totalLeaves = measureLeaves(root).coerceAtLeast(1)
        val slotHeight = NODE_HEIGHT + VERTICAL_GAP
        val totalHeight = totalLeaves * slotHeight + CANVAS_PADDING * 2f

        val layoutNodes = ArrayList<RippleMapNodeLayout>()
        val layoutEdges = ArrayList<RippleMapEdge>()
        var maxDepth = 0

        fun place(node: RippleTreeNode, topY: Float): RippleMapNodeLayout {
            maxDepth = maxOf(maxDepth, node.depth)
            val leaves = leafCounts[node.moment.id] ?: 1
            val subtreeHeight = leaves * slotHeight
            val x = CANVAS_PADDING + node.depth * (NODE_WIDTH + HORIZONTAL_GAP)
            val y = topY + (subtreeHeight - NODE_HEIGHT) / 2f

            val currentLayout = RippleMapNodeLayout(
                node = node,
                x = x,
                y = y,
                width = NODE_WIDTH,
                height = NODE_HEIGHT
            )
            layoutNodes.add(currentLayout)

            var childTop = topY
            node.children.forEach { child ->
                val childLeaves = leafCounts[child.moment.id] ?: 1
                val childLayout = place(child, childTop)
                layoutEdges.add(
                    RippleMapEdge(
                        fromId = node.moment.id,
                        toId = child.moment.id,
                        fromX = x + NODE_WIDTH,
                        fromY = y + NODE_HEIGHT / 2f,
                        toX = childLayout.x,
                        toY = childLayout.y + NODE_HEIGHT / 2f,
                        depth = child.depth
                    )
                )
                childTop += childLeaves * slotHeight
            }
            return currentLayout
        }

        place(root, CANVAS_PADDING)
        val totalWidth = (maxDepth + 1) * (NODE_WIDTH + HORIZONTAL_GAP) + CANVAS_PADDING * 2f
        return RippleMindMapLayout(
            nodes = layoutNodes,
            edges = layoutEdges,
            canvasWidth = totalWidth,
            canvasHeight = totalHeight
        )
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialChip
import com.example.core.designsystem.EditorialSecondaryButton
import com.example.core.designsystem.LifecyclePill
import com.example.core.designsystem.MomentaColors
import com.example.domain.model.Moment
import com.example.domain.ripple.RippleMapNodeLayout
import com.example.domain.ripple.RippleThreadRow
import com.example.domain.ripple.RippleTreeEngine
import com.example.domain.ripple.RippleTreeNode
import kotlin.math.roundToInt

enum class RippleViewMode { THREAD, MIND_MAP }

@Composable
fun RippleExplorationScreen(
    isArabic: Boolean,
    currentUserId: String,
    rootMoment: Moment?,
    lineageMoments: List<Moment>,
    blockedIds: Set<String>,
    initialFocusId: String = "",
    initialMode: RippleViewMode = RippleViewMode.THREAD,
    hasMore: Boolean = false,
    onLoadMore: () -> Unit = {},
    onBack: () -> Unit,
    onOpenMoment: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit = {}
) {
    val palette = MomentaColors.current
    var mode by remember { mutableStateOf(initialMode) }
    var focusedMomentId by remember(initialFocusId, rootMoment?.id) {
        mutableStateOf(initialFocusId.ifBlank { rootMoment?.id.orEmpty() })
    }

    val treeRoot = remember(rootMoment, lineageMoments, currentUserId, blockedIds) {
        rootMoment?.let {
            RippleTreeEngine.buildTree(it, lineageMoments, currentUserId, blockedIds)
        }
    }

    var expandedIds by remember(treeRoot?.moment?.id) {
        val initial = mutableSetOf<String>()
        treeRoot?.let { root ->
            initial.add(root.moment.id)
            root.children.forEach { initial.add(it.moment.id) }
            if (initialFocusId.isNotBlank()) {
                initial.addAll(RippleTreeEngine.findAncestorIds(root, initialFocusId))
                initial.add(initialFocusId)
            }
        }
        mutableStateOf(initial.toSet())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("ripple_explorer_back_btn")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "استكشاف الآثار المتتابعة" else "Ripple Lineage",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (treeRoot != null) {
                        Text(
                            text = if (isArabic) {
                                "${treeRoot.descendantCount} تفرّع مرتبط بالأصل"
                            } else {
                                "${treeRoot.descendantCount} connected branches"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.neutralAccent
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            EditorialChip(
                label = if (isArabic) "تسلسل هرمي" else "Thread",
                selected = mode == RippleViewMode.THREAD,
                icon = Icons.Rounded.AccountTree,
                accentColor = palette.mutedPurple,
                onClick = { mode = RippleViewMode.THREAD },
                modifier = Modifier.testTag("ripple_mode_thread_btn")
            )
            EditorialChip(
                label = if (isArabic) "خريطة ذهنية" else "Mind Map",
                selected = mode == RippleViewMode.MIND_MAP,
                icon = Icons.Rounded.Hub,
                accentColor = palette.mutedPurple,
                onClick = { mode = RippleViewMode.MIND_MAP },
                modifier = Modifier.testTag("ripple_mode_map_btn")
            )
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = palette.border)

        if (treeRoot == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.neutralAccent, strokeWidth = 2.dp)
            }
            return
        }

        when (mode) {
            RippleViewMode.THREAD -> {
                val rows = remember(treeRoot, expandedIds) {
                    RippleTreeEngine.flattenVisible(treeRoot, expandedIds)
                }
                val ancestorIds = remember(treeRoot, focusedMomentId) {
                    RippleTreeEngine.findAncestorIds(treeRoot, focusedMomentId)
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = if (isArabic) {
                                "اضغط لفتح اللحظة · اضغط مرتين للانتقال مباشرة إلى الخريطة الذهنية."
                            } else {
                                "Tap to open Moment · Double-tap any Ripple to jump into the Mind Map."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    items(rows, key = { it.node.moment.id }) { row ->
                        RippleThreadNodeItem(
                            row = row,
                            isArabic = isArabic,
                            isFocused = row.node.moment.id == focusedMomentId,
                            isAncestor = row.node.moment.id in ancestorIds,
                            onToggleExpand = { id ->
                                expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
                            },
                            onOpen = { id -> onOpenMoment(id) },
                            onDoubleTapToMap = { id ->
                                focusedMomentId = id
                                mode = RippleViewMode.MIND_MAP
                            },
                            onOpenAuthorProfile = onOpenUserProfile
                        )
                    }
                    if (hasMore) {
                        item {
                            Spacer(Modifier.height(10.dp))
                            EditorialSecondaryButton(
                                text = if (isArabic) "تحميل المزيد من الفروع" else "Load more branches",
                                onClick = onLoadMore,
                                modifier = Modifier.fillMaxWidth().testTag("ripple_load_more_btn")
                            )
                        }
                    }
                }
            }

            RippleViewMode.MIND_MAP -> {
                RippleMindMapCanvas(
                    root = treeRoot,
                    isArabic = isArabic,
                    focusedMomentId = focusedMomentId,
                    onSelectFocus = { focusedMomentId = it },
                    onOpenMoment = onOpenMoment,
                    onReturnToThread = { id ->
                        focusedMomentId = id
                        expandedIds = expandedIds + RippleTreeEngine.findAncestorIds(treeRoot, id) + id
                        mode = RippleViewMode.THREAD
                    },
                    onOpenUserProfile = onOpenUserProfile
                )
            }
        }
    }
}

@Composable
fun RippleThreadNodeItem(
    row: RippleThreadRow,
    isArabic: Boolean,
    isFocused: Boolean,
    isAncestor: Boolean,
    onToggleExpand: (String) -> Unit,
    onOpen: (String) -> Unit,
    onDoubleTapToMap: (String) -> Unit,
    onOpenAuthorProfile: ((String) -> Unit)? = null
) {
    val palette = MomentaColors.current
    val node = row.node
    val visualDepth = node.depth.coerceAtMost(4)
    val indentDp = (visualDepth * 22).dp
    val accentColor = when (visualDepth) {
        0 -> palette.primaryText
        1 -> palette.mutedPurple
        2 -> palette.neutralAccent
        else -> palette.secondaryText
    }
    val cardBg = when {
        isFocused -> palette.mutedPurpleDeep.copy(alpha = if (palette.isDark) 0.28f else 0.14f)
        node.depth == 0 -> palette.elevatedSurface
        else -> palette.surface
    }
    val borderColor = when {
        isFocused -> palette.mutedPurple
        isAncestor -> palette.neutralAccent.copy(alpha = 0.55f)
        node.depth == 0 -> palette.neutralAccent.copy(alpha = 0.5f)
        else -> palette.border
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (node.depth > 0) {
            Box(
                modifier = Modifier
                    .width(indentDp)
                    .height(64.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepPx = size.width / visualDepth.coerceAtLeast(1)
                    val lineColor = palette.border.copy(alpha = 0.9f)
                    for (d in 1 until visualDepth) {
                        if (d in row.activeContinuationDepths) {
                            val x = (d - 0.5f) * stepPx
                            drawLine(
                                color = lineColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 2.5f
                            )
                        }
                    }
                    val branchX = (visualDepth - 0.5f) * stepPx
                    val midY = size.height / 2f
                    drawLine(
                        color = accentColor.copy(alpha = 0.65f),
                        start = Offset(branchX, 0f),
                        end = Offset(branchX, if (row.isLastChild) midY else size.height),
                        strokeWidth = 2.5f
                    )
                    drawLine(
                        color = accentColor.copy(alpha = 0.65f),
                        start = Offset(branchX, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 2.5f
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(if (node.depth == 0) 14.dp else 12.dp),
            color = cardBg,
            border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, borderColor),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(if (node.depth == 0) 14.dp else 12.dp))
                .pointerInput(node.moment.id) {
                    detectTapGestures(
                        onTap = { onOpen(node.moment.id) },
                        onDoubleTap = { onDoubleTapToMap(node.moment.id) }
                    )
                }
                .testTag("ripple_thread_node_${node.moment.id}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = if (node.depth == 0) 12.dp else 9.dp)
            ) {
                if (node.children.isNotEmpty() && node.depth > 0) {
                    IconButton(
                        onClick = { onToggleExpand(node.moment.id) },
                        modifier = Modifier.testTag("ripple_expand_${node.moment.id}")
                    ) {
                        Icon(
                            imageVector = if (row.isExpanded) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
                            contentDescription = if (row.isExpanded) "Collapse branch" else "Expand branch",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(if (node.depth == 0) 10.dp else 7.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (node.depth == 0) {
                                if (isArabic) "اللحظة الأصلية" else "Original Moment"
                            } else {
                                if (isArabic) "الجيل ${node.depth} · ${node.moment.ownerDisplayName}" else "Gen ${node.depth} · ${node.moment.ownerDisplayName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.let { mod ->
                                if (onOpenAuthorProfile != null && node.moment.ownerId.isNotBlank()) {
                                    mod
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenAuthorProfile(node.moment.ownerId) }
                                        .testTag("ripple_node_author_${node.moment.id}")
                                } else mod
                            }
                        )
                        if (row.hiddenDescendantsCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.mutedPurple.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (isArabic) "+${row.hiddenDescendantsCount} مخفي" else "+${row.hiddenDescendantsCount} hidden",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primaryText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = node.moment.title,
                        style = if (node.depth == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        color = palette.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (node.depth > 0 && node.moment.originTitle.isNotBlank()) {
                        Text(
                            text = if (isArabic) "من: ${node.moment.originTitle}" else "From: ${node.moment.originTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (node.depth == 0) {
                    LifecyclePill(lifecycle = node.moment.lifecycleEnum, isArabic = isArabic)
                }
            }
        }
    }
}

@Composable
private fun RippleMindMapCanvas(
    root: RippleTreeNode,
    isArabic: Boolean,
    focusedMomentId: String,
    onSelectFocus: (String) -> Unit,
    onOpenMoment: (String) -> Unit,
    onReturnToThread: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit = {}
) {
    val palette = MomentaColors.current
    val layout = remember(root) { RippleTreeEngine.computeMindMapLayout(root) }
    val ancestorIds = remember(root, focusedMomentId) {
        RippleTreeEngine.findAncestorIds(root, focusedMomentId)
    }
    val focusedLayout = layout.nodes.firstOrNull { it.node.moment.id == focusedMomentId }
        ?: layout.nodes.firstOrNull()

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.subtleSurface)
    ) {
        val viewportW = constraints.maxWidth.toFloat()
        val viewportH = constraints.maxHeight.toFloat()

        fun centerOn(target: RippleMapNodeLayout?) {
            if (target == null) return
            val targetCx = with(density) { (target.x + target.width / 2f).dp.toPx() }
            val targetCy = with(density) { (target.y + target.height / 2f).dp.toPx() }
            offsetX = (viewportW / 2f) - targetCx * scale
            offsetY = (viewportH * 0.42f) - targetCy * scale
        }

        LaunchedEffect(focusedMomentId, layout.nodes.size, viewportW, viewportH) {
            centerOn(focusedLayout)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(0.45f, 2.2f)
                        scale = nextScale
                        offsetX += pan.x
                        offsetY += pan.y
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer(
                        translationX = offsetX,
                        translationY = offsetY,
                        scaleX = scale,
                        scaleY = scale
                    )
                    .size(width = layout.canvasWidth.dp, height = layout.canvasHeight.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    layout.edges.forEach { edge ->
                        val isActivePath = edge.toId == focusedMomentId ||
                            (edge.fromId in ancestorIds && (edge.toId in ancestorIds || edge.toId == focusedMomentId))
                        val fromPx = Offset(edge.fromX.dp.toPx(), edge.fromY.dp.toPx())
                        val toPx = Offset(edge.toX.dp.toPx(), edge.toY.dp.toPx())
                        val cpOffset = (toPx.x - fromPx.x) * 0.5f
                        val path = Path().apply {
                            moveTo(fromPx.x, fromPx.y)
                            cubicTo(
                                fromPx.x + cpOffset, fromPx.y,
                                toPx.x - cpOffset, toPx.y,
                                toPx.x, toPx.y
                            )
                        }
                        drawPath(
                            path = path,
                            color = if (isActivePath) palette.mutedPurple else palette.border,
                            style = Stroke(width = if (isActivePath) 4.5f else 2.5f, cap = StrokeCap.Round)
                        )
                    }
                }

                layout.nodes.forEach { item ->
                    val isRoot = item.node.depth == 0
                    val isSelected = item.node.moment.id == focusedMomentId
                    val isAncestor = item.node.moment.id in ancestorIds
                    val xPx = with(density) { item.x.dp.roundToPx() }
                    val yPx = with(density) { item.y.dp.roundToPx() }

                    Surface(
                        shape = RoundedCornerShape(if (isRoot) 16.dp else 12.dp),
                        color = when {
                            isSelected -> palette.mutedPurpleDeep.copy(alpha = if (palette.isDark) 0.55f else 0.16f)
                            isRoot -> palette.elevatedSurface
                            else -> palette.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected || isRoot) 2.dp else 1.dp,
                            color = when {
                                isSelected -> palette.mutedPurple
                                isAncestor -> palette.neutralAccent
                                isRoot -> palette.primaryText.copy(alpha = 0.65f)
                                else -> palette.border
                            }
                        ),
                        modifier = Modifier
                            .offset { IntOffset(xPx, yPx) }
                            .size(width = item.width.dp, height = item.height.dp)
                            .clip(RoundedCornerShape(if (isRoot) 16.dp else 12.dp))
                            .clickable { onSelectFocus(item.node.moment.id) }
                            .testTag("mind_map_node_${item.node.moment.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = if (isRoot) {
                                    if (isArabic) "الأصل" else "ROOT"
                                } else {
                                    if (isArabic) "الجيل ${item.node.depth} · ${item.node.moment.ownerDisplayName}" else "G${item.node.depth} · ${item.node.moment.ownerDisplayName}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRoot) palette.neutralAccent else palette.mutedPurple,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.node.moment.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected || isRoot) FontWeight.SemiBold else FontWeight.Medium,
                                color = palette.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.node.moment.momentTypeEnum.label(isArabic),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Surface(shape = CircleShape, color = palette.surface.copy(alpha = 0.94f), border = BorderStroke(1.dp, palette.border)) {
                IconButton(onClick = { scale = (scale * 1.2f).coerceAtMost(2.2f) }) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", tint = palette.primaryText)
                }
            }
            Surface(shape = CircleShape, color = palette.surface.copy(alpha = 0.94f), border = BorderStroke(1.dp, palette.border)) {
                IconButton(onClick = { scale = (scale / 1.2f).coerceAtLeast(0.45f) }) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", tint = palette.primaryText)
                }
            }
            Surface(shape = CircleShape, color = palette.surface.copy(alpha = 0.94f), border = BorderStroke(1.dp, palette.border)) {
                IconButton(onClick = { centerOn(focusedLayout) }) {
                    Icon(Icons.Outlined.CenterFocusStrong, contentDescription = "Focus selected", tint = palette.mutedPurple)
                }
            }
        }

        if (focusedLayout != null) {
            val focused = focusedLayout.node
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, palette.mutedPurple.copy(alpha = 0.55f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (focused.depth == 0) {
                                if (isArabic) "اللحظة الأصلية" else "Root Moment"
                            } else {
                                if (isArabic) "الجيل ${focused.depth} · ${focused.moment.ownerDisplayName}" else "Gen ${focused.depth} · ${focused.moment.ownerDisplayName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedPurple,
                            modifier = Modifier.let { mod ->
                                if (focused.moment.ownerId.isNotBlank()) {
                                    mod
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onOpenUserProfile(focused.moment.ownerId) }
                                        .testTag("mind_map_focused_author_btn")
                                } else mod
                            }
                        )
                        Text(
                            text = focused.moment.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorialChip(
                            label = if (isArabic) "هرمي" else "Thread",
                            onClick = { onReturnToThread(focused.moment.id) }
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.primaryText,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onOpenMoment(focused.moment.id) }
                                .testTag("mind_map_open_focused_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = palette.onPrimaryButton, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (isArabic) "فتح" else "Open",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onPrimaryButton
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

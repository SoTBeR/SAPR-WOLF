package ru.sotber.sapr_wolf.ui.components.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.sotber.sapr_wolf.model.Construction
import ru.sotber.sapr_wolf.model.Rod
import ru.sotber.sapr_wolf.model.nodeCount
import ru.sotber.sapr_wolf.ui.CalculationState
import ru.sotber.sapr_wolf.ui.ViewportContentBounds
import ru.sotber.sapr_wolf.ui.ViewportFitPadding
import ru.sotber.sapr_wolf.ui.ViewportState
import ru.sotber.sapr_wolf.ui.formatCanvasLabeledValue
import ru.sotber.sapr_wolf.ui.formatCanvasValue
import ru.sotber.sapr_wolf.ui.modifiers.pointerCursor
import ru.sotber.sapr_wolf.ui.theme.MaterialThemeExtraColors
import ru.sotber.sapr_wolf.ui.theme.MonoSmallTextStyle
import kotlin.math.abs

private object CanvasDefaults {
    const val DOT_GRID_STEP = 32f
    const val DOT_GRID_RADIUS = 1.2f
    const val ZOOM_STEP_FACTOR = 1.15f

    const val BASE_FONT_SIZE_SP = 12f
    const val MIN_STROKE_WIDTH = 0.75f
    const val FLOAT_EPSILON = 5E-82

    const val BASE_ROD_HEIGHT_PER_AREA = 32.0
    const val MIN_BASE_ROD_HEIGHT = 25f
    const val MAX_BASE_ROD_HEIGHT = 500f
    const val MAX_BASE_ROD_LENGTH = MAX_BASE_ROD_HEIGHT * 1.5f

    const val BASE_ROD_CORNER_RADIUS = 0f
    const val BASE_ROD_STROKE_WIDTH = 1.4f
    const val BASE_ROD_SELECTED_STROKE_WIDTH = 2.2f
    const val BASE_ROD_BADGE_RADIUS = 11f
    const val BASE_ROD_BADGE_STROKE_WIDTH = 1f
    const val MIN_ROD_HIT_HEIGHT = 14f

    const val BASE_DIMENSION_OFFSET_Y = 28f
    const val BASE_DIMENSION_NOTCH_HALF_LEN = 4f
    const val BASE_DIMENSION_TEXT_GAP_Y = 4f
    const val BASE_DASH_ON = 4f
    const val BASE_DASH_OFF = 3f
    const val BASE_LINE_STROKE_WIDTH = 1f

    const val BASE_NODE_SIZE = 20f
    const val BASE_NODE_CORNER_RADIUS = 3f
    const val BASE_NODE_STROKE_WIDTH = 1.2f
    const val BASE_NODE_SELECTED_STROKE_WIDTH = 2f
    const val MIN_NODE_HIT_HALF_SIZE = 10f

    const val BASE_SUPPORT_MIN_HEIGHT = 84f
    const val BASE_SUPPORT_EXTRA_MARGIN = 20f
    const val BASE_SUPPORT_WALL_STROKE = 2.4f
    const val BASE_SUPPORT_HATCH_LEN = 9f
    const val BASE_SUPPORT_HATCH_STEP = 7f
    const val BASE_SUPPORT_HATCH_INSET = 4f
    const val BASE_SUPPORT_HATCH_STROKE = 1.4f

    const val BASE_NODAL_FORCE_ARROW_LEN = 52f
    const val BASE_NODAL_FORCE_SHAFT_STROKE = 5f
    const val BASE_NODAL_FORCE_TIP_LEN = 9f
    const val BASE_NODAL_FORCE_TIP_HALF_HEIGHT = 9f
    const val BASE_NODAL_FORCE_TEXT_GAP_Y = 12f

    const val BASE_Q_PAD_X = 12f
    const val BASE_Q_ARROW_LEN = 16f
    const val BASE_Q_ARROW_GAP = 10f
    const val BASE_Q_TIP_LEN = 5f
    const val BASE_Q_TIP_WING = 3f
    const val BASE_Q_SHAFT_STROKE = 1.5f
    const val BASE_Q_TEXT_GAP_Y = 4f
    const val MAX_Q_ARROWS_PER_ROW = 24

    const val BASE_RESULT_ROW_GAP = 12f

    const val BASE_ADD_BUTTON_OFFSET = 44f
    const val BASE_ADD_BUTTON_RADIUS = 18f
    const val BASE_ADD_BUTTON_PLUS_HALF_LEN = 7f
    const val BASE_ADD_BUTTON_BORDER_STROKE = 1.5f
    const val BASE_ADD_BUTTON_PLUS_STROKE = 2f
    const val MIN_ADD_BUTTON_HIT_RADIUS = 12f

    const val BASE_LABEL_ESTIMATED_HEIGHT = 16f
    const val FIT_SAFE_PADDING_TOP_DP = 96f
    const val FIT_SAFE_PADDING_BOTTOM_DP = 48f
    const val FIT_SAFE_PADDING_HORIZONTAL_DP = 48f
}

private data class CanvasPalette(
    val canvasBase: Color,
    val dots: Color,
    val axis: Color,
    val rodFill: Color,
    val rodSelectedFill: Color,
    val rodBorder: Color,
    val rodSelectedBorder: Color,
    val rodOverloadFill: Color,
    val rodOverloadBorder: Color,
    val nodeFill: Color,
    val nodeSelectedFill: Color,
    val nodeBorder: Color,
    val nodeSelectedBorder: Color,
    val onNode: Color,
    val onSelectedNode: Color,
    val forceAndLoad: Color,
    val dimension: Color,
    val supportHatch: Color,
    val addButtonFill: Color,
    val addButtonBorder: Color,
    val addButtonIcon: Color,
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ConstructionCanvas(
    construction: Construction,
    viewportState: ViewportState,
    selectedRodIndex: Int?,
    selectedNodeIndex: Int?,
    onSelectRod: (Int) -> Unit,
    onSelectNode: (Int) -> Unit,
    onClearSelection: () -> Unit,
    onAddRodLeft: () -> Unit,
    onAddRodRight: () -> Unit,
    modifier: Modifier = Modifier,
    processorResult: CalculationState.Success? = null,
    postprocessorResult: CalculationState.Success? = null,
    epureDisplayMode: EpureDisplayMode = EpureDisplayMode.All,
    inspectedRodIndex: Int? = null,
    inspectedLocalX: Double? = null,
    onInspectSection: ((Int, Double) -> Unit)? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val colorScheme = MaterialTheme.colorScheme
    val extraColors = MaterialThemeExtraColors

    val palette = remember(colorScheme, extraColors) {
        CanvasPalette(
            canvasBase = extraColors.canvasBase,
            dots = extraColors.canvasDots,
            axis = colorScheme.outlineVariant,
            rodFill = colorScheme.surfaceVariant,
            rodSelectedFill = colorScheme.primaryContainer,
            rodBorder = colorScheme.outlineVariant,
            rodSelectedBorder = colorScheme.primary,
            rodOverloadFill = colorScheme.error.copy(alpha = 0.22f),
            rodOverloadBorder = colorScheme.error,
            nodeFill = extraColors.glassChip,
            nodeSelectedFill = colorScheme.primary,
            nodeBorder = colorScheme.outlineVariant,
            nodeSelectedBorder = colorScheme.primary,
            onNode = colorScheme.onSurface,
            onSelectedNode = colorScheme.onPrimary,
            forceAndLoad = colorScheme.primary,
            dimension = colorScheme.onSurfaceVariant,
            supportHatch = extraColors.supportHatch,
            addButtonFill = colorScheme.surfaceVariant,
            addButtonBorder = colorScheme.outlineVariant,
            addButtonIcon = colorScheme.primary,
        )
    }

    val epurePalette = remember(colorScheme, extraColors) {
        EpurePalette(
            axis = colorScheme.onSurface,
            guide = colorScheme.outlineVariant.copy(alpha = 0.55f),
            stroke = extraColors.tensionLine,
            fill = extraColors.tensionLine.copy(alpha = 0.05f),
            labelText = colorScheme.onSurface,
            inspectionMarker = colorScheme.primary.copy(alpha = 0.45f),
        )
    }

    val totalLength = remember(construction.rods) {
        construction.displayTotalLength()
    }

    val overloadedRodIndices = remember(postprocessorResult) {
        postprocessorResult?.rodStrengths
            ?.filter { !it.isSatisfied }
            ?.map { it.rodIndex }
            ?.toSet()
            ?: emptySet()
    }

    val currentConstruction by rememberUpdatedState(construction)
    val currentTotalLength by rememberUpdatedState(totalLength)
    val currentOnSelectRod by rememberUpdatedState(onSelectRod)
    val currentOnSelectNode by rememberUpdatedState(onSelectNode)
    val currentOnClearSelection by rememberUpdatedState(onClearSelection)
    val currentOnAddRodLeft by rememberUpdatedState(onAddRodLeft)
    val currentOnAddRodRight by rememberUpdatedState(onAddRodRight)
    val currentOnInspectSection by rememberUpdatedState(onInspectSection)
    val isResultMode = processorResult != null || postprocessorResult != null
    val showLoads = !isResultMode
    val currentShowAddButtons by rememberUpdatedState(showLoads)
    var isPointerOverInteractive by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val fitPadding = remember(density) {
        with(density) {
            ViewportFitPadding(
                top = CanvasDefaults.FIT_SAFE_PADDING_TOP_DP.dp.toPx(),
                bottom = CanvasDefaults.FIT_SAFE_PADDING_BOTTOM_DP.dp.toPx(),
                horizontal = CanvasDefaults.FIT_SAFE_PADDING_HORIZONTAL_DP.dp.toPx(),
            )
        }
    }
    val currentFitPadding by rememberUpdatedState(fitPadding)

    LaunchedEffect(viewportState.isInitialized, canvasSize, construction, fitPadding) {
        if (!viewportState.isInitialized && canvasSize.width > 0 && canvasSize.height > 0) {
            viewportState.fitToBounds(
                canvasWidth = canvasSize.width.toFloat(),
                canvasHeight = canvasSize.height.toFloat(),
                bounds = construction.computeCanvasContentBounds(),
                padding = fitPadding,
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerCursor(enabled = isPointerOverInteractive)
            .onSizeChanged { intSize ->
                val sizeChanged = intSize != canvasSize
                canvasSize = intSize
                if (
                    intSize.width > 0 &&
                    intSize.height > 0 &&
                    (!viewportState.isInitialized || (sizeChanged && viewportState.isAutoFitActive))
                ) {
                    viewportState.fitToBounds(
                        canvasWidth = intSize.width.toFloat(),
                        canvasHeight = intSize.height.toFloat(),
                        bounds = currentConstruction.computeCanvasContentBounds(),
                        padding = currentFitPadding,
                    )
                }
            }
            .pointerInput(viewportState) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Move -> {
                                val position = event.changes.firstOrNull()?.position ?: continue
                                isPointerOverInteractive = isOverCanvasInteractiveTarget(
                                    offset = position,
                                    canvasWidth = size.width.toFloat(),
                                    canvasHeight = size.height.toFloat(),
                                    construction = currentConstruction,
                                    totalLength = currentTotalLength,
                                    viewportState = viewportState,
                                    addButtonsEnabled = currentShowAddButtons,
                                )
                            }

                            PointerEventType.Exit -> {
                                isPointerOverInteractive = false
                            }

                            PointerEventType.Scroll -> {
                                val change = event.changes.firstOrNull() ?: continue
                                val delta = if (change.scrollDelta.y != 0f) {
                                    change.scrollDelta.y
                                } else {
                                    change.scrollDelta.x
                                }
                                if (delta == 0f) continue

                                val zoomFactorChange = if (delta < 0f) {
                                    CanvasDefaults.ZOOM_STEP_FACTOR
                                } else {
                                    1f / CanvasDefaults.ZOOM_STEP_FACTOR
                                }

                                viewportState.zoomAt(
                                    cursorScreenX = change.position.x,
                                    cursorScreenY = change.position.y,
                                    canvasWidth = size.width.toFloat(),
                                    canvasHeight = size.height.toFloat(),
                                    zoomFactorChange = zoomFactorChange,
                                    horizontalOnly = event.keyboardModifiers.isShiftPressed,
                                )
                            }
                        }
                    }
                }
            }
            .pointerInput(viewportState) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    viewportState.pan(dragAmount.x, dragAmount.y)
                }
            }
            .pointerInput(viewportState) {
                detectTapGestures { tapOffset ->
                    handleCanvasTap(
                        tapOffset = tapOffset,
                        canvasWidth = size.width.toFloat(),
                        canvasHeight = size.height.toFloat(),
                        construction = currentConstruction,
                        totalLength = currentTotalLength,
                        viewportState = viewportState,
                        onSelectRod = currentOnSelectRod,
                        onSelectNode = currentOnSelectNode,
                        onClearSelection = currentOnClearSelection,
                        onAddRodLeft = currentOnAddRodLeft,
                        onAddRodRight = currentOnAddRodRight,
                        addButtonsEnabled = currentShowAddButtons,
                        onInspectSection = currentOnInspectSection,
                    )
                }
            }
    ) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        val centerY = canvasHeight / 2f + viewportState.panY
        val scale = viewportState.scaleFactor
        val scaledMonoStyle = MonoSmallTextStyle.copy(
            fontSize = (CanvasDefaults.BASE_FONT_SIZE_SP * scale).sp
        )

        drawDotGrid(
            dotsColor = palette.dots,
            width = canvasWidth,
            height = canvasHeight,
            panX = viewportState.panX,
            panY = viewportState.panY,
        )

        if (construction.rods.isEmpty()) {
            drawAddButton(
                buttonCenterX = canvasWidth / 2f + viewportState.panX,
                centerY = centerY,
                scale = scale,
                palette = palette,
            )
            return@Canvas
        }

        val totalNodes = construction.nodeCount
        val buttonLeftX = leftAddButtonCenterX(construction, viewportState, canvasWidth, totalLength, scale)
        val buttonRightX = rightAddButtonCenterX(construction, viewportState, canvasWidth, totalLength, scale)

        val axisStartX = buttonLeftX.coerceAtLeast(0f)
        val axisEndX = buttonRightX.coerceAtMost(canvasWidth)
        if (axisEndX > axisStartX) {
            drawLine(
                color = palette.axis,
                start = Offset(axisStartX, centerY),
                end = Offset(axisEndX, centerY),
                strokeWidth = scaledStroke(CanvasDefaults.BASE_LINE_STROKE_WIDTH, scale),
            )
        }

        val maxRodHeight = construction.rods.maxOf { rod -> rodScreenHeight(rod, scale) }
        val commonDimY = centerY + maxRodHeight / 2f + CanvasDefaults.BASE_DIMENSION_OFFSET_Y * scale

        drawRodsAndDimensions(
            construction = construction,
            viewportState = viewportState,
            selectedRodIndex = selectedRodIndex,
            overloadedRodIndices = overloadedRodIndices,
            postprocessorResult = postprocessorResult,
            canvasWidth = canvasWidth,
            totalLength = totalLength,
            centerY = centerY,
            commonDimY = commonDimY,
            scale = scale,
            palette = palette,
            textMeasurer = textMeasurer,
            textStyle = scaledMonoStyle,
            showLoads = showLoads,
        )

        drawDimensionExtensionLines(
            construction = construction,
            viewportState = viewportState,
            canvasWidth = canvasWidth,
            totalLength = totalLength,
            centerY = centerY,
            commonDimY = commonDimY,
            scale = scale,
            palette = palette,
        )

        for (fixedNodeIdx in construction.fixedNodes) {
            if (fixedNodeIdx in 0 until totalNodes) {
                val nodeX = viewportState.worldToScreenX(
                    worldX = construction.displayNodePositionOnAxis(fixedNodeIdx),
                    canvasWidth = canvasWidth,
                    totalConstructionLength = totalLength,
                )
                val adjacentBaseHeight = maxAdjacentBaseRodHeight(construction, fixedNodeIdx)
                drawFixedSupport(
                    nodeX = nodeX,
                    centerY = centerY,
                    isLeftEdge = fixedNodeIdx == 0,
                    isRightEdge = fixedNodeIdx == totalNodes - 1,
                    adjacentBaseRodHeight = adjacentBaseHeight,
                    scale = scale,
                    hatchColor = palette.supportHatch,
                )
            }
        }

        for (nodeIdx in construction.nodeForces.indices) {
            if (nodeIdx !in 0 until totalNodes) continue
            val force = construction.nodeForces[nodeIdx]
            if (showLoads && abs(force) > CanvasDefaults.FLOAT_EPSILON) {
                val nodeX = viewportState.worldToScreenX(
                    worldX = construction.displayNodePositionOnAxis(nodeIdx),
                    canvasWidth = canvasWidth,
                    totalConstructionLength = totalLength,
                )
                drawNodalForce(
                    textMeasurer = textMeasurer,
                    force = force,
                    nodeX = nodeX,
                    centerY = centerY,
                    scale = scale,
                    color = palette.forceAndLoad,
                    textStyle = scaledMonoStyle,
                )
            }
        }

        drawNodes(
            construction = construction,
            viewportState = viewportState,
            selectedNodeIndex = selectedNodeIndex,
            canvasWidth = canvasWidth,
            totalLength = totalLength,
            centerY = centerY,
            scale = scale,
            palette = palette,
            textMeasurer = textMeasurer,
            textStyle = scaledMonoStyle,
        )

        if (processorResult != null) {
            drawProcessorResults(
                construction = construction,
                result = processorResult,
                viewportState = viewportState,
                canvasWidth = canvasWidth,
                totalLength = totalLength,
                centerY = centerY,
                maxRodHeight = maxRodHeight,
                scale = scale,
                palette = palette,
                textMeasurer = textMeasurer,
                textStyle = scaledMonoStyle,
            )
        } else if (postprocessorResult != null) {
            val displacementsArray = postprocessorResult.displacements.toDoubleArray()
            if (inspectedRodIndex != null && inspectedLocalX != null && inspectedRodIndex in construction.rods.indices) {
                val rod = construction.rods[inspectedRodIndex]
                val clampedX = inspectedLocalX.coerceIn(0.0, rod.length)
                val markerX = viewportState.worldToScreenX(
                    worldX = construction.displaySectionWorldX(inspectedRodIndex, clampedX),
                    canvasWidth = canvasWidth,
                    totalConstructionLength = totalLength,
                )
                val rodHalfH = rodScreenHeight(rod, scale) / 2f + 10f * scale
                drawLine(
                    color = palette.rodSelectedBorder.copy(alpha = 0.45f),
                    start = Offset(markerX, centerY - rodHalfH),
                    end = Offset(markerX, centerY + rodHalfH),
                    strokeWidth = scaledStroke(2f, scale),
                )
            }
            drawEpures(
                construction = construction,
                displacements = displacementsArray,
                displayMode = epureDisplayMode,
                viewportState = viewportState,
                canvasWidth = canvasWidth,
                totalLength = totalLength,
                commonDimY = commonDimY,
                scale = scale,
                palette = epurePalette,
                textMeasurer = textMeasurer,
                textStyle = scaledMonoStyle,
                inspectedRodIndex = inspectedRodIndex,
                inspectedLocalX = inspectedLocalX,
            )
        } else {
            drawAddButton(
                buttonCenterX = buttonLeftX,
                centerY = centerY,
                scale = scale,
                palette = palette,
            )
            drawAddButton(
                buttonCenterX = buttonRightX,
                centerY = centerY,
                scale = scale,
                palette = palette,
            )
        }
    }
}

private fun handleCanvasTap(
    tapOffset: Offset,
    canvasWidth: Float,
    canvasHeight: Float,
    construction: Construction,
    totalLength: Double,
    viewportState: ViewportState,
    onSelectRod: (Int) -> Unit,
    onSelectNode: (Int) -> Unit,
    onClearSelection: () -> Unit,
    onAddRodLeft: () -> Unit,
    onAddRodRight: () -> Unit,
    addButtonsEnabled: Boolean = true,
    onInspectSection: ((Int, Double) -> Unit)? = null,
) {
    val centerY = canvasHeight / 2f + viewportState.panY
    val scale = viewportState.scaleFactor
    val addButtonHitRadius = (CanvasDefaults.BASE_ADD_BUTTON_RADIUS * scale)
        .coerceAtLeast(CanvasDefaults.MIN_ADD_BUTTON_HIT_RADIUS)

    if (construction.rods.isEmpty()) {
        val centerButton = Offset(canvasWidth / 2f + viewportState.panX, centerY)
        if ((tapOffset - centerButton).getDistance() <= addButtonHitRadius) {
            onAddRodRight()
        } else {
            onClearSelection()
        }
        return
    }

    val totalNodes = construction.nodeCount
    val nodeHitHalfSize = (CanvasDefaults.BASE_NODE_SIZE * scale / 2f)
        .coerceAtLeast(CanvasDefaults.MIN_NODE_HIT_HALF_SIZE)

    for (nodeIdx in 0 until totalNodes) {
        val nodeX = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(nodeIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        if (abs(tapOffset.x - nodeX) <= nodeHitHalfSize && abs(tapOffset.y - centerY) <= nodeHitHalfSize) {
            onSelectNode(nodeIdx)
            return
        }
    }

    val leftButtonCenter = Offset(
        x = leftAddButtonCenterX(construction, viewportState, canvasWidth, totalLength, scale),
        y = centerY,
    )
    if (addButtonsEnabled && (tapOffset - leftButtonCenter).getDistance() <= addButtonHitRadius) {
        onAddRodLeft()
        return
    }

    val rightButtonCenter = Offset(
        x = rightAddButtonCenterX(construction, viewportState, canvasWidth, totalLength, scale),
        y = centerY,
    )
    if (addButtonsEnabled && (tapOffset - rightButtonCenter).getDistance() <= addButtonHitRadius) {
        onAddRodRight()
        return
    }

    for (rodIdx in construction.rods.indices) {
        val rod = construction.rods[rodIdx]
        val xLeft = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(rodIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val xRight = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(rodIdx + 1),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val hitHalfHeight = rodScreenHeight(rod, scale)
            .coerceAtLeast(CanvasDefaults.MIN_ROD_HIT_HEIGHT) / 2f

        if (tapOffset.x in xLeft..xRight && abs(tapOffset.y - centerY) <= hitHalfHeight) {
            onSelectRod(rodIdx)
            if (onInspectSection != null && xRight > xLeft) {
                val fraction = ((tapOffset.x - xLeft) / (xRight - xLeft)).toDouble().coerceIn(0.0, 1.0)
                onInspectSection(rodIdx, rod.length * fraction)
            }
            return
        }
    }

    onClearSelection()
}

private fun isOverCanvasInteractiveTarget(
    offset: Offset,
    canvasWidth: Float,
    canvasHeight: Float,
    construction: Construction,
    totalLength: Double,
    viewportState: ViewportState,
    addButtonsEnabled: Boolean,
): Boolean {
    if (canvasWidth <= 0f || canvasHeight <= 0f) return false

    val centerY = canvasHeight / 2f + viewportState.panY
    val scale = viewportState.scaleFactor
    val addButtonHitRadius = (CanvasDefaults.BASE_ADD_BUTTON_RADIUS * scale)
        .coerceAtLeast(CanvasDefaults.MIN_ADD_BUTTON_HIT_RADIUS)

    if (construction.rods.isEmpty()) {
        val centerButton = Offset(canvasWidth / 2f + viewportState.panX, centerY)
        return (offset - centerButton).getDistance() <= addButtonHitRadius
    }

    val totalNodes = construction.nodeCount
    val nodeHitHalfSize = (CanvasDefaults.BASE_NODE_SIZE * scale / 2f)
        .coerceAtLeast(CanvasDefaults.MIN_NODE_HIT_HALF_SIZE)

    for (nodeIdx in 0 until totalNodes) {
        val nodeX = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(nodeIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        if (abs(offset.x - nodeX) <= nodeHitHalfSize && abs(offset.y - centerY) <= nodeHitHalfSize) {
            return true
        }
    }

    if (addButtonsEnabled) {
        val leftButtonCenter = Offset(
            x = leftAddButtonCenterX(construction, viewportState, canvasWidth, totalLength, scale),
            y = centerY,
        )
        if ((offset - leftButtonCenter).getDistance() <= addButtonHitRadius) {
            return true
        }

        val rightButtonCenter = Offset(
            x = rightAddButtonCenterX(construction, viewportState, canvasWidth, totalLength, scale),
            y = centerY,
        )
        if ((offset - rightButtonCenter).getDistance() <= addButtonHitRadius) {
            return true
        }
    }

    for (rodIdx in construction.rods.indices) {
        val rod = construction.rods[rodIdx]
        val xLeft = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(rodIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val xRight = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(rodIdx + 1),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val hitHalfHeight = rodScreenHeight(rod, scale)
            .coerceAtLeast(CanvasDefaults.MIN_ROD_HIT_HEIGHT) / 2f

        if (offset.x in xLeft..xRight && abs(offset.y - centerY) <= hitHalfHeight) {
            return true
        }
    }

    return false
}

internal fun displayRodLength(rod: Rod): Double {
    val maxWorldLength = (CanvasDefaults.MAX_BASE_ROD_LENGTH / ViewportState.BASE_ZOOM).toDouble()
    return rod.length.coerceAtMost(maxWorldLength)
}

internal fun Construction.displayNodePositionOnAxis(nodeIndex: Int): Double =
    rods.take(nodeIndex).sumOf(::displayRodLength)

internal fun Construction.displayTotalLength(): Double =
    rods.sumOf(::displayRodLength)

internal fun Construction.displaySectionWorldX(rodIndex: Int, localX: Double): Double {
    val rod = rods[rodIndex]
    val fraction = if (rod.length > 0.0) (localX / rod.length).coerceIn(0.0, 1.0) else 0.0
    return displayNodePositionOnAxis(rodIndex) + displayRodLength(rod) * fraction
}

internal fun Construction.computeCanvasContentBounds(): ViewportContentBounds? {
    if (rods.isEmpty()) return null

    val worldBaseWidthPx = (displayTotalLength() * ViewportState.BASE_ZOOM).toFloat()
    val totalNodes = nodeCount
    val firstNodeForce = nodeForces.firstOrNull() ?: 0.0
    val lastNodeForce = nodeForces.getOrNull(totalNodes - 1) ?: 0.0

    val leftForceClearance = if (firstNodeForce < -CanvasDefaults.FLOAT_EPSILON) {
        CanvasDefaults.BASE_NODAL_FORCE_ARROW_LEN
    } else {
        0f
    }
    val rightForceClearance = if (lastNodeForce > CanvasDefaults.FLOAT_EPSILON) {
        CanvasDefaults.BASE_NODAL_FORCE_ARROW_LEN
    } else {
        0f
    }

    val addButtonBaseExtent = CanvasDefaults.BASE_ADD_BUTTON_OFFSET + CanvasDefaults.BASE_ADD_BUTTON_RADIUS
    val leftBasePx = addButtonBaseExtent + leftForceClearance
    val rightBasePx = addButtonBaseExtent + rightForceClearance

    val maxRodHalfHeight = rods.maxOf { baseRodHeight(it) } / 2f
    val maxSupportHalfHeight = fixedNodes
        .filter { it in 0 until totalNodes }
        .maxOfOrNull { nodeIdx ->
            maxOf(
                CanvasDefaults.BASE_SUPPORT_MIN_HEIGHT,
                maxAdjacentBaseRodHeight(this, nodeIdx) + CanvasDefaults.BASE_SUPPORT_EXTRA_MARGIN,
            ) / 2f
        } ?: 0f

    val maxDistributedLoadTop = rods
        .filter { abs(it.distributedLoad) > CanvasDefaults.FLOAT_EPSILON }
        .maxOfOrNull { rod ->
            baseRodHeight(rod) / 2f + CanvasDefaults.BASE_Q_TEXT_GAP_Y + CanvasDefaults.BASE_LABEL_ESTIMATED_HEIGHT
        } ?: 0f

    val hasAnyNodalForce = nodeForces
        .take(totalNodes)
        .any { abs(it) > CanvasDefaults.FLOAT_EPSILON }
    val nodalForceTop = if (hasAnyNodalForce) {
        CanvasDefaults.BASE_NODAL_FORCE_TEXT_GAP_Y + CanvasDefaults.BASE_LABEL_ESTIMATED_HEIGHT
    } else {
        0f
    }

    val topBasePx = maxOf(
        maxRodHalfHeight,
        maxSupportHalfHeight,
        maxDistributedLoadTop,
        nodalForceTop,
        CanvasDefaults.BASE_ADD_BUTTON_RADIUS,
    )
    val dimensionBottom = maxRodHalfHeight +
        CanvasDefaults.BASE_DIMENSION_OFFSET_Y +
        CanvasDefaults.BASE_DIMENSION_NOTCH_HALF_LEN
    val bottomBasePx = maxOf(
        dimensionBottom,
        maxSupportHalfHeight,
        CanvasDefaults.BASE_ADD_BUTTON_RADIUS,
    )

    return ViewportContentBounds(
        leftBasePx = leftBasePx,
        rightBasePx = rightBasePx,
        topBasePx = topBasePx,
        bottomBasePx = bottomBasePx,
        worldBaseWidthPx = worldBaseWidthPx,
    )
}

private fun baseRodHeight(rod: Rod): Float {
    return (rod.crossSectionArea * CanvasDefaults.BASE_ROD_HEIGHT_PER_AREA)
        .toFloat()
        .coerceIn(CanvasDefaults.MIN_BASE_ROD_HEIGHT, CanvasDefaults.MAX_BASE_ROD_HEIGHT)
}

private fun rodScreenHeight(rod: Rod, scale: Float): Float = baseRodHeight(rod) * scale

private fun maxAdjacentBaseRodHeight(construction: Construction, nodeIndex: Int): Float {
    var result = 0f
    if (nodeIndex - 1 in construction.rods.indices) {
        result = maxOf(result, baseRodHeight(construction.rods[nodeIndex - 1]))
    }
    if (nodeIndex in construction.rods.indices) {
        result = maxOf(result, baseRodHeight(construction.rods[nodeIndex]))
    }
    return result
}

private fun leftAddButtonCenterX(
    construction: Construction,
    viewportState: ViewportState,
    canvasWidth: Float,
    totalLength: Double,
    scale: Float,
): Float {
    val firstNodeX = viewportState.worldToScreenX(0.0, canvasWidth, totalLength)
    val firstNodeForce = construction.nodeForces.firstOrNull() ?: 0.0
    val forceClearance = if (firstNodeForce < -CanvasDefaults.FLOAT_EPSILON) {
        CanvasDefaults.BASE_NODAL_FORCE_ARROW_LEN * scale
    } else {
        0f
    }
    return firstNodeX - CanvasDefaults.BASE_ADD_BUTTON_OFFSET * scale - forceClearance
}

private fun rightAddButtonCenterX(
    construction: Construction,
    viewportState: ViewportState,
    canvasWidth: Float,
    totalLength: Double,
    scale: Float,
): Float {
    val lastNodeX = viewportState.worldToScreenX(totalLength, canvasWidth, totalLength)
    val lastNodeIdx = construction.nodeCount - 1
    val lastNodeForce = construction.nodeForces.getOrNull(lastNodeIdx) ?: 0.0
    val forceClearance = if (lastNodeForce > CanvasDefaults.FLOAT_EPSILON) {
        CanvasDefaults.BASE_NODAL_FORCE_ARROW_LEN * scale
    } else {
        0f
    }
    return lastNodeX + CanvasDefaults.BASE_ADD_BUTTON_OFFSET * scale + forceClearance
}

private fun scaledStroke(baseWidth: Float, scale: Float): Float {
    return (baseWidth * scale).coerceAtLeast(CanvasDefaults.MIN_STROKE_WIDTH)
}

private fun DrawScope.drawDotGrid(
    dotsColor: Color,
    width: Float,
    height: Float,
    panX: Float,
    panY: Float,
) {
    val step = CanvasDefaults.DOT_GRID_STEP
    val startX = ((panX % step) + step) % step
    val startY = ((panY % step) + step) % step

    var currentX = startX
    while (currentX <= width) {
        var currentY = startY
        while (currentY <= height) {
            drawCircle(
                color = dotsColor,
                radius = CanvasDefaults.DOT_GRID_RADIUS,
                center = Offset(currentX, currentY),
            )
            currentY += step
        }
        currentX += step
    }
}

private fun DrawScope.drawRodsAndDimensions(
    construction: Construction,
    viewportState: ViewportState,
    selectedRodIndex: Int?,
    overloadedRodIndices: Set<Int>,
    postprocessorResult: CalculationState.Success?,
    canvasWidth: Float,
    totalLength: Double,
    centerY: Float,
    commonDimY: Float,
    scale: Float,
    palette: CanvasPalette,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
    showLoads: Boolean = true,
) {
    val cornerRadius = CornerRadius(CanvasDefaults.BASE_ROD_CORNER_RADIUS * scale)
    val notchHalfLen = CanvasDefaults.BASE_DIMENSION_NOTCH_HALF_LEN * scale
    val dimStroke = scaledStroke(CanvasDefaults.BASE_LINE_STROKE_WIDTH, scale)
    val badgeRadius = CanvasDefaults.BASE_ROD_BADGE_RADIUS * scale

    for (rodIdx in construction.rods.indices) {
        val rod = construction.rods[rodIdx]
        val xLeft = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(rodIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val xRight = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(rodIdx + 1),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val rodWidth = (xRight - xLeft).coerceAtLeast(1f)
        val baseHeight = baseRodHeight(rod)
        val rodHeight = baseHeight * scale
        val rectTop = centerY - rodHeight / 2f
        val isSelected = selectedRodIndex == rodIdx
        val isOverloaded = rodIdx in overloadedRodIndices

        val fillColor = when {
            isOverloaded -> palette.rodOverloadFill
            isSelected -> palette.rodSelectedFill
            else -> palette.rodFill
        }
        val borderColor = when {
            isOverloaded -> palette.rodOverloadBorder
            isSelected -> palette.rodSelectedBorder
            else -> palette.rodBorder
        }

        drawRoundRect(
            color = palette.canvasBase,
            topLeft = Offset(xLeft, rectTop),
            size = Size(rodWidth, rodHeight),
            cornerRadius = cornerRadius,
        )
        drawRoundRect(
            color = fillColor,
            topLeft = Offset(xLeft, rectTop),
            size = Size(rodWidth, rodHeight),
            cornerRadius = cornerRadius,
        )
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(xLeft, rectTop),
            size = Size(rodWidth, rodHeight),
            cornerRadius = cornerRadius,
            style = Stroke(
                width = scaledStroke(
                    baseWidth = if (isSelected || isOverloaded) {
                        CanvasDefaults.BASE_ROD_SELECTED_STROKE_WIDTH
                    } else {
                        CanvasDefaults.BASE_ROD_STROKE_WIDTH
                    },
                    scale = scale,
                )
            ),
        )

        if (showLoads && abs(rod.distributedLoad) > CanvasDefaults.FLOAT_EPSILON) {
            drawDistributedLoad(
                textMeasurer = textMeasurer,
                load = rod.distributedLoad,
                xLeft = xLeft,
                xRight = xRight,
                centerY = centerY,
                rectTop = rectTop,
                rodHeight = rodHeight,
                scale = scale,
                color = palette.forceAndLoad,
                textStyle = textStyle,
            )
        }

        val centerX = (xLeft + xRight) / 2f
        if (rodWidth >= badgeRadius * 2.2f) {
            val badgeCenter = Offset(centerX, centerY)
            drawCircle(
                color = palette.canvasBase,
                radius = badgeRadius,
                center = badgeCenter,
            )
            drawCircle(
                color = palette.rodFill,
                radius = badgeRadius,
                center = badgeCenter,
            )
            drawCircle(
                color = palette.rodBorder,
                radius = badgeRadius,
                center = badgeCenter,
                style = Stroke(width = scaledStroke(CanvasDefaults.BASE_ROD_BADGE_STROKE_WIDTH, scale)),
            )

            val rodNumberText = textMeasurer.measure(
                text = "${rodIdx + 1}",
                style = textStyle.copy(color = palette.onNode),
            )
            drawText(
                textLayoutResult = rodNumberText,
                topLeft = Offset(
                    x = centerX - rodNumberText.size.width / 2f,
                    y = centerY - rodNumberText.size.height / 2f,
                ),
            )
        }

        drawLine(
            color = palette.dimension,
            start = Offset(xLeft, commonDimY),
            end = Offset(xRight, commonDimY),
            strokeWidth = dimStroke,
        )
        drawLine(
            color = palette.dimension,
            start = Offset(xLeft, commonDimY - notchHalfLen),
            end = Offset(xLeft, commonDimY + notchHalfLen),
            strokeWidth = dimStroke,
        )
        drawLine(
            color = palette.dimension,
            start = Offset(xRight, commonDimY - notchHalfLen),
            end = Offset(xRight, commonDimY + notchHalfLen),
            strokeWidth = dimStroke,
        )

        val lengthText = textMeasurer.measure(
            text = formatCanvasLabeledValue(rod.length, "L"),
            style = textStyle.copy(color = palette.dimension),
        )
        drawText(
            textLayoutResult = lengthText,
            topLeft = Offset(
                x = centerX - lengthText.size.width / 2f,
                y = commonDimY - lengthText.size.height - CanvasDefaults.BASE_DIMENSION_TEXT_GAP_Y * scale,
            ),
        )
    }
}

private fun DrawScope.drawDimensionExtensionLines(
    construction: Construction,
    viewportState: ViewportState,
    canvasWidth: Float,
    totalLength: Double,
    centerY: Float,
    commonDimY: Float,
    scale: Float,
    palette: CanvasPalette,
) {
    val dashEffect = PathEffect.dashPathEffect(
        intervals = floatArrayOf(
            (CanvasDefaults.BASE_DASH_ON * scale).coerceAtLeast(1.5f),
            (CanvasDefaults.BASE_DASH_OFF * scale).coerceAtLeast(1.5f),
        ),
        phase = 0f,
    )
    val strokeWidth = scaledStroke(CanvasDefaults.BASE_LINE_STROKE_WIDTH, scale)
    val totalNodes = construction.nodeCount

    for (nodeIdx in 0 until totalNodes) {
        val nodeX = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(nodeIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val adjacentHeight = maxAdjacentBaseRodHeight(construction, nodeIdx) * scale
        val rodBottomAtNode = centerY + adjacentHeight / 2f

        if (commonDimY > rodBottomAtNode) {
            drawLine(
                color = palette.dimension,
                start = Offset(nodeX, rodBottomAtNode),
                end = Offset(nodeX, commonDimY),
                strokeWidth = strokeWidth,
                pathEffect = dashEffect,
            )
        }
    }
}

private fun DrawScope.drawFixedSupport(
    nodeX: Float,
    centerY: Float,
    isLeftEdge: Boolean,
    isRightEdge: Boolean,
    adjacentBaseRodHeight: Float,
    scale: Float,
    hatchColor: Color,
) {
    val baseSupportHeight = maxOf(
        CanvasDefaults.BASE_SUPPORT_MIN_HEIGHT,
        adjacentBaseRodHeight + CanvasDefaults.BASE_SUPPORT_EXTRA_MARGIN,
    )
    val barHeight = baseSupportHeight * scale
    val hatchLen = CanvasDefaults.BASE_SUPPORT_HATCH_LEN * scale
    val hatchStep = (CanvasDefaults.BASE_SUPPORT_HATCH_STEP * scale).coerceAtLeast(2f)
    val hatchInset = CanvasDefaults.BASE_SUPPORT_HATCH_INSET * scale

    drawLine(
        color = hatchColor,
        start = Offset(nodeX, centerY - barHeight / 2f),
        end = Offset(nodeX, centerY + barHeight / 2f),
        strokeWidth = scaledStroke(CanvasDefaults.BASE_SUPPORT_WALL_STROKE, scale),
    )

    val directions = when {
        isLeftEdge -> listOf(-1f)
        isRightEdge -> listOf(1f)
        else -> listOf(-1f, 1f)
    }

    val hatchStroke = scaledStroke(CanvasDefaults.BASE_SUPPORT_HATCH_STROKE, scale)
    for (dir in directions) {
        var currentY = centerY - barHeight / 2f + hatchInset
        val endY = centerY + barHeight / 2f - hatchInset
        while (currentY <= endY) {
            drawLine(
                color = hatchColor,
                start = Offset(nodeX, currentY),
                end = Offset(nodeX + dir * hatchLen, currentY + dir * hatchLen),
                strokeWidth = hatchStroke,
            )
            currentY += hatchStep
        }
    }
}

private fun DrawScope.drawNodalForce(
    textMeasurer: TextMeasurer,
    force: Double,
    nodeX: Float,
    centerY: Float,
    scale: Float,
    color: Color,
    textStyle: TextStyle,
) {
    val direction = if (force > 0) 1f else -1f
    val nodeHalfSize = CanvasDefaults.BASE_NODE_SIZE * scale / 2f
    val arrowLen = CanvasDefaults.BASE_NODAL_FORCE_ARROW_LEN * scale

    val startX = nodeX + direction * nodeHalfSize
    val endX = startX + direction * arrowLen

    val tipLen = CanvasDefaults.BASE_NODAL_FORCE_TIP_LEN * scale
    val tipHalfHeight = CanvasDefaults.BASE_NODAL_FORCE_TIP_HALF_HEIGHT * scale

    drawLine(
        color = color,
        start = Offset(startX, centerY),
        end = Offset(endX - direction * (tipLen * 0.5f), centerY),
        strokeWidth = scaledStroke(CanvasDefaults.BASE_NODAL_FORCE_SHAFT_STROKE, scale),
    )

    val arrowPath = Path().apply {
        moveTo(endX, centerY)
        lineTo(endX - direction * tipLen, centerY - tipHalfHeight)
        lineTo(endX - direction * tipLen, centerY + tipHalfHeight)
        close()
    }
    drawPath(path = arrowPath, color = color)

    val text = textMeasurer.measure(formatCanvasLabeledValue(abs(force), "F"), textStyle.copy(color = color))
    drawText(
        textLayoutResult = text,
        topLeft = Offset(
            x = if (direction > 0f) startX else startX - text.size.width.toFloat(),
            y = centerY - text.size.height.toFloat() - CanvasDefaults.BASE_NODAL_FORCE_TEXT_GAP_Y * scale,
        ),
    )
}

private fun DrawScope.drawDistributedLoad(
    textMeasurer: TextMeasurer,
    load: Double,
    xLeft: Float,
    xRight: Float,
    centerY: Float,
    rectTop: Float,
    rodHeight: Float,
    scale: Float,
    color: Color,
    textStyle: TextStyle,
) {
    val direction = if (load > 0) 1f else -1f
    val rodWidth = (xRight - xLeft).coerceAtLeast(1f)

    val padX = (CanvasDefaults.BASE_Q_PAD_X * scale).coerceAtMost(rodWidth * 0.2f)
    val availableWidth = rodWidth - 2f * padX
    if (availableWidth >= 3f) {
        val targetArrowLen = CanvasDefaults.BASE_Q_ARROW_LEN * scale
        val targetGap = CanvasDefaults.BASE_Q_ARROW_GAP * scale
        val count = ((availableWidth + targetGap) / (targetArrowLen + targetGap))
            .toInt()
            .coerceIn(1, CanvasDefaults.MAX_Q_ARROWS_PER_ROW)
        val step = availableWidth / count
        val arrowLen = targetArrowLen.coerceAtMost(step * 0.8f)
        val tipLen = (CanvasDefaults.BASE_Q_TIP_LEN * scale).coerceAtMost(arrowLen * 0.5f)
        val tipWing = (CanvasDefaults.BASE_Q_TIP_WING * scale).coerceAtMost(rodHeight * 0.35f)
        val shaftStroke = scaledStroke(CanvasDefaults.BASE_Q_SHAFT_STROKE, scale)

        for (i in 0 until count) {
            val intervalCenter = (xLeft + padX) + (i + 0.5f) * step
            val arrowStartX = intervalCenter - direction * (arrowLen / 2f)
            val arrowEndX = intervalCenter + direction * (arrowLen / 2f)

            drawLine(
                color = color,
                start = Offset(arrowStartX, centerY),
                end = Offset(arrowEndX - direction * (tipLen * 0.4f), centerY),
                strokeWidth = shaftStroke,
            )

            val arrowPath = Path().apply {
                moveTo(arrowEndX, centerY)
                lineTo(arrowEndX - direction * tipLen, centerY - tipWing)
                lineTo(arrowEndX - direction * tipLen, centerY + tipWing)
                close()
            }
            drawPath(path = arrowPath, color = color)
        }
    }

    val text = textMeasurer.measure(formatCanvasLabeledValue(abs(load), "q"), textStyle.copy(color = color))
    drawText(
        textLayoutResult = text,
        topLeft = Offset(
            x = (xLeft + xRight) / 2f - text.size.width / 2f,
            y = rectTop - text.size.height - CanvasDefaults.BASE_Q_TEXT_GAP_Y * scale,
        ),
    )
}

private fun DrawScope.drawNodes(
    construction: Construction,
    viewportState: ViewportState,
    selectedNodeIndex: Int?,
    canvasWidth: Float,
    totalLength: Double,
    centerY: Float,
    scale: Float,
    palette: CanvasPalette,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
) {
    val squareSize = CanvasDefaults.BASE_NODE_SIZE * scale
    val cornerRadius = CornerRadius(CanvasDefaults.BASE_NODE_CORNER_RADIUS * scale)
    val totalNodes = construction.nodeCount

    for (nodeIdx in 0 until totalNodes) {
        val nodeX = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(nodeIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )
        val isSelected = selectedNodeIndex == nodeIdx
        val topLeft = Offset(nodeX - squareSize / 2f, centerY - squareSize / 2f)
        val nodeSize = Size(squareSize, squareSize)

        drawRoundRect(
            color = palette.canvasBase,
            topLeft = topLeft,
            size = nodeSize,
            cornerRadius = cornerRadius,
        )
        drawRoundRect(
            color = if (isSelected) palette.nodeSelectedFill else palette.nodeFill,
            topLeft = topLeft,
            size = nodeSize,
            cornerRadius = cornerRadius,
        )
        drawRoundRect(
            color = if (isSelected) palette.nodeSelectedBorder else palette.nodeBorder,
            topLeft = topLeft,
            size = nodeSize,
            cornerRadius = cornerRadius,
            style = Stroke(
                width = scaledStroke(
                    baseWidth = if (isSelected) {
                        CanvasDefaults.BASE_NODE_SELECTED_STROKE_WIDTH
                    } else {
                        CanvasDefaults.BASE_NODE_STROKE_WIDTH
                    },
                    scale = scale,
                )
            ),
        )

        val nodeNumberText = textMeasurer.measure(
            text = "${nodeIdx + 1}",
            style = textStyle.copy(
                color = if (isSelected) palette.onSelectedNode else palette.onNode
            ),
        )
        drawText(
            textLayoutResult = nodeNumberText,
            topLeft = Offset(
                x = nodeX - nodeNumberText.size.width / 2f,
                y = centerY - nodeNumberText.size.height / 2f,
            ),
        )
    }
}

private fun DrawScope.drawCenteredLabel(
    textMeasurer: TextMeasurer,
    text: String,
    centerX: Float,
    bottomY: Float,
    color: Color,
    textStyle: TextStyle,
) {
    val layout = textMeasurer.measure(text, textStyle.copy(color = color))
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(centerX - layout.size.width / 2f, bottomY - layout.size.height),
    )
}

private fun DrawScope.drawProcessorResults(
    construction: Construction,
    result: CalculationState.Success,
    viewportState: ViewportState,
    canvasWidth: Float,
    totalLength: Double,
    centerY: Float,
    maxRodHeight: Float,
    scale: Float,
    palette: CanvasPalette,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
) {
    val gap = CanvasDefaults.BASE_RESULT_ROW_GAP * scale
    val sampleHeight = textMeasurer.measure("0", textStyle).size.height.toFloat()
    val displacementBottomY = centerY - maxRodHeight / 2f - gap
    val reactionBottomY = displacementBottomY - sampleHeight - gap / 2f

    for (nodeIdx in 0 until construction.nodeCount) {
        val nodeX = viewportState.worldToScreenX(
            worldX = construction.displayNodePositionOnAxis(nodeIdx),
            canvasWidth = canvasWidth,
            totalConstructionLength = totalLength,
        )

        result.displacements.getOrNull(nodeIdx)?.let { delta ->
            drawCenteredLabel(
                textMeasurer = textMeasurer,
                text = "Δ${nodeIdx + 1} = ${formatCanvasValue(delta)}",
                centerX = nodeX,
                bottomY = displacementBottomY,
                color = palette.forceAndLoad,
                textStyle = textStyle,
            )
        }

        result.reactions[nodeIdx]?.let { reaction ->
            drawCenteredLabel(
                textMeasurer = textMeasurer,
                text = "R${nodeIdx + 1} = ${formatCanvasValue(reaction)}",
                centerX = nodeX,
                bottomY = reactionBottomY,
                color = palette.onNode,
                textStyle = textStyle,
            )
        }
    }
}

private fun DrawScope.drawAddButton(
    buttonCenterX: Float,
    centerY: Float,
    scale: Float,
    palette: CanvasPalette,
) {
    val radius = CanvasDefaults.BASE_ADD_BUTTON_RADIUS * scale
    val center = Offset(buttonCenterX, centerY)

    drawCircle(
        color = palette.canvasBase,
        radius = radius,
        center = center,
    )
    drawCircle(
        color = palette.addButtonFill,
        radius = radius,
        center = center,
    )
    drawCircle(
        color = palette.addButtonBorder,
        radius = radius,
        center = center,
        style = Stroke(width = scaledStroke(CanvasDefaults.BASE_ADD_BUTTON_BORDER_STROKE, scale)),
    )

    val plusHalfLen = CanvasDefaults.BASE_ADD_BUTTON_PLUS_HALF_LEN * scale
    val plusStroke = scaledStroke(CanvasDefaults.BASE_ADD_BUTTON_PLUS_STROKE, scale)
    drawLine(
        color = palette.addButtonIcon,
        start = Offset(buttonCenterX - plusHalfLen, centerY),
        end = Offset(buttonCenterX + plusHalfLen, centerY),
        strokeWidth = plusStroke,
    )
    drawLine(
        color = palette.addButtonIcon,
        start = Offset(buttonCenterX, centerY - plusHalfLen),
        end = Offset(buttonCenterX, centerY + plusHalfLen),
        strokeWidth = plusStroke,
    )
}

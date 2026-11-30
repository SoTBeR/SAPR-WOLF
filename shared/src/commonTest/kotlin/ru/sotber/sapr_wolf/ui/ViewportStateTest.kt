package ru.sotber.sapr_wolf.ui

import ru.sotber.sapr_wolf.model.Construction
import ru.sotber.sapr_wolf.model.Rod
import ru.sotber.sapr_wolf.ui.components.canvas.computeCanvasContentBounds
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewportStateTest {

    private val defaultPadding = ViewportFitPadding(
        top = 96f,
        bottom = 48f,
        horizontal = 48f,
    )

    @Test
    fun emptyConstructionResetsTo1to1AndMarksInitialized() {
        val viewport = ViewportState(
            initialZoom = 160f,
            initialHeightScale = 2.0f,
            initialPanX = 120f,
            initialPanY = -80f,
        )

        assertNull(Construction().computeCanvasContentBounds())

        viewport.fitToBounds(
            canvasWidth = 1280f,
            canvasHeight = 720f,
            bounds = null,
            padding = defaultPadding,
        )

        assertTrue(viewport.isInitialized)
        assertEquals(ViewportState.BASE_ZOOM, viewport.zoomX)
        assertEquals(1.0f, viewport.heightScale)
        assertEquals(0f, viewport.panX)
        assertEquals(0f, viewport.panY)
    }

    @Test
    fun wideConstructionFitsWithinHorizontalSafeBounds() {
        val construction = Construction(
            rods = List(8) { Rod.defaultRod().copy(length = 4.0, crossSectionArea = 1.0) },
            nodeForces = List(9) { 0.0 },
            fixedNodes = setOf(0, 8),
        )
        val bounds = assertNotNull(construction.computeCanvasContentBounds())
        val viewport = ViewportState()

        val canvasWidth = 1000f
        val canvasHeight = 700f
        viewport.fitToBounds(canvasWidth, canvasHeight, bounds, defaultPadding)

        val scale = viewport.scaleFactor
        val totalLength = construction.rods.sumOf { it.length }
        val leftScreenX = viewport.worldToScreenX(0.0, canvasWidth, totalLength) - bounds.leftBasePx * scale
        val rightScreenX = viewport.worldToScreenX(totalLength, canvasWidth, totalLength) + bounds.rightBasePx * scale

        assertTrue(leftScreenX >= defaultPadding.horizontal - 0.5f, "leftScreenX=$leftScreenX")
        assertTrue(rightScreenX <= canvasWidth - defaultPadding.horizontal + 0.5f, "rightScreenX=$rightScreenX")
        assertTrue(viewport.isInitialized)
    }

    @Test
    fun tallConstructionFitsWithinVerticalSafeBoundsBelowTopBar() {
        val construction = Construction(
            rods = listOf(Rod.defaultRod().copy(length = 2.0, crossSectionArea = 15.0, distributedLoad = 10.0)),
            nodeForces = listOf(0.0, 0.0),
            fixedNodes = setOf(0),
        )
        val bounds = assertNotNull(construction.computeCanvasContentBounds())
        val viewport = ViewportState()

        val canvasWidth = 1280f
        val canvasHeight = 420f
        viewport.fitToBounds(canvasWidth, canvasHeight, bounds, defaultPadding)

        val scale = viewport.scaleFactor
        val centerY = canvasHeight / 2f + viewport.panY
        val topY = centerY - bounds.topBasePx * scale
        val bottomY = centerY + bounds.bottomBasePx * scale

        assertTrue(topY >= defaultPadding.top - 0.5f, "topY=$topY should be >= ${defaultPadding.top}")
        assertTrue(
            bottomY <= canvasHeight - defaultPadding.bottom + 0.5f,
            "bottomY=$bottomY should be <= ${canvasHeight - defaultPadding.bottom}",
        )
    }

    @Test
    fun asymmetricOutwardForceCentersBoundingBoxHorizontally() {
        val construction = Construction(
            rods = listOf(Rod.defaultRod().copy(length = 3.0, crossSectionArea = 2.0)),
            nodeForces = listOf(0.0, 25.0),
            fixedNodes = setOf(0),
        )
        val bounds = assertNotNull(construction.computeCanvasContentBounds())
        val viewport = ViewportState()

        val canvasWidth = 1000f
        val canvasHeight = 700f
        viewport.fitToBounds(canvasWidth, canvasHeight, bounds, defaultPadding)

        val scale = viewport.scaleFactor
        val totalLength = construction.rods.sumOf { it.length }
        val leftScreenX = viewport.worldToScreenX(0.0, canvasWidth, totalLength) - bounds.leftBasePx * scale
        val rightScreenX = viewport.worldToScreenX(totalLength, canvasWidth, totalLength) + bounds.rightBasePx * scale
        val boxCenter = (leftScreenX + rightScreenX) / 2f

        assertTrue(abs(boxCenter - canvasWidth / 2f) < 0.5f, "boxCenter=$boxCenter, expected=${canvasWidth / 2f}")
    }

    @Test
    fun requestFitMarksViewportUninitialized() {
        val viewport = ViewportState()
        viewport.fitToBounds(
            canvasWidth = 1200f,
            canvasHeight = 700f,
            bounds = Construction.defaultDemoConstruction().computeCanvasContentBounds(),
            padding = defaultPadding,
        )
        assertTrue(viewport.isInitialized)

        viewport.requestFit()
        assertFalse(viewport.isInitialized)
    }

    @Test
    fun startNewProjectAlwaysIncrementsProjectLoadVersion() {
        val viewModel = MainViewModel()
        val initialVersion = viewModel.uiState.value.projectLoadVersion

        // Повторный сброс на ту же демо-конструкцию тоже должен запрашивать подгонку масштаба
        viewModel.startNewProject(defaultConstruction = true)
        assertEquals(initialVersion + 1, viewModel.uiState.value.projectLoadVersion)

        // Создание пустого проекта
        viewModel.startNewProject(defaultConstruction = false)
        assertEquals(initialVersion + 2, viewModel.uiState.value.projectLoadVersion)

        // Повторное создание пустого проекта
        viewModel.startNewProject(defaultConstruction = false)
        assertEquals(initialVersion + 3, viewModel.uiState.value.projectLoadVersion)
    }

    @Test
    fun autoFitRemainsActiveUntilManualInteractionAndReenablesOnRequestFit() {
        val viewport = ViewportState()
        val bounds = assertNotNull(Construction.defaultDemoConstruction().computeCanvasContentBounds())

        assertTrue(viewport.isAutoFitActive)

        // Первичная раскладка до разворачивания окна (800x600)
        viewport.fitToBounds(800f, 600f, bounds, defaultPadding)
        val initialZoom = viewport.zoomX
        assertTrue(viewport.isAutoFitActive)

        // Окно развернулось на весь экран (1920x1040) — масштаб пересчитывается больше
        viewport.fitToBounds(1920f, 1040f, bounds, defaultPadding)
        assertTrue(viewport.zoomX > initialZoom)
        assertTrue(viewport.isAutoFitActive)

        // Ручное взаимодействие отключает автоподгонку при ресайзе
        viewport.pan(10f, 0f)
        assertFalse(viewport.isAutoFitActive)

        viewport.requestFit()
        assertTrue(viewport.isAutoFitActive)

        viewport.resetTo1to1()
        assertFalse(viewport.isAutoFitActive)
    }
}

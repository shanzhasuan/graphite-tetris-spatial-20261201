package com.example.graphitetetris.p12d60101.content

import androidx.compose.ui.graphics.Color
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3

/** Local well coordinates; pitch converted uniformly from the active Volume's dp. */
internal class TetrisScene(
    private val root: Entity,
    private val p: Float,
    authored: Boolean,
    private val prototypes: Map<Shape, Entity>,
) {
    private fun material(color: Color, fade: Boolean = false) = UnlitMaterial.create(
        if (fade) BlendingMode.FADE else BlendingMode.OPAQUE,
    ).apply { setBaseColor(Color4(color.red, color.green, color.blue, 1f)) }

    private val rim = material(Color(0xFFF3E9FF))
    private val guide = material(Color(0xFF7F8198))
    private val success = material(ArcadeColors.primary, fade = true)
    private val warn = material(ArcadeColors.warning)
    private val unit = MeshResource.createBox(Vector3(1f, 1f, 1f), 0f)
    // A model binding never changes while the scene lives. In particular, don't replace a
    // ModelComponent with a shared material: releasing the old component can close that material.
    private class Tile(val root: Entity, var cell: Cell? = null)
    private val pools = Shape.entries.associateWith { mutableListOf<Tile>() }
    private val visibleCounts = IntArray(Shape.entries.size)
    private val rims = List(4) {
        group().apply {
            for (side in listOf(-1f, 1f)) {
                bar(this, rim, Vector3(0f, side * p * .370f, 0f), Vector3(p * .764f, p * .024f, p * .009f))
                bar(this, rim, Vector3(side * p * .370f, 0f, 0f), Vector3(p * .024f, p * .716f, p * .009f))
            }
            enabled = false
        }
    }
    private val ghosts = List(4) {
        group().apply {
            for (edge in listOf(-1f, 1f)) for (dash in listOf(-1f, 1f)) {
                bar(this, guide, Vector3(dash * p * .26f, edge * p * .41f, 0f), Vector3(p * .25f, p * .055f, p * .018f))
                bar(this, guide, Vector3(edge * p * .41f, dash * p * .26f, 0f), Vector3(p * .055f, p * .25f, p * .018f))
            }
            enabled = false
        }
    }
    private val stripes = List(4) { bar(root, success, Vector3.ZERO, Vector3(p * 9.875f, p * .10f, p * .02f)).apply { enabled = false } }
    private val warmEdge = group().apply {
        for (side in listOf(-1f, 1f)) {
            bar(this, warn, Vector3(0f, side * 10f * p, p * .09f), Vector3(10 * p, p * .065f, p * .028f))
            bar(this, warn, Vector3(side * 5f * p, 0f, p * .09f), Vector3(p * .065f, 20 * p, p * .028f))
        }
        enabled = false
    }
    private var prev: GameState? = null

    init {
        if (!authored) {
            val floor = material(Color(0xFF101C22))
            bar(root, floor, Vector3(0f, 0f, -p * .16f), Vector3(p * 10, p * 20, p * .32f))
        }
        // A single-pixel target at the emulator's default view. Keep the actual Editor shells/tiles beneath it.
        // This non-interactive rule overlay is inside the opening and at the same pitch as the authored grid.
        val grid = material(ArcadeColors.grid)
        for (x in 1 until Columns) bar(root, grid, Vector3((x - 5) * p, 0f, p * .021f), Vector3(p * .075f, p * 19.9f, p * .012f))
        for (y in 1 until Rows) bar(root, grid, Vector3(0f, (y - 10) * p, p * .025f), Vector3(p * 9.9f, p * .075f, p * .012f))
    }

    fun render(state: GameState) {
        val old = prev
        if (state.active != old?.active || state.board !== old?.board) {
            val assigned = IntArray(Shape.entries.size)
            state.board.forEachIndexed { i, shape ->
                if (shape != null) placeTile(shape, assigned[shape.ordinal]++, Cell(i % Columns, i / Columns))
            }
            val active = state.active
            val activeCells = active?.cells.orEmpty()
            if (active != null) activeCells.forEach { at -> placeTile(active.shape, assigned[active.shape.ordinal]++, at) }
            for (shape in Shape.entries) {
                val count = assigned[shape.ordinal]
                for (i in count until visibleCounts[shape.ordinal]) pools.getValue(shape)[i].root.enabled = false
                visibleCounts[shape.ordinal] = count
            }
            rims.forEachIndexed { i, e ->
                e.enabled = i < activeCells.size
                if (i < activeCells.size) e.place(cell(activeCells[i], p * .450f))
            }
            val ghost = state.ghost?.cells.orEmpty()
            ghosts.forEachIndexed { i, e ->
                e.enabled = i < ghost.size
                if (i < ghost.size) e.place(cell(ghost[i], p * .044f))
            }
        }
        if (state.clearTime > 0) success.setOpacity((state.clearTime / 160f).coerceIn(0f, 1f))
        if (state.clearRows != old?.clearRows) stripes.forEachIndexed { i, e ->
            e.enabled = i < state.clearRows.size
            if (i < state.clearRows.size) e.place(Vector3(0f, (9.5f - state.clearRows[i]) * p, p * .466f))
        }
        warmEdge.enabled = state.phase == Phase.Ended
        prev = state
    }

    private fun placeTile(shape: Shape, index: Int, at: Cell) {
        val pool = pools.getValue(shape)
        val tile = if (index < pool.size) pool[index] else {
            val anchor = group()
            val scale = p / .032f
            checkNotNull(anchor.components[TransformComponent::class.java]).setScaleVector(Vector3(scale, scale, scale))
            val template = prototypes.getValue(shape)
            val options = Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)
            val model = checkNotNull(template.clone(options)) { "Could not instance tile $shape" }
            check(anchor.addChild(model))
            // GLB mesh components are descendants of the imported root;
            // don't let the hidden library's effective visibility leak into clones.
            val meshNodes = enableTileHierarchy(model)
            check(meshNodes > 0) { "Tile $shape clone has no mesh nodes" }
            if (pool.isEmpty()) android.util.Log.i(GameLog, "Tile $shape clone includes $meshNodes model node(s)")
            Tile(anchor).also { pool.add(it) }
        }
        if (tile.cell != at) {
            tile.root.place(cell(at, 0f))
            tile.cell = at
        }
        if (index >= visibleCounts[shape.ordinal]) tile.root.enabled = true
    }

    private fun enableTileHierarchy(entity: Entity): Int {
        entity.enabled = true
        val local = if (entity.components[ModelComponent::class.java] != null) 1 else 0
        return local + entity.getChildren().sumOf(::enableTileHierarchy)
    }

    private fun cell(at: Cell, z: Float) = Vector3((at.x - 4.5f) * p, (9.5f - at.y) * p, z)
    private fun group() = Entity().also { root.addChild(it) }
    private fun bar(owner: Entity, color: UnlitMaterial, at: Vector3, size: Vector3) = Entity().apply {
        components.set(ModelComponent(unit, color))
        components[TransformComponent::class.java]?.setScaleVector(size)
        place(at)
        owner.addChild(this)
    }
}

internal fun Entity.place(at: Vector3) { components[TransformComponent::class.java]?.setPosition(at) }

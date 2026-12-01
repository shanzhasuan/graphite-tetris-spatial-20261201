package com.example.graphitetetris.p12d60101.content

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.AccessibilityComponent
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.AssetBundle
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.content.setAccessibilityActions
import kotlinx.coroutines.CancellationException
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import java.io.File
import kotlin.random.Random

internal const val GameLog = "GraphiteTetris"
private const val ArcadeScale = 1.5f

@Composable
fun HomeVolume() {
    val context = LocalContext.current
    val session = remember(context) { GameSession(context) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) session.act(Action.Pause)
    }
    LaunchedEffect(session.state.phase) {
        if (session.state.phase == Phase.Playing && session.fixture == null) {
            var last = withFrameMillis { it }
            while (session.state.phase == Phase.Playing) {
                withFrameMillis { now ->
                    session.tick((now - last).coerceIn(0L, 64L))
                    last = now
                }
            }
        }
    }
    val converter = LocalPhysicalLengthConverter.current
    fun meters(dp: Int) = converter.dpToLength(dp.dp, LengthUnit.Meters)
    val pitch = meters(27)
    // Local origin = centered bounded SpatialView, +X right, +Y up, +Z toward viewer.
    val wellX = -meters(177)
    val panelX = meters(172)
    val panelDepth = pitch * .125f
    val panelSize = panelSize(320.dp, 574.dp)
    val owner = remember { arrayOfNulls<Entity>(1) }
    val renderer = remember { arrayOfNulls<TetrisScene>(1) }
    val bundle = remember { arrayOfNulls<AssetBundle>(1) }
    DisposableEffect(Unit) {
        onDispose {
            renderer[0] = null
            owner[0]?.destroy(); owner[0] = null
            bundle[0]?.close(); bundle[0] = null
        }
    }
    val frame = session.state
    SpatialView(
        modifier = Modifier.size((744 * ArcadeScale).dp, (654 * ArcadeScale).dp),
        attachments = {
            AttachmentPanel(id = "game-panel", size = panelSize, alignment = AttachmentPanelComponent.Alignment.CENTER) {
                PicoTheme {
                    SessionWindowEvents(session.state.phase, onDeactivate = { session.act(Action.Pause) },
                        onCancelAbandon = { session.act(Action.CancelAbandon) })
                    GamePanel(session.state, session::act)
                }
            }
        },
        initial = { content, attachments ->
            val root = Entity().apply { setName("GraphiteArcade") }
            // Scale the common parent so the board, console and hit targets stay aligned.
            checkNotNull(root.components[TransformComponent::class.java])
                .setScaleVector(Vector3(ArcadeScale, ArcadeScale, ArcadeScale))
            Log.i(GameLog, "arcade display scale=$ArcadeScale bounds=1116x981x180dp")
            owner[0] = root
            content.addEntity(root)
            val well = Entity().apply { setName("WellBoardOrigin") }
            root.addChild(well)
            well.place(Vector3(wellX, 0f, 0f))
            attachments.entity("game-panel")?.let { panel ->
                root.addChild(panel)
                panel.place(Vector3(panelX, 0f, panelDepth))
                panel.components.set(AccessibilityComponent(label = "本局信息与操作", value = "控制台").apply {
                    isAccessibilityElement = true
                })
                content.setAccessibilityActions(panel, "tetris.console") {}
            } ?: Log.e(GameLog, "game-panel attachment not resolved")
            var pendingScene: Entity? = null
            val authored = try {
                val loadedBundle = AssetBundle.load("asset://graphite-d2.bundle").also { bundle[0] = it }
                val loaded = loadedBundle.loadModelSuspend("Scenes/D2Board").also { pendingScene = it }
                val scope = checkNotNull(loaded.getChildren().singleOrNull()) {
                    "Unverified Editor scope: ${loaded.getChildren().map { it.getName() }}"
                }
                val topNames = scope.getChildren().map { it.getName() }.sorted()
                check(topNames == listOf("SoftKey", "WellOrigin")) { "Unverified Editor roots: $topNames" }
                val geometry = scope.namedChild("WellOrigin").namedChild("Geometry")
                geometry.namedChild("Shell")
                geometry.namedChild("Grid_10x20")
                geometry.namedChild("ThreeLowLightInlays")
                val scale = pitch / .032f
                checkNotNull(loaded.components[TransformComponent::class.java]).setScaleVector(Vector3(scale, scale, scale))
                check(well.addChild(loaded)) { "Could not attach authored scene" }
                pendingScene = null
                Log.i(GameLog, "Editor scene attached key=Scenes/D2Board roots=$topNames scale=$scale")
                true
            } catch (e: CancellationException) {
                pendingScene?.destroy()
                throw e
            } catch (e: Exception) {
                pendingScene?.destroy()
                bundle[0]?.close(); bundle[0] = null
                Log.e(GameLog, "Editor well unavailable; showing test grid", e)
                false
            }
            // Keep the source bindings alive in a hidden scene-owned branch. Visible cells
            // are clones; changing a piece never swaps its material on a live ModelComponent.
            val tileLibrary = Entity().apply { setName("TileLibrary"); enabled = false }
            check(root.addChild(tileLibrary))
            val tilePrototypes = Shape.entries.associateWith { shape ->
                Entity.loadSuspend("asset://D2Tile${shape.name}.glb").also { model ->
                    if (!tileLibrary.addChild(model)) {
                        model.destroy()
                        error("Could not retain tile ${shape.name}")
                    }
                }
            }
            renderer[0] = TetrisScene(well, pitch, authored, tilePrototypes).apply { render(session.state) }
            Log.i(GameLog, "Authored tile models ready: ${tilePrototypes.keys}")
            Log.i(GameLog, "scene ready pitch=$pitch panel=$panelX fixture=${session.fixture} focused=$windowFocused " +
                "phase=${session.state.phase} score=${session.state.score} best=${session.state.best}")
        },
        update = { _, _ -> renderer[0]?.render(frame) },
    )
}

private fun Entity.namedChild(name: String): Entity = checkNotNull(getChildren().singleOrNull { it.getName() == name }) {
    "Expected exactly one '$name' under '${getName()}'"
}

private class GameSession(context: Context) {
    private val local = context.applicationContext
    // No exported debug endpoint; only the shell's run-as identity can write this private file.
    val fixture = if (local.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
        File(local.filesDir, "tetris-fixture").let { flag ->
            runCatching { if (flag.isFile) flag.readText().trim().takeIf { it in setOf("clear", "topout", "record") } else null }
                .getOrNull()
        }
    } else null
    private val store = when (fixture) {
        null -> ScoreFile(File(local.filesDir, "tetris-record")) {
            local.getSharedPreferences("records", Context.MODE_PRIVATE).getLong("best", 0L)
        }
        "record" -> ScoreFile(File(local.filesDir, "tetris-record-fixture"))
        else -> null
    }
    private val game = TetrisGame(store?.read() ?: 0, saveBest = { value ->
        store?.save(value) ?: true
    }, random = if (fixture != null) Random(19) else Random.Default)
    var state by mutableStateOf(game.state); private set
    private var observedGravity = false
    private var observedLock = false

    fun act(action: Action) {
        val old = game.state
        game.act(action)
        if ((old.phase == Phase.Ready || old.phase == Phase.Ended) && game.state.phase == Phase.Playing) {
            observedGravity = false
            observedLock = false
        }
        if (fixture != null && action == Action.Start && old.phase == Phase.Ready && game.state.phase == Phase.Playing) {
            val initial = observationBoard(if (fixture == "record") "clear" else fixture)
            game.fixture(if (fixture == "record") initial.copy(best = old.best) else initial)
        }
        // The explicit test clock steps the existing lock countdown, never setting the result.
        if (fixture != null && action == Action.Down && old.phase == Phase.Playing) game.advance(350)
        state = game.state
        if (old != state) trace(action.name)
    }

    fun tick(ms: Long) {
        val old = game.state
        game.advance(ms)
        state = game.state
        when {
            old.phase != state.phase || old.lines != state.lines -> trace("clock")
            !observedLock && old.board !== state.board -> { observedLock = true; trace("first-lock") }
            !observedGravity && old.active != state.active -> { observedGravity = true; trace("first-gravity") }
        }
    }

    private fun trace(event: String) {
        Log.i(GameLog, "event=$event phase=${state.phase} score=${state.score} best=${state.best} lines=${state.lines} " +
            "level=${state.level} active=${state.active?.shape}:${state.active?.x},${state.active?.y} next=${state.next} " +
            "occupied=${state.board.count { it != null }} board=${state.board.joinToString("") { it?.name ?: "." }}")
    }
}

internal fun observationBoard(kind: String): GameState {
    val board = MutableList<Shape?>(Columns * Rows) { null }
    if (kind == "topout") {
        board[4] = Shape.Z
    } else {
        val row = (Rows - 1) * Columns
        for (x in 0 until Columns) if (x !in 3..6) board[row + x] = Shape.J
        board[row - Columns] = Shape.O
        board[row - Columns + 1] = Shape.O
        board[row - 2] = Shape.L
        board[row - 1] = Shape.L
    }
    return GameState(phase = Phase.Playing, board = board, active = Piece(Shape.I, 3, Rows - 3), next = Shape.O,
        lines = if (kind == "clear") 9 else 0, score = if (kind == "clear") 900 else 0, best = if (kind == "clear") 900 else 0)
}

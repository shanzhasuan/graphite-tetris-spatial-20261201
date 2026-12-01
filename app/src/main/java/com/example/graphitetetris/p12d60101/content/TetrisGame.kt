package com.example.graphitetetris.p12d60101.content

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

internal const val Columns = 10
internal const val Rows = 20
internal data class Cell(val x: Int, val y: Int)
internal enum class Shape(val size: Int, vararg val rows: String) {
    I(4, "....", "IIII"), O(2, "OO", "OO"), T(3, ".T.", "TTT"),
    S(3, ".SS", "SS."), Z(3, "ZZ.", ".ZZ"), J(3, "J..", "JJJ"), L(3, "..L", "LLL");

    val cells = rows.flatMapIndexed { y, row -> row.mapIndexedNotNull { x, c -> if (c != '.') Cell(x, y) else null } }
}

internal data class Piece(val shape: Shape, val x: Int = if (shape == Shape.O) 4 else 3, val y: Int = 0, val turns: Int = 0) {
    val cells: List<Cell> get() = shape.cells.map { source ->
        var c = source
        repeat(if (shape == Shape.O) 0 else turns) { c = Cell(shape.size - 1 - c.y, c.x) }
        Cell(c.x + x, c.y + y)
    }
}

internal class Bag(private val random: Random = Random.Default) {
    private val pieces = ArrayDeque<Shape>()
    fun next(): Shape {
        if (pieces.isEmpty()) pieces.addAll(Shape.entries.shuffled(random))
        return pieces.removeFirst()
    }
}

internal enum class Phase { Ready, Playing, Paused, Confirm, Ended }
internal enum class Action { Start, Left, Right, Down, Rotate, Pause, Resume, Abandon, CancelAbandon, ConfirmAbandon, Retry }
internal data class GameState(
    val phase: Phase = Phase.Ready,
    val board: List<Shape?> = List(Columns * Rows) { null },
    val active: Piece? = null,
    val next: Shape? = null,
    val score: Long = 0,
    val best: Long = 0,
    val lines: Int = 0,
    val record: Boolean = false,
    val saveFailed: Boolean = false,
    val clearRows: List<Int> = emptyList(),
    val clearTime: Long = 0,
) {
    val level get() = lines / 10 + 1
    val gravity get() = (900 * 0.85.pow(level - 1)).roundToLong().coerceAtLeast(120)
    fun fits(piece: Piece) = piece.cells.all { it.x in 0 until Columns && it.y in 0 until Rows && board[it.y * Columns + it.x] == null }
    val ghost: Piece? get() {
        var p = active ?: return null
        while (fits(p.copy(y = p.y + 1))) p = p.copy(y = p.y + 1)
        return p.takeUnless { it == active }
    }
}

/** One monotonic clock, advanced only while the session is in play. */
internal class TetrisGame(
    best: Long = 0,
    private val saveBest: (Long) -> Boolean = { true },
    private val random: Random = Random.Default,
) {
    var state = GameState(best = best.coerceAtLeast(0)); private set
    private var bag = Bag(random)
    private var gravity = 0L
    private var lock: Long? = null

    fun act(action: Action) {
        when (state.phase) {
            Phase.Ready -> if (action == Action.Start) start()
            Phase.Ended -> if (action == Action.Retry) start()
            Phase.Paused -> when (action) {
                Action.Resume -> { gravity = state.gravity; state = state.copy(phase = Phase.Playing) }
                Action.Abandon -> state = state.copy(phase = Phase.Confirm)
                else -> Unit
            }
            Phase.Confirm -> when (action) {
                Action.CancelAbandon -> state = state.copy(phase = Phase.Paused)
                Action.ConfirmAbandon -> state = GameState(best = state.best)
                else -> Unit
            }
            Phase.Playing -> {
                val p = checkNotNull(state.active)
                when (action) {
                    Action.Pause -> state = state.copy(phase = Phase.Paused)
                    Action.Left -> move(p.copy(x = p.x - 1))
                    Action.Right -> move(p.copy(x = p.x + 1))
                    Action.Down -> { move(p.copy(y = p.y + 1)); gravity = state.gravity }
                    Action.Rotate -> if (p.shape != Shape.O) {
                        val rotated = p.copy(turns = (p.turns + 1) % 4)
                        listOf(Cell(0, 0), Cell(-1, 0), Cell(1, 0), Cell(-2, 0), Cell(2, 0), Cell(0, -1))
                            .asSequence().map { rotated.copy(x = p.x + it.x, y = p.y + it.y) }
                            .firstOrNull(state::fits)?.let(::move)
                    }
                    else -> Unit
                }
            }
        }
    }

    fun advance(elapsed: Long) {
        var remaining = elapsed.coerceAtLeast(0)
        while (remaining > 0 && state.phase == Phase.Playing) {
            val pendingLock = lock
            val step = minOf(remaining, gravity, pendingLock ?: Long.MAX_VALUE)
            remaining -= step
            gravity -= step
            lock = pendingLock?.minus(step)
            if (state.clearTime > 0) {
                val time = (state.clearTime - step).coerceAtLeast(0)
                state = state.copy(clearTime = time, clearRows = if (time == 0L) emptyList() else state.clearRows)
            }
            if (lock == 0L) settle()
            else if (gravity == 0L) {
                val p = checkNotNull(state.active)
                move(p.copy(y = p.y + 1))
                gravity = state.gravity
            }
        }
    }

    /** In-memory observation only; the debug caller owns time and supplies a non-persistent store. */
    fun fixture(start: GameState) {
        require(start.phase == Phase.Playing && start.next != null && start.active?.let(start::fits) == true)
        state = start
        gravity = state.gravity
        lock = null
        contact()
    }

    private fun start() {
        bag = Bag(random)
        state = GameState(phase = Phase.Playing, active = Piece(bag.next()), next = bag.next(), best = state.best)
        gravity = state.gravity
        lock = null
        contact()
    }

    private fun move(candidate: Piece) {
        if (state.fits(candidate)) state = state.copy(active = candidate)
        contact()
    }

    private fun contact() {
        val p = state.active ?: return
        lock = if (state.fits(p.copy(y = p.y + 1))) null else lock ?: 350L
    }

    private fun settle() {
        val p = checkNotNull(state.active)
        val board = state.board.toMutableList()
        p.cells.forEach { board[it.y * Columns + it.x] = p.shape }
        val rows = board.chunked(Columns)
        val full = rows.indices.filter { y -> rows[y].all { it != null } }
        val score = state.score + intArrayOf(0, 100, 300, 500, 800)[full.size].toLong() * state.level
        val newRecord = score > state.best
        val saved = newRecord && saveBest(score)
        val incoming = Piece(checkNotNull(state.next))
        state = state.copy(
            board = List(full.size * Columns) { null } + rows.filterIndexed { y, _ -> y !in full }.flatten(),
            score = score, lines = state.lines + full.size, best = if (saved) score else state.best,
            record = state.record || saved, saveFailed = newRecord && !saved,
            clearRows = if (full.isEmpty()) state.clearRows else full,
            clearTime = if (full.isEmpty()) state.clearTime else 160,
        )
        lock = null
        gravity = state.gravity
        if (state.fits(incoming)) {
            state = state.copy(active = incoming, next = bag.next())
            contact()
        } else state = state.copy(phase = Phase.Ended, active = null, next = null, clearRows = emptyList(), clearTime = 0)
    }
}

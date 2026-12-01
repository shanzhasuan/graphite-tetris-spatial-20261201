package com.example.graphitetetris.p12d60101

import com.example.graphitetetris.p12d60101.content.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class TetrisGameTest {
    @Test fun eachBagContainsExactlySevenPieces() {
        val bag = Bag(Random(53))
        repeat(20) { assertEquals(Shape.entries.toSet(), List(7) { bag.next() }.toSet()) }
    }

    @Test fun firstGravityStepAndBoardBoundaries() {
        val game = TetrisGame(random = Random(5))
        game.act(Action.Start)
        val first = game.state.active!!
        game.advance(899)
        assertEquals(first, game.state.active)
        game.advance(1)
        assertEquals(first.y + 1, game.state.active?.y)
        repeat(10) { game.act(Action.Left) }
        assertEquals(0, game.state.active!!.cells.minOf { it.x })
        val wall = game.state.active
        game.act(Action.Left)
        assertEquals(wall, game.state.active)
    }

    @Test fun horizontalIKicksLeftFromRightWall() {
        val game = TetrisGame()
        game.fixture(GameState(phase = Phase.Playing, active = Piece(Shape.I, 7, 6, 1), next = Shape.O))
        game.act(Action.Rotate)
        assertEquals(Piece(Shape.I, 6, 6, 2), game.state.active)
    }

    @Test fun downClearsTheTenthLineAtOldLevelAndPromotesPreview() {
        val writes = mutableListOf<Long>()
        val game = TetrisGame(saveBest = { writes.add(it) }, random = Random(19))
        game.fixture(observationBoard("clear"))
        game.act(Action.Down)
        game.advance(349)
        assertEquals(9, game.state.lines)
        game.advance(1)
        with(game.state) {
            assertEquals(10, lines)
            assertEquals(1000L, score)
            assertEquals(2, level)
            assertEquals(765L, gravity)
            assertEquals(listOf(19), clearRows)
            assertEquals(Piece(Shape.O), active)
            assertNotNull(next)
            assertEquals(4, board.count { it != null })
            assertNotNull(board[190]); assertNull(board[180])
        }
        assertEquals(listOf(1000L), writes)
        game.advance(160)
        assertTrue(game.state.clearRows.isEmpty())
    }

    @Test fun fourLinesAreSettledTogetherAndScoredAtPreviousLevel() {
        val board = List(200) { i -> if (i >= 160 && i % 10 != 5) Shape.T else null }
        val game = TetrisGame()
        game.fixture(GameState(phase = Phase.Playing, board = board, active = Piece(Shape.I, 3, 16, 1), next = Shape.O, lines = 18))
        game.advance(350)
        assertEquals(1600L, game.state.score)
        assertEquals(22, game.state.lines)
        assertEquals(3, game.state.level)
        assertTrue(game.state.board.all { it == null })
    }

    @Test fun cancelStaysPausedAndResumePreservesRemainingLockDelay() {
        val game = TetrisGame()
        game.fixture(observationBoard("clear"))
        game.act(Action.Down)
        game.advance(120)
        game.act(Action.Pause)
        val paused = game.state
        game.act(Action.Abandon)
        game.advance(9000)
        game.act(Action.CancelAbandon)
        assertEquals(paused, game.state)
        game.act(Action.Resume)
        game.advance(229)
        assertEquals(paused.board, game.state.board)
        game.advance(1)
        assertEquals(10, game.state.lines)
    }

    @Test fun leavingSupportRestartsLockButGroundedMovesDoNot() {
        val board = List<Shape?>(200) { if (it == 194) Shape.J else null }
        val game = TetrisGame()
        game.fixture(GameState(phase = Phase.Playing, board = board, active = Piece(Shape.O, 4, 17), next = Shape.O))
        game.advance(300)
        game.act(Action.Right)
        game.advance(100)
        assertEquals(1, game.state.board.count { it != null })
        game.act(Action.Left)
        game.advance(300)
        game.act(Action.Left) // Still resting over column four.
        game.advance(50)
        assertEquals(5, game.state.board.count { it != null })
    }

    @Test fun spawnBlockedStopsAndRetryDoesNotRetainBoardOrTimer() {
        val game = TetrisGame(3200, random = Random(7))
        game.fixture(observationBoard("topout").copy(best = 3200))
        game.act(Action.Down)
        game.advance(350)
        assertEquals(Phase.Ended, game.state.phase)
        assertNull(game.state.active); assertNull(game.state.next)
        val result = game.state
        game.act(Action.Right)
        game.advance(9000)
        assertEquals(result, game.state)
        game.act(Action.Retry)
        assertEquals(Phase.Playing, game.state.phase)
        assertTrue(game.state.board.all { it == null })
        assertEquals(3200L, game.state.best)
        val born = game.state.active
        game.advance(899)
        assertEquals(born, game.state.active)
    }

    @Test fun failedWriteDoesNotClaimRecordAndAbandonPreservesPriorBest() {
        val game = TetrisGame(saveBest = { false })
        game.fixture(observationBoard("clear"))
        game.act(Action.Down)
        game.advance(350)
        assertEquals(900L, game.state.best)
        assertTrue(game.state.saveFailed)
        assertFalse(game.state.record)
        game.act(Action.Pause)
        game.act(Action.Abandon)
        game.act(Action.ConfirmAbandon)
        assertEquals(GameState(best = 900), game.state)
    }
}

import scala.util.Random

class HistoryTest extends munit.FunSuite:

  test("undo and redo step back and forth through states"):
    val h = History(1).push(2).push(3)
    assertEquals(h.undo.present, 2)
    assertEquals(h.undo.undo.present, 1)
    assertEquals(h.undo.undo.redo.present, 2)
    assertEquals(h.undo.undo.redo.redo, h)

  test("undo and redo do nothing at the ends"):
    val h = History(1).push(2)
    assertEquals(h.redo, h)
    assertEquals(h.undo.undo, h.undo)
    assert(!History(1).canUndo)
    assert(!h.canRedo)
    assert(h.undo.canRedo)

  test("pushing after undo discards what could be redone"):
    val h = History(1).push(2).push(3).undo.push(4)
    assertEquals(h.present, 4)
    assert(!h.canRedo)
    assertEquals(h.undo.present, 2)

  test("pushing the current state again changes nothing"):
    val h = History(1).push(2).undo
    assertEquals(h.push(1), h) // keeps the redo
    assertEquals(History(1).push(1), History(1))

  // The same scenarios with games, as the UI uses them.
  private val first  = Game(Board.scrambled(clicks = 6, rng = Random(1)))
  private val second = Game.scrambled(3, 3, Random(2))

  test("undo goes back across a new game, a size change and a restart"):
    val played    = first.click(Pos(0, 0)).click(Pos(2, 2))
    val h         = History(first).push(first.click(Pos(0, 0))).push(played)
    val newGame   = h.push(second)                        // New, or a different size
    val clicked   = newGame.push(second.click(Pos(1, 1)))
    val restarted = clicked.push(second.click(Pos(1, 1)).restart)

    assertEquals(restarted.present, second)
    assertEquals(restarted.undo.present, second.click(Pos(1, 1))) // undo the restart
    assertEquals(restarted.undo.undo.present, second)             // undo the click
    assertEquals(restarted.undo.undo.undo.present, played)        // back to the previous game
    assertEquals(restarted.undo.undo.undo.undo.undo.present, first)
    val redone = restarted.undo.undo.undo.undo.undo.redo.redo.redo
    assertEquals((redone.past, redone.present), (newGame.past, newGame.present))
    assert(redone.canRedo) // the click and the restart can still be redone

  test("a click on a won game, or restarting an untouched game, adds no step"):
    val won = Game(Board.filled().click(Pos(1, 1))).click(Pos(1, 1))
    val h   = History(won)
    assertEquals(h.push(won.click(Pos(0, 0))), h)
    assertEquals(History(first).push(first.restart), History(first))

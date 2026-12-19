import scala.util.Random

class BoardTest extends munit.FunSuite:

  private def flippedCount(before: Board, after: Board): Int =
    before.positions.count(p => before(p) != after(p))

  private def flippedPositions(before: Board, after: Board): Set[Pos] =
    before.positions.filter(p => before(p) != after(p)).toSet

  test("an interior click flips the cell and its 4 neighbours"):
    val b = Board.filled()
    val p = Pos(2, 2)
    assertEquals(
      flippedPositions(b, b.click(p)),
      Set(p, Pos(1, 2), Pos(3, 2), Pos(2, 1), Pos(2, 3))
    )

  test("an edge click flips 4 cells"):
    val b = Board.filled()
    assertEquals(flippedCount(b, b.click(Pos(0, 2))), 4)
    assertEquals(flippedCount(b, b.click(Pos(2, 4))), 4)

  test("a corner click flips 3 cells"):
    val b = Board.filled()
    for p <- List(Pos(0, 0), Pos(0, 4), Pos(4, 0), Pos(4, 4)) do
      assertEquals(flippedCount(b, b.click(p)), 3, s"corner $p")

  test("clicking the same cell twice restores the board"):
    val b = Board.scrambled(clicks = 6, rng = Random(1))
    for p <- b.positions do assertEquals(b.click(p).click(p), b)

  test("a filled board is solved, whatever the colour"):
    assert(Board.filled().isSolved)
    assert(Board.filled(cell = Cell.Black).isSolved)
    assert(!Board.filled().click(Pos(0, 0)).isSolved)

  test("a scrambled board is unsolved, and replaying its clicks solves it"):
    for seed <- 0 until 50 do
      val clicks = Board.scrambleClicks(clicks = 8, rng = Random(seed))
      val b      = Board.scrambled(clicks = 8, rng = Random(seed))
      assertEquals(b, Board.filled().clickAll(clicks), s"seed $seed")
      assert(!b.isSolved, s"seed $seed")
      assert(b.clickAll(clicks).isSolved, s"seed $seed")

  test("scrambling rejects impossible click counts"):
    intercept[IllegalArgumentException](Board.scrambled(clicks = 0, rng = Random(0)))
    intercept[IllegalArgumentException](Board.scrambled(clicks = 26, rng = Random(0)))
    // Clicking all 4 cells of a 2x2 board flips each cell 3 times: always solved.
    intercept[IllegalArgumentException](Board.scrambled(2, 2, clicks = 4, rng = Random(0)))

  test("boards must be at least 2x2"):
    assertEquals(Board.filled(2, 2).positions.size, 4)
    for (w, h) <- List((1, 1), (1, 5), (5, 1), (0, 3)) do
      intercept[IllegalArgumentException](Board.filled(w, h))

  test("a non-square board keeps rows and columns straight"):
    val b = Board.filled(width = 7, height = 3)
    assertEquals(b.positions.size, 21)
    assert(b.contains(Pos(2, 6)))
    assert(!b.contains(Pos(3, 0)))
    assert(!b.contains(Pos(0, 7)))
    assertEquals(
      flippedPositions(b, b.click(Pos(2, 6))),
      Set(Pos(2, 6), Pos(1, 6), Pos(2, 5))
    )
    assertEquals(
      flippedPositions(b, b.click(Pos(1, 3))),
      Set(Pos(1, 3), Pos(0, 3), Pos(2, 3), Pos(1, 2), Pos(1, 4))
    )

  test("clicking outside the board is rejected"):
    intercept[IllegalArgumentException](Board.filled().click(Pos(5, 0)))

  test("a game counts moves and ignores clicks once won"):
    val start = Game(Board.filled().click(Pos(1, 1)))
    val moved = start.click(Pos(3, 3))
    assertEquals(moved.moves, 1)
    assert(!moved.isWon)
    val won = moved.click(Pos(3, 3)).click(Pos(1, 1))
    assert(won.isWon)
    assertEquals(won.moves, 3)
    assertEquals(won.click(Pos(0, 0)), won)

  test("undo takes back clicks one at a time"):
    val start = Game(Board.scrambled(clicks = 6, rng = Random(3)))
    val played = start.click(Pos(0, 0)).click(Pos(2, 3)).click(Pos(4, 1))
    assertEquals(played.moves, 3)
    val once = played.undo
    assertEquals(once.moves, 2)
    assertEquals(once.board, start.click(Pos(0, 0)).click(Pos(2, 3)).board)
    assertEquals(once.undo.undo.board, start.board)
    assertEquals(once.undo.undo.moves, 0)

  test("undo with no moves does nothing"):
    val g = Game(Board.scrambled(clicks = 6, rng = Random(4)))
    assertEquals(g.undo, g)

  test("undo after winning reopens the game"):
    val won = Game(Board.filled().click(Pos(1, 1))).click(Pos(1, 1))
    assert(won.isWon)
    val reopened = won.undo
    assert(!reopened.isWon)
    assertEquals(reopened.moves, 0)

  test("restart returns to the starting board with no moves"):
    val start = Game(Board.scrambled(clicks = 6, rng = Random(5)))
    val played = start.click(Pos(1, 1)).click(Pos(3, 2))
    assertEquals(played.restart, start)

  test("every menu size can start a scrambled game"):
    for size <- Sizes; seed <- 0 until 20 do
      val g = Game.scrambled(size, size, Random(seed))
      assertEquals((g.board.width, g.board.height), (size, size))
      assert(!g.isWon, s"${size}x$size seed $seed")
      assertEquals(g.moves, 0)

  test("redo re-applies undone clicks in order"):
    val start  = Game(Board.scrambled(clicks = 6, rng = Random(6)))
    val played = start.click(Pos(0, 0)).click(Pos(2, 3)).click(Pos(4, 1))
    val back   = played.undo.undo
    assertEquals(back.moves, 1)
    assertEquals(back.redo.board, start.click(Pos(0, 0)).click(Pos(2, 3)).board)
    assertEquals(back.redo.redo, played)

  test("redo with nothing undone does nothing"):
    val g = Game(Board.scrambled(clicks = 6, rng = Random(7))).click(Pos(1, 1))
    assertEquals(g.redo, g)

  test("a new click discards what could be redone"):
    val g = Game(Board.scrambled(clicks = 6, rng = Random(8)))
      .click(Pos(0, 0)).click(Pos(1, 1)).undo.click(Pos(3, 3))
    assertEquals(g.redo, g)
    assertEquals(g.moves, 2)

  test("redo can re-win an undone win"):
    val won = Game(Board.filled().click(Pos(1, 1))).click(Pos(1, 1))
    assert(won.undo.redo.isWon)
    assertEquals(won.undo.redo, won)

  test("restart clears what could be redone"):
    val g = Game(Board.scrambled(clicks = 6, rng = Random(9))).click(Pos(2, 2)).undo.restart
    assertEquals(g.redo, g)

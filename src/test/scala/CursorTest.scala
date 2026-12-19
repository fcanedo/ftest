class CursorTest extends munit.FunSuite:
  private val board = Board.filled(5, 5)

  test("hidden until the first arrow key, which shows it top left"):
    assertEquals(Cursor().selected, None)
    for d <- Direction.values do
      assertEquals(Cursor().move(d, board).selected, Some(Pos(0, 0)), s"first move $d")

  test("arrow keys move one cell"):
    val c = Cursor(Some(Pos(2, 2)))
    assertEquals(c.move(Direction.Up, board).selected, Some(Pos(1, 2)))
    assertEquals(c.move(Direction.Down, board).selected, Some(Pos(3, 2)))
    assertEquals(c.move(Direction.Left, board).selected, Some(Pos(2, 1)))
    assertEquals(c.move(Direction.Right, board).selected, Some(Pos(2, 3)))

  test("moves stop at the edges"):
    val topLeft = Cursor(Some(Pos(0, 0)))
    assertEquals(topLeft.move(Direction.Up, board), topLeft)
    assertEquals(topLeft.move(Direction.Left, board), topLeft)
    val bottomRight = Cursor(Some(Pos(4, 4)))
    assertEquals(bottomRight.move(Direction.Down, board), bottomRight)
    assertEquals(bottomRight.move(Direction.Right, board), bottomRight)

  test("hiding and showing again starts top left"):
    val c = Cursor(Some(Pos(3, 3))).hide
    assertEquals(c.selected, None)
    assertEquals(c.move(Direction.Down, board).selected, Some(Pos(0, 0)))

  test("fit keeps the selection on a smaller board and leaves a hidden cursor hidden"):
    assertEquals(Cursor(Some(Pos(4, 1))).fit(Board.filled(3, 3)).selected, Some(Pos(2, 1)))
    assertEquals(Cursor(Some(Pos(1, 1))).fit(Board.filled(3, 3)).selected, Some(Pos(1, 1)))
    assertEquals(Cursor().fit(Board.filled(3, 3)).selected, None)

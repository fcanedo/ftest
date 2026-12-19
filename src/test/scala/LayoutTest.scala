import java.awt.Rectangle

class LayoutTest extends munit.FunSuite:

  // 5x5 board in a 500x400 area at (20, 20): cells are 80px, grid is centred horizontally.
  private val l = Layout(5, 5, Rectangle(20, 20, 500, 400))

  test("cells are square, as large as fit, and the grid is centred"):
    assertEquals(l.cellSize, 80)
    assertEquals((l.originX, l.originY), (20 + 50, 20))
    assertEquals(l.cellRect(Pos(0, 0)), Rectangle(70, 20, 80, 80))
    assertEquals(l.cellRect(Pos(4, 4)), Rectangle(70 + 320, 20 + 320, 80, 80))

  test("a pixel maps to the cell drawn there"):
    for p <- Board.filled().positions do
      val r = l.cellRect(p)
      assertEquals(l.cellAt(r.x, r.y), Some(p))
      assertEquals(l.cellAt(r.x + r.width - 1, r.y + r.height - 1), Some(p))

  test("pixels outside the grid map to no cell"):
    assertEquals(l.cellAt(69, 100), None)  // left of the grid
    assertEquals(l.cellAt(470, 100), None) // right of the grid
    assertEquals(l.cellAt(100, 19), None)  // above
    assertEquals(l.cellAt(100, 420), None) // below

  test("non-square boards use rows and columns correctly"):
    val wide = Layout(7, 3, Rectangle(0, 0, 700, 600))
    // 3 rows of 100px, centred vertically in 600px: the grid spans y = 150..449.
    assertEquals(wide.cellSize, 100)
    assertEquals(wide.originY, 150)
    assertEquals(wide.cellAt(650, 400), Some(Pos(2, 6)))
    assertEquals(wide.cellAt(650, 450), None)
    assertEquals(wide.cellAt(650, 149), None)

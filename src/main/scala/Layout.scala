import java.awt.Rectangle

/** Where a `columns` x `rows` board is drawn inside the pixel rectangle `area`.
  *
  * Cells are square, as large as fit, and the grid is centred in the area.
  */
final case class Layout(columns: Int, rows: Int, area: Rectangle):
  val cellSize: Int = math.max(1, math.min(area.width / columns, area.height / rows))
  val originX: Int  = area.x + (area.width - cellSize * columns) / 2
  val originY: Int  = area.y + (area.height - cellSize * rows) / 2

  def cellRect(p: Pos): Rectangle =
    Rectangle(originX + p.col * cellSize, originY + p.row * cellSize, cellSize, cellSize)

  /** The cell under pixel (x, y), if any. */
  def cellAt(x: Int, y: Int): Option[Pos] =
    val dx = x - originX
    val dy = y - originY
    if dx < 0 || dy < 0 then None
    else
      val p = Pos(dy / cellSize, dx / cellSize)
      Option.when(p.row < rows && p.col < columns)(p)

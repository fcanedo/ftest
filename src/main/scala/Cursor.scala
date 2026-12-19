enum Direction(val dRow: Int, val dCol: Int):
  case Up    extends Direction(-1, 0)
  case Down  extends Direction(1, 0)
  case Left  extends Direction(0, -1)
  case Right extends Direction(0, 1)

/** The keyboard selection: hidden until the first arrow key, then a cell on the board.
  *
  * @param selected the selected cell, or `None` while the box is hidden
  */
final case class Cursor(selected: Option[Pos] = None):

  /** The first move shows the box in the top-left cell; later moves stop at the board's edges. */
  def move(d: Direction, board: Board): Cursor = selected match
    case None    => Cursor(Some(Pos(0, 0)))
    case Some(p) => Cursor(Some(Cursor.clamp(Pos(p.row + d.dRow, p.col + d.dCol), board)))

  def hide: Cursor = Cursor(None)

  /** Keeps the selection on the board, e.g. after switching to a smaller size. */
  def fit(board: Board): Cursor = Cursor(selected.map(Cursor.clamp(_, board)))

object Cursor:
  private def clamp(p: Pos, board: Board): Pos =
    Pos(p.row.max(0).min(board.height - 1), p.col.max(0).min(board.width - 1))

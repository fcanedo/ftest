import scala.util.Random

enum Cell:
  case Black, White
  def flipped: Cell = if this == Black then White else Black

final case class Pos(row: Int, col: Int)

/** An immutable grid of cells, stored row-major. */
final case class Board private (width: Int, height: Int, cells: Vector[Cell]):

  def contains(p: Pos): Boolean =
    p.row >= 0 && p.row < height && p.col >= 0 && p.col < width

  def apply(p: Pos): Cell =
    require(contains(p), s"$p is outside a ${width}x$height board")
    cells(index(p))

  /** Orthogonal neighbours that lie on the board. */
  def neighbours(p: Pos): List[Pos] =
    List(Pos(p.row - 1, p.col), Pos(p.row + 1, p.col), Pos(p.row, p.col - 1), Pos(p.row, p.col + 1))
      .filter(contains)

  /** Flips `p` and its orthogonal neighbours. */
  def click(p: Pos): Board =
    require(contains(p), s"$p is outside a ${width}x$height board")
    val flipped = (p :: neighbours(p)).foldLeft(cells) { (cs, q) =>
      val i = index(q)
      cs.updated(i, cs(i).flipped)
    }
    copy(cells = flipped)

  def clickAll(ps: Iterable[Pos]): Board = ps.foldLeft(this)(_.click(_))

  /** Solved when every cell has the same colour. */
  def isSolved: Boolean = cells.forall(_ == cells.head)

  def positions: IndexedSeq[Pos] =
    for row <- 0 until height; col <- 0 until width yield Pos(row, col)

  private def index(p: Pos): Int = p.row * width + p.col

object Board:
  private val MaxScrambleAttempts = 1000

  val MinSize = 2

  def filled(width: Int = 5, height: Int = 5, cell: Cell = Cell.White): Board =
    require(
      width >= MinSize && height >= MinSize,
      s"board must be at least ${MinSize}x$MinSize, got ${width}x$height"
    )
    new Board(width, height, Vector.fill(width * height)(cell))

  /** A solvable, unsolved board: a solved board after `clicks` distinct random clicks. */
  def scrambled(width: Int = 5, height: Int = 5, clicks: Int, rng: Random): Board =
    filled(width, height).clickAll(scrambleClicks(width, height, clicks, rng))

  /** The clicks that [[scrambled]] applies for the same arguments and random state.
    * Clicking them again undoes the scramble, because every click undoes itself and
    * the order of clicks doesn't matter.
    */
  def scrambleClicks(width: Int = 5, height: Int = 5, clicks: Int, rng: Random): List[Pos] =
    val solved = filled(width, height)
    val all    = solved.positions
    require(clicks >= 1 && clicks <= all.size, s"clicks must be in 1..${all.size}, got $clicks")
    Iterator
      .continually(rng.shuffle(all).take(clicks).toList)
      .take(MaxScrambleAttempts)
      .find(ps => !solved.clickAll(ps).isSolved)
      .getOrElse(throw IllegalArgumentException(
        s"could not scramble a ${width}x$height board with $clicks clicks"
      ))

/** A game in progress: the board plus the number of moves made. */
final case class Game(board: Board, moves: Int = 0):
  /** Applies a click; ignored once the game is won. */
  def click(p: Pos): Game =
    if isWon then this else Game(board.click(p), moves + 1)

  def isWon: Boolean = board.isSolved

import java.awt.event.{MouseAdapter, MouseEvent}
import java.awt.{Color, Dimension, Font, Graphics, Graphics2D, Rectangle, RenderingHints}
import javax.swing.{JFrame, JPanel, SwingUtilities, WindowConstants}
import scala.util.Random

/** Draws the game and turns mouse clicks into moves. */
class GamePanel(initial: Game) extends JPanel:
  import GamePanel.*

  private var game: Game = initial

  setPreferredSize(Dimension(Width, Height))
  setBackground(Background)
  setDoubleBuffered(true)

  addMouseListener(new MouseAdapter:
    override def mousePressed(e: MouseEvent): Unit =
      boardLayout.cellAt(e.getX, e.getY).foreach { p =>
        game = game.click(p)
        repaint()
      }
  )

  /** The board fills the panel above the status line, leaving a margin around it. */
  private def boardLayout: Layout =
    Layout(
      game.board.width,
      game.board.height,
      Rectangle(Margin, Margin, getWidth - 2 * Margin, getHeight - StatusHeight - 2 * Margin)
    )

  override def paintComponent(g: Graphics): Unit =
    super.paintComponent(g)
    val g2 = g.create().asInstanceOf[Graphics2D]
    try
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
      paintBoard(g2)
      paintStatus(g2)
    finally g2.dispose()

  private def paintBoard(g: Graphics2D): Unit =
    val l = boardLayout
    for p <- game.board.positions do
      val r = l.cellRect(p)
      g.setColor(if game.board(p) == Cell.Black then Color.BLACK else Color.WHITE)
      // Leave a gap between cells so the grid stays visible.
      g.fillRect(r.x + CellGap, r.y + CellGap, r.width - 2 * CellGap, r.height - 2 * CellGap)

  private def paintStatus(g: Graphics2D): Unit =
    val text =
      if game.isWon then s"Solved in ${game.moves} moves!"
      else s"Moves: ${game.moves}"
    g.setColor(Color.WHITE)
    g.setFont(StatusFont)
    val fm = g.getFontMetrics
    val x  = (getWidth - fm.stringWidth(text)) / 2
    val y  = getHeight - Margin - (StatusHeight - fm.getHeight) / 2 - fm.getDescent
    g.drawString(text, x, y)

object GamePanel:
  val Width        = 800
  val Height       = 600
  val Margin       = 20
  val StatusHeight = 30
  val CellGap      = 2
  val Background   = Color(96, 96, 96)
  val StatusFont   = Font(Font.SANS_SERIF, Font.BOLD, 20)

/** Number of random clicks used to scramble a new board. */
val ScrambleClicks = 10

@main def main(): Unit =
  val game = Game(Board.scrambled(clicks = ScrambleClicks, rng = Random()))
  // Swing components must be created on the Event Dispatch Thread.
  SwingUtilities.invokeLater { () =>
    val frame = JFrame("Game")
    frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE)
    frame.setResizable(false)
    frame.add(GamePanel(game))
    frame.pack()
    frame.setLocationRelativeTo(null) // center on screen
    frame.setVisible(true)
  }

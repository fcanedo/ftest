import java.awt.event.{KeyEvent, MouseAdapter, MouseEvent, WindowEvent}
import java.awt.{Color, Dimension, Font, Graphics, Graphics2D, Rectangle, RenderingHints}
import javax.swing.{
  ButtonGroup, JFrame, JMenu, JMenuBar, JMenuItem, JPanel, JRadioButtonMenuItem, KeyStroke,
  SwingUtilities, WindowConstants
}
import scala.util.Random

/** Draws the game and turns mouse clicks into moves. */
class GamePanel(initial: Game) extends JPanel:
  import GamePanel.*

  private var game: Game = initial

  def currentGame: Game = game

  /** Replaces the game (a move, undo, restart or new game) and redraws. */
  def update(f: Game => Game): Unit =
    game = f(game)
    repaint()

  setPreferredSize(Dimension(Width, Height))
  setMinimumSize(Dimension(MinWidth, MinHeight))
  setBackground(Background)
  setDoubleBuffered(true)

  addMouseListener(new MouseAdapter:
    override def mousePressed(e: MouseEvent): Unit =
      boardLayout.cellAt(e.getX, e.getY).foreach(p => update(_.click(p)))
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
    // Centre the text in a StatusHeight-tall strip directly below the grid.
    val l          = boardLayout
    val gridBottom = l.originY + l.cellSize * game.board.height
    val x          = (getWidth - fm.stringWidth(text)) / 2
    val y          = gridBottom + StatusHeight - (StatusHeight - fm.getHeight) / 2 - fm.getDescent
    g.drawString(text, x, y)

object GamePanel:
  val Width        = 800
  val Height       = 600
  val MinWidth     = 300 // small enough for any window, big enough to read the status line
  val MinHeight    = 300
  val Margin       = 20
  val StatusHeight = 30
  val CellGap      = 2
  val Background   = Color(96, 96, 96)
  val StatusFont   = Font(Font.SANS_SERIF, Font.BOLD, 20)

/** Board sizes offered in the Type menu, all square. */
val Sizes       = Board.MinSize to 10
val DefaultSize = 5

/** Builds the Game and Type menus. Plain-letter shortcuts work while the window has focus. */
def menuBar(frame: JFrame, panel: GamePanel, rng: Random): JMenuBar =
  def item(label: String, key: Int)(action: => Unit): JMenuItem =
    val i = JMenuItem(label)
    i.setMnemonic(key)
    i.setAccelerator(KeyStroke.getKeyStroke(key, 0))
    i.addActionListener(_ => action)
    i

  def newGame(size: Int): Unit = panel.update(_ => Game.scrambled(size, size, rng))

  val gameMenu = JMenu("Game")
  gameMenu.setMnemonic(KeyEvent.VK_G)
  gameMenu.add(item("New", KeyEvent.VK_N)(newGame(panel.currentGame.board.width)))
  gameMenu.add(item("Restart", KeyEvent.VK_S)(panel.update(_.restart)))
  gameMenu.add(item("Undo", KeyEvent.VK_U)(panel.update(_.undo)))
  gameMenu.add(item("Redo", KeyEvent.VK_R)(panel.update(_.redo)))
  gameMenu.addSeparator()
  gameMenu.add(item("Quit", KeyEvent.VK_Q)(
    frame.dispatchEvent(WindowEvent(frame, WindowEvent.WINDOW_CLOSING))
  ))

  val typeMenu = JMenu("Type")
  typeMenu.setMnemonic(KeyEvent.VK_T)
  val group = ButtonGroup()
  for size <- Sizes do
    val i = JRadioButtonMenuItem(s"${size}x$size", size == DefaultSize)
    i.addActionListener(_ => newGame(size))
    group.add(i)
    typeMenu.add(i)

  val bar = JMenuBar()
  bar.add(gameMenu)
  bar.add(typeMenu)
  bar

@main def main(): Unit =
  val rng = Random()
  // Swing components must be created on the Event Dispatch Thread.
  SwingUtilities.invokeLater { () =>
    val frame = JFrame("Game")
    val panel = GamePanel(Game.scrambled(DefaultSize, DefaultSize, rng))
    frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE)
    frame.setResizable(true)
    frame.setJMenuBar(menuBar(frame, panel, rng))
    frame.add(panel)
    frame.pack()
    // Minimum window size: the panel minimum plus whatever the menu bar and borders take.
    frame.setMinimumSize(Dimension(
      frame.getWidth - panel.getWidth + GamePanel.MinWidth,
      frame.getHeight - panel.getHeight + GamePanel.MinHeight
    ))
    frame.setLocationRelativeTo(null) // center on screen
    frame.setVisible(true)
  }

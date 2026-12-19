import java.awt.event.{ActionEvent, KeyEvent, MouseAdapter, MouseEvent, WindowEvent}
import java.awt.{
  BasicStroke, Color, Dimension, Font, Graphics, Graphics2D, Rectangle, RenderingHints
}
import javax.swing.{
  AbstractAction, ButtonGroup, JComponent, JFrame, JMenu, JMenuBar, JMenuItem, JPanel,
  JRadioButtonMenuItem, KeyStroke, SwingUtilities, WindowConstants
}
import scala.util.Random

/** Draws the game and turns mouse clicks and keys into moves. */
class GamePanel(initial: Game) extends JPanel:
  import GamePanel.*

  private var history: History[Game]           = History(initial)
  private var selection: Cursor                = Cursor()
  private var listeners: List[History[Game] => Unit] = Nil

  private def game: Game = history.present

  def currentGame: Game              = game
  def currentHistory: History[Game]  = history
  def currentCursor: Cursor          = selection

  /** Calls `f` now and after every change, e.g. to keep the menus in step. */
  def onChange(f: History[Game] => Unit): Unit =
    listeners ::= f
    f(history)

  /** Applies an action (a click, restart or new game) as a step that can be undone. */
  def update(f: Game => Game): Unit = setHistory(history.push(f(game)))

  def undo(): Unit = setHistory(history.undo)
  def redo(): Unit = setHistory(history.redo)

  private def setHistory(h: History[Game]): Unit =
    if h != history then
      history = h
      selection = selection.fit(game.board) // the board may have changed size
      listeners.foreach(_(history))
      repaint()

  private def updateCursor(f: Cursor => Cursor): Unit =
    selection = f(selection)
    repaint()

  setPreferredSize(Dimension(Width, Height))
  setMinimumSize(Dimension(MinWidth, MinHeight))
  setBackground(Background)
  setDoubleBuffered(true)

  addMouseListener(new MouseAdapter:
    override def mousePressed(e: MouseEvent): Unit =
      boardLayout.cellAt(e.getX, e.getY).foreach(p => update(_.click(p)))
  )

  // Keys work whenever the window has focus, not only when the panel itself does.
  private def bindKey(key: Int, name: String)(action: => Unit): Unit =
    getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key, 0), name)
    getActionMap.put(name, new AbstractAction:
      def actionPerformed(e: ActionEvent): Unit = action
    )

  for (key, d) <- List(
      KeyEvent.VK_UP    -> Direction.Up,
      KeyEvent.VK_DOWN  -> Direction.Down,
      KeyEvent.VK_LEFT  -> Direction.Left,
      KeyEvent.VK_RIGHT -> Direction.Right
    )
  do bindKey(key, s"move-$d")(updateCursor(_.move(d, game.board)))
  bindKey(KeyEvent.VK_SPACE, "flip")(selection.selected.foreach(p => update(_.click(p))))
  bindKey(KeyEvent.VK_ESCAPE, "hide-cursor")(updateCursor(_.hide))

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
    selection.selected.foreach(p => paintCursor(g, l.cellRect(p)))

  /** A small square outline in the middle of the cell, visible on black and white. */
  private def paintCursor(g: Graphics2D, cell: Rectangle): Unit =
    val size   = (cell.width * CursorFraction).toInt.max(6)
    val stroke = (cell.width / 16).max(2)
    val x      = cell.x + (cell.width - size) / 2
    val y      = cell.y + (cell.height - size) / 2
    g.setColor(CursorColor)
    g.setStroke(BasicStroke(stroke.toFloat))
    g.drawRect(x, y, size, size)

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
  val CursorColor    = Color(230, 40, 40)
  val CursorFraction = 0.4 // box size relative to the cell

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
  val undo = gameMenu.add(item("Undo", KeyEvent.VK_U)(panel.undo()))
  val redo = gameMenu.add(item("Redo", KeyEvent.VK_R)(panel.redo()))
  gameMenu.addSeparator()
  gameMenu.add(item("Quit", KeyEvent.VK_Q)(
    frame.dispatchEvent(WindowEvent(frame, WindowEvent.WINDOW_CLOSING))
  ))

  val typeMenu = JMenu("Type")
  typeMenu.setMnemonic(KeyEvent.VK_T)
  val group = ButtonGroup()
  val sizeItems = for size <- Sizes yield
    val i = JRadioButtonMenuItem(s"${size}x$size")
    i.addActionListener(_ => newGame(size))
    group.add(i)
    typeMenu.add(i)
    size -> i

  // Undo/redo can switch between games of different sizes, so follow the current game.
  panel.onChange { h =>
    undo.setEnabled(h.canUndo)
    redo.setEnabled(h.canRedo)
    sizeItems.find(_._1 == h.present.board.width).foreach(_._2.setSelected(true))
  }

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

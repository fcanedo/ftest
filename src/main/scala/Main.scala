import java.awt.{Color, Dimension, Graphics, Graphics2D}
import javax.swing.{JFrame, JPanel, SwingUtilities, WindowConstants}

/** The drawing surface for the game. Empty for now. */
class GamePanel extends JPanel:
  setPreferredSize(Dimension(GamePanel.Width, GamePanel.Height))
  setBackground(Color.BLACK)
  setDoubleBuffered(true)

  override def paintComponent(g: Graphics): Unit =
    super.paintComponent(g)
    val g2 = g.asInstanceOf[Graphics2D]
    // Game rendering goes here.

object GamePanel:
  val Width  = 800
  val Height = 600

@main def main(): Unit =
  // Swing components must be created on the Event Dispatch Thread.
  SwingUtilities.invokeLater { () =>
    val frame = JFrame("Game")
    frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE)
    frame.setResizable(false)
    frame.add(GamePanel())
    frame.pack()
    frame.setLocationRelativeTo(null) // center on screen
    frame.setVisible(true)
  }

/** Undo/redo over whole states.
  *
  * @param past    earlier states, most recent first
  * @param present the current state
  * @param future  states taken back by [[undo]], next one first
  */
final case class History[A](past: List[A], present: A, future: List[A]):

  /** Makes `a` the current state. Discards what could be redone, unless nothing changed. */
  def push(a: A): History[A] =
    if a == present then this else History(present :: past, a, Nil)

  def canUndo: Boolean = past.nonEmpty
  def canRedo: Boolean = future.nonEmpty

  def undo: History[A] = past match
    case previous :: earlier => History(earlier, previous, present :: future)
    case Nil                 => this

  def redo: History[A] = future match
    case next :: later => History(present :: past, next, later)
    case Nil           => this

object History:
  def apply[A](initial: A): History[A] = History(Nil, initial, Nil)

package gitbucket.pulse.model

import java.time.Duration

/** A period of time selectable on the Pulse page.
  *
  * @param key
  *   the value used in the `period` query parameter
  * @param label
  *   the text shown in the period selector
  * @param duration
  *   the length of the period
  */
sealed abstract class PulsePeriod(val key: String, val label: String, val duration: Duration)

object PulsePeriod {

  /** The last 24 hours. */
  case object Day extends PulsePeriod("day", "24 hours", Duration.ofDays(1))

  /** The last 3 days. */
  case object ThreeDays extends PulsePeriod("3days", "3 days", Duration.ofDays(3))

  /** The last week. */
  case object Week extends PulsePeriod("week", "1 week", Duration.ofDays(7))

  /** The last month (30 days). */
  case object Month extends PulsePeriod("month", "1 month", Duration.ofDays(30))

  /** All selectable periods, in display order. */
  val values: Seq[PulsePeriod] = Seq(Day, ThreeDays, Week, Month)

  /** The period used when none (or an unknown one) is specified. */
  val Default: PulsePeriod = Week

  /** Resolves a period from its query parameter value. Unknown values fall back to [[Default]].
    */
  def valueOf(key: String): PulsePeriod =
    values.find(_.key == key).getOrElse(Default)
}

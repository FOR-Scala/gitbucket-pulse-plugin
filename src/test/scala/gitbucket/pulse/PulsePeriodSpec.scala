package gitbucket.pulse

import gitbucket.pulse.model.PulsePeriod
import org.scalatest.funsuite.AnyFunSuite

class PulsePeriodSpec extends AnyFunSuite {

  test("known keys are resolved") {
    assert(PulsePeriod.valueOf("day") == PulsePeriod.Day)
    assert(PulsePeriod.valueOf("3days") == PulsePeriod.ThreeDays)
    assert(PulsePeriod.valueOf("week") == PulsePeriod.Week)
    assert(PulsePeriod.valueOf("month") == PulsePeriod.Month)
  }

  test("unknown or missing keys fall back to the default period") {
    assert(PulsePeriod.Default == PulsePeriod.Week)
    assert(PulsePeriod.valueOf("") == PulsePeriod.Week)
    assert(PulsePeriod.valueOf("year") == PulsePeriod.Week)
  }

  test("periods are ordered from the shortest to the longest") {
    val durations = PulsePeriod.values.map(_.duration)
    assert(durations == durations.sortBy(_.toMillis))
  }
}

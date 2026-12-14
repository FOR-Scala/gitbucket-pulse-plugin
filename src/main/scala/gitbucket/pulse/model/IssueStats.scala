package gitbucket.pulse.model

/** Issue (excluding pull requests) activity in the period. */
case class IssueStats(
  opened: Int,
  closed: Int,
  openedItems: Seq[PulseItem],
  closedItems: Seq[PulseItem]
)

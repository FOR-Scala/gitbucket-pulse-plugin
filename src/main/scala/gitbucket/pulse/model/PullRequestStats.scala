package gitbucket.pulse.model

/** Pull request activity in the period. */
case class PullRequestStats(
  opened: Int,
  merged: Int,
  openActive: Int,
  openedItems: Seq[PulseItem],
  mergedItems: Seq[PulseItem]
)

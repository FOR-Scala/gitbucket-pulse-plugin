package gitbucket.pulse.model

/** Statistics of the commits pushed to the default branch in the period.
  *
  * @param count
  *   the number of commits
  * @param authors
  *   the number of distinct authors
  * @param additions
  *   the number of added lines
  * @param deletions
  *   the number of deleted lines
  * @param filesChanged
  *   the number of changed files
  * @param capped
  *   whether the count was limited to the newest commits of the period
  */
case class CommitStats(
  count: Int,
  authors: Int,
  additions: Long,
  deletions: Long,
  filesChanged: Int,
  capped: Boolean
)

object CommitStats {
  val empty: CommitStats = CommitStats(0, 0, 0L, 0L, 0, capped = false)
}

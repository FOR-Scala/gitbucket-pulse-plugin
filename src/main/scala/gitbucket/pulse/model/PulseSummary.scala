package gitbucket.pulse.model

import java.util.Date

/** Everything the Pulse page displays.
  *
  * @param commitError
  *   set only when the commit activity could not be collected because of an internal error (not when the repository
  *   simply has no commits in the period). It carries a generic, user-safe message; the exception itself is logged on
  *   the server and never rendered.
  */
case class PulseSummary(
  period: PulsePeriod,
  since: Date,
  until: Date,
  defaultBranch: String,
  commits: CommitStats,
  pullRequests: PullRequestStats,
  issues: IssueStats,
  contributors: Seq[Contributor],
  commitError: Option[String] = None
)

package gitbucket.pulse.service

import gitbucket.core.model.{Issue, PullRequest}
import gitbucket.pulse.model.{IssueStats, PulseItem, PullRequestStats}

import java.util.Date

/** Classifies the issues and pull requests of a repository into the Pulse activity sections. This is pure logic so it
  * can be tested without a database.
  */
trait PulseIssueStats {

  /** The maximum number of items listed per section (counts are not limited). */
  val ListLimit: Int = 25

  private def inWindow(date: Date, since: Date, until: Date): Boolean =
    !date.before(since) && !date.after(until)

  private def item(issue: Issue, date: Date): PulseItem =
    PulseItem(issue.issueId, issue.title, issue.openedUserName, date)

  private def listed(items: Seq[PulseItem], limit: Int): Seq[PulseItem] =
    items.sortBy(_.date.getTime)(Ordering.Long.reverse).take(limit)

  /** @param issues
    *   all issues and pull requests of the repository
    * @param pullRequests
    *   pull request details keyed by issue number
    * @param mergeDates
    *   merge dates keyed by issue number
    * @param since
    *   the start of the period
    * @param until
    *   the end of the period
    * @param limit
    *   the maximum number of items listed per section
    */
  def classify(
    issues: Seq[Issue],
    pullRequests: Map[Int, PullRequest],
    mergeDates: Map[Int, Date],
    since: Date,
    until: Date,
    limit: Int = ListLimit
  ): (PullRequestStats, IssueStats) = {
    val isPullRequest = issues.filter(_.isPullRequest)
    val plainIssues = issues.filterNot(_.isPullRequest)

    val openedPullRequests = isPullRequest
      .filter(issue => inWindow(issue.registeredDate, since, until))
      .map(issue => item(issue, issue.registeredDate))

    // A pull request is merged when its pull request record has merged commit ids or
    // when a merge comment exists (the API merge does not update the commit ids).
    // The merge comment date is the exact merge date; updatedDate is a fallback
    // for pull requests merged before the merge comment was recorded.
    val mergedPullRequests = isPullRequest
      .flatMap { issue =>
        val mergedCommitIds = pullRequests.get(issue.issueId).flatMap(_.mergedCommitIds).exists(_.nonEmpty)
        if (mergedCommitIds || mergeDates.contains(issue.issueId)) {
          Some((issue, mergeDates.getOrElse(issue.issueId, issue.updatedDate)))
        } else {
          None
        }
      }
      .filter { case (_, date) => inWindow(date, since, until) }

    val openActivePullRequests =
      isPullRequest.count(issue => !issue.closed && inWindow(issue.updatedDate, since, until))

    val openedIssues =
      plainIssues.filter(issue => inWindow(issue.registeredDate, since, until))

    // There is no closed date column: the last update of a closed issue is used.
    val closedIssues =
      plainIssues.filter(issue => issue.closed && inWindow(issue.updatedDate, since, until))

    (
      PullRequestStats(
        opened = openedPullRequests.size,
        merged = mergedPullRequests.size,
        openActive = openActivePullRequests,
        openedItems = listed(openedPullRequests, limit),
        mergedItems = listed(mergedPullRequests.map { case (issue, date) => item(issue, date) }, limit)
      ),
      IssueStats(
        opened = openedIssues.size,
        closed = closedIssues.size,
        openedItems = listed(openedIssues.map(issue => item(issue, issue.registeredDate)), limit),
        closedItems = listed(closedIssues.map(issue => item(issue, issue.updatedDate)), limit)
      )
    )
  }
}

object PulseIssueStats extends PulseIssueStats

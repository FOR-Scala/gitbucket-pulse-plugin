package gitbucket.pulse

import gitbucket.core.model.{Issue, PullRequest}
import gitbucket.pulse.service.PulseIssueStats
import org.scalatest.funsuite.AnyFunSuite

import java.util.Date

class PulseIssueStatsSpec extends AnyFunSuite {

  private val now = System.currentTimeMillis()
  private val since = new Date(now - 24L * 60 * 60 * 1000)
  private val until = new Date(now + 1000)

  private def issue(
    id: Int,
    registered: Long,
    updated: Long,
    closed: Boolean = false,
    pullRequest: Boolean = false
  ): Issue =
    Issue(
      userName = "owner",
      repositoryName = "repo",
      issueId = id,
      openedUserName = "alice",
      milestoneId = None,
      priorityId = None,
      title = s"Issue $id",
      content = None,
      closed = closed,
      registeredDate = new Date(registered),
      updatedDate = new Date(updated),
      isPullRequest = pullRequest
    )

  private def pullRequest(id: Int, merged: Boolean): PullRequest =
    PullRequest(
      userName = "owner",
      repositoryName = "repo",
      issueId = id,
      branch = "master",
      requestUserName = "owner",
      requestRepositoryName = "repo",
      requestBranch = "feature",
      commitIdFrom = "from",
      commitIdTo = "to",
      isDraft = false,
      mergedCommitIds = if (merged) Some("merged") else None
    )

  test("pull requests are classified by the period") {
    val issues = Seq(
      issue(1, now - 1000, now - 1000, pullRequest = true), // opened in the period
      issue(2, now - 2 * 24L * 60 * 60 * 1000, now - 500, closed = true, pullRequest = true), // merged in the period
      issue(3, now - 2000, now - 2000, pullRequest = true), // open and active
      issue(4, now - 1000, now - 1000, closed = true, pullRequest = true) // opened but already closed, not merged
    )
    val pullRequests = Map(
      1 -> pullRequest(1, merged = false),
      2 -> pullRequest(2, merged = true),
      3 -> pullRequest(3, merged = false),
      4 -> pullRequest(4, merged = false)
    )
    val mergeDates = Map(2 -> new Date(now - 500))

    val (pulls, _) = PulseIssueStats.classify(issues, pullRequests, mergeDates, since, until)

    assert(pulls.opened == 3) // #1, #3 and #4 are registered in the period
    assert(pulls.merged == 1)
    assert(pulls.openActive == 2) // #1 and #3 are open and updated in the period
    assert(pulls.mergedItems.map(_.issueId) == Seq(2))
  }

  test("a merged pull request without a merge comment uses its update date") {
    val issues = Seq(issue(1, now - 2 * 24L * 60 * 60 * 1000, now - 1000, closed = true, pullRequest = true))
    val pullRequests = Map(1 -> pullRequest(1, merged = true))

    val (pulls, _) = PulseIssueStats.classify(issues, pullRequests, Map.empty, since, until)

    assert(pulls.merged == 1)
  }

  test("a pull request with a merge comment is merged even without merged commit ids") {
    val issues = Seq(issue(1, now - 2 * 24L * 60 * 60 * 1000, now - 500, closed = true, pullRequest = true))
    val pullRequests = Map(1 -> pullRequest(1, merged = false))
    val mergeDates = Map(1 -> new Date(now - 1000))

    val (pulls, _) = PulseIssueStats.classify(issues, pullRequests, mergeDates, since, until)

    assert(pulls.merged == 1)
    assert(pulls.mergedItems.head.date == new Date(now - 1000))
  }

  test("issues are classified by the period and pull requests are excluded") {
    val issues = Seq(
      issue(1, now - 1000, now - 1000), // opened in the period
      issue(2, now - 1000, now - 500, closed = true), // closed in the period
      issue(3, now - 2 * 24L * 60 * 60 * 1000, now - 2 * 24L * 60 * 60 * 1000), // outside the period
      issue(4, now - 1000, now - 1000, pullRequest = true) // pull request, ignored here
    )

    val (_, plain) = PulseIssueStats.classify(issues, Map.empty, Map.empty, since, until)

    assert(plain.opened == 2) // #1 and #2 were registered in the period
    assert(plain.closed == 1)
    assert(plain.openedItems.map(_.issueId).toSet == Set(1, 2))
    assert(plain.closedItems.map(_.issueId) == Seq(2))
  }

  test("listed items are limited while counts are not") {
    val issues = (1 to 5).map(id => issue(id, now - 1000, now - 1000)).toSeq

    val (_, plain) = PulseIssueStats.classify(issues, Map.empty, Map.empty, since, until, limit = 2)

    assert(plain.opened == 5)
    assert(plain.openedItems.size == 2)
  }
}

package gitbucket.pulse.service

import gitbucket.core.service.RepositoryService
import gitbucket.core.service.RepositoryService.RepositoryInfo
import gitbucket.core.util.{Directory, JGitUtil}
import gitbucket.pulse.model.Profile.{IssueComments, Issues, PullRequests}
import gitbucket.pulse.model.Profile.profile.blockingApi._
import gitbucket.pulse.model.Profile.dateColumnType
import gitbucket.pulse.model.{CommitStats, Contributor, PulsePeriod, PulseSummary}
import org.eclipse.jgit.api.Git
import org.slf4j.LoggerFactory

import java.time.{ZoneId, ZonedDateTime}
import java.util.Date
import scala.util.{Failure, Success, Try, Using}

/** The commit activity of a repository.
  *
  * @param stats
  *   the commit statistics (empty when the collection failed)
  * @param contributors
  *   the most active contributors (empty when the collection failed)
  * @param defaultBranch
  *   the branch the statistics were collected from
  * @param error
  *   a user-safe error message when the collection failed, None otherwise
  */
private[pulse] case class CommitActivity(
  stats: CommitStats,
  contributors: Seq[Contributor],
  defaultBranch: String,
  error: Option[String]
)

/** Builds the data shown on the Pulse page of a repository.
  */
trait PulseService {
  self: RepositoryService with PulseCommitStats with PulseIssueStats =>

  private val logger = LoggerFactory.getLogger(classOf[PulseService])

  /** Message shown instead of the commit statistics when they could not be collected. */
  private val commitActivityErrorMessage =
    "Commit activity could not be loaded due to an internal error. Please check the server logs."

  /** Returns the activity of the repository in the given period.
    *
    * The period is computed from the current server time and the server time zone. Commit statistics only cover the
    * default branch.
    */
  def getPulseSummary(repository: RepositoryInfo, period: PulsePeriod)(implicit s: Session): PulseSummary = {
    val zone: ZoneId = ZoneId.systemDefault()
    val until: ZonedDateTime = ZonedDateTime.now(zone)
    val since: ZonedDateTime = until.minus(period.duration)
    val sinceDate: Date = Date.from(since.toInstant)
    val untilDate: Date = Date.from(until.toInstant)

    val commitActivity = getCommitActivity(repository, since.toInstant.toEpochMilli)

    // Only issues that were registered or updated in the period can be part of it.
    val issues = Issues
      .filter(_.byRepository(repository.owner, repository.name))
      .filter(issue => issue.registeredDate >= sinceDate.bind || issue.updatedDate >= sinceDate.bind)
      .list

    val pullRequestIds = issues.filter(_.isPullRequest).map(_.issueId)
    val pullRequests = (if (pullRequestIds.isEmpty) {
                          Nil
                        } else {
                          PullRequests
                            .filter(_.byRepository(repository.owner, repository.name))
                            .filter(_.issueId inSetBind pullRequestIds)
                            .list
                        }).map(pull => pull.issueId -> pull).toMap

    val mergeDates: Map[Int, Date] = (if (pullRequestIds.isEmpty) {
                                        Nil
                                      } else {
                                        IssueComments
                                          .filter(_.byRepository(repository.owner, repository.name))
                                          .filter(_.action === "merge")
                                          .filter(_.issueId inSetBind pullRequestIds)
                                          .list
                                      }).groupBy(_.issueId).map { case (issueId, comments) =>
      issueId -> new Date(comments.map(_.registeredDate.getTime).min)
    }

    val (pullRequestStats, issueStats) =
      classify(issues, pullRequests, mergeDates, sinceDate, untilDate)

    PulseSummary(
      period = period,
      since = sinceDate,
      until = untilDate,
      defaultBranch = commitActivity.defaultBranch,
      commits = commitActivity.stats,
      pullRequests = pullRequestStats,
      issues = issueStats,
      contributors = commitActivity.contributors,
      commitError = commitActivity.error
    )
  }

  /** Collects the commit activity of the default branch.
    *
    * On failure it returns empty statistics together with a generic error message, so that the page can report the
    * error explicitly while the rest of the Pulse data stays available.
    */
  protected def getCommitActivity(repository: RepositoryInfo, sinceMillis: Long): CommitActivity = {
    Try {
      Using.resource(Git.open(Directory.getRepositoryDir(repository.owner, repository.name))) { git =>
        JGitUtil.getDefaultBranch(git, repository) match {
          case Some((objectId, branchName)) =>
            val (stats, contributors) = collect(git, objectId, sinceMillis)
            CommitActivity(stats, contributors, branchName, None)
          case None =>
            CommitActivity(CommitStats.empty, Nil, repository.repository.defaultBranch, None)
        }
      }
    } match {
      case Success(activity) => activity
      case Failure(e)        =>
        logger.error(s"Failed to collect the commit activity of ${repository.owner}/${repository.name}", e)
        CommitActivity(
          CommitStats.empty,
          Nil,
          repository.repository.defaultBranch,
          Some(commitActivityErrorMessage)
        )
    }
  }
}

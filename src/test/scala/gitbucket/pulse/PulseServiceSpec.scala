package gitbucket.pulse

import gitbucket.core.model.{Repository, RepositoryOptions}
import gitbucket.core.service.RepositoryService.RepositoryInfo
import gitbucket.core.service.{AccountService, RepositoryService}
import gitbucket.pulse.service.{CommitActivity, PulseCommitStats, PulseIssueStats, PulseService}
import org.scalatest.funsuite.AnyFunSuite

import java.util.{Date, UUID}

class PulseServiceSpec extends AnyFunSuite {

  private class TestPulseService
      extends PulseService
      with RepositoryService
      with AccountService
      with PulseCommitStats
      with PulseIssueStats {
    def commitActivity(repository: RepositoryInfo): CommitActivity = getCommitActivity(repository, 0L)
  }

  private def repositoryInfo(owner: String, name: String): RepositoryInfo =
    RepositoryInfo(
      owner = owner,
      name = name,
      repository = Repository(
        userName = owner,
        repositoryName = name,
        isPrivate = false,
        description = None,
        defaultBranch = "main",
        registeredDate = new Date(),
        updatedDate = new Date(),
        lastActivityDate = new Date(),
        originUserName = None,
        originRepositoryName = None,
        parentUserName = None,
        parentRepositoryName = None,
        options = RepositoryOptions(
          issuesOption = "PUBLIC",
          externalIssuesUrl = None,
          wikiOption = "PUBLIC",
          externalWikiUrl = None,
          allowFork = true,
          mergeOptions = "merge-commit,squash,rebase",
          defaultMergeOption = "merge-commit",
          safeMode = true
        )
      ),
      issueCount = 0,
      pullCount = 0,
      forkedCount = 0,
      milestoneCount = 0,
      branchList = Nil,
      tags = Nil,
      managers = Nil
    )

  test("commit activity reports an error when the repository cannot be read") {
    val owner = s"missing-${UUID.randomUUID()}"
    val activity = new TestPulseService().commitActivity(repositoryInfo(owner, "no-such-repo"))

    assert(activity.stats.count == 0)
    assert(activity.contributors.isEmpty)
    assert(activity.defaultBranch == "main")
    assert(activity.error.isDefined)

    // The message is generic: neither the exception nor the repository path leaks into the page.
    val message = activity.error.get
    assert(!message.contains(owner))
    assert(!message.contains("RepositoryNotFoundException"))
  }
}

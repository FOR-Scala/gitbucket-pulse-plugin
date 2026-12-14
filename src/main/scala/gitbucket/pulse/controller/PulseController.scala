package gitbucket.pulse.controller

import gitbucket.core.controller.ControllerBase
import gitbucket.core.service.{AccountService, RepositoryService}
import gitbucket.core.util.Implicits._
import gitbucket.core.util.ReferrerAuthenticator
import gitbucket.pulse.model.PulsePeriod
import gitbucket.pulse.service.{PulseCommitStats, PulseIssueStats, PulseService}

trait PulseControllerBase extends ControllerBase {
  self: PulseService
    with RepositoryService
    with AccountService
    with PulseCommitStats
    with PulseIssueStats
    with ReferrerAuthenticator =>

  get("/:owner/:repository/pulse") {
    referrersOnly { repository =>
      val period = PulsePeriod.valueOf(params.getOrElse("period", PulsePeriod.Default.key))
      gitbucket.pulse.html.pulse(getPulseSummary(repository, period), period, repository)
    }
  }
}

class PulseController
    extends PulseControllerBase
    with PulseService
    with RepositoryService
    with AccountService
    with PulseCommitStats
    with PulseIssueStats
    with ReferrerAuthenticator

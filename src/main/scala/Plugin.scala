import gitbucket.core.controller.Context
import gitbucket.core.plugin.Link
import gitbucket.core.service.RepositoryService.RepositoryInfo
import gitbucket.pulse.controller.PulseController
import io.github.gitbucket.solidbase.model.Version

class Plugin extends gitbucket.core.plugin.Plugin {

  override val pluginId: String = "pulse"

  override val pluginName: String = "Pulse Plugin"

  override val description: String = "Provides a Pulse (repository activity summary) page."

  override val versions: List[Version] = List(new Version("0.1.0"))

  override val controllers: Seq[(String, PulseController)] = Seq("/*" -> new PulseController())

  override val repositoryMenus: Seq[(RepositoryInfo, Context) => Option[Link]] =
    Seq((_: RepositoryInfo, _: Context) => Some(Link("pulse", "Pulse", "/pulse", Some("pulse"))))
}

package gitbucket.pulse.model

import gitbucket.core.model._

/** Profile aggregating the Slick components of the Pulse plugin.
  *
  * It currently only provides the core components, but pulse's own table components will be mixed in here as the plugin
  * grows. This follows the same pattern as the notifications plugin.
  */
object Profile extends CoreProfile

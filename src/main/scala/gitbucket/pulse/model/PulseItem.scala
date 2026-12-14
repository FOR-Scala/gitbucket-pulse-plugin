package gitbucket.pulse.model

import java.util.Date

/** An issue or pull request shown in a Pulse list.
  *
  * @param issueId
  *   the issue number in the repository
  * @param title
  *   the issue title
  * @param userName
  *   the user who opened the issue
  * @param date
  *   the date relevant for the list (opened, merged or closed)
  */
case class PulseItem(issueId: Int, title: String, userName: String, date: Date)

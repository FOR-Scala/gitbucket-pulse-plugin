package gitbucket.pulse.service

import gitbucket.pulse.model.{CommitStats, Contributor}
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.diff.{DiffEntry, DiffFormatter, RawTextComparator}
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.revwalk.{RevCommit, RevWalk}
import org.eclipse.jgit.treewalk.AbstractTreeIterator
import org.eclipse.jgit.treewalk.{CanonicalTreeParser, EmptyTreeIterator}
import org.eclipse.jgit.util.io.DisabledOutputStream

import scala.collection.mutable
import scala.jdk.CollectionConverters._
import scala.util.Using

/** Collects commit statistics for the Pulse page.
  *
  * Commits are walked from the tip of the default branch, newest first, and the walk stops either when commits become
  * older than the period or when the configured limit is reached. Merge commits are excluded from the statistics.
  */
trait PulseCommitStats {

  /** The maximum number of commits counted in one period. */
  val MaxCommits: Int = 999

  /** The maximum number of contributors listed on the Pulse page. */
  val MaxContributors: Int = 10

  /** @param git
    *   the repository
    * @param start
    *   the tip of the default branch
    * @param sinceMillis
    *   the start of the period (epoch milliseconds)
    * @param limit
    *   the maximum number of commits to count
    * @return
    *   the commit statistics and the most active contributors
    */
  def collect(
    git: Git,
    start: ObjectId,
    sinceMillis: Long,
    limit: Int = MaxCommits
  ): (CommitStats, Seq[Contributor]) = {
    Using.resource(new RevWalk(git.getRepository)) { revWalk =>
      revWalk.markStart(revWalk.parseCommit(start))
      val iterator = revWalk.iterator

      val commits = mutable.ArrayBuffer.empty[RevCommit]
      var capped = false
      var stopped = false
      while (iterator.hasNext && !stopped) {
        val commit = iterator.next()
        if (commit.getCommitTime.toLong * 1000L < sinceMillis) {
          stopped = true
        } else if (commit.getParentCount > 1) {
          // Merge commits are not counted: the commits they bring are counted too.
        } else if (commits.size >= limit) {
          capped = true
          stopped = true
        } else {
          commits += commit
        }
      }

      var additions = 0L
      var deletions = 0L
      val changedFiles = mutable.HashSet.empty[String]
      // author key (email, or name when the email is empty) -> (display name, commit count)
      val authorCommits = mutable.LinkedHashMap.empty[String, (String, Int)]

      Using.resource(git.getRepository.newObjectReader()) { reader =>
        Using.resource(new DiffFormatter(DisabledOutputStream.INSTANCE)) { formatter =>
          formatter.setRepository(git.getRepository)
          formatter.setDiffComparator(RawTextComparator.DEFAULT)

          commits.foreach { commit =>
            val ident = Option(commit.getAuthorIdent)
            val name = ident.flatMap(i => Option(i.getName)).map(_.trim).filter(_.nonEmpty)
            val email = ident.flatMap(i => Option(i.getEmailAddress)).map(_.trim.toLowerCase).filter(_.nonEmpty)
            val key = email.orElse(name).getOrElse("unknown")
            val display = name.getOrElse(key)
            val (knownName, count) = authorCommits.getOrElse(key, (display, 0))
            authorCommits.update(key, (knownName, count + 1))

            val oldTree: AbstractTreeIterator =
              if (commit.getParentCount == 0) {
                new EmptyTreeIterator()
              } else {
                val parent = revWalk.parseCommit(commit.getParent(0))
                new CanonicalTreeParser(null, reader, parent.getTree)
              }
            val newTree = new CanonicalTreeParser(null, reader, commit.getTree)

            val entries = formatter.scan(oldTree, newTree).asScala
            entries.foreach { entry =>
              changedFiles += (if (entry.getNewPath == DiffEntry.DEV_NULL) entry.getOldPath else entry.getNewPath)
              formatter.toFileHeader(entry).toEditList.asScala.foreach { edit =>
                additions += (edit.getEndB - edit.getBeginB).toLong
                deletions += (edit.getEndA - edit.getBeginA).toLong
              }
            }
          }
        }
      }

      val contributors = authorCommits.values.toSeq
        .map { case (name, count) => Contributor(name, count) }
        .sortBy(contributor => (-contributor.commits, contributor.name))
        .take(MaxContributors)

      (
        CommitStats(
          count = commits.size,
          authors = authorCommits.size,
          additions = additions,
          deletions = deletions,
          filesChanged = changedFiles.size,
          capped = capped
        ),
        contributors
      )
    }
  }
}

object PulseCommitStats extends PulseCommitStats

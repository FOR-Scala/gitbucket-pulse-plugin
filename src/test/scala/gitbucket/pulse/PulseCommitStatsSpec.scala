package gitbucket.pulse

import gitbucket.pulse.service.PulseCommitStats
import org.eclipse.jgit.api.{Git, MergeCommand}
import org.eclipse.jgit.lib.PersonIdent
import org.scalatest.funsuite.AnyFunSuite

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.{Date, TimeZone}

class PulseCommitStatsSpec extends AnyFunSuite {

  private val now = System.currentTimeMillis()
  private val hour = 60L * 60 * 1000
  private val day = 24 * hour

  private def commit(git: Git, name: String, email: String, when: Long, files: (String, String)*): Unit = {
    val dir = git.getRepository.getWorkTree
    files.foreach { case (path, content) =>
      val file = new File(dir, path)
      Option(file.getParentFile).foreach(_.mkdirs())
      Files.write(file.toPath, content.getBytes(StandardCharsets.UTF_8))
    }
    git.add().addFilepattern(".").call()
    val ident = new PersonIdent(name, email, new Date(when), TimeZone.getTimeZone("UTC"))
    git.commit().setMessage(s"commit by $name").setAuthor(ident).setCommitter(ident).call()
    ()
  }

  private def withRepo[A](body: Git => A): A = {
    val dir = Files.createTempDirectory("gitbucket-pulse-test").toFile
    val git = Git.init().setDirectory(dir).call()
    try body(git)
    finally {
      git.close()
      org.apache.commons.io.FileUtils.deleteDirectory(dir)
    }
  }

  private def head(git: Git) = git.getRepository.resolve("HEAD")

  test("commits in the period are counted with their diff statistics") {
    withRepo { git =>
      commit(git, "Alice", "alice@example.com", now - 2 * hour, "a.txt" -> "1\n2\n3\n")
      commit(git, "Bob", "bob@example.com", now - hour, "a.txt" -> "1\n2\n", "b.txt" -> "x\n")

      val (stats, contributors) = PulseCommitStats.collect(git, head(git), now - day)

      assert(stats.count == 2)
      assert(stats.authors == 2)
      assert(stats.filesChanged == 2) // a.txt and b.txt: a.txt changed twice but is counted once
      assert(stats.additions == 4L) // 3 lines added, then 1 line added
      assert(stats.deletions == 1L) // 1 line removed
      assert(!stats.capped)
      assert(contributors.map(_.name) == Seq("Alice", "Bob"))
    }
  }

  test("commits older than the period are excluded") {
    withRepo { git =>
      commit(git, "Alice", "alice@example.com", now - 10 * day, "old.txt" -> "old\n")
      commit(git, "Alice", "alice@example.com", now - 2 * hour, "a.txt" -> "a\n")
      commit(git, "Bob", "bob@example.com", now - hour, "b.txt" -> "b\n")

      val (stats, _) = PulseCommitStats.collect(git, head(git), now - day)

      assert(stats.count == 2)
      assert(stats.authors == 2)
    }
  }

  test("the walk is capped at the limit") {
    withRepo { git =>
      commit(git, "Alice", "alice@example.com", now - 3 * hour, "a.txt" -> "1\n")
      commit(git, "Alice", "alice@example.com", now - 2 * hour, "b.txt" -> "2\n")
      commit(git, "Bob", "bob@example.com", now - hour, "c.txt" -> "3\n")

      val (stats, _) = PulseCommitStats.collect(git, head(git), now - day, limit = 2)

      assert(stats.count == 2)
      assert(stats.capped)
    }
  }

  test("merge commits are excluded from the statistics") {
    withRepo { git =>
      commit(git, "Alice", "alice@example.com", now - 4 * hour, "a.txt" -> "1\n")
      val main = git.getRepository.getBranch

      git.checkout().setCreateBranch(true).setName("feature").call()
      commit(git, "Bob", "bob@example.com", now - 3 * hour, "b.txt" -> "2\n")
      git.checkout().setName(main).call()

      val config = git.getRepository.getConfig
      config.setString("user", null, "name", "Merger")
      config.setString("user", null, "email", "merger@example.com")
      config.save()
      git
        .merge()
        .include(git.getRepository.resolve("feature"))
        .setFastForward(MergeCommand.FastForwardMode.NO_FF)
        .call()

      val (stats, contributors) = PulseCommitStats.collect(git, head(git), now - day)

      assert(stats.count == 2) // the merge commit is not counted
      assert(stats.authors == 2) // the merge author is not counted
      assert(stats.filesChanged == 2)
      assert(contributors.map(_.name).sorted == Seq("Alice", "Bob"))
    }
  }

  test("commits are counted by author identity") {
    withRepo { git =>
      commit(git, "Alice", "alice@example.com", now - 3 * hour, "a.txt" -> "1\n")
      commit(git, "Alice", "ALICE@example.com", now - 2 * hour, "b.txt" -> "2\n")
      commit(git, "Bob", "bob@example.com", now - hour, "c.txt" -> "3\n")

      val (stats, contributors) = PulseCommitStats.collect(git, head(git), now - day)

      assert(stats.authors == 2)
      assert(contributors.map(_.name).sorted == Seq("Alice", "Bob"))
      assert(contributors.map(_.commits).sorted == Seq(1, 2))
    }
  }
}

# GitBucket Pulse plugin [![build](https://github.com/FOR-Scala/gitbucket-pulse-plugin/actions/workflows/build.yml/badge.svg)](https://github.com/FOR-Scala/gitbucket-pulse-plugin/actions/workflows/build.yml)

An Insights/Pulse (repository activity summary) page for [GitBucket](https://github.com/gitbucket/gitbucket).

| Plugin version | GitBucket version |
|:---------------|:------------------|
| 0.1.x          | 4.48.x            |

## Features

- A Pulse page at `/<owner>/<repository>/pulse`, linked from the repository sidebar
- Activity for the last 24 hours, 3 days, 1 week (default) or 1 month
- Commit statistics for the default branch: authors, commits (at most 999, shown as `999+`), files changed,
  additions and deletions
- Active pull requests (opened, merged, open and active) and issues (opened, closed)
- Top contributors in the period

## Installation

Download the jar file from the [Releases page](https://github.com/FOR-Scala/gitbucket-pulse-plugin/releases)
and put it into `GITBUCKET_HOME/plugins`.

## Build

Run `sbt assembly` and copy `target/scala-2.13/gitbucket-pulse-plugin-0.1.0.jar` to
`~/.gitbucket/plugins/` (or just run `sbt install`).

## Behavior

If the commit activity of a repository cannot be read (for example because its Git
objects are damaged), the Pulse page shows an explicit error in the commits panel
and logs the cause on the server. Issue and pull request statistics remain available.

## Known limitations

Pulse reports activity for the **default branch only**, counts at most **999 commits**
per period (reported as `999+` when the cap is reached), and uses the **server time
zone**. The current implementation has the following known impacts:

1. **Commit window semantics.** The period is applied to commit (committer) dates and
   the history walk stops at the first commit older than the period. Histories that are
   not monotonic in committer time (rebases, cherry-picks, long-lived branches, clock
   skew) can therefore undercount commits that landed in the period. Author identity is
   taken from the author field while the window uses the committer field.

2. **Date proxies for issues and pull requests.** GitBucket stores no closed date, so a
   closed issue is attributed to its last update date, and a pull request's merge date
   is its earliest merge comment (falling back to the update date). Issues commented on
   after being closed, or pull requests reopened and re-merged, can be counted in the
   wrong period.

3. **Request-time cost.** Every page view walks up to 999 commits and computes their
   diffs, with no caching. Very large repositories, generated files, or many concurrent
   viewers can make the page slow; internal errors are handled, slowness is not.

4. **Error reporting.** Failures while collecting commit statistics are reported
   explicitly in the commits panel and logged server-side, but the cause is only
   available in the server log. Problems that prevent the repository page from loading
   at all (or database failures) still surface as a server error.

Full documentation will be added later.

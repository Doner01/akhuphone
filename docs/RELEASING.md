# Releasing AkhuPhone

Releases reach players through the mod's automatic updater. Do not tag unfinished work.
Merge and release only after the owner's explicit **"merge"** approval.

1. Change `version` in `gradle.properties` in a reviewed pull request; merge to `main`.
2. After approval, tag that main commit `vX.Y.Z`, matching `version=X.Y.Z`, and push the tag.
3. Watch the `release` workflow. It checks tag/version/main ancestry, runs release safety
   tests and `./gradlew clean build`, and requires both exact, valid jar files.
4. The publication job rechecks ancestry and creates a **draft**, uploads only
   `AkhuPhone-mod-X.Y.Z.jar` and `AkhuPhone-server-X.Y.Z.jar`, verifies both assets,
   then publishes the release with `make_latest=true`.

Only stable `vX.Y.Z` versions are accepted; no prereleases. Source jars, Minecraft jars,
and other build outputs are not uploaded. The existing `v2.0.0` release is not changed.
An existing release (including a draft) is never edited or overwritten. A duplicate/rerun
fails instead. Upload/verification failure leaves an unpublished draft, not a partial
public release. Inspect it manually; do not delete a public release to force a rerun.
After inspecting a failed draft, its deletion and retry require the owner's approval.

## Verification without publishing

`python3 -m unittest discover -s tools/tests -v` uses temporary local Git repositories,
dummy jars, and mocked GitHub calls. It never creates a GitHub tag or release.
`python3 tools/release.py validate --tag vX.Y.Z` is read-only.
`python3 tools/release.py stage --tag vX.Y.Z` only copies the two jars locally.
**Do not run the `publish` command as a dry run: it really publishes.**

PR CI runs the release safety tests as well as the normal Gradle build. These tests
prove the safety gates and ordering, not GitHub's live publication. The first approved
real tag must still prove GitHub token permissions, artifact transfer between jobs,
draft upload/publication and the latest-release behavior end to end. No release,
tag push, client self-update, or live-server test is needed to review this change.

# Release Checklist

## Before Tagging

- Confirm `version = "2.0.0"` in the root build for the release commit.
- Run `./gradlew check`.
- Run `./gradlew docs`.
- Build the Docus docs site with `corepack enable`, `yarn install --immutable`, and `yarn build`.
- Run `./gradlew publishToMavenLocal`.
- Verify a fresh sample/plugin-project build resolves `lol.simeon:testify-junit:2.0.0` from `mavenLocal()`.
- Run the Paper real sample with `-Ptestify.realTests=true`.
- Run the `Real Server Tests` workflow on the release commit. The release workflow runs it again and does not publish if it fails.
- Confirm ABI changes are intentional and dumps are updated.
- Confirm `CHANGELOG.md` has the final release notes.

## Tag

Create and push `v2.0.0`.

## After Publishing

- Verify Maven Central artifacts resolve in a fresh plugin project.
- Verify source jars, Dokka javadoc jars, POM metadata, signing, SCM metadata, developer metadata, and Apache-2.0 license metadata.
- Verify GitHub release notes and attached artifacts.
- Verify the published docs site.
- Bump `main` to `2.1-SNAPSHOT` immediately after the release tag.

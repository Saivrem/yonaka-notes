# Building Yonaka Notes

## Run from source

In IntelliJ IDEA, open the Gradle project with JDK 25 and select **Yonaka Notes** in the Run/Debug configuration list. To run from a terminal, use the Gradle wrapper from the repository root.

```sh
./gradlew run
```

On Windows, use `gradlew.bat run`. To compile and package the application, run `./gradlew clean build` (Windows: `gradlew.bat clean build`). The application archives and launch scripts are packaged under `build/distributions/`. Build on the target platform to include its tablet input library. When native input is unavailable the editor uses the standard mouse input path.

## Local desktop builds

Use JDK 25 and run the Gradle wrapper on the target operating system. On Windows use `gradlew.bat`. Native application packages include Java. The standalone JAR requires Java 25 and includes the tablet input library selected for the build host.

| Host | Gradle tasks | Output under `build/` |
|---|---|---|
| Current host | `./gradlew clean build` | Executable `libs/yonaka-notes-0.39.2-all.jar` and script distributions |
| macOS | `./gradlew packageDmg` | `packages/mac/image/Yonaka Notes.app` and the drag-to-Applications image in `packages/mac/dmg/` |
| Windows | `gradlew.bat packageWindowsZip packageMsi` | Portable ZIP in `packages/windows/portable/` and per-user MSI in `packages/windows/msi/` |
| Debian/Ubuntu | `./gradlew packageLinuxTar packageDeb` | Portable tar.gz in `packages/linux/` and DEB in `packages/linux/deb/` |

Launch the standalone JAR with `java -jar build/libs/yonaka-notes-0.39.2-all.jar`. Use `packageMacApp`, `packageWindowsApp` or `packageLinuxApp` for an application directory alone. The corresponding `verifyMacApp`, `verifyWindowsApp` and `verifyLinuxApp` tasks exercise catalogs, SQLite, the packaged tablet library and a TIFF save/open cycle with the packaged Java runtime. Installer tasks depend on this verification. macOS uses an ad-hoc signature. Creating the MSI requires WiX compatible with the selected JDK; creating the DEB requires dpkg and fakeroot.

GitHub Actions runs the build and native packaging tasks on all three platforms for pull requests and on macOS and Linux for pushes to main. Download the platform-specific installer, portable package (Windows or Linux), or executable JAR from the workflow artifacts. The workflow checks the application icon and project license inside each installer before uploading it.

## Apple Silicon pen input

The Apple Silicon package uses JPen 2.0.0 for pen pressure in Swing. Building it requires Xcode Command Line Tools and an ARM64 JDK 25. On Windows x64, Linux x64 and Intel macOS, the build selects the existing Stylus backend.

```sh
./gradlew clean build packageDmg
```

On Apple Silicon this builds the runnable Notes JAR, the installable DMG and the JPen library. To build just the JPen library, run `./gradlew jpenJar`. The macOS Actions job uploads the library as **jpen-macos-arm64** and the app as **YonakaNotes-macOS-arm64-dmg**. To test with a Wacom, open the DMG, start Notes, create a notebook and draw a single stroke with the pen set to width 8. Increase and then ease pressure. Check that the line widens and tapers, and that hovering leaves the page blank. While moving the pen above the page, quit with ⌘Q. Reopen the app and repeat with the red close button.

Actions checks out `nicarran/jpen` at `2ac9cb9fff4354c15cd8cb9778ad6aec936fc3e7`. A ZIP of that revision is stored in [vendor/jpen](../vendor/jpen/) for builds independent of the upstream repository. To build from a local checkout of the same revision, pass `-PjpenSourceDir=/path/to/jpen` to Gradle.

## Contribute a translation

To contribute a bundled language, copy `src/main/resources/i18n/en-US.json`, give it a regional language ID and matching filename, and translate its display name and messages. Gradle generates the catalog index during resource processing.

## GitHub Releases

After the macOS and Linux builds pass on a push to main, the release job publishes their tested files under the Gradle version tag (`vMAJOR.MINOR.PATCH`) at that commit. The release includes the macOS ARM64 DMG, Linux x64 DEB and tar.gz, one executable JAR per platform and the platform-independent worksheet ZIP. Choose the JAR for your OS and architecture to use its bundled tablet library. Run `sha256sum -c SHA256SUMS` alongside all six downloaded files to check them.

Windows release packages are disabled pending [the Windows redistribution decision](https://github.com/Saivrem/yonaka-notes/issues/76). The publisher stages uploads in a draft, verifies the uploaded hashes, and then publishes. A rerun for the same commit can resume an interrupted draft. Already published versions are skipped.

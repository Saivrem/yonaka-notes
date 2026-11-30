# Building Yonaka Notes

## Run from source

In IntelliJ IDEA, open the Gradle project with JDK 25 and select **Yonaka Notes** in the Run/Debug configuration list. To run from a terminal, use the Gradle wrapper from the repository root.

```sh
./gradlew run
```

On Windows, use `gradlew.bat run`. To compile and package the application, run `./gradlew clean build` (Windows: `gradlew.bat clean build`). The application archives and launch scripts are packaged under `build/distributions/`. Build on the target platform to include its native Stylus library. When native input is unavailable the editor uses the standard mouse input path.

## Local desktop builds

Use JDK 25 and run the Gradle wrapper on the target operating system. On Windows use `gradlew.bat`. Native application packages include Java. The standalone JAR requires Java 25 and includes the Stylus binary selected for the build host.

| Host | Gradle tasks | Output under `build/` |
|---|---|---|
| Current host | `./gradlew clean build` | Executable `libs/yonaka-notes-0.35.0-all.jar` and script distributions |
| macOS | `./gradlew packageDmg` | `packages/mac/image/Yonaka Notes.app` and the drag-to-Applications image in `packages/mac/dmg/` |
| Windows | `gradlew.bat packageWindowsZip packageMsi` | Portable ZIP in `packages/windows/portable/` and per-user MSI in `packages/windows/msi/` |
| Debian/Ubuntu | `./gradlew packageLinuxTar packageDeb` | Portable tar.gz in `packages/linux/` and DEB in `packages/linux/deb/` |

Launch the standalone JAR with `java -jar build/libs/yonaka-notes-0.35.0-all.jar`. Use `packageMacApp`, `packageWindowsApp` or `packageLinuxApp` for an application directory alone. The corresponding `verifyMacApp`, `verifyWindowsApp` and `verifyLinuxApp` tasks exercise catalogs, SQLite, Stylus and a TIFF save/open cycle with the packaged Java runtime. Installer tasks depend on this verification. macOS uses an ad-hoc signature. Creating the MSI requires WiX compatible with the selected JDK; creating the DEB requires dpkg and fakeroot.

GitHub Actions runs the build and native packaging tasks for pull requests and pushes to main. Download the platform-specific installer, portable package (Windows or Linux), or executable JAR from the workflow artifacts. The workflow checks the application icon and project license inside each installer before uploading it.

## Contribute a translation

To contribute a bundled language, copy `src/main/resources/i18n/en-US.json`, give it a regional language ID and matching filename, and translate its display name and messages. Gradle generates the catalog index during resource processing.

## GitHub Releases

After all three platform builds pass on a push to main, the release job publishes their tested files under the Gradle version tag (`vMAJOR.MINOR.PATCH`) at that commit. The release includes the macOS ARM64 DMG, Windows x64 MSI and ZIP, Linux x64 DEB and tar.gz, and one executable JAR per platform. Choose the JAR for your OS and architecture to use its bundled Stylus library. Run `sha256sum -c SHA256SUMS` alongside all eight downloaded files to check them.

Publication starts once [the Windows redistribution decision](https://github.com/Saivrem/yonaka-notes/issues/76) is closed as completed. While it is pending, CI continues uploading workflow artifacts. After resolution, use a main build containing the approved Windows binary. The publisher stages uploads in a draft, verifies the uploaded hashes, and then publishes. A rerun for the same commit can resume an interrupted draft. Already published versions are skipped.

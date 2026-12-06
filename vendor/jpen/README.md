# JPen 2.0.0

The original source archive is pinned to the official JPen v2.0.0 commit
`2ac9cb9fff4354c15cd8cb9778ad6aec936fc3e7`. Its SHA-256 is
`6a196533b0e05af945ffff5783b086fdf17cf29807fc8d5999469e397e755682`.
[Upstream source archive](https://codeload.github.com/nicarran/jpen/zip/2ac9cb9fff4354c15cd8cb9778ad6aec936fc3e7)

Run `./gradlew jpenJar` from the Notes checkout on Apple Silicon with a JDK 25
and Xcode Command Line Tools. Gradle checks the archive, applies `yonaka.patch`,
compiles JPen's Java sources and builds Cocoa JNI version 3, build 201. To use
a checkout of the pinned revision, add `-PjpenSourceDir=/path/to/jpen`.
The standalone JAR contains the dylib under `jpen/native`, licenses under
`META-INF/licenses/jpen` and a ZIP of the exact compiled sources under
`META-INF`. Build and replace the corresponding JAR in a Gradle application
distribution or rebuild Notes' executable JAR with the modified sources.

The patch installs a local AppKit event monitor and removes it on the main
thread before releasing JNI references. It preserves proximity, sends the current
coordinates before a button event, distinguishes mouse packets from tablet
packets and exposes a way to stop the JPen worker when its window closes.
The loader extracts the bundled dylib into a private temporary file and removes
it after loading. Pen discovery uses a Foundation Apple event to ask the Wacom
driver for its current tool. The native target compiles only
`osx_push_provider.m` and links Apple's Cocoa framework. File-level source
notices, the GPL, LGPL and Apache licenses accompany the distributed library.

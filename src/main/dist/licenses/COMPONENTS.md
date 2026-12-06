# Yonaka Notes bundled components

| Component | License and source |
| --- | --- |
| Gson 2.15.0 | Apache-2.0. [Source and build files](https://github.com/google/gson/tree/gson-parent-2.15.0). |
| FlatLaf 3.8, including its native libraries | Apache-2.0. [Source and native builds](https://github.com/JFormDesigner/FlatLaf/tree/3.8). |
| jOOQ Open Source Edition 3.21.10 | Apache-2.0. Includes code from Apache Commons Lang, Guava, OpenCSV, JSON.simple, Flyway and BSD-2-Clause portions of the PostgreSQL JDBC driver. [Sources and notices](https://github.com/jOOQ/jOOQ/tree/version-3.21.10/jOOQ). |
| R2DBC SPI 1.0.0.RELEASE | Apache-2.0. [Sources and notices](https://github.com/r2dbc/r2dbc-spi/tree/v1.0.0.RELEASE). |
| Reactive Streams 1.0.3 | CC0-1.0. [Sources and dedication](https://github.com/reactive-streams/reactive-streams-jvm/tree/v1.0.3). |
| SQLite JDBC 3.54.1.0 | Apache-2.0, with BSD-licensed portions from the Zentus driver and bundled public-domain SQLite. [Source and native builds](https://github.com/xerial/sqlite-jdbc/tree/3.54.1.0). |
| JPen 2.0.0 (Apple Silicon), including the adapted Cocoa provider | LGPL-3.0-or-later, with Apache-2.0 portions. The Notes repository preserves the source ZIP and macOS build changes in `vendor/jpen`. [Upstream sources](https://github.com/nicarran/jpen/tree/2ac9cb9fff4354c15cd8cb9778ad6aec936fc3e7). |
| Stylus 0.3.0 and its JNI library on other supported platforms | Apache-2.0. Includes BSD-3-Clause jni-voithos. [Source, submodule revision and native builds](https://github.com/lectureStudio/stylus/tree/v0.3.0). |
| Ayu palette | MIT, copyright Konstantin Pschera. [Ayu colors](https://github.com/ayu-theme/ayu-colors). |

The standalone JAR contains third-party notices under `META-INF/licenses`. Native application packages also include a Java runtime. Its version is in the runtime's `release` file and its module licenses and exceptions are in `legal/`. CI builds use Eclipse Temurin. Local builds use the JDK selected by Gradle.

The application source and packaging scripts are in the [Yonaka Notes repository](https://github.com/Saivrem/yonaka-notes). Each Actions run identifies the commit used to build its artifacts. Windows Stylus binary redistribution is tracked in [issue #76](https://github.com/Saivrem/yonaka-notes/issues/76).

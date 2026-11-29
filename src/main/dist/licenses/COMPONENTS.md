# Yonaka Notes bundled components

| Component | License and source |
| --- | --- |
| Gson 2.15.0 | Apache-2.0. [Source and build files](https://github.com/google/gson/tree/gson-parent-2.15.0). |
| FlatLaf 3.8, including its native libraries | Apache-2.0. [Source and native builds](https://github.com/JFormDesigner/FlatLaf/tree/3.8). |
| SQLite JDBC 3.54.1.0 | Apache-2.0, with BSD-licensed portions from the Zentus driver and bundled public-domain SQLite. [Source and native builds](https://github.com/xerial/sqlite-jdbc/tree/3.54.1.0). |
| Stylus 0.3.0 and its platform JNI library | Apache-2.0. Includes BSD-3-Clause jni-voithos. [Source, submodule revision and native builds](https://github.com/lectureStudio/stylus/tree/v0.3.0). |
| Ayu palette | MIT, copyright Konstantin Pschera. [Ayu colors](https://github.com/ayu-theme/ayu-colors). |

The standalone JAR contains third-party notices under `META-INF/licenses`. Native application packages also include a Java runtime. Its version is in the runtime's `release` file and its module licenses and exceptions are in `legal/`. CI builds use Eclipse Temurin. Local builds use the JDK selected by Gradle.

The application source and packaging scripts are in the [Yonaka Notes repository](https://github.com/Saivrem/yonaka-notes). Each Actions run identifies the commit used to build its artifacts. Windows Stylus binary redistribution is tracked in [issue #76](https://github.com/Saivrem/yonaka-notes/issues/76).

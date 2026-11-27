# Yonaka Notes

Yonaka Notes is the working name for a desktop handwriting notebook built around local TIFF files. The application opens with a blank white raster page. Choose **File → New Notebook** to start again with a fresh page.

## Run from source

Install JDK 25 and run the Gradle wrapper from the repository root.

```sh
./gradlew run
```

On Windows, use `gradlew.bat run`. To compile and package the application, run `./gradlew clean build` (Windows: `gradlew.bat clean build`). The application archives and launch scripts are packaged under `build/distributions/`.

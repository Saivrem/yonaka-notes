# Yonaka Notes

Yonaka Notes is the working name for a desktop handwriting notebook built around local TIFF files. The application opens with a blank white raster page. Choose **File → New Notebook** to start again with a fresh page.

Choose **File → Open…** to open a local `.tif` or `.tiff` file. The first page is displayed at its original pixel dimensions. If opening fails, the current page stays visible.

Click the page to place a black dot, or hold the primary mouse button and drag to draw. Set **Pen width (px)** to a diameter from 1 to 64 page pixels before starting a stroke. The default is 1 px. Existing ink keeps its original width. A pen configured as a pointer uses the same gesture. Ink stays in memory until you replace the page or close the application.

## Run from source

Install JDK 25 and run the Gradle wrapper from the repository root.

```sh
./gradlew run
```

On Windows, use `gradlew.bat run`. To compile and package the application, run `./gradlew clean build` (Windows: `gradlew.bat clean build`). The application archives and launch scripts are packaged under `build/distributions/`.

# Yonaka Notes

Yonaka Notes is the working name for a desktop handwriting notebook built around local TIFF files. The application opens with a blank white raster page. Choose **File → New Notebook** to start again with a fresh page.

Choose **File → Open…** to open a local `.tif` or `.tiff` file. Select a numbered thumbnail on the left to open a page at its original pixel dimensions. With the list focused, use Up and Down to navigate. The lower-right counter shows the current page and total. Choose **+** below the list to append a blank page the size of the active one and start writing on it. If opening fails, the current page stays visible.

Click the page to place a black dot, or hold the primary mouse button and drag to draw. Set **Pen width (px)** to a diameter from 1 to 64 page pixels before starting a stroke. The default is 1 px. Existing ink keeps its original width. A pen configured as a pointer uses the same gesture.

Choose **File → Save** to write all pages in order as a lossless TIFF. A new notebook prompts for a filename. **File → Save As…** saves to a different file and makes it the destination for subsequent saves.

Before creating a new notebook, opening another file, or quitting (including closing the window), choose **Save**, **Discard**, or **Cancel** if you have drawn on the page. Cancelling a file picker or a failed save leaves the notebook open.

The toolbar shows the active black pen and current zoom. Marker, eraser, undo, redo, and additional ink colors are placeholders.

## Run from source

Install JDK 25 and run the Gradle wrapper from the repository root.

```sh
./gradlew run
```

On Windows, use `gradlew.bat run`. To compile and package the application, run `./gradlew clean build` (Windows: `gradlew.bat clean build`). The application archives and launch scripts are packaged under `build/distributions/`.

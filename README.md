# Yonaka Notes

Yonaka Notes is the working name for a desktop handwriting notebook built around local TIFF files. The application opens your unfinished draft, or starts on **Home**. Choose the yellow **New Notebook** button to start writing immediately on a blank page. The first **Save** asks where to write the TIFF and adds the notebook to Home. Use the round folder button to its right to open an existing TIFF. When you save, Notes remembers the current page on this computer. Reopening the notebook returns to that page, even after a rename. Browsing without saving keeps the previous position. **Save As** gives the copy its own position. Recent notebooks appear in order of last use. Click a cover or a list row to open it. Hold the pointer still over a grid card for one second to see the description on its cover. Moving the pointer hides it.

Choose **Details** below a cover or **ⓘ** on a list row to see numbered page previews, page count, file location and size. Edit the title, description or cover and choose **Save**. All three travel with the TIFF. Home uses the filename and first page by default. In Details you can choose from six clothbound colours or switch back to the first page. **Save As** creates a separate notebook. Home hides unavailable paths when it refreshes. Open a moved TIFF from its new location to see its saved title, description and cover. Use **← Home** above the page thumbnails to return. With unsaved edits you can save, discard, or cancel and stay in the editor.

Choose **File → Open…** to open a local `.tif` or `.tiff` file. Select a numbered thumbnail on the left to switch pages. By default the sheet fits the available width. Use the arrow beside the percentage to choose **Fit Window** (whole sheet) or **Fit Width**. For a fixed zoom, enter 1–1600% in the percentage field and press Return. A custom zoom stays fixed as you resize the window. Scroll to reach the rest of a magnified page. The outline marks the writable area. With the list focused, use Up and Down to navigate. The counter at the far right of the status bar shows the current page and total. Choose **+** below the list to append a blank page the size of the active one and start writing on it. Choose **Page → New page from image…** to create a sheet from an image. The selected image becomes the protected background of a new page at its original raster dimensions, with a blank ink layer. At 100% zoom a 1600 × 1200 image occupies 800 × 600 logical units. If opening fails, the current page stays visible.

Choose **New page by size…** from the **Page** menu to add A4, A5, Letter, or a custom sheet. The dialog starts at A4 in portrait orientation at 300 DPI. For preset sizes, choose **Portrait** or **Landscape** to swap width and height while keeping the same DPI. Enter custom dimensions in millimetres and check the pixel preview before choosing **Create**. A4 at 300 DPI gives 2480 × 3508 pixels. The dialog accepts sheets up to 36 megapixels. Each sheet stores its own print resolution in the TIFF. **+** and **New page with the same background** inherit the active sheet’s raster dimensions and print resolution when it has a physical scale.

Choose **New page with the same background** from the **Page** menu to append a clean sheet with the active page’s paper. An image guide keeps its position, scale and opacity. You can adjust either page independently.

New sheets store two raster pixels per axis for each logical page pixel. The initial sheet is 480 × 640 at 100% zoom and saves as 960 × 1280. The editor uses bilinear interpolation to display these sheets. Appending to an older page without a physical scale creates a double-resolution sheet of the same logical size as the active page. Existing pages keep their resolution.

Click the page to place a dot, or hold the primary mouse button and drag to draw. Open the tool button at the left of the toolbar and choose pen, pencil, highlighter or eraser. The button shows your choice. The slider to its right sets a width from 1 to 8 logical pixels (default 2). Its thumb previews the tip. Over the sheet, the dot cursor reflects tool width, zoom and contact pressure. Both the pen and eraser respond linearly to pressure from 1 logical pixel up to the chosen width. The editor captures the tool and size at the start of each stroke. A mouse uses the full preset width. Both tools use antialiased edges, including in saved TIFF files.

The **Background preset** dropdown at the right of the toolbar shows the name of the active sheet’s background. Use it or **Page → Paper** to display plain, grid, ruled, or dotted paper on the active sheet. Use **Page → Apply to notebook** to apply that choice to every sheet and set it as the default for newly appended sheets. You can then override individual sheets, including choosing Plain. Thumbnails use the same guides. The **Eraser** clears ink and reveals the paper underneath. Imported opaque pixels, including white, are editable content. Newly created sheets have transparent ink layers.

Choose **Paper → Fit Image to Page…** to use a local image as a guide on the active sheet. The image is centered on white paper and keeps its proportions. You can write over it and erase back to the guide after reopening the notebook. **Apply to notebook** is available for the built-in paper styles.

Choose **Page → Adjust Image…** to align an image with existing handwriting. Drag the image in the preview, or set X and Y in sheet raster pixels. **Scale (%)** scales around the image center (100% fits the original to the sheet). **Opacity (%)** fades the image against white. Choose **Apply** to keep the preview or **Cancel** to discard it. The TIFF embeds the source image and settings, so you can restore clipped or faded content after reopening. For image pages saved in version 0.11.0, the stored fitted background serves as the starting image.

Paper choices are part of the notebook. Save and Save As write one opaque composite per page for Preview and other ordinary TIFF viewers. Each page also embeds a protected paper raster and a separate ink raster. Yonaka restores these and the default paper for new sheets from the file alone. Changing paper marks the notebook as modified.

An older ink-only notebook can recover its previous paper choices from an existing local settings database. Save it once to embed the paper in the TIFF. Without the old settings, select the desired paper before saving. A third-party editor that flattens the TIFF can discard its editable layers; keep the original for further editing.

Choose **Settings → Notebooks** to select the folder used by the first **Save** and by **Save As**. The default is **Yonaka-notebooks** inside your documents folder. Home also lists readable TIFF files directly inside the selected folder.

Edits to a new notebook are checkpointed beside the settings database. Closing the window finishes the draft and reopens it on the next launch. **Home**, **New** and **Open** let you save, discard or cancel. Saving the TIFF or discarding the notebook removes its draft.

Choose **File → Save** to write all pages in order as a lossless TIFF. A new notebook prompts for a filename. **File → Save As…** saves to a different file and makes it the destination for subsequent saves.

| File command | macOS | Windows / Linux |
| --- | --- | --- |
| New Notebook | ⌘N | Ctrl+N |
| Open… | ⌘O | Ctrl+O |
| Save | ⌘S | Ctrl+S |
| Save As… | ⇧⌘S | Ctrl+Shift+S |


Before creating a new notebook, opening another file, or quitting (including closing the window), choose **Save**, **Discard**, or **Cancel** if you have edited the ink or paper. Cancelling a file picker or a failed save leaves the notebook open.

Choose **Pencil** for a narrow graphite-gray line. Pressure changes its darkness continuously while its width stays fixed for the gesture. With a mouse the tone stays constant. **Highlighter** draws a broad, pressure-independent stroke. It starts yellow at 25% opacity and accepts up to 50%. Size controls the width of both tools. Each pencil or highlighter gesture is one Undo step.

Click the round ink color between stroke width and Clear page ink to choose a hue and saturation on the wheel. Adjust brightness or enter RGB values (0–255) or a six-digit HEX color below the wheel. **OK** applies the color to the current tool and **Cancel** keeps its previous color. Choose black, red or blue in **Edit → Ink**, or choose **Custom color…** for a custom color. **Opacity…** sets pen or pencil opacity from 0 to 100. New sessions start with black at 100%. Each gesture uses the settings from pen-down. Retracing a translucent line within the same gesture keeps its opacity, and lifting the pen starts a new stroke that blends over the previous ink. Each drawing tool remembers its color and opacity while the editor is open. The eraser keeps its full strength. Color and transparency survive saving and reopening the TIFF.

Choose **Edit → Selection**, then drag around the ink with the mouse or pen. Drag from inside the frame to preview the move and release to place it. Drag from outside to select another region. Press Esc during a drag to cancel. The paper stays in place. Transparent areas leave destination ink visible, and content beyond the page edge is clipped. One Undo restores the whole move, including clipped ink.

Use **Edit → Undo** or **Redo**, or the undo and redo buttons beside zoom in the top toolbar, immediately after Clear Ink, to step through the five most recent undoable actions across the notebook, including ink gestures, selection moves, clearing ink, switching paper presets and deleting sheets. Choosing Plain over an image keeps the ink. Undo restores the image with its placement, scale and opacity. Undo and Redo select the affected page. On macOS use ⌘Z and ⇧⌘Z. On Windows and Linux use Ctrl+Z and Ctrl+Y. Saving keeps the history until the notebook closes. A new undoable edit clears Redo.

Choose **Import background…** from the background picker to copy an image to the configuration folder’s **backgrounds/** directory and apply it to the current sheet. Its filename without the extension becomes the displayed name. Choose it again under **My backgrounds** in any notebook. Saved TIFF sheets contain both the image and its name, including when opened on another computer.

**Help → Reset local settings…** restores the default theme, language and notebooks folder, clears recent notebooks, saved page positions and removes local paper settings used by legacy TIFFs. Confirm to apply the reset. Your TIFFs, draft, background library and translation files are preserved. Home can rediscover notebooks in the default folder.

Choose **Page → Delete Page** to remove the active sheet, or click the trash icon at the bottom right of a thumbnail to remove that sheet. The following sheet becomes active, or the preceding one when deleting the last sheet. A notebook always keeps at least one sheet.

Use the **Clear page ink** button (sheet and eraser) beside the pen width slider or choose **Page → Clear page ink** to erase the active sheet in one undoable edit. The background and other sheets remain intact. Undo and Redo share a 64 MiB memory target per notebook. Older ink edits are written to temporary files in the background when needed, including a single edit larger than the target.

Use **Settings…** in the application menu on macOS or in **Edit** on Windows and Linux to choose System, Light or Dark. The application remembers this choice. Ayu Dark displays white paper in the workspace’s dark tone and black ink in white. The same treatment preserves the hues of markers and image guides on the sheet, in thumbnails and in the image adjustment preview. Saving a TIFF always uses the original paper, image and ink colors.

Choose **View → Theme → System, Ayu Light or Ayu Dark** to change the theme immediately. The selected mode is shared with Settings and restored at startup. System follows the desktop appearance.

**Help → About Yonaka Notes** introduces the application. Settings groups Appearance, Notebooks and Translations in a sidebar. **Apply** keeps the dialog open, **OK** saves and closes it, and **Cancel** discards pending appearance changes.

## Interface languages

Choose **Settings… → Appearance → Language**, then **Apply** or **OK**. English, Russian and Japanese are included. The open notebook keeps its unsaved ink when the language changes.

Under **Translations**, add a catalog, edit individual messages, or import and export UTF-8 JSON. Edits to a bundled language are saved as a local override in `~/.yonaka-notes/translations/`. If the settings database location has been overridden, the translations folder is beside that database. The JSON filename identifies the local catalog. For example, importing `ru-RU.json` overrides bundled Russian. A missing message or invalid format falls back to bundled English. Keep formatting placeholders such as `%1$d` and `%2$s` when editing a message.

To contribute a bundled language, copy `src/main/resources/i18n/en-US.json`, give it a regional language ID and matching filename, and translate its display name and messages. Gradle generates the catalog index during resource processing.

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
| Current host | `./gradlew clean build` | Executable `libs/yonaka-notes-0.32.0-all.jar` and script distributions |
| macOS | `./gradlew packageDmg` | `packages/mac/image/Yonaka Notes.app` and the drag-to-Applications image in `packages/mac/dmg/` |
| Windows | `gradlew.bat packageWindowsZip packageMsi` | Portable ZIP in `packages/windows/portable/` and per-user MSI in `packages/windows/msi/` |
| Debian/Ubuntu | `./gradlew packageLinuxTar packageDeb` | Portable tar.gz in `packages/linux/` and DEB in `packages/linux/deb/` |

Launch the standalone JAR with `java -jar build/libs/yonaka-notes-0.32.0-all.jar`. Use `packageMacApp`, `packageWindowsApp` or `packageLinuxApp` for an application directory alone. The corresponding `verifyMacApp`, `verifyWindowsApp` and `verifyLinuxApp` tasks exercise catalogs, SQLite, Stylus and a TIFF save/open cycle with the packaged Java runtime. Installer tasks depend on this verification. macOS uses an ad-hoc signature. Creating the MSI requires WiX compatible with the selected JDK; creating the DEB requires dpkg and fakeroot.

GitHub Actions runs the build and native packaging tasks for pull requests and pushes to main. Download the platform-specific installer, portable package (Windows or Linux), or executable JAR from the workflow artifacts. The workflow checks the application icon and project license inside each installer before uploading it.

Home displays the Yonaka pen beside the application name. **Help → About** shows the icon, author, license and application version.

## License

Yonaka Notes is distributed under the [GNU General Public License v3](LICENSE).

Copyright (C) 2026 Denis Sheviakov

See the [third-party license and source information](src/main/dist/licenses/COMPONENTS.md) for bundled components.

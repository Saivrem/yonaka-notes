# Using Yonaka Notes

## Home and notebook details

The application opens your unfinished draft, or starts on **Home**. Choose the yellow **New Notebook** button to start writing immediately on a blank page. The first **Save** asks where to write the TIFF and adds the notebook to Home. Use the round folder button to its right to open an existing TIFF. Save captures the ink currently on the page. You can keep writing while Notes writes the TIFF. Later strokes remain unsaved until the next Save. Press Save again to write the later strokes. Home shows **Save pending** on the notebook while it is being written. You can open another notebook immediately. Opening the pending notebook waits for its latest save. When you save, Notes remembers the current page on this computer. Reopening the notebook returns to that page, even after a rename. Browsing without saving keeps the previous position. **Save As** gives the copy its own position. Recent notebooks appear in order of last use. Click a cover or a list row to open it. Hold the pointer still over a grid card for one second to see the description on its cover. Moving the pointer hides it.

Choose **Details** below a cover or **ⓘ** on a list row to see the page count, file location and size. Edit the title, description or cover and choose **Save**. All three travel with the TIFF. Home uses the filename and first page by default. In Details you can choose from six clothbound colours or switch back to the first page. **Save As** creates a separate notebook. Home hides unavailable paths when it refreshes. Open a moved TIFF from its new location to see its saved title, description and cover. Use the **Home** button at the start of the toolbar to return. With unsaved edits you can save, discard, or cancel and stay in the editor.

Use the trash button beside **Details** to manage a notebook. **Remove from Home** hides the card and keeps the TIFF and saved page. Open the file again to bring the card back. **Delete from disk…** shows the full path for confirmation, then permanently deletes that file and removes its card.

Choose **Settings → Notebooks** to select the folder used by the first **Save** and by **Save As**. The default is **Yonaka-notebooks** inside your documents folder. Home also lists readable TIFF files directly inside the selected folder.

## Saving, drafts and portable TIFF files

Choose the toolbar’s **Save** button or **File → Save** to write all pages in order to a layered TIFF. A new notebook prompts for a filename. **File → Save As…** saves to a different file and makes it the destination for subsequent saves.

Repeated saves of the same revision on the same page share a pending write. Notes limits the ink copies held by pending saves to one quarter of the maximum Java heap. If the queue is full, your edits stay in the editor. Let a write finish or resolve a failed save, then choose **Save** again. If one page alone exceeds the limit, switch to a smaller page in the same notebook and save again. Notes still writes every page. If another notebook is saving to the name you chose, wait for it to finish or choose a different name.

If a save fails after you leave a notebook, choose **Retry save** in the error row to try the original location again. Choose **Save As…** in that row to save the queued versions in order to a different TIFF. Cancelling the dialog keeps the queued changes available. The notebook open in the editor stays where it was.

When replacing a file, Notes keeps an empty `.yonaka-save.lock` in its folder so separate copies of Notes can check the file version and take turns writing. Leave it in place while Notes is running. If another copy has saved changes, choose **Save As…** with a different name to keep both versions. You only need the TIFF when moving or sharing a notebook.

While you edit, Notes updates a single recovery draft beside the settings database about once a minute. You can change pages and use editor commands while the draft is being written. Changing the current page alone leaves the draft untouched. Quitting with an unnamed notebook writes its final draft. After recovery, the notebook opens as an unnamed document so you can choose where to save it. **Home**, **New** and **Open** let you save, discard or cancel. Saving the TIFF or discarding the notebook removes its draft.

Before creating a new notebook, opening another file, or quitting (including closing the window), choose **Save**, **Discard**, or **Cancel** if you have edited the ink or paper. Cancelling the file picker keeps the notebook open. When you confirm a save and quit, the window hides while Notes finishes writing. A write failure brings the window back with the destination and a retry action.

Paper choices are part of the notebook. Save and Save As write one opaque composite per page for Preview and other ordinary TIFF viewers. Each page also embeds a protected paper raster and a separate ink raster. Yonaka restores these and the default paper for new sheets from the file alone. Changing paper marks the notebook as modified.

An older ink-only notebook can recover its previous paper choices from an existing local settings database. Save it once to embed the paper in the TIFF. Without the old settings, select the desired paper before saving. A third-party editor that flattens the TIFF can discard its editable layers. Keep the original for further editing.

## Navigation, zoom and page sizes

Choose **File → Open…** to open a local `.tif` or `.tiff` file. Select a numbered thumbnail on the left to switch pages. By default the sheet fits the available width. Choose **Fit Width**, **Fit Height** or **Fit Window** on the toolbar. The selected fit mode follows window resizing. Use ⌘+/− on macOS or Ctrl+/− on Windows and Linux to zoom around the center. Hold the same modifier while scrolling over the sheet to zoom around the pointer. The wheel alone scrolls the sheet. For a fixed zoom, enter 1–1600% in the center of the status bar and press Return. A custom zoom stays fixed as you resize the window. Scroll to reach the rest of a magnified page. The outline marks the writable area. With the list focused, use Up and Down to navigate. The counter at the far right of the status bar shows the current page and total. Choose **+** below the list to append a blank page the size of the active one and start writing on it. Choose **Page → New page from image…** to create a sheet from an image. The selected image becomes the protected background of a new page at its original raster dimensions, with a blank ink layer. At 100% zoom a 1600 × 1200 image occupies 800 × 600 logical units. If opening fails, the current page stays visible.

Choose **New page by size…** from the **Page** menu to add A4, A5, Letter, or a custom sheet. The dialog starts at A4 in portrait orientation at 300 DPI. For preset sizes, choose **Portrait** or **Landscape** to swap width and height while keeping the same DPI. Enter custom dimensions in millimetres and check the pixel preview before choosing **Create**. A4 at 300 DPI gives 2480 × 3508 pixels. The dialog accepts sheets up to 36 megapixels. Each sheet stores its own print resolution in the TIFF. **+** and **New page with the same background** inherit the active sheet’s raster dimensions and print resolution when it has a physical scale.

Choose **New page with the same background** from the **Page** menu to append a clean sheet with the active page’s paper. An image guide keeps its position, scale and opacity. You can adjust either page independently.

New sheets store two raster pixels per axis for each logical page pixel. The initial sheet is 480 × 640 at 100% zoom and saves as 960 × 1280. The editor uses bilinear interpolation to display these sheets. Appending to an older page without a physical scale creates a double-resolution sheet of the same logical size as the active page. Existing pages keep their resolution.

Drag a thumbnail up or down to move a sheet. A line shows where the sheet will go when you release it. Hold the pointer near the top or bottom of the list to scroll. Press Esc or release outside the list to cancel. The sheet on the canvas stays open and its number updates. **Save** and **Save As…** write the new order to the TIFF.

Choose **Page → Delete Page** to remove the active sheet, or click the trash icon at the bottom right of a thumbnail to remove that sheet. The following sheet becomes active, or the preceding one when deleting the last sheet. A notebook always keeps at least one sheet.

## Tools, ink and undo

Click the page to place a dot, or hold the primary mouse button and drag to draw. Open the tool button at the left of the toolbar and choose pen, pencil, ink brush, highlighter or eraser. The button shows your choice. The slider to its right sets a width from 1 to 8 logical pixels (default 2). Its thumb previews the tip. Over the sheet, the dot cursor reflects tool width, zoom and contact pressure. Pen pressure varies the diameter from 1 logical pixel up to the chosen width. At the same slider setting and pressure, the eraser is 20% wider than the pen (2.4 logical pixels at the default mouse width). The editor captures the tool and size at the start of each stroke. A mouse uses the full preset width for the pen and eraser. Both tools use antialiased edges, including in saved TIFF files.

Choose **Ink brush** for kanji practice. Light tablet pressure produces a fine tip. The brush diameter increases linearly with pressure up to the slider width. Ease pressure while moving to taper the ending, or stop and lift for a full ending. With a mouse the line stays thin (1–2 logical pixels across the slider range). Use the ink color and opacity controls to select the brush ink.

Choose **Pencil** for a narrow stroke with fine graphite grain. Pressure changes its darkness continuously while its width stays fixed for the gesture. A mouse applies medium pressure. Lift and draw over the same area to build up a darker shade. **Highlighter** draws a broad, pressure-independent stroke. It starts yellow at 25% opacity and accepts up to 50%. Size controls the width of both tools. Each pencil or highlighter gesture is one Undo step.

Click the round ink color between stroke width and Clear page ink to choose a hue and saturation on the wheel. Adjust brightness or enter RGB values (0–255) or a six-digit HEX color below the wheel. **OK** applies the color to the current tool and **Cancel** keeps its previous color. Choose black, red or blue in **Edit → Ink**, or choose **Custom color…** for a custom color. **Opacity…** sets pen or pencil opacity from 0 to 100. New sessions start with black at 100%. Each gesture uses the settings from pen-down. Retracing a translucent line within the same gesture keeps its opacity, and lifting the pen starts a new stroke that blends over the previous ink. Each drawing tool remembers its color and opacity while the editor is open. The eraser keeps its full strength. Color and transparency survive saving and reopening the TIFF.

Choose the dashed rectangle between the ink color and Clear Ink buttons or **Edit → Selection**, then drag around the ink with the mouse or pen. Drag from inside the frame to preview the move and release to place it. Drag from outside to select another region. Press Esc during a drag to cancel. The paper stays in place. Transparent areas leave destination ink visible, and content beyond the page edge is clipped. One Undo restores the whole move, including clipped ink. Click the selection button again to resume writing with the previous tool. With a selection frame, Clear Ink erases only the framed ink, dismisses the frame and keeps the selection tool active. Without a frame it clears all ink on the sheet and keeps the current tool. Undo restores the erased ink in one step.

Use **Edit → Undo** or **Redo**, or the square arrow buttons between Clear Ink and the fit buttons in the top toolbar to step through the five most recent undoable actions across the notebook, including ink gestures, selection moves, clearing ink, switching paper presets, moving sheets and deleting sheets. Choosing Plain over an image keeps the ink. Undo restores the image with its placement, scale and opacity. Undo and Redo select the affected page except when reordering sheets, which keeps the current sheet open. On macOS use ⌘Z and ⇧⌘Z. On Windows and Linux use Ctrl+Z and Ctrl+Y. Saving keeps the history until the notebook closes. A new undoable edit clears Redo.

Use the **Clear page ink** button (sheet and eraser) beside the pen width slider or choose **Page → Clear page ink** to erase the active sheet in one undoable edit. The background and other sheets remain intact. Undo and Redo share a 64 MiB memory target per notebook. Older ink edits are written to temporary files in the background when needed, including a single edit larger than the target.

## Paper and image guides

The **Background preset** dropdown at the right of the toolbar shows the name of the active sheet’s background. Use it or **Page → Paper** to display plain, grid, ruled, or dotted paper on the active sheet. Use **Page → Apply to notebook** to apply that choice to every sheet and set it as the default for newly appended sheets. You can then override individual sheets, including choosing Plain. Thumbnails use the same guides. The **Eraser** clears ink and reveals the paper underneath. Imported opaque pixels, including white, are editable content. Newly created sheets have transparent ink layers.

Choose **Paper → Fit Image to Page…** to use a local image as a guide on the active sheet. The image is centered on white paper and keeps its proportions. You can write over it and erase back to the guide after reopening the notebook. **Apply to notebook** is available for the built-in paper styles.

Open **Worksheets** from the background picker or **Page → Paper**. Choose **Music** for blank five-line manuscript paper or six-line guitar tablature. **Other** contains isometric dot paper and a Cornell note sheet with space for cues, notes and a summary.

For handwriting practice, choose **Worksheets → Languages**. Hiragana and Katakana each offer ten sheets covering the 46 basic signs. The kana models are rendered in Klee One. Each model has two tracing copies and space to write independently. Choose **Kanji → Blank practice grid** to write freehand. **Kanji → Save template as PNG…** exports the original transparent 960 × 1280 grid. To make your own exercise, fill the PNG externally and choose **Import background…** to reuse it. The [release downloads](https://github.com/Saivrem/yonaka-notes/releases) also include all 25 paper templates and handwriting sheets in a single ZIP.

Choose **Page → Adjust Image…** to align an image with existing handwriting. Drag the image in the preview, or set X and Y in sheet raster pixels. **Scale (%)** scales around the image center (100% fits the original to the sheet). **Opacity (%)** fades the image against white. Choose **Apply** to keep the preview or **Cancel** to discard it. The TIFF embeds the source image and settings, so you can restore clipped or faded content after reopening. For image pages saved in version 0.11.0, the stored fitted background serves as the starting image.

Choose **Import background…** from the background picker to copy an image to the configuration folder’s **backgrounds/** directory and apply it to the current sheet. Its filename without the extension becomes the displayed name. Choose it again under **My backgrounds** in any notebook. Saved TIFF sheets contain both the image and its name, including when opened on another computer.

Open **Manage backgrounds…** in the background picker to browse the library without applying a sheet. Select a background in the list, edit its title and description, then choose **Save**. Import adds an image to the library and Remove asks for confirmation. Changes to the library leave saved notebooks intact.

The library stores each image alongside a UTF-8 Java properties file, for example `kana.png` and `kana.png.properties`, with `title` and `description` fields. Keep the pair together when copying or importing a background. Older images use their filename as the title until you edit them.

## Appearance and language

Use **Settings…** in the application menu on macOS or in **Edit** on Windows and Linux to choose System, Light or Dark. The application remembers this choice. Ayu Dark displays white paper in the workspace’s dark tone and black ink in white. The same treatment preserves the hues of markers and image guides on the sheet, in thumbnails and in the image adjustment preview. Saving uses the document’s light-sheet colors regardless of the display theme. TIFF page previews and fitted backgrounds use JPEG at quality 85. Notes copies unchanged background tiles on subsequent saves. Editable ink and the original background image are stored with lossless compression.

Choose **View → Theme → System, Ayu Light or Ayu Dark** to change the theme immediately. The selected mode is shared with Settings and restored at startup. System follows the desktop appearance.

Choose **Settings… → Appearance → Language**, then **Apply** or **OK**. English, Russian and Japanese are included. The open notebook keeps its unsaved ink when the language changes.

Under **Translations**, add a catalog, edit individual messages, or import and export UTF-8 JSON. Edits to a bundled language are saved as a local override in `~/.yonaka-notes/translations/`. If the settings database location has been overridden, the translations folder is beside that database. The JSON filename identifies the local catalog. For example, importing `ru-RU.json` overrides bundled Russian. A missing message or invalid format falls back to bundled English. Keep formatting placeholders such as `%1$d` and `%2$s` when editing a message.

## Reset local settings

**Help → Reset local settings…** restores the default theme, language and notebooks folder, clears recent notebooks, saved page positions and removes local paper settings used by legacy TIFFs. Confirm to apply the reset. Your TIFFs, draft, background library and translation files are preserved. Home can rediscover notebooks in the default folder.

## About Yonaka Notes

On macOS, choose **About Yonaka Notes** from the application menu. On Windows and Linux, choose **Help → About Yonaka Notes**. The dialog shows the installed version, project link, license and credits.

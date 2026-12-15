# Yonaka Notes ・ 夜中

A desktop handwriting notebook for macOS, Windows and Linux. Write with a pen tablet or a mouse. Each notebook is a local, multipage TIFF you can open in other image viewers.

<p align="center">
  <a href="docs/images/evening-notebook.png"><img src="docs/images/evening-notebook.png" alt="A handwritten Japanese evening note with a sleeping calico cat, open in the editor" width="680" /></a>
</p>

## Get started

Download the artifact for your platform from a successful [GitHub Actions build on main](https://github.com/Saivrem/yonaka-notes/actions/workflows/test.yml?query=branch%3Amain). Sign in to GitHub to download it. The native packages include Java.

- **macOS (Apple Silicon)** — open the DMG and drag Yonaka Notes to Applications.
- **Windows (x64)** — run the MSI or extract the portable ZIP.
- **Linux (x64)** — install the DEB on Debian or Ubuntu, or extract the portable tar.gz.

Launch Yonaka Notes to see your **Home** library. If there is a recoverable draft, Notes reopens it. To go straight to a saved notebook, right-click its `.tif` or `.tiff` file and choose **Open With → Yonaka Notes** after installing the macOS app, Windows MSI or Linux DEB.

To run from source with JDK 25, see [Building Yonaka Notes](docs/building.md).

1. On **Home**, choose **New Notebook** and write on the blank page.
2. Tap the toolbar’s **Save** button or choose **File → Save** (⌘S on macOS, Ctrl+S on Windows and Linux) and give your TIFF a name. You can keep writing or return to Home while it saves.
3. Choose **Home** on the toolbar. Click the notebook’s cover to return to the page you last saved, or use the folder button to open another TIFF. Choose **Details** to see the page count, file location and size.

<p align="center">
  <a href="docs/images/library.png"><img src="docs/images/library.png" alt="Three notebook covers in the Home library grid" width="680" /></a>
</p>

Choose **Help → Report an issue** to open the new issue form for Yonaka Notes in your browser.

## Controls

| To… | Use |
| --- | --- |
| Switch the library layout | Choose **Grid** or **List** on Home. Notes remembers your choice across launches. Resetting local settings restores Grid. |
| Recover a failed save after leaving a notebook | Choose **Save As…** in the error row to write the queued changes to another TIFF. **Retry save** uses the original location. |
| Write, highlight or erase | Choose a tool after Home and Save on the toolbar. Drag the slider for stroke width and click the colour swatch for ink colour. |
| Move handwriting | Choose the dashed rectangle between the ink color and Clear Ink buttons. Drag around the ink, then drag inside the frame to move it. Clear Ink erases the framed area, dismisses the frame and keeps the selection tool active. Without a frame it clears the sheet. |
| Undo or redo | Click the curved arrows just before the divider leading to the three fit buttons. |
| Zoom | Choose **Fit Width**, **Fit Height** or **Fit Window** on the toolbar, or enter a percentage in the status bar. Use ⌘+/− (Ctrl+/− on Windows and Linux) to zoom. Hold the same modifier and scroll over the sheet to zoom around the pointer. |
| Add or switch pages | Click **+** under the thumbnails to add a sheet. Click a thumbnail to select it. |
| Reorder pages | Drag a thumbnail to the insertion line. Hold it near either end of the list to scroll. Press Esc to cancel. |
| Write calligraphy | Select **Ink brush** in the tool picker. Ease pressure while moving for a fine ending, or stop under pressure for a full one. |
| Write music, sketch or take structured notes | Under **Background preset → Worksheets**, choose **Music** for manuscript paper or tablature, or **Other** for isometric dots or Cornell notes. |
| Practice Japanese handwriting | Open **Background preset → Worksheets → Languages**. Choose a hiragana or katakana row, or use the blank kanji grid. |
| Change the paper | Choose plain, ruled, grid or dots from **Background preset**, or import an image guide. Open **Manage backgrounds…** to preview, rename, describe or remove imported guides. |

See the [notebook guide](docs/guide.md) for hiding or deleting notebooks, pen pressure, image guides, covers, drafts and TIFF layers.

## License

[GNU General Public License v3](LICENSE) · Copyright © 2026 Denis Sheviakov. [Third-party licenses and credits](src/main/dist/licenses/COMPONENTS.md).

# BoardLens 0.4.1

Native Android preview for read-only KiCad review. Android 8 or later. This build is debug signed.

## Review a project

Open ZIP accepts a local ZIP through the Android file picker, a public GitHub owner/repository, or a github.com archive URL. For private projects use Connect to GitHub and select an installed repository. See [GitHub setup](GITHUB.md). Refresh downloads the current archive for a GitHub import and keeps the previous copy on failure. The app downloads public archives from codeload.github.com. It does not send anything to an agent. The last imported archive is retained in app storage. Clear the app's data to remove it.

An empty board with a matching schematic opens in Schematic. Tap a sheet on the overview to open it. Tap the back arrow in the title or use Android Back to return. Use Files to pick the board or schematic when there are multiple designs. Matching names in the same directory are paired first. If there is a single counterpart in the same directory, it can also be paired. Verify both file names in copied references for multi-project archives. Selection uses the reference designator and the footprint path when available. Use Find for dense layouts. Tap a part, switch views and press Copy ref. Hold to mark a point even inside a footprint. Tap Area and drag to mark a rectangle. Coordinates are absolute millimetres in the respective file, not relative to the drill origin.

Pinch to zoom and drag to pan. Double tap to zoom in. In 3D drag to orbit and pan with two fingers. The 3D view estimates package heights and uses a rectangular board envelope. It does not load STEP or VRML. Do not use this preview for enclosure clearance, manufacturing or electrical sign-off.

## Scope

Modern S-expression .kicad_pcb and .kicad_sch files with embedded symbol definitions. This is a partial renderer. Hierarchical instances, alternate units, custom pads, text placement, font metrics, filled areas and unusual primitives may differ from KiCad. No legacy .sch support. Layers control drawing visibility. Selection uses bounding boxes, including hidden footprints. Archive limits are 160 MiB compressed, 96 MiB of KiCad files, 24 MiB per design and 256 design files. Large projects may need a smaller ZIP.

## Build locally

Run ./build.sh using the existing JDK 17, Android SDK 36, Build Tools 35.0.0, Gradle 8.14 and cached Android Gradle Plugin 8.11.1. JAVA_HOME, ANDROID_HOME and GRADLE can override the default paths. The script runs offline and verifies the APK signature. demo.py regenerates the bundled illustrative parser fixture. This fixture is not a production KiCad project.

## Schematic labels

Labels opens three persistent display options. Adaptive is the default. Adaptive · larger text favors a larger minimum size and can display fewer names. Original scale uses the previous renderer for checking the complete set of parsed labels.

Adaptive modes place text against the drawing and previously accepted text in sheet coordinates. Size depends on the source font, zoom, role and display density. Large symbols can use their open center for the reference and value. Select a symbol to give its labels priority. Pin names grow from their associated pin ends. Zoom in to reveal details hidden for lack of space. The viewer does not edit the project or change the coordinates used by Copy ref.

Placement uses conservative rectangles for drawing segments and estimated font extents. Closely packed pins, long net names, diagonal lines and complex symbols may suppress text. Visibility alone is not evidence that a pin, net or component is absent.

## PCB labels and sheet navigation

PCB → Labels has its own saved setting. Adaptive shows front references in mint and back references in light blue. A selected reference is gold. Tap a label to select the footprint. Labels come from the KiCad reference property or legacy fp_text reference field and remain available with silkscreen layers off. Use Original layers only to inspect actual printed text. In a crowded layout zoom in or use Find. The selected label may overlay copper if there is no free position.

In both Adaptive modes, zoom to at least 36 dp/mm to see KiCad pin functions on visible surface-mount pads. The number precedes the function. A matching trailing _number is omitted. Labels follow the pad axis and appear only when the full text fits. Pads without a named function show no extra text.

Select a footprint and switch to Schematic. BoardLens indexes the linked sheets under the paired root schematic on first use and follows the selected designator. For duplicate designators it prefers a matching footprint path, then the current sheet, then the first match. Back follows the hierarchy. No matches leave the board selection intact. Sheet files must be present in the ZIP and use relative paths. Repeated sheets use modern symbol instance references. Legacy instance tables and environment-variable paths are not resolved.

Run bash tests/run.sh to check nested sheets, repeated instances, missing references and project boundaries. Optionally add the local audio_endpoint archive path for the full index test. tests/fixture.py accepts that archive and a new output ZIP path to combine its schematic sheets with a synthetic four-footprint test board. The test data is excluded from the APK and source bundle.

Run bash tests/github.sh for offline GitHub API tests with a cached org.json JAR or set JSON_JAR to its path.

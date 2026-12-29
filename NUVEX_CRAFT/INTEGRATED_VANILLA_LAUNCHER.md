# NUVEX CRAFT AI — Integrated Vanilla Minecraft Plan

## Product decision

NUVEX CRAFT AI is the single Android application. The target experience is:

1. Open NUVEX CRAFT AI.
2. Choose a supported, lightweight Minecraft Java version.
3. Download the official game files and a compatible Java runtime into NUVEX app-private storage.
4. Show real download progress, downloaded bytes, total bytes, and verification status.
5. Press PLAY to render Minecraft inside the NUVEX application.
6. Let the AI observe rendered frames and control the game through Android-side input injection. The vanilla game profile must not require Fabric, Forge, or a gameplay mod.

## Important implementation constraints

- Do not bundle Minecraft game assets or distribute Mojang/Microsoft proprietary files in the APK. Download them through a launcher flow after the user authenticates with an account entitled to play.
- Do not fake progress. Progress must be driven by actual download byte callbacks and file verification.
- Keep downloaded files in app-private storage and reuse verified files on later launches.
- Do not use a second installed launcher app as the final product architecture.
- Do not write a replacement Minecraft engine. Integrate a launcher/runtime that is licensed for reuse and capable of running vanilla profiles.
- MojoLauncher is currently an Android application module, not a drop-in library. Its Gradle configuration, native components, manifest, assets, services, storage provider, and activity lifecycle must be integrated deliberately before changing it into an embedded module.
- MojoLauncher is LGPL-3.0. Preserve its license and notices and satisfy the corresponding-source/relinking requirements before distributing a combined APK.
- The existing NUVEX Fabric Bridge is not the target control path for the vanilla profile. Keep it isolated as an optional experiment; do not make vanilla gameplay depend on it.
- For no-mod control, implement vision capture from the in-app render surface plus an input adapter that sends normal key, mouse-look, and touch events to the game surface. Do not claim internal world-state access when only screen vision is available.

## Version selection

Do not hard-code “the oldest version.” Select a stable older Java Edition release only after checking:
- Android Java runtime compatibility,
- MojoLauncher renderer/runtime support,
- authentication and asset-download support,
- expected device memory and graphics load.

The selected version must be visible to the user before download. The launcher should support changing versions later without downloading duplicate shared assets.

## Delivery milestones

1. **Launcher integration spike:** convert or adapt the MojoLauncher app module for in-process use inside the NUVEX APK; preserve its native build and licensing requirements.
2. **Vanilla installer:** version selection, account authentication, official metadata/assets/libraries download, Java runtime setup, byte-accurate progress, checksum verification, resumable downloads, and app-private storage.
3. **Embedded game screen:** launch vanilla Minecraft in the NUVEX activity/task and render in the NUVEX screen.
4. **AI vision and input:** capture frames from the render surface and route bounded, authorized input actions to the game.
5. **Optimization and verification:** profile memory/CPU/GPU, throttle vision sampling, and test install/relaunch/offline behavior.

## Current status (2026-12-28)

- A separate MojoLauncher APK has previously been built and user-tested, but it is not the required single-app integration.
- The current NUVEX Android APK workflow succeeds, but that APK still contains the earlier launcher handoff prototype.
- The recent Fabric Bridge build failed; its status must be resolved separately. Vanilla gameplay must not depend on that mod.
- No integrated vanilla installer or embedded Minecraft runtime is claimed complete yet.


## Architecture findings verified from upstream source

- MojoLauncher is an Android application module (app_mojo), not a reusable Android library dependency. Its manifest declares its own MojoApplication, launcher activities, game activity, foreground services, document provider, resources, and native runtime integration.
- MojoLauncher currently assigns separate Android processes to the launcher (:launcher), game (:game), GUI installer (:gui_installer), and game service (:game). These are processes inside one installed Android application package; they are not separate APKs. A NUVEX single-APK product can retain internal process isolation if required for stability, while presenting one app and one user-facing screen.
- A correct integration therefore needs to use the MojoLauncher application as the runtime foundation and merge NUVEX UI/AI services into that package, rather than trying to add the Mojo application module as a normal dependency of the current NUVEX application module.
- The current NUVEX Android module still has package-visibility declarations and a PLAY handoff that launches the separate git.artdeell.mjlaunch package. This is explicitly a prototype and must be replaced in the integrated product.
- The MojoLauncher source contains downloader components and game/render activities. The integration must reuse its official version/asset download and launch lifecycle rather than implementing an incomplete parallel downloader.

## Latest CI verification

- The APK workflow triggered by this planning commit completed successfully (run 52288079468, artifact nuvex-craft-debug-apk, SHA-256 06cbfee59fbba7dd874b06533e63a02fd68be52005224cf91f15a0268deb65ba). This verifies only that the current NUVEX prototype compiles; it does not verify integrated Minecraft.
- The earlier Fabric Bridge workflow run 52286753226 failed at the Gradle build step and produced no artifact. The vanilla no-mod architecture does not depend on this Fabric mod, so it should not block the vanilla launcher milestone.
- No end-to-end single-app Minecraft download, install, embedded launch, or AI-control test has passed yet.


## Download screen implementation decision (work item 2)

- Use MojoLauncher's existing vanilla download pipeline, not a second custom downloader. The verified upstream implementation is `git.artdeell.mojo.tasks.mojson.MoJsonDownloader`; it downloads version metadata, libraries, client JAR and assets, performs file verification, extracts native libraries, and reports progress through `ProgressLayout.DOWNLOAD_GAME`.
- Use MojoLauncher's `AsyncVersionList` and `VersionSelectorDialog`/`JVersionList` for the real release catalogue. The NUVEX screen will present only vanilla release profiles by default; Fabric/Forge/Quilt install entry points are not part of the intended user flow.
- The first recommended low-resource candidate to test is Minecraft Java 1.12.2 (Java 8), but it is not yet locked as the default until the runtime and renderer are verified on the target Android device. The app must let the user choose another supported vanilla release.
- The download button must invoke the actual launcher download task and display its real progress callbacks (including bytes/files and verification). Do not simulate percentage based on elapsed time or show a fake 100% state.
- Source integration has started by pinning MojoLauncher branch `v3_openjdk` at commit `a7593f3ce1bdd8a2d0c820b59f9c7ee2f2713fc7` as a git submodule at `NUVEX_CRAFT/mojo-launcher`. `.gitmodules` preserves the upstream URL/branch; the NUVEX APK workflow now checks out recursive submodules. The NUVEX app module has not yet been converted to use the Mojo application module, so the download UI is not yet runnable from the APK.


## Follow-up structural audit (2026-12-29)

### Confirmed latest build

- Workflow run 52422080508 (run number 37), commit `c257272953c837194ee86e538174f2112730d5c0`, completed successfully. All eight substantive steps passed, including recursive submodule checkout, Android SDK setup, `assembleDebug`, APK output verification, and artifact upload.
- This confirms the current prototype APK still builds with the MojoLauncher source checked out as a submodule. It does **not** confirm that MojoLauncher is packaged into the NUVEX APK or that Minecraft can be downloaded/launched from NUVEX.

### Additional Gradle and native-build findings

- MojoLauncher root settings include `:app_mojo`, `:forge_installer`, `:NoBlocklist`, `:glfw:jni_bindings`, `:mojoexec:jni_bindings`, and `:sdl:jni_bindings`.
- `app_mojo` is an Android application plugin module using AGP 8.11.1, compile SDK 36, NDK 29.0.14206865, CMake native build, Java 8 compatibility, product flavors, and multiple signing/build types. Its build also downloads runtime/JAR dependencies and packages native components.
- The current NUVEX root uses AGP 8.7.3, compile SDK 35, and only includes `:app`. A direct module include without reconciling plugin versions, dependency repositories, native submodules, SDK/NDK and application identity is not a safe integration.
- MojoLauncher itself depends on nested native submodules (GLFW, MojoExec, SDL) and additional project modules. Recursive checkout of the top-level MojoLauncher submodule alone is not sufficient evidence that all nested native sources and dependencies build in the NUVEX workflow.
- The verified manifest uses `.MojoApplication`, several activities/services/providers, and separate internal processes for launcher/game/installer. Replacing the launcher entry point or manifest must preserve these components and authorities. Simply replacing the manifest with the current NUVEX manifest would break launcher/runtime functions.
- The current NUVEX UI remains a separate Java Activity with MJLauncher package handoff and Fabric-oriented screens. It has not yet been merged into MojoLauncher lifecycle or a single package.

### Current delivery gate

The latest CI run is green for the existing prototype only. Do not label the single-APK integration, vanilla installer, embedded game screen, AI screen capture/input, or device-level validation complete until each is implemented and independently verified. The separate MJLauncher APK remains the known working fallback and must not be removed before the integrated build is device-tested.

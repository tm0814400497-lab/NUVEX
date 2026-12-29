# NUVEX CRAFT AI — Single APK integration

NUVEX CRAFT is being rebuilt as one Android application package. The integrated build uses the MojoLauncher Android application/runtime as its base and adds the NUVEX screen, MCP service, and bridge source into that same APK.

## Intended app flow

1. Install and open **NUVEX CRAFT AI** only.
2. Press **OPEN BUILT-IN LAUNCHER / DOWNLOAD / PLAY**.
3. MojoLauncher's in-app storage/bootstrap flow opens as an internal Activity.
4. Sign in with a Microsoft account that owns Minecraft Java Edition.
5. Choose a compatible vanilla Minecraft Java version and let the launcher download the game metadata, client, libraries, assets, and required runtime to the device.
6. Launch Minecraft from the built-in launcher. The game Activity and renderer remain in the same installed APK; Android may use internal processes for stability, but no second launcher APK is required.

Minecraft game files are not bundled in the APK. They are downloaded on the device through the launcher after the user signs in. Existing launcher-managed files are reused when valid rather than being included in every APK update.

## Build layout

- `mojo-launcher`: pinned MojoLauncher source submodule (LGPL-3.0), including recursive GLFW, MojoExec, SDL and NoBlocklist source dependencies.
- `app_mojo`: the Android application/runtime module used as the final APK base.
- `android-app/app/src/main/java`: NUVEX Activity, MCP server and bridge Java sources added to the same app module through Gradle source sets.
- `scripts/integrate_mojo.py`: build-time manifest integration. It keeps Mojo's storage/bootstrap, launcher, game Activity, services and providers, while making NUVEX the app entry Activity.
- `fabric-bridge`: legacy experimental bridge; it is not required by the intended vanilla integration.

## Current integration boundary

The single-APK Gradle wiring and build-time manifest integration have been added on this branch. CI must still confirm the full native build and APK packaging. After a successful build, device tests are still required for first launch, Microsoft sign-in, download progress, local file reuse, vanilla game launch, landscape rendering, and device compatibility.

**Not yet claimed complete:** NUVEX AI reading the vanilla renderer directly and sending game input without a Fabric mod. The current MCP/Fabric preview is experimental and is not the final vanilla screen-capture/input implementation.

## Licensing

MojoLauncher is licensed under LGPL-3.0. Preserve its license notices and make the corresponding modified/source integration available when distributing builds. Minecraft assets and game binaries are obtained by the user through their own licensed account; they are not bundled into the NUVEX APK.


The integration branch also maps the nested native submodule parent directories explicitly so Gradle can resolve `:glfw`, `:mojoexec`, and `:sdl` project paths during configuration.

# NUVEX CRAFT

Android companion app and Minecraft Java client bridge prototype.

## Modules
- android-app: Android Java app with an embedded authenticated MCP HTTP endpoint and connection screen.
- fabric-bridge: Fabric client mod source intended to connect game actions/state to the companion app.

This repository does not include Minecraft game assets, binaries, or Mojang source code. Users must supply a legally obtained Minecraft Java installation and comply with the relevant launcher/mod licenses.

## Build APK
Pushes to this branch trigger GitHub Actions. The workflow builds `android-app/app/build/outputs/apk/debug/app-debug.apk` and uploads it as an artifact.

## Current implementation status
The Android companion app and MCP endpoint are a starter implementation. Game control is not considered complete until the Fabric bridge transport and in-game actions are implemented and tested on a real Android device.

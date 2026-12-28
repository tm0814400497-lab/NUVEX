# NUVEX CRAFT AI

Android landscape companion app and Fabric client bridge for Minecraft Java Edition 1.21.1.

## Architecture
- `android-app`: landscape Android companion UI, authenticated MCP HTTP endpoint, and PLAY handoff to an installed MJLauncher.
- `fabric-bridge`: Fabric client mod that publishes player state, polls queued commands, and provides the screenshot transport implementation.
- Minecraft game files and Mojang assets are not bundled. Players must obtain game files through a legitimate account and compatible launcher.

## PLAY handoff
NUVEX checks for the known MJLauncher package IDs (`git.artdeell.mjlaunch` and `git.artdeell.mjlaunch.debug`) and opens its launcher activity when found. If neither is installed, NUVEX opens the official MojoLauncher releases page. This is an app-to-app launcher handoff only: NUVEX does not yet select a game profile or start Minecraft automatically.

MojoLauncher is a separate LGPL-3.0 project. Its source and license are available at https://github.com/MojoLauncher/MojoLauncher. NUVEX does not bundle its APK or Minecraft game files.

## Target profile
- Minecraft Java 1.21.1
- Fabric Loader 0.16.x
- Fabric API 0.102.1+1.21.1
- Java 21

## Bridge connection
The Fabric mod defaults to `http://127.0.0.1:8765` and reads the access token from JVM property `nuvex.token`. Start the Android MCP server, then configure:
`-Dnuvex.endpoint=http://127.0.0.1:8765 -Dnuvex.token=YOUR_TOKEN`

The app exposes MCP at `/mcp`, and authenticated mod transport at `/bridge/state`, `/bridge/poll`, and `/bridge/screenshot`. All use the same bearer token.

## Implementation status
Implemented in source: landscape Android UI, installed-launcher detection and PLAY handoff, MCP server, player-state heartbeat, bridge online detection, queued movement/look/block actions, and screenshot upload/return path.

Not yet verified end-to-end: launcher handoff on a physical device after this update, automatic selection/launch of a Minecraft profile, automatic Fabric installation into the launcher's private game directory, screenshot delivery on-device, autonomous navigation/pathfinding, inventory inspection/control, robust command acknowledgements, full MCP Streamable HTTP/SSE interoperability, and autonomous AI gameplay. Do not describe these as complete until built and tested on-device.

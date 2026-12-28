# NUVEX CRAFT

Android companion app and Fabric client bridge for Minecraft Java Edition 1.21.1.

## Modules
- `android-app`: Android companion UI and authenticated HTTP MCP endpoint.
- `fabric-bridge`: Fabric client mod that publishes player state and polls queued commands.

Minecraft game files and Mojang source/assets are not included. Use a legitimate Minecraft Java installation and a compatible Android launcher that supports Fabric and Java 21.

## Build outputs
- Android APK: GitHub Actions workflow `Build NUVEX CRAFT APK`.
- Fabric mod JAR: GitHub Actions workflow `Build NUVEX CRAFT Fabric Mod`.

## Bridge connection
The Fabric mod defaults to `http://127.0.0.1:8765` and reads the access token from JVM property `nuvex.token`. Start the Android MCP server, copy its token, and pass:
`-Dnuvex.endpoint=http://127.0.0.1:8765 -Dnuvex.token=YOUR_TOKEN`

The app exposes MCP at `/mcp`, and authenticated mod transport at `/bridge/state` and `/bridge/poll`. Both use the same bearer token. The default loopback configuration assumes the Android companion app and Minecraft Java process run on the same device.

## Current implementation
Implemented: player state heartbeat, bridge online detection, queued movement, camera look, targeted block break request, and selected-item block placement request.

Not implemented yet: screenshot transfer, autonomous navigation/pathfinding, inventory inspection/control, robust command acknowledgements, full MCP Streamable HTTP/SSE interoperability, and device-level runtime testing. Block interactions remain subject to the active Minecraft server's permissions and game rules.

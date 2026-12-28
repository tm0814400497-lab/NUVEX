# NUVEX CRAFT AI

Android landscape companion app and Fabric client bridge for Minecraft Java Edition 1.21.1.

## Architecture
- `android-app`: landscape Android companion UI, authenticated MCP HTTP endpoint, and setup handoff to an Android Java launcher project.
- `fabric-bridge`: Fabric client mod that publishes player state and polls queued commands.
- Minecraft game files and Mojang assets are not bundled. Players must obtain game files through a legitimate account and compatible launcher.

## Android Java launcher
The app links to the MojoLauncher project releases as a separate launcher option. MojoLauncher is based on PojavLauncher and documents support for Minecraft Java and Fabric. It is not embedded in this APK and is not installed automatically by this app.

## Target profile
- Minecraft Java 1.21.1
- Fabric Loader 0.16.x
- Fabric API 0.102.1+1.21.1
- Java 21

## Bridge connection
The Fabric mod defaults to `http://127.0.0.1:8765` and reads the access token from JVM property `nuvex.token`. Start the Android MCP server, copy its token, and pass:
`-Dnuvex.endpoint=http://127.0.0.1:8765 -Dnuvex.token=YOUR_TOKEN`

The app exposes MCP at `/mcp`, and authenticated mod transport at `/bridge/state` and `/bridge/poll`. Both use the same bearer token.

## Implementation status
Implemented: landscape/immersive Android UI, launcher project handoff, MCP server, player state heartbeat, bridge online detection, queued movement, camera look, targeted block break request, and selected-item block placement request.

Not implemented or not verified: embedding a third-party launcher, automatic game download/login, automatic Fabric installation into another launcher's private profile, screenshot transfer, autonomous navigation/pathfinding, inventory inspection/control, robust command acknowledgements, full MCP Streamable HTTP/SSE interoperability, and real-device end-to-end gameplay. Do not describe these as complete until built and tested.

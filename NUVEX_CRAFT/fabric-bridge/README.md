# NUVEX CRAFT Fabric Bridge

Target: Minecraft Java Edition 1.21.1, Fabric Loader 0.16.x, Java 21.

## Build
```sh
gradle build
```
Output: `build/libs/nuvex-craft-fabric-0.1.0.jar`

## Connect
1. Start the NUVEX CRAFT Android companion server.
2. Install this mod and Fabric API into the Minecraft instance's `mods` folder.
3. Configure the Minecraft JVM with:
   - `-Dnuvex.endpoint=http://127.0.0.1:8765`
   - `-Dnuvex.token=YOUR_ANDROID_APP_TOKEN`
4. Launch a world. The mod publishes player state and polls for commands.

The Android app and Minecraft Java process must run on the same Android device for the default loopback endpoint. If they run on separate devices, configure the endpoint to the Android device's LAN address and keep both devices on a trusted local network.

This is an early control bridge. It does not include autonomous pathfinding, reliable block-breaking completion detection, screenshot streaming, or full MCP Streamable HTTP/SSE support yet.

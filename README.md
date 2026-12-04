# LegionVoice Android

Native Android voice-room client for LegionGames, using the existing WebSocket signaling server and WebRTC audio peer connections.

- Endpoint: `wss://voice.LegionGames.ir/ws`
- Room IDs: 1–48 letters, digits, `_`, or `-`
- Authentication: JWT from the existing LegionGames authentication system
- Audio: WebRTC peer connections, microphone mute, deafen, and push-to-talk
- Min Android: 6.0 (API 23)

## Build

Open this folder in Android Studio (JDK 17), sync Gradle, then Build > Build APK(s). Or run:

```bash
./gradlew assembleDebug -PvoiceWsUrl=wss://voice.LegionGames.ir/ws
```

See `docs/SERVER-CONTRACT.md` for deployment requirements and known limitations.

**Network note:** STUN is configured. A TURN server is strongly recommended for dependable connectivity across mobile networks and restrictive NATs. A valid JWT is required; this app does not contain a login/token-issuing endpoint.

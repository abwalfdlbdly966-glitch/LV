# LegionVoice server contract

The Android client targets `wss://voice.LegionGames.ir/ws` and uses the existing Node.js signaling contract:

1. Client sends `{type:"auth", token:"JWT"}`; server verifies JWT and replies `{type:"auth-ok", id}`.
2. Client sends `{type:"join", room:"room-id"}`; server replies `{type:"joined", room}`.
3. Peer discovery uses `peer-joined` and `peer-left` messages.
4. WebRTC signaling is relayed as `offer`, `answer`, and `ice-candidate` messages with `to` and `data` fields.
5. Mute/deafen/PTT state is sent as `{type, value:boolean}`.

## Important deployment requirements

- DNS `voice.LegionGames.ir` must resolve to the VPS and TLS must be valid for that hostname.
- Reverse proxy must forward WebSocket upgrades to the Node process on port 8787 and preserve `/ws`.
- The backend JWT secret and token issuer must match. This client does not invent or mint JWTs; provide a valid token from the existing authentication system.
- STUN servers are configured for initial connectivity. For reliable connections across restrictive NAT/mobile networks, deploy a TURN server (for example coturn) and add its authenticated UDP/TCP/TLS ICE URLs and credentials to `VoiceClient.java`. STUN-only calls can fail on some networks.
- Server must broadcast `peer-left` on disconnect (the supplied server should be checked for this event name; client currently listens for it).
- The supplied server source did not implement room passwords; the Android app therefore does not present a room password field.

## Build

`./gradlew assembleDebug -PvoiceWsUrl=wss://voice.LegionGames.ir/ws`

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

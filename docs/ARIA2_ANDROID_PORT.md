# aria2 Android download client integration

## Decision

Use aria2 as Fishbowl's headless torrent download service instead of Transmission or qBittorrent-nox. Radarr and Sonarr both expose an Aria2 download-client implementation; a custom bridge is not required. This corrects the earlier assumption that an integration bridge would be needed.

References:
- Radarr supported download clients: https://wiki.servarr.com/radarr/supported (lists Aria2)
- Radarr download-client configuration: https://radarr.video/docs/download_clients
- Sonarr download-client configuration: https://wiki.servarr.com/sonarr/supported (Aria2)
- aria2 manual: https://aria2.github.io/manual/en/html/aria2c.html

## Service contract

- Stable Fishbowl service ID: `aria2`
- Binary: `$PREFIX/bin/aria2c`
- RPC listener: bind to loopback only (`127.0.0.1`), port `6800`. Fishbowl health checks use authenticated JSON-RPC at `/jsonrpc`; Radarr/Sonarr use their native XML-RPC client at `/rpc`.
- Require a generated RPC secret token. Never expose unauthenticated RPC on LAN.
- Enable BitTorrent and DHT as needed; set explicit download and session paths.
- Use a single shared downloads root readable by Radarr and Sonarr. Preserve the existing Fishbowl media root and per-app category conventions.
- AriaNg is optional UI; it is a static web frontend and must not be a service prerequisite. It must use the token and connect only to the local RPC endpoint.
- Arr clients should be configured as Aria2 (`Aria2Settings`), with host 127.0.0.1, port 6800, XML-RPC path `/rpc`, SSL disabled, the same secret token, and a per-app download directory. The verified Radarr/Sonarr settings fields are `host`, `port`, `rpcPath`, `useSsl`, `secretToken`, and `directory`.

## Runtime packaging gate

The current Fishbowl prefix has OpenSSL 3 SONAMEs (`libssl.so.3`, `libcrypto.so.3`). Do not assume any downloaded Termux package matches. Before shipping:
1. Pin an Android/Bionic ARM64 aria2 package build and all dependency package versions.
2. Inspect every ELF executable/shared object with `readelf -d`; verify all `DT_NEEDED` SONAMEs resolve inside Fishbowl's prefix.
3. Verify RUNPATH/RPATH does not point at `/data/data/com.termux/files/usr`.
4. Verify the actual process launches through Fishbowl's service environment with no missing libraries.
5. Record checksums, source revisions, licenses and build provenance.
6. Measure idle and active memory on the Realme Pad.

The known Termux aria2 package dependency closure includes OpenSSL, c-ares, libxml2, zlib and libc++; validate the exact version rather than copying only `aria2c`. Do not create fake SONAME symlinks.

## Code integration work required

Transmission-specific paths in `MediaServiceManager.java` must be replaced as a coherent service integration, not a string rename:

- Default service manifest, service ID, port 6800, health endpoint and web UI path.
- Installed detection for `aria2c`.
- Process launch arguments and environment; use a private session file and explicit config paths.
- Readiness check that authenticates with the JSON-RPC token and verifies `aria2.getVersion` / `aria2.getGlobalStat`.
- Graceful stop through authenticated `aria2.shutdown`, with bounded process termination fallback.
- Process cleanup, zombie-port recovery, LMK revival order, and companion-stack start/stop ordering.
- Replace Transmission session-limit tuning with aria2-specific settings; do not retain Transmission RPC code.
- Replace Radarr/Sonarr/Lidarr auto-wiring with their native Aria2 client schema. Confirm exact implementation name, settings contract, fields, category mapping and completed-download behavior against the shipped Arr versions/API.
- Keep qBittorrent and Transmission legacy config/data intact during transition; no automatic deletion or download relocation.
- Update README, service icons/labels, health tests, lifecycle tests, and download-client wiring tests.

## Functional acceptance tests

1. aria2 starts with RPC bound only to loopback and rejects requests without the token.
2. Radarr test connection succeeds and adds a torrent.
3. Sonarr test connection succeeds and adds a torrent.
4. Category and download path values are correctly applied per Arr app.
5. Both apps observe progress and completion, then import the finished media from the shared path.
6. Restart and force-stop recovery do not lose session/resume state.
7. Stop flushes state and exits within a bounded timeout.
8. Jellyfin playback remains stable while a download is active.
9. Idle/active RAM, CPU, storage I/O and battery impact are measured on the Realme Pad.

## Implementation status (2026-12-19)

Committed on `feat/aria2-download-client`: authenticated localhost JSON-RPC health/shutdown client; private RPC token and persistent config/session generation; service registry, installed-binary detection, process start/stop, health checks and port recovery; native Arr download-client registration using the verified `Aria2Settings` contract (`/rpc`, token, per-app directory); localhost/token unit tests; and CI branch filtering.

Still incomplete: the Fishbowl-compatible ARM64 `aria2c` executable and dependency closure have not been built or packaged. The service remains NOT_INSTALLED until `usr/bin/aria2c` exists. CI results are pending; no APK build or device test is claimed. Arr integration is not yet device-verified. Transmission data/config remains untouched and the existing Transmission service is preserved.

The earlier `feat/qbittorrent-nox` branch remains intact as an audit trail.

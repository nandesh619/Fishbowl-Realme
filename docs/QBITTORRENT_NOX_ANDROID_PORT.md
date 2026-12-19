# qBittorrent-nox Android porting notes

## Scope

Replace the optional Transmission download-client service with qBittorrent-nox on the dedicated `feat/qbittorrent-nox` branch. Keep Jellyfin, Radarr, Sonarr, Prowlarr and their lifecycle behavior unchanged. Do not alter the existing `realme-pad` branch or the independent low-memory pull request.

## Findings from the current Fishbowl implementation

Transmission is not isolated to one service manifest. The current code has Transmission-specific behavior in:

- `MediaServiceManager.registerDefaultManifests()` (service ID, binary path, port 9091 and RPC web path).
- `ManagedService.isInstalled()` (hard-coded executable check).
- Start process construction and `TRANSMISSION_WEB_HOME` environment setup.
- Readiness handling (HTTP 409 is accepted as a Transmission CSRF challenge).
- Graceful stop (Transmission session-close RPC).
- Process cleanup, zombie-port recovery, LMK revival order and companion stack start/stop order.
- Radarr, Sonarr and Lidarr auto-wiring (Transmission implementation/config contract and URL base).
- Transmission-specific configuration sanitization and session-limit tuning in `MediaStorageManager`.
- README endpoint/runtime table and service description.
- Unit tests asserting Transmission's HTTP 409 readiness behavior.

A safe replacement must update these together. Simply changing the executable path or service display name would leave broken lifecycle and Arr integration paths.

## qBittorrent-nox target contract

- Service ID: `qbittorrent`
- Executable: `$PREFIX/bin/qbittorrent-nox`
- Web UI/API: loopback only, port `8080` by default.
- Arr download-client implementation/config contract: `qBittorrent` / `qBittorrentSettings`.
- Keep a stable downloads directory shared with Radarr and Sonarr.
- Configure a dedicated Web UI username/password; never expose the Web UI without authentication.
- Health check should use qBittorrent's Web API login/authenticated endpoint rather than Transmission's HTTP 409 behavior.
- Stop through the qBittorrent Web API where possible, then bounded process termination fallback.
- Preserve existing user download data. Do not delete or silently migrate Transmission resume/config data during the client switch.

## Packaging risk — must be resolved before enabling the service

The Fishbowl runtime does not currently ship an identified qBittorrent-nox package or a package-install workflow. The Termux qBittorrent-nox package is built for Termux/Android ARM64, but its current dependency closure includes Qt 6, libtorrent-rasterbar, OpenSSL and zlib; Qt's network library may also require the Kerberos GSSAPI runtime. These libraries are not proven to exist in Fishbowl's extracted prefix. A Termux binary must not be copied in alone.

The currently diagnosed Fishbowl prefix has OpenSSL 3 SONAMEs (`libssl.so.3` and `libcrypto.so.3`). Any package artifact must be checked with `readelf -d` and a dependency-resolution test against the exact Fishbowl prefix before release. Do not create fake SONAME symlinks. Verify all transitive `DT_NEEDED` entries and RUNPATH/RPATH.

The package's Qt/libtorrent memory cost must also be measured on the Realme Pad. qBittorrent-nox is not assumed to be lighter than Transmission.

## Implementation gates

1. Produce a reproducible ARM64 Android/Bionic package set and record exact versions, checksums, licenses and dependency closure.
2. Verify the executable starts in Fishbowl's private prefix with no missing libraries and no hard-coded `/data/data/com.termux` paths.
3. Implement the qBittorrent service manifest, process lifecycle, health check, authenticated Web API, and safe stop behavior.
4. Replace Transmission-specific Radarr/Sonarr/Lidarr wiring with the qBittorrent download-client schema and category/path mapping.
5. Add migration behavior that preserves downloads and does not erase Transmission data.
6. Update lifecycle, health, download-client wiring and uninstall tests plus documentation.
7. Build and run CI; then validate on the Realme Pad with Jellyfin and Arr services, measuring idle/active RAM.

## Current status

Branch created from `realme-pad`. This note records the repository audit and packaging gate. No service code, runtime binaries, existing branch, device installation or user data have been changed yet.

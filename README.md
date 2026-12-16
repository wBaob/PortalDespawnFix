# PortalDespawnFix 1.0.2

Temporary distance-despawn protection for mobs crossing Nether portals. A far-away survival player in the receiving dimension can otherwise cause immediate removal on a two-dimensional farm. By default, it protects zombified piglins, wither skeletons and creepers in either direction for 600 game ticks (30 seconds at 20 TPS). No receiving player is required to grant protection.

## Verified scope

Built with Microsoft OpenJDK 25.0.5.1, Gradle 9.5.1 and compileOnly Paper API 26.2.build.135-stable. Real portal smoke tests passed on Paper 26.2 build 135 and Leaf 26.2 build 137 without players. On Leaf 26.2 build 137, wither skeletons and creepers crossed from the Nether and survived with protection enabled and a survival player 500 blocks away. Both despawned on arrival in the control run. High-throughput farm performance still requires staging validation. Other versions, Folia and hot plugin reloaders are unsupported.

## Install and build

[Download PortalDespawnFix 1.0.2 JAR](https://github.com/wBaob/PortalDespawnFix/releases/download/v1.0.2/PortalDespawnFix-1.0.2.jar)

1. Stop the server and back up worlds. Remove conflicting portal persistence plugins using their cleanup instructions.
2. Place PortalDespawnFix-1.0.2.jar in plugins and start with Java 25. No client mod, runtime download or library plugin is needed.
3. Check /pdfix status. Edit plugins/PortalDespawnFix/config.yml and use /pdfix reload. Test both directions before opening a farm.
4. To build locally run `./gradlew clean build` (Windows `.\gradlew.bat clean build`). Find the artifact in build/libs. Java assertions run via the unit task attached to check. CI uploads the same JAR.

## Configuration

See [config.yml](src/main/resources/config.yml). All listed fields are required. Use YAML booleans, integers and lists of strings. Duration 1–72000. Refresh restarts the countdown on each qualifying reentry. With refresh off the original deadline stands. Only cross-world Nether portals are supported. End portals and gateways never grant protection.

Entity modes whitelist and blacklist use Bukkit Mob enum names. An empty blacklist allows every Bukkit Mob type and can affect mob-cap behavior for more species. World names are exact and case-sensitive, can refer to unloaded worlds and must match at both endpoints. Mode all ignores both lists. Other modes use only the named list. Unknown YAML keys are ignored. Invalid known values reject reload atomically. Invalid startup configuration disables new grants until corrected.

The maximum is 1–200000 loaded protections, with a separate same-size pending limit. Set warning threshold between 1 and maximum. Warnings share a 30 s throttle. Capacity rejects excess grants without killing anything. A returning unloaded marker that cannot fit is released. Lowering the limit does not evict existing loaded entries. Reload retains deadlines, clears incomplete intents and resets runtime switches from disk.

## Commands

Use /portaldespawnfix or /pdfix. Permission suffixes below follow portaldespawnfix. All privileged nodes default to operators. Admin includes all children.

|Subcommand|Permission suffix|Effect|
|---|---|---|
|help|public|Usage|
|status|status|Flags, duration, loaded count, deadlines and pending intents|
|reload|reload|Read and validate disk configuration|
|enable / disable|admin|Start or stop new grants in memory. Existing ones drain normally|
|stats / stats reset|stats|Read or reset local counters including peak|
|debug on / debug off|debug|Toggle per-grant logs until reload or restart|
|inspect [uuid]|inspect|Loaded mob by UUID or player target within 12 blocks|
|cleanup|cleanup|Release loaded markers immediately. Normal despawn can resume|

Counts are local and volatile. Portal events count uncancelled Nether mob attempts at MONITOR, including filtered attempts. Grants count new windows, renewals count refreshes, expired counts observed expiry including reconciliation, skipped includes unmatched intents, limits and errors count operational failures. A pickup, death, unload or manual cleanup can end tracking without an expiry. These numbers cannot measure prevented despawns.

## Behavior and risks

The [reference project](https://modrinth.com/plugin/portaldespawnfix) describes a short persistence timeout. This independent implementation adds destination confirmation, UUID deadlines, saved expiry, filters, limits, inspection and administrative controls. One tick-end listener drains due entries. No per-mob tasks, global scans, extra tickets or changes to damage, loot, AI or spawn settings.

**Mob cap changes indirectly.** Persistent mobs are excluded from ordinary counting. More mobs may spawn. Protection does not ensure activation, chunk loading or transport. A stalled farm can collect mobs until expiry. Vanilla equipment pickup and custom names can retain persistence. A plugin writing the same bit cannot be reliably distinguished. Read [architecture and failure modes](docs/ARCHITECTURE.md) before deploying.

## Safe removal

Set enabled to false in the file, reload, stop feeding the farm and run /pdfix cleanup. Keep the plugin installed through the longest prior window (up to 72000 primary-world game ticks). Revisit all relevant portal and storage chunks with the plugin installed so saved markers are reconciled. Repeat cleanup and inspect samples. Stop cleanly, back up and remove the JAR only after verifying coverage. Zero loaded entries cannot prove offline chunks are clean. Removing early can leave persistent mobs indefinitely. Reinstall with the same name and grants disabled, then load affected chunks to recover.

See [tests](docs/TESTING.md), [capacity results](docs/BENCHMARKS.md), [changes](CHANGELOG.md) and [MIT license](LICENSE).

## Optional portal cooldown bypass

Set `portals.skip-mob-cooldown: true` and run `/pdfix reload`. An eligible mob must fully leave the arrival portal for at least one server tick before its cooldown clears. It can then enter any portal, including the arrival portal. Mobs that stay inside a portal keep their cooldown. The setting defaults to false and uses the existing entity and world filters.


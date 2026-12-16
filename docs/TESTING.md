# Validation report

## Executed locally

Windows, Java 25.0.5.1. Gradle clean build runs a dependency-free assertions harness covering boundary ticks, refresh on/off, replacement at capacity, duplicate removal, ordering, 100000 replacements of one UUID, 20000 tied expirations and five rates. See [capacity results](BENCHMARKS.md). JAR listing checked for plugin.yml, config.yml, entry point and absence of bundled server API. GitHub Actions has not run remotely.

Both servers used disposable local flat worlds, no connected players and a separate test helper. It temporarily held portal chunks loaded and disabled natural spawning for isolation. The distributed plugin does neither. These runs establish actual transfers and flags, not survival against a distant player.

|Server|Observed|
|---|---|
|Paper 26.2 #135|Both directions. Same UUIDs in opposite worlds. 572 then 482 ticks left across config reload. At sample 660 both removable, two expirations, empty index, zero recorded errors.|
|Leaf 26.2 #137|Same two-direction results with the default 600 ticks and reload.|
|Leaf #137 second run|35 ticks. Cancelled mob stayed removable in Nether. Already persistent mob stayed persistent without a grant. Custom-named arrival retained persistence after expiry. Lethal damage removed a protected mob. Return through a real portal renewed once and expired in Nether. Three grants, one renewal, two expirations, empty index and zero handler errors. Disable and cleanup invoked on empty index.|

The second run used a test-only cooldown reset and repositioning inside the destination portal to accelerate reentry. The name was applied through the API. A prior launch attempt conflicted with the Paper port and was repeated on a separate port. See filtered [server evidence](evidence.txt).

## Reproduction and remaining acceptance matrix

Use a disposable world, backup and identical server settings for controls. Build linked 2×3 portal interiors near x=0, y=80, z=0 in both dimensions. Provide safe platforms, avoid collection damage for survival checks, and record UUID, world, flags, loaded state and /pdfix stats before and after. In a harness, spawn a ZOMBIFIED_PIGLIN inside each portal at (0.5,80,0.5), set removeWhenFarAway true for the ordinary control, and allow normal portal processing. Check at 30, 120 and 660 ticks. Reload at tick 60. Repeat with 35 ticks and separate mobs for the cases above. Never simulate a transition by calling the event listener.

The following additional checks remain open unless covered above.

1. Run with one real AFK player in Nether using natural spawns. Repeat with a survival player at 32, 500 and 5000 blocks in Overworld and multiple distant players. Compare against disabled runs, record chamber arrivals, first destination tick, hard despawn and normal behavior of outside controls. Verify both directions without helper tickets. Distinguish unload from removal.
2. Block the chamber, test expiry with players distant, then reopen. Compare mob caps, per-player spawning, loot and XP. Exercise cramming, fall damage and melee. Use susceptible types for fire and lava.
3. Unload destination after crossing, reload before and after deadline, unload the world and restart with a saved marker. Verify remaining primary-clock time and no stale bit. Repeat a clean stop, abrupt test-world restart and staged uninstall from README.
4. Test real name tags, equipment pickups, overlapping persistence plugins, a late teleport cancellation and redirected destinations. Confirm no cancelled grant. Test refresh disabled, filters, non-Nether portals and malformed reload while active.
5. Set maximum and threshold to two. Admit three mobs, confirm two protected and the third untouched. Disable mid-window, verify expiry, then repeat with cleanup and check no direct kills. Profile following BENCHMARKS.md. Test permissions with non-operators.

## Portal cooldown bypass on Leaf 26.2

With 1.0.2 and the option enabled, all three default mob types arrived with 299 ticks remaining, left the arrival portal, and entered a separate portal two ticks later with zero cooldown. All returned to the Nether. The fixture used same-world repositioning, disabled AI and kept portal chunks loaded. Leaf handled both dimension changes.

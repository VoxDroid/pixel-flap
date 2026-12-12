# Pixel Flap

**Pixel Flap** is an offline 16-bit arcade flyer for Android built with Kotlin, Jetpack Compose, custom Canvas pixel art, Room persistence, and real-time synthesized chiptune music and sound effects.

## Highlights & Gameplay

- **Living 16-Bit Biomes (Sunlit to Storm)**:
  - **Sunlit Citadel**: Cerulean daytime skies, floating islands, mossy limestone pillars, and thermal updraft wind columns.
  - **Amber Canyon**: Vermilion sunset skies, carved sandstone mesas, copper trim, drifting dust, and crumbling masonry barriers.
  - **Storm Foundry**: Slate storm skies, angled pixel rain, subtle storm flashes, riveted steel-and-brass columns, and tesla arc gates.
  - **Aurora Summit**: Starlit arctic skies with swaying jade aurora ribbons, drifting snow, and faceted frost crystal pillars.
- **Tactile Flight Controls**:
  - **Tap Sky**: Flap upward with responsive squash-and-stretch physics.
  - **Swipe Right / DASH**: Burst forward with brief invulnerability, camera recoil, and micro-hitstop to smash destructible masonry barriers.
  - **Swipe Down / DIVE**: Execute a rapid **Dive-Slam** to slice low coin lanes, crush wooden crates, and launch skyward off brass **Bounce Pads** for bonus combo and coins.
  - **Combo Rings & Power-Ups**: Fly through spinning brass aerial rings and collect **Aegis Shield**, **Coin Magnet**, **Chrono Slow**, and **2x Gold Rush** orbs to charge **Fever Overdrive**.
- **Four Biome Boss Sectors**: Battle *Sky Galleon Hawk*, *Canyon Golem*, *Volt Leviathan*, and *Frost Wyrm*. Bosses track your altitude while charging their visor beam, lock aim just before firing, and expose orbiting energy cores for direct hits.
- **Difficulty Modes**: Switch between **CHILL** (wider gaps, slower pace, free starter shield), **ARCADE** (balanced classic pace), and **TURBO** (high speed, +50% coins).
- **Procedural 16-Bit Chiptune Music & SFX**:
  - Real-time 3-voice PCM chiptune soundtrack (duty-cycled square lead, triangle bassline, and LFSR retro percussion) dynamically adapting across Title, Flight, Fever Overdrive, and Boss battles.
  - Pre-cached retro `.wav` sound effects for Flap, Dash, Dive-Slam, Bounce Pad, Combo Ring, Biome Shift, Smashes, and Boss encounters.
- **Daily Seeded Run**: Deterministic daily obstacle course (`YYYYMMDD`) with fixed ARCADE fairness, Bronze/Silver/Gold/Platinum medals, and one-time daily coin payouts.
- **Hangar (Chassis, Workshop, Bounties)**:
  - **Chassis**: 6 handcrafted 16-bit silhouette birds (*Sky Robin*, *Brass Falcon*, *Sunfire Finch*, *Storm Crow*, *Frost Owl*, and *Royal Phoenix*).
  - **Workshop**: Permanent upgrades for **Dash Capacitor**, **Dive Thruster**, **Chrono Coil**, and **Aegis Core**.
  - **Bounties**: Three rotating offline missions covering coins, smashes, dive bounces, rings, combos, scores, dashes, and boss clears.
- **Low-End Device Eco Mode (`ECO`)**: Optional low-power switch reducing weather and particle budgets and disabling afterimages and hitstop for smooth battery-friendly play.

## Architecture

- `com.example.game`: `GameEngine`, `BiomeDirector` (biome palettes, smooth crossfades, weather), `BiomeBackdropRenderer` (world-locked multi-layer parallax skies, landmarks, and scrolling terrain), `PixelArtRenderer`, and `GameModels`.
- `com.example.audio`: `ChiptuneMusicEngine` (3-voice `AudioTrack` PCM synthesizer) and `ChiptuneAudioEngine` (`SoundPool` `.wav` effects).
- `com.example.data`: `ArcadeProgression`, `SkinCatalog`, `ArcadeRepository`, and `ArcadeDatabase` (Room v3 with `MIGRATION_1_2` and `MIGRATION_2_3`).
- `com.example.ui`: `ArcadeViewModel`, `ArcadeComponents` (tactile 16-bit cartridge panels, buttons, switches, badges), `GamePlayfieldScreen`, `PlayfieldModals`, `HangarScreen`, `RecordsScreen`, and bundled `Press Start 2P` + `Silkscreen` fonts.

## Build & Requirements

- **Min SDK**: 24 (Android 7.0)
- **Target / Compile SDK**: 36
- **Java / Kotlin**: JDK 21 (required for Android SDK 36 & Robolectric tests)
- **Offline Ready**: No API keys, accounts, or network permissions required.

Build a debug APK locally with:

```bash
./gradlew :app:assembleDebug
```

## Automated Test Suite (31 Tests)

Run all unit, Robolectric Compose UI, break, and stress tests locally with:

```bash
./gradlew :app:testDebugUnitTest
```

- `GameEngineCoverageTest`: Core flight physics, boss laser tracking & lock-on, core respawns, scoring tiers, breakable walls, laser gates, Dive-Slam bounce pads, updrafts, all 4 power-ups, upgrades, Fever Overdrive, and biome transitions.
- `DataAndAudioCoverageTest`: Progression enums, daily seed calendar, all 8 bounty metrics, legacy skin ID normalization, Room migrations (`1→2→3` and `2→3`), and audio/music engine safety.
- `GameStressAndBreakTest`: Non-finite/extreme delta & viewport fuzzing, 25 FPS lag-spike anti-tunneling, invalid-phase & 100× restart leak checks, 10,000-frame Turbo marathon, 3,000-frame Eco-mode endurance, concurrent music toggling, and 500-run Room DB stress testing.
- `ExampleRobolectricTest`: End-to-end Jetpack Compose UI navigation, Daily Run launch, Hangar tabs, Records, Pause/Retry/Menu modals, and compact layout bounds verification.

## CI / CD (GitHub Actions)

- **Continuous Integration (`.github/workflows/ci.yml`)**: Runs automatically on pushes and pull requests to `main`/`master`, executing all 31 unit/Robolectric/break/stress tests, Android Lint, and building a downloadable Debug APK artifact along with test and lint reports.
- **Release Deployment (`.github/workflows/release.yml`)**: Triggered by pushing a version tag (e.g., `git tag v1.0.0 && git push origin v1.0.0`) or manually via *Actions → Android Release CD*. Gates on tests and lint, then publishes a GitHub Release with attached artifacts.
  - To enable signed release **APK + AAB** builds, add these repository secrets under *Settings → Secrets and variables → Actions*:
    - `KEYSTORE_BASE64`: Base64-encoded `.jks` upload keystore (alias `upload`)
    - `STORE_PASSWORD`: Keystore password
    - `KEY_PASSWORD`: Key password
  - Without signing secrets configured, the workflow falls back to publishing a prerelease with the Debug APK.

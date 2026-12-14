# BingoKingo's Plugins

Multi-provider [PipePipe](https://github.com/InfinityLoop1308/PipePipe) plugin monorepo.

Each Gradle module packages one independent `.ppp` plugin containing one `StreamingService`. Shared `tools`, `build.gradle`, `settings.gradle`, `.github`, signing and `build/repo/index.json` are repository-wide.

## Providers

| Plugin | Module | Directory |
| ------ | ------ | --------- |
| StreetVoice | `streetvoice` | `streetvoice/` |
| BitChute | `bitchute` | `bitchute/` |
| Rumble | `rumble` | `rumble/` |
| Apple Podcasts | `applepodcasts` | `applepodcasts/` |
| Crunchyroll | `crunchyroll` | `crunchyroll/` |
| Red Bull TV | `redbulltv` | `redbulltv/` |
| Kick | `kick` | `kick/` |
| Nebula | `nebula` | `nebula/` |
| Patreon | `patreon` | `patreon/` |
| TED Talks | `tedtalks` | `tedtalks/` |
| CuriosityStream | `curiositystream` | `curiositystream/` |
| Radio Browser | `radiobrowser` | `radiobrowser/` |
| Mixcloud | `mixcloud` | `mixcloud/` |
| FOSDEM | `fosdem` | `fosdem/` |
| Internet Archive | `internetarchive` | `internetarchive/` |
| NASA+ | `nasaplus` | `nasaplus/` |
| Odysee | `odysee` | `odysee/` |

## Supported interfaces and kiosk columns

Legend: ✅ implemented | ❌ not implemented | 🔒 login or subscription required | ⚠️ upstream unstable or blocked in local probes (verify on device)

| Plugin | Search | Channels | Playlists | Playback | Comments | Kiosk columns | Settings | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| StreetVoice | ✅ | ✅ users | ✅ playlists | ✅ | ✅ | `類型` (all genres), `熱門類型` (default, realtime chart) | — | 21 browse categories and chart genre pages merged into two columns |
| BitChute | ✅ | ✅ channels | ❌ | ✅ | ❌ | `Trending`, `Featured` | `allow_nsfw` | |
| Rumble | ⚠️ | ✅ channels | ❌ | ✅ | ❌ | `Trending` | — | Local search returned 403; verify on device |
| Apple Podcasts | ✅ podcasts and episodes | ✅ podcasts | ❌ | ✅ audio | ❌ | `Trending`, `Featured` | `allow_explicit`, `country_code` | |
| Crunchyroll | ✅ | ✅ series | ✅ seasons | ⚠️ DASH/Widevine | ❌ | `Trending`, `Featured`, `Recently added` | `locale` | Anonymous token verified locally; DRM playback depends on the client |
| Red Bull TV | ⚠️ | ✅ events and athletes | ✅ shows and collections | ✅ HLS | ❌ | `Trending`, `live`, `Featured` | `locale` | Local search returned 403; verify on device |
| Kick | ✅ | ✅ channels | ❌ | ✅ live and VOD | ❌ | `Trending`, `Featured` | `language` | |
| Nebula | ✅ | ✅ channels | ✅ | 🔒 subscription/token | ❌ | `Trending`, `Featured`, `Recently added` | `include_podcasts` | Search and home returned 200 locally |
| Patreon | 🔒 | 🔒 creators | ✅ collections | 🔒 | ❌ | `Trending`, `Featured` (after login) | `include_nsfw`, login (`session_id`) | Anonymous access returned 403 |
| TED Talks | ⚠️ Zenith retired (410) | ✅ speakers | ✅ playlists and topics | ✅ HLS/MP4 | ❌ | `Trending`, `Featured` | `language` | Trending uses GraphQL home; Featured uses search |
| CuriosityStream | ✅ | ✅ categories and series | ✅ series | 🔒 preview/subscription | ❌ | `Trending`, `Featured`, `Recently added` | `results_limit` | Popular queries returned results locally |
| Radio Browser | ✅ | ✅ countries | ❌ | ✅ live audio | ❌ | `Trending`, `Recently added`, `Radio` | `country_code` | |
| Mixcloud | ✅ | ✅ users | ✅ playlists | ✅ HLS/audio | ❌ | `Trending`, `Featured`, `Recently added` | `results_limit` | GraphQL search returned 200 locally |
| FOSDEM | ✅ | ✅ years and speakers | ✅ years, tracks, rooms and types | ✅ MP4/WebM | ❌ | `Trending`, `conferences`, `recent` | `edition_year` | |
| Internet Archive | ✅ | ✅ creators and uploaders | ✅ collections | ✅ | ✅ reviews | `Trending`, `Recently added`, `Featured` | `sort_order` | |
| NASA+ | ✅ | ✅ series, topics and home | ✅ series | ✅ HLS including live | ❌ | `Trending`, `live`, `Featured` | `results_limit` | |
| Odysee | ✅ | ✅ channels | ✅ published playlists | ✅ HLS/MP4 | ❌ | `Trending`, `Featured`, `Recently added` | `allow_mature_content` | Private collections require login; not preconfigured |

Kiosk IDs use PipePipe built-in names such as `Trending`, `Featured`, `Recently added`, `live`, `Radio`, `conferences` and `recent`, so the client translates them into the device language. StreetVoice uses the custom Traditional Chinese IDs `類型` and `熱門類型`; its 21 browse categories and genre chart pages are merged into those two columns. Every service registers a dedicated kiosk link handler that round-trips the ID unchanged, so non-ASCII and spaced IDs never get URL-encoded before kiosk lookup. Plugin icons are transparent silhouettes on a transparent background so the host tint does not render them as solid blocks.

Local verification (2026-12-13, direct curl/python probes): StreetVoice charts and browse pages, Apple, Kick, Nebula, Crunchyroll (token and search), Mixcloud, RadioBrowser, FOSDEM, Internet Archive, NASA+, Odysee and BitChute all returned 200 with results. TED Zenith search is retired (410; Trending now uses GraphQL and returned 200), Patreon anonymous access is 403 (login is wired), and Red Bull/Rumble returned 403 locally and need device verification.

## Build

Requires JDK 25, Android SDK `build-tools;37.0.0`, Android `platforms;android-36`, and `sdk.dir` in `local.properties` or `ANDROID_HOME`. The `tools` tests need no Android SDK, but packaging does.

```bash
./gradlew test
./gradlew assembleRepo
```

Output packages are `build/repo/<module>-<versionCode>.ppp`.

`build/repo` may contain older packages; inspect `index.json` after running `:tools:index`.

Full generated repository:

```bash
./gradlew :tools:genKey      # once; creates signing.key, keep it secret, never commit it
./gradlew :tools:index
```

```bash
./gradlew :streetvoice:pluginPackage
./gradlew :bitchute:pluginPackage
./gradlew :rumble:pluginPackage
```

Use the same permanent Ed25519 key for every release. `pluginId`, `name`, `versionCode`, `versionName`, `apiVersion`, `author`, `entryClass`, `legacyServiceId`, `issueUrl`, `description`, `icon`, `settings`, `login`, `theme`, `nsfw`, `source`, `package`, `publicKey`, `sha256` and `signature` rules are in PipePipe `PluginManifest`.

Omit `legacyServiceId` for new services.

Do not commit `signing.key`, `*.key`, `local.properties`, tokens, cookies, or generated `build/` output.

## Add a module

1. Create `<provider>/src/main/java/...`, `<provider>/src/main/resources/plugin.json` and an optional icon.
2. Add `include '<provider>'` in `settings.gradle`.
3. Add `'<provider>'` to `pluginProjects` in `build.gradle`.
4. Keep `plugin.json.name == StreamingService.name`, `pluginId` permanent, `entryClass` correct, and `versionCode` increasing.
5. Add tests, a provider README section and license attribution.
6. Run `compileJava`, `test`, `pluginPackage`, `assembleRepo`, `tools:genKey` and `tools:index`.

License GPL-3.0; preserve copyright and attribution for code transplanted from other GPL-compatible projects.

# PipePipe Plugins

Multi-provider [PipePipe](https://github.com/InfinityLoop1308/PipePipe) plugin monorepo.

Each Gradle module packages one independent `.ppp` plugin containing one `StreamingService`. Shared `tools`, `build.gradle`, `settings.gradle`, `.github`, signing and `build/repo/index.json` are repository-wide.

## Providers

| Plugin | Module | Directory |
| ------ | ------ | --------- |
| StreetVoice | `streetvoice` | `streetvoice/` |
| BitChute | `bitchute` | `bitchute/` |
| Rumble | `rumble` | `rumble/` |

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

Use the same permanent Ed25519 key for every release. `pluginId`, `name`, `versionCode`, `versionName`, `apiVersion`, `author`, `entryClass`, `legacyServiceId`, `issueUrl`, `description`, `icon`, `settings`, `login`, `theme`, `nsfw`, `source`, `package`, `publicKey`, `sha256`, `signature` rules are in PipePipe `PluginManifest`.

Omit `legacyServiceId` for new services.

Do not commit `signing.key`, `*.key`, `local.properties`, tokens, cookies, or generated `build/` output.

## Add a module

1. Create `<provider>/src/main/java/...`, `<provider>/src/main/resources/plugin.json`, optional icon.
2. `include '<provider>'` in `settings.gradle`.
3. Add `'<provider>'` to `pluginProjects` in `build.gradle`.
4. Keep `plugin.json.name == StreamingService.name`, `pluginId` permanent, `entryClass` correct, `versionCode` increasing.
5. Add tests + provider README section + license attribution.
6. Run `compileJava`, `test`, `pluginPackage`, `assembleRepo`, `tools:genKey`, `tools:index`.

License GPL-3.0; preserve copyright + attribution for code transplanted from other GPL-compatible projects.

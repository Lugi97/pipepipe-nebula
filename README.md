# Nebula for PipePipe

A [PipePipe](https://github.com/InfinityLoop1308/PipePipe) plugin that adds
[Nebula](https://nebula.tv). It is modelled on the
[Grayjay Nebula plugin](https://github.com/futo-org/grayjay-plugin-nebula) and uses the same
APIs as the Nebula web app.

> [!WARNING]
> **This plugin is AI-generated.** The code, tests and this README were written by an AI
> assistant (Claude by Anthropic). The repository owner has **not read or reviewed the code by
> hand**. It was only checked with automated tests against the live Nebula API; playback with a
> logged in subscriber account has not been tested yet. Use it at your own risk, and review the
> source before installing if that matters to you.

Plugins run inside PipePipe with the app's permissions. Only install builds you trust.

## Features

| | Without an account | Logged in with a subscription |
|---|---|---|
| Kiosks: *Recently added* videos, newest *Podcasts* | ✔ | ✔ |
| Search: all, videos, podcasts, channels, playlists (series and classes) | ✔ | ✔ |
| Video and podcast channels, a channel's playlists tab | ✔ | ✔ |
| Series / channel playlists and classes | ✔ | ✔ |
| Podcast episodes (MP3) | ✔ | ✔ |
| Videos marked as free samples | ✔ | ✔ |
| All other videos and class lessons | | ✔ |
| *Watch later* kiosk, `nebula.tv/library/watch-later` and `/saved-episodes` | | ✔ |

Videos play over HLS. Every resolution becomes a separate quality and the audio track is merged
by the player, so quality selection and downloads work as for other services. English subtitles
are included when Nebula has them, as are related videos.

Not supported: comments (Nebula has none), view counts (not exposed by Nebula), reporting
watch progress back to Nebula.

### Links

| Url | Opens as |
|---|---|
| `https://nebula.tv/videos/<slug>` | video |
| `https://nebula.tv/<channel>/<episode>` | podcast or channel episode, class lesson |
| `https://nebula.tv/<channel>` | channel |
| `https://content.api.nebula.app/video_playlists/<id>/video_episodes/` | series / channel playlist |
| `https://nebula.tv/<class>/1?tab=lessons` | class |
| `https://nebula.tv/library/watch-later`, `.../saved-episodes` | your library (login) |

The playlist and class formats are the ones the Grayjay plugin uses.

## Login

In PipePipe open the plugin's account settings and choose **Log in to Nebula**. The web view
opens `nebula.tv/login`; once the `nebula_auth.apiToken` cookie is set, PipePipe stores the
cookies. The plugin exchanges that API key for a short lived token at
`users.api.nebula.app/api/v1/authorization/`, as the web app does. Without a login the same
endpoint gives an anonymous token, which is enough for free samples.

Instead of the web login you can enter the value of the `nebula_auth.apiToken` cookie as a
Cookie override.

## Building

Requirements (see the [plugin template](https://github.com/InfinityLoop1308/PipePipePluginTemplate)):

- JDK 25 (Gradle downloads it automatically)
- Android SDK with `build-tools;37.0.0` and `platforms;android-36`. Set `sdk.dir` in
  `local.properties` or `ANDROID_HOME`.

`local.properties` may also set `buildToolsVersion` and `androidPlatform` (for example
`android-37.0`) when the SDK has other versions installed. The build tools must be 37 or newer:
older `d8` releases cannot read Java 25 class files. On Windows the build uses `d8.bat`.

```
./gradlew :tools:genKey      # once, creates signing.key (keep it secret, never commit it)
./gradlew :tools:index       # build/repo/nebula-<versionCode>.ppp and build/repo/index.json
```

Use the same key for every release: PipePipe pins the public key on first install.

### Tests

The tests talk to the live Nebula API and are skipped by default:

```
./gradlew test -Plive
./gradlew test -Plive -PnebulaCookie="nebula_auth.apiToken=<value>"   # also as a subscriber
```

Nebula rate limits clients that send many requests in a short time (HTTP 429). Wait a minute
between runs.

## Publishing

The `repo/` folder of this repository is a PipePipe plugin repository. Add its raw url
(`https://raw.githubusercontent.com/<user>/<repo>/main/repo/index.json`) in PipePipe under
**Settings → Plugins → Add repository**. For a new release, raise `versionCode` in
`plugin.json`, run `./gradlew :tools:index` and copy `build/repo/*` into `repo/`.

To be listed in the community repository:

1. Upload `build/repo/nebula-<versionCode>.ppp` to a stable https url, e.g. a GitHub release.
2. Copy the plugin's entry from `build/repo/index.json`, set `package` to that url.
3. Open a pull request to
   [awesome-pipepipe-plugins](https://github.com/InfinityLoop1308/awesome-pipepipe-plugins)
   that adds the entry and a row in its table, linking this source code.

Before the first release, set `pluginId`, `author` and optionally `issueUrl` in
`src/main/resources/plugin.json`. The `pluginId` must never change afterwards.

## License

GPL-3.0, same as PipePipe. See `LICENSE`. Nebula is a trademark of its owners; this project is
not affiliated with Nebula.

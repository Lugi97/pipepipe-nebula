# Nebula for PipePipe

A plugin that adds [Nebula](https://nebula.tv) to [PipePipe](https://github.com/InfinityLoop1308/PipePipe).
Browse, search and watch Nebula videos, podcasts, channels, series and classes in PipePipe.

> [!WARNING]
> **This plugin is AI-generated.** The code, tests and this README were written by an AI
> assistant (Claude by Anthropic). I have **not read or reviewed the code by hand**. It was
> only checked with automated tests against the live Nebula API and by trying it out in
> PipePipe. Use it at your own risk, and review the source before installing if that matters
> to you.

Plugins run inside PipePipe with the app's permissions. This project is not affiliated with Nebula.

## Installation

1. In PipePipe open **Settings → Plugins** and enable plugins.
2. Tap **Add repository** and enter:

   ```
   https://raw.githubusercontent.com/Lugi97/pipepipe-nebula/main/repo/index.json
   ```

3. Choose **Nebula** in the **Available** list and tap **Install**.
4. Restart PipePipe. Nebula now shows up in the service list.

Updates show up in the same screen once a new version is published here.

## Logging in

Without an account you can browse and search, listen to podcasts and watch videos that Nebula
marks as free samples. For everything else you need a Nebula subscription:

1. Open **Settings → Account → Nebula** (the entry appears after installing the plugin and
   restarting PipePipe).
2. Tap **Log in to Nebula** and log in on the Nebula page that opens.
3. The page usually stays open after logging in. That is expected: PipePipe only checks for the
   login when a page loads, and Nebula logs in without reloading. Press **Back**, then tap
   **Log in to Nebula** again. This time the page closes by itself and you are logged in.

If that does not work, use the Cookie override on the same screen: enter the value of the
`nebula_auth.apiToken` cookie, which you find in a desktop browser logged in to nebula.tv
(developer tools → Application → Cookies → `https://nebula.tv`).

If a video asks you to log in although you are logged in, your login has probably expired. Log in
again.

## Features

| | Without an account | With a subscription |
|---|:---:|:---:|
| *Recently added* videos and newest *Podcasts* on the start page | ✔ | ✔ |
| Search for videos, podcasts, channels and playlists | ✔ | ✔ |
| Channels and their playlists | ✔ | ✔ |
| Series and classes | ✔ | ✔ |
| Podcast episodes | ✔ | ✔ |
| Videos marked as free samples | ✔ | ✔ |
| All other videos and class lessons | | ✔ |
| *Watch later* and *Saved episodes* on the start page | | ✔ |
| Optional: Explore categories (Engineering, Arts, ...) as start page lists | ✔ | ✔ |
| Optional: opened videos are added to your Nebula watch history | | ✔ |

- Every quality Nebula offers for a video can be picked in the player.
- English subtitles, when Nebula has them.
- Related videos below a video.
- Without a login, videos that need a subscription are marked **Paid** in lists.
- Nebula links (`nebula.tv/videos/...`, `nebula.tv/<channel>`, ...) open in PipePipe.

**Watch history:** enable *Add opened videos to my Nebula watch history* under
**Settings → Plugins → Nebula → Settings**. PipePipe does not tell plugins how far you watched,
so every video you open is marked as watched to the end on Nebula.

**Explore categories:** pick categories under *Explore categories as start page lists* in
**Settings → Plugins → Nebula → Settings** and restart PipePipe. Each category then shows its
newest videos and can be added as a tab under **Settings → Content**. Categories are offered as
lists of videos only; they cannot be added as playlists.

**Downloads:** please respect Nebula's terms of service and do not download or share Nebula
videos. PipePipe shows its download button for every service, and plugins cannot hide it.

Not supported: comments and view counts (Nebula has neither), real watch progress, adding to or
removing from Watch later (do that on the Nebula website or app; PipePipe shows the changes).

## Releases

Every version is also attached to [Releases](https://github.com/Lugi97/pipepipe-nebula/releases)
as a `.ppp` file, with a list of changes. PipePipe installs plugins from a repository only, so use
the installation steps above; the files there are for reference and archiving.

## Problems

Report bugs in [Issues](https://github.com/Lugi97/pipepipe-nebula/issues). Mention the plugin
version, what you did, and the error text PipePipe shows.

## Building from source

Needs JDK 25 and the Android SDK with `build-tools;37.0.0`. Run `./gradlew :tools:index`; the
package ends up in `build/repo/`. Live tests: `./gradlew test -Plive`.

## Credits and license

Based on the [PipePipe plugin template](https://github.com/InfinityLoop1308/PipePipePluginTemplate)
and modelled on the [Grayjay Nebula plugin](https://github.com/futo-org/grayjay-plugin-nebula).
Licensed under GPL-3.0, see [LICENSE](LICENSE).

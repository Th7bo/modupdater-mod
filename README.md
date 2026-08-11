# modupdater-mod

An optional Fabric client mod that tells you, **while you are playing**, when the
mods built by your [ModUpdater](https://github.com/Th7bo/modupdater-cli) server
have newer builds — and shows you what changed in them.

It never touches a JAR. Fabric Loader holds every mod file open for the whole
session, so nothing can replace one from inside the game on any platform. This
mod writes down what you chose; `modupdater-cli` performs the swap from your
launcher's hook, when nothing is loaded.

You do not need it. Without it, updates are still offered before each launch by
the pre-launch dialog. What it adds is noticing mid-session, and a launch marker
that tells the CLI the new JARs actually loaded.

---

## Install

The setup script for `modupdater-cli` offers to install it. Say yes, and it is
pulled from your own server like any other mod — so it updates itself afterwards
instead of needing a manual download each release.

To do it by hand, drop the JAR for your Minecraft version into `mods/`. It needs
[Fabric API](https://modrinth.com/mod/fabric-api) and
[fabric-language-kotlin](https://modrinth.com/mod/fabric-language-kotlin).

Supported: **Minecraft 26.1.2 and 26.2**, client only.

---

## Using it

Press **F6** at any time.

**Updates** lists what your server is offering, each with the commits between the
build you have and the one available. Tick what you want, then:

- **Update on exit** — carry on playing; it installs when you quit.
- **Update and quit now** — saves your world, closes the game, installs.

**Your mods** lists every mod JAR you have loaded and where it came from: built
by your platform and current, built by your platform with an update waiting, or
installed from somewhere else. Untracked mods are shown, not hidden — knowing
what the updater *cannot* help with is the point.

A toast appears when a check finds something, once per set of updates rather than
every time it polls. Nothing ever opens a screen over your game by itself.

---

## What it does

- Reads the mods Fabric has loaded, and the SHA-256 of each JAR
- Asks the server for the builds matching your Minecraft version
- Compares by hash, not by version string, so a rebuild of the same version still
  registers as new bytes
- Fetches the changelog between the installed build and the offered one
- Writes a request file the CLI reads on the next launcher hook
- Writes a `launch-ok` marker once the client is up

The first check runs 30 seconds after launch, then every 15 minutes. Hashing runs
once per session on a background thread and is cached: mod JARs cannot change
while the game holds them open, and hashing a hundred files of tens of megabytes
is felt as a freeze if you do it on the render thread.

If no server is configured for the instance, the mod stays quiet. That is a
normal state, not an error to nag about.

---

## Configuration

None of its own. It reads `modupdater.properties` and the token from the instance,
both written by the `modupdater-cli` installer.

---

## Build

```
./gradlew build
```

Builds both Minecraft targets via [Stonecutter](https://stonecutter.kikugie.dev/);
JARs land in `versions/<mc>/build/libs/`. `./gradlew runActive` launches a dev
client for the active version only.

The `core/` module holds everything that does not touch Minecraft — config,
manifest parsing, the update diff, the inventory model. It compiles once at Java
21, is tested once, and is nested into both JARs. Stonecutter compiles the active
version's sources directly and generates sources for the others, so anything
living under `src/` would otherwise be tested for one target and not the other.

Version-conditional code uses Stonecutter comments:

```kotlin
//? if >=26.2 {
client.setScreenAndShow(UpdateScreen())
//?} else
/*client.setScreen(UpdateScreen())*/
```

What is written plainly must be valid for the **active** version, since that is
the branch the compiler actually sees.

---

## Not supported

- Servers, and any server-side component — this is client only
- Replacing a JAR mid-session; it is not possible, see above
- Mods your platform does not build
- Installing mods you do not already have — it updates, it does not add

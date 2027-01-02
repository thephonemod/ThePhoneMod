# Security policy

Check your download, follow the redirects and see what the mod runs on your computer.

## Report a concern

If a security tool warns you, leave the file out of your mods folder. Keep the warning enabled. Note the mod version, Minecraft version, loader, download site, SHA-256 fingerprint and exact warning name.

For a **public download warning**, [open a GitHub issue](https://github.com/thephonemod/ThePhoneMod/issues/new). Only include non-sensitive details. For a **possible vulnerability**, check [GitHub Security](https://github.com/thephonemod/ThePhoneMod/security) for a private reporting option. If it’s unavailable, ask a moderator in [our Discord](https://discord.gg/VguYKkSQ9M) for a private contact before sharing details.

Never post exploit steps, private messages, sign-in links, account files, tokens or unredacted logs in a public channel. We’ll never need your password to review a report.

## Check your download

Choose your **client JAR** to compare its SHA-256 fingerprint with the files on GitHub. Your browser does this locally, without running or uploading the JAR.

[Check a file or see manual instructions](https://phon.ee/security/#check)

A match confirms you have the same file published on [GitHub Releases](https://github.com/thephonemod/ThePhoneMod/releases). It’s a file comparison, not a malware scan.

## Where do redirects go?

A redirect sends your browser from one address to another. These are the routes we use.

### Which addresses belong to The Phone Mod?
Our main site is [phon.ee](https://phon.ee/). The homepages for **thephonemod.net**, **thephonemod.co** and **thephonemod.best** all send you there with a permanent redirect (301). This also works with **www** in front of those three names. The redirect itself doesn’t install anything.

### Why does a download open GitHub?
Our download picker asks **api.github.com** for the latest release. If that check fails, you may see a saved release. Choosing a version opens the file under **github.com/thephonemod/ThePhoneMod/releases/download/**. GitHub may send you to **release-assets.githubusercontent.com** to deliver it. The “latest release” link goes to the current version’s GitHub page.

### Why did sign-in open 127.0.0.1?
Some Google and Spotify sign-ins return a temporary code to the mod through **127.0.0.1**, an address on your own computer. The number after it identifies the local port. Only continue sign-ins you started. Enter your password on the provider’s site and keep the return link private.

[Google sign-in](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/net/LoopbackSignIn.java#L34-L52) · [Spotify sign-in](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/music/Spotify.java#L277-L299)

## What runs on my computer?

These notes describe [version 1.5.0](https://github.com/thephonemod/ThePhoneMod/releases/tag/v1.5.0). The links below open that version’s source code.

### Why does it connect when Minecraft starts?
The phone starts a connection to a relay, the service that passes calls and messages between players. It sends details including your Minecraft name, player ID, presence and mod version. In **Settings → Account & relay** you can choose a different relay. Only trust an operator you know. If a key changes unexpectedly, check with the operator before accepting it.

[Connection code](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/net/RelayClient.java#L404-L505) · [Run your own relay](https://github.com/thephonemod/ThePhoneMod#standalone-relay)

### Can the mod update itself?
It checks the relay for updates. By default, **Auto updates** is off. Under **Settings → About**, you can tap **Install** or enable automatic downloads. The updater checks the release signature and file fingerprint before staging the new version. These settings apply to mod updates. Browser and video components download separately.

[Default settings](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/Config.java#L80-L82) · [Update checks](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/Updater.java#L265-L303)

### Why might Windows open a command window?
When an update needs to replace a JAR after Minecraft exits, the Windows updater can start a temporary batch file with **cmd.exe**. The script retries the file swap, uses a local ping to pause between attempts and then deletes itself. An unexpected command window alone can’t identify what ran. If something seems wrong, stop and check the file before playing again.

[Windows update script](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/Updater.java#L465-L530)

### Why does it download Chromium and FFmpeg?
Safari and YouTube use a browser engine. The mod can fetch Chromium components from Maven Central and run a separate browser process. The camera and FaceTime use FFmpeg for video. On first use the mod can download video components to **the-phone-mod-video** in your Minecraft folder.

[Chromium](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/media/Chromium.java#L191-L275) · [Browser process](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/media/FarEngine.java#L73) · [Video downloads](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/video/codec/HdVideo.java#L37)

### What can people see or hear?
Calls can use your computer’s microphone. FaceTime shows the Minecraft camera view. Use **Start muted** and **Start with camera** in call settings. Nearby players may also see your in-game phone screen when it’s out. Review **Settings → Privacy & backup** before playing.

[Voice capture](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/call/AudioIO.java#L280) · [Call controls](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/ui/SettingsScreens.java#L945-L949) · [Nearby screens](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/net/NearbyScreens.java#L83)

Updated 2 January 2027

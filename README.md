# The Phone Mod

A working phone for Minecraft (Fabric, and NeoForge on 1.21.1): calls, FaceTime, messages, camera, Safari, YouTube, music, games and more.
Runs on 26.3, 26.2, 1.21.11 and 1.21.1. By kagaries, nickklips, reking and javadawg.

## Building
Needs JDK 25. `gradlew :26.3:build`, or `gradlew release` for all versions and the relay (output in `release/`).

- `src/main`: shared code, `src/mc*`: code per Minecraft version
- `src/relay`, `src/paper`: relay and its Paper plugin, on top of `libs/relay/relay-base.jar`
- Google sign-in needs `src/main/resources/thephonemod-google.properties` with `desktop.id`, `desktop.secret`, `device.id`
  and `device.secret`. It isn't in this repository.

## Downloads
| Your Minecraft | File |
|---|---|
| 26.3 | `the-phone-mod-1.2.3+26.3.jar` |
| 26.2 | `the-phone-mod-1.2.3+26.2.jar` |
| 1.21.11 | `the-phone-mod-1.2.3+1.21.11.jar` |
| 1.21.1 (NeoForge, no Fabric API needed) | `the-phone-mod-1.2.3+1.21.1-neoforge.jar` |

Players on different versions can text, call and FaceTime each other, as long as they use the same relay.
Joining a friend's server from Share still needs the same Minecraft version, like always in Minecraft.

## Changes in 1.2.3
- Code cleaned up, the phone itself works the same
- Relay unchanged, 1.1.1 works with this version

## Changes in 1.2.2
- Everything inside the mod is called The Phone Mod now, PhoneLink's name is gone from the code
- Contacts, coins, settings and changed keys stay as they are
- Relay unchanged, 1.1.1 works with this version

## Changes in 1.2.1
- Updates are signed with a new key. Install 1.2.1 by hand once, later updates come through the relay.
- NeoForge 1.21.1 version

## Changes in 1.2.0
- New Safari app on the home screen, replaces the browser in BlockCast. Old bookmarks are moved over.
- Tabs, private tabs, bookmarks, reading list, history, Reader, Find on Page, text size and desktop sites
- Uploads, downloads, logins, microphone and full screen video
- "Full Screen" in the page menu uses the whole game window
- Not supported: H.264-only videos (some on X, TikTok and Instagram) and running next to MCEF
- Relay unchanged, 1.1.1 works with this version

## Changes in 1.1.1
- Calls survive slow connections: video quality adapts, voice has priority, and dropped calls reconnect for up to a minute
- Fixed the HUD flashing in some clients while the camera was open
- New setting: Phone in hand > Hand on phone (Fades, See-through, Solid, Hidden)
- Default relay is now `ash-4.vipservers.host:25584`, phones on the old one move over by themselves

## Install
1. Close Minecraft.
2. In your profile's `mods` folder, take out `phonelink-*.jar`, `pixelphone-*.jar` and any older `the-phone-mod-*.jar`.
   The Phone Mod replaces them and won't start beside PhoneLink or PixelPhone.
3. Put in the one file for your Minecraft version. Fabric API for that version is needed too.

In the same profile your PhoneLink data is there from the first start. It is copied from `config/phonelink` to
`config/the-phone-mod`, and the old folder stays as it was. For another profile or launcher, or for PixelPhone:
**Settings > Bring over data**. You can also drop a Minecraft folder on the window while the phone is open.
Sign-ins (Google, Spotify and so on) are not brought over from another profile or launcher.

## Relay on a Paper server
This is how it runs on Budget Creeper. `ThePhoneModRelay-Paper-1.1.1.jar` goes in the server's `plugins` folder. It needs a
free port of its own, set in `plugins/ThePhoneModRelay/config.yml`; phones use `the server's address:that port`.
- The first start takes over what `plugins/PixelPhoneRelay` holds: names, contacts, blocks, groups, coins, notes, places
  and posts. That folder is only read. Take PixelPhone's relay plugin out, or rename it to `.jar.disabled`.
- `phonerelay status` in the console shows whether it's running, `phonerelay players` who is registered.
- Keep `plugins/ThePhoneModRelay/phonelink-relay.key` private and keep a copy of it. The key is how phones know it's really
  your relay, and it's built into the mod: if it's lost, everyone needs a new version of the mod.

## Standalone relay
`the-phone-mod-relay.jar` is the same relay without a Minecraft server. It needs Java 17 or newer and serves all three
Minecraft versions. To take the place of a PhoneLink relay:
1. Stop the old relay and make a copy of its folder.
2. Put `the-phone-mod-relay.jar` in **the same folder** as the old one. `phonelink-relay.dat`, `phonelink-relay.key` and
   `phonelink-services.properties` have to stay there.
3. Start it the way you did before, with the new file name, or use `start-relay.bat` (Windows) / `start-relay.sh` (Linux, Mac).

PhoneLink players can keep using it alongside The Phone Mod players.

## Releasing an update
1. Raise `mod_version` in `gradle.properties`, for example to `1.2.4`. The Minecraft version is added by itself.
2. Build and sign every version with the private release key, which isn't in this repository:
   `gradlew release "-Pkey=C:/path/to/the-phone-mod-release.key"`
3. Copy the `.jar` files from `release/updates`, each with its `.sig`, to `plugins/ThePhoneModRelay/updates` on the server.
   If there is a `release-key.txt` in it, leave it there. Older relays read the key from it.
   Phones that are online hear about it within seconds, and each one only gets the file for its own Minecraft version.

Never share `the-phone-mod-release.key`, and keep a copy of it somewhere else. Anyone who has it can send updates to
every phone. Without it, the next version has to be handed out by hand again. The public half is
in the code (`Proto.RELEASE_KEY` and `RelayActivities.UPDATE_KEY`) and is safe to share.

Phones on 1.2.0 and older don't know this key and ignore the updates.

The first step from PhoneLink to The Phone Mod is also by hand: it's a different mod, and PhoneLink 2.3.2 throws away
the updates it downloads (fixed in The Phone Mod).

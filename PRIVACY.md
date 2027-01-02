# Privacy policy

This policy covers our websites, The Phone Mod for Minecraft Java Edition, our GitHub project and the official relay. The settings below refer to version 1.5.0. Other relay operators decide how they handle data on their own servers.

## Your phone settings

In **Settings → Privacy & backup**, choose who can text or call you. New profiles allow texts from anyone and calls from contacts. You can hide your name from the player list where supported. People who know your username may still add you.

**Share server** and **Show my screen** are on by default. Review them before joining a server. Nearby players can see parts of your in-game phone screen when it’s out. Turn off screen sharing to hide it. Streamer mode hides usernames and the relay address on your display.

**Count me** starts on. Turn it off to opt out of the player count and hourly totals. Your phone will still connect to the relay for online features.

[Check default settings](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/Config.java#L69-L82) · [Privacy controls](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/ui/SettingsScreens.java#L737-L790) · [Count me](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/ui/SettingsScreens.java#L1070)

## What the mod uses

**Your device.** The mod stores settings, phone data and downloaded components in your Minecraft profile. Connected accounts can save sign-in tokens in **accounts.properties**. Don’t share this file or send someone your whole config folder.

**The relay.** When the phone connects, the relay sees your connection IP address and receives your Minecraft name, player ID, online status, client version and settings such as Count me. These help it identify players, route communications, check compatibility and limit repeated requests.

The relay handles contacts, groups, blocks, game progress, posts and undelivered messages. Recipients can see what you send. Other players may see shared posts or profile information. Avoid putting private information in your username, posts or messages.

**Calls and media.** The mod can use microphone audio for voice features and Minecraft camera frames for video. Other participants can hear or see what you share. Check **Start muted** and **Start with camera** in call settings. Browser features can have separate permission prompts.

**Optional accounts.** When you connect Google or Spotify, the provider handles sign-in. Read the permissions before approving them. The mod can receive access and refresh tokens. Review connected apps in the provider’s account settings to revoke access.

[Account storage](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/net/Accounts.java#L21) · [Relay connection](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/net/RelayClient.java#L485-L503) · [How sign-in works](https://phon.ee/security/#redirects)

## Website and GitHub

Your browser sends network information such as your IP address, requested URL and browser details to the services delivering the site. We use [Cloudflare](https://www.cloudflare.com/privacypolicy/) to deliver phon.ee. If you visit the homepage of **thephonemod.net**, **thephonemod.co** or **thephonemod.best**, your browser first sends a request to the redirect service. It then follows the redirect to **phon.ee**. The same applies to the www versions of those three domains.

The homepage asks GitHub for release information and stores a copy under **phone-release** in your browser. This lets the download picker work if GitHub is unavailable. You can clear it in your browser’s site data settings.

The [file checker](https://phon.ee/security/#check) fetches public release metadata from GitHub. It reads a file only after you choose it. Its contents, name and computed fingerprint stay in your browser during the check.

[GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement) handles repository visits, downloads, issues and contributions under its own policy. Public posts can be copied or indexed. Other sites and apps you open, including Discord, receive their own connection information.

## How long data stays

The [Snap relay code](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/relay/java/dev/thephonemod/relay/Snaps.java#L29-L56) marks Snaps for expiry 24 hours after opening or 30 days after sending if unopened. That schedule applies to Snaps. Recipients may keep copies.

Removing the mod from your computer doesn’t delete relay records or copies other people saved. Local settings and downloaded files can remain after you remove the JAR.

## Logs and backups

We use operational records to investigate abuse and troubleshoot service problems. We use backups to help restore player data after interruptions. Our abuse logs exclude text message content and linked-app sign-in credentials. That is separate from the relay storing messages for delivery or history.

The relay can queue undelivered messages. The code sets the queue’s age limit to the longer of 30 days or the configured history period. Storage limits can remove entries sooner. Operators can enable message history for syncing between computers. The [Paper plugin default](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/paper/resources/config.yml#L6) is 30 days. We’re still confirming the live history setting and how long we keep logs and backups.

We use HTTPS for phon.ee. The [client checks the official relay’s identity](https://github.com/thephonemod/ThePhoneMod/blob/da59a00a2ed8c6d515254657e205d59f8807283b/src/main/java/dev/thephonemod/net/RelayClient.java#L433-L470) before it signs in. These checks do not establish end-to-end encryption or the protection of every backup. Keep sensitive information out of messages.

## Young players

Ask a parent or guardian before connecting an outside account or sharing personal information. Don’t share your real name, address, school, passwords or private photos with other players. Parents and guardians can use the privacy request route below to ask about a child’s data.

## Privacy requests

Depending on where you live, you may have rights to access, correct, delete, restrict, object to or obtain a copy of your data, withdraw consent where used, or complain to your local privacy regulator.

To request access, correction or deletion, ask a moderator in [ThePhoneMod’s Discord](https://discord.gg/VguYKkSQ9M) for a private way to reach the team. You can also ask for a private contact in a [GitHub issue](https://github.com/thephonemod/ThePhoneMod/issues/new). A simple “I need a private contact for a data request” is enough. Don’t post the request itself publicly. If you’re under the minimum age for those services, ask a parent or guardian to contact us.

Tell us which service and request you mean. Keep account information out of public issues. Never send passwords, account tokens or your entire game folder. For a third-party relay, contact its operator. For data held by GitHub, use [GitHub’s privacy channels](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).

## Hosting and contact

ThePhoneMod decides what information our website and official relay use and why. [VIP Servers](https://vipservers.host/) is our UK-based hosting provider. We host the service in the United States. Other providers may process information in other countries. Direct requests about ThePhoneMod records to our team.

Updated 2 January 2027

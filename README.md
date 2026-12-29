# AkhuPhone

A phone for Minecraft 26.3: chats, groups, photos, voice and video calls, notes, a clock, a calculator and games, for the players of AKHU SMP. In English, Uzbek and Russian.

![Home screen, messages, a chat, a group and recent calls](docs/phone.png)

![Dark mode](docs/dark.png)

![Calculator, clock and the games](docs/apps.png)

## The two parts

| Folder | What it is | Where it goes |
| --- | --- | --- |
| `client/` | Fabric mod, the phone itself | `mods` folder of every player, together with Fabric API |
| `server/` | Paper plugin, keeps chats and connects calls | `plugins` folder of the server |

Both need Java 25. Update both together.

AuthMe is optional: with it, the phone waits until the player has logged in. MegaArena is optional too: its web server lets players read and write chats while they are not on the server.

## Using it

Press **K** to open the phone. K also answers a call that is ringing.

In a chat:

- The pin sends your world and coordinates. It asks for a second click.
- Point at your own message to delete it for everybody.
- In Messages, point at a chat and click the star to keep it at the top.
- The people button in Messages makes a group of up to 20 players. Click the name of a group to add players or to leave. New members see only what is written after they join.

Games use the arrow keys or drags with the mouse. Closing the phone pauses them.

Dark mode and the language are in Settings.

| Command | What it does |
| --- | --- |
| `/phone` | Open the phone |
| `/phone text Bob hello` | Write to Bob |
| `/phone call Bob`, `/phone video Bob` | Call Bob |
| `/phone answer`, `/phone hangup` | Answer or end a call |
| `/phone block Bob`, `/phone unblock Bob` | Stop or allow Bob's private messages and calls |
| `/phone blocked` | Show who you blocked |

A block does not hide messages in groups.

## Settings

Server, `plugins/AkhuPhone/config.yml`:

- `timezone`: the clock used by the plugin, for example `Asia/Tashkent`
- `world-sounds`: in a call, hear what happens around your friend

Player, `config/akhuphone/settings.properties`:

- `addresses`: the only servers that may use the microphone and webcam. Empty means the AKHU SMP addresses built into the mod
- `relay`: the address for chats away from the server. Empty means the built-in one
- `camera`, `microphone`: a part of the device name. Empty means the normal one

When the server moves, change `ADDRESSES` and `RELAY` in `AkhuPhoneMod.java`.

## Building

Install Java 25, then:

```
./gradlew build
```

On Windows use `gradlew.bat build`. This also runs the tests. The finished files are in `client/build/libs` and `server/build/libs`. The version number is in `gradle.properties`.

Texts and translations are in `ui/Words.java`. A text without a translation stays English.

`tools/emoji.py` makes the emoji picture again. It is only needed when emoji are added.

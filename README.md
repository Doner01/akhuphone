# AkhuPhone

A phone for Minecraft 26.3: chats, photos, voice calls and video calls between players of AKHU SMP.

![Lock screen, home screen, a chat and an incoming call](docs/phone.png)

## The two parts

| Folder | What it is | Where it goes |
| --- | --- | --- |
| `client/` | Fabric mod, the phone itself | `mods` folder of every player, together with Fabric API |
| `server/` | Paper plugin, keeps chats and connects calls | `plugins` folder of the server |

Both need Java 25. Update both together.

AuthMe is optional: with it, the phone waits until the player has logged in. MegaArena is optional too: its web server lets players read and write chats while they are not on the server.

## Using it

Press **K** to open the phone. K also answers a call that is ringing.

| Command | What it does |
| --- | --- |
| `/phone` | Open the phone |
| `/phone text Bob hello` | Write to Bob |
| `/phone call Bob`, `/phone video Bob` | Call Bob |
| `/phone answer`, `/phone hangup` | Answer or end a call |
| `/phone block Bob`, `/phone unblock Bob` | Stop or allow Bob's private messages and calls |
| `/phone blocked` | Show who you blocked |

A block does not hide messages in the group chat.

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

`tools/emoji.py` makes the emoji picture again. It is only needed when emoji are added.

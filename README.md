# AkhuPhone

A phone for Minecraft 26.3: chats, groups, photos, voice and video calls, notes, a clock, a calculator and games, for the players of AKHU SMP. In English, Uzbek and Russian.

![The phone in the game: home screen, wide camera, selfie and settings](docs/game.png)

![Home screen, messages, a chat, a group and recent calls](docs/phone.png)

![Dark mode](docs/dark.png)

![Calculator, clock and the games](docs/apps.png)

## The two parts

| Folder | What it is | Where it goes |
| --- | --- | --- |
| `client/` | Fabric mod, the phone itself | `mods` folder of every player. Needs Fabric Loader 0.19.3 or newer, nothing else. The browser needs 0.19.5 or newer |
| `server/` | Paper plugin, keeps chats and connects calls | `plugins` folder of the server |

Both need Java 25. Updating both gives all features. A 2.3.0, 2.2.1, 2.2.0 or 2.1.0 mod also works with the 2.0.0 plugin, and a 2.0.0 mod works with the 2.1.0 plugin; new server features stay unavailable until the plugin is updated.

AuthMe is optional: with it, the phone waits until the player has logged in. MegaArena is optional too: its web server lets players read and write chats while they are not on the server.

## Using it

Press **K** to open the phone. K also answers a call that is ringing. The keys can be changed in Options > Controls > Key Binds. When another mod uses the same key, the phone says so in the chat.

| Key | With the phone open |
| --- | --- |
| Tab | Walk and look around, the phone moves aside. Tab again to use it |
| Right mouse button | The same while it is held |
| J | Move the phone: right, left, middle. While you walk: the other side |
| R | Turn the phone on its side: in the camera, in photos and videos, in calls |
| Arrow keys | Games |

During a call you can close the phone and it stays small on the left. Press **J** to move it to the right, away from the chat, and J again to move it back. The same switch is in Settings > Calls.

The camera has the game view, a selfie view and a webcam, zoom from 0.5 to 4, six filters, a timer, a grid, and video up to 15 seconds. Filters are used in video calls too. Photos can be saved to the screenshots folder.

The camera takes up to 1080p at up to 60 pictures a second, as far as the game window and the computer allow. Photos are 1080x1920. An own video plays as sharp as it was taken and needs about 100 MB for 15 seconds on the disk; sent videos and calls stay at 540p and 30 pictures a second, to spare the connection of the server.

Without a filter the viewfinder stays on the graphics card, so the picture moves together with the game. The selfie view and 0.5x need one more picture of the world; when the game runs slow there are fewer of them, and the game itself stays smooth.

**Weather** shows the clock of the world, rain, snow or thunder where you stand, how long it is until night or morning, and the moon. A short version is on the home screen. It can also warn one minute before night; that is off at first.

**Browser** and **Instagram** open real web pages in the phone. They need the free mods [Rinku](https://modrinth.com/mod/rinku) and [Fabric API](https://modrinth.com/mod/fabric-api); the **Install** button in the app puts both into the mods folder together with Chromium (about 340 MB), and they work after a restart of the game. On 64-bit Windows and Linux it is the [build of Devolutions](https://github.com/Devolutions/cef-distro), which plays H.264 and AAC video like Reels; the normal one of Rinku does not. If it ever keeps the game from starting, the next start goes back to the normal one.

The mod updates itself: a new version is downloaded in the background and is there at the next start. Settings has a switch for it.

In People, click a name to write. Click the name at the top of a chat for the profile: friend request, call, block.

In a chat:

- Open a message's actions to reply, react with ❤️ 😂 👍, or forward text or a photo.
- Search looks through the chat, loading older pages as needed. The server retains up to 2,000 messages per chat instead of 100.
- Chess is checked by the plugin, not by the other player's mod. Games between friends survive logout and server restarts.
- With an empty text field the send button is a microphone: record a voice message of up to 60 seconds.
- The pin sends your world and coordinates. It asks for a second click.
- Point at your own message to delete it for everybody.
- In Messages, point at a chat and click the star to keep it at the top.
- The people button in Messages makes a group of up to 20 players. Click the name of a group to add players or to leave. New members see only what is written after they join.

The calculator takes digits from the keyboard too. From 64 up it also shows the number as shulker boxes, stacks and items.

Games use the arrow keys or drags with the mouse. Closing the phone pauses them. The cup in Games shows who on the server is best in each game and in chess.

An icon without a text shows its name when the mouse is over it.

In Settings:

- Dark mode and the language.
- Only friends: others cannot write to you or call you. Hide "Seen": nobody sees when you read.
- Game sounds in calls: both hear the mobs, doors and steps around the other one. Mute stops them too.
- Microphone, and speaker or headphones.
- Ringing: one of eight sounds of the game for all calls, or another one for a friend in their profile.

## New phone apps in 2.1.0

**Map** is a local surface map. It draws the top blocks of the land that is loaded around you, like the map item of the game. Places where you have not been stay blank. It never asks the server for chunks, and it shows no caves, ores or players who do not share their place. In the Nether, where the top is a ceiling, nothing is drawn. A location message opens the map. Click a place on the map and then the blue button to send it to a chat; the message has no height, because the map does not know it. Click a friend to open the chat. Your latest death point is private to you until you send it yourself.

Location sharing starts **off**. Turning it on lets mutual, unblocked friends in the same world see your position while you are online. Turning it off, blocking someone, or ending the friendship removes access. Terrain is never shared.

**Server news** is saved for offline players too. Only operators and players with `akhuphone.news` can write or delete it.

**Report a problem** shows the report before sending it. It includes a description, mod and Minecraft versions, installed mod IDs/versions and recent categorical phone errors—not chat history, coordinates, settings, keys or raw logs. Sensitive patterns in descriptions are redacted. Away from the server, use Copy instead. A player can send three at once and then one every ten minutes. Operators and players with `akhuphone.reports` read and delete them in the same app; they are also saved under `plugins/AkhuPhone/reports`.

Photos, videos and voice messages can be loaded away from the server through the optional MegaArena relay, only from chats the player is currently allowed to open. File transfers use bounded chunks. Forwarding uses the same chat access, block and friends-only checks as sending.

The existing 2.0.0 people, group, chat and photo files load without conversion. Reply/reaction/forward metadata is stored separately; the original chat line format is unchanged. Back up the plugin data folder before replacing a jar: a 2.0.0 plugin started again on the same folder keeps only the last 100 messages of a chat.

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
- `world-sounds`: in a call, hear what happens around your friend. `false` turns it off for everybody

Player, `config/akhuphone/settings.properties`:

- `addresses`: the only servers that may use the microphone and webcam. Empty means the AKHU SMP addresses built into the mod
- `relay`: the address for chats away from the server. Empty means the built-in one
- `camera`, `microphone`: a part of the device name. Empty means the normal one

When the server moves, change `ADDRESSES` and `RELAY` in `AkhuPhoneMod.java`.

## Minecraft 1.12.2 with Forge

`forge/` is the same phone for Minecraft 1.12.2 (Forge 14.23.5.2864, Java 8). It has no browser, Instagram, webcam or automatic updates. To let these players join, the server needs ViaVersion and ViaBackwards. They see nothing below height 0.

Build it with Java 21: `cd forge && ./gradlew build`. The finished file is `forge/build/libs/AkhuPhone-forge-1.12.2-<version>-forge.jar`.

## Building

Install Java 25, then:

```
./gradlew build
```

On Windows use `gradlew.bat build`. This also runs the tests. The finished files are in `client/build/libs` and `server/build/libs`. The version number is in `gradle.properties`.

Texts and translations are in `ui/Words.java`. A text without a translation stays English.

`./gradlew :client:playFinished` starts Minecraft with only the finished mod, to try it without a launcher.

The mod carries the few parts of Fabric API it needs (Apache License 2.0). It also works next to the full Fabric API.

`tools/emoji.py` makes the emoji picture again. It is only needed when emoji are added.

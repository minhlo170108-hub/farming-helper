# Farming Helper

A Fabric mod for Minecraft 26.2 that helps you farm in the Hypixel SkyBlock Garden. You press the keys, the mod shows the numbers and warns you when something needs your attention.

![The numbers on screen](docs/hud.png)

## What it does

- **Numbers on screen:** blocks per second, crops per minute, coins per hour, the time to your next crop milestone, and your yaw and pitch.
- **Alerts:** a title and a sound when pests spawn, a visitor arrives, a Jacob's contest starts in one minute, or your inventory is full.
- **Angle and lane guide:** save your start spot and angle for each crop, and the mod shows how far to turn. It learns where your lanes end and plays a sound one second before.
- **Sessions:** saves the time, crops, coins and pests of every session longer than a minute, so you can compare them.
- **Practice farm:** builds a small wheat farm in your own singleplayer world. An auto-farmer can farm it there, so you can see how one works.

## What it does not do

Hypixel does not allow mods that play for you. On a server, this mod never presses a key, clicks or moves your camera. The auto-farmer checks 20 times a second that you are in your own singleplayer world and that it is not open to others. There is no setting to turn that check off.

Hypixel says every mod is used at your own risk. Read [their rules](https://support.hypixel.net/hc/en-us/articles/6472550754962/) before you play with any mod.

## Install

1. Install [Fabric](https://fabricmc.net/use/) for Minecraft 26.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.2 and the Farming Helper jar in your `mods` folder.
3. Start the game with the Fabric profile.

## Keys and commands

You can change the keys in Minecraft's own controls menu.

| Key | Command | What it does |
| --- | --- | --- |
| H | `/fh` | Opens the settings. Drag the panel of numbers there to move it. |
| J | `/fh save` | Saves your start spot and angle for the crop you are farming. |
| K | `/fh auto` | Starts or stops the auto-farmer. Singleplayer only. |
| | `/fh forget` | Forgets the saved spot for this crop. |
| | `/fh sessions` | Lists your last ten sessions and your best one. |
| | `/fh stop` | Ends the session now. It also ends after five minutes without farming. |
| | `/fh practice build` | Builds the practice farm. It replaces the blocks in front of you, so use a test world. |

## Good to know

- **Crops** come from the counter on your farming tool. If your tool has no counter, the mod works with normal drops and puts a `~` in front of the number.
- **Coins** use the NPC price or the Bazaar instant-sell price after tax, whichever is higher. Bazaar prices come from Hypixel's public data every ten minutes while you farm. The mod sends nothing about you, and you can turn this off.
- **Pests, visitors, contests and milestones** are read from the tab list and the sidebar. If one is missing on screen, turn on its widget in SkyBlock's tab list settings.
- **Your data** stays on your computer, in `config/farminghelper.json` and `config/farminghelper-sessions.jsonl`.

Version 0.1.0 is tested in singleplayer and with a copy of the Garden's tab list. It still needs its first test on Hypixel itself.

## Build it yourself

You need Java 25.

```sh
./gradlew build               # the mod ends up in build/libs
./gradlew test                # checks the farming logic
./gradlew runClientGameTest   # plays the mod in a real game window
```

To rename the mod, change `mod_name` in `gradle.properties` and the first entry in `en_us.json`.

## License

[MIT](LICENSE). Farming Helper is a fan project and is not connected to Hypixel or Mojang.

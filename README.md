# CozyWarpMenu

A cosy, animated pixel-art warp menu for **Hypixel SkyBlock** (Fabric, client-side, Minecraft 26.3).

When you open Hypixel's *Fast Travel* menu (or the Rift's *Porhtal*), CozyWarpMenu shows a map of the islands instead.
Click a warp and you are on your way.

## Features

- Island map with springy hover animations and soft UI sounds
- Islands with several warps open a list when you slow down on them, so passing over an island opens nothing
- Favourites (right-click a warp) and your last warps as a quick bar
- Search: just start typing, press **Enter** to take the first hit
- Rift map on a render of the whole Rift; clicks the matching eye in the Porhtal menu and shows each warp's Rift Time cost
- Remembers warps Hypixel refused as "not unlocked" and greys them out
- Jerry's Workshop only appears in season (Late Winter / December)
- Five dark themes, English and German
- Optional key binding (*Controls → CozyWarpMenu*) that opens the menu via `/warp`
- `/cozywarpmenu` opens the settings, `/cozywarpmenu preview` and `/cozywarpmenu rift` preview the maps

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 26.3.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and the CozyWarpMenu jar into your `mods` folder.

## Resource packs

Layouts live in `assets/cozywarpmenu/layout/overworld.json` and `rift.json`, island pictures in
`assets/cozywarpmenu/textures/island/`. A resource pack can replace any of them.

Layout format:

```json
{
  "columns": 36, "rows": 20,
  "islands": [
    { "id": "hub", "name": "Hub", "x": 12, "y": 5, "w": 9, "h": 8,
      "texture": "cozywarpmenu:textures/island/hub.png", "icon": "minecraft:bell",
      "warps": [ { "id": "hub", "name": "Spawn", "command": "hub", "x": 0.5, "y": 0.42 } ] }
  ]
}
```

An optional `"background"` (a texture id) draws one picture under the whole map; islands without their own
`texture` then become labels on it (the Rift map works like this).

`command` is the argument of `/warp`. Warps without a command use `"slot"`: text that the item name or lore in the open menu must contain.
`tags` (e.g. `["bingo"]`) can be hidden in the settings.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. `./gradlew runClient` starts a development client; turn on *Debug mode* in the settings
to try the menu without Hypixel (warps are only logged).

## Credits

Inspired by [Fancy Warp Menu](https://github.com/ILikePlayingGames/FancyWarpMenu) and
[Modern Warp Menu](https://github.com/Yukkuritaku/ModernWarpMenu). CozyWarpMenu is an independent implementation and
contains no code or textures from either project. See [NOTICE.md](NOTICE.md).

Not affiliated with Hypixel Inc. or Mojang Studios.

## License

[GNU LGPL 3.0 or later](LICENSE) (which builds on the [GNU GPL 3.0](COPYING)).

The island pictures are from the [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Locations) and are
licensed separately under CC BY-NC-SA 3.0 / CC BY-SA 3.0, see
[CREDITS.md](src/main/resources/assets/cozywarpmenu/textures/island/CREDITS.md) and [NOTICE.md](NOTICE.md).

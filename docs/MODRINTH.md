# Modrinth listing

Copy-paste material for the Modrinth project page. Fields first, then the description in English and German.

## Fields

| Field | Value |
|---|---|
| Name | CozyWarpMenu |
| Slug | `cozywarpmenu` |
| Summary (EN) | A cosy, animated warp map for Hypixel SkyBlock that replaces the Fast Travel and Rift Porhtal menus. |
| Categories | Utility, Game Mechanics (optional: Decoration) |
| Client / server | Client: required · Server: unsupported |
| Loader / version | Fabric · Minecraft 26.3 |
| Dependencies | Fabric API (required) |
| License | LGPL-3.0-or-later (say in the description that the pictures are licensed separately) |
| Source code | Link to the public repository (there is none yet) |
| Issues | `<repository>/issues` |
| Monetisation | **Turn off** (Settings → Monetization). The wiki pictures are CC BY-NC-SA: no Creator Rewards. |

Gallery ideas: the overworld map, an island with its warp list open, the Rift map with Rift Time, the settings.

---

## Description (English)

**CozyWarpMenu** replaces Hypixel SkyBlock's *Fast Travel* menu with a cosy, animated map of the islands.
Open the menu as usual (or with an optional key), click an island, and you are on your way.

### Features

- **Island map** with all Fast Travel warps, laid out like the map in the Hub, with gently floating islands,
  springy hover animations and soft UI sounds
- **Smart warp lists**: islands with several warps open their list once you slow down on them —
  sweeping across the map opens nothing
- **Just type to search**: no search field in the way; arrow keys and Enter take you there
- **Favourites and recent warps** in a quick bar (right-click a warp to pin it)
- **Rift map**: a render of the whole Rift with every Porhtal warp and its **Rift Time cost**, read straight from
  Hypixel's menu; eyes you have not calmed yet are marked
- Remembers warps Hypixel refuses as "not unlocked" and greys them out
- Jerry's Workshop only appears in season; Bingo-only warps can be hidden
- Five themes, English and German
- Layouts and pictures can be changed with a resource pack

### How it works

The mod only acts when you click or press a key: it sends `/warp …` or clicks the matching item in the open
Hypixel menu for you. Nothing runs on its own. The *Hypixel menu* button next to the gear opens the original menu
at any time.

Commands: `/cozywarpmenu` (settings), `/cozywarpmenu preview`, `/cozywarpmenu rift`.

### Licence and credits

Code: GNU LGPL 3.0 or later.
Island pictures: renders and screenshots from the [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Locations),
licensed under CC BY-NC-SA 3.0 / CC BY-SA 3.0 (authors listed in `CREDITS.md`). The depicted builds are © Hypixel Inc.
Because of this licence, CozyWarpMenu is not monetised.

Inspired by Fancy Warp Menu and Modern Warp Menu; contains no code or textures from either.
Not affiliated with Hypixel Inc. or Mojang Studios.

---

## Beschreibung (Deutsch)

**CozyWarpMenu** ersetzt das *Fast-Travel*-Menü von Hypixel SkyBlock durch eine gemütliche, animierte Karte der
Inseln. Menü wie gewohnt öffnen (oder per optionaler Taste), Insel anklicken, los geht's.

### Funktionen

- **Inselkarte** mit allen Fast-Travel-Warps, angeordnet wie die Karte im Hub, mit sanft schwebenden Inseln,
  federnden Hover-Animationen und leisen UI-Sounds
- **Kluge Warp-Listen**: Inseln mit mehreren Warps öffnen ihre Liste erst, wenn du auf ihnen langsamer wirst –
  wer nur über die Karte fährt, öffnet nichts
- **Einfach lostippen zum Suchen**: kein Suchfeld im Weg; Pfeiltasten und Enter bringen dich hin
- **Favoriten und letzte Warps** in einer Schnellleiste (Rechtsklick auf einen Warp heftet ihn an)
- **Rift-Karte**: ein Render der ganzen Rift mit allen Porhtal-Warps und ihren **Rift-Zeit-Kosten**, direkt aus
  Hypixels Menü gelesen; noch nicht beruhigte Augen werden markiert
- Merkt sich Warps, die Hypixel als „nicht freigeschaltet“ ablehnt, und graut sie aus
- Jerry's Workshop erscheint nur in der Saison; Warps nur für Bingo lassen sich ausblenden
- Fünf Themes, Deutsch und Englisch
- Layouts und Bilder lassen sich per Ressourcenpaket ändern

### So funktioniert es

Die Mod handelt nur, wenn du klickst oder eine Taste drückst: Sie sendet `/warp …` oder klickt für dich das
passende Item im offenen Hypixel-Menü. Nichts läuft von allein. Der Knopf *Hypixel-Menü* neben dem Zahnrad öffnet
jederzeit das originale Menü.

Befehle: `/cozywarpmenu` (Einstellungen), `/cozywarpmenu preview`, `/cozywarpmenu rift`.

### Lizenz und Credits

Code: GNU LGPL 3.0 oder später.
Inselbilder: Renders und Screenshots aus dem [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Locations),
lizenziert unter CC BY-NC-SA 3.0 / CC BY-SA 3.0 (Urheber in `CREDITS.md`). Die gezeigten Bauten sind © Hypixel Inc.
Wegen dieser Lizenz wird CozyWarpMenu nicht monetarisiert.

Inspiriert von Fancy Warp Menu und Modern Warp Menu; enthält keinen Code und keine Texturen daraus.
Nicht verbunden mit Hypixel Inc. oder Mojang Studios.

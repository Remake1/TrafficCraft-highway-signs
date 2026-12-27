# Highway signs addon for TrafficCraft

An addon for [TrafficCraft](https://modrinth.com/mod/trafficcraft).

This addon adds customizable highway signs to TrafficCraft mod. Add custom text in different sizes, change colors and backgrounds, add arrows and more. From 1x1 to 8x4 blocks size. 

- Requires: TrafficCraft `1.20.1-1.1.3` or newer (including `1.2.0` betas). Architectury API, DragonLib and Forge Config API Port come with TrafficCraft, so they don't need to be installed separately. Fabric also needs Fabric API.


## Screenshots
![Sign 1](./demo-screenshots/sign-1.png)
![Sign 2](./demo-screenshots/sign-2.png)
![Sign editor](./demo-screenshots/sign-editor.png)

## How to use
1. Craft or take the **Highway Sign** from TrafficCraft's creative tab.
2. Place it on the side of a TrafficCraft sign post. The sign must have a post directly behind it:
    - on a vertical post, any side works;
    - on a horizontal post (gantry), only the two sides across it.
3. Right-click the sign with a **wrench** to open the editor:
    - **Text lines**: 3 lines per block of height, 128 characters per line. Click a line to select it. The toolbar above the lines changes its text size, position, [colors](#line-colors) and arrow, inserts [symbols](#symbols), and moves or removes it.
    - **Sign settings**: size from 1×1 to 8×4 blocks (width × height), [font](#fonts), border, rounded corners, sign colors and lane arrows.
    - Bottom row: [templates](#templates), copy and paste of a whole sign, cancel (✕) and done (✔).
4. Changes apply when you press **✔**. At least one block of the resized sign must still be on a post.

Breaking any block of a sign removes the whole sign.

## Templates
Press **Templates** in the editor and click a sign to load it. It replaces everything in the editor, including the size, and can then be edited like any other sign. Nothing changes in the world until you press **✔**.

There are templates for the USA, Germany, the Netherlands, Poland, Spain and Ukraine, for example exits, overhead signs, distances and junctions.

### Adding templates with a resource pack
Create `assets/<namespace>/highway_sign_templates/<name>.json`. Only the player who uses the template needs the resource pack.
```json
{
    "category": "usa",
    "width": 5,
    "height": 3,
    "background": "#00915A",
    "text_color": "#FFFFFF",
    "font": "roadgeek",
    "lines": [
        { "text": "EXIT 53B", "align": "right" },
        { "text": "{us_interstate|55} SOUTH", "scale": 1.75 },
        { "text": "EXIT ONLY", "scale": 2, "arrow": "down_right", "arrow_side": "right_of_text", "text_color": "#000000", "highlight": "#FFCC00", "highlight_area": "full_width", "stick_to_bottom": true }
    ],
    "lanes": ["down", "down"],
    "lane_scale": 2
}
```
- Only `width` and `height` are required. `border` is `true` and `rounded_corners` is `false` by default. Up to 3 lines per block of height.
- `font`: `pixel` (default), `roadgeek`, `din_1451`, `russian_road_sign`, `road_ua`, `overpass`.
- `scale` and `lane_scale`: 0.5 to 2, in steps of 0.25 to match the editor.
- `align`: `left`, `center`, `right`.
- `arrow` and `lanes`: `none`, `up`, `up_left`, `up_right`, `left`, `right`, `down`, `down_left`, `down_right`, `exit_left`, `exit_right`.
- `arrow_side`: `left`, `right` (edges of the sign), `left_of_text`, `right_of_text`.
- `highlight_area`: `text`, `text_and_arrow`, `full_width`. Set `arrow_uses_line_color` to `false` to keep the arrow in the text color of the sign.
- `stick_to_bottom`: `true` places the line at the bottom of the sign, see [below](#line-position).
- Names: `highway_sign_template.<namespace>.<name>` in a language file. Categories are shared with [symbols](#adding-symbols-with-a-resource-pack).

Templates with errors are skipped, the reason is in the game log.

## Fonts
Press **Aa** in the sign settings to change the font of the sign, shift-click to go back. Route shields use the same font.

| Font | Used in | License |
|---|---|---|
| Minecraft (default) | | |
| [Roadgeek 2014](https://github.com/sammdot/roadgeek-fonts) by Sammi De Guzman | USA (Highway Gothic, series E modified; series D in route shields) | MIT |
| DIN 1451, based on Alte DIN 1451 Mittelschrift by [Peter Wiegel](http://www.peter-wiegel.de) | Germany | OFL 1.1 |
| [Russian Road Sign](https://github.com/shoorick/russian-road-sign-font) by Alexander Sapozhnikov | Russia | CC BY-SA 3.0 |
| [Road UA](https://agentyzmin.github.io/Road-UA-Font/) Medium by Andriy Konstantynov | Ukraine (since 2021) | CC BY-ND 4.0 (bundled unmodified) |
| [Overpass](https://github.com/RedHatOfficial/Overpass) Bold | | OFL 1.1 |

The built-in templates use the font of their country. Dutch signs and Spanish motorway signs use Roadgeek, because their real fonts are based on Highway Gothic. Polish signs and other Spanish signs use Overpass.

Letters that a font does not have are shown in Overpass, or in the Minecraft font if Overpass does not have them either. The licenses and the changes made to the fonts are in [`font/licenses`](./common/src/main/resources/assets/tchighwaysigns/font/licenses/readme.txt).

## Line colors
The toolbar of the selected line has two color buttons. Click to pick a color, shift-click to remove it.
- **A** with a bar below: text color. The picker also sets whether the arrow has the color of the line or of the sign.
- **A** in a box: background color. The picker also sets what it covers: the text only, the text and arrow, or the full width of the sign. Full-width bands stay inside the border, and also work on lines without text.

For a black-on-yellow "EXIT ONLY ↘", set the text color to black, the background to yellow and the background area to *Text and arrow* or *Full width*.

## Line position
Lines are centered vertically as a group. Press the button with the arrow pointing down to a bar (next to the alignment) to stick the selected line to the bottom of the sign, below all other lines and the lane arrows. The other lines are centered in the remaining space.

A line with a full-width background touches the border of the sign. All other lines keep the normal margin.

## Symbols
Press **Symbols** to insert symbols into the selected line. Enter a number first to use it for the inserted route shield.

Symbols are part of the line text, so they can also be typed: `{us_interstate|95} North {airport}`. Text that is not a known symbol is shown as it is.

Arrows have the text color of the line.

| Category | Symbols |
|---|---|
| Arrows | `arrow_up`, `arrow_up_left`, `arrow_up_right`, `arrow_left`, `arrow_right`, `arrow_down`, `arrow_down_left`, `arrow_down_right`, `arrow_exit_left`, `arrow_exit_right` |
| USA | `us_interstate`, `us_route` |
| Netherlands | `nl_autosnelweg`, `nl_autoweg` |
| Poland | `pl_autostrada`, `pl_wojewodzka` |
| Germany | `de_autobahn`, `de_bundesstrasse`, `de_landesstrasse` |
| Spain | `es_autovia`, `es_nacional`, `es_comarcal` |
| Ukraine | `ua_european` (E), `ua_international` (М, Н), `ua_regional` (Р, Т). For Н and Т roads, enter the letter too, e.g. `Н-01` |
| Pictograms | `airport`, `airport_white`, `bus_station`, `train_station`, `hospital`, `parking` |

### Adding symbols with a resource pack
Create `assets/<namespace>/highway_symbols/<name>.json`. The symbol is then available as `{<namespace>:<name>|label}`. Every player needs the resource pack, others see the text of the symbol.
```json
{
    "category": "france",
    "height": 11,
    "label": { "color": "#FFFFFF", "margin": 3, "top": 2, "height": 7, "prefix": "A", "example": "A6" },
    "variants": [
        { "texture": "<namespace>:block/fr_autoroute", "width": 17, "cap": 2 }
    ]
}
```
- All sizes are in font pixels. Capital letters are 7 pixels high.
- `label`: leave it out for symbols without a number. `margin` is the space left and right of the number, `prefix` is added by the editor if only a number is entered.
- `variants`: use `max_label` for different textures depending on the label length, see `us_interstate.json`. With `cap`, the symbol grows with its label and only the part between the two ends is stretched.
- `tint`: `true` colors a white texture in the text color of the line.
- Textures must be in `textures/block/`. Their width and height should be multiples of 16, otherwise all block textures lose mipmap levels.
- Names: `highway_symbol.<namespace>.<name>` and `highway_symbol_category.<category>` in a language file.

## Development

Run Gradle with **JDK 21**. **JDK 17** must also be installed: Gradle finds it automatically and uses it to compile the mod and run the game.
```sh
./gradlew build               # jars in fabric/build/libs and forge/build/libs
./gradlew :fabric:runClient   # dev client (also :forge:runClient)
./gradlew :fabric:runServer   # dev server (accept the EULA in fabric/run/eula.txt yourself)
```

The blockstate file and the models in `models/block/highway_sign/generated` are generated. To change them, edit [`tools/generate_sign_models.py`](./tools/generate_sign_models.py) and run `python3 tools/generate_sign_models.py`.

TrafficCraft comes from the Modrinth maven by version ID. To update it:
1. Change `trafficcraft_fabric_version` and `trafficcraft_forge_version` in `gradle.properties`. The IDs are listed at `https://api.modrinth.com/v2/project/trafficcraft/version`.

The addon does not use DragonLib's API, only Architectury (compiled against `9.1.12`, the version bundled with TrafficCraft's DragonLib). DragonLib is only a dev runtime dependency (`modLocalRuntime`), because TrafficCraft needs it. Keep it that way: TrafficCraft 1.1.x ships DragonLib 2.x and 1.2.x needs DragonLib 3.x, and only one can be loaded.



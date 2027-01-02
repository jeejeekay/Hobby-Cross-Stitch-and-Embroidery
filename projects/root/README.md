# Hobby Cross Stitch and Embroidery (Minecraft @@minecraft@@, @@main_name@@ and Fabric)

Make cross stitch and embroidery in Minecraft, then frame it and hang it on a wall.
Mod id `hobbycrossstitch`. This branch is written by `generate.py` from the
[`source`](https://github.com/jeejeekay/Hobby-Cross-Stitch-and-Embroidery/tree/source) branch, which holds the one copy of the code that every
Minecraft version is made from. Change things there, not here.

## How it plays

1. Craft an **Embroidery Hoop**.
2. Use it with paper in your inventory. One paper becomes the cloth and the stitching screen opens.
3. Stitch. The cloth is 256x256 squares and the hoop shows part of it (64x64 to start with). Move the hoop
   a grid square (10 stitches) at a time with the arrows on its four sides, the arrow keys or the mouse
   wheel, or click the little map on the left; the cloth slides over.
   **Hold Shift** with an arrow to move all the stitches a grid square instead, leaving the hoop where it is.
   - **-** and **+** under the map zoom out and in, and so does Ctrl + the mouse wheel over the cloth.
   - scroll all the way up, or all the way left, to see the grid numbers above and beside the cloth.
   - **Square / Round** on the *Piece* tab changes the hoop's shape (a round hoop only stitches inside its circle).
   - the *All Threads* tab shows every thread. Type to find one: a DMC number (`310`), part of a name (`salmon`), or
     `#RRGGBB` for the closest thread. Enter takes the first match. The threads you use get a card along the
     bottom; click a card to take that thread again.
   - **metallic** threads (DMC Light Effects, `E3821`, or type `metallic`) are shinier and twinkle.
   - **variegated** threads (`4010`, or type `variegated`) change colour as you stitch: each stitch takes the
     next shade along the thread. The button beside the thread in use sets how many stitches a colour change takes.
   - left click or drag uses the tool on the left: **Stitch**, **Line** (from one corner to another), **Unpick** or
     **Pick** (takes the colour of a stitch). With any tool, right click unpicks and middle click picks a colour.
   - Undo is Ctrl+Z. **Start Over** on the *Piece* tab wipes the cloth (it asks first, and Undo brings it back).
4. The **pattern viewer** shows a picture or PDF of a pattern next to your work: press *Open...* on the *Pattern* tab (files in
   `config/hobbycrossstitch/reference`) or drop a file on the game window. Wheel zooms, drag moves.
5. **Save** (*Piece* tab) writes the whole cloth to `config/hobbycrossstitch/patterns` as an Open Cross Stitch (`.oxs`)
   file, the format other cross stitch programs read and write. **Load** (or dropping an `.oxs` file on
   the window) brings one back.
6. **Take Off Hoop** gives you the finished **Cross Stitch**, already framed and ready to hang. Craft it with
   paper to make copies (like copying a map). To stitch on it again, hold it in one hand and an empty hoop
   in the other and use either: it goes back on the hoop.
7. Use a finished piece **in the air** to choose its framing. On the *Frame* page pull the grips on the frame to show more or
   less cloth on any side, drag the cloth to move it behind the frame, and pick square or round. On the *Size* page
   pick how long it is on the wall (1/4, 1/2, 3/4 or 1 block) or set the stitch size yourself, from 256 to 32
   stitches to a block (128 is normal).
8. Put a finished piece on the **side of any block** and it hangs there like a painting, half a pixel thick. Put it
   on **top of a block** and it stands leaning back on a prop, like a photo frame, turned to face you.

The work in progress stays on the hoop when you close the screen.

## Building

GitHub Actions builds every push (repo -> Actions); the jars are attached to each run. On a PC with
Java @@java@@: `cd @@main@@` or `cd fabric`, then `gradlew build`; the jar lands in that folder's `build/libs`.
The Fabric jar needs Fabric API beside it.

## Where things are

| | |
|---|---|
| `common/` | Everything both loaders share: the whole mod, apart from the next line |
| `@@main@@/`, `fabric/` | How each loader starts the mod, registers things and sends messages |
| `pattern/` | The pattern itself, with no game code: thread colours, drawing stitches into pixels, `.oxs` files |
| `item/`, `block/`, `network/` | Hoops, the cross stitch item, the framed wall block, the "save my hoop" packet |
| `client/` | The stitching screen, the pattern viewer, and drawing hung pieces |
| `resources/assets/.../floss/*.csv` | The thread colour lists (solid, metallic, variegated); `tools/gen_floss.py` makes them |
| `tools/gen_item_textures.py` | Draws the placeholder item pictures |

## Credits and licences

- Mod: MIT for the code, All Rights Reserved for everything else (textures, models, texts, data and names). See [LICENSE](LICENSE).
- Thread colours: the DMC colour table from [sharlagelfand/dmc](https://github.com/sharlagelfand/dmc) (MIT),
  compiled from [adrianj/CrossStitchCreator](https://github.com/adrianj/CrossStitchCreator). Screen colours
  of real thread are approximate. DMC is a trademark of its owner; this mod is not affiliated with it.
- Which solid colours each variegated thread runs through: [thread-bare.com](https://www.thread-bare.com/blog/dmc-color-variations-and-their-corresponding-solid-colors).
  Color Variations names and the Light Effects (metallic) names and screen colours: [stitchmate.app](https://stitchmate.app/tools/dmc-specialty-floss-color-chart).
- PDF pages are drawn with [Apache PDFBox](https://pdfbox.apache.org/) (Apache License 2.0), packed inside the jar.
- Pattern files follow the [Open Cross Stitch format](https://www.ursasoftware.com/OXSFormat/) by Ursa Software.

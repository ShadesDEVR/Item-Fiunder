# Item Finder

![Item Finder logo](brand/item-finder-logo.svg)

Client-side Fabric mod to search nearby loaded chunks for blocks, dropped items, mobs, and other visible entities.

## Controls
- Open the panel with `=` by default. Rebind it in **Options → Controls → Item Finder**.
- Search for one or multiple names by separating terms with commas or semicolons (for example: `diamond,emerald,zombie`).
- Use the **Quick Catalog** buttons for common ore, storage, redstone, mob, and animal searches.
- Choose **ALL**, **BLOCKS**, **DROPS**, or **ENTITIES**.
- Click rows to select multiple targets. After selecting, only the selected results stay highlighted.
- **SELECT ALL** selects every current result; **CLEAR SEL** removes selections; **CLEAR SEARCH** empties the search field and resets the results.
- **HIGHLIGHTS ON/OFF** toggles marker visibility.
- **COLOR** cycles through cyan, orange, yellow, purple, green, and white outlines for blocks and entities.
- Results show XYZ coordinates and receive through-wall block outlines or entity bounding boxes.
- **RESCAN** restarts the current search.

## Scan limits
Searches blocks in chunks already loaded by Minecraft, plus entities currently available to the client. It does not force-load chunks. Items inside unopened chests or other inventories cannot be read by a client-only mod. Other players are excluded from the entity list.

## Builds

Latest source includes the clickable catalog and configurable outline palette.
CI targets Minecraft **1.21.1**, **1.21.4**, **1.21.5**, **1.21.8**, **1.21.11**, and **26.4.1**. Download the JAR matching your Minecraft version from GitHub Actions artifacts.

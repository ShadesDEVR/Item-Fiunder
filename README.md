# Item Finder

![Item Finder logo](brand/item-finder-logo.svg)

Client-side Fabric mod to search nearby loaded chunks for blocks, dropped items, mobs, and other visible entities.

## Controls
- Open the panel with `=` by default. Rebind it in **Options → Controls → Item Finder**.
- Search by block, item, mob, or entity name. The **ENTITIES** tab lists nearby loaded entities even with an empty search.
- Choose **ALL**, **BLOCKS**, **DROPS**, or **ENTITIES**.
- Click rows to select multiple targets. After selecting, only the selected results stay highlighted.
- **SELECT ALL**, **CLEAR**, and **HIGHLIGHTS ON/OFF** control selection and visibility.
- Results show XYZ coordinates and receive through-wall block outlines or entity bounding boxes.
- Use **RESCAN** to search again.

## Scan limits
Searches blocks in chunks already loaded by Minecraft, plus entities currently available to the client. It does not force-load chunks. Items inside unopened chests or other inventories cannot be read by a client-only mod. Other players are excluded from the entity list.

## Builds
CI targets Minecraft **1.21.1**, **1.21.4**, **1.21.5**, **1.21.8**, **1.21.11**, and **26.4.1**. Download the JAR matching your Minecraft version from GitHub Actions artifacts.

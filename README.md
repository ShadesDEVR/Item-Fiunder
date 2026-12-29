# Item Finder

![Item Finder logo](brand/item-finder-logo.svg)

Client-side Fabric mod that searches blocks and dropped item entities in nearby chunks already loaded by Minecraft.

## Controls
- Default panel key: `=` (GLFW Equal). Rebind it in **Options → Controls → Item Finder**.
- Type a block or item name in the auction-house-style panel.
- Choose **ALL**, **BLOCKS**, or **DROPS**.
- Results show XYZ coordinates and are highlighted through terrain.
- Press **RESCAN** to scan the current loaded area again.

## Scan limits
The scanner progressively checks nearby loaded chunks across the full world height. It does not force-load chunks. Dropped item entities are searched from the client-visible entity list. Items inside unopened chests or other inventories cannot be read by a client-only mod.

## Builds
CI builds six Minecraft versions: **1.21.1**, **1.21.4**, **1.21.5**, **1.21.8**, **1.21.11**, and **26.4.1**. Download the matching JAR from the GitHub Actions artifact.

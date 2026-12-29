![Arcane Repository](docs/images/banner.png)

# Arcane Repository

![Minecraft Java 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-347963) ![Fabric](https://img.shields.io/badge/Loader-Fabric-705542) ![Java 17](https://img.shields.io/badge/Java-17-95481d) [![MIT code](https://img.shields.io/badge/Code-MIT-147574)](LICENSE) [![Release](https://img.shields.io/github/v/release/Kirities/arcane_repository)](https://github.com/Kirities/arcane_repository/releases/latest)

Choose your chests. Search, deposit and sort from a single desk. Your items stay in the actual containers, even if you break the desk.

[Download 1.5.3](https://raw.githubusercontent.com/Kirities/arcane_repository/v1.5.3/dist/arcane_repository-1.5.3.jar) · [Changes](docs/history/Release-1.5.3.md) · [All releases](https://github.com/Kirities/arcane_repository/releases) · [简体中文](README.zh-CN.md)

[Report a bug or request a feature](https://github.com/Kirities/arcane_repository/issues/new/choose) · [Contribute](CONTRIBUTING.md) · [Licensing and credits](NOTICE.md)

[Quick start](docs/GUIDE.md) · [Changelog](CHANGELOG.md) · [Roadmap](ROADMAP.md) · [Discussions](https://github.com/Kirities/arcane_repository/discussions) · [Security](SECURITY.md)

![Item transfers](docs/images/transfers.gif)

| Shapeless recipe | Ingredients | First use |
| --- | --- | --- |
| Desk | Book + chest | Place it and leave Auto off |
| Binding Quill | Feather + ink sac + amethyst shard | Right-click the desk, then a chest |

![Repository terminal with search, connected storage and player inventory](docs/images/GUI.png)

## Install

1. Close Minecraft and back up the world. For an adventure map, test on a copy first.
2. Use Minecraft Java 1.20.1, Java 17, [Fabric Loader 0.16.14](https://fabricmc.net/use/installer/) and [Fabric API 0.92.2+1.20.1](https://modrinth.com/mod/fabric-api/version/0.92.2+1.20.1).
3. Download the same version for everyone. Put the JAR and Fabric API in the `mods` folder on the host or dedicated server and every client. Remove older copies. Inventory Profiles Next is optional.

## Language in 1.1.5

Each player chooses a language in Minecraft. The desk, controls, tooltips and status messages follow that player's setting, even on a shared server.

| Minecraft language | Mod interface |
| --- | --- |
| Simplified Chinese | Simplified Chinese |
| Traditional Chinese (Taiwan or Hong Kong), Classical Chinese | Traditional Chinese |
| All other languages | English |

Sign text and custom names stay as written. Minecraft and other mods supply their own item names.

## Set up a desk

Craft one ordinary book and one chest in any two slots. In Creative, look after the lectern under Functional Blocks. The bookmark faces you when you place the desk. Sneak and right-click with a stick to rotate it clockwise by 90°.

### Link your first shelf

1. **Leave Auto off** to keep nearby buildings out of your warehouse. A new desk has no links. On an older desk, click **Confirm** to start with an empty list. Existing exclusions remain. This moves no items.
2. Craft one **Binding Quill** (a short [brass and jade wand](docs/images/BrassQuill.png)) from a feather, ink sac and amethyst shard in any order. Right-click a desk with the quill, then right-click a chest to link it. Click again to unlink. A double chest belongs to one desk as a unit.
3. For a shelf, sneak-right-click two opposite corners. Both halves must fit. Check the cyan preview and count. Sneak-right-click again to confirm or click the desk to cancel. If the selection changes, review it again.
4. Hold the quill to see outlines. Green means linked, white available, orange owned by another desk and red unavailable. Stow it to hide them. Select the desk again after leaving the area or reconnecting.

### Manage a desk

Open **Settings** or sneak-right-click the desk empty-handed. Each desk saves its own choices for all its users. Only ordinary chests start enabled. Enable barrels or trapped chests separately before linking them. Turning a type off suspends access, including signed access, while retaining manual links.

![Container ledger](docs/images/Ledger-en_us.png)

Each row shows a sign name or container type and its direction from the desk. Hover to see the full label and both XYZ positions. **Locate** closes the screen and highlights both halves for ten seconds. Click the row to edit the settings. Back or Esc restores your place.

| Detail control | Effect |
| --- | --- |
| Include container | Pause or resume this position, including both halves. Exclusions survive replacement. |
| View contents | Hiding suspends all operations. |
| Allow deposits / withdrawals | Permit each direction independently. |
| Allow sorting | Sorting can move items between containers. To prevent removal, turn off withdrawals and sorting. Signed containers always stay manual. |
| Unlink | Requires confirmation. Items stay in place. |

**Auto** requires a second click within five seconds. It claims eligible unowned boxes in range during scans, including future additions and replacements behind walls. Switching it off releases automatic links. Unlinking in Auto skips that location until you manually link it. Rotation preserves settings. Breaking a desk releases its boxes. Replacing a box or changing its double-chest pairing invalidates the old link.

Placed Ender Chests and all shulker boxes are permanently ineligible. The old JSON keys `chests`, `barrels`, `trapped` and `shulkers` are ignored. Shulker boxes stored as items in ordinary chests retain their usual behavior.

Keep desks away from quest areas. Opened loot containers may look like ordinary storage. Comparators can react to inventory changes. The mod does not enforce third-party land claims or quest rules.

## Move and organize items

| Action | Control |
| --- | --- |
| Open or close | Right-click the desk to open. Press Esc or the inventory key to close. |
| Withdraw | Left-click a stack for up to one stack, right-click for half rounded up, or hover and press 1–9 for a hotbar slot. |
| Deposit | Left-click a player slot for a stack or right-click for one item. Stow deposits matching items and skips the hotbar by default. |
| Scroll | Drag the handle, click the track or use the wheel in storage, the ledger and the signed box list. |
| Search | Enter a name, registry ID or `@mod`. Right-click to clear. Enter or Esc releases focus. |
| Change the view | Toggle Totals and Stacks, filter by category or order by name, count, type or ID. Reset clears filters. |
| Sort the containers | Click Sort or press R outside the search field. This includes items hidden by filters. |

**Sort** and **R** now run one operation. Compatible stacks merge first. Categories keep related families together, using the creative search tab for ordering within categories. Enchantment levels, damage, potion IDs and NBT distinguish variants. Nearby boxes take priority, and signed boxes remain isolated. The old mode button and both configuration switches are retired.

The comparator draws on [Inventory Profiles Next’s default rules](https://github.com/blackd/Inventory-Profiles/blob/1.10-fixes/platforms/fabric-1.20/src/main/resources/assets/inventoryprofilesnext/config/rules.txt). It runs on the server without an IPN dependency. If the creative index is unavailable, families and registry IDs provide deterministic ordering.

Attach a sign, even a blank one, to reserve a container for manual use. Either half protects a double chest. Open **Signs** and select the name and coordinates to access it. Main storage skips signed containers, including their capacity. Remove the last sign to reconnect. Signs do not block hoppers or direct access.

### Watching transfers

![Twelve items flying from six chests during a sort](docs/images/BrassQuillFlights.png)

Hold **Space** after a transfer or sort to see the world through the desk menu. Release to resume at the same scroll position. Click outside the search field first if you were typing. You can also close the desk while items are in flight.

- Withdrawals fly from the contributing containers to the desk. Deposits and Stow fly from the player to the desk.
- Sort and R show items crossing between containers. Rearranging slots inside one chest, including its other half, produces no flight.
- Sparkling arcs try to clear obstacles and pass through solid walls when necessary. The models are silent and cannot be picked up. The server has already moved the items.

Players within 32 blocks can see the base item models. The effect packet carries no item NBT. Large moves group similar routes and show up to 48 models per action. Set `particles` to `false` in the client preferences to turn off flights and ambient particles. The old server `sound` setting is ignored.

## If items appear to be missing

Stop transfers and sorting. Save and close the world normally. Keep a separate copy of the current world, earlier backups, server logs and sort records. Check nearby containers, including barrels below the floor. Avoid restoring over your only copy.

Run the separate [ChestFinder utility](dist/ChestFinder-1.20.1.jar) with Java 17 on a **copy**. Select the dimension and enter the desk coordinates as three space-separated integers. Compare the same area with an earlier backup. The tool reads container contents within the scan area. It does not cover player inventories, ender chests or dropped items.

Since 1.1.3, the server keeps up to 16 sort plans per world under `arcane_repository/sorts`. Plans record before and intended slot contents. A plan alone does not prove the operation completed. Look for `Sort verified` in the server log. Ordinary deposits and withdrawals are outside this record.

## Configuration

After first launch, close the game before editing JSON in `config`. Restart to apply changes.

| Host setting in `arcane_repository.json` | Default | Purpose |
| --- | --- | --- |
| horizontal / vertical | 16 / 8 | Scan radii, each 0–64. Only loaded containers are eligible. |
| maxContainers | 128 | Limit of 1–256. A double chest counts once. |
| skipNamed | true | Skip custom-named containers |
| protectHotbar | true | Exclude hotbar slots from Stow |
| debug | false | Diagnostic logging |
| refreshTicks | 15 | Refresh every 5–200 ticks while in use |

Client preferences in `arcane_repository-client.json` include particles (on), details and descending order (off), and sort order (0 name, 1 count, 2 type, 3 ID).

## Hidden album

Double-click the title at the top left of main storage. Click, press Space or use the arrow keys to turn the page. Esc or right-click returns to the same terminal. Both photos ship with the mod. Viewing the album does not send a storage request.

## Build and test

Set `JAVA_HOME` to JDK 17. Run `sh gradlew clean build` or `gradlew.bat clean build` on Windows. The mod JAR appears in `build/libs`.

Use isolated test worlds. Run the following tasks separately, then run a normal clean build before distributing the mod.

- `-PworldTest runGametest` checks container access, placement and sorting.
- `-PnetworkTest runGametest` connects four local test clients over TCP.
- `-PuiTest runClient` checks translations, models, crafting and the terminal. On a fresh instance, set `onboardAccessibility:false` in `build/uiTest/options.txt` to skip first-run setup.
- `-Ppreview runClient` opens a simulated inventory for display checks.

[Checksums](SHA256SUMS) · [Test history in Chinese](TESTS.md) · [Development notes in Chinese](docs/WORKLOG.md)

## Authors and licensing

Maintained by Kirities and zli241707-droid. [MIT](LICENSE) covers code. Artwork is reserved. Modpacks may include the unmodified official JAR. See [permissions and credits](NOTICE.md).

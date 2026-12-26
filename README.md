# Arcane Repository

[Download 1.2.0](https://github.com/Kirities/arcane_repository/releases/tag/v1.2.0) · [All releases](https://github.com/Kirities/arcane_repository/releases) · [简体中文](README.zh-CN.md)

Search nearby chests and barrels, move items and organize your storage from one desk. The desk reads and writes the actual containers. Breaking it leaves your stock in those containers.

![Repository terminal with search, connected storage and player inventory](docs/images/GUI.png)

## Install

1. Close Minecraft and back up the world. For an adventure map, test on a copy first.
2. Use Minecraft Java 1.20.1, Java 17, [Fabric Loader 0.16.14](https://fabricmc.net/use/installer/) and [Fabric API 0.92.2+1.20.1](https://modrinth.com/mod/fabric-api/version/0.92.2+1.20.1).
3. Open a release and click the **JAR link at the top**. Put the JAR and Fabric API in the `mods` folder on the host or dedicated server and every client. Remove older copies. Inventory Profiles Next is optional.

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

**Check the connected containers before sorting.** Sneak and right-click with an empty hand. Select a row to include or exclude that position. Exclusions apply to both halves of a double chest and survive replacing the chest. Replacing the desk resets its settings.

Keep desks away from quest areas. Opened loot containers may look like ordinary storage. Comparators can react to inventory changes. The mod does not enforce third-party land claims or quest rules.

## Move and organize items

| Action | Control |
| --- | --- |
| Open or close | Right-click the desk to open. Press Esc or the inventory key to close. |
| Withdraw | Left-click a stack for up to one stack, right-click for half rounded up, or hover and press 1–9 for a hotbar slot. |
| Deposit | Left-click a player slot for a stack or right-click for one item. Stow deposits matching items and skips the hotbar by default. |
| Search | Enter a name, registry ID or `@mod`. Right-click to clear. Enter or Esc releases focus. |
| Change the view | Toggle Totals and Stacks, filter by category or order by name, count, type or ID. Reset clears filters. |
| Sort the containers | Click Sort or press R outside the search field. This includes items hidden by filters. |

**Sort** and **R** now run one operation. Compatible stacks merge first. Categories keep related families together, using the creative search tab for ordering within categories. Enchantment levels, damage, potion IDs and NBT distinguish variants. Nearby boxes take priority, and signed boxes remain isolated. The old mode button and both configuration switches are retired. Existing desks need no migration.

The comparator draws on [Inventory Profiles Next’s default rules](https://github.com/blackd/Inventory-Profiles/blob/1.10-fixes/platforms/fabric-1.20/src/main/resources/assets/inventoryprofilesnext/config/rules.txt). It runs on the server without an IPN dependency. If the creative index is unavailable, families and registry IDs provide deterministic ordering.

Attach a sign, even a blank one, to reserve a container for manual use. Either half protects a double chest. Open **Signs** and select the name and coordinates to access it. Main storage skips signed containers, including their capacity. Remove the last sign to reconnect. Signs do not block hoppers or direct access.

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
| chests / barrels | true / true | Ordinary chests and barrels |
| trapped / shulkers | false / false | Trapped chests and placed shulker boxes |
| skipNamed | true | Skip custom-named containers |
| protectHotbar | true | Exclude hotbar slots from Stow |
| sound / debug | true / false | Page sound / diagnostic logging |
| refreshTicks | 15 | Refresh every 5–200 ticks while in use |

Client preferences in `arcane_repository-client.json` include particles (on), details and descending order (off), and sort order (0 name, 1 count, 2 type, 3 ID).

## Build and test

Set `JAVA_HOME` to JDK 17. Run `sh gradlew clean build` or `gradlew.bat clean build` on Windows. The mod JAR appears in `build/libs`.

Use isolated test worlds. Run the following tasks separately, then run a normal clean build before distributing the mod.

- `-PworldTest runGametest` checks container access, placement and sorting.
- `-PnetworkTest runGametest` connects four local test clients over TCP.
- `-PuiTest runClient` checks translations, models, crafting and the terminal. On a fresh instance, set `onboardAccessibility:false` in `build/uiTest/options.txt` to skip first-run setup.
- `-Ppreview runClient` opens a simulated inventory for display checks.

[Checksums](SHA256SUMS) · [Test history in Chinese](TESTS.md) · [Development notes in Chinese](docs/WORKLOG.md)

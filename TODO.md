# 1.4.0 · [Verification and screenshots](TESTS.md)

Completed in the isolated client and server. PCL launcher artwork was not verified.
已完成独立客户端及服务端验证，PCL 启动器图源未验证。

## Binding staff and mod icon

Versions 1.3.0 and 1.3.1 use the vanilla feather sprite and ship without a Fabric icon. Use original pixel art for both tasks. Match the desk's dark wood, antique gold and jade palette, with the same bright teal diamond on both designs.

- [x] **Binding Quill appearance.** Draw a short diagonal staff with a dark walnut shaft, gold grip bands and two feather-shaped gold prongs holding a teal crystal. Keep a clean silhouette at 16×16. Use a transparent 32×32 sprite at `assets/arcane_repository/textures/item/binding_quill.png` and update `models/item/binding_quill.json` to use `minecraft:item/handheld` and `arcane_repository:item/binding_quill`. Keep the display name, registry ID, recipe, old stacks, links and controls intact. Check the hotbar, inventory, dropped item and both hands in first and third person. Verify the crystal remains distinct under glint and an existing quill still binds and unbinds.
- [x] **Mod list icon.** Draw a gold-edged open book on a deep plum tile with a large jade diamond clasp. Avoid lettering and fine lines. Keep the motif inside rounded corners. Export a square 128×128 PNG with crisp pixel edges to `src/main/resources/assets/arcane_repository/icon.png`. Set the top-level `icon` in `fabric.mod.json` to `assets/arcane_repository/icon.png`. Inspect the built JAR for exact paths and valid images. Check light and dark backgrounds at 16 and 32 px, Fabric Mod Menu and the reported launcher if available. Refresh the listing and distinguish embedded metadata from cached or online artwork. Record unverified launchers and include screenshots before checking off tested work.

### 中文方案 · 法杖外观与模组图标

1. **典藏之羽**改为原创短法杖。深胡桃木杖身配金箍，杖头用两片金羽托起青玉菱晶，保留羽毛意象。用透明像素贴图和手持模型，保留名称、注册 ID、配方、旧物品、绑定和操作。检查快捷栏小图、背包、掉落、第一和第三人称左右手、附魔光效及旧物品绑定与解绑。
2. **模组图标**用深紫底、金边展开书和醒目的青玉菱形书扣，与杖头呼应。小尺寸不加字，留出圆角裁切空间。按上方路径打包并在 Fabric 元数据声明。核对正式 JAR、明暗背景小图和 Mod Menu。条件允许时在反馈所用启动器刷新验证，区分本地图标、缓存与在线图源。附截图并写明未验证的环境，验证后再勾选。

## Container ledger redesign

- [x] Replace coordinate rows with a scrollable list and a separate detail view. Keep the inventory accessible and the existing smooth scrollbar. Use the full row for a container icon, a human name, relative location and a clearly labelled Locate button. Show a second line or fewer rows when space is tight. Use a sign label first, otherwise the localized type (single chest, double chest, barrel or trapped chest). Show paused and manual-only states in words.
- [x] Describe position from the desk using fixed compass directions and vertical offsets, e.g. **Double chest · 3 east, 1 north · 2 up**. Use the same anchor for both halves. Distinguish identical names without relying on row numbers. Show complete XYZ for both halves on hover and in details. Wrap long text and keep full names accessible. Locate highlights both halves for ten seconds without changing settings.
- [x] Clicking a row opens details. Use full labels and explicit on/off states for Include, View contents, Allow deposits, Allow withdrawals and Allow sorting. Explain that hiding pauses all actions and sorting can move items between boxes. Keep signed boxes isolated. Separate Unlink from toggles, ask for confirmation and preserve scroll on return. Never use colour alone.
- [x] Use server-provided identities, types and positions. Reject stale selections after reorder, removal or replacement. Preserve desk sharing, permissions and permanent exclusions. No inventory moves from navigation or switches. Test English and Chinese at multiple GUI scales with 16+ boxes, stacked rows, long or duplicate names, negative coordinates, paired boxes, two viewers and live removal. Capture before/after views and record tests before checking off.

## 中文方案 · 下次更新改造容器名册

1. 列表每行用容器图标、名称、相对位置和独立的「定位」按钮。优先用告示牌名称，无名时显示普通单箱、双箱、木桶或陷阱箱。用文字标出暂停或仅手动。空间不足时改两行、减少可见行数，保留背包和拖动滚动条。
2. 例如「双箱 · 东 3 格，北 1 格 · 上 2 格」。以典藏台为原点，按固定东南西北描述，不随玩家转身改变。双箱统一定位基准，悬停和详情展示两半完整坐标。长名称可换行并可查看全文，同名箱靠位置区分。点击定位高亮两半 10 秒，不改设置。
3. 点行进入详情，明确显示「接入此容器、查看物品、允许存入、允许取出、允许整理」及开关状态，不能只靠颜色。说明关闭查看会暂停所有操作、整理可能跨箱移动物品。贴牌保护不变。「解除绑定」单独放置并二次确认，返回保留滚动位置。
4. 服务端提供容器身份、类型和位置，列表重排、拆换后拒绝过期操作。保留同台共享、权限和永久禁用规则，浏览与切换不得搬动物品。用中英文、多种界面缩放、至少 16 个容器测试上下堆叠、重名、长名、负坐标、双箱、多人同步和实时拆箱。提供前后截图和测试记录再勾选。

# Container settings for each desk

Verified in [1.3.0 tests](TESTS.md) · [1.3.0 测试记录](TESTS.md)

Follow [the development queue](AGENTS.md). Record test results before checking off each item.

**Already in v1.2.0** — The desk saves exclusions by position. The scanner already handles
single and double chests and omits Ender Chests. Trapped chests and shulker boxes default
to off, but configuration can still enable them. Barrels default to on.

- [x] Add a small settings button to the terminal. Offer exactly three independent switches.
  Start with ordinary chests on and barrels and trapped chests off. For older desks without
  saved switches, use these defaults even if the old configuration enabled barrels.
  Preserve existing per-desk choices on subsequent loads. Follow the [client language rules](README.md#language-in-115).
- [x] Apply the same server filter to capacity, search, classification, sorting, deposits,
  withdrawals and signed access. Ignore every disabled or unsupported container entirely.
  Barrels often serve as villager workstations. Never deposit into a disabled barrel, even
  when empty. Keep sign isolation, positional exclusions, locks and nesting safeguards.
- [x] Validate permissions and save each desk's switches in its own block entity NBT in the
  world save. All players using that desk share its settings. No player, client or server-wide
  preferences. Refresh every viewer of A after an authorized change, reject stale requests
  and keep B's settings independent. Switching alone must never move items.
- [x] Permanently exclude Ender Chests and every dyed or undyed Shulker Box on the server
  before reading inventory. Never scan contents, count capacity or items, sort, deposit,
  withdraw or permit signed access. Hide them from settings and container rosters entirely,
  including disabled rows. Remove or ignore legacy `shulkers`. Preserve normal handling of
  items stored in ordinary chests.
- [x] Add regression tests in isolated worlds. Check single and double chests (count once),
  empty and stocked barrels, trapped chests, each switch in both states, signed and excluded
  containers, and unchanged inventory on toggle. Test every forbidden variant against
  `shulkers=true`, old saves, signs and direct client requests. Verify no access or UI entries.
- [x] Test two players at A, unauthorized changes, stale actions and independent desk B.
  Verify persistence after rotation, chunk reload and server restart. With overlapping ranges,
  revalidate live inventory and eligibility on the server before concurrent transfers.
  Assert correct targets and item conservation with no duplicate moves.

## 中文说明

按[开发队列规则](AGENTS.md)执行，记录测试结果后再勾选上方对应项。

**1.2.0 已有** — 典藏台按位置保存排除记录，支持普通单箱和双箱，扫描已跳过末影箱。
陷阱箱和潜影盒默认关闭，但配置仍可开启。木桶默认开启。

1. 在典藏台界面加小设置按钮，仅提供普通箱、木桶、陷阱箱三个独立开关。默认只开普通箱。
   旧台缺少开关数据时也按新默认值初始化，不继承旧配置默认开启的木桶。以后保留各台选择。
   简繁中文、文言文等汉语客户端显示中文，其余显示英文。
2. 服务端统一过滤容量、搜索、分类、整理、存入、调取及贴牌入口，完全忽略关闭或不支持的容器。
   木桶常作村民工作站，关闭时即使为空也不得存入。保留贴牌隔离、位置排除、锁和防嵌套保护。
3. 服务端校验权限，把开关独立写入每台方块实体的世界存档。同台玩家共享，不按玩家、客户端或全服保存。
   有权玩家修改 A 后刷新所有正在使用 A 的玩家并拒绝旧请求，B 台设置不变。开关本身不搬动物品。
4. 服务端在读取库存前永久排除末影箱、所有染色和未染色潜影盒。禁止扫描内部、统计容量和物品、
   整理、存取或贴牌访问。设置和容器名册中连灰色选项也不显示。删除或忽略旧 `shulkers`。
   仅限制容器接入，普通箱内物品处理不变。
5. 用隔离测试世界验证单箱、双箱只计一次、空桶和有物品桶、陷阱箱、各开关启停、贴牌及排除，
   确认切换前后库存不变。逐一测试禁用容器在 `shulkers=true`、旧存档、贴牌和客户端直接请求下
   仍无法访问且界面无入口。
6. 联机验证两人同台、越权修改、过期请求及两台独立。旋转、区块重载和重启后应保留设置。
   扫描范围重叠时，服务端在并发存取前复核实时库存和接入权限，确认目标正确、数量守恒且无重复搬运。

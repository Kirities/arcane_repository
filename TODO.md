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

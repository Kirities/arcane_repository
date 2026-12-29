# Arcane Repository 1.5.3

Java 17 clean build passed all 19 unit tests. The isolated queue test passed. Checked Fabric metadata, packaged license and notices, both distributions and bilingual links. No gameplay or rendering changes. Launcher-specific metadata display was not tested.

Java 17 干净构建通过全部 19 项单元测试，独立队列测试通过。核对模组元数据、包内授权声明、两份发布文件及双语链接。本版未改动玩法和渲染，未验证各启动器的实际展示。

# Arcane Repository 1.5.2

- [Both hands and dropped item](docs/images/BrassQuill.png) · [Third person](docs/images/BrassQuillThird.png) · [Inventory beside a stone axe and a spyglass](docs/images/BrassQuillInventory.png) · [Sorting](docs/images/BrassQuillFlights.png)
- Exported the 16×16 texture with `tools/quill_texture.sh` and compared it byte for byte with the packaged texture. Checked that all 17 cuboids connect and each face samples inside the atlas.
- In a fresh Fabric 1.20.1 test world, the Chinese client loaded an old quill stack after a restart, linked and unlinked a barrel, and checked plain and enchanted glint behavior. The Java 17 clean build passed 19 unit tests. External resource packs were not loaded.

在独立的中文测试客户端中检查双手、掉落物、第三人称、背包与整理画面。对照石斧和望远镜检查大小。重启后使用旧版典藏之羽绑定和解绑木桶，普通与附魔光效检查通过。17 个模型部件相连，贴图为 16×16，正式构建通过 19 项单元测试。未加载外部资源包。

# Arcane Repository 1.5.1

- The isolated Fabric 1.20.1 client loaded an old Binding Quill stack after a world restart, then linked and unlinked a barrel. The plain quill had no glint and the enchanted offhand quill retained it. See the [first-person view](docs/images/QuillFlights.png), [third-person view](docs/images/QuillThird.png) and [inventory](docs/images/QuillInventory.png).
- Exporting the [new artwork](docs/images/JadeQuill.png) with `tools/quill_texture.sh` reproduced the 128×128 texture byte for byte. Nearest-neighbor samples at 16, 32, 48, 64 and 128 pixels retained the shaft. The Java 17 clean build passed all 19 tests.
- The client ran in a temporary world without an external resource pack. A pack that supplies its own Binding Quill texture can override the new artwork.

中文客户端在独立测试世界重启后加载旧版典藏之羽，绑定和解绑木桶均成功。普通杖无强制紫光，副手附魔杖保留光效。已检查第一人称、第三人称、背包与五种采样尺寸。Java 17 干净构建通过 19 项测试。未加载第三方资源包，同名贴图可能覆盖新版外观。

# Arcane Repository 1.5.0

The Java 17 clean build passed 19 tests. New cases cover splitting a stack across two destinations, cancelling internal double-chest moves, withdrawals from multiple sources, bulk deposits, NBT-sensitive matching across 60 containers and the 48-model limit. Geometry checks cover a low ceiling, a pillar and a sealed floor.

- The isolated Fabric client checked actual east-to-west sorting, a signed diamond withdrawal, a player-to-desk deposit, hiding the menu without sending clicks and restoring it. The [multi-box test](docs/images/Flights.png) sorted twelve item types from six source chests and checked that the models expired.
- Three TCP clients registered for the effect channel and one did not. Racing takes and duplicated deposits produced one batch per successful action on registered clients only. The packets contained no item NBT. Forcing the sort journal to fail produced no flight or write. All 64 conservation checks passed across 40 rounds, two reconnects and 1,574 items.
- The server world suite passed, including 44 sign variants, 18 forbidden container types, double chests, permissions and migration. Tests used temporary worlds on Minecraft 1.20.1. Third-party shaders, PCL and the full modpack were not tested.

干净构建通过 19 项测试。已验证双箱内部移动不播放、分流与多箱取物、批量存入、带不同 NBT 的 60 箱整理、48 个模型上限，以及低天花板、立柱和封闭楼板三种路线。独立客户端实测取物、存入、整理、空格查看和六箱同时飞行。四客户端测试中三人接收动画，一人未注册。重复请求和整理记录写入失败未产生额外动画。40 轮操作、两次重连和 64 次库存核对均通过。实体仓库测试通过。未使用玩家存档，未测试第三方光影、PCL 或完整整合包。

# Arcane Repository 1.4.0

Fabric 1.20.1, Java 17, isolated worlds. See [the extracted test results](evidence/1.4.0.log). No player save or live game installation was used.

- 16 unit tests passed. The world suite exercised 44 sign variants, double chests, near-first sorting, legacy settings and 18 permanently denied container types.
- Four local TCP clients shared one desk. The server rejected old handles after a row moved, a barrel was replaced at the same position and a visible container was removed. A viewer paused access for everyone at that desk. The second desk stayed independent. 40 rounds, 2 reconnects and 64 item/NBT conservation checks covered 1,574 items. The intentional journal failure did not write inventory.
- The integrated client tested the 16-row scrollbar, back position, unlink cancellation, type and view changes, Locate, transfers, R, crafting and a world restart. It decoded the existing quill ID from old-format NBT and bound and unbound a barrel. The original recipe and registration are unchanged.
- The preview uses 18 display fixtures with duplicates, long labels, vertical offsets, negative coordinates and double chests. [Before 1.3.1](docs/images/LedgerBefore.png) · Scale 1 English [list](docs/images/Ledger-en_us.png), [details](docs/images/Details-en_us.png), [confirmation](docs/images/Confirm-en_us.png) · Scale 2 Chinese [list](docs/images/Ledger-zh_cn.png), [details](docs/images/Details-zh_cn.png), [confirmation](docs/images/Confirm-zh_cn.png).
- Checked [16/32 px art](docs/images/PixelArt.png), [first person, hotbar and dropped item](docs/images/Hands.png), [third person](docs/images/Third.png), [inventory and glint](docs/images/Inventory.png) and [Mod Menu 7.2.2](docs/images/ModMenu.png) in a fresh client launch. The JAR contains the 128×128 Fabric icon, transparent 32×32 sprite and handheld model. The embedded icon cannot override launcher caches or online art. PCL and a full modpack remain unverified.

- In a second integrated run, one click left the album closed. A double click opened it. Both photos rendered at their original aspect ratios. Pressing R and clicking over the underlying sort button sent no storage request. Esc restored the terminal and the rest of the live test passed.

相册测试验证双击打开、翻页、拦截整理按键和点击、返回后继续正常存取。已核对两张游戏截图。

在独立世界完成单元测试、实体容器、四客户端联机和界面回归。用 18 行模拟名册检查中英文排版，实际联机验证重排、同坐标拆换和实时移除时拒绝旧操作。64 次核对物品和 NBT 均一致。已验证 Mod Menu，未测试 PCL 的缓存、在线图源或完整整合包，也未使用玩家存档。

# Arcane Repository 1.3.1

The clean Java 17 build passed 16 unit tests. The isolated Fabric client exercised empty and restored storage, signed transfers and restart. With 16 display rows in the real ledger, screen callbacks verified movement below one row, dragging outside the track, bottom clamping, release, track clicks and wheel scrolling. The Chinese empty-state screenshot was checked separately.

干净构建通过 16 项单元测试。隔离客户端验证空仓与恢复、贴牌存取和重启。在真实名册界面补足 16 行显示数据，测试微量拖动、离轨拖动、底部限位、松手停止、点击跳转和滚轮。另已检查中文空仓截图。

# Arcane Repository 1.3.0

All 16 unit tests passed in the clean build. The isolated Java 17 / Fabric 1.20.1 runs used temporary worlds. No player save or full adventure modpack was tested.

- World tests covered empty defaults, single and double chests, exclusive ownership, unlinking, replacement, a changed area preview, permission checks, empty and stocked barrels, trapped chests, old NBT and legacy JSON. Signed Ender Chests and all 17 shulker variants failed eligibility. The sign suite covered 44 variants. The large warehouse exercised 5,400 slots.
- Four local TCP clients at one desk completed 40 rounds, two reconnects and 62 conservation checks over 1,574 items. Tests covered an overlapping second desk, denied settings access, shared updates, a stale transfer and an invalid fourth type request. An injected sort-record failure cancelled writes as expected.
- The integrated client exercised settings, R, signed transfers, crafting the desk and locale fallback. The test rotated the desk, stopped the integrated server and reopened the same generated world. The reloaded chunk retained the facing, type switches, manual link and rights. A live quill interaction selected the desk, received marks and linked a barrel. Area selection was tested on the server. Outline appearance and audio were not assessed by a human.

全量构建通过 16 项单元测试。使用临时世界完成实体仓储、四客户端联机和真实客户端测试。覆盖旧档保护、换箱解绑、框选变化、18 种永久禁用容器和同台同步。旋转后保存并重启内置服务器，区块重新加载后朝向、容器开关、绑定和权限均保留。实际使用典藏之羽收到标记并绑定木桶。未使用玩家存档或完整冒险整合包，未人工检查描边和音效。

# Arcane Repository 1.2.0

- Java 17, Minecraft 1.20.1 Fabric. 15 unit tests passed, including a mixed case with named partial stacks, a plain tool and a damaged enchanted tool. The repeated-sort stress check covers 5,400 slots.
- With Lithium 0.11.3 the isolated server exercised both legacy desk values, all 44 sign variants, distance, double chests and capacity. Four local TCP clients ran 40 rounds, two reconnects and 61 ledger checks covering 1,574 items and 11 distinct records. A blocked journal write was rejected without moving items.
- With IPN 1.10.20 the integrated client exercised the actual terminal callbacks, one-step Sort, R, signed transfers, models, locales and crafting. Preview screenshots use mock inventories. No live player world or full Drehmal modpack was used.
- The Windows queue now sends exact UTF-8 bytes into Git to prevent a carriage return being included in the queue filename. The two-writer temporary-repository test passed.

15 项单元测试、实体仓库、四客户端回环联机及安装 IPN 后的界面测试通过。未在真实玩家存档或完整整合包中测试。

# Arcane Repository 1.1.5

- JDK 17, Minecraft Java 1.20.1, Fabric. The clean release build passed all 14 unit tests.
- The client loaded the expected title for zh_cn, zh_tw, zh_hk and lzh. Japanese and French fell back to English. The live terminal test ran with zh_hk and passed sorting, signed storage, transfers, crafting and model checks.
- The release JAR contains all 73 keys in each of five locale files with matching format placeholders. No storage or network code changed.

# 奥术典藏 1.1.4 · 朝向与分类

在 JDK 17、Fabric 1.20.1 的隔离环境中运行，未使用玩家存档。

- 普通 clean build 通过，14 项 JUnit 测试全部通过。新增矿物、铁轨、工具、马铠、植物、食物与药水归类及系列顺序断言。普通存入优先同系列，批量存入仍需精确匹配。回归覆盖物品守恒、重复整理、溢出、NBT、潜影盒与回滚。
- worldTest 通过。四向放置、持木棍潜行旋转一周、保留方块实体及排除和整理设置均通过。另测贴牌箱隔离、近箱优先和 100 个双箱。
- networkTest 通过。四客户端 TCP 会话覆盖并发操作、旧请求、贴牌箱与整理记录写入失败时的库存保护。
- uiTest 复测通过。首次启动停在原版无障碍向导，测试目录 build/uiTest/options.txt 加入 onboardAccessibility:false 后启动全新超平坦存档。核对四种客户端烘焙模型的书签顶点方向、R 键、贴牌箱存取、分类、合成与关闭。未使用实际联机存档或第三方整合包。

# 奥术典藏 1.1.3 · 就近整理与物品排查

## 先处理旧存档

旧版 1.1.2 的分类整理按 Y、Z、X 遍历。测试中确实会把眼前的箱子清空，转入地下木桶。测试时终端仍能读取物品。未取得实际联机世界，无法确认玩家报告中的物品是否还在或已丢失。升级不会恢复旧物品，请先参考 README 中的存档副本查找步骤。

## 本版改动

1. 整理按钮和 R 键都以所用典藏台为中心，按三维直线距离由近到远。双箱取两半中较近的距离，仍按原版双箱的槽位顺序存取。在容器上限生效前完成距离排序，升级时请先核对接入名册，特别是曾触及上限的仓库。
2. 合并会把散落在远箱的单件也搬入近处可用空位。分类优先使用近箱，同距离时优先同类箱和空箱。普通存入依旧优先补齐同一物品，同级目标优先近箱。贴牌箱独立手动存取。
3. 发生实际整理后，状态栏显示首个有物品的容器坐标。筛选导致所有物品不可见时提示重置。每次整理改动前写入服务端 NBT 变更计划，最多保留 16 份。记录写入失败则取消。提交时重新核对方块实体及槽位，发出邻居通知后再验一次整理结果。若通知引发库存变化则报警，不自动回写。
4. 世界目录下的 arcane_repository/sorts 记录包含改变的槽位。只读查找工具另行运行，源文件为 tools/ChestFinder.java。用 JDK 17 执行 `javac -encoding UTF-8 -d bin tools/ChestFinder.java` 和 `jar --create --file ChestFinder-1.20.1.jar --main-class ChestFinder -C bin .` 即可生成。只读工具不包含模组和游戏代码。

## 实测结果

- Minecraft 1.20.1、Fabric Loader 0.16.14、Fabric API 0.92.2、Java 17。隔离测试服加载 Lithium 0.11.3。旧版近箱 0、地下木桶 59、贴牌箱 13，新版相同布置为 59、0、13。倒置来源后，合并和分类都可把远处堆叠搬回近处。关服后对两份测试存档分别读取区域文件，72 件物品的名称、数量和 tag 摘要一致。evidence/test-distribution.txt 中的旧副本是旧版整理后的测试世界，新副本是新版整理后的独立测试世界，两者都不属于用户。
- 双箱按近半边选取、容器上限、44 种牌、书加普通箱子的配方、创造栏、拆除箱体、100 个双箱共 5,400 槽的守恒测试通过。
- 四客户端 TCP 回环连接，40 轮并发、2 次重连、61 次核账。11 种物品数据共 1,574 件。测试故意阻断一次记录写入，服务端输出预期错误，操作被拒绝，所有槽位不变。恢复写入后继续测试。独立解压其中 10 份变更记录，核对 203 个变更槽的整理前和计划物品，按物品 ID 与 NBT 统计均守恒。
- 开发客户端与内置服务器加载 Inventory Profiles Next 1.10.20，通过正式界面鼠标和键盘回调验证合并、提示坐标、R 键、贴牌箱切换与手动取放、返回主仓、分类和 2×2 合成。关服后读取存档，两个木桶为 64 和 0 铁锭，贴牌箱仍为 7 颗钻石。测试通过回调驱动，不涵盖实体键盘被其他程序截获的情况。
- 普通构建 12 个单元测试全部通过。已核对正式 JAR 内的版本、配方、网络通道、语言资源、图像、类版本和测试代码隔离。
- 尚未访问或更改玩家联机存档，未验证完整 Drehmal 整合包、跨机器连接、断电或第三方地图脚本。只读工具用命令行路径测试，未对文件选择窗口做人工交互测试。变更记录无法替代整档备份。

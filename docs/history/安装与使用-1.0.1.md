# 奥术典藏 · Arcane Repository 1.0.1

面向 Minecraft Java 1.20.1 的 Fabric 仓库终端。真实物品始终在原版容器或玩家背包中。终端只记住整理模式与排除坐标。

升级时四人退出游戏，先备份存档，再用 1.0.1 替换 1.0.0。不要同时保留两个版本。方块 ID、存档字段和配置格式未变。使用物品期间不处理仓库操作。

## 安装与首次使用

1. 先退出游戏，备份完整存档。建议复制 Drehmal 世界，在副本中试用。房主和每位加入者都用 Java 17、[Fabric Loader 0.16.14](https://fabricmc.net/use/installer/)、[Fabric API 0.92.2+1.20.1](https://modrinth.com/mod/fabric-api/version/0.92.2+1.20.1)。把 API 和 arcane_repository-1.0.1.jar 放入各自实例的 mods 目录。无需 IPN。
2. 先在远离任务机关的独立仓库试放。放置本身不会重排物品。按住 Shift 右键查看接入名单。核对坐标，点击一行在 [+] 接入和 [-] 排除之间切换。双箱一起排除。排除按位置保留，拆箱重放仍生效。不同终端独立设置，重放终端会清除该台的设置。
3. 普通右键打开。先放少量普通材料，存取后去实体箱核对。房主照常对局域网开放，其他人加入时需使用相同模组版本。生存、创造模式可用，旁观和禁止修改世界的冒险模式禁用。八格外自动关闭。
4. 退出使用时按 Esc 或背包键。拆台掉落自身，创造模式按原版规则。卸载前先拆除各台并备份，箱内物品仍在原位置。卸载其他物品模组造成的缺失不在保护范围内。

**地图风险**　没有战利品表、没有锁的剧情箱与普通箱可能完全相同。已开过的战利品箱也可能变成普通箱。不要把终端放在任务区。排除名单仅约束当前台，其他玩家也能更改。比较器可能感知库存变化。没有对接第三方领地、脚本权限或任务系统。

## 合成

工作台按下表摆放，得到一个奥术典藏台。也可使用 `/give @s arcane_repository:desk`。

| 左 | 中 | 右 |
|---|---|---|
| 紫水晶碎片 | 书 | 紫水晶碎片 |
| 金锭 | 末影珍珠 | 金锭 |
| 深色橡木木板 | 深色橡木木板 | 深色橡木木板 |

## 操作

- 上方格子左键取最多一组，右键取该数量的一半，奇数向上取整。指向物品按 1–9 送入指定快捷栏，只填空位或兼容堆叠。明细模式仅取所指真实堆叠。光标悬停可看数量和最多六处坐标。
- 下方背包左键存一组，右键存一个。手持物品请点下方已选快捷栏格。Shift 左键同样直转。界面没有临时鼠标持物、拖拽分堆或交换功能。空间只够一部分时只移动能放下的数量。操作期间请等待服务端回执，连续点击过快会被忽略。
- “存同类”按物品和完整 NBT 匹配，默认只处理背包主区。先补满已有堆叠，再找同物品箱、同类别箱和其他空位。装备与副手始终不参与。
- 滚轮翻行或点击滚动条。点击搜索框输入中文名、英文名、注册 ID、自定义名或 @minecraft。右键框清空，回车或 Esc 退出输入。双语依赖本机语言资源，模组缺译或动态名称可能只匹配当前语言。分类按钮左键向后、右键向前循环。名称、数量、类型、ID 和升降序只改变显示。按“重置”清除筛选。
- “合并 / 分类”显示当前物理整理模式，点击切换，作用于该终端所有用户。**R 或整理按钮会处理全部接入箱，包括被搜索或分类隐藏的物品。** 合并尽可能保留原位，优先补齐较早堆叠，同类余量尽量回到首箱。分类会改变物品位置，先按类别分箱，容量紧张时共用余位。分类依据原版物品类和常见 ID，特殊物品可能归为其他。控制设置中可改键。
- 遇到“库存已变化”请确认刷新后的目标再点。满仓或没有兼容目标时源物品留在原处。仓库只读取已加载、范围内的原版箱子与木桶，按 Y、Z、X 顺序。双箱两半都要符合条件。墙体、箱盖遮挡不影响连接。达到上限后剩余容器暂不显示，排除项也占名单名额。

## 配置

首次运行在实例 config 目录创建 JSON。完全退出后编辑再重启。布尔值写 true 或 false，保留英文双引号。房主的 arcane_repository.json 控制联机规则。

| 字段 | 默认 | 用途 |
|---|---|---|
|horizontal / vertical|16 / 8|水平及垂直半径，各 0–64|
|maxContainers|128|名单上限 1–256，双箱占一项|
|chests / barrels|true / true|普通箱和木桶|
|trapped / shulkers|false / false|陷阱箱和放置的潜影盒，防止非法嵌套|
|skipNamed|true|跳过自定义名称容器，建议保留|
|smartDefault|false|新台是否默认分类|
|classification|true|允许切换智能整理，关闭后仅合并，显示筛选仍可用|
|protectHotbar|true|批量存入忽略快捷栏|
|sound / debug|true / false|整理翻书声与操作日志|
|refreshTicks|15|有人使用时刷新间隔 5–200 tick，操作前另行重读|

各客户端 arcane_repository-client.json 的 particles 默认 true，控制环境粒子。details 与 descending 默认 false。sort 默认 0，可填 0 名称、1 数量、2 类别、3 ID。界面中的临时排序偏好不自动写回文件。

## 构建和维护

使用 JDK 17，设置 JAVA_HOME。Windows 运行 `gradlew.bat clean build`，macOS/Linux 运行 `sh gradlew clean build`。首次构建需联网获取 Gradle 8.8、Fabric Loom 1.7.4、Yarn 1.20.1+build.10 与游戏依赖。正式产物在 build/libs。源码已含贴图，构建不需要 Python。可选的 art.py 需要 Pillow 与 NumPy，用于重新生成原创资源和模型预览。

运行 `gradlew.bat -PnetworkTest runGametest` 执行四客户端 TCP 回归，要求系统允许 127.0.0.1 随机端口。测试采用隔离的 Fabric TestServer 和独立测试账号，依次登录后并发操作。仅测试源码调整 TestServer 人数上限。每次运行在 build/networkTest 或 build/worldTest 下生成独立测试目录，避免重用旧箱子。运行 `gradlew.bat -PworldTest runGametest` 在 build/worldTest 创建临时世界。运行 `gradlew.bat -Ppreview runClient` 在 build/preview 用模拟库存检查搜索和按键并截图退出。切回发布版本前执行普通 clean build，不要发布带测试参数的构建。可选 IPN 联测使用 -PipnDir 指定仅含 IPN、libIPN 和 Fabric Language Kotlin 的本地目录。

维护入口为 Scan（筛选）、Snapshot（验证与提交）、Stock（纯库存计划）、Sessions（服务端会话）、Client 和 Terminal（客户端同步与显示）。仅对明确支持的原版容器访问其库存列表。新增容器或升级映射后应先验证战利品、锁、槽位限制、比较器通知、会话失效与数据守恒，再在备份上回归。参考 [IPN 集成说明](https://github.com/blackd/Inventory-Profiles/tree/1.10-fixes) 与 [按键处理源码](https://github.com/blackd/Inventory-Profiles/blob/1.10-fixes/shared-sources/src/main/java/org/anti_ad/mc/ipnext/input/InventoryInputHandler.kt)。本模组使用独立 Screen，无虚拟 Slot，不依赖 IPN API。
联测开发环境如未加载 Kotlin 运行库，请在 ipnDir 内从 Fabric Language Kotlin JAR 解出 META-INF/jars 目录，保留相对路径。


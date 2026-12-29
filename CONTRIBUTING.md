# Contributing

Use the [issue forms](https://github.com/Kirities/arcane_repository/issues/new/choose) to report a bug or propose a change. English and Chinese are welcome. Remove private details from logs and screenshots.

1. External contributors can fork the project and open a focused pull request against main. Maintainers must follow the [single-writer queue](AGENTS.md) before editing or publishing. Never commit saves or credentials.
2. Use JDK 17 and run `bash gradlew clean build`. Follow the [isolated test guide](README.md#build-and-test) for affected features. Report what passed and what you could not test. Include before/after views for UI changes.
3. Keep inventory changes server-authoritative. Test concurrent access and item conservation. Match English and Chinese translation keys. Provide source and permission details for imported work. Read the [license boundaries](NOTICE.md).

## Visual direction

Use the [cover](docs/images/banner.png) as the visual reference. Frame the open book with warm candlelight and plum shadows. Repeat walnut panels, brass corners and a jade diamond clasp. Let a sparse arc of teal sparks trace the items in flight. Keep illustrations separate from in-game screenshots.

Use the [Binding Quill](docs/images/BrassQuillFlights.png) as a size reference. Prefer compact shapes with chunky 16×16 item textures, walnut grips, brass joins, steel pins and jade accents. Model depth with functional parts and stepped highlights. Check the hotbar, inventory, both hands and glint. Preserve readable labels without relying on color. Keep transfer effects silent and purely visual.

## 中文指南

可用中文或英文提交问题和建议。日志及截图请脱敏。外部贡献者可从自己的分支向 main 发起聚焦单一改动的 PR。维护者修改和发布前须遵守 [开发队列](AGENTS.md)，不得提交存档或凭据。

使用 JDK 17 执行 `bash gradlew clean build`。按上方指南使用独立世界测试，说明已测和未测部分，界面改动附前后截图。库存由服务端校验，测试并发及物品总量。中英文翻译键保持同步，引用内容注明来源和授权，遵守[许可范围](NOTICE.md)。

以[封面](docs/images/banner.png)为主视觉。暖烛光与深紫阴影衬托展开的书，深木面板配黄铜包角和青玉菱形书扣，飞行弧线点缀稀疏青色星光。区分宣传插画与实机截图。游戏内以典藏之羽为基准。物品优先使用 16×16 粗像素贴图、紧凑立体结构、深木、黄铜、钢销与青玉。用真实部件和阶梯高光表现厚度。检查快捷栏、背包、双手及附魔效果。界面不能只靠颜色表达状态。物品飞行保持静音，仅作视觉展示。

## Maintainer setup / 维护者设置

With repository administration access, run `bash tools/configure_about.sh` to apply the description, download homepage and topics. With workflow write access, install [the workflow](tools/ci.yml) as `.github/workflows/ci.yml` if missing. Use the queue for repository changes.

Once installed, pull requests and main pushes run Java and queue tests. For a release, commit the tested JAR, matching source ZIP, SHA256SUMS and bilingual release notes with relative download links as in [1.5.3](docs/history/Release-1.5.3.md). Tag that exact main commit. The tag job checks the files, uploads them to a draft, downloads both for comparison and publishes. Check the run and verify Latest and both downloads under the same lock. Inspect failed drafts before manual recovery.

管理员可运行 `bash tools/configure_about.sh` 设置简介、下载主页和标签。若缺少工作流，由具备工作流写权限的维护者按队列规则将 [配置](tools/ci.yml) 放入 `.github/workflows/ci.yml`。启用后，PR 和主线推送会运行构建及测试。发版时按 1.5.3 示例提交已测 JAR、源码 ZIP、校验和及含相对下载链接的双语说明，再给主线同一提交打标签。工作流会上传草稿、回下载比对并发布。交锁前仍须检查运行结果、Latest 和两份下载。失败时先核查草稿。

Use the [social preview](docs/images/social-preview.jpg) in GitHub repository settings. Keep Releases visible and hide unused Packages and Deployments in About.

在 GitHub 仓库设置中使用[分享卡片](docs/images/social-preview.jpg)。在 About 保留 Releases，隐藏未使用的 Packages 和 Deployments。

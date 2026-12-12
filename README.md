# Content Studio

## English

Content Studio gives pack authors and server administrators in-game editors for recipes, loot tables, villager trades, and item tooltips.

### Change a Create milling recipe’s output in its visual layout

Open a Create milling recipe and click its output slot. Keep the same item, change the quantity from one to three and save. Decoding the stored recipe override with the game’s recipe serializer verifies that its configured quantity is three.

![Opening a Create milling recipe, editing its output quantity from one to three and saving it in the visual editor](https://raw.githubusercontent.com/wiki/JMK-39/ContentStudio/media/bilingual-editors/ContentStudio/en.gif)

[Watch with English narration](https://raw.githubusercontent.com/wiki/JMK-39/ContentStudio/media/bilingual-editors/ContentStudio/en.mp4) · [Download English subtitles](https://raw.githubusercontent.com/wiki/JMK-39/ContentStudio/media/bilingual-editors/ContentStudio/en.srt)


[Editor guide](https://github.com/JMK-39/ContentStudio/wiki/Recipes)

- Recipe creation, removal rules, previews, and an impact list.
- Find a workstation by name and edit recipes on its JEI layout. The vanilla editors and the dedicated TaCZ workbench editor can also open without JEI.
- Open **Recipe Manager → New Recipe**, search for `tacz` and click the TaCZ card. A single available workstation opens directly. Pick ingredients on the left and the result on the right.
- Both **+** slots open the item picker. Choose a material by item, tag or exact pack variant. The result picker starts on `@tacz` with an empty search box. Select another mod in the sidebar to use its items.
- Choose a registered third-party type and a template to create an independent recipe under a new ID; filter saved recipes by mod.
- Entity, block, and container loot; villager and wandering-trader offers.
- Trade-source selection, validation and resumable editing drafts.
- Searchable item selection, version-specific item data, and native client tooltips.

Supports Minecraft **1.20.1 / Forge 47.4.2+** with **Java 17**, and **1.21.1 / NeoForge 21.1.0+** (build target 21.1.252) with **Java 21**, and **26.1.2 / NeoForge 26.1.2.0+** (build target 26.1.2.112) with **Java 25**. Requires **KineticCore 26.11.24+** matching Minecraft and loader. Install required mods on the server and connecting clients.

Optional: **JEI 15.20+ on Forge, JEI 19+ on NeoForge 1.21.1, JEI 29+ on 26.1.2**, EMI, and REI. Tooltips need no KubeJS. Press **F6** to open KineticCore's configuration center; editing requires server permission level **2**. Forge item data uses `{...}` NBT; NeoForge uses native `[...]` components without an old item-NBT converter.

See the [English Wiki tutorial](https://github.com/JMK-39/ContentStudio/wiki/Tutorial) for detailed instructions.

Recipe entries and saved edits are grouped by the registered runtime recipe type's mod. Vanilla crafting, cooking, smithing and stonecutting types stay under Vanilla even when another mod supplies their recipes or serializers. Conditional recipes use their active branch. Existing recipe IDs remain unchanged.

New saves live in `config/kineticcore/datapack/data/contentstudio/recipe/`, split into `minecraft.json`, `create.json`, `tacz.json` and other type-owner files. Native edits are in each file's `overrides` field; `minecraft.json` also contains built-in recipes and removal rules. Existing ContentStudio files remain readable and are preserved. No automatic TACZ Workshop recipe conversion runs, and legacy recipe files are not removed.

Saving keeps the current editor open for further changes, and returning to the list shows the latest edits. Failed saves retain the draft. Unusable existing entries are preserved without blocking valid edits; saving never replaces an ordinary recipe file with editor settings. Output grids preserve native NBT, components and supported TACZ results, with normal-sized items and lower-right quantities.

Item field icons and selections retain the complete NBT or component variant, while recipe quantities and probabilities stay in place. Recipe search also matches materials, intermediate item IDs and NBT variants.

## 简体中文

Content Studio 面向整合包作者与服务器管理员，提供配方、战利品表、村民交易和物品提示的游戏内编辑器。

<a name="zh-walkthrough"></a>

### 在可视化工位里修改机械动力研磨配方

打开一条机械动力研磨配方，点工作台布局上的产物格。保留同一个物品，把产物数量从 1 改到 3 并保存。用游戏的配方解析器读回覆盖文件，确认其中记录的产物数量为 3。

![打开机械动力研磨配方，在可视化编辑器将产量从 1 改为 3 并保存的实录](https://raw.githubusercontent.com/wiki/JMK-39/ContentStudio/media/bilingual-editors/ContentStudio/zh.gif)

[观看中文配音版](https://raw.githubusercontent.com/wiki/JMK-39/ContentStudio/media/bilingual-editors/ContentStudio/zh.mp4) · [下载中文字幕](https://raw.githubusercontent.com/wiki/JMK-39/ContentStudio/media/bilingual-editors/ContentStudio/zh.srt)


[编辑器使用指南](https://github.com/JMK-39/ContentStudio/wiki/%E6%96%B0%E5%A2%9E%E4%B8%8E%E7%A7%BB%E9%99%A4%E9%85%8D%E6%96%B9)

- 配方创建、移除规则、预览与影响列表。
- 按名称搜索模组与工作台，在 JEI 工位布局上点选编辑。原版编辑器和 TaCZ 工作台专用编辑器也可独立于 JEI 使用。
- 打开 **配方管理器 → 新增配方**，搜索 `tacz`，点击**永恒枪械工坊：Zero**。只有一个可用工位时会直接进入。左侧选材料，右侧选成品。
- 两侧的 **+** 都直接打开物品搜索器。材料可以选物品、标签或指定的枪包型号。成品默认选中左栏的 `@tacz`，搜索框保持空白。点左栏其他模组即可选用它的物品。
- 选择第三方模组已注册的类型与模板，以新 ID 创建独立配方；已保存配方支持按模组筛选。
- 实体、方块和容器战利品，以及村民和流浪商人交易。
- 交易来源选择、校验与可恢复的编辑草稿。
- 可搜索物品选择、分版本物品数据与原生客户端提示。

支持 Minecraft **1.20.1 / Forge 47.4.2+**（**Java 17**）与 **1.21.1 / NeoForge 21.1.0+**（构建目标 21.1.252，**Java 21**），以及 **26.1.2 / NeoForge 26.1.2.0+**（构建目标 26.1.2.112，**Java 25**）。必需与 Minecraft 和加载器匹配的 **KineticCore 26.11.24+**。服务端与连接的客户端均需安装必需模组。

可选：**Forge 使用 JEI 15.20+，NeoForge 1.21.1 使用 JEI 19+，26.1.2 使用 JEI 29+**，以及 EMI、REI。物品提示无需 KubeJS。按 **F6** 打开 KineticCore 配置中心；编辑需要服务端 **2 级权限**。Forge 物品数据使用 `{...}` NBT，NeoForge 使用原生 `[...]` 组件，不提供旧物品 NBT 转换器。

详细用法见[中文 Wiki 教程](https://github.com/JMK-39/ContentStudio/wiki/使用教程)。

配方入口与已保存修改按运行时注册配方类型所属的模组分类。使用原版合成、烹饪、锻造或切石类型的配方归入原版，即使配方或 serializer 来自其他模组。条件配方按生效分支分类，现有配方 ID 保持不变。

新保存的配置存放在 `config/kineticcore/datapack/data/contentstudio/recipe/`，按类型所属模组拆成 `minecraft.json`、`create.json`、`tacz.json` 等文件。原生修改保存在各文件的 `overrides` 字段，`minecraft.json` 还保存内置配方与移除规则。现有 ContentStudio 配方文件保持读取兼容并保留原文件，不自动转换 TACZ 工坊旧配方，也不删除旧配方文件。

保存后保持当前编辑页，可继续修改同一配方；返回列表时显示最新修改，保存失败保留草稿。无法使用的旧条目保留原样，不阻塞合法修改；编辑配置不会覆盖同名普通配方文件。产物网格保留原生 NBT、组件与受支持的 TACZ 结果，物品按正常大小显示，数量位于右下角。

物品字段图标与物品选择保留完整 NBT 或组件变体，更换物品时保留配方数量与概率。配方搜索同时匹配材料、半成品 ID 和 NBT 变体。

[GitHub project / 项目仓库](https://github.com/JMK-39/ContentStudio) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/contentstudio)

[Changelog / 更新日志](CHANGELOG.md)

## Configuration files / 配置文件

Requires KineticCore 26.11.24 or newer. Configuration files are grouped under `config/kineticcore/contentstudio/`. Old files migrate automatically before loading; an existing new file wins and the conflicting old file is preserved.

需要 KineticCore 26.11.24 或更新版本。配置统一归档在 `config/kineticcore/contentstudio/`；首次读取前自动迁移旧文件，已有新文件优先，并保留发生冲突的旧文件。

| Old path below `config/kineticcore/` / 旧相对路径 | New filename / 新文件名 |
| --- | --- |
| `contentstudio_tooltips.json` | `item_tooltips.json` |
| `loot_overrides.json` | `loot_overrides.json` |
| `villager.toml` | `villager.toml` |

The shared `config/kineticcore/datapack` tree and recipe/loot data-pack resource paths remain unchanged. / 共享的 `config/kineticcore/datapack` 目录与配方、战利品数据包资源路径保持不变。

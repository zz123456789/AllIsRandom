# 一切皆随机 · All Is Random

[下载 / Releases](https://github.com/zz123456789/AllIsRandom/releases/latest) · [更新日志 / Changelog](CHANGELOG.md) · [MIT](LICENSE)

打碎彩虹问号方块，可以一次获得多种不同的随机物品。戴上头盔，眼前的生物会变成别的模样。拿起怀表，还可以暂停所有维度，在时间停住时编辑生物。

Break the rainbow question block for a handful of different random items. Wear the helmet to see mobs in disguise. With the Pocket Watch you can stop time across dimensions and edit mobs while the world stands still.

## 安装 / Installation

在 Releases 的 Assets 中选择一个与游戏版本和加载器对应的 JAR，放入 `mods`。联机时，服务端和每名玩家都要安装相同的版本及对应前置。更新时先移除旧包。

Choose one JAR under Assets that matches your Minecraft version and loader. Place it in `mods` with the required dependency. Replace the previous file on the server and on every client.

| 游戏版本 / Minecraft | 加载器与源码 / Loader and source | 前置 / Dependency | 运行 Java / Runtime | 构建 JDK / Build |
| --- | --- | --- | ---: | ---: |
| 1.19.2 | [Forge 43.5.2](AllIsRandom-Forge-1.19.2/) | Curios API 1.19.2-5.1.6.4 | 17 | 17 |
| 1.20.1 | [Forge 47.4.10](AllIsRandom-Forge-1.20.1/) | Curios API 5.14.1+1.20.1 | 17 | 17 |
| 1.20.1 | [Fabric Loader 0.19.3](AllIsRandom-Fabric-1.20.1/) | Fabric API 0.92.12+1.20.1 | 17 | 21 |
| 1.20.6 | [NeoForge 20.6.139](AllIsRandom-NeoForge-1.20.6/) | 无 / None | 21 | 21 |
| 1.21.1 | [NeoForge 21.1.249](AllIsRandom-NeoForge-1.21.1/) | 无 / None | 21 | 21 |
| 26.1.2 | [NeoForge 26.1.2.100](AllIsRandom-NeoForge-26.1/) | 无 / None | 25 | 25 |

表中列出开发使用的版本。The table lists the versions used for development.

## 玩法 / Gameplay

从创造模式「一切皆随机」物品栏取用物品。也可以用 `/give @s all_is_random:random_block` 获得随机方块。

Open the All Is Random creative tab or use `/give @s all_is_random:random_block` to start with a Random Block.

<details>
<summary>六版共有 / All six builds (18)</summary>

| 物品 / Item | 用途 | Effect |
| --- | --- | --- |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/block/random_block.png) 随机·方块<br>Random Block | 挖掘后掉落不重复的模组物品，也能掉出方块本身。 | Drops distinct items from the mod, possibly including the block itself. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_watch.png) 随机·怀表<br>Random Pocket Watch | 暂停世界，选择并编辑生物。 | Stops time and lets you edit creatures. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_giver.png) 随机·花<br>Random Flower | 右键获得一件随机物品。 | Right-click for a random item. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_wand.png) 随机·壳<br>Random Shell | 右键将目标方块转换为另一种方块。 | Right-click a block to transform it. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_spawn_egg.png) 随机·蛋<br>Random Egg | 召唤随机生物。 | Summons a random creature. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_box.png) 随机·盒<br>Random Box | 开出一件创造专属物品。 | Gives a creative-only item. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_potion.png) 随机·药水<br>Random Potion | 获得一种持续 8 分钟的随机效果。 | Grants a random effect for eight minutes. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_fruit.png) 随机·果<br>Random Fruit | 增加饱食度与饱和度，重抽生命值倍率。 | Restores hunger and saturation and rerolls your health multiplier. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_sword.png) 随机·剑<br>Random Sword | 每次近战攻击重新抽取伤害。 | Rolls damage on each melee hit. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_pickaxe.png) 随机·镐<br>Random Pickaxe | 挖掘可获得额外掉落，镐不会损坏。 | Adds random mining loot and never breaks. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_bow.png) 随机·弓<br>Random Bow | 搭配随机箭发射非生物实体。 | Fires a non-living entity when loaded with a Random Arrow. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_arrow.png) 随机·箭<br>Random Arrow | 随机弓的专用弹药。 | Ammunition for the Random Bow. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_helmet.png) 随机·头盔<br>Random Helmet | 改变佩戴者眼中生物的外观。 | Disguises creatures for the wearer. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_chestplate.png) 随机·胸甲<br>Random Chestplate | 受到伤害时随机减免 0% 至 100%。 | Reduces incoming damage by 0% to 100%. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_leggings.png) 随机·护腿<br>Random Leggings | 跳跃高度随机，免疫摔落伤害。 | Randomizes jump height and prevents fall damage. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_boots.png) 随机·靴<br>Random Boots | 改变走过的方块。 | Transforms blocks underfoot. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_music.png) 随机·音乐<br>Random Music | 随机切换曲目。 | Switches to a random track. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_firework.png) 随机·烟花<br>Random Firework | 反复发射图案和颜色随机的烟花。 | Launches fireworks with random colors and patterns. Reusable. |

</details>

<details>
<summary>仅限两个 Forge 版本 / Both Forge builds only (12)</summary>

| 物品 / Item | 用途 | Effect |
| --- | --- | --- |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_villager.png) 随机·村民<br>Random Villager | 召唤提供八笔随机交易的村民。 | Summons a villager with eight randomized trades. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_name.png) 随机·名称<br>Random Name | 打乱物品显示名称，再次使用恢复。 | Shuffles displayed item names. Use again to restore them. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_texture.png) 随机·贴图<br>Random Texture | 打乱物品显示模型，再次使用恢复。 | Shuffles displayed item models. Use again to restore them. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_wormhole.png) 随机·虫洞<br>Random Wormhole | 在世界边界内远距离传送。 | Teleports you within the world border. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_back_accessory.png) 随机·背饰<br>Random Back Accessory | 获得飞行能力，飞行速度随机。 | Grants flight at a random speed. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_hand_accessory.png) 随机·手饰<br>Random Hand Accessory | 改变挖掘速度。 | Changes mining speed. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_head_accessory.png) 随机·头饰<br>Random Head Accessory | 智力超过 100 时工作台产出加倍。 | Doubles crafting table output when Intelligence exceeds 100. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_necklace.png) 随机·项链<br>Random Necklace | 质感达到 50 时消除仇恨，低于 50 时吸引仇恨。 | Clears mob aggression at 50 Quality or more and attracts it below 50. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_ring.png) 随机·戒指<br>Random Ring | 每两分钟重抽药水效果。 | Rerolls a potion effect every two minutes. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_belt.png) 随机·腰带<br>Random Belt | 禁止睡觉，每晚随机缩短夜间时长。 | Prevents sleep and shortens each night by a random amount. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_charm.png) 随机·护符<br>Random Charm | 反弹弹射物。 | Reflects projectiles. |
| ![](AllIsRandom-Forge-1.20.1/src/main/resources/assets/all_is_random/textures/item/random_foot_accessory.png) 随机·足饰<br>Random Foot Accessory | 改变移动速度。 | Changes movement speed. |

</details>

## 随机·怀表 / Random Pocket Watch

主手或副手持表右键暂停。左键选中生物，右键打开菜单，可编辑属性、停用 AI、改变敌友关系、驯服、刷新、复制、粘贴、新建或移除生物。关闭界面即可恢复。

局域网和专用服务器中，任何存活的非旁观玩家都能暂停全服，无需管理员权限。同一时间只有发起人可以编辑同一维度内 64 格以内的生物，不能编辑玩家。放下怀表、死亡、进入旁观模式、切换维度、断线或超时都会恢复时间。聊天和网络连接继续运行。

**服主请留意**，复制生物会复制其携带的物品。每次全服时停默认最多 60 秒，按现实时间计算。未对局域网开放的单人世界不受此限制。

Right-click with the watch in either hand to stop time. Left-click a mob to select it, then right-click to edit its attributes, disable AI, change allegiance, tame, refresh, copy, paste, spawn or remove it. Close the editor to resume.

On LAN and dedicated servers, any living player outside Spectator mode can pause all dimensions without operator permissions. Only the player who started the pause can edit mobs within 64 blocks in the same dimension. Players cannot be selected. Putting away the watch, dying, entering Spectator mode, changing dimensions, disconnecting or reaching the time limit resumes play. Chat and networking remain active.

**Server owners should know** that copying mobs also copies their equipment and inventory. Each multiplayer pause lasts up to 60 real seconds by default. Private singleplayer worlds have no time limit.

## 配置 / Configuration

联机时在服务器上设置 `watchTimeoutSeconds`。Set `watchTimeoutSeconds` on the server for multiplayer.

| 加载器 / Loader | 文件 / File | 秒 / Seconds |
| --- | --- | --- |
| Forge | `config/all_is_random-common.toml` | 5–600 |
| NeoForge | `config/all_is_random-common.toml` | 1–3600 |
| Fabric | `config/all_is_random.json` | 1–3600 |

花、壳、蛋的冷却分别由 `randomGiverCooldown`、`randomWandCooldown`、`randomEggCooldown` 控制。每项默认为 20 游戏刻，可设为 0 至 200。

The Flower, Shell and Egg use `randomGiverCooldown`, `randomWandCooldown` and `randomEggCooldown`, respectively. Each defaults to 20 ticks and accepts 0 to 200.

## 构建与验证 / Build and test

六个目录是独立 Gradle 工程。将 `JAVA_HOME` 指向表中的构建 JDK，在对应工程目录中运行下列命令。成品位于 `build/libs/`。

Each directory is a standalone Gradle project. Set `JAVA_HOME` to the build JDK in the table. From the selected directory, run the appropriate command below and find the JAR in `build/libs/`.

| 任务 / Task | Windows | Linux / macOS |
| --- | --- | --- |
| Build | `.\gradlew.bat build` | `./gradlew build` |
| Forge GameTest | `.\gradlew.bat runGameTestServer` | `./gradlew runGameTestServer` |
| Fabric GameTest | `.\gradlew.bat runGameTest` | `./gradlew runGameTest` |
| NeoForge GameTest | `.\gradlew.bat -PregressionTests runGameTestServer` | `./gradlew -PregressionTests runGameTestServer` |

仓库根目录下运行 `node art/export.mjs` 可在 `verification/redraw/` 生成像素图预览。使用 Node.js 22 或更高版本。加上 `--install` 会重写六版的贴图和相关物品模型。

Use Node.js 22 or later to run `node art/export.mjs` at the repository root. It creates previews under `verification/redraw/`. Adding `--install` rewrites the textures and corresponding item models in all six projects.

## 许可 / License

本项目采用 [MIT 许可](LICENSE)。各 NeoForge 目录的 `TEMPLATE_LICENSE.txt` 适用于相应模板文件。

This project uses the [MIT License](LICENSE). The NeoForge template files are covered by the `TEMPLATE_LICENSE.txt` in each NeoForge directory.

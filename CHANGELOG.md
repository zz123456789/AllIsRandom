# 更新日志 / Changelog

## 1.3.0

### 中文

- 「随机·怀表」现在可以在专用服务器和对局域网开放的世界使用。任何非旁观模式的玩家都能主手或副手持表右键，暂停全服所有维度，无需管理员权限。
- 时停期间，只有发起者可以左键选中同一维度内 64 格以内的生物，右键编辑生命值、护甲、攻击力和敌友关系，或复制、粘贴、新建、删除生物。不能选中其他玩家。复制生物也会复制它携带的物品。
- 关闭界面、放下怀表、死亡、切换维度或离线后，时间恢复流动。联机时每次最多暂停 60 秒，服主可以通过 `watchTimeoutSeconds` 调整。未对外开放的单人世界仍可一直暂停。
- 重绘物品和方块的 16×16 贴图，保留彩虹和问号。头盔、胸甲、护腿和靴子都有对应的穿戴纹理，胸甲背后也能看到问号。
- 「随机·弓」现在沿用原版弓的持握和三段拉弓动作，拉满需要 20 游戏刻。修复了 NeoForge 1.20.6 松弦时无法触发随机效果的问题。只有成功发射才会消耗「随机·箭」。
- 修复了怀表选中生物时光标位置偏移、刷新后部分属性未还原，以及切换世界后「随机·头盔」仍显示上个世界的生物外观等问题。
- 新增 Forge 1.19.2 版，包含「随机·村民」「随机·虫洞」和八种 Curios 饰品。Forge 1.19.2 和 1.20.1 需要 Curios API，Fabric 1.20.1 需要 Fabric API，NeoForge 1.20.6、1.21.1 和 26.1.2 无需额外前置。请按游戏版本和加载器选一个文件，客户端和服务端一起替换旧版。

### English

- The Random Pocket Watch now works on dedicated servers and in worlds opened to LAN. Anyone outside Spectator mode can right-click with the watch in either hand to pause every dimension for everyone. No operator permissions are required.
- Only the player who paused time can edit mobs. Left-click a mob within 64 blocks in the same dimension, then right-click to change its health, armor, attack damage or allegiance. You can also copy, paste, spawn or remove mobs. Players cannot be selected. Copies include the items the mob carries.
- Time resumes when you close the editor, put away the watch, die, change dimensions or disconnect. The default multiplayer limit is 60 seconds per use. Server owners can adjust `watchTimeoutSeconds`. Private singleplayer worlds still have no time limit.
- Redrew the 16×16 item and block textures with rainbow accents and question marks. The helmet, chestplate, leggings and boots now have matching worn textures. Look for the question mark on the back of the chestplate.
- The Random Bow now uses the vanilla bow’s hand positions and three draw stages, reaching full power after 20 ticks. Fixed the random effect failing to trigger on release in NeoForge 1.20.6. Only successful shots consume a Random Arrow.
- Fixed off-center mob selection in the watch editor, attributes that stayed changed after a refresh and Random Helmet disguises carrying over between worlds.
- Added Forge 1.19.2 support, including the Random Villager, Random Wormhole and all eight Curios accessories. Forge 1.19.2 and 1.20.1 require Curios API. Fabric 1.20.1 requires Fabric API. NeoForge 1.20.6, 1.21.1 and 26.1.2 have no extra dependencies. Choose one file for your Minecraft version and loader, then replace the old file on both client and server.

## 1.2.0

- Fixed dedicated-server loading of the Random Pocket Watch and disabled its pause screen in LAN worlds.
- Limited random sword damage to direct player melee attacks; projectiles and thorns no longer inherit it when the player holds the sword.
- Fixed the promised unbreakable behavior of the Random Pickaxe and Random armor.
- Restricted Random Bow ammunition to Random Arrows and consumed ammo only after a successful entity spawn.
- Prevented bonus pickaxe drops from canceled/failed mining and respected `doTileDrops` for both custom drop paths.
- Fixed potion use by non-player consumers and preserved bottles when the player's inventory is full.
- Rejected NaN/infinite time-stop attribute values and reset Random Boots tracking on dimension changes and server shutdown.
- Fixed pocket-watch refresh restoring generic attribute values instead of each creature type's defaults; queued clipboard and message updates safely on the client thread.
- Fixed flight restoration after swapping back accessories, game-mode changes, and transferred stacks; fixed the Random Belt's first-night reroll.
- Corrected the required Curios dependency in the project documentation and added dedicated-server regression tests.

## 1.0.0

- Initial release for Minecraft 1.20.1 (Forge).
- Added 16 items and 1 block: Random Giver, Random Shell, Random Spawn Egg, Random Potion, Random Sword, Random Pickaxe, Random Boots, Random Chestplate, Random Leggings, Random Helmet, Random Bow, Random Arrow, Random Block, Random Box, Random Music, Random Firework, and Random Pocket Watch.
- Added configurable cooldowns for the Random Giver, Random Shell, and Random Spawn Egg.
- Added compatibility with modded items, blocks, entities, sounds, and loot tables where applicable.

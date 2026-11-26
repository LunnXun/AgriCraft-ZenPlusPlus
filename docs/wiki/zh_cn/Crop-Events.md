# 作物事件、单株状态与修饰器 (Crop Events & Modifiers)

[← 返回 Wiki 首页](./Home.md) | [← 作物脚本](./Plants.md) | [进阶机制与实战示例 →](./Advanced-and-Examples.md) | [🌐 English](../en_us/Crop-Events.md)

AgriCraft Zen++ 支持在**启动期通过脚本注册事件回调**，在游戏运行时由离散作物事件按需触发，从而针对**单株作物实例**实现灌注、条件掉落、多年生作物、环境响应、附近玩家 NBT 检测以及动态修饰器，且不会修改共享植物定义，也不将作物架变为每 tick 更新的方块实体。

```zenscript
import mods.agricraft.Crops;
import mods.agricraft.Plants;
```

---

## 1. 双入口注册与执行顺序

所有事件同时支持**全局入口**与**植物级 Builder 入口**：

| 入口 | 作用范围 | 注册方式 |
| :--- | :--- | :--- |
| `mods.agricraft.Crops` | 全部作物 | `Crops.onHarvestPrepare(function(event) { ... });` |
| `PlantBuilder`（`Plants.create/modify`） | 仅绑定该 ID 的作物 | `.onHarvestPrepare(function(event) { ... })`（须以 `.register()` 提交） |

### 执行与事务规则
1. **固定顺序**：同一事件先执行所有 **全局回调**，再执行该植物的 **植物级回调**；同级别内按脚本加载/注册顺序依次执行。
2. **多脚本合并**：多次 `Plants.modify(id)` 注册的回调按序追加；`Plants.create(id)` 重建植物时会清空该 ID 先前绑定的植物级回调。
3. **原子提交与错误回滚**：
   - 启动期若某 `PlantBuilder` 校验失败（或整个 Loader 出错），其附带的回调不会生效。
   - 运行时每个回调在独立草稿（Draft）上执行；若回调抛出异常，**仅回滚该回调的未完成修改**，不影响作物已有状态与其他无关回调；高频重复错误按 `(范围, 事件类型, 脚本行号)` 自动限流记录。

---

## 2. 八大事件一览

### 2.1 `onPlant`（种植事件 — `CropPlantEvent`）
在校验原版种植条件后、正式写入种子前触发。可取消种植，或在未取消时为刚种下的单株写入初始 `data` / `modifiers` / `tooltips`。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文（此时 `plantId`、`growth`/`gain`/`strength` 已反映待种下的种子）。 |
| `event.source` | `string` | 种植来源：`"PLAYER"`、`"AUTOMATED"`、`"SPREAD"`、`"MUTATION"`、`"SPAWN"`、`"TROWEL"`。 |
| `event.player` | `IPlayer`（可空） | 操作玩家（自动化、扩散、变异、自然生成时为 `null`）。 |
| `event.seedItem` | `IItemStack`（可空） | 源种子物品栈只读副本（可读取种子 NBT，扩散/变异/自然生成时为 `null`）。 |
| `event.canceled` / `event.cancel()` | `bool` | 取消后阻止种植且不消耗种子（对扩散/变异/自然生成则阻止写入）。 |

### 2.2 `onInteract`（右键交互事件 — `CropInteractEvent`）
玩家右键**已种植作物**时触发，**排在最前面（包括耙子、剪枝剪、园艺铲、调试器以及默认施肥/收获之前）**。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文。 |
| `event.player` | `IPlayer` | 右键交互的玩家。 |
| `event.hand` | `string` | `"MAIN_HAND"` 或 `"OFF_HAND"`。 |
| `event.heldItem` | `IItemStack`（可空） | 手持物品只读副本（空手时为 `null`）。 |
| `event.consumeHeldItem(int count)` | 方法 | 消耗手持物品（创造模式默认不扣除）；另有重载 `consumeHeldItem(count, ignoreCreative)`。仅在回调正常返回后生效。 |
| `event.canceled` / `event.cancel()` | `bool` | 取消后拦截所有后续默认行为（包括专用工具、施肥与收获）。 |

### 2.3 `onFertilize`（施肥事件 — `CropFertilizeEvent`）
对已种植作物使用骨粉或脚本自定义肥料时触发。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文。 |
| `event.player` | `IPlayer`（可空） | 施肥玩家（自动化施肥可为 `null`）。 |
| `event.fertilizerItem` | `IItemStack`（可空） | 使用的肥料物品栈只读副本。 |
| `event.fertilizerId` | `string`（可空） | 骨粉为 `"minecraft:bonemeal"`，脚本肥料为其注册 ID。 |
| `event.canTriggerMutation` | `bool` | 该肥料是否支持触发突变。 |
| `event.allowed` | `bool`（可读写） | 是否允许本次施肥（默认为植物的 `bonemeal` 设置，可覆写 `bonemeal(false)`）。 |
| `event.consumeItem` | `bool`（可读写） | 成功后是否消耗肥料物品（默认 `true`）。 |
| `event.skipDefaultGrowth` | `bool`（可读写） | 设为 `true` 时视为施肥已处理（按 `consumeItem` 扣物品），但**跳过默认催熟生长检查**。 |
| `event.canceled` / `event.cancel()` | `bool` | 拒绝本次施肥（不成长也不消耗物品）。 |

### 2.4 `onGrowthCheck`（生长检查事件 — `CropGrowthCheckEvent`）
未成熟的已种植作物进行生长判定**之前**触发（此时 `event.crop.stage` 仍为生长前的阶段；若需在真正长高后更新提示或触发特效，请使用 `onGrown`）。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文。 |
| `event.source` | `string` | 触发来源：`"NATURAL"`（随机刻）或 `"FERTILIZER"`（肥料催熟）。 |
| `event.player` | `IPlayer`（可空） | 触发施肥的玩家（随机刻时为 `null`）。 |
| `event.baseFertile` | `bool`（只读） | 原版肥力判定结果（土壤、顶部空气、光照、周围方块条件）。 |
| `event.fertile` | `bool`（可读写） | 本次生效的肥力判定，可覆写原版条件。 |
| `event.growthStep` | `int`（可读写） | 本次生长成功时推进的阶段数（默认 `1`，须 `>= 0`）。 |
| `event.modifiers` | `CropModifiers` | 仅对本次生长检查生效的临时修饰器（支持 `growthChance`）。 |
| `event.canceled` / `event.cancel()` | `bool` | 取消本次生长。 |

### 2.5 `onGrown`（生长完成事件 — `CropGrownEvent`）
作物通过随机刻、肥料或洒水器**实际推进阶段之后**触发的不可取消后置通知。适合刷新与阶段相关的同步提示（`tooltips`）、记录成长计数或响应成熟瞬间（`becameMature`）。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文（此时 `stage`、`mature`、`matureLocked`、`renderStage` 均已反映**生长后**状态，可修改 `data` / `modifiers` / `tooltips` / `setStage` / `setRenderStage`，回调抛异常时仅回滚本次回调修改，不回滚已发生的生长）。 |
| `event.source` | `string` | 触发来源：`"NATURAL"`（随机刻/洒水器）或 `"FERTILIZER"`（肥料催熟）。 |
| `event.player` | `IPlayer`（可空） | 触发施肥的玩家（随机刻或自动化时为 `null`）。 |
| `event.fromStage` | `int` | 生长前的逻辑阶段索引。 |
| `event.toStage` | `int` | 生长后的逻辑阶段索引。 |
| `event.delta` | `int` | 本次实际推进的阶段差值（`toStage - fromStage`）。 |
| `event.becameMature` | `bool` | 本次生长是否刚刚使作物从未成熟变为成熟。 |

### 2.6 `onHarvestPrepare`（收获准备事件 — `CropHarvestPrepareEvent`）
成熟作物准备计算掉落前触发。**每次收获仅执行一次**（不会因 Gain 产生多轮判定而重复触发）。人工收获、自动化收获、破坏作物与耙子清除均统一经过此事件。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文。 |
| `event.source` | `string` | 来源：`"HARVEST"`（玩家人工）、`"AUTOMATED"`（无玩家或 `FakePlayer`）、`"BREAK"`（破坏）、`"RAKE"`（耙子）。 |
| `event.player` | `IPlayer`（可空） | 操作玩家（自动化或无玩家时可为 `null`）。 |
| `event.modifiers` | `CropModifiers` | 仅对本次收获生效的临时修饰器（支持 `harvestTrials`、`productChance`、`productAmount`）。 |
| `event.addExtraDrop(IItemStack stack)` | 方法 | 追加本次收获的额外掉落物（整个收获仅追加一次，不随轮数翻倍）。 |
| `event.extraDrops` | `IItemStack[]` | 已追加的额外掉落只读快照。 |
| `event.resetStage` | `int`（可读写） | 收获后重置到的生长阶段（默认 `0`，仅对 `"HARVEST"`/`"AUTOMATED"` 生效，可用于多年生作物）。 |
| `event.canceled` / `event.cancel()` | `bool` | 对 `"HARVEST"`/`"AUTOMATED"`：取消整次收获（不掉落、不重置阶段）；<br>对 `"BREAK"`/`"RAKE"`：**仅取消成熟产物掉落**（不阻止破坏/耙除本身）。 |

### 2.7 `onHarvested`（收获完成事件 — `CropHarvestedEvent`）
掉落物生成完成后的不可取消后置通知。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 作物上下文（在 `"HARVEST"`/`"AUTOMATED"` 下阶段已重置为 `resetStage`）。 |
| `event.source` | `string` | 来源（`"HARVEST"` / `"AUTOMATED"` / `"BREAK"` / `"RAKE"`）。 |
| `event.player` | `IPlayer`（可空） | 操作玩家。 |
| `event.drops` | `IItemStack[]` | 本次实际生成的全部掉落物只读快照。 |
| `event.resetStage` | `int` | 收获后重置到的阶段值。 |

### 2.8 `onRemove`（移除事件 — `CropRemoveEvent`）
植物从作物架被移除前触发（**区块卸载不会触发**）。不可取消。

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `event.crop` | `CropContext` | 目标作物上下文。 |
| `event.reason` | `string` | 移除原因：`"BREAK"`、`"TROWEL"`、`"RAKE"`、`"SOIL_LOST"`、`"OVERTAKE"`、`"REPLACED"`。 |
| `event.player` | `IPlayer`（可空） | 操作玩家。 |
| `event.modifiers` | `CropModifiers` | 本次移除的临时修饰器（支持 `seedDropChance`）。 |
| `event.setSeedDropTag(String key, IData value)` | 方法 | 显式向本次掉落的种子写入指定 NBT 键（默认种子不携带 `customData`，以保持堆叠）。 |
| `event.setSeedDropData(IData map)` | 方法 | 显式向本次掉落的种子合并一组 NBT 键值。 |

---

## 3. 作物上下文：`CropContext`（`event.crop`）

### 3.1 坐标、属性与 NBT

| 成员 | 类型 | 说明 |
| :--- | :--- | :--- |
| `world` / `pos` / `x` / `y` / `z` / `dimension` | `IWorld` / `IBlockPos` / `int` | 作物所在世界、标准坐标与维度 ID。 |
| `hasSeed` / `plantId` / `soilId` / `crossCrop` | `bool` / `string` | 是否有植物、植物 ID、下方土壤 ID、是否为双作物架。 |
| `growth` / `gain` / `strength` / `analyzed` | `int` / `bool` | 基因三围与分析状态。 |
| `stage` / `maxStage` / `growthStages` / `baseGrowthStages` | `int` | 当前草稿逻辑阶段（`0..maxStage`）、最大阶段索引、当前**有效**总阶段数、植物定义的基础总阶段数。 |
| `mature` / `matureLocked` / `fertile` | `bool` | 是否成熟（考虑成熟锁与有效阶段数）、是否处于成熟锁状态、是否肥沃。 |
| `renderStage` / `textureCount` | `int` | 当前生效的渲染贴图帧索引（`0..textureCount-1`）与植物已拼接的贴图总帧数。 |
| `setStage(int stage)` | 方法 | 显式设置逻辑阶段（自动 clamp 到 `0..maxStage`；`< maxStage` 会清除成熟锁并同步基准进度，`>= maxStage` 直接成熟并上锁；走草稿事务，在 `onRemove` 中忽略）。 |
| `setRenderStage(int frame)` / `clearRenderStage()` | 方法 | 显式锁定单株渲染帧（clamp 到 `0..textureCount-1`，不改变逻辑阶段与成熟判定）或恢复自动比例映射（走草稿事务并同步到客户端，`onRemove` 中忽略）。 |
| `tileNbt` | `IData`（**只读**） | `TileEntityCrop` 完整 NBT 只读快照（包含 `ForgeData`、当前草稿 `stage` / `agri_zen_stage` 与 `customData`），禁止直接覆写。 |
| `data` | `CropData` | 单株脚本持久化自定义数据（独立存在 `agri_zen_data` 子标签，不会向客户端同步）。 |
| `modifiers` | `CropModifiers` | 保存在单株上的持续修饰器（存盘，不向客户端同步）。 |
| `tooltips` | `CropTooltips` | 保存在单株上的具名状态提示（同步到客户端，自动在 HWYLA 与 TOP 显示）。 |

### 3.2 `CropData` 与 `CropTooltips`

- **`CropData`**（`event.crop.data`）：
  - `getInt(key, def)` / `setInt(key, val)`
  - `getDouble(key, def)` / `setDouble(key, val)`（仅限有限数值）
  - `getBool(key, def)` / `setBool(key, val)`
  - `getString(key, def)` / `setString(key, val)`
  - `getData(key)` / `setData(key, IData)` / `asData()`（只读完整 `IData` 快照）
  - `has(key)` / `remove(key)` / `clear()` / `empty`
- **`CropTooltips`**（`event.crop.tooltips`）：
  - `set(String key, String text)` / `get(String key)` / `has(String key)` / `remove(String key)` / `clear()` / `empty`

### 3.3 环境与附近玩家查询

| 成员 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `light` / `skyLight` / `blockLight` | `int` | 综合光照、天空光照、方块光照。 |
| `raining` / `thundering` / `canSeeSky` | `bool` | 下雨、雷暴、是否露天。 |
| `worldTime` / `dayTime` / `daytime` | `long` / `long` / `bool` | 世界总刻、当天时刻（`0..23999`）、是否为白天。 |
| `biomeId` / `temperature` / `rainfall` / `redstonePower` | `string` / `float` / `int` | 生物群系 ID、温度、降雨率、周围红石信号强度。 |
| `countBlocks(IIngredient \| PlantStack, x1, y1, z1, x2, y2, z2)` | `int` | 统计相对坐标范围内的匹配方块数量（体积上限 4096 格）。 |
| `nearestPlayer(double radius [, bool includeFake])` | `CropPlayerView`（可空） | 查找最近玩家；搜索半径上限 `128` 格，默认排除 `FakePlayer`、观战者与死亡玩家；等距按 UUID 稳定排序。 |
| `nearbyPlayers(double radius [, bool includeFake])` | `CropPlayerView[]` | 返回半径内全部符合条件玩家（按距离升序、等距按 UUID 排序）。 |

**`CropPlayerView` 属性**：
- `player` (`IPlayer`)、`name` (`string`)、`uuid` (`string`)、`distance` (`double`)、`fake` (`bool`)
- `nbt` (`IData` 只读完整玩家 NBT 快照)、`forgeData` (`IData` 只读 `ForgeData` 快捷视图)

---

## 4. 修饰器与合成管线 (`CropModifiers`)

`event.crop.modifiers`（持续存盘）与 `event.modifiers`（本次事件临时）提供完全一致的方法，重复设置同一 `name` 时**直接替换原值**，不会反复叠加：

| 目标属性 | 方法签名（均可带可选末尾 `int priority`，默认 `0`） | 基准值与范围 |
| :--- | :--- | :--- |
| 生长概率 | `setGrowthChance(name, op, value [, priority])`<br>`removeGrowthChance(name)` / `hasGrowthChance(name)` | `growthChanceBase + growth * growthChanceBonus`，限制在 `0.0 ~ 1.0` |
| 生长阶段数（仅持续） | `setGrowthStages(name, op, value [, priority])`<br>`removeGrowthStages(name)` / `hasGrowthStages(name)` | 植物基础阶段数 `baseStages`，向下取整并限制在 `1 ~ 64`（**仅允许在 `event.crop.modifiers` 上修改**；在临时 `event.modifiers` 上调用将抛出异常并回滚当前回调） |
| 收获轮数 | `setHarvestTrials(name, op, value [, priority])`<br>`removeHarvestTrials(name)` / `hasHarvestTrials(name)` | `(gain + 3) / 3`，向下取整并限制在 `0 ~ 64` |
| 单项产物概率 | `setProductChance(productId \| index, name, op, value [, priority])`<br>`removeProductChance(productId \| index, name)` / `hasProductChance(...)` | 产物基础 `chance`，限制在 `0.0 ~ 1.0`（可将 `0.0` 抬升为可掉落） |
| 单项产物数量 | `setProductAmount(productId \| index, name, op, value [, priority])`<br>`removeProductAmount(productId \| index, name)` / `hasProductAmount(...)` | 每轮掷出的 `[min, max]` 数量，向下取整并限制在 `0 ~ 256` |
| 种子掉落概率 | `setSeedDropChance(name, op, value [, priority])`<br>`removeSeedDropChance(name)` / `hasSeedDropChance(name)` | `seedDropChanceBase + stage * seedDropChanceBonus`，限制在 `0.0 ~ 1.0` |
| 通用管理 | `remove(name)` / `clear()` / `empty` | 按名称移除所有目标下的同名修饰器，或清空全部 |

- **操作类型 `op`**（不区分大小写）：`"SET"`（覆写）、`"ADD"`（加减）、`"MULTIPLY"`（乘算）。
- **固定合成顺序**：`base → SET（priority 更高胜出；同级临时覆写持续；再同级后写入覆写前者）→ ADD（求和）→ MULTIPLY（连乘）→ clamp`。

---

## 5. 动态生长阶段、进度换算与贴图解耦

AgriCraft Zen++ 支持在**启动期**通过 `PlantBuilder.growthStages(int)` 设定植物默认逻辑阶段数（`1 ~ 64`），也支持在**运行时**通过单株持续修饰器 `event.crop.modifiers.setGrowthStages(...)` 动态调整某株作物的有效阶段数 `effectiveStages`（`1 ~ 64`）。该有效阶段数统一作用于生长步进、成熟判定、收获逻辑、调试器信息、HWYLA / The One Probe 进度显示以及 ComputerCraft / OpenComputers（`getGrowthStage`）。

在同一回调中修改 `setGrowthStages` / `removeGrowthStages` / `setStage` / `setRenderStage` 后，下一行读取 `event.crop.growthStages`、`event.crop.stage`、`event.crop.mature`、`event.crop.renderStage` 会**立即反映最新草稿值**；若回调后续抛出异常，所有阶段与渲染帧改动会随草稿一并原子回滚。

### 5.1 进度换算与成熟锁规则（以 `baseStages` 为分界）

为了兼顾惩罚真实感、缩减无损往返与已成熟体验，当单株 `effectiveStages` 变化时按以下规则换算（以下示例按 1-based 展示步数说明，原版 8 阶段作物中 `stage = 5` 显示为 `6/8 = 75%`，`stage = 7` 显示为 `8/8` 成熟）：

| 区间 / 状态 | 换算规则 | 示例（以 `baseStages = 8` 为例） |
| :--- | :--- | :--- |
| **成熟锁（已成熟不倒退）** | 作物成熟后即锁定成熟态；此后无论 `effectiveStages` 增大或减小都保持成熟。 | `8/8 → 4/4 → 8/8`、`8/8 → 12/12` |
| **惩罚区间（`effectiveStages >= baseStages`）** | 未成熟时全程追踪**绝对步数**，避免按比例稀释惩罚效果；若惩罚期间已推进超过基础上限，移除惩罚回到原阶段数时**直接成熟并上锁**。 | `6/8 → 6/12 → 6/8`；若在 `12` 阶段下长到 `10/12`，移除惩罚回到 `8` 时直接成熟上锁（`8/8`） |
| **缩减区间（`1 < effectiveStages < baseStages`）** | 未成熟时按比例向下取整换算，同时在服务端无损保留内部基准进度；缩减期间绝不会仅因舍入提前跳变成熟；期间继续生长按比例折算，长满触发成熟锁。 | `6/8 → 3/4 → 6/8`（无损恢复）；`7/8 → 3/4` 仍未成熟且恢复回 `7/8`；在 `3/4` 下继续长 `+1` 变为 `4/4` 触发成熟锁，恢复 `8` 后仍保持 `8/8` |
| **单阶段特例（`effectiveStages == 1`）** | 立即成熟并进入成熟锁。 | `1/8 → 1/1`（立即成熟上锁） |

**成熟锁解除边界（「显式降级即解锁」）**：
- 正常收获重置且 `resetStage < maxStage`（`resetStage == maxStage` 时保持成熟锁）；
- 使用剪枝剪（`ItemClipper`）扣减 1 阶段；
- 园艺铲（`ItemTrowel`）触发 `trowelDebuff > 0` 降级（`trowelDebuff == 0` 且保留数据时维持成熟锁与无损基准进度）；
- 脚本显式调用 `event.crop.setStage(n)` 且 `n < maxStage`（`n >= maxStage` 则立即成熟并上锁）；
- 作物被移除或重新种植。

### 5.2 贴图比例映射、显式帧覆盖与精简同步

- **自动比例映射（告别取模回绕）**：逻辑阶段 `stage` 与植物拼接贴图帧 `0 .. textureCount - 1` 解耦，规则固定为：
  - `stage == 0` → 第 `0` 帧；
  - `mature == true` 或 `effectiveStages == 1` → 最后一帧（`textureCount - 1`）；
  - 其余中间阶段 → `floor(stage * (textureCount - 1) / (effectiveStages - 1))`。
  - `STEM` 渲染模式已解除对 `stage >= 6` 与 `Constants.MATURE` 的硬编码，任意阶段数与贴图数下均可平滑抬升藤蔓并在视觉成熟时渲染果实。
- **可选单株视觉帧覆盖**：调用 `event.crop.setRenderStage(frame)` 可将单株显示固定在 `plant_textures` 中的某一帧（不改变逻辑阶段与成熟判定），调用 `event.crop.clearRenderStage()` 恢复自动比例映射。所需贴图仍须在启动期声明以便拼接进图集。
- **精简网络同步与旧存档兼容**：
  - 客户端同步包仅携带 `tooltips` 与阶段视觉字段（`effectiveStages`、`matureLocked`、`renderStageOverride`），**绝不下发** `customData`、修饰器明细或内部基准进度 `canonicalStep`，确保 HWYLA（客户端）与 The One Probe（服务端）展示完全一致；
  - 缺少新标签的旧存档无需迁移、零额外开销平滑加载；旧存档中已成熟的作物首次施加阶段惩罚时也会自动进入成熟锁而不倒退。

---

## 6. 单株状态生命周期与铲子移植

| 场景 | 单株 `data` / `modifiers` / `tooltips` / 阶段状态行为 |
| :--- | :--- |
| 正常收获（重置至 `resetStage`） | **保留** `data` / `modifiers` / `tooltips` / `renderStageOverride`；若 `resetStage < maxStage` 则解除成熟锁并重置阶段进度 |
| 存档读写、区块卸载与重新加载 | **完整保留**（区块卸载不触发 `onRemove`；若整合包更新调高了 `baseStages`，已上成熟锁的存盘作物会自动对齐到新的满阶段） |
| 破坏重种、变异、扩散、杂草侵占、耙除 | **清空**（可在 `onPlant` / `onRemove` 中按需处理） |
| 园艺铲（`ItemTrowel`）移栽 | **默认不保留**；推荐在植物 Builder 上调用 `.keepDataOnTrowel(true / false)` 单独覆写（全局配置 `Trowel Preserve Script Data` 当前为 `[WIP]`，详见仓库根目录 `WIP.md`）；移栽阶段会提前传入 `onPlant`，允许脚本在 `onPlant` 中通过 `event.crop.setStage(...)` 覆写 |
| 掉落种子与剪枝（`ItemClipping`） | **默认不写入 `customData`**（保证同种种子可正常堆叠）；需随种子遗传时，在 `onRemove` 显式调用 `setSeedDropTag` / `setSeedDropData` 并在 `onPlant` 通过 `event.seedItem` 读回 |

---

## 7. 完整实战示例

```zenscript
import mods.agricraft.Crops;
import mods.agricraft.Plants;

// 1. 全局规则：露天雨天所有作物收获轮数 +1
Crops.onHarvestPrepare(function(event) {
    if (event.crop.raining && event.crop.canSeeSky) {
        event.modifiers.setHarvestTrials("rain_bonus", "ADD", 1.0);
    }
});

// 2. 植物级规则：12 阶段解耦 + 诅咒/祝福动态改阶段数 + 下界之星永久灌注 + 附近玩家 NBT 解锁隐藏金粒
Plants.modify("vanilla:wheat_plant")
    .growthStages(12)
    .keepDataOnTrowel(true)
    .product(Plants.product(<minecraft:gold_nugget>, 1, 2, 0.0, true).id("hidden_gold"))
    .onInteract(function(event) {
        if (!isNull(event.heldItem) && event.heldItem.matches(<minecraft:nether_star>)) {
            if (!event.crop.data.getBool("star_infused", false)) {
                event.crop.data.setBool("star_infused", true);
                event.crop.modifiers.setGrowthChance("star", "MULTIPLY", 1.5);
                // 祝福：将单株有效阶段数减半（缩减区间按比例换算且移除后可无损恢复）
                event.crop.modifiers.setGrowthStages("star_speed", "MULTIPLY", 0.5);
                event.crop.tooltips.set("star", "§e星辰灌注");
                event.consumeHeldItem(1);
                event.cancel();
            }
        } else if (!isNull(event.heldItem) && event.heldItem.matches(<minecraft:ice>)) {
            // 冰封示例：增加 +4 阶段惩罚并锁定视觉渲染在第 2 帧
            event.crop.modifiers.setGrowthStages("frost_curse", "ADD", 4.0);
            event.crop.setRenderStage(2);
            event.crop.tooltips.set("frost", "§b霜冻减速");
            event.consumeHeldItem(1);
            event.cancel();
        }
    })
    .onHarvestPrepare(function(event) {
        val near = event.crop.nearestPlayer(12.0);
        if (!isNull(near) && !isNull(near.forgeData.memberGet("blessed"))) {
            event.modifiers.setProductChance("hidden_gold", "blessing", "SET", 0.35);
        }
        if (event.crop.data.getBool("star_infused", false)) {
            event.resetStage = 3;
        }
    })
    .onHarvested(function(event) {
        val count = event.crop.data.getInt("harvests", 0) + 1;
        event.crop.data.setInt("harvests", count);
    })
    .register();
```

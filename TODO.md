# AgriCraft Zen++ TODO

记录日期：2026-11-17；最近完善：2026-11-22。未勾选的条目均为后续计划，尚未在 2.19.1 中实现。

后续规划按依赖关系拆分为 **M1 → M2 → M3** 三个阶段里程碑逐步落地。

## 已有能力

- [x] 一种植物可以产出多种物品，连续调用 `product(...)` 或 `addProduct(...)` 即可追加。
- [x] 每项产物可以设置独立概率：`product(item, min, max, chance, required)`，其中 `chance` 的范围为 `0..1`。
- [x] 使用 `setProducts(...)` 替换整个产物列表，或使用 `clearProducts()` 清空列表。

例如，将已有植物改成产出圆石，并有概率额外产出铁锭：

```zenscript
import mods.agricraft.Plants;

Plants.modify("example:crop_a")
    .clearProducts()
    .product(<minecraft:cobblestone>, 1, 3, 1.0, true)
    .product(<minecraft:iron_ingot>, 1, 1, 0.25, true)
    .register();
```

将 `example:crop_a` 替换为已有植物的 ID。两种产物可以在同一次收获中同时出现，概率独立计算，不要求总和为 1。`required` 表示该产物无效时是否让整株植物定义失效，并不表示必定掉落。

概率和数量范围均按每轮产物判定计算。作物的产量属性（Gain）可能让一次收获进行多轮判定，因此 `0.25` 不一定等于“每次收获有 25% 的概率至少获得一个铁锭”。

---

## M1：单项产物标识与启动期概率修改

- [x] 为产物增加可选的稳定标识（`Plants.product(...).id("bonus_iron")`、`PlantProductModifier.id("...")`），供启动期编辑与后续运行时具名修饰器稳定引用，并校验同一植物内产物 `id` 唯一且匹配 `[a-z0-9_.-]+`。
- [x] 在启动期修改已有植物时，提供双轨定位方式与 `PlantProductModifier` 子编辑器（以 `.build()` 返回 `PlantBuilder`），支持单项编辑而不必重建整个列表：
  - 按索引定位（`productAt(int index)`）；
  - 按稳定标识定位（`productById(String id)`）；
  - 按物品匹配定位（`modifyProduct(IIngredient / PlantStack)`，区分不同 metadata 与规范化 NBT，支持 `ignoreMeta` / `ignoreTags`）；当命中 0 条或 2 条及以上时**直接报错并要求显式指定索引、`id` 或更精确的条件**；
  - 同时提供一行快捷方法 `setProductChance(index / id / ingredient / stack, chance)`。
- [x] 为 `PlantProduct` 与 `PlantProductModifier` 提供 `setChance(double)`（严格校验 `0..1` 有限数值）、`amount(int min, int max)`、`required(boolean)`，并在 `PlantProductModifier` 上支持 `remove()`（禁止与同次编辑混用），与现有脚本事务校验保持一致。
- [x] 启动期产物定义继续沿用“每轮 Gain 判定独立计算概率和数量范围”的现有语义；`chance == 0.0` 的产物在 JEI 与农业日志中保留显示，且自动排在正概率产物之后输出。

### M1 测试与文档

- [x] 测试多种产物、独立概率、`setChance(0)`、`setChance(1)` 和非法数值。
- [x] 测试索引定位、不同 metadata / NBT 物品匹配、多条命中报错、补绑/重命名 `id`、`amount`/`required`/`remove`、JEI/日志 0 概率排后输出及真实 ZenScript 编译执行。
- [x] 在中英文 Wiki 中补充已有多产物 API、产物 `id` 与启动期单项编辑 / `setChance` 说明。

---

## M2：事件驱动的单株作物定制与修饰器框架

启动时通过脚本注册回调，运行时在对应离散作物事件发生时按需执行。动态行为不依赖运行时重载脚本，也**不**将 `TileEntityCrop` 改为每 tick 运行的 `ITickable`。

### 注册维度与事件入口

- [x] 同时支持**全局入口**（`mods.agricraft.Crops`）与**植物级 Builder 入口**（`PlantBuilder`）。
- [x] 明确执行顺序为 **`全局回调 → 植物级回调`**，同级别内按脚本加载/注册顺序执行；多次 `Plants.modify(...)` 注册的回调按序追加，`Plants.create(...)` 重置该 ID 回调，校验失败的 Builder 不提交其回调。
- [x] 增加并明确以下事件入口、取消规则与结果通知：
  - `onPlant`：种植事件，区分来源（`PLAYER`、`AUTOMATED`、`SPREAD`、`MUTATION`、`SPAWN`、`TROWEL`），提供可为空的操作玩家与源种子物品栈（便于按需读取种子 NBT），支持取消与初始状态提交。
  - `onInteract`：右键交互事件，针对已种植作物并**排在所有默认行为及 AgriCraft 专用工具之前**，支持读取/消耗手持物品（`consumeHeldItem`）与取消默认行为。
  - `onFertilize`：施肥事件，补齐可为空的 `player` 上下文与肥料信息，支持覆写 `allowed`（含覆写 `bonemeal(false)`）、`consumeItem`、`skipDefaultGrowth` 或取消。
  - `onGrowthCheck`：生长检查事件，携带触发来源（`NATURAL` / `FERTILIZER`），支持读取/覆写 `fertile`、修改本次生长概率修饰器、调整 `growthStep` 或取消生长。
  - `onHarvestPrepare` / `onHarvested`：收获准备与收获后事件。`onHarvestPrepare` **每次收获仅执行一次**（而非每轮 Gain 判定执行一次），在掉落随机判定前确定本次有效收获轮数与各项产物的最终概率/数量快照（含将原概率为 `0` 的产物改为可掉落），支持 `addExtraDrop` 与 `resetStage`；人工/自动收获取消拦截整次收获，破坏/耙除取消仅抑制成熟产物掉落。
  - `onRemove`：作物移除事件，区分 `BREAK`、`TROWEL`、`RAKE`、`SOIL_LOST`、`OVERTAKE`、`REPLACED`；**区块卸载不触发 `onRemove`**；支持 `seedDropChance` 修饰与显式种子 NBT 写入。
- [x] 统一人工收获（`onHarvest`）、自动化收获（无玩家 / `FakePlayer`，兼容 EnderIO / ActuallyAdditions / Botania 号角）、破坏作物（`onBroken` / `BlockCrop.getDrops`）与耙子清除（`onRaked`）的掉落计算规则，保留并透传各自操作上下文，避免重复应用或绕过修饰器。

### 作物上下文、坐标、NBT 与环境查询

- [x] 提供作物上下文 `CropContext`，包含当前作物实例、世界（`IWorld` / `dimension`）、坐标（`IBlockPos` 与便捷 `x/y/z`）以及可为空的操作玩家；无玩家参与的自动化操作正常工作。
- [x] 分层暴露植株自身数据：
  - 结构化只读属性（`plantId`、`hasSeed`、`growth`/`gain`/`strength`、`analyzed`、`stage`、`maxStage`、`growthStages`、`mature`、`fertile`、`crossCrop`、`soilId`）；
  - TileEntity 完整 NBT 的**只读 `IData` 快照**（`tileNbt`，含 `ForgeData`），禁止直接覆写底层 TileEntity NBT；
  - 单株脚本专用可读写强类型 **`CropData`**（`data`，存在 `agri_zen_data` 子标签，与 AgriCraft 原生字段隔离）；
  - 单株具名状态提示 **`CropTooltips`**（`tooltips`，随精简同步包同步到 HWYLA / TOP 显示）。
- [x] 支持环境查询与附近玩家 NBT 检查（仅在事件触发时惰性计算）：
  - 提供光照、天气、露天、时间、群系、红石与限体积范围方块统计（`countBlocks`）；
  - 附近玩家查询半径上限 `128` 格、限定同维度、按距离升序与 UUID 稳定排序、无人安全返回 `null`/空数组；
  - 默认排除 `FakePlayer`、观战者与死亡玩家，并提供显式 `includeFake` 选项；
  - 玩家 NBT 读取（`nbt` / `forgeData`）返回只读不可变快照。

### 修饰器规则、单株生命周期与异常隔离

- [x] 分离共享植物定义、单株持久状态（`CropInstanceState`）与计算后的有效属性，修改某一株绝不影响同种植物的其他实例或共享定义。
- [x] 支持生长概率（`growthChance`）、收获轮数（`harvestTrials`）、单项产物概率与数量（`productChance` / `productAmount`，按 `id` 或索引引用）、种子掉落率（`seedDropChance`）的具名修饰器（并为 M3 阶段数量预留目标槽位）；重复设置同一名称时**替换原值**，避免不断叠加。
- [x] 同构双挂点区分本次事件临时修饰器（`event.modifiers`）与单株持续修饰器（`event.crop.modifiers`），支持添加、替换、移除与清空。
- [x] 统一采用固定数值合成管线：**`base → SET（priority 更高胜出，同级临时覆盖持续，再同级后写入覆盖前者）→ ADD → MULTIPLY → clamp`**。
- [x] 明确单株 `customData`、持续修饰器与提示的生命周期：
  - 正常收获重置至 `resetStage` 时**保留**；
  - 破坏重种、变异、扩散、杂草侵占、耙子清除时默认**清空**；
  - **铲子移植（`ItemTrowel`）**：全局配置 `Trowel Preserve Script Data`（默认 `false`）+ 植物级 `.keepDataOnTrowel(boolean)` 覆写，移栽时暂存铲子 NBT 并在落地后清空；
  - **掉落种子与剪枝（`ItemClipping`）**：默认**不**携带单株 `customData`（保持可堆叠）；需遗传时由 `onRemove` 显式写入种子 NBT 并在 `onPlant` 读取 `event.seedItem`。
- [x] 拆分 `TileEntityCrop` 的存盘 NBT（`writeTileNBT`）与客户端同步包（覆写 `getUpdateTag`）：服务端计算全部逻辑，仅向客户端同步渲染与提示所需状态（`tooltips`），绝不广播 `customData` 与非渲染修饰器；纯服务端数据变更仅调用 `markDirty()`。
- [x] 实现回调草稿/快照原子回滚与 `CallbackErrorLimiter` 日志限流：单次回调抛异常时回滚其未完成的全部修改，不影响作物已有状态与其他无关回调，并按 `(scope, eventType, origin)` 限流输出脚本来源位置。

### M2 测试与文档

- [x] 测试同种植物的两株作物拥有不同修饰器，且不会修改共享定义。
- [x] 测试全局回调 → 植物级回调顺序、多 `SET` 覆盖与 `SET → ADD → MULTIPLY → clamp` 管线。
- [x] 测试事件重复触发、具名修饰器替换和移除、临时效果、持续效果、回调异常回滚与日志限流。
- [x] 测试坐标与只读 TileEntity NBT 读取、`customData` 读写、环境变化、玩家进入/离开、玩家 NBT 变化、`FakePlayer`/观战/死亡玩家过滤及无操作玩家的情况。
- [x] 测试 `onHarvestPrepare` 每次收获仅执行一次，概率与产量修饰器在各自计算前生效（含将 `0` 概率产物改为可掉落）。
- [x] 测试人工收获、自动化收获、破坏作物与耙子清除的结果一致，且不会重复应用同一效果。
- [x] 测试存档保存与读取、区块卸载与加载（不触发 `onRemove`）、收获保留、重种/变异/扩散/耙除清空、铲子移植默认不保留及开启保留、种子可堆叠性、以及真实 ZenScript 端到端编译执行。
- [x] 在中英文 Wiki 中补充事件系统、上下文、修饰器、单株 `customData` 与提示的完整 API 文档与示例。

---

## M3：动态生长阶段数量与贴图解耦

- [x] 为每株作物维护实际有效阶段数 `effectiveStages`（`1..64`，并支持启动期 `PlantBuilder.growthStages(int)` 与运行时持续修饰器 `setGrowthStages`），统一用于生长步进、阶段范围限制、成熟判定、收获判定、调试信息、HWYLA / TOP 进度显示及计算机联动（`MethodGetGrowthStage`）。
- [x] 实现以植物基础阶段数 `baseStages` 为分界的进度换算与成熟锁规则：
  - **成熟锁（已成熟不倒退）**：作物成熟后即锁定成熟态（仅收获重置、剪枝钳、铲子减益、脚本 `setStage` 显式降级或移除重种时清除），此后无论 `effectiveStages` 增大或减小都保持成熟（例如 `8/8 → 4/4 → 8/8`、`8/8 → 12/12`）；
  - **惩罚区间（`effectiveStages >= baseStages`）**：未成熟时全程追踪**绝对阶段步数**（例如 `6/8 → 6/12 → 6/8`），若惩罚期推进已越过基础上限（如 `10/12`），移除惩罚回到原阶段时立即成熟并上锁（`8/8`）；
  - **缩减区间（`1 < effectiveStages < baseStages`）**：未成熟时**按比例换算并保留内部基准进度以支持无损恢复**（例如 `6/8 → 3/4 → 6/8`），期间继续生长按比例折算并在长满时触发成熟锁；换算默认向下取整，避免 `effectiveStages > 1` 时仅因舍入提前跳变成熟（`effectiveStages == 1` 时直接成熟并上锁）。
- [x] 分离逻辑生长阶段与贴图选择：
  - 替换 `AgriTexture.getPlantTexture(int)` 中直接取模 `stage % plant_textures.length` 的逻辑，改为将逻辑进度映射到 `0 .. textures.length - 1`（保底 `stage == 0 → 第 0 帧`、`isMature() → 最后一帧`，中间按 `floor(stage * (texCount - 1) / (effectiveStages - 1))` 映射），并将贴图数组上限放宽至 `1..64`；
  - 兼容 `PlantRenderer` 中 `STEM` 渲染对 `stage >= 6` 和 `Constants.MATURE` 的硬编码，并防止种子手账（`JournalPageSeed`）在高阶段/多贴图时溢出；
  - 所需贴图仍须在启动阶段存在并完成图集拼接；`BlockCrop.getExtendedState` 向渲染层传递映射后的渲染阶段与视觉成熟态，并支持可选 `event.crop.setRenderStage(int)` / `clearRenderStage()`。
- [x] 保存并精简同步必要的单株阶段状态（`effectiveStages`、`matureLocked`、`renderStageOverride` 与服务端持久化的 `canonicalStep`），平滑兼容缺少脚本状态的旧存档。

### M3 测试与文档

- [x] 单元测试覆盖成熟锁、`6/8 → 6/12`、`10/12 → 8/8`、`6/8 → 3/4 → 6/8`、缩减期间继续生长触顶成熟、超过 16 阶段时贴图不回绕、`STEM` 归一化、精简同步与旧存档兼容，以及真实 ZenScript 端到端测试。
- [x] 使用专用服务器和两个客户端，联机测试动态阶段变化、成熟判定、贴图映射与 HWYLA / TOP 提示同步（Cleanroom 专用服 + 双客户端实测验证通过；JEI/HEI 与手账悬停掉率/产量提示以及 `onGrown` 生长后置事件已通过验收；`ItemTrowel` 全局 `config.cfg` 配置注册标记为 `[WIP]`，详见 `WIP.md`）。
- [x] 在中英文 Wiki 中补充动态生长阶段 API、进度换算规则与贴图映射说明。

---

## 设计参考

- [Modular Machinery 教程：RecipeAdapterBuilder](https://www.mcmod.cn/post/3139.html)：适配已有定义并附加修饰器。
- [Modular Machinery 教程：高级 API](https://www.mcmod.cn/post/2994.html)：实例上下文、自定义数据、具名修饰器和回调。

以上教程仅作为设计参考，AgriCraft 最终的 API 名称和行为规则仍需在具体实现前进一步敲定细节。

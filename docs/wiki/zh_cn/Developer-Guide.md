# 开发者指南 (Developer Guide)

[← 进阶机制与实战示例](./Advanced-and-Examples.md) | [返回 Wiki 首页](./Home.md) | [🌐 English](../en_us/Developer-Guide.md)

欢迎参与 **AgriCraft Zen++** 的开发与维护！本指南面向希望阅读源码、修复 Bug、扩展 ZenScript API 或提交 Pull Request 的开发者，帮助你快速跑通本地构建并在几分钟内理解整个项目的代码架构。

---

## 1. 本地开发环境搭建

本项目基于 CleanroomMC / GTNH 的 **RetroFuturaGradle (RFG) 2.0.2** 与 **Gradle 9.2.1** 构建。得益于 Gradle 工具链自动管理机制，你无需手动折腾复杂的环境变量。

### 1.1 双 Java 版本机制（最重要！）
在开始之前，请务必分清本项目的两个 Java 版本角色：
- **运行 Gradle 构建守护进程（Gradle Daemon）**：需要 **Java 25**。
  - 项目中的 `gradle/gradle-daemon-jvm.properties` 已配置好自动选择或通过 Foojay 下载 Java 25，即使你系统的 `JAVA_HOME` 指向 Java 8 也能直接运行 `gradlew`。
- **编译 Mod 源码与运行单元测试/游戏（Target Toolchain）**：使用 **Java 8**（`JavaLanguageVersion.of(8)`，默认优先使用 Azul Zulu 8）。
  - **切勿**在 IDE 中将项目的 Java 语言级别（Language Level）改成 Java 25！Mod 代码必须严格保持 **Java 8 语法兼容**（`use_modern_java_syntax = false`）。

### 1.2 常用 Gradle 命令

在项目根目录下打开 PowerShell 或终端：

```powershell
# 1. 编译项目、运行所有 JUnit 5 测试并在 build/libs/ 下生成最终 Mod JAR
.\gradlew.bat build

# 2. 仅运行单元测试（开发新 ZenScript 接口时最常用，几秒钟即可跑完）
.\gradlew.bat test

# 3. 启动开发环境 Minecraft 客户端（已预置 CraftTweaker 与 JEI 等依赖）
.\gradlew.bat runClient

# 4. 启动开发环境 Minecraft 服务端
.\gradlew.bat runServer
```

### 1.3 IntelliJ IDEA 导入步骤
1. 使用 IntelliJ IDEA 打开项目根目录。
2. 在 **Settings -> Build, Execution, Deployment -> Build Tools -> Gradle** 中：
   - **Use Gradle from**: 选择 `gradle-wrapper.properties file`。
   - **Gradle JVM**: 选择 **Java 25**。
3. 在 **File -> Project Structure -> Project** 中：
   - 确保 **Project SDK** / **Language level** 保持为 **Java 8 (1.8)**。
4. Gradle 同步完成后，IDEA 右上角的 Run Configurations 会自动生成 `1. Run Client` 和 `2. Run Server`。

---

## 2. 仓库整体代码架构

自 Refitbench 重构以来，本仓库采用了 **All-In-One (AIO)** 结构，将原本拆分为三个独立仓库的库合并到了同一个源码树中（位于 `src/main/java`）：

```
src/main/java/
├── com/agricraft/agricore/              # [1] AgriCore：与 MC 解耦的纯数据与 JSON 层
│   ├── core/AgriCore.java               #     核心单例，持有原始的 AgriSoils / AgriPlants / AgriMutations
│   ├── json/AgriLoader.java             #     只读 JSON 目录扫描与反序列化加载器
│   ├── plant/                           #     原始数据模型：AgriPlant, AgriSoil, AgriMutation, AgriStack 等
│   ├── registry/                        #     原始内存注册表（尚未转化为 MC 的 Block/ItemStack）
│   └── util/ResourceHelper.java         #     默认 JSON 首次解压逻辑（仅当 config/agricraft/json 不存在时触发）
│
├── com/infinityraider/infinitylib/      # [2] InfinityLib：内置基础开发框架（方块/物品注册、网络包、渲染、代理）
│
└── com/infinityraider/agricraft/        # [3] AgriCraft 主模组：MC 1.12.2 游戏逻辑实现
    ├── AgriCraft.java                   #     @Mod 主类，在构造函数中挂载 CraftTweakerLifecycle.register()
    ├── api/v1/                          #     对外公开的 AgriApi 接口（IAgriPlant, IAgriSoil, IAgriFertilizer 等）
    ├── impl/v1/                         #     AgriApi 注册表的底层实现
    ├── core/                            #     桥接层：CoreHandler（将 AgriCore 原始数据包装为 JsonPlant/JsonSoil 并注册进 AgriApi）
    ├── tiles/TileEntityCrop.java        #     作物架 TileEntity 核心逻辑（种植校验、生长刻、杂交、收获）
    ├── items/ItemTrowel.java            #     园艺铲（移栽时的生长条件强制校验）
    ├── compat/
    │   ├── crafttweaker/                # ★ [核心] AgriCraft Zen++ 的 ZenScript 实现包
    │   └── jei/                         #     JEI 插件（GrowthRecipeInputs 负责轮播矿辞方块与多变体土壤）
    └── network/json/                    #     服务端向客户端同步 JSON 数据的网络消息（缓存至 config/agricraft/cache/json）
```

### 双层注册表设计（为什么有 `AgriCore` 和 `AgriApi` 两套类？）

理解 AgriCraft 架构最关键的一点是它的**双层数据流**：
1. **第一层（原始数据层 `AgriCore`）**：
   - 存放 `AgriSoil`、`AgriPlant`、`AgriMutation`、`AgriStack`。
   - 这一层的数据本质上是 **JSON 文件的内存映射**（里面的物品用字符串 `"minecraft:wheat"` 或 `"oredict:blockIron"` 表示），方便直接通过网络包序列化同步给客户端。
   - **ZenScript 的 `Soils`、`Plants`、`Mutations` 脚本全部作用于这一层！**
2. **第二层（运行时游戏层 `AgriApi`）**：
   - 在 `FMLInitializationEvent` 末尾（`CoreHandler.init()`），系统先调用 `ScriptRegistries.applyCoreData()` 将 ZenScript 修改合并进 `AgriCore`，然后将其转化为 `JsonSoil`（实现 `IAgriSoil`）、`JsonPlant`（实现 `IAgriPlant`）和 `Mutation`（实现 `IAgriMutation`），正式填入 `AgriApi` 注册表。
   - **肥料（`Fertilizers`）**不走 JSON，因此在 `FMLPostInitializationEvent` 开头（`IProxy.postInitStart`）调用 `ScriptRegistries.applyFertilizersAndClose()`，直接把 `ScriptedFertilizer` 注册进 `AgriApi.getFertilizerRegistry()`。

---

## 3. CraftTweaker (`compat.crafttweaker`) 模块深度解析

如果你要维护或扩展 ZenScript 功能，所有的代码都在 `com.infinityraider.agricraft.compat.crafttweaker` 包下。我们采用了清晰的 **`入口 -> Builder -> Patch -> Data -> Registry`** 分层模式：

| 组件层 | 代表类 | 职责说明 |
| :--- | :--- | :--- |
| **1. Zen 静态入口** | `Plants`, `Soils`, `Mutations`, `Fertilizers` | 标注 `@ZenRegister` 与 `@ZenClass("mods.agricraft.XXX")`，向 `.zs` 脚本暴露 `create(id)`、`modify(id)` 等静态工厂方法。 |
| **2. 链式构建器** | `PlantBuilder`, `SoilBuilder`, `MutationBuilder`, `FertilizerBuilder` | 暴露给脚本的链式配置方法（如 `.growthChance(0.8)`）。在 `.register()` 被调用前，所有参数修改都暂存在内部的 `Patch` 对象中；若参数明显非法（如 `null`、概率越界），立即调用 `invalid(msg)` 标记当前 Builder 无效。 |
| **3. 变更补丁** | `PlantPatch`, `SoilPatch`, `MutationPatch`, `FertilizerPatch` | 记录用户在 Builder 中到底改了哪些字段。未设置的标量字段保持为 `null`（从而在 `modify` 模式下保留原值）；列表字段（如 `seedOperations`）保存为 `List<Consumer<List<...>>>`，确保 `add`、`set`、`clear` 按脚本书写顺序回放。 |
| **4. 可变数据快照** | `PlantData`, `SoilData`, `MutationData` | 因为 `AgriPlant` 等核心对象的部分字段不可变或列表引用共享，`XXXData` 提供了深拷贝能力（`defaults(id)` 生成新建默认值，`from(existing)` 从已有对象克隆，`toPlant()` 构建出全新的不可变实例）。 |
| **5. 事务与注册器** | `CraftTweakerLifecycle`, `ScriptTransactionCoordinator`, `XXXScriptRegistry` | 监听 CraftTweaker 的 Loader 事件（`Started`、`Finished`、`Aborted`）与 `ILogger.logError`。只有当整个 Loader 无报错完成且非 `/ct syntax` 检查时，才将暂存的 `Patch` 列表提交（Commit）；随后在 `init` / `postInit` 阶段按顺序应用并做最终业务校验。 |

### FML 生命周期与脚本执行时间线

```mermaid
sequenceDiagram
    participant FML as Forge Lifecycle
    participant CT as CraftTweaker
    participant Coord as ScriptTransactionCoordinator
    participant Core as CoreHandler / AgriCore
    participant API as AgriApi Registries

    FML->>Coord: @Mod 构造: CraftTweakerLifecycle.register()
    FML->>Core: preInit: 初始化 AgriCore & 读取本地 JSON 到 AgriCore
    Note over FML,CT: CraftTweaker 执行启动脚本 (PreInit ~ Init 之间)
    CT->>Coord: CrTLoaderLoadingEvent.Started -> begin(loader)
    CT->>Coord: 脚本调用 Builder.register() -> submit(patch)
    CT->>Coord: CrTLoaderLoadingEvent.Finished -> finish(loader) (若无 Error 则 Commit)
    FML->>Core: initEnd: CoreHandler.init()
    Core->>Coord: ScriptRegistries.applyCoreData()
    Coord->>Core: 1. SoilScriptRegistry.apply() -> 更新 AgriCore.getSoils()
    Coord->>Core: 2. PlantScriptRegistry.apply() -> 更新 AgriCore.getPlants()
    Coord->>Core: 3. MutationScriptRegistry.apply() -> 更新 AgriCore.getMutations()
    Core->>API: initSoils() / initPlants() / initMutations() -> 写入 AgriApi
    FML->>Coord: postInitStart: ScriptRegistries.applyFertilizersAndClose()
    Coord->>API: 4. FertilizerScriptRegistry.apply(true) -> 注册适配器并关闭 Coordinator
```

---

## 4. 实战教程：如何为 ZenScript 新增一个配置方法？

假设你想为 `PlantBuilder` 增加一个新方法（或者为 `FertilizerBuilder` 增加新预设），只需遵循以下 **5 步标准流程**：

### 第 1 步：在 `Patch` 中声明暂存字段
打开 `PlantPatch.java`，添加一个包装类型字段（使用包装类型如 `Boolean`、`Double`、`Integer` 以便用 `null` 区分“用户未调用该方法”）：
```java
Boolean myNewFlag;
```
并在 `PlantPatch.apply(PlantData source)` 中应用它：
```java
if (myNewFlag != null) data.myNewFlag = myNewFlag;
```

### 第 2 步：在 `Data` 中同步该字段
打开 `PlantData.java`，在 `defaults(id)`、`from(AgriPlant)`、`copy()` 和 `toPlant()` 中同步拷贝该字段，确保深拷贝和 `modify` 不会丢失数据。

### 第 3 步：在 `Builder` 中暴露 `@ZenMethod`
打开 `PlantBuilder.java`，添加带有 `@ZenMethod` 注解的链式方法，注意**必须先检查 `open()`**（防止同一个 Builder 在 `.register()` 之后被二次修改）：
```java
@ZenMethod
public PlantBuilder myNewFlag(boolean value) {
    if (open()) {
        patch.myNewFlag = value;
    }
    return this;
}
```
如果参数有取值范围限制，校验不通过时调用 `invalid("清晰的错误提示")` 并返回 `this`。

### 第 4 步：在 `ScriptRegistry.validate(...)` 中补充跨对象校验（如需）
如果该属性依赖其他注册表（例如校验引用的某个 ID 是否存在，或者校验 `min <= max`），在 `PlantScriptRegistry.validate(AgriPlant plant, PlantPatch patch)` 中抛出 `IllegalArgumentException("原因")`。注册器会自动捕获异常、打印带脚本行号的警告，并安全回滚到该植物之前的有效版本。

### 第 5 步：编写单元测试！
打开 `src/test/java/com/infinityraider/agricraft/compat/crafttweaker/` 下的测试类（如 `PlantScriptRegistryTest.java` 或 `PlantScriptZenTest.java`），添加一个 `@Test` 用例，然后运行 `.\gradlew.bat test` 验证通过！

---

## 5. 单元测试体系指南

本分支拥有非常完善的离线单元测试套件（位于 `src/test/java`），**无需启动完整的 Minecraft 客户端**即可在数秒内测试 ZenScript 编译、事务回滚、方块条件匹配和种植逻辑：

| 测试类 | 测试覆盖范围 |
| :--- | :--- |
| `PlantScriptZenTest` | 启动真实的 CraftTweaker ZenScript 编译器（`ScriptProviderCustom`），直接编译并执行 `.zs` 脚本字符串，验证 `@ZenClass` 和 `@ZenMethod` 绑定无误。 |
| `PlantScriptRegistryTest` | 测试 `PlantBuilder` 的所有默认值、`create` 覆盖、`modify` 增量保留、列表 `add/set/clear` 顺序、Loader 报错回滚、`/ct syntax` 隔离及非法参数跳过。 |
| `PlantStackTest` | 测试 `PlantStack` 对静态 `IItemStack`、Metadata、NBT、`ignoreTags`、`IOreDictEntry` 的解析，以及对动态 Transformer / 任意 Ingredient 的拒绝。 |
| `PlantScriptIntegrationTest` | 结合 `Bootstrap.register()` 测试 1/8/16 生长阶段贴图传递、NBT 跨网络包序列化、矿辞方块条件在世界中的数量校验以及 JEI `ProduceRecipeWrapper` / `MutationRecipeWrapper` 输入槽轮播。 |
| `ScriptDomainTest` | 测试 `Soils`、`Mutations`、`Fertilizers` 三个领域的创建与修改、内置突变路径 ID 推导、矿辞土壤与种子匹配，以及跨四个领域的 Loader 统一事务回滚。 |
| `TileEntityCropPlantingTest` | 测试作物架种植与园艺铲移栽时的土壤、光照、方块条件、顶部空间校验，确保失败时不消耗种子或清空园艺铲。 |
| `AgriLoaderTest` / `JsonDefaultsTest` | 测试 `config/agricraft/json` 仅首次解压、保留用户修改与删除、以及空目录不重新生成默认文件的行为。 |

---

## 6. 代码规范与发版流程

1. **保持 Java 8 兼容**：不要使用 `var`、`List.of()`、`Switch 表达式` 等 Java 9+ API。
2. **绝不破坏现有存档与 JSON**：任何对 JSON 加载器的改动都必须确保 `AgriLoaderTest` 和 `JsonDefaultsTest` 全绿，不得向用户的 `config/agricraft/json` 强制写回文件。
3. **错误处理原则**：用户在 `.zs` 脚本中写错参数时，**严禁直接抛出未捕获异常导致游戏崩溃（Crash）**。应当通过 `invalid(...)` 或在 `Registry.apply()` 中捕获异常并调用 `ScriptTransactionCoordinator.log(...)`，输出到 `crafttweaker.log` 并跳过该条错误定义。
4. **版本发布与 GitHub Actions**：
   - 更新 `gradle.properties` 中的 `mod_version`。
   - 在 `CHANGELOG.md` 顶部添加对应版本号（如 `## [2.19.2] - YYYY-MM-DD`）的更新日志。
   - 提交并推送匹配版本号的 Git Tag（如 `v2.19.2` 或 `2.19.2`），GitHub Actions（`.github/workflows/deploy.yml`）会自动运行构建与测试、提取对应版本的 `CHANGELOG.md` 段落，并创建附带运行库 JAR 的 GitHub Release。

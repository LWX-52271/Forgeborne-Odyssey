# Forgeborne Odyssey 架构文档

> 单人开发维护 · 此文档是代码组织和设计决策的权威参考
> 任何新功能开发前必须先查阅本文档

---

## 目录

- [一、项目结构规范](#一项目结构规范)
- [二、包结构约定](#二包结构约定)
- [三、注册模式](#三注册模式)
- [四、网络层](#四网络层)
- [五、事件系统](#五事件系统)
- [六、配方系统](#六配方系统)
- [七、方块实体（BlockEntity）模式](#七方块实体blockentity模式)
- [八、生存系统模式](#八生存系统模式)
- [九、Client/Server 分离原则](#九clientserver-分离原则)
- [十、命名约定](#十命名约定)
- [十一、NBT 与数据持久化](#十一nbt-与数据持久化)
- [十二、关键架构决策记录（ADR）](#十二关键架构决策记录adr)
- [十三、技术债务清单](#十三技术债务清单)

---

## 一、项目结构规范

```
src/main/java/com/lwx/forgeborneodyssey/
├── api/                    # 公共 API（供其他模组调用的接口）
│   └── ForgeborneAPI.java
├── blocks/                 # 方块 + 方块实体
│   ├── anvils/             # 砧子系统
│   ├── naturalmetals/      # 自然金属地表方块
│   └── rockvariants/       # 岩石变体（楼梯/台阶/墙）
├── client/                 # 仅客户端代码
│   ├── gui/                # 引导书等 HUD 无关 GUI
│   ├── jade/               # Jade 集成
│   ├── jei/                # JEI 集成（配方类别 + 渲染）
│   ├── model/              # 实体/物品模型
│   ├── render/             # 方块/实体渲染器
│   ├── renderer/           # 其他渲染器
│   ├── screen/             # 容器 Screen
│   └── util/               # 客户端工具类
├── core/                   # 模组核心（主类、注册、配置）
│   ├── dataprovider/       # 数据生成器
│   └── registration/       # 注册类
├── entities/               # 实体
├── events/                 # 事件处理器
├── items/                  # 物品
│   ├── armor/
│   ├── beads/
│   ├── fragments/
│   ├── metalaxes/
│   ├── metalbars/
│   ├── metalbillets/
│   ├── metalcurves/
│   ├── metalhooks/
│   ├── metalpins/
│   ├── metalslots/
│   ├── naturalmetals/
│   ├── rings/
│   ├── softmetalbillets/
│   ├── softmetalstrips/
│   ├── tools/
│   └── weapons/
├── loot/                   # 战利品修改器
├── mixin/                  # Mixin 注入
├── network/                # 网络包
├── quality/                # 矿石品位/质量系统
├── recipe/                 # 自定义配方类型
├── util/                   # 通用工具类/Manager
└── world/                  # 世界生成
```

### 禁止事项

- **禁止**在 `blocks/` 包外定义 Block 类
- **禁止**在 `items/` 包外定义 Item 类（除非工具类极小）
- **禁止**在 `client/` 包外引用客户端专用类（`Dist.CLIENT` 检查必须到位）
- **禁止**在服务端代码路径中使用 `Minecraft.getInstance()`

---

## 二、包结构约定

### 2.1 方块变体处理

当前岩石变体（stairs/slabs/walls）的膨胀问题严重：15 种岩石 × 3 变体 = 45 个类文件。

**现状态：每个都是独立 Java 类。**  
**技术债务：** 应重构为单个参数化类，但此项延后到 v0.4.0 之前处理。

```
当前：
  rockvariants/slabs/ShaleSlabBlock.java
  rockvariants/slabs/LimestoneSlabBlock.java
  ... (×15)

目标：
  rockvariants/ModStairBlock.java   (参数化)
  rockvariants/ModSlabBlock.java
  rockvariants/ModWallBlock.java
```

### 2.2 物品子包规范

物品按**功能**而非按**材质**分包：

| 子包 | 内容 | 何时需要新子包 |
|------|------|---------------|
| `tools/` | 非武器工具 | 出现 ≥3 个同类物品 |
| `weapons/` | 武器 | 同上 |
| `armor/` | 盔甲 | 同上 |
| `metalXXX/` | 特定金属加工阶段 | 当加工流程 ≥3 步时 |

---

## 三、注册模式

### 3.1 DeferredRegister 模式（当前标准）

所有注册使用 Forge 的 `DeferredRegister`：

```java
public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = 
        DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    
    public static final RegistryObject<Block> MY_BLOCK = 
        BLOCKS.register("my_block", () -> new MyBlock(...));
}
```

**注册入口：** `ForgeborneOdyssey` 构造函数中统一调用：
```java
ModBlocks.BLOCKS.register(bus);
ModItems.ITEMS.register(bus);
ModEntities.ENTITIES.register(bus);
// ...
```

### 3.2 工厂方法模式

`ModBlocks` 中定义了工厂方法：

```java
private static RegistryObject<Block> ore(String name, MapColor color)
private static RegistryObject<Block> rock(String name, MapColor color, float strength)
```

这种模式**应推广**——减少重复的 `Block.Properties.of()...` 模板。

### 3.3 注册类命名

- `ModBlocks` / `ModItems` / `ModEntities` / `ModRecipes` 等
- 所有注册对象必须在对应的注册类中定义
- **禁止**在注册类外调用 `DeferredRegister.create()`

---

## 四、网络层

### 4.1 网络通道

```java
// ModMessages.java — 唯一网络注册入口
public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(...)
```

### 4.2 包命名与方向标记

每个包在类名或注释中必须标明方向：

```
ForgingHitPacket         → C→S（客户端→服务端）
UpdateForgingDataPacket  → S→C（服务端→客户端）
SyncThirstPacket         → S→C
```

### 4.3 包的注册模式

```java
CHANNEL.messageBuilder(MyPacket.class, messageID++)
    .encoder(MyPacket::toBytes)
    .decoder(MyPacket::new)
    .consumerMainThread(MyPacket::handle)
    .add();
```

**新增网络包时：**
1. 在 `network/` 中创建包类
2. 在 `ModMessages.register()` 中注册
3. 更新架构文档

---

## 五、事件系统

### 5.1 事件处理器分布

| 文件 | 注册方式 | 职责 |
|------|----------|------|
| `ModEventHandlers` | `@Mod.EventBusSubscriber(bus=FORGE)` | 杂项：赭石涂色、燃料、冷却、清理 |
| `events/CaveInEventHandler` | 同 | 塌方 |
| `events/ContactMetamorphismHandler` | 同 | 岩浆接触变质 |
| `events/EntityEventHandler` | 同 | 实体相关 |
| `events/ThirstEventHandler` | 同 | 口渴值 tick |
| `events/ThirstDrinkHandler` | 同 | 喝水行为 |
| `events/StressEventHandler` | 同 | 结构应力 |
| `events/StrengthTrainingHandler` | 同 | 力量训练 |
| ... | | |

### 5.2 新事件处理器的位置

- **跨系统事件：** `events/` 下独立文件
- **单方块事件：** 保留在对应 BlockEntity 的 tick() 中
- **注册期事件：** `core/ForgeborneOdyssey` 或专用 `@Mod.EventBusSubscriber(bus=MOD)`

---

## 六、配方系统

### 6.1 自定义配方类型

当前已注册的自定义配方：

| 类型 | 序列化器 | 用途 |
|------|----------|------|
| `forging` | `ForgingRecipe.Serializer` | 砧锻造 |
| `tool_shaped` | `ToolShapedRecipe.Serializer` | 工具不消耗的 3×3 有序合成 |
| `tool_shapeless` | `ToolShapelessRecipe.Serializer` | 工具不消耗的无序合成 |
| `fluid_container_shapeless` | `FluidContainerShapelessRecipe.Serializer` | 流体容器不消耗的无序合成 |

### 6.2 JEI 集成

JEI 配方类别在 `client/jei/` 中定义：

| 类别 | 对应配方类型 |
|------|--------------|
| `ForgingRecipeCategory` | 砧锻造 |
| `HammerForgingRecipeCategory` | 锤锻 |
| `AxeBendingRecipeCategory` | 弯斧 |
| `KnappingRecipeCategory` | 打制 |
| `ChiselCarvingRecipeCategory` | 凿刻 |
| `PitKilnFiringRecipeCategory` | 坑窑 |
| `FirePitCookingRecipeCategory` | 火堆烹饪 |
| `FirePitSmeltingRecipeCategory` | 火堆冶炼 |
| `QuernGrindingRecipeCategory` | 研磨 |
| `DryingRecipeCategory` | 晾晒 |
| `OreCrushingRecipeCategory` | 碎矿 |

**新增配方系统时：**
1. 在 `recipe/` 定义 Recipe + Serializer
2. 在 `ModRecipes` 注册
3. 在 `client/jei/` 添加 JEI 类别和 recipe wrapper
4. 在 `JeiPlugin` 注册
5. 撰写 JSON 配方文件

---

## 七、方块实体（BlockEntity）模式

### 7.1 温度系统

当前 `PitKilnBlockEntity` 的温度模型是温度的参考实现：

```java
// 关键字段
public float temperature = 20.0F;
public float peakTemperature = 20.0F;
public int oxygenAccumulator = 0;
public int fuelStack = 0;
public boolean ignited = false;
```

**跨版本统一任务（v0.5.0）：** 所有热方块实现 `IHeatedBlock` 接口，统一温度等级常量。

### 7.2 同步模式

当前有两种同步模式：

1. **`setChanged() + getUpdatePacket()`** — 方块状态同步（AnvilBlockEntity 等）
2. **自定义网络包** — 实时 UI 数据（ForgingHitPacket 等）

**原则：** 低频变化用方法1，高频/精准 UI 更新用方法2。

### 7.3 BlockEntity 注册

```java
// ModBlocks 中
public static final RegistryObject<BlockEntityType<MyBlockEntity>> MY_BLOCK_ENTITY = 
    BLOCK_ENTITIES.register("my_block_entity", 
        () -> BlockEntityType.Builder.of(MyBlockEntity::new, MY_BLOCK.get()).build(null));
```

---

## 八、生存系统模式

### 8.1 Manager + Handler 模式

每个生存子系统遵循统一模式：

```
Manager（数据操作）  +  Handler（事件驱动）  +  Packet（同步）  +  HUD（客户端显示）

示例：口渴系统
├── util/PlayerThirstManager.java       ← 数据读写（NBT）
├── events/ThirstEventHandler.java      ← tick 消耗逻辑
├── events/ThirstDrinkHandler.java      ← 喝水交互
├── network/SyncThirstPacket.java       ← C→S / S→C 同步
└── client/ThirstHudOverlay.java        ← HUD 渲染
```

**新生存系统（如温度惩罚、湿度等）必须遵循完全相同的模式。**

### 8.2 Manager 的 NBT 键约定

```java
// PlayerThirstManager — 示例
private static final String KEY = "forgeborneodyssey:thirst";
// 数据存储在 player.getPersistentData() 中
```

**同一个模组的所有玩家数据使用统一前缀：**
```
forgeborneodyssey:thirst
forgeborneodyssey:strength
forgeborneodyssey:tutorial_tasks
forgeborneodyssey:stress
```

---

## 九、Client/Server 分离原则

### 9.1 物理分离

- `client/` 包下所有代码仅在物理客户端加载
- 服务端代码不得引用 `client/` 下的任何类

### 9.2 Dist 检查

```java
// 正确做法
if (level.isClientSide) {
    // 客户端逻辑
}

// 或使用 @OnlyIn 注解（不推荐新代码使用）
```

### 9.3 方块颜色

`ClientEventHandler` 中注册 `BlockColor` 和 `ItemColor`——保持在此处。

---

## 十、命名约定

### 10.1 注册名（Registry Name）

```
格式：snake_case
示例：chalcopyrite_ore、surface_cobblestone_block、soft_copper_billet
```

### 10.2 类名

```
Block:    XxxBlock            (FirePitBlock)
Entity:   XxxBlockEntity      (FirePitBlockEntity)
Item:     XxxItem             (FireDrillItem)
Packet:   XxxPacket           (SyncThirstPacket)
Handler:  XxxHandler / XxxEventHandler
Manager:  XxxManager          (PlayerThirstManager)
Recipe:   XxxRecipe           (ForgingRecipe)
Feature:  XxxFeature          (SurfaceCobblestoneFeature)
```

### 10.3 翻译键

```
block.forgeborneodyssey.<name>
item.forgeborneodyssey.<name>
itemGroup.forgeborneodyssey.<tab_name>
```

---

## 十一、NBT 与数据持久化

### 11.1 玩家持久数据

使用 `player.getPersistentData()` 存储所有玩家级系统数据：

```java
CompoundTag data = player.getPersistentData();
CompoundTag modData;
if (data.contains("forgeborneodyssey:thirst")) {
    modData = data.getCompound("forgeborneodyssey:thirst");
} else {
    modData = new CompoundTag();
}
```

### 11.2 BlockEntity 数据

```java
@Override
protected void saveAdditional(CompoundTag tag) { ... }

@Override
public void load(CompoundTag tag) { ... }
```

### 11.3 ItemStack NBT

用于耐久度外属性（如质量等级、重量、淬火状态）：

```java
CompoundTag tag = stack.getOrCreateTag();
tag.putDouble("Weight", weight);
```

---

## 十二、关键架构决策记录（ADR）

### ADR-001：不使用 Capability 系统

**决策：** 玩家生存数据（口渴、力量、应力）使用 `PersistentData` + 自定义 Manager，不使用 Forge Capability。  
**理由：** 单人开发，Capability 增加了不必要的复杂度和序列化负担。  
**影响：** 其他模组无法直接读取我们的玩家数据，但可通过 API 访问。

### ADR-002：温度系统暂不统一

**决策：** 各 BlockEntity 独立管理温度字段，不做统一接口。  
**理由：** 不同方块的温度模型差异大（PitKiln 有吹管加成、Bloomery 有鼓风加成）。  
**计划：** v0.5.0 引入 `IHeatedBlock` 接口做最低限度统一。

### ADR-003：岩石变体类膨胀暂不处理

**决策：** 维持当前每个岩石变体独立类的现状。  
**理由：** 功能正确为前提，重构优先级低于新功能。  
**计划：** v0.4.0 前统一为参数化类。

### ADR-004：不做第三方能量桥接

**决策：** v0.6.0/v1.0.0 的动力系统不与 FE/RF/IF 桥接。  
**理由：** 平衡性独立控制，避免被外部模组能量产出破坏游戏体验。

---

## 十三、技术债务清单

| # | 债务项 | 严重度 | 计划版本 |
|---|--------|--------|----------|
| T1 | 岩石变体类膨胀（45个几乎相同的类） | 中 | v0.4.0 前 |
| T2 | 温度系统无统一接口 | 低 | v0.5.0 |
| T3 | 教程任务用硬编码 int 而非枚举 | 低 | v0.2.0 |
| T4 | ModItems 超过 200 个注册项，可读性下降 | 低 | v0.3.0 |
| T5 | ConfigManager 静态初始化模式在大配置文件时效率低 | 低 | v0.4.0 |
| T6 | 部分 BlockEntity tick 逻辑过于集中 | 中 | 持续重构 |

---

*更新：2026-10-19 · 每新增重要子系统时同步更新此文档*
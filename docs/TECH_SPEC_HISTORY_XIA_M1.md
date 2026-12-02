# M1 焙烧堆 · 详细方案

> 上游：`docs/TECH_SPEC_HISTORY_XIA.md`（夏代科技包）
> 定位：把**硫化物矿**变成氧化物焙砂，让 M2 熔炼炉能出铜/铅而不是冰铜与毒烟。这是「从矿石到金属」的第一步，也是 23 种矿物颗粒死链的终点站。
> 原则：感官代替数值、不解释原理、失败品真实。

---

## 一、真实的焙烧是什么样的

- 目的：硫化物（黄铜矿 CuFeS₂、方铅矿 PbS）在空气中加热到 600–800 ℃，硫被烧掉变成 SO₂，金属变成氧化物。**不焙烧直接进炉**：铜只出冰铜（Cu₂S-FeS 互溶物），铅大量挥发，烟有毒。
- 做法：矿石敲成小粒 → 与木柴层层堆成堆 → 点火 → 让它慢慢焖烧数小时 → 中途翻堆，让下层也接触到空气。
- 关键约束：**必须通气**。封死 = 缺氧 = 还原气氛 = 烧不透，还会烧结成块。
- 产物形态：疏松的、颜色变了的焙砂（黄铜矿由金黄变暗褐，方铅矿由铅灰变黄白），不是金属。

---

## 二、玩法流程（玩家视角）

1. 用 `mixed_clay` + `temper_grog` 合成 **焙烧堆**（`roasting_pile`），放在平地上。
2. 右键放入矿石颗粒/碎矿（最多 8 份）。放错的东西会被拒绝并提示（不消耗）。
3. 右键放入 1–2 个木柴（`firewood`）。没有柴点不着。
4. 手持点燃的 `fire_drill` 右键点火。堆开始冒烟。
5. **中途要翻堆**：每约 1500 tick 可以用木棍/铲子右键翻一次，一共能翻 3 次，翻得越多烧得越透。
6. 烧完（约 6000 tick）后堆会塌下来、不再冒浓烟、颜色变成灰褐色。空手或铲子右键取出焙砂。
7. 焙砂进 M2 熔炼炉。

---

## 三、方块与状态机

### 方块 `roasting_pile`

| 属性 | 类型 | 说明 |
|---|---|---|
| `LIT` | boolean | 是否在燃烧（控制光照 0/11 与粒子） |
| `HEAT` | int 0–3 | 0 冷 / 1 暗红 / 2 橙红 / 3 白热（只影响粒子密度与亮度，不是数值） |
| `DONE` | boolean | 烧完待取 |

- 形状：`Block.box(0,0,0,16,8,16)` 的矮堆，`.noOcclusion()`。
- 硬度 0.2，音效 `SoundType.GRAVEL`，`instabreak()`（一铲就散，但会掉内容物）。
- 光照：`LIT ? 11 : 0`。

### 方块实体 `RoastingPileBlockEntity`

```java
public class RoastingPileBlockEntity extends BlockEntity {
    public static final int MAX_SLOTS = 8;
    private final List<ItemStack> ores = new ArrayList<>();  // 最多 8 份
    private int burnTicks;      // 0 → BURN_TICKS
    private int turns;          // 0..3 翻堆次数
    private boolean reducing;   // 点燃后一旦被封死就锁定为 true
    public static final int BURN_TICKS = 6000;
    public static final int TURN_INTERVAL = 1500;
}
```

- `tick()`：`LIT` 时 `burnTicks++`；每到 `TURN_INTERVAL` 的整数倍把堆「提示」为可翻（方块发轻微抖动/音效提示，不给文字）。
- 每个 tick 检查顶部是否被实心方块盖住：是 → `reducing = true`（不可逆，模拟焖成还原气氛）。
- `burnTicks >= BURN_TICKS` → 结算：把 `ores` 换成产物、清空 `ores`、`LIT=false / HEAT=0 / DONE=true`。
- `nbt`：`Ores`（ListTag）、`BurnTicks`、`Turns`、`Reducing`。

---

## 四、交互表（`use()`）

| 手持 | 条件 | 行为 |
|---|---|---|
| 矿粒/碎矿（允许的） | 槽位不满、未点燃 | 放入 1 份，消耗手中 1 个 |
| 矿粒/碎矿（不允许的） | — | **拒绝**，动作栏提示「这个不能这样烧」 |
| `firewood` | 未点燃、已有矿 | 放入 1–2 根，消耗 |
| 点燃的 `fire_drill` | 有矿 + 有柴 + 未点燃 | 点燃：`LIT=true, HEAT=1`，播火声 |
| 木棍 / 铲子 | 燃烧中、距上次翻堆 ≥300 tick | `turns++`（上限 3），播铲土声 + 一堆火星 |
| 空手 / 铲子 | `DONE=true` | 取出全部产物（`popResource`），方块消失 |
| 空手 / Shift | 燃烧中 | 只做动作栏的文学描述（「热浪扑面，烟里有股刺鼻的味道」） |
| 其他 | — | `PASS` |

破坏方块（未取）：掉落内部矿石原物 + 1 个 `charcoal_clump`（烧了一半的柴），**不加惩罚**——真实里也就是一堆半成品，捡回来还能用。

---

## 五、物料映射

### 允许投入（硫化物 / 必须焙烧）

| 输入 | 输出 | 备注 |
|---|---|---|
| `chalcopyrite_grain` / `raw_chalcopyrite` | `roasted_copper_concentrate` | 黄铜矿，最典型 |
| `bornite_grain` / `raw_bornite` | `roasted_copper_concentrate` | |
| `chalcocite_grain` / `raw_chalcocite` | `roasted_copper_concentrate` | |
| `covellite_grain` / `raw_covellite` | `roasted_copper_concentrate` | |
| `cubanite_grain` / `raw_cubanite` | `roasted_copper_concentrate` | |
| `tetrahedrite_grain` / `raw_tetrahedrite` | `roasted_copper_concentrate` | 含砷锑，M3 可走砷铜 |
| `tennantite_grain` / `raw_tennantite` | `roasted_copper_concentrate` | 砷黝铜矿，砷铜主料 |
| `galena_grain` / `raw_galena` | `roasted_lead_concentrate` | 方铅矿，必须焙烧 |

### 拒绝投入（已是氧化物 / 不需要焙烧）

- 氧化铜矿：`malachite`、`azurite`、`cuprite`、`tenorite`、`chrysocolla`、`brochantite`、`chalcanthite`、`mixed_copper`、`native_copper` → 提示「这已经是氧化物，直接进炉就行」。
- 锡石 `cassiterite_concentrate` → 提示「锡石不用烧，选好矿直接还原」。
- 磁铁矿 `magnetite`、白钨矿 `scheelite`、辉钼矿 `molybdenite`、闪锌矿 `sphalerite` → 提示「这个还得另想办法」（留给 M3+ 的锌/钼线）。

> 这条「拒绝」比允许更重要：它教玩家硫化物和氧化物的区别，而不是让人把所有矿都丢进去。

### 产物

| id | 用途 | 视觉 |
|---|---|---|
| `roasted_copper_concentrate` | M2 熔炼 → 粗铜 | 暗褐带绿斑的砂粒 |
| `roasted_lead_concentrate` | M2 熔炼 → 粗铅 | 黄白粉末 |
| `sintered_ore_clump` | 失败品：磨碎（`quern`/石砧）→ 返还 70% 原矿粒 | 灰黑硬块 |

---

## 六、产率与失败规则

点燃后锁定三种结局：

| 条件 | 结果 |
|---|---|
| 通气（顶部没被盖住）+ 翻堆 ≥2 次 | 全额：每份矿 → 1 个焙砂 |
| 通气 + 翻堆 0–1 次 | 70%：每份矿 70% 概率出焙砂，其余变 `sintered_ore_clump` |
| 被封顶（`reducing = true`） | 全部变 `sintered_ore_clump`，并额外冒大量黑烟 |

- 中途下雨/浸水：`reducing = true` 且 `burnTicks` 回退 20%（真实：浇灭了）。
- 不点火放置超过 1 天：无变化（不惩罚）。

---

## 七、视听与危害

- **粒子**：`HEAT 1` 稀疏烟；`HEAT 2` 烟+火星；`HEAT 3` 浓烟+火光。硫烟用偏黄绿的烟粒子（`ParticleTypes.CAMPFIRE_COSY_SMOKE` 染不了色，可用 `SMOKE` + `ASH` 混搭近似）。
- **声音**：燃烧时循环 `SoundEvents.FIRE_AMBIENT`；翻堆 `SoundEvents.GRAVEL_BREAK`；每次翻堆一小簇 `FLAME` 粒子。
- **危害**：站在 2.5 格内且 `LIT` → 每 100 tick 有 25% 概率获得 60 tick 的 `MobEffects.CONFUSION`（咳嗽/头晕），并播放 `SoundEvents.PLAYER_HURT` 的低音量变体。**不显示"中毒"字样**，只让玩家自己觉得难受。
- 完成后不再有危害。

---

## 八、代码与资源清单

### 新增 Java

| 文件 | 内容 |
|---|---|
| `blocks/RoastingPileBlock.java` | 状态机、`use()` 交互、`getShape`、`getLightEmission`、`animateTick`、`getDrops` |
| `blocks/RoastingPileBlockEntity.java` | 物料列表、计时、翻堆、结算、NBT、`tick` |

### 注册改动

| 文件 | 改动 |
|---|---|
| `core/registration/ModBlocks.java` | `ROASTING_PILE` + `ROASTING_PILE_BLOCK_ENTITY` |
| `core/registration/ModItems.java` | `ROASTING_PILE_ITEM`、`ROASTED_COPPER_CONCENTRATE`、`ROASTED_LEAD_CONCENTRATE`、`SINTERED_ORE_CLUMP` |
| `core/registration/ModCreativeTabs.java` | 方块进 BLOCKS_TAB，物品进 ITEMS_TAB |

### 资源

- `blockstates/roasting_pile.json`（4 个变体：lit/heat 组合）
- `models/block/roasting_pile.json`、`models/item/roasting_pile.json`
- `textures/block/roasting_pile.png`（冷）、`roasting_pile_hot.png`（热）——16px，参考 `kiln_ash_pile` 的土色+炭黑
- 3 个物品贴图（16px）
- `lang/zh_cn.json` / `en_us.json`：方块名、3 个物品名 + 文学化 tooltip（「烧过的铜矿砂，硫味已经散尽」）
- `recipes/roasting_pile_crafting.json`：4×`mixed_clay` + 1×`temper_grog` → 1 个焙烧堆

### 标签（可选，便于后续扩展）

- `data/forgeborneodyssey/tags/items/roastable_sulfide.json`：8 种硫化物原料

---

## 九、验收清单（进游戏怎么试）

1. 放焙烧堆 → 放 4 份黄铜矿粒 + 2 木柴 → fire_drill 点燃 → 看到冒烟、有光。
2. 不翻堆直接等 5 分钟 → 取出的焙砂少于 4 份，剩下的变成灰黑硬块。
3. 重来一次，中途翻 3 次 → 全额 4 份焙砂。
4. 点燃后拿混合泥坯把顶封住 → 结束时全是烧结块，且黑烟明显更浓。
5. 试着放孔雀石粒 → 被拒绝并提示「已经是氧化物」。
6. 站堆边 30 秒 → 出现头晕/咳嗽（无文字提示），离开后恢复。
7. 把焙砂丢进熔炼炉（M2）→ 能出铜，不再大量毒烟。

---

## 十、待你拍板的三个细节

1. **翻堆次数上限**：3 次（我倾向）还是无限次但收益递减？
2. **下雨浇灭**：真实但可能烦人——要不要保留？（保留 = 露天烧矿需要搭个棚，很有沉浸感）
3. **硫烟危害强度**：现在是轻微头晕，要不要更狠（持续掉血）？

---

*草稿 · 2026-10-27 · M1 焙烧堆*

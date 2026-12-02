# 夏代青铜铸造线（M3 铸造部分）设计草案

> 目标：把现在的「炼出青铜锭」接成一条能做出成器的铸造流程，和已有的
> 焙烧堆 → 熔炼炉 → 冷锻 三段咬合，不引入额外 GUI。

---

## 一、现实依据（各条都影响玩法）

1. **陶范法（泥范）是二里头—夏晚期的主流**：外范 + 内芯（芯范）合起来浇，一件器一套范，
   范用一次就废。范要阴干、慢烤脱水，直接烧会炸。
2. **青铜器分工具兵器与礼器**：凿、锥、刀、戈、戚、镞；爵、斝、盉、铃、牌饰。
3. **铸后必须修整**：去毛边、磨刃、抛光；刃口冷锻加工硬化。
4. **锡含量决定用途**：8–12% 硬度与韧性均衡（兵器），铅多流动性好（礼器薄壁），
   锡过多脆（一敲就裂）。

## 二、目标流程（在现有链上新增三步）

```
矿石 → 焙烧堆（脱硫）→ 熔炼炉（铜+锡）→ 青铜锭
                                     ↓
                        制范：陶范生坯 → 竖穴窑 850℃ → 红陶范
                                     ↓
                        浇铸：熔炼炉口坐范 → 浇出「毛坯」
                                     ↓
                        冷锻修整：毛坯 + 带柄石锤（石砧）→ 成品
```

- **不新增 GUI**：浇铸复用熔炼炉「炉口坐东西」的分支（现在是坩埚，再加范）。
- **范是消耗品**：一次一器，烧多了就是消耗品经济。
- 熔融态不单独做物品：炉里炼成时若炉口是范，直接浇成毛坯（沿用现有保温窗判定）。

## 三、新增内容清单（M3.1 首批）

| 类型 | id | 名称 | 说明 |
|---|---|---|---|
| 物品 | `bronze_chisel` | 青铜凿 | 工具，可替代石凿做木工/开槽 |
| 物品 | `bronze_knife` | 青铜刀 | 武器/剥皮，比铜刀耐久高 |
| 物品 | `bronze_arrowhead` | 青铜镞 | 箭矢头，×4 一组 |
| 物品 | `bronze_awl` | 青铜锥 | 钻孔，骨锥升级 |
| 物品 | `bronze_ge` | 青铜戈 | 长柄武器 |
| 物品 | `bronze_bell` | 青铜铃 | 礼器，右键发声 |
| 物品 | `bronze_<x>_blank` | 毛坯（每器一件） | 有毛边，不能直接用 |

- 毛坯 = `<器型>_blank`，与成品共用贴图但加毛边像素（或先共用，M3.2 再分）。
- 熔炼炉新增一个方块状态 `mold`（有无范），与 `crucible` 并列；两者只能坐其一。

## 四、配方与数值

**制范**（已有链）：`mixed_clay + temper_grog → greenware_mold`（4 个）→ 竖穴窑 850℃ 氧化 → `red_mold`

**浇铸**（熔炼炉）：铜料配比达到青铜（现有 `smeltAlloy` 判定）+ 炉口坐 `red_mold` → 产出 1 个毛坯
- 一次灼铸消耗 1 个红陶范；毛坯类型由「放入的锄/锡」不变——用新增的**范型**区分：
  红陶范分 `red_mold_chisel/knife/…`？→ 太碎。
  **改为**：熔炼炉界面不选型，改用「手持成品对应的木模/石模点范」？也碎。

  **推荐做法**：`red_mold` + 一根**骨/木制的「器型模芯」**（`chisel_core` 等）在合成台组合成
  `red_mold_chisel`，再进炉浇铸。这样器型选择发生在合成台，熔炼炉只认「带器型的范」。
  代价：7 种范 + 7 种芯。

  **替代（更省）**：一个通用 `red_mold` 浇出通用 `bronze_blank`，再由「毛坯 + 石锤 + 器型芯」
  冷锻成不同成品。器型选择后移到冷锻一步，只多一种物品。**建议用这个。**

**冷锻修整**（tool_shaped，石砧）：`bronze_blank + handle_stone_hammer + <器型芯>` → 成品
- 器型芯：`core_chisel / core_knife / ...`，用木/骨做，可重复使用（工具位，不消耗）。

**数值建议**
- 青铜凿：耐久 250，挖掘等级 = 石；青铜刀：攻击 4.5、耐久 300；青铜镞：×4；青铜锥：耐久 200。
- 青铜戈：攻击 6、攻速 0.9、耐久 350；青铜铃：右键发声，无耐久。

## 五、失败与损耗（要不要做，等你定）

- 方案 A（推荐，轻）：**浇不足** —— 保温不到窗口就浇，出 `bronze_blank` 但冷锻时有 50%
  变成 `bronze_scrap`（可回炉重熔，回收 1 铜粒）。
- 方案 B（重）：气孔/夹渣随机，成品带「瑕疵」tag，工具耐久 -30%。
- 方案 C：不做失败，纯流程。

## 六、待你拍板的四件事

1. **器型选择位置**：合成台选范（7 种范）还是冷锻选芯（1 种范 + 7 种芯）？→ 我推荐后者。
2. **失败机制**：A / B / C 选哪个？
3. **首批器型**：上面 6–7 件要不要全做，还是先做 3 件（凿、刀、镞）？
4. **青铜器强度**：要不要接原版工具/武器系统（挖掘等级、附魔、修复），还是只做"能用但不强"的过渡装备？

## 七、分阶段建议

- **M3.1**（一轮能做完）：红陶范复用 + 熔炼炉 `mold` 状态 + `bronze_blank` + 冷锻成 3 件（凿/刀/镞）+ 手册一节。
- **M3.2**：礼器（铃/爵）+ 回炉重熔 + 失败机制。
- **M3.3**：合范（大型器需两范）、陶范刻纹（外观变化）、铅青铜薄壁礼器。

---

## 八、M3.1 落地记录（已实现）

§三–§五 保留为历史草案；实际实现比草案更省，以本节为准。

### 拍板结果

| 问题 | 选择 |
|---|---|
| 器型选择位置 | 后移到冷锻：**1 种红陶范 + 通用毛坯**，用已有器物当样子，不做「器型芯」物品 |
| 失败机制 | 方案 A 轻量：浇铸时判定 + 冷锻无样子塌成废料 |
| 首批器型 | 凿 / 刀 / 镞 / 锥 四件 |
| 强度 | 接原版工具系统，石与铁之间的过渡：耐久 280、挖掘等级 = 石 |

### 关键简化：以器翻范，不做芯物品

原计划要 4 个 `core_*` 器型芯物品。改成用**已有的器物当样子**：

| 样子 | 成品 |
|---|---|
| 石凿 `stone_chisel` | 青铜凿 |
| 燧石刀 `flint_knife` / `crude_flint_knife` | 青铜刀 |
| 燧石镞 `flint_arrowhead` | 青铜镞 |
| 骨针 `bone_needle` | 青铜锥 |

零新物品、零新配方、零新贴图，而且更贴史实（以器翻范、以器定芯）。新增物品从 10 个降到 6 个。

### 实际流程

```
熔炼炉：坩埚里炼出青铜锭（三种青铜之一）
   ↓ 手持红陶范右点炉口（范消耗 1，非创造）/ 无铜水或温度不足 → 出 bronze_scrap
bronze_blank（带 NBT 型式标记，可为空）
   ↓ 放石砧，手持石凿/燧石刀/燧石镞/骨针点砧面 → 写入型式
   ↓ 敲 8 下 → 成品；未比型式 → bronze_scrap
```

### 数值

- `BronzeTools.BRONZE` = `ForgeTier(1, 280, 5.0F, 1.5F, 10, BlockTags.NEEDS_STONE_TOOL, EMPTY)`
- 凿 = SwordItem(+1 伤, -1.2 速)，刀 = MetalKnifeItem(+1 伤, -1.8 速)，锥 = SwordItem(+0 伤, -1.6 速)，镞 = 普通 Item
- 浇不足判定：`temperature < holdMin()` 时 50% 出废料；脆青铜（锡过量）必出废料

### 文件

| 文件 | 内容 |
|---|---|
| `items/BronzeCasting.java` | 型式标记（NBT `BlankForm`）、样子→型式映射、成品映射 |
| `items/BronzeBlankItem.java` | 毛坯物品（不可堆叠，tooltip 显示型式） |
| `items/tools/BronzeTools.java` | 青铜 tier 与三件工具的构造 |
| `blocks/SmeltingFurnaceBlockEntity.java` | `hasCastableBronze()` / `castIntoMold()` |
| `blocks/SmeltingFurnaceBlock.java` | 交互分支 0：手持红陶范浇铸 |
| `blocks/anvils/AnvilBlockEntity.java` | 毛坯可上砧、`scribeBlankForm()`、`convertBronzeBlank()` |
| `blocks/anvils/AbstractAnvilBlock.java` | `tryScribeBlank()`：手持样子点砧 |
| `assets/.../textures/item/bronze_*.png` | 6 张 16x16（`tools/dev/gen_m31_textures.py` 生成） |
| Patchouli `casting.json` | 熔炼分类新增一节「范铸成器」，6 页 |

### 收尾补口（编译前自检发现）

| 缺 | 修 |
|---|---|
| `bronze_scrap` 原先不在 `scrapTypeOf` 里，废料进了炉子不被认 | `SmeltingFurnaceBlockEntity.scrapTypeOf()` 认 `BRONZE_SCRAP` → 归青铜一类，回炉仍十块出七块 |
| 青铜凿不能当凿子雕金属针/槽片 | `AbstractAnvilBlock` 凿子分支同时认 `STONE_CHISEL` 与 `BRONZE_CHISEL` |
| 青铜件重量按 UNKNOWN(1.0) 算，一块锭只 90 克 | `MetalMaterial` 加 `BRONZE("bronze", 8.80f)` 且先于 lead/copper 判定；`ItemMassRegistry` 登记 6 件体积 |

---

## 九、M3.1-R1 修订：型式前移到范（已实现）

用户要求「做得更细致一点」，选定方向为**合范与工序加细**。核心变化：器型不再等到冷锻时才由玩家指定，而是在**还没烧的泥范上**就压定型腔，之后一路跟着范走；冷锻退化为修整。

### 工序

```
混泥 ─┬─ 绿陶范 ×1（3 泥围凹槽）─┐
      └─ 绿陶芯 ×2（2 泥竖叠）───┤
                                  ↓ 晾晒架阴干
                            坑窑烧制
                                  ├─ 绿陶范 → 红陶范 ×2（同 NBT 型式）
                                  └─ 绿陶芯 → 陶芯
                                  ↓
              [石砧] 手持样子点砧面 → 绿陶范写入型腔
                                  ↓
              [炉口] 挂第一片范 → 挂同型式第二片 → 装芯 → 手持木钳浇注
                                  ↓
                        青铜毛坯（自带型式）+ 可能回收的陶芯
                                  ↓
                        [石砧] 敲 8 下（斧 10 下）→ 成品
```

### 与旧版（§八）的差异

| 项 | 旧（§八） | 新（§九） |
|---|---|---|
| 器型何时确定 | 冷锻时手持样子点砧写入毛坯 | **压绿陶范时**写入范，一路继承 |
| 外范数量 | 1 只红陶范 | **2 片**（合范），一炉烧一对 |
| 芯 | 无 | `绿陶芯` → `陶芯`，装芯才有内腔 |
| 浇注动作 | 手持红陶范点炉口 | 手持**木钳**点炉口（范是烫的） |
| 外范寿命 | 浇一次消耗 1 只 | 浇一次两片俱碎，不退 |
| 芯寿命 | — | 掏出时 50% 概率碎 |
| 冷锻 | 写入型式 | 只修整（型式已定，`scribeBlankForm` 作废） |
| 首批器型 | 凿/刀/镞/锥（均实心，芯无意义） | 四件实心 + **斧（有銎，必须装芯）** |

### 数值

- 绿陶范合成：3 × `mixed_clay` 围 "C C"/"CCC"
- 绿陶芯合成：2 × `mixed_clay` 竖叠 → `greenware_core` ×2
- 坑窑：`GREENWARE_MOLD → RED_MOLD ×2`（`oxy > 30 && temp > 850`，未干透 15% 碎）；`GREENWARE_CORE → MOLD_CORE`（同条件）
- 芯回收：`level.random.nextFloat() >= 0.5F` 时返还，否则碎
- 冷锻：实心四件 8 下，斧 10 下（`BronzeCasting.hitsFor(form)`）

### 交互入口一览

| 位置 | 手持 | 结果 |
|---|---|---|
| 石砧 | 样子（石凿/燧石刀/燧石镞/骨针/打制铜斧），砧上是绿陶范或绿陶芯 | 压出型腔（`mold_pressed` / `core_pressed`）；实心件压芯被拦（`core_no_hollow`） |
| 炉口 | 红陶范 | 挂第一片 / 合第二片 / 报错（`mold_hung` / `mold_paired` / `mold_mismatch` / `mold_no_form` / `mold_full`） |
| 炉口 | 陶芯 | 装芯（`core_set`），失败报 `core_already` / `core_no_pair` |
| 炉口 | 木钳 | 浇注，出毛坯（`mold_poured` / `mold_short_pour`），并报 `core_recovered` / `core_lost`；斧没装芯时直接拦住（`mold_need_core`） |
| 炉口 | Shift + 空手 | 退回挂着的范与芯（`mold_taken_back`） |

### 一个范只能出一个器型

- **型腔压一次锁死**：`pressMoldForm()` 只要发现范上已有型式，同型提示 `mold_already`、异型提示 `mold_form_locked`，一律不再改写。要换器型只能重提一块绿陶范。
- **范的说明里报型腔**：`items/RedMoldItem`、`items/GreenwareMoldItem` 通过 `items/MoldFormLine.describe()` 在 tooltip 上加一行「范上型腔：凿」/「空范，还没压型」。否则一堆外观一样的范分不清谁能浇什么。

### 芯也定型式（与范同属一副）

史实上内范（芯）与外范是配套的一副，壁厚靠两者对出来，所以芯不能是通用件：

- **芯也要在砧上压型**：`pressMoldForm()` 现在同时接受 `GREENWARE_MOLD` 与 `GREENWARE_CORE`，压型提示分 `mold_pressed` / `core_pressed`。绿陶芯烧成陶芯时型式随 NBT 走（`PitKilnBlockEntity.transferMoldForm`）。
- **装芯要校验型式**：`SmeltingFurnaceBlockEntity.canSetCore(ItemStack)` 返回码 `CORE_OK / CORE_NO_FORM / CORE_MISMATCH / CORE_FULL / CORE_NO_PAIR`；型式对不上给 `core_mismatch`（报手里芯的型式与范的型式），空芯给 `core_no_form`。
- **芯以实物存**：`storedCore` 由 `boolean coreSet` 改成 `ItemStack`，拆炉/退回时原样还给玩家，掏出来的也是带型式的陶芯（`takeCoreBack()` 五成碎）。
- **tooltip**：`items/MoldCoreItem`、`items/GreenwareCoreItem` 同样挂 `MoldFormLine`。

### 有銎器：斧（芯终于不是白搭的）

首批四件（凿/刀/镞/锥）都是实心浇的，芯对它们毫无意义——史实里芯存在的理由就是掏出銎口。所以补一件有銎器把芯接上：

- **型式**：`BronzeCasting.FORM_AXE = "axe"`，样子是 `WROUGHT_COPPER_AXE`（打制铜斧）——用铜斧翻青铜斧，链子上讲得通。
- **必须装芯**：`needsCore(form)` 只对 `axe` 返回 true；`SmeltingFurnaceBlock` 浇注分支在 `hasCastableBronze` 判断之后检查 `needsCore(moldForm()) && !hasCore()`，不满足就提示 `mold_need_core` 并 `InteractionResult.FAIL`——拦住，不白烧一炉铜。
- **芯反例**：拿实心件（凿/刀/镞/锥）去压芯会被拦，提示 `core_no_hollow`——保证“芯只压有銎的器”。
- **冷锻更重**：`hitsFor("axe") = 10`，其余 8；进度提示也用这个数。
- **物品**：`items/tools/BronzeAxeItem`（`extends AxeItem`，`BRONZE` 材质，5.5 伤害 / -3.2 攻速），`BronzeTools.axe()` 工厂，注册为 `bronze_axe`；质量体积 26 cm³（一锭出一件）。

### 文件

| 文件 | 改动 |
|---|---|
| `items/BronzeCasting.java` | NBT 键改为 `CastingForm`（兼容旧 `BlankForm`）；`FORM_AXE` / `needsCore()` / `hitsFor()` |
| `items/tools/BronzeAxeItem.java` | 新增：青铜斧（`AxeItem` 子类，带 Shift tooltip） |
| `items/tools/BronzeTools.java` | 新增 `axe()` 工厂 |
| `core/registration/ModItems.java` | 新增 `GREENWARE_CORE`、`MOLD_CORE` |
| `blocks/PitKilnBlockEntity.java` | 烧制分支：范出 2 只并传型式；芯出陶芯 |
| `blocks/anvils/AnvilBlockEntity.java` | `pressMoldForm()` 取代 `scribeBlankForm()` |
| `blocks/anvils/AbstractAnvilBlock.java` | `tryMoldInteraction()` 取代 `tryScribeBlank()` |
| `blocks/SmeltingFurnaceBlockEntity.java` | 挂范/合范/装芯状态、`castIntoMold()` 带型式、拆炉退料 |
| `blocks/SmeltingFurnaceBlock.java` | `use()` 分支 0a–0d |
| `blocks/DryingRackBlockEntity.java` | 晾晒架认绿陶芯 |
| `core/ModEventHandlers.java` | 绿陶芯可上赭石色 |
| `client/jei/JeiPlugin.java` | 晾干、坑窑两类条目补绿陶芯/陶芯 |
| `tools/dev/gen_m32_textures.py` | 两张 16x16 贴图 |
| Patchouli `casting.json` | 改为 9 页：捏泥 → 压型 → 烧制 → 合范 → 浇注 → 失败 → 冷锻 |

## 十、M3.1-R3：范预热 / 浇后冷却 / 敲范取件（已实现）

史实依据：陶范要预热再浇，冷范一浇铜水碰壁凝壳、后灌的接不上头，即「冷隔」；脱范要等铸件冷透。
**温度数值后被用户修正**（见 §R9）：温和约 200、常见 200~300、较高 400~500 ℃。下面 R3 那套 700 ℃/炉口加热的做法只作历史留档。

目标：把“浇进去立刻得到毛坯”拆成 **焐范 → 浇注 → 冷却 → 敲范** 四拍。

```
挂范 → 炉火烧着，范温 20 → 700 ℃（约 21 秒）　**（R9 已废：预热挪到窑/火塘，炉口不再加热）**
   ↓ 木钳浇注（范温不足则拦住）
范里押着铸件（castPiece）+ 冷却计时 600 tick（30 秒）
   ↓ 空手点炉口
冷透 → 敲开外范：毛坯 + 五成回收的芯
```

### 数值

| 项 | 值 | 说明 |
|---|---|---|
| `MOLD_PREHEAT_MIN` | `250.0F` | 范温低于此不给浇（`mold_cold`）；R3 时是 700，R9 按史实下调 |
| ~~`MOLD_HEAT_RATE`~~ | 已删除 | R9 起炉口不再替范加热，升温在火塘（+10 ℃/刻）与窑（出窑 400 ℃） |
| `COOL_TICKS` | `600` | 浇后 30 秒才能开范（`cast_cooling` 报剩余秒数） |
| `CAST_COLD_SHUT` | `1` | 冷隔失败码；正常玩不到（炉口已拦住），作旧档兼容兜底 |

### 状态与存档

- 新字段：`moldHeat`（float）、`castPiece`（ItemStack）、`castReadyTick`（long）、`castResult`（int）。
- NBT：`MoldHeat` / `Cast`(CompoundTag) / `CastReady` / `CastResult`；`MoldHeat` 缺省 20。
- `dropContents()` 退 `castPiece`——拆炉不会把范里的铸件吞了。

### 交互入口（R3 新增）

| 手持 | 对象 | 结果 |
|---|---|---|
| 木钳 + 有产物 | 炉口 | 范温不足 → `mold_cold`（当前温度 / 250）；够了才灌，提示 `mold_poured` 或 `mold_short_pour` |
| 空手 + 有铸件 | 炉口 | 没冷透 → `cast_cooling`(秒)；冷透 → `takeCastOut()`，提示 `cast_taken` / `cast_failed` / `cast_cold_shut`，音效 `STONE_BREAK` |

### 文件

| 文件 | 改动 |
|---|---|
| `blocks/SmeltingFurnaceBlockEntity.java` | `updateMoldHeat()` / `getMoldHeat()` / `isMoldHot()`；`castIntoMold()` 改回 `boolean` 并押件；`hasCast()` / `isCastReady()` / `castCoolingTicks()` / `getCastResult()` / `takeCastOut()`；NBT 四个新键 |
| `blocks/SmeltingFurnaceBlock.java` | 0c 分支改“先查范温再浇”；新增 0e 分支（空手开范取件） |
| lang zh_cn / en_us | 新增 `mold_cold` / `cast_cooling` / `cast_taken` / `cast_failed` / `cast_cold_shut`，改写 `mold_poured` / `mold_short_pour` |
| Patchouli `casting.json` | 「用钳子浇」改为「焐范与浇注」，「浇不成的时候」加冷隔一条 |

### 未做（下一阶段）
：浇口杯与排气孔（史语所实验中排气不畅会出孔洞）、范料配方（黄土 + 砂 + 熟料，非黏土）、泥芯撑定壁厚、铸后打磨浇口（项目无 grindstone）。

## 十一、B-1：陶模与翻块范（已实现）

用户贴出二里头范铸全流程资料后拍板走 B 线（复合范做实）。B 第一阶段先补最缺的一环：**史实上有"模"，之前的实现没有**——直接把样子压在湿范上，等于跳过了制模。

### 工序变化

```
旧：样器 + 绿陶范 ──压型──> 烧一对红陶范 ──合范──> 浇
新：样器 + 陶模生坯 ──纹形──> 烧陶模
    陶模 + 陶范生坯 ──翻范──> 两块带块号绿陶范 ──烧──> 两块红陶范 ──合范（块号互补）──> 浇
```

模只有一个、不碎；范是消耗品，要几副翻几副。

### 新增物品

| 物品 | 说明 | 来源 |
|---|---|---|
| `greenware_pattern` 陶模生坯 | 泥板上纹出器形，未烧 | 5 格 `mixed_clay` 十字合成 |
| `clay_pattern` 陶模 | 烧硬的母模，翻范的源头，不消耗 | 坑窑 `GREENWARE_PATTERN` 烧成 |

### 数值与状态

| 项 | 值 |
|---|---|
| 块号 | NBT `MoldPart`：0 / 1；`BronzeCasting.partOf()` 无键返回 -1（老存档不校验） |
| 一副几块 | `BronzeCasting.piecesFor(form)` 恒 2（夏代工具与斧都是对开；带腹容器另议） |
| 翻范消耗 | 生坯 ×2 → 两块绿陶范（各带 form + part） |
| 坑窑 | `GREENWARE_MOLD` 一炉 → `RED_MOLD ×1`（原 ×2 已改）；`GREENWARE_PATTERN` → `CLAY_PATTERN`；两者同样 `oxy > 30 && temp > 850`，未干透 15% 烧裂 |
| 合范校验 | `hangMold()` 先比型式（`MOLD_MISMATCH`），再比块号（`MOLD_SAME_PART`） |

### 交互入口（B-1 新增）

| 手持 | 砧上 | 结果 |
|---|---|---|
| 任何样子 | 陶模生坯 | `pattern_pressed`（纹形） |
| 陶范生坯 | 陶模 | `pullMoldFromPattern()`：消耗 2 个生坯，翻出两块带块号的绿陶范，`mold_pulled`；不够 → `pattern_need_blank`；模上无型 → `pattern_blank` |

炉口侧：两块同号范挂第二片时被 `mold_same_part` 拦下。

### 文件

| 文件 | 改动 |
|---|---|
| `items/BronzeCasting.java` | `TAG_PART` / `piecesFor` / `partOf` / `markPart` |
| `items/GreenwarePatternItem.java`、`items/ClayPatternItem.java` | 新建，tooltip 报型腔 |
| `core/registration/ModItems.java` | 注册两个新物品 |
| `blocks/PitKilnBlockEntity.java` | `GREENWARE_MOLD` 改 ×1；新增陶模生坯分支；`transferMoldForm` 同时搬块号 |
| `blocks/anvils/AnvilBlockEntity.java` | `canPlaceItem` 收两种模；`pressMoldForm` 支持陶模生坯；新增 `pullMoldFromPattern()` |
| `blocks/anvils/AbstractAnvilBlock.java` | `tryMoldInteraction` 增“陶模 + 陶范生坯”分支（放在 `formOfPattern` 判空之前） |
| `blocks/SmeltingFurnaceBlockEntity.java` | `MOLD_SAME_PART = 4`；`hangMold()` 比块号 |
| `blocks/SmeltingFurnaceBlock.java` | 该码提示 `mold_same_part` |
| `blocks/DryingRackBlockEntity.java` | 陶模生坯可阴干（碎片 2） |
| `client/jei/JeiPlugin.java` | 阴干加陶模生坯；坑窑条目改红陶范 ×1，新增陶模生坯 → 陶模 |
| lang zh_cn / en_us | 两个物品名与 tooltip、`pattern_pressed` / `pattern_blank` / `pattern_need_blank` / `mold_pulled` / `mold_same_part` |
| Patchouli `casting.json` | 9 页重排：锭不是器 / 先做一件陶模 / 从模上翻范 / 一炉烧一块 / 合范装芯 / 焐范与浇注 / 浇不成的时候 / 敲八下成器 / 五件青铜器 |
| Patchouli `pit_kiln.json` | 生坯九种改十种，补陶模生坯，红陶范改"一炉一块" |
| 贴图/模型 | `tools/dev/gen_b1_textures.py` 生成两张；`models/item/{greenware_pattern,clay_pattern}.json` |

### 型式要看得见（B-1 补丁）

一柜子长得一模一样的陶范，只靠 tooltip 那一行金字是分不出来的。所以型式往两处露：

| 露在哪 | 做法 | 例子 |
|---|---|---|
| 名字 | 四个类覆写 `getName(ItemStack)`，带型腔时走 `<item>.named`（`%s` + 型式名） | 「凿红陶范」/「Chisel Red Mold」、「镞陶模」 |
| 贴图 | `markForm()` 一并写 `CustomModelData`（凿 1 / 刀 2 / 镞 3 / 锥 4 / 斧 5），模型用 `overrides` 切五个变体 | 板面凹形随器型变；空模/空范无凹形 |

- 改名的四个类：`items/{RedMoldItem,GreenwareMoldItem,ClayPatternItem,GreenwarePatternItem}.java`；公共取名 `BronzeCasting.named(stack, key)`，贴图号 `BronzeCasting.modelVariant(form)`。
- 变体贴图 20 张全由 `tools/dev/gen_b1_textures.py` 出（`SHAPES` 五种器形的凹形像素表）；模型 `models/item/{clay_pattern,red_mold,greenware_mold,greenware_pattern}_*.json`。
- 另修一个「点了没反应」：`AbstractAnvilBlock.tryMoldInteraction` 的白名单漏了烧好的 `CLAY_PATTERN`，导致陶模放上石砧后整条交互链直接 `return false`；现已收录，并给 `pressMoldForm` 加了 `isClayPattern` 分支（提示 `pattern_carved`）。

### 未做（B 线剩余）—— 2026-11-16 从任务板撤下

> 这四项原本挂在 `docs/TASKS.md` 的 `M3.1-R6` 上，用户要求“一步步重做”，不再预先挂账；
> 下面只留作备忘，真要动某一项时再单独开行。

1. **铜芯撑**：合范时放垫片定壁厚，不给就壁厚不均 → 废件。
2. **浇口与冒口**：不设浇口 = 浇不足必废；冒口不排气 = 气孔（`porous_cast`）。
3. **内芯必碎**（原来记的是五成概率碎；R7 之后芯随范一起报废，这一项已无意义）。
4. **收尾修整**：毛坯带浇口残根与范线，先敲浇口、拿燧石片磨掉范线，才轮到冷锻。

### B-1b：湿泥→风干→切开→修榫卯（按用户指正重做）

用户指出前版流程不对：「应该用湿泥片裹住样子，等它风干后切成几块，然后修整出榫卯边沿才做出外范」。前版是一次翻出两片、块号自动分好，缺了「切」与「修榫卯」两道真手工，已改成四步：

| 步 | 动作 | 手里拿 | 产物 | 牌 |
|---|---|---|---|---|
| 1 | 陶模放石砧，点砧面 | 陶范生坯 ×1 | **一整片**绿陶范（带型式，无块号） | `mold_pulled` |
| 2 | 上晾晒架阴干 300 秒 | — | 同一片（`Dried` 标记） | — |
| 3 | 刀点砧面切开 | 燧石刀 / 粗制燧石刀 / 青铜刀 | 2 片，块号 0/1，边沿还是平的 | `mold_cut`；未干给 `mold_cut_wet` |
| 4 | 凿点砧面修榫卯 | 石凿 / 青铜凿 | 每片打上 `MoldFitted` | `mold_fitted` |
| 5 | 入窑烧 | — | 红陶范（型式+块号+榫卯标记全跟着走） | — |

硬约束：

- **没切、没修榫卯的范入窑直接出碎陶片**（`PitKilnBlockEntity` 的 `GREENWARE_MOLD` 分支先判 `isUncut || !isFitted`）——烧硬了再下刀就崩，所以「切→修→烧」的顺序是硬的。
- 炉口也拦两道：整片（`MOLD_UNCUT`）与没修边（`MOLD_UNFITTED`），提示 `smelting.mold_uncut` / `smelting.mold_unfitted`。
- 物品说明栏多一行位次（`MoldFormLine.stage()`）：整片 / 切了未修 / 已修，三种颜色各不同。
- NBT：`CastingForm`（型式）、`MoldPart`（块号，无键 = 整片）、`MoldFitted`（榫卯，布尔）、`Dried`（阴干，沿用旧键）。
### B-1c：范料独立于陶泥

史实上范料不是普通陶泥：泥里掺砂抗烧裂、掺草木灰让气体散得出去，而陶器用的是纯些的泥料。原来陶模/陶范/陶芯都用 `mixed_clay`，等于把两者混为一谈。

- 新物品 `mold_clay`（范料 / Mold Loam）：`raw_clay` + **细砂** + `plant_ash` → 2 份。
- 细砂这一层（2026-11-16 补）：`fine_sand`（细砂 / Fine Sand）由石磨盘碾 `sand_chunk*` 出（1 份 / 2 份 / 8 份），体积 24 cm³；淘洗黄土得的 `silt_fines` 也算细料。两者合进物品标签 `forgeborneodyssey:fine_sand`，范料配方吃这个标签——史实上陶范土颗粒只有 5–10 微米，直接掺粗沙会在范面留砂眼。
- 陶模生坯（5 份）、陶范生坯（3 份）、陶芯生坯（2 份）改用范料；坩埚、耐火砖、吹管生坯、储藏罐等陶器仍用 `mixed_clay`。
- 文件：`core/registration/ModItems.java`（`MOLD_CLAY`）、`recipes/mold_clay_crafting.json`、三个生坯配方、`models/item/mold_clay.json`、`textures/item/mold_clay.png`（`tools/dev/gen_loam_texture.py` 生成）、lang 两条、手册 casting 第 2 页。

- 改动文件：`items/BronzeCasting.java`（`isFitted/markFitted/isUncut`）、`blocks/anvils/AnvilBlockEntity.java`（`cutMold` / `fitMoldEdge`，`pullMoldFromPattern` 改为消耗 1 片生坯出整范）、`blocks/anvils/AbstractAnvilBlock.java`（刀/凿两条路由，放在 `formOfPattern` 判空之前）、`blocks/PitKilnBlockEntity.java`（烧前判定 + `transferMoldForm` 搬 `MoldFitted`）、`blocks/SmeltingFurnaceBlockEntity.java`（`MOLD_UNCUT=5` / `MOLD_UNFITTED=6`）、`blocks/SmeltingFurnaceBlock.java`、`items/MoldFormLine.java`（`stage()`）、`items/{RedMoldItem,GreenwareMoldItem}.java`。

---

## 十二、M3.1-R5：母模制（已实现）

用户定调：`先删掉陶范、陶模以及对应生坯，改成使用范料雕刻出各种母模，左手持范料，右手持工具可以打开GUI，里面有选项卡可以选择要制作的母模`。R1–R4c 那套「陶模→翻范→切块→修榫卯→入窑」全部拆掉，改成一步到位：**范料直接刻成母模，母模挂炉口浇一次就碎**。

### 12.1 旧链与新链

```
旧：范料 → 陶模生坯 → 陶模 → 翻范生坯 → 整片 → 切两片 → 修榫卯 → 入窑 → 红陶范 ×2 → 挂炉口
新：范料 → [GUI 选器型] → 母模 → 挂炉口（浇一次即碎）
```

史实上的「模」这一环保住了（《执简驭繁》：制模 → 模上花纹 → 翻制块范），只是把翻范与分块让给了母模本身——一块板刻一件器，浇一次换一块。

### 12.2 数值

| 项 | 值 | 在哪 |
|---|---|---|
| 雕刻消耗（份范料） | 镞 2 / 锥 3 / 凿 4 / 刀 5 / 斧 8 | `BronzeCasting.carveCost(form)` |
| 母模寿命 | 浇一次，25% 概率碎（`level.random.nextFloat() < 0.25F`） | `SmeltingFurnaceBlockEntity.castIntoMold()` |
| 范料合成 | 原生黏土 + 沙堆 + 草木灰 → 2 份 | `recipes/mold_clay_crafting.json` |
| 合范预热 | 250 ℃ 够、火塘/窑烤到 400 ℃（R9 按史实下调） | `MOLD_PREHEAT_MIN` |
| 浇后冷却 | 30 秒（600 tick） | `COOL_TICKS` |

### 12.3 交互入口

| 位置 | 手里拿 | 结果 |
|---|---|---|
| 任意处右键 | 主手凿子（石/青铜）+ 副手范料 | 开「雕母模」面板，五行器型，点一行扣料出母模 |
| 炉口 | 母模 | 挂上（`MOLD_NO_FORM` / `MOLD_FULL` 两道拦） |
| 炉口 | 陶芯 | 装芯，型式须与母模一致 |
| 炉口 | 木钳 | 浇注（要求合范温 ≥250 ℃、埚内有三种青铜之一、斧型合范必须已带芯） |
| 炉口 | 空手 | 取铸件（未冷透给 `cast_cooling`） |
| 炉口 | 潜行空手 | 把挂着的母模取回来 |
| 石砧 | 陶芯生坯 + 样子 | 压型（`pressCoreForm`） |

### 12.4 删掉的东西

物品 4 个：`greenware_mold`、`greenware_pattern`、`red_mold`、`clay_pattern`（连 4 个物品类、24 个模型、24 张贴图、2 条配方、30 条 lang 键）。

代码：`BronzeCasting` 的 `TAG_PART` / `TAG_FITTED` / `piecesFor` / `partOf` / `markPart` / `isFitted` / `markFitted` / `isUncut`；`MoldFormLine.stage()`；`AnvilBlockEntity` 的 `pullMoldFromPattern` / `cutMold` / `fitMoldEdge`；炉口的 `MOLD_SAME_PART` / `MOLD_UNCUT` / `MOLD_UNFITTED`；坑窑两个烧制分支；`AbstractAnvilBlock` 的刀/凿两条路由。

### 12.5 新增的文件

| 文件 | 作用 |
|---|---|
| `items/MoldMasterItem.java` | 母模物品，名字随型式（`%s母模`） |
| `menu/MoldCarvingMenu.java` | 雕刻面板：五行器型，`clickMenuButton(id)` 扣料出模 |
| `client/screen/MoldCarvingScreen.java` | 面板绘制（纯 `graphics.fill`，不靠贴图） |
| `core/MoldCarvingHandler.java` | 右键开面板：主手凿子 + 副手范料 |
| `core/registration/ModMenuTypes.java` | `MOLD_CARVING_MENU` |
| `textures/item/mold_master*.png` | 母模 1 + 五种型腔变体（`tools/dev/gen_b1_textures.py`） |

### 母模要阴干（2026-11-15 补）

- 刚雕出来的母模带 Dried=false，提示最后一行写「刚雕出来，泥还软——先搁晾晒架上阴干。」；干透后改「已干透，可以挂到炉口上了。」
- 晾晒架：DryingRackBlockEntity.isGreenwareItem 收 MOLD_MASTER，阴干 6000 刻（300 秒）；晒到太阳会裂成 2 个碎陶片（与湿生坯同一规矩）。
- 炉口 hangMold 先查 DryingRackBlockEntity.isDried，没干返回 MOLD_WET，提示「这块母模还是湿的。湿泥一进炉就炸开——先搁晾晒架阴干。」挂炉口是烤热的最后一步，不能替阴干。
- JEI 晾晒架说明补一行「母模：300秒（干透了才能挂炉口）」。

### 烧成陶模（2026-11-15 补）

- 序：雕出泥模 → 晾晒架阴干 → **竖穴升焰窑焙烧成陶模** → 才能挂炉口。泥模直接上炉口会塌（生土遇热就散）。
- 窑内条件与陶芯一致：氧化气氛（`oxy > 30`）且 `temp > 850`；未晞干就入窑必定炸成 2 个碎陶片（不是概率）。
- 实现：`PitKilnBlockEntity.getResultForSlot` 新增 `MOLD_MASTER` 分支，出窑时 `BronzeCasting.markFired()` 打 `MoldFired` 标记，型式原样带过去。
- 三态外观：湿（`Dried=false`）/ 干（`Dried`）/ 已焙烧（`MoldFired`）。名字：`%s母模` → `%s陶模`（`mold_master.named_fired`）；贴图 custom_model_data 1..5 为泥模、6..10 为陶模（`gen_master_from_bronze.py` 另出一套偏红色带）。
- 炉口 `hangMold` 检查顺序：型式 → 干 → 烧 → 已挂；对应 `MOLD_NO_FORM / MOLD_WET / MOLD_UNFIRED / MOLD_FULL`。
- JEI 坑窑条目新增「母模 → 陶模」；手册 casting 第 2 页同步改口。

## 十三、外范：翻、切、修、烧（已实现）

史实里浇铜水用的是外范，不是母模。母模只负责"长"出范来。链条补齐之后，炉口挂的对象也从母模换成了陶范。

### 13.1 工序

```
湿泥片 + 烧硬的陶模
   └─（副手湿泥片右键）→ 裹泥陶模 wrapped_mold（陶模被泥包住，暂时消失）
        └─（晾晒架，300 秒）→ 半干
             └─（主手刀：燧石刀 / 粗制燧石刀 / 青铜刀）→ 切成 2 片外范生坯 mold_blank（带块号 + 型式），陶模退回
                  └─（副手凿子：石凿 / 青铜凿）→ 修榫卯 markFitted
                       └─（晾晒架，300 秒）→ 干透
                            └─（竖穴升焰窑 850 ℃ / 氧化）→ 陶范 fired_mold ×2
                                 └─（炉口按块号合范 + 装芯 + 木钳浇注）→ 毛坯
```

顺序是硬的：**干透就凿不动**（`mold_blank.too_dry` 拦截），所以修榫卯必须赶在半干时；**没修榫卯的范烧出来也合不上**（`hangMold` 返回 `MOLD_UNFITTED`）。

### 13.2 数值

| 项 | 值 |
|---|---|
| 湿泥片 → 裹泥陶模 | 1 片泥 + 1 块陶模（陶模暂时收进物品里） |
| 切分片数 | `BronzeCasting.piecesFor(form)` = 2 |
| 阴干计时 | 300 秒（`CLAY_DRYING_TICKS = 6000`） |
| 入窑条件 | `oxy > 30` 且 `temp > 850`；未干必炸成 2 个窑废片 |
| 陶范寿命 | 浇一次两片全崩（`hangingMolds.clear()`），不可回收 |
| 陶模寿命 | 不消耗，可重复翻范 |

### 13.3 炉口交互变化

| 手持 | 结果 |
|---|---|
| 陶范（第一片） | `mold_hung`：挂上第一片 |
| 陶范（另一块号） | `mold_paired`：两片合上，可以装芯 |
| 陶范（同块号） | `mold_same_part`：要的是另一片 |
| 陶范（榫卯没修） | `mold_unfitted`：两半咬不住 |
| 陶范（型式不符） | `mold_mismatch`：型腔对不上 |
| 陶模 | `mold_is_master`：母模只用来翻范 |
| 陶芯（副手/主手） | 两片合上才能插芯（`CORE_NO_PAIR`） |
| 木钳 | 两片没合上 → `mold_need_pair`；合上了才浇 |

### 13.4 新增 / 改动文件

| 文件 | 改动 |
|---|---|
| `items/FiredMoldItem.java` | 新物品：名字 `%s陶范（第 %s 块）`，tooltip 报型式与块号 |
| `items/MoldBlankItem.java` | 半干才能凿修榫卯；干透拦下 |
| `blocks/PitKilnBlockEntity.java` | 新增 `MOLD_BLANK → FIRED_MOLD` 分支；`transferMoldForm` 现在连块号与榫卯一起搬 |
| `blocks/SmeltingFurnaceBlockEntity.java` | `hangMold` 改认 `FIRED_MOLD`；新增 `MOLD_IS_MASTER / MOLD_UNFITTED / MOLD_SAME_PART`、`hasPair()`；浇后必碎 |
| `blocks/SmeltingFurnaceBlock.java` | 0a 分支改陶范、补四种失败提示；0c 加"两片没合上"拦截 |
| `core/registration/ModItems.java` | `FIRED_MOLD` |
| `core/registration/ModCreativeTabs.java` | 创造栏补每型两片陶范 |
| `client/jei/JeiPlugin.java` | 坑窑条目加「外范生坯 → 陶范」 |
| `tools/dev/gen_mud_sheet_texture.py` | 新增 `fired_mold()`：红陶片 + 圆底型腔 + 中线 + 边沿榫卯齿 |

## 十四、陶芯改从陶模上刮下来（已实现）

原先"两格范料捏一个陶芯生坯 → 压型 → 晾干 → 入窑"这套被删掉了。史实里芯是**从模上刮削**来的：模刮掉一层，剩下那圈小的就是芯，刮掉的厚度正好是器壁。

### 14.1 交互

| 手 | 条件 | 结果 |
|---|---|---|
| 主手陶模 + 副手刮刀 | 陶模已焙烧、已有型腔、该型式需要芯（只有斧） | 陶模 -1，得一根同型式的 `mold_core`，提示 `mold_master.scraped`，音效 `GRINDSTONE_USE` |
| 主手陶模 + 副手刮刀 | 没刻过型腔 | `mold_master.no_form` |
| 主手陶模 + 副手刮刀 | 还是泥模（没烧） | `mold_master.not_fired`（泥模一刮就散） |
| 主手陶模 + 副手刮刀 | 该型式是实心件（凿/刀/镞/锥） | `mold_master.no_hollow`，拦下不废模 |

刮削工具：`SCRAPER`（刮皮刀）/ `STONE_CHISEL` / `BRONZE_CHISEL`。实现落在 `items/MoldMasterItem.use()`。

### 14.2 删掉的东西

- 物品：`greenware_core`（陶芯生坯）与其类 `items/GreenwareCoreItem.java`、模型、配方（2 份 `mold_clay`）、lang 两键。
- 砧上压芯：`AnvilBlockEntity.pressCoreForm` 整个方法、`canPlaceItem` 里的绿陶芯分支、`AbstractAnvilBlock.tryMoldInteraction` 的压芯分支。
- 坑窑：`GREENWARE_CORE → MOLD_CORE` 分支；晾晒架的绿陶芯条目；JEI 的晾晒与烧制条目；`isGreenwareItem` / `getWasteShardCount` / `isPaintableItem` 三处白名单。
- 创造栏：只留一根现成的 `mold_core`（斧型）。
- 手册 `casting.json` 第 4 页重写为「斧的芯从模上刮」；`pit_kiln.json` 生坯页去掉陶芯生坯、有损塑形由四种改三种。

### 14.3 为什么这样更对

- 芯与模同出一源，型腔天然配套，不会出现"芯的型式对不上模"。
- 刮削不可逆：想做斧芯，就得在翻够外范之后把这块陶模搭进去——与"陶模可反复翻范"形成取舍。
- 壁厚由"刮掉多少"决定，不再是一句抽象的设定。

### 组装口径（2026-11-16 按用户指正回到"三件套"）

小型器物的范不需要夹具或中间物品：一支炉口就是装配台。

- 一副范 = **两块外范 + 一根陶芯**（芯只有斧需要）。到炉口把三件拼上即可，不必先在手上合成一件"合范"。
- 挂范与装芯**顺序不限**：可以先挂两片再插芯，也可以先插芯再补范。`canSetCore` 在炉口空着时不再要求"两片齐"，改由 `hangMold` 在挂第二片时校验芯的型式（`!form.equals(formOf(storedCore)) → MOLD_MISMATCH`）。
- 浇注门槛仍是三条：`hasPair()`（两片齐）、`needsCore(form) → hasCore()`、有青铜可浇。

## 十五、组装：合范与装芯（已实现）

按用户指正，组装从炉口挪了出来：炉口只负责挂上一整套、焐热、浇注，不再当装配台。

### 15.1 两步都在合成台

| 步骤 | 输入 | 产出 | 说明 |
| --- | --- | --- | --- |
| 合范 | 两片陶范（同型式、块号 1 与 2、榫卯已修）+ 一团草拌泥 `daub`（抹接缝）+ 一道绑扎料（`forgeborneodyssey:mold_binding` = 草茎纤维 或 纤维绳） | 合范 `joined_mold` | 少一片、同号、型式不符、榫卯没修、缺泥缺筋，都合不上 |
| 装芯 | 合范 + 一根陶芯（同型式） | 带芯合范（原地加成，不换物品） | 只有斧这类有銎器；实心件跳过这一步 |

草拌泥是独立物品 `daub`（原生黏土 + 草茎纤维 → 2 份），2026-11-16 按用户要求单开：`mixed_clay` 虽然也是泥掺草筋，但要留给陶器泥料，合范抹缝用它说不清。绑扎料走 `mold_binding` 标签，往后要加别的绳子只需往标签里添一项。

芯插进合范就拿不出来：浇完连范带芯一起砸开。

### 15.2 为什么走自定义配方

合成表只认物品 id，型腔记在 NBT 上——两片凿范和两片斧范在表里长得一样，合出来是哪一型只有合成那一刻读了 NBT 才知道。

- `recipe/MoldJoiningRecipe`、`recipe/MoldCoringRecipe` 都继承 `CustomRecipe`，在 `assemble` 里把型式（与"芯已插"标记）从输入栈搬到输出栈。
- 两者 `isSpecial()` 都返回 `true`，不进配方书；序列化器 `MOLD_JOINING_SERIALIZER` / `MOLD_CORING_SERIALIZER` 用 `SimpleCraftingRecipeSerializer`。

### 15.3 炉口验收

`SmeltingFurnaceBlockEntity.hangMold` 现在只认合范：

| 拿在手上的 | 返回 | 提示 |
| --- | --- | --- |
| 单片 `fired_mold` | `MOLD_NEED_JOIN` | 「单片陶范挂不住：先在手上把两片合成一副合范」 |
| 合范但没插芯（有銎） | `MOLD_NEED_CORE` | 「先在合成台把芯插进合范」 |
| 陶模 `mold_master` | `MOLD_IS_MASTER` | 母模不能浇 |
| 合范（齐了） | `MOLD_OK` | 「一副 X 的合范挂上了」 |

挂上即一整套：`hasPair()` 改成"炉口非空"。炉口的装芯分支、`storedCore` 字段、`CORE_*` 五个返回码全部删除（芯的状态现在记在合范自己的 NBT `CoreInMold` 上）。

### 15.4 文件

- 新增：`items/JoinedMoldItem.java`、`recipe/MoldJoiningRecipe.java`、`recipe/MoldCoringRecipe.java`、`recipes/mold_joining.json`、`recipes/mold_coring.json`、`models/item/joined_mold.json`、`textures/item/joined_mold.png`。
- 修改：`items/FiredMoldItem.java`（手持也能合）、`items/BronzeCasting.java`（`TAG_CORE_SET` / `isCoreSet` / `markCoreSet`）、`blocks/SmeltingFurnaceBlockEntity.java`、`blocks/SmeltingFurnaceBlock.java`、`core/registration/ModItems.java`、`core/registration/ModRecipes.java`、`core/registration/ModCreativeTabs.java`、lang 两份、手册第 5 页。


### 预热：不在炉口做（R9）

陶范要预热再浇——冷范一浇，铜水碰壁就凝壳，铸件分层（冷隔）。
预热温度按史实区间取：温和的约 **200 ℃**，常见的 **200~300 ℃**，讲究些烘到 **400~500 ℃**。
古匠不看温度计，靠的是靠近时手上感到的热辐射——所以游戏里也用「手背一凑就发烫」这类体感报给你。
这一版把预热从炉口挪了出来，改成范自己带着温度走：

| 加热点 | 做法 | 结果 |
| --- | --- | --- |
| 竖穴升焰窑 | 合范进窑烘一轮（窑里是氧化气氛、850 ℃ 以上，但范不必烧到窑温） | 出窑 **400 ℃** |
| 火塘 | 点着火，把合范放上去，每 2 秒报一次温度与体感 | 每刻 +10 ℃，到 **400 ℃** 停手 |

- 温度写在合范自己的 NBT 上：`MoldHeat`（温度）+ `MoldHeatAt`（写入时的游戏刻）。
  读取时按 `(now - at) × 0.02 ℃` 衰减（一秒 0.4 ℃；400 → 250 要六分多钟，400 彻底凉透约一刻钟），下限 20 ℃ —— 出窑不马上浇，它会一点点凉回去。
- `BronzeCasting.setMoldHeat(stack, heat, gameTime)` / `getMoldHeat(stack, gameTime)` 是唯一的读写口。
- 熔炼炉不再自己替范加热：`SmeltingFurnaceBlockEntity.getMoldHeat()` 直接读挂着的那一副合范，
  `isMoldHot()` = 温度 ≥ `MOLD_PREHEAT_MIN`（250 ℃）。炉口只负责"挂上、看温度、浇"。
- 合范的说明栏会显示当下温度（≥250 ℃ 是金色），凉了多少一眼能看见。
- 浇注、冷隔判定、冷却 600 刻这些都不变，仍走 `castIntoMold()` / `takeCastOut()`。
- JEI：合范这条自定义配方不吃原版合成台类别，单开一页 `mold_assembly`（`MoldAssemblyRecipeCategory`，5 个输入格 + 结果格，催化剂用原版工作台），
  示例用斧：两片陶范 + 草拌泥 + 绑扎料 + 同型陶芯 → 带芯合范，一次摆齐五样（外范合拢后没有口子，芯必须先在里面）。
  另一页 `mold_variety` 专讲「同一件物品、NBT 记型式」这一族：陶模/外范甲乙/合范/陶芯长什么样。
- 手册 casting 第 5 页点明「JEI 里搜『合成台合范』能找到这两条」。


### 一步合范：外范和芯一起下锅（R8 修正）

用户原话：「这种小型器具外范和内范应该一起组合，不然合起外范内范是放不进去的」。
原先拆成两步（先合两片外范 → 再拿合范 + 陶芯合成）是错的：芯比合缝宽，两块外范合拢之后
根本没有进芯的口子，只能一起放。

- `recipe/MoldJoiningRecipe.java` 现在一次收 5 样：两片同型异块号且已修榫卯的 `fired_mold`、
  1 个 `daub`、1 个 `mold_binding` 标签料（草茎纤维 / 纤维绳），以及**有銎器必需的** 1 根同型 `mold_core`。
  实心件（凿/刀/镞/锥）多放一根芯反而判定不匹配——没内腔，塞不进去。
- 产出带型式的 `joined_mold`；有銎的这一副出厂就 `markCoreSet`，不需要再插。
- 删掉整条"先合后插"的路径：`recipe/MoldCoringRecipe.java`、`recipes/mold_coring.json`、
  `ModRecipes.MOLD_CORING_SERIALIZER`，以及 `JoinedMoldItem.use()` 里那段手持插芯。
  炉口仍保留 `MOLD_NEED_CORE`（对应老存档里没带芯的斧合范），提示语是"芯得在合成时一起放"。
- `canCraftInDimensions` 提到 5 格（两片 + 泥 + 筋 + 芯）。

### JEI 两页

| 页 | recipeType | 内容 |
| --- | --- | --- |
| 合成台合范 | `mold_assembly` | 3×2 输入格摆下 5 样原料 → 一件带芯合范；催化剂是原版工作台 |
| 母模与范 | `mold_variety` | 五种型式各一条：陶模 / 外范两片 / 合范 / 陶芯，解决"JEI 里看不到各种陶模陶范"的问题 |

后一页只做展示（`RecipeIngredientRole.INPUT` 摆图标），没有实际配方；
催化剂挂了 `mold_master`、`fired_mold`、`joined_mold`、`mold_core`，从任意一件点进去都能看到全套。

## 十六、2026-11-16 撤下：浇注与冷锻待重做

用户要求在合范/预热之后整段重来（原话：「还有这些也不要了：挂炉口→木钳浇→冷却 30 秒→敲范取毛坯→石砧敲 8 下（斧 10）」），
所以这几环的**实现已删除**，`docs/TASKS.md` 里对应行标了 `—`。保留了物品与贴图，等重做。

删掉的东西：

| 位置 | 删了什么 |
| --- | --- |
| `blocks/SmeltingFurnaceBlockEntity.java` | `hangingMolds`/`castPiece`/`castReadyTick`/`castResult` 四个字段；`hangMold`、`hasPair`、`moldForm`、`moldCount`、`takeHangingMolds`、`getMoldHeat`、`isMoldHot`、`castIntoMold`、`hasCast`、`isCastReady`、`castCoolingTicks`、`getCastResult`、`takeCastOut` 十三个方法；`MOLD_*` 十个返回码、`CAST_*`、`MOLD_PREHEAT_MIN`、`COOL_TICKS`；save/load 里的 `Molds`/`Cast`/`CastReady`/`CastResult`；`dropContents` 里退范与退铸件 |
| `blocks/SmeltingFurnaceBlock.java` | `use()` 里 0a 挂范、0b 装芯、0c 木钳浇注、0d 潜行取回、0e 空手敲取，共 111 行；现在只剩「取产物 / 报体感 / 加料 / 坩埚 / 吹管 / 倒料」 |
| `blocks/anvils/AnvilBlockEntity.java` | 毛坯冷锻分支、`convertBronzeBlank`、`canPlaceItem` 与 `canForge` 里对 `BRONZE_BLANK` 的放行 |
| `blocks/anvils/AbstractAnvilBlock.java` | 砧上放毛坯时那句 `blank_form_fixed` 提示 |
| `items/BronzeCasting.java` | `hitsFor(form)`（8 下 / 斧 10 下） |

保留下来的东西：`bronze_blank`/`bronze_scrap`/五件成品物品与贴图模型、`BronzeCasting` 的型式与 `markCoreSet`、合范配方与 JEI 两页、预热（合范还能烤到 400 ℃）。
lang 里 `smelting.mold_cold`、`mold_mounted`、`mold_need_join` 等几条现在是死键，重做时可直接复用。

## 十七、2026-11-21 重做：配锡与浇注（合范落地版）

用户两点拍板（m00921）：配锡「先分别炼铜、炼锡，浇前在坩埚里配」；浇铸「合范当方块放地上、坩埚右键浇」。
这次不再挂炉口，炉子只管炼铜炼锡，合金化与浇注都在埚和范上完成。

### 配锡：往铜水里投锡锭

| 步骤 | 操作 | 结果 |
| --- | --- | --- |
| 1 | 熔炼炉只炼铜 → 端坩埚接一埚**铜水**（不再同炉配锡） | 坩埚里是 molten_copper |
| 2 | 另炼一炉锡，出 `crude_tin_ingot` 锡锭 | — |
| 3 | 手持坩埚、**副手持锡锭**，右键空气 | 锡锭化进铜水，广播含锡百分比 |

- 配比按质量算：`TinMb / (铜 mB + 锡 mB)`。
  - `< 3%`：还是红铜；
  - `3% ~ 16%`：青铜（`ALLOY_BRONZE`）；
  - `≥ 16%`：脆青铜（`ALLOY_BRITTLE`），敲得响但一掰就断。
- 锡量记在坩埚 NBT `TinMb` 上（`GrayCrucibleItem.TAG_TIN_MB`）——熔成一锅之后流体只剩"青铜"一个名字，比例得单独留。
- 温度：投锡会把埚温抬到新合金熔点 +50 ℃ 以上，不会因为投锡反而凝住。
- 限制：埚里凉透了投不进；埚满 1000 mB 投不进；锡水/铅水投锡没意义。
- 提示语：`crucible.tin_added` / `mix_too_cold` / `full` / `mix_wrong_metal`。

### 浇注：合范躺地上

| 步骤 | 操作 | 说明 |
| --- | --- | --- |
| 1 | 手持 `joined_mold` 右键地面 | 落成方块 `cast_mold`（两片陶范合缝朝上，4/16 高） |
| 2 | 在窑里/火塘上把范烤到 **≥ 200 ℃** | 范温低了一浇就炸：范没了，只掉 1~2 块 `bronze_scrap` |
| 3 | 端装满铜水的坩埚右键范 | 按器型扣铜水：镞 40 / 锥·凿 80 / 刀 160 / 斧 240 mB |
| 4 | 等 **600 刻（30 秒）** | 期间冒烟；到点方块 `ready=true`，外观换成满范 |
| 5 | 空手右键 | 敲开范：出带型式的 `bronze_blank` + 1 块浇口废料 |
| 6 | 毛坯晾到 **< 60 ℃**（出范 300 ℃，约 48 秒） | 热着上砧会裂 |
| 7 | 毛坯放石砧、锤子敲 | 镞 5 / 锥 6 / 凿 7 / 刀 8 / 斧 10 下 → 成品 |

- 方块 `cast_mold`（`CastMoldBlock` + `CastMoldBlockEntity`）：属性 `casting`、`ready`；`casting=true` 换满范模型。
- 空手潜行右键可以把**没浇过的**范收回成 `joined_mold`（型式、芯、当前温度一起带走）。
- 没浇时把方块敲掉，掉落的是合范物品而不是方块本身。
- 浇到一半敲掉：只掉废料，铜水没了——这一锅白炼。
- 冷锻接在 `AnvilBlockEntity.handleBlankForging`：`canPlaceItem` 放行 `bronze_blank`，敲满 `BronzeCasting.hitsFor(form)` 出成品。
- 毛坯温度记在 `BlankHeat` + `BlankHeatAt`（`BronzeCasting.setBlankHeat/getBlankHeat`），每秒掉 5 ℃。

### 已知待补

- 合范落地方块没有独立贴图，暂用锭模的三张贴图拼的（`ceramic_ingot_mold` / `_inner` / `molten_bronze`）。
- JEI 还没有「配锡」「浇注」两页，配方页数保持不变。
- 砷铜（`ALLOY_ARSENICAL`）还没接进坩埚配锡：目前只能在熔炼炉里直接炼。

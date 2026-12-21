package com.lwx.forgeborneodyssey.entities.work;

/**
 * 村民当前真干的工种。前四个是「活」，NONE 表示没在上工。
 * <p>id 会写进实体的同步数据（DATA_WORK_KIND），渲染层据此挑手里的家伙。</p>
 */
public enum WorkKind {
    NONE(0),
    /** 下地：挥镰割一茬 3×3 熟庄稼，顺手用刚收的种子补种，粮和种抱回仓。 */
    HARVEST(1),
    /** 添料：从仓里取料，走到料不足一半的木槽边把料补满。 */
    FEED_TROUGH(2),
    /** 舂谷：从仓里拿原粮放进空石臼，捶够下数，净谷和稻壳抱回仓。 */
    POUND_GRAIN(3),
    /** 回仓：把怀里抱着的东西放回窖穴口。 */
    DEPOSIT(4),
    /** 织布：给织机添草纤维上经，一纬一纬织成草布，抱着布回仓。 */
    WEAVE(5),
    /** 磨粉：把净谷等能上磨的东西放进石磨，转够圈数出粉，抱着粉回仓。 */
    GRIND(6),
    /** 木工：原木上木工墩劈成板料和柴（或把韧枝削成木棍），抱着回仓。 */
    CARPENTRY(7),
    /** 陶轮：把泥按份按上陶轮，提拉成坯，抱着湿坯去晾架。 */
    POTTERY(8),
    /** 上晾架：把怀里还湿着的陶坯逐件摆到晾架上阴干。 */
    RACK_LOAD(9),
    /** 割草搓纤维：在村域里空手薅草（与玩家同一套规则，3 把薅没一丛），草纤维抱回仓。 */
    GATHER_FIBER(10),
    /** 捡韧枝：把村域地上掉落的韧枝捡起来，抱回仓。 */
    GATHER_BRANCH(11);

    public final int id;

    WorkKind(int id) {
        this.id = id;
    }

    public static WorkKind byId(int id) {
        for (WorkKind kind : values()) {
            if (kind.id == id) {
                return kind;
            }
        }
        return NONE;
    }
}

package dev.kizuna.bs3d.vanilla.client;

/**
 * 原版容器界面上的一次鼠标手势归谁：原版页面，还是两侧的 3D 场景（人物模型、背包内景）。
 * 按下那一刻定下归属，之后的拖动和松开都跟着按下走，同一个手势不会两边各处理一半。
 *
 * <p>原版槽位上的手势一律归原版（点起、点放、交换、Shift 快速移动、双击收集、拖动分堆……），
 * 唯一例外是按住打开背包键（默认 B）左键点有物品的格子：这是 bs3d 的「快速收进随身容器」，原版没有这个含义。
 * 槽位以外、落在 3D 场景里的按下归场景。其余（界面空白处、界面外）归原版。
 */
public final class StationGesture {
    /** 左键，GLFW 编号。 */
    public static final int LEFT = 0;

    public enum Owner {
        VANILLA,
        SCENE
    }

    /**
     * 按下那一刻的情况。
     *
     * @param onSlot 指针下有原版槽位（槽位压在场景上时也算槽位）
     * @param slotHasItem 那个槽位里有物品
     * @param slotStorable 那个槽位有服务器对应槽，能作为快速收进的来源（创造页的物品目录、删除格不能）
     * @param inScene 指针在 3D 场景区域里（人物或内景那一块），且不在原版槽位上
     * @param cursorEmpty 光标上没有物品
     * @param quickMoveHeld 打开背包键按着
     * @param shiftHeld Shift 按着
     */
    public record Press(int button, boolean onSlot, boolean slotHasItem, boolean slotStorable, boolean inScene,
                        boolean cursorEmpty, boolean quickMoveHeld, boolean shiftHeld) {}

    private StationGesture() {}

    public static Owner owner(Press press) {
        if (press.onSlot()) {
            boolean quickStore = press.button() == LEFT && press.quickMoveHeld()
                    && press.slotStorable() && press.cursorEmpty();
            return quickStore ? Owner.SCENE : Owner.VANILLA;
        }
        return press.inScene() ? Owner.SCENE : Owner.VANILLA;
    }

    /**
     * 原版接了按下，松开却落在 3D 场景里：场景能不能把这次松开当成「把光标上的物品拖进 3D」接走。
     *
     * <p>只有原版自己对这次松开本来什么都不做时才行：空光标左键（不按 Shift）点起有物品的格子，
     * 原版在按下时就把物品放上光标，并跳过紧跟着的这次松开。别的情况（光标带着东西按下开始拖动分堆、
     * Shift 快速移动、双击收集）松开是原版手势的一部分，场景不能截走，否则原版会卡在「拖动分堆中」，
     * 下一次 Shift+左键没有反应。
     */
    public static boolean sceneTakesRelease(Press press, boolean moved, boolean releaseInScene, boolean cursorEmptyNow) {
        return press.button() == LEFT
                && press.onSlot()
                && press.slotHasItem()
                && press.cursorEmpty()
                && !press.shiftHeld()
                && moved
                && releaseInScene
                && !cursorEmptyNow;
    }
}

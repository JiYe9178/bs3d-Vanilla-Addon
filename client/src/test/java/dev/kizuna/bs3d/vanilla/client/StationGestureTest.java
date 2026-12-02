package dev.kizuna.bs3d.vanilla.client;

import static dev.kizuna.bs3d.vanilla.client.StationGesture.Owner.SCENE;
import static dev.kizuna.bs3d.vanilla.client.StationGesture.Owner.VANILLA;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** 原版容器界面上每个手势归谁。每一条对应一个修掉的冲突（见任务书「交付」冲突表）。 */
class StationGestureTest {
    private static final int LEFT = 0;
    private static final int RIGHT = 1;
    private static final int MIDDLE = 2;

    /** 原版槽位上、空光标、有物品、什么修饰键都没按的左键。 */
    private static StationGesture.Press slotClick() {
        return new StationGesture.Press(LEFT, true, true, true, false, true, false, false);
    }

    private static StationGesture.Press withButton(StationGesture.Press p, int button) {
        return new StationGesture.Press(button, p.onSlot(), p.slotHasItem(), p.slotStorable(), p.inScene(),
                p.cursorEmpty(), p.quickMoveHeld(), p.shiftHeld());
    }

    private static StationGesture.Press withShift(StationGesture.Press p) {
        return new StationGesture.Press(p.button(), p.onSlot(), p.slotHasItem(), p.slotStorable(), p.inScene(),
                p.cursorEmpty(), p.quickMoveHeld(), true);
    }

    private static StationGesture.Press withOpenKey(StationGesture.Press p) {
        return new StationGesture.Press(p.button(), p.onSlot(), p.slotHasItem(), p.slotStorable(), p.inScene(),
                p.cursorEmpty(), true, p.shiftHeld());
    }

    private static StationGesture.Press carrying(StationGesture.Press p) {
        return new StationGesture.Press(p.button(), p.onSlot(), p.slotHasItem(), p.slotStorable(), p.inScene(),
                false, p.quickMoveHeld(), p.shiftHeld());
    }

    private static StationGesture.Press inScene() {
        return new StationGesture.Press(LEFT, false, false, false, true, true, false, false);
    }

    @Test
    void plainClickOnSlotIsVanillaSoDoubleClickCanCollect() {
        // 冲突：双击收集同类没反应。原因是场景把第一下截走，原版不知道上一下点的是哪格。
        assertEquals(VANILLA, StationGesture.owner(slotClick()));
    }

    @Test
    void placingCursorOnSlotIsVanillaSoSwapAndPartialMergeWork() {
        // 冲突：光标点到别的物品上不互换、点到放不下整组的同类上被拒。原因是松开被换成了 bs3d 的整栈转移。
        assertEquals(VANILLA, StationGesture.owner(carrying(slotClick())));
    }

    @Test
    void dragSpreadReleaseStaysWithVanilla() {
        // 冲突：左键拖分堆全落进最后一格、之后第一下 Shift+左键没反应。松开必须留给原版收尾。
        var press = carrying(new StationGesture.Press(LEFT, true, false, false, false, false, false, false));
        assertEquals(VANILLA, StationGesture.owner(press));
        assertFalse(StationGesture.sceneTakesRelease(press, true, true, false));
        assertFalse(StationGesture.sceneTakesRelease(withButton(press, RIGHT), true, true, false));
    }

    @Test
    void shiftClickOnSlotIsVanillaEvenOverScene() {
        assertEquals(VANILLA, StationGesture.owner(withShift(slotClick())));
        assertEquals(VANILLA, StationGesture.owner(withButton(withShift(slotClick()), RIGHT)));
        assertFalse(StationGesture.sceneTakesRelease(withShift(slotClick()), true, true, false));
    }

    @Test
    void otherButtonsOnSlotAreVanilla() {
        assertEquals(VANILLA, StationGesture.owner(withButton(slotClick(), RIGHT)));
        assertEquals(VANILLA, StationGesture.owner(withButton(slotClick(), MIDDLE)));
        // 打开背包键只配左键：按着它右键点格子仍是原版分半。
        assertEquals(VANILLA, StationGesture.owner(withButton(withOpenKey(slotClick()), RIGHT)));
    }

    @Test
    void openKeyClickOnStorableSlotIsTheSceneQuickStore() {
        assertEquals(SCENE, StationGesture.owner(withOpenKey(slotClick())));
        assertEquals(SCENE, StationGesture.owner(withShift(withOpenKey(slotClick()))));
        // 光标带着东西、格子空、页面专有槽（创造页物品目录）：不是快速收进，交回原版。
        assertEquals(VANILLA, StationGesture.owner(carrying(withOpenKey(slotClick()))));
        var empty = new StationGesture.Press(LEFT, true, false, false, false, true, true, false);
        assertEquals(VANILLA, StationGesture.owner(empty));
        var catalog = new StationGesture.Press(LEFT, true, true, false, false, true, true, false);
        assertEquals(VANILLA, StationGesture.owner(catalog));
    }

    @Test
    void pressInSceneBelongsToSceneWithAnyButtonAndCursor() {
        // 冲突：带着物品点 3D 人物旁空处，原版当成点到界面外把物品丢到地上。按下和松开都要归场景。
        assertEquals(SCENE, StationGesture.owner(inScene()));
        assertEquals(SCENE, StationGesture.owner(carrying(inScene())));
        assertEquals(SCENE, StationGesture.owner(withButton(inScene(), RIGHT)));
        assertEquals(SCENE, StationGesture.owner(withShift(inScene())));
    }

    @Test
    void pressOutsideSlotsAndSceneIsVanilla() {
        var outside = new StationGesture.Press(LEFT, false, false, false, false, false, false, false);
        assertEquals(VANILLA, StationGesture.owner(outside));
    }

    @Test
    void sceneTakesOnlyTheReleaseVanillaWouldIgnore() {
        // 空光标点起再拖到 3D 松开：原版按下时已点起、并跳过这次松开，场景接走当作拖进 3D。
        assertTrue(StationGesture.sceneTakesRelease(slotClick(), true, true, false));
        // 没拖动、落点不在场景、光标已空（服务器没给）、不是左键：都不接。
        assertFalse(StationGesture.sceneTakesRelease(slotClick(), false, true, false));
        assertFalse(StationGesture.sceneTakesRelease(slotClick(), true, false, false));
        assertFalse(StationGesture.sceneTakesRelease(slotClick(), true, true, true));
        assertFalse(StationGesture.sceneTakesRelease(withButton(slotClick(), RIGHT), true, true, false));
        // 按下时格子是空的：原版这次什么都没点起。
        var empty = new StationGesture.Press(LEFT, true, false, false, false, true, false, false);
        assertFalse(StationGesture.sceneTakesRelease(empty, true, true, false));
    }
}

package dev.xyat.contentstudio.recipe.client.gui;

import dev.xyat.kineticcore.api.client.gui.input.KeyInput;
import dev.xyat.kineticcore.api.client.gui.input.MouseInput;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.api.client.gui.theme.KineticTheme;
import dev.xyat.kineticcore.api.client.gui.widget.KineticCustomControl;
import dev.xyat.kineticcore.api.client.input.KineticKeyBindings.Key;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A native-sized, keyboard-accessible item slot. Its whole visible surface is the click target. */
final class RecipeItemChoice extends KineticCustomControl {
    static final int SIZE = 18;
    private final Runnable activate;
    private ItemStack item;
    private Component description;

    RecipeItemChoice(int x, int y, ItemStack stack, Component tooltip, Runnable onPick) {
        super(x, y, SIZE, SIZE);
        activate = onPick;
        setItem(stack, tooltip);
    }

    void setItem(ItemStack stack, Component tooltip) {
        item = stack;
        description = tooltip != null ? tooltip : stack.isEmpty() ? Component.empty() : stack.getHoverName();
        setTooltip(description);
    }

    @Override protected void render(KineticGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = controlX(), y = controlY();
        KineticTheme.itemSlot(graphics, x, y, SIZE, isEnabled() && (controlHovered() || controlFocused()));
        if (item.isEmpty()) {
            // Keep the add mark legible on both light and dark resource-pack slot textures.
            int cx = x + SIZE / 2, cy = y + SIZE / 2;
            graphics.fill(cx - 4, cy - 1, cx + 5, cy + 2, 0xFF292D33);
            graphics.fill(cx - 1, cy - 4, cx + 2, cy + 5, 0xFF292D33);
            graphics.fill(cx - 3, cy, cx + 4, cy + 1, 0xFFFFFFFF);
            graphics.fill(cx, cy - 3, cx + 1, cy + 4, 0xFFFFFFFF);
        } else {
            KineticTheme.item(graphics, item, x, y, SIZE, 1f, false);
        }
    }

    @Override protected boolean onMouseClick(MouseInput input) {
        return input.isLeft() && choose();
    }

    @Override protected boolean onKeyPress(KeyInput input) {
        return (input.isEnter() || input.is(Key.SPACE)) && choose();
    }

    private boolean choose() {
        if (!isEnabled()) return false;
        playClickSound();
        activate.run();
        return true;
    }

    @Override protected boolean isFocusable() { return true; }
    @Override protected Component narration() { return description; }
}

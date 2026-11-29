package dev.jmk.flashback.inventory;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class ReplayInventoryScreen extends InventoryScreen {
    private final LocalPlayer viewer;
    private final AbstractClientPlayer target;

    ReplayInventoryScreen(LocalPlayer viewer, AbstractClientPlayer target) {
        super(viewer);
        this.viewer = viewer;
        this.target = target;
        this.copyFrom(target);
    }

    AbstractClientPlayer target() {
        return this.target;
    }

    boolean matches(AbstractClientPlayer player) {
        return this.target == player;
    }

    void copyFrom(AbstractClientPlayer player) {
        Inventory source = player.getInventory();
        Inventory display = this.viewer.getInventory();
        for (int slot = 0; slot < source.getNonEquipmentItems().size(); slot++) {
            copySlot(source, display, slot);
        }
        for (int slot : Inventory.EQUIPMENT_SLOT_MAPPING.keySet()) {
            copySlot(source, display, slot);
        }
        display.setSelectedSlot(source.getSelectedSlot());
        this.viewer.experienceLevel = player.experienceLevel;
    }

    private static void copySlot(Inventory source, Inventory display, int slot) {
        ItemStack stack = source.getItem(slot);
        if (!ItemStack.matches(stack, display.getItem(slot))) {
            display.setItem(slot, stack.copy());
        }
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ClickType clickType) {
        // Slots are a read-only view of the attached player.
    }

    @Override
    protected void handleSlotStateChanged(int slotId, int containerId, boolean state) {
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(null);
    }

    @Override
    public void removed() {
        // This menu has no corresponding server container.
    }

    @Override
    public void containerTick() {
    }
}

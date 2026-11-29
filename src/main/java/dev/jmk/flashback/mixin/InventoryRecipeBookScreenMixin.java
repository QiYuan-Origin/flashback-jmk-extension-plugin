package dev.jmk.flashback.mixin;

import dev.jmk.flashback.inventory.InventoryScreenState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.RecipeBookMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractRecipeBookScreen.class)
public abstract class InventoryRecipeBookScreenMixin implements InventoryScreenState {
    @Shadow private RecipeBookComponent<?> recipeBookComponent;

    @Override
    public void jmk$saveScreenState(CompoundTag data) {
        var client = Minecraft.getInstance();
        data.putBoolean("recipeVisible", this.recipeBookComponent.isVisible());
        RecipeBookMenu menu = (RecipeBookMenu) ((MenuAccess<?>) this).getMenu();
        if (client.player != null) {
            data.putBoolean("recipeFilter", client.player.getRecipeBook().isFiltering(menu.getRecipeBookType()));
        }
    }

    @Override
    public void jmk$loadScreenState(CompoundTag data) {
        var client = Minecraft.getInstance();
        RecipeBookMenu menu = (RecipeBookMenu) ((MenuAccess<?>) this).getMenu();
        client.player.getRecipeBook().setBookSetting(menu.getRecipeBookType(),
            data.getBooleanOr("recipeVisible", false), data.getBooleanOr("recipeFilter", false));
        ((AbstractRecipeBookScreen<?>) (Object) this).containerTick();
    }
}

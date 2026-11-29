package dev.jmk.flashback.mixin;

import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StonecutterMenu.class)
public interface InventoryStonecutterMenuAccessor {
    @Accessor("recipesForInput")
    void jmk$setRecordedRecipes(SelectableRecipe.SingleInputSet<StonecutterRecipe> recipes);
}

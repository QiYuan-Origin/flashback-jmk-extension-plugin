package dev.jmk.flashback.inventory;

import com.mojang.serialization.DynamicOps;
import com.moulberry.flashback.Flashback;
import dev.jmk.flashback.mixin.InventoryMenuDataAccessor;
import dev.jmk.flashback.mixin.InventoryRecipeBookAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.nbt.ListTag;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class InventoryRecording {
    static final int MOVE = 1;
    static final int DROP = 2;
    static final int TAKE = 3;
    static final int EDIT = 4;
    static final int PICKUP = 5;
    private static final int PICKUP_DURATION = 12;
    private static final int SERVER_RESPONSE_TICKS = 40;

    private final InventoryTrack.Capture track = new InventoryTrack.Capture();
    private final StackIds inventoryIds = new StackIds();
    private final StackIds slotIds = new StackIds();
    private final StackIds carriedIds = new StackIds();
    private final Map<Integer, Integer> active = new TreeMap<>();
    private final Map<Integer, Integer> passiveUntil = new HashMap<>();
    private final List<Pickup> pickups = new ArrayList<>();
    private Screen previousScreen;
    private List<ItemStack> lastObserved = List.of();
    private ShortAction currentClick;
    private ShortAction serverAction;
    private int clickDepth;
    private int tick;
    private int screenGeneration;
    private int lastCursorSource = -1;
    private int mountEntityId = -1;
    private int mountColumns;
    private List<RecipeDisplayEntry> knownRecipes = List.of();
    private int recipeBookId;
    private SelectableRecipe.SingleInputSet<StonecutterRecipe> knownStonecutterRecipes = SelectableRecipe.SingleInputSet.empty();
    private int stonecutterRecipesId;

    public static InventoryRecording current() {
        var recorder = Flashback.RECORDER;
        return recorder == null || recorder.isPaused() ? null
            : ((InventoryRecordingAccess) recorder).jmk$inventoryRecording();
    }

    public void save(Path folder) {
        if (folder == null) {
            return;
        }
        try {
            this.track.write(folder);
        } catch (IOException | RuntimeException e) {
            Flashback.LOGGER.warn("Unable to save JMK replay inventory", e);
        }
    }

    public void setMount(int id, int columns) {
        this.mountEntityId = id;
        this.mountColumns = columns;
    }

    public void capture(Minecraft client, int recordedTick) {
        LocalPlayer player = client.player;
        if (player == null) {
            return;
        }
        this.tick = recordedTick;
        DynamicOps<Tag> ops = InventoryTrack.ops(player.registryAccess());
        CompoundTag frame = new CompoundTag();
        Inventory inventory = player.getInventory();
        int ordinarySlots = inventory.getNonEquipmentItems().size();
        int[] inventorySlots = new int[ordinarySlots + Inventory.EQUIPMENT_SLOT_MAPPING.size()];
        Arrays.setAll(inventorySlots, index -> index);
        int position = ordinarySlots;
        for (int equipment : Inventory.EQUIPMENT_SLOT_MAPPING.keySet().toIntArray()) {
            inventorySlots[position++] = equipment;
        }
        int[] items = new int[inventorySlots.length];
        for (int index = 0; index < items.length; index++) {
            items[index] = this.inventoryIds.encode(index, inventory.getItem(inventorySlots[index]), ops);
        }
        frame.putIntArray("inventorySlots", inventorySlots);
        frame.putIntArray("inventoryItems", items);
        frame.putInt("selected", inventory.getSelectedSlot());
        frame.putInt("experience", player.experienceLevel);
        if (client.screen instanceof MenuAccess<?> access) {
            AbstractContainerMenu menu = access.getMenu();
            CompoundTag screen = this.captureScreen(client, client.screen, menu, inventory, ops);
            if (menu instanceof RecipeBookMenu && screen.getBooleanOr("recipeVisible", false)) {
                this.captureRecipeBook(player, screen);
            }
            if (menu instanceof StonecutterMenu stonecutter) {
                var recipes = stonecutter.getVisibleRecipes();
                if (!this.knownStonecutterRecipes.equals(recipes)) {
                    this.knownStonecutterRecipes = recipes;
                    this.stonecutterRecipesId = recipes.isEmpty() ? 0 : this.track.addScreenBytes(InventoryTrack.encode(
                        SelectableRecipe.SingleInputSet.noRecipeCodec(), player.registryAccess(), recipes));
                }
                if (this.stonecutterRecipesId != 0) {
                    screen.putInt("stonecutterRecipesId", this.stonecutterRecipesId);
                }
            }
            screen.putBoolean("mayBuild", player.getAbilities().mayBuild);
            screen.putBoolean("creativePlayer", player.getAbilities().instabuild);
            if (!player.getActiveEffects().isEmpty()) {
                ListTag effects = new ListTag();
                for (MobEffectInstance effect : player.getActiveEffects()) {
                    MobEffectInstance.CODEC.encodeStart(ops, effect).result().ifPresent(effects::add);
                }
                screen.putInt("effectsId", this.track.addScreenData(effects));
            }
            frame.put("screen", screen);
        } else {
            this.updateScreen(null);
        }
        this.track.addFrame(recordedTick, frame);
    }

    private void captureRecipeBook(LocalPlayer player, CompoundTag screen) {
        var entries = ((InventoryRecipeBookAccessor) player.getRecipeBook()).jmk$knownRecipes().values().stream()
            .sorted(java.util.Comparator.comparingInt(entry -> entry.id().index())).toList();
        if (!this.knownRecipes.equals(entries)) {
            this.knownRecipes = entries;
            this.recipeBookId = entries.isEmpty() ? 0 : this.track.addScreenBytes(InventoryTrack.encode(
                RecipeDisplayEntry.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()), player.registryAccess(), entries));
        }
        if (this.recipeBookId != 0) {
            screen.putInt("recipeBookId", this.recipeBookId);
        }
    }

    private CompoundTag captureScreen(Minecraft client, Screen screen, AbstractContainerMenu menu, Inventory inventory,
                                      DynamicOps<Tag> ops) {
        this.observe(screen, inventory);
        CompoundTag state = new CompoundTag();
        state.putInt("generation", this.screenGeneration);
        state.putInt("containerId", menu.containerId);
        state.putInt("mouseX", (int) client.mouseHandler.getScaledXPos(client.getWindow())
            - client.getWindow().getGuiScaledWidth() / 2);
        state.putInt("mouseY", (int) client.mouseHandler.getScaledYPos(client.getWindow())
            - client.getWindow().getGuiScaledHeight() / 2);
        ComponentSerialization.CODEC.encodeStart(ops, screen.getTitle()).result()
            .ifPresent(title -> state.putInt("titleId", this.track.addScreenData(title)));

        if (screen instanceof InventoryScreen) {
            state.putString("kind", "inventory");
        } else if (screen instanceof CreativeModeInventoryScreen) {
            state.putString("kind", "creative");
        } else if (this.mountEntityId >= 0 && screen instanceof net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen<?>) {
            state.putString("kind", "mount");
            state.putInt("mount", this.mountEntityId);
            state.putInt("columns", this.mountColumns);
        } else {
            try {
                Identifier id = BuiltInRegistries.MENU.getKey(menu.getType());
                if (id != null) {
                    state.putString("kind", id.toString());
                }
            } catch (UnsupportedOperationException ignored) {
                // A mod-provided screen with no menu type has no native playback factory.
            }
        }

        int[] slots = new int[menu.slots.size()];
        for (int index = 0; index < slots.length; index++) {
            slots[index] = this.slotIds.encode(index, menu.getSlot(index).getItem(), ops);
        }
        state.putIntArray("slots", slots);
        state.putInt("cursor", this.carriedIds.encode(0, menu.getCarried(), ops));
        state.putIntArray("data", ((InventoryMenuDataAccessor) menu).jmk$dataSlots().stream()
            .mapToInt(net.minecraft.world.inventory.DataSlot::get).toArray());
        if (menu instanceof MerchantMenu merchant) {
            MerchantOffers.CODEC.encodeStart(ops, merchant.getOffers()).result()
                .ifPresent(offers -> state.putInt("offersId", this.track.addScreenData(offers)));
            state.putInt("traderLevel", merchant.getTraderLevel());
            state.putInt("traderXp", merchant.getTraderXp());
            state.putBoolean("traderProgress", merchant.showProgressBar());
            state.putBoolean("traderRestock", merchant.canRestock());
        }
        if (screen instanceof InventoryScreenState extended) {
            extended.jmk$saveScreenState(state);
        }

        int[] colors = new int[slots.length];
        this.passiveUntil.entrySet().removeIf(entry -> entry.getValue() <= this.tick);
        this.passiveUntil.keySet().forEach(index -> setColor(colors, index, PICKUP));
        this.active.forEach((index, color) -> setColor(colors, index, color));
        state.putIntArray("colors", colors);
        return state;
    }

    private static void setColor(int[] colors, int index, int color) {
        if (index >= 0 && index < colors.length) {
            colors[index] = color;
        }
    }

    public void beforeClick(Screen screen, int slot, ClickType type, Inventory inventory) {
        if (this.clickDepth > 0) {
            this.clickDepth++;
            return;
        }
        this.observe(screen, inventory);
        if (!(screen instanceof MenuAccess<?> access)) {
            return;
        }
        this.clickDepth = 1;
        this.serverAction = null;
        this.currentClick = new ShortAction(slot, type, this.tick + SERVER_RESPONSE_TICKS, access.getMenu().getCarried().copy());
    }

    public void afterClick(Screen screen, Inventory inventory) {
        if (this.clickDepth == 0 || --this.clickDepth != 0) {
            return;
        }
        ShortAction action = this.currentClick;
        this.currentClick = null;
        if (action != null && this.previousScreen == screen) {
            this.processChanges(screen, inventory, action, false);
            this.serverAction = action.serverSlots.isEmpty() ? null : action;
        }
    }

    public void registerServerAction(Screen screen, Inventory inventory) {
        if (this.clickDepth > 0 || !(screen instanceof MenuAccess<?> access)) {
            return;
        }
        this.observe(screen, inventory);
        AbstractContainerMenu menu = access.getMenu();
        ShortAction action = new ShortAction(-1, null, this.tick + SERVER_RESPONSE_TICKS, ItemStack.EMPTY);
        if (menu instanceof EnchantmentMenu) {
            action.serverSlots.set(0, 2);
        } else if (menu instanceof AnvilMenu) {
            action.serverSlots.set(AnvilMenu.RESULT_SLOT);
        } else if (menu instanceof LoomMenu loom) {
            action.serverSlots.set(loom.getResultSlot().index);
        } else if (menu instanceof StonecutterMenu) {
            action.serverSlots.set(StonecutterMenu.RESULT_SLOT);
        } else if (menu instanceof RecipeBookMenu) {
            action.serverSlots.set(0, menu.slots.size());
        }
        this.serverAction = action.serverSlots.isEmpty() ? null : action;
    }

    public void registerPickup(Screen screen, Inventory inventory, ItemStack item, int count) {
        this.observe(screen, inventory);
        if (!item.isEmpty() && count > 0) {
            this.pickups.add(new Pickup(item.copy(), count, this.tick + SERVER_RESPONSE_TICKS));
        }
    }

    public void observe(Screen screen, Inventory inventory) {
        if (this.previousScreen != screen) {
            this.updateScreen(screen);
        } else if (this.currentClick == null) {
            this.processChanges(screen, inventory, this.serverAction, true);
        }
    }

    private void updateScreen(Screen screen) {
        this.previousScreen = screen;
        this.screenGeneration++;
        this.currentClick = null;
        this.serverAction = null;
        this.clickDepth = 0;
        this.lastCursorSource = -1;
        this.active.clear();
        this.passiveUntil.clear();
        this.pickups.clear();
        this.lastObserved = screen instanceof MenuAccess<?> access ? copySlots(access.getMenu()) : List.of();
    }

    private void processChanges(Screen screen, Inventory inventory, ShortAction action, boolean fromServer) {
        if (!(screen instanceof MenuAccess<?> access)) {
            return;
        }
        AbstractContainerMenu menu = access.getMenu();
        if (this.lastObserved.size() != menu.slots.size()) {
            this.lastObserved = copySlots(menu);
            this.active.clear();
            this.passiveUntil.clear();
            return;
        }
        this.pickups.removeIf(pickup -> pickup.remaining == 0 || pickup.until < this.tick);
        Map<Integer, Integer> changed = new TreeMap<>();
        boolean actionValid = action != null && action.until >= this.tick;
        for (int index = 0; index < this.lastObserved.size(); index++) {
            Slot slot = menu.getSlot(index);
            ItemStack before = this.lastObserved.get(index);
            ItemStack after = slot.getItem();
            if (ItemStack.matches(before, after)) {
                continue;
            }
            this.lastObserved.set(index, after.copy());
            if (fromServer && slot.container == inventory && this.matchPickup(before, after)) {
                if (!this.active.containsKey(index)) {
                    this.passiveUntil.put(index, this.tick + PICKUP_DURATION);
                }
            } else if (actionValid && (!fromServer || action.serverSlots.get(index))) {
                changed.put(index, classify(menu, inventory, action, index, before, after));
                if (fromServer) {
                    action.serverSlots.clear(index);
                }
            }
        }
        if (actionValid && !changed.isEmpty()) {
            if (!action.changed) {
                this.active.clear();
                action.changed = true;
            }
            if (action.takes) {
                changed.replaceAll((index, color) -> color == MOVE ? TAKE : color);
            }
            this.active.putAll(changed);
            changed.keySet().forEach(this.passiveUntil::remove);
            if (!fromServer && action.slot >= 0 && action.type == ClickType.PICKUP && !menu.getCarried().isEmpty()) {
                this.lastCursorSource = action.slot;
            }
            if (!fromServer && changed.keySet().stream().anyMatch(index -> isResultInput(menu, index))) {
                for (Slot slot : menu.slots) {
                    if (slot.container instanceof ResultContainer && !changed.containsKey(slot.index)) {
                        action.serverSlots.set(slot.index);
                    }
                }
            }
        } else if (actionValid && !action.changed && action.type == ClickType.PICKUP
            && action.slot == AbstractContainerMenu.SLOT_CLICKED_OUTSIDE && this.lastCursorSource >= 0
            && menu.getCarried().getCount() < action.initialCursor.getCount()) {
            this.active.clear();
            this.active.put(this.lastCursorSource, DROP);
            this.passiveUntil.remove(this.lastCursorSource);
            action.changed = true;
        }
    }

    private static boolean isResultInput(AbstractContainerMenu menu, int index) {
        return (menu instanceof AbstractCraftingMenu crafting && crafting.getInputGridSlots().contains(menu.getSlot(index)))
            || (menu instanceof AnvilMenu && index < AnvilMenu.RESULT_SLOT)
            || (menu instanceof net.minecraft.world.inventory.SmithingMenu && index < net.minecraft.world.inventory.SmithingMenu.RESULT_SLOT);
    }

    private boolean matchPickup(ItemStack before, ItemStack after) {
        int gained = after.getCount();
        if (ItemStack.isSameItemSameComponents(before, after)) {
            gained -= before.getCount();
        }
        if (gained <= 0) {
            return false;
        }
        int initial = gained;
        for (Iterator<Pickup> iterator = this.pickups.iterator(); iterator.hasNext() && gained > 0; ) {
            Pickup pickup = iterator.next();
            if (ItemStack.isSameItemSameComponents(pickup.item, after)) {
                int count = Math.min(pickup.remaining, gained);
                pickup.remaining -= count;
                gained -= count;
                if (pickup.remaining == 0) {
                    iterator.remove();
                }
            }
        }
        return gained < initial;
    }

    private static int classify(AbstractContainerMenu menu, Inventory inventory, ShortAction action, int slot,
                                ItemStack before, ItemStack after) {
        if (action.type == ClickType.THROW || action.slot == AbstractContainerMenu.SLOT_CLICKED_OUTSIDE) {
            return DROP;
        }
        if ((menu instanceof AnvilMenu && (action.slot == AnvilMenu.RESULT_SLOT
            || (slot == AnvilMenu.RESULT_SLOT && action.type == null)))
            || (menu instanceof EnchantmentMenu && action.type == null)) {
            return EDIT;
        }
        if (slot == action.slot && menu.getSlot(slot).container != inventory
            && !before.isEmpty() && (!ItemStack.isSameItemSameComponents(before, after) || after.getCount() < before.getCount())) {
            action.takes = true;
        }
        return action.takes ? TAKE : MOVE;
    }

    private static List<ItemStack> copySlots(AbstractContainerMenu menu) {
        var copied = new ArrayList<ItemStack>(menu.slots.size());
        for (Slot slot : menu.slots) {
            copied.add(slot.getItem().copy());
        }
        return copied;
    }

    public void screenChanged(Screen screen) {
        Screen visibleContainer = screen instanceof MenuAccess<?> ? screen : null;
        if (this.previousScreen != visibleContainer) {
            this.updateScreen(visibleContainer);
        }
    }

    private final class StackIds {
        private final List<ItemStack> items = new ArrayList<>();
        private final List<Integer> ids = new ArrayList<>();

        int encode(int index, ItemStack item, DynamicOps<Tag> ops) {
            while (this.items.size() <= index) {
                this.items.add(ItemStack.EMPTY);
                this.ids.add(0);
            }
            if (!ItemStack.matches(this.items.get(index), item)) {
                this.items.set(index, item.copy());
                this.ids.set(index, InventoryRecording.this.track.add(item, ops));
            }
            return this.ids.get(index);
        }
    }

    private static final class ShortAction {
        final int slot;
        final ClickType type;
        final int until;
        final ItemStack initialCursor;
        final BitSet serverSlots = new BitSet();
        boolean changed;
        boolean takes;

        ShortAction(int slot, ClickType type, int until, ItemStack initialCursor) {
            this.slot = slot;
            this.type = type;
            this.until = until;
            this.initialCursor = initialCursor;
        }
    }

    private static final class Pickup {
        final ItemStack item;
        final int until;
        int remaining;

        Pickup(ItemStack item, int remaining, int until) {
            this.item = item;
            this.remaining = remaining;
            this.until = until;
        }
    }
}

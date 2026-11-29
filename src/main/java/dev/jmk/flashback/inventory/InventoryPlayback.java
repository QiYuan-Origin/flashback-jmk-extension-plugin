package dev.jmk.flashback.inventory;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import dev.jmk.flashback.mixin.InventoryContainerScreenAccessor;
import dev.jmk.flashback.mixin.InventoryMenuDataAccessor;
import dev.jmk.flashback.mixin.InventoryStonecutterMenuAccessor;
import dev.jmk.flashback.playback.PlaybackOptions;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractMountInventoryMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.NautilusInventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;

public final class InventoryPlayback {
    private static ReplayServer replay;
    private static InventoryTrack.Playback track;
    private static CompoundTag frame;
    private static LocalPlayer shadowPlayer;
    private static Screen overlay;
    private static CompoundTag applied;
    private static int generation = -1;
    private static boolean creating;
    private static boolean synthetic;
    private static Screen constructed;
    private static byte[] lastRecipeBook;

    private InventoryPlayback() {
    }

    public static boolean isSynthetic() {
        return synthetic;
    }

    public static boolean captureNativeScreen(Screen screen) {
        if (!creating) {
            return false;
        }
        constructed = screen;
        return true;
    }

    public static void applyBeforeRender(Minecraft client) {
        PlaybackOptions.update(client);
        ReplayServer current = Flashback.getReplayServer();
        if (replay != current) {
            reset();
            replay = current;
            track = current == null ? null : ((InventoryReplayAccess) current).jmk$inventoryTrack();
        }
        frame = null;
        AbstractClientPlayer camera = inspectionTarget(client);
        if (camera != null && track != null && camera.getId() == current.getLocalPlayerId()) {
            int tick = Flashback.isExporting() && Flashback.EXPORT_JOB != null
                ? (int) Math.floor(Flashback.EXPORT_JOB.getCurrentTickDouble()) : current.getReplayTick();
            frame = track.at(tick);
            if (frame != null) {
                applyInventory(camera, frame);
            }
        }
        if (client.screen instanceof ReplayInventoryScreen inspection) {
            if (camera == null || !inspection.matches(camera) || PlaybackOptions.isUiSyncEnabled()) {
                client.setScreen(null);
            } else {
                inspection.copyFrom(camera);
            }
        }
    }

    private static AbstractClientPlayer inspectionTarget(Minecraft client) {
        return Flashback.getReplayServer() != null && client.player != null && client.level != null
            && client.options.getCameraType().isFirstPerson() ? Flashback.getSpectatingPlayer() : null;
    }

    public static LivingEntity inventoryModel(InventoryScreen screen, LivingEntity vanillaModel) {
        if (screen instanceof ReplayInventoryScreen inspection) {
            return inspection.target();
        }
        AbstractClientPlayer attachedPlayer = synthetic ? Flashback.getSpectatingPlayer() : null;
        return attachedPlayer == null ? vanillaModel : attachedPlayer;
    }

    public static @Nullable InventoryScreen createInspection(LocalPlayer player) {
        Minecraft client = Minecraft.getInstance();
        AbstractClientPlayer target = inspectionTarget(client);
        if (target == null || PlaybackOptions.isUiSyncEnabled()) {
            return null;
        }
        LocalPlayer viewer = new LocalPlayer(client, client.level, player.connection, player.getStats(),
            new ClientRecipeBook(), Input.EMPTY, false);
        return new ReplayInventoryScreen(viewer, target);
    }

    public static void render(Minecraft client, GuiGraphics gui, float partialTick) {
        if (!PlaybackOptions.isUiSyncEnabled() || frame == null) {
            if (overlay != null) {
                removeOverlay(client);
            }
            return;
        }
        if (client.screen != null || client.getOverlay() != null) {
            return;
        }
        CompoundTag state = frame.getCompound("screen").orElse(null);
        if (state == null || state.getStringOr("kind", "").isEmpty()) {
            removeOverlay(client);
            return;
        }
        LocalPlayer real = client.player;
        if (shadowPlayer == null || shadowPlayer.level() != client.level) {
            removeOverlay(client);
            shadowPlayer = new LocalPlayer(client, client.level, real.connection, real.getStats(),
                new ClientRecipeBook(), Input.EMPTY, false);
            lastRecipeBook = null;
        }
        synthetic = true;
        client.player = shadowPlayer;
        try {
            shadowPlayer.getAbilities().instabuild = state.getBooleanOr("creativePlayer", state.getStringOr("kind", "").equals("creative"));
            shadowPlayer.getAbilities().mayBuild = state.getBooleanOr("mayBuild", true);
            shadowPlayer.experienceLevel = frame.getIntOr("experience", 0);
            applyInventory(shadowPlayer, frame);

            int nextGeneration = state.getIntOr("generation", -1);
            if (overlay == null || nextGeneration != generation) {
                overlay = createScreen(client, state);
                generation = nextGeneration;
                applied = null;
            }
            if (!(overlay instanceof MenuAccess<?> access)) {
                return;
            }
            if (overlay.width != gui.guiWidth() || overlay.height != gui.guiHeight()) {
                overlay.init(gui.guiWidth(), gui.guiHeight());
                applied = null;
            }
            if (applied != state) {
                applyRecipeBook(state);
                shadowPlayer.removeAllEffects();
                var ops = InventoryTrack.ops(shadowPlayer.registryAccess());
                if (track.screenData(state, "effects") instanceof ListTag effects) {
                    for (var effect : effects) {
                        MobEffectInstance.CODEC.parse(ops, effect).result().ifPresent(instance -> shadowPlayer.forceAddEffect(instance, null));
                    }
                }
                AbstractContainerMenu menu = access.getMenu();
                applyMenu(menu, state);
                if (overlay instanceof InventoryScreenState extended) {
                    extended.jmk$loadScreenState(state);
                }
                if (menu instanceof MerchantMenu || overlay instanceof CreativeModeInventoryScreen) {
                    applySlots(menu, state);
                }
                applyDataSlots(menu, state);
                applied = state;
            }
            int mouseX = state.getIntOr("mouseX", 0) + gui.guiWidth() / 2;
            int mouseY = state.getIntOr("mouseY", 0) + gui.guiHeight() / 2;
            gui.nextStratum();
            overlay.renderBackground(gui, mouseX, mouseY, partialTick);
            gui.nextStratum();
            overlay.render(gui, mouseX, mouseY, partialTick);
            if (overlay instanceof AbstractContainerScreen<?> container) {
                renderSlots(gui, container, state);
            }
            gui.renderDeferredElements();
        } finally {
            client.player = real;
            synthetic = false;
        }
    }

    private static void reset() {
        removeOverlay(Minecraft.getInstance());
        shadowPlayer = null;
        frame = null;
        lastRecipeBook = null;
    }

    private static void removeOverlay(Minecraft client) {
        if (overlay != null) {
            LocalPlayer real = client.player;
            boolean alreadySynthetic = synthetic;
            synthetic = true;
            client.player = shadowPlayer;
            try {
                overlay.removed();
            } finally {
                client.player = real;
                synthetic = alreadySynthetic;
                overlay = null;
            }
        }
        applied = null;
        generation = -1;
    }

    private static void applyRecipeBook(CompoundTag screen) {
        byte[] recipeBook = track.screenBytes(screen, "recipeBook");
        if (Arrays.equals(lastRecipeBook, recipeBook)) {
            return;
        }
        ClientRecipeBook book = shadowPlayer.getRecipeBook();
        book.clear();
        if (recipeBook != null) {
            try {
                InventoryTrack.decode(RecipeDisplayEntry.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()),
                    shadowPlayer.registryAccess(), recipeBook).forEach(book::add);
            } catch (RuntimeException error) {
                Flashback.LOGGER.debug("Unable to decode recorded recipe book", error);
            }
        }
        book.rebuildCollections();
        if (overlay instanceof net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen<?> recipeScreen) {
            recipeScreen.recipesUpdated();
        }
        lastRecipeBook = recipeBook;
    }

    private static void applyInventory(AbstractClientPlayer player, CompoundTag data) {
        int[] slots = InventoryTrack.intArray(data, "inventorySlots");
        int[] stacks = InventoryTrack.intArray(data, "inventoryItems");
        Inventory inventory = player.getInventory();
        for (int index = 0; index < Math.min(slots.length, stacks.length); index++) {
            int slot = slots[index];
            if (slot < 0 || (slot >= inventory.getNonEquipmentItems().size() && !Inventory.EQUIPMENT_SLOT_MAPPING.containsKey(slot))) {
                continue;
            }
            ItemStack stack = track.item(stacks[index], player.registryAccess());
            if (!ItemStack.matches(inventory.getItem(slot), stack)) {
                inventory.setItem(slot, stack.copy());
            }
        }
        int selected = data.getIntOr("selected", -1);
        if (Inventory.isHotbarSlot(selected) && inventory.getSelectedSlot() != selected) {
            inventory.setSelectedSlot(selected);
        }
    }

    private static Screen createScreen(Minecraft client, CompoundTag data) {
        removeOverlay(client);
        String kind = data.getStringOr("kind", "");
        int id = data.getIntOr("containerId", 0);
        var titleTag = track.screenData(data, "title");
        Component title = titleTag == null ? Component.empty() : ComponentSerialization.CODEC
            .parse(InventoryTrack.ops(shadowPlayer.registryAccess()), titleTag).result().orElse(Component.empty());
        return switch (kind) {
            case "inventory" -> {
                shadowPlayer.containerMenu = shadowPlayer.inventoryMenu;
                yield new InventoryScreen(shadowPlayer);
            }
            case "creative" -> new CreativeModeInventoryScreen(shadowPlayer, client.level.enabledFeatures(),
                client.options.operatorItemsTab().get());
            case "mount" -> createMountScreen(client, data, id);
            default -> {
                Identifier identifier = Identifier.tryParse(kind);
                var type = identifier == null ? null : BuiltInRegistries.MENU.getValue(identifier);
                if (type == null) {
                    yield null;
                }
                creating = true;
                constructed = null;
                try {
                    MenuScreens.create(type, client, id, title);
                    yield constructed;
                } finally {
                    creating = false;
                    constructed = null;
                }
            }
        };
    }

    private static Screen createMountScreen(Minecraft client, CompoundTag data, int id) {
        int columns = data.getIntOr("columns", 0);
        if (columns < 0 || columns > 15) {
            return null;
        }
        var entity = client.level.getEntity(data.getIntOr("mount", -1));
        var storage = new SimpleContainer(AbstractMountInventoryMenu.getInventorySize(columns));
        if (entity instanceof AbstractHorse horse) {
            var menu = new HorseInventoryMenu(id, shadowPlayer.getInventory(), storage, horse, columns);
            shadowPlayer.containerMenu = menu;
            return new HorseInventoryScreen(menu, shadowPlayer.getInventory(), horse, columns);
        }
        if (entity instanceof AbstractNautilus nautilus) {
            var menu = new NautilusInventoryMenu(id, shadowPlayer.getInventory(), storage, nautilus, columns);
            shadowPlayer.containerMenu = menu;
            return new NautilusInventoryScreen(menu, shadowPlayer.getInventory(), nautilus, columns);
        }
        return null;
    }

    private static void applyMenu(AbstractContainerMenu menu, CompoundTag data) {
        if (menu instanceof MerchantMenu merchant) {
            var ops = InventoryTrack.ops(shadowPlayer.registryAccess());
            var offers = track.screenData(data, "offers");
            if (offers != null) {
                MerchantOffers.CODEC.parse(ops, offers).result().ifPresent(merchant::setOffers);
            }
            merchant.setXp(data.getIntOr("traderXp", 0));
            merchant.setMerchantLevel(data.getIntOr("traderLevel", 1));
            merchant.setShowProgressBar(data.getBooleanOr("traderProgress", false));
            merchant.setCanRestock(data.getBooleanOr("traderRestock", false));
        }
        applySlots(menu, data);
        if (menu instanceof StonecutterMenu stonecutter) {
            var recorded = (InventoryStonecutterMenuAccessor) stonecutter;
            byte[] bytes = track.screenBytes(data, "stonecutterRecipes");
            try {
                recorded.jmk$setRecordedRecipes(bytes == null ? SelectableRecipe.SingleInputSet.empty()
                    : InventoryTrack.decode(SelectableRecipe.SingleInputSet.noRecipeCodec(), shadowPlayer.registryAccess(), bytes));
            } catch (RuntimeException error) {
                Flashback.LOGGER.debug("Unable to decode recorded stonecutter choices", error);
                recorded.jmk$setRecordedRecipes(SelectableRecipe.SingleInputSet.empty());
            }
        }
        menu.broadcastChanges();
    }

    private static void applyDataSlots(AbstractContainerMenu menu, CompoundTag data) {
        // Updating item slots can recalculate synchronized data, such as the anvil cost.
        int[] values = InventoryTrack.intArray(data, "data");
        var dataSlots = ((InventoryMenuDataAccessor) menu).jmk$dataSlots();
        for (int index = 0; index < Math.min(values.length, dataSlots.size()); index++) {
            menu.setData(index, values[index]);
        }
    }

    private static void applySlots(AbstractContainerMenu menu, CompoundTag data) {
        int[] stored = InventoryTrack.intArray(data, "slots");
        if (stored.length != menu.slots.size()) {
            return;
        }
        var stacks = new ArrayList<ItemStack>(stored.length);
        for (int item : stored) {
            stacks.add(track.item(item, shadowPlayer.registryAccess()).copy());
        }
        int cursor = data.getIntOr("cursor", 0);
        menu.initializeContents(0, stacks, track.item(cursor, shadowPlayer.registryAccess()).copy());
    }

    private static void renderSlots(GuiGraphics gui, AbstractContainerScreen<?> container, CompoundTag data) {
        int[] colors = InventoryTrack.intArray(data, "colors");
        InventoryContainerScreenAccessor layout = (InventoryContainerScreenAccessor) container;
        gui.nextStratum();
        for (Slot slot : container.getMenu().slots) {
            int index = slot.index;
            if (index < 0 || index >= colors.length || !slot.isActive()) {
                continue;
            }
            int color = colors[index];
            int tint = switch (color) {
                case InventoryRecording.MOVE -> 0x7734E465;
                case InventoryRecording.DROP -> 0x88FB3434;
                case InventoryRecording.TAKE -> 0xFFFFFFFF;
                case InventoryRecording.EDIT -> 0xFFB154EC;
                case InventoryRecording.PICKUP -> 0x77F4DE27;
                default -> 0;
            };
            if (tint != 0) {
                int x = layout.jmk$leftPos() + slot.x;
                int y = layout.jmk$topPos() + slot.y;
                gui.fill(x, y, x + 16, y + 16, tint);
            }
        }
    }
}

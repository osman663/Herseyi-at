package hepsiniat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Predicate;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

public class HepsiniAtClient implements ClientModInitializer {

    // Her tikta kac tiklama yapilsin (sunucu spam saymasin diye kucuk tutuyoruz)
    private static final int PER_TICK = 2;

    // {syncId, slotId, button, SlotActionType sirasi}
    private static final Deque<int[]> QUEUE = new ArrayDeque<>();
    private static final SlotActionType[] TYPES = SlotActionType.values();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(HepsiniAtClient::tick);

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof InventoryScreen inv) {
                ScreenHandler handler = inv.getScreenHandler();
                int x0 = (w - 176) / 2;
                int y0 = (h - 166) / 2;
                Screens.getButtons(screen).add(button("Her şeyi at",
                        Math.max(2, x0), Math.max(2, y0 - 22), 80, 20,
                        () -> queueDrop(handler, true)));
            } else if (screen instanceof GenericContainerScreen gcs) {
                GenericContainerScreenHandler handler = gcs.getScreenHandler();
                int bgH = 114 + handler.getRows() * 18;
                int x0 = (w - 176) / 2;
                int y0 = (h - bgH) / 2;
                int bw = 84;
                int bx = x0 - bw - 4;
                if (bx < 2) {
                    bx = x0 + 176 + 4;
                }
                if (bx + bw > w) {
                    bx = 2;
                }
                int by = Math.max(2, y0);

                Screens.getButtons(screen).add(button("Fişekleri al", bx, by, bw, 20,
                        () -> queueMove(handler, false, s -> s.isOf(Items.FIREWORK_ROCKET))));
                Screens.getButtons(screen).add(button("Fişekleri koy", bx, by + 22, bw, 20,
                        () -> queueMove(handler, true, s -> s.isOf(Items.FIREWORK_ROCKET))));
                Screens.getButtons(screen).add(button("Her şeyi al", bx, by + 44, bw, 20,
                        () -> queueMove(handler, false, s -> true)));
                Screens.getButtons(screen).add(button("Her şeyi koy", bx, by + 66, bw, 20,
                        () -> queueMove(handler, true, s -> true)));
                Screens.getButtons(screen).add(button("Her şeyi at", bx, by + 88, bw, 20,
                        () -> queueDrop(handler, false)));
            }
        });
    }

    private static ButtonWidget button(String label, int x, int y, int w, int h, Runnable action) {
        return ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, h)
                .build();
    }

    // Slot oyuncunun envanterine mi ait? (zirh ve ikinci el haric: index < 36)
    private static boolean isPlayerSlot(Slot slot, MinecraftClient client) {
        return slot.inventory == client.player.getInventory() && slot.getIndex() < 36;
    }

    // Shift+tikla ile tasi. fromPlayer=true: envanterden kasaya, false: kasadan envantere
    private static void queueMove(ScreenHandler handler, boolean fromPlayer, Predicate<ItemStack> filter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        for (Slot slot : handler.slots) {
            boolean player = slot.inventory == client.player.getInventory();
            if (fromPlayer) {
                if (!isPlayerSlot(slot, client)) continue;
            } else {
                if (player) continue;
            }
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && filter.test(stack)) {
                QUEUE.add(new int[]{handler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE.ordinal()});
            }
        }
    }

    // Yere at (Ctrl+Q gibi tum stack). fromPlayer=true: envanteri at, false: kasadakileri at
    private static void queueDrop(ScreenHandler handler, boolean fromPlayer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        for (Slot slot : handler.slots) {
            boolean player = slot.inventory == client.player.getInventory();
            if (fromPlayer) {
                if (!isPlayerSlot(slot, client)) continue;
            } else {
                if (player) continue;
            }
            if (!slot.getStack().isEmpty()) {
                QUEUE.add(new int[]{handler.syncId, slot.id, 1, SlotActionType.THROW.ordinal()});
            }
        }
    }

    private static void tick(MinecraftClient client) {
        if (QUEUE.isEmpty()) return;
        if (client.player == null || client.interactionManager == null) {
            QUEUE.clear();
            return;
        }
        for (int i = 0; i < PER_TICK && !QUEUE.isEmpty(); i++) {
            int[] a = QUEUE.poll();
            // Menu kapandiysa kalan tiklamalari iptal et
            if (client.player.currentScreenHandler.syncId != a[0]) {
                QUEUE.clear();
                return;
            }
            client.interactionManager.clickSlot(a[0], a[1], a[2], TYPES[a[3]], client.player);
        }
    }
    }

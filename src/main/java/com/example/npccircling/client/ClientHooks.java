package com.example.npccircling.client;

import com.example.npccircling.CirclingNetwork;
import com.example.npccircling.CirclingPacket;
import com.example.npccircling.NpcCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Adds a button under the CustomNPCs "AI" tab. The button is drawn and clicked through Forge screen
 * events, so CustomNPCs' own widgets and layout are never modified (no overlap, no conflicts).
 */
public final class ClientHooks {

    private static final String AI_SCREEN_CLASS = "noppes.npcs.client.gui.mainmenu.GuiNpcAI";

    private Button button;
    private Screen buttonScreen;

    public static void init() {
        MinecraftForge.EVENT_BUS.register(new ClientHooks());
    }

    public static void onData(int entityId, CompoundTag tag) {
        Screen s = Minecraft.getInstance().screen;
        if (s instanceof CirclingConfigScreen cs && cs.entityId == entityId) {
            cs.applyData(tag);
        }
    }

    private static boolean isAiScreen(Screen screen) {
        return screen != null && screen.getClass().getName().equals(AI_SCREEN_CLASS);
    }

    @SubscribeEvent
    public void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!isAiScreen(screen)) {
            if (screen == buttonScreen) clear();
            return;
        }

        Object npc = NpcCompat.get(screen, "npc");
        if (!(npc instanceof Entity entity)) {
            clear();
            return;
        }

        int left = NpcCompat.getInt(screen, "guiLeft", (screen.width - 420) / 2);
        int top = NpcCompat.getInt(screen, "guiTop", (screen.height - 200) / 2);
        int height = NpcCompat.getInt(screen, "imageHeight", 200);

        int x = Math.max(2, left);
        int y = Math.min(top + height + 4, screen.height - 22);
        final int entityId = entity.getId();

        buttonScreen = screen;
        button = Button.builder(Component.translatable("npccircling.button"), b -> open(screen, entityId))
                .bounds(x, y, 160, 20).build();
    }

    private void open(Screen parent, int entityId) {
        Minecraft.getInstance().setScreen(new CirclingConfigScreen(parent, entityId));
        CirclingNetwork.CHANNEL.sendToServer(new CirclingPacket(CirclingPacket.Type.REQUEST, entityId, new CompoundTag()));
    }

    @SubscribeEvent
    public void onRender(ScreenEvent.Render.Post event) {
        if (button == null || event.getScreen() != buttonScreen) return;
        button.visible = !hasSubGui(event.getScreen());
        if (button.visible) {
            button.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
        }
    }

    @SubscribeEvent
    public void onMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (button == null || event.getScreen() != buttonScreen || !button.visible) return;
        if (button.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton())) {
            event.setCanceled(true);
        }
    }

    private static boolean hasSubGui(Screen screen) {
        Object v = NpcCompat.call(screen, "hasSubGui");
        return v instanceof Boolean b && b;
    }

    private void clear() {
        button = null;
        buttonScreen = null;
    }
}

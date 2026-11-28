package com.example.npccircling.client;

import com.example.npccircling.CirclingNetwork;
import com.example.npccircling.CirclingPacket;
import com.example.npccircling.CirclingSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Small settings screen opened from the AI tab of CustomNPCs. */
public class CirclingConfigScreen extends Screen {

    private final Screen parent;
    public final int entityId;

    private CirclingSettings settings = new CirclingSettings();
    private boolean loaded = false;

    private Button enabledButton;
    private Button aggressionButton;
    private Button saveButton;
    private EditBox slotsBox;
    private EditBox minBox;
    private EditBox maxBox;

    public CirclingConfigScreen(Screen parent, int entityId) {
        super(Component.translatable("npccircling.title"));
        this.parent = parent;
        this.entityId = entityId;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int top = this.height / 2 - 90;

        enabledButton = this.addRenderableWidget(Button.builder(enabledText(), b -> {
            settings.enabled = !settings.enabled;
            b.setMessage(enabledText());
        }).bounds(cx - 100, top + 20, 200, 20).build());

        aggressionButton = this.addRenderableWidget(Button.builder(aggressionText(), b -> {
            settings.aggression = (settings.aggression + 1) % 3;
            b.setMessage(aggressionText());
        }).bounds(cx - 100, top + 46, 200, 20).build());

        slotsBox = box(cx + 20, top + 78, String.valueOf(settings.maxSlots));
        minBox = box(cx + 20, top + 106, trim(settings.minRadius));
        maxBox = box(cx + 20, top + 134, trim(settings.maxRadius));

        saveButton = this.addRenderableWidget(Button.builder(Component.translatable("npccircling.save"), b -> save())
                .bounds(cx - 100, top + 166, 98, 20).build());
        saveButton.active = loaded;

        this.addRenderableWidget(Button.builder(Component.translatable("npccircling.cancel"), b -> onClose())
                .bounds(cx + 2, top + 166, 98, 20).build());
    }

    private EditBox box(int x, int y, String value) {
        EditBox b = new EditBox(this.font, x, y, 80, 20, Component.empty());
        b.setMaxLength(6);
        b.setValue(value);
        this.addRenderableWidget(b);
        return b;
    }

    private Component enabledText() {
        return Component.translatable(settings.enabled ? "npccircling.enabled.on" : "npccircling.enabled.off");
    }

    private Component aggressionText() {
        return Component.translatable("npccircling.aggression",
                Component.translatable("npccircling.aggression." + settings.aggression));
    }

    private static String trim(float f) {
        return f == (int) f ? String.valueOf((int) f) : String.valueOf(f);
    }

    /** Called when the server answers with the NPC's saved settings. */
    public void applyData(CompoundTag tag) {
        this.settings = CirclingSettings.fromTag(tag);
        this.loaded = true;
        if (enabledButton != null) {
            enabledButton.setMessage(enabledText());
            aggressionButton.setMessage(aggressionText());
            slotsBox.setValue(String.valueOf(settings.maxSlots));
            minBox.setValue(trim(settings.minRadius));
            maxBox.setValue(trim(settings.maxRadius));
            saveButton.active = true;
        }
    }

    private void save() {
        settings.maxSlots = parseInt(slotsBox.getValue(), settings.maxSlots);
        settings.minRadius = parseFloat(minBox.getValue(), settings.minRadius);
        settings.maxRadius = parseFloat(maxBox.getValue(), settings.maxRadius);
        settings.clamp();
        CirclingNetwork.CHANNEL.sendToServer(new CirclingPacket(CirclingPacket.Type.SAVE, entityId, settings.toTag()));
        onClose();
    }

    private static int parseInt(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return fallback; }
    }

    private static float parseFloat(String s, float fallback) {
        try { return Float.parseFloat(s.trim().replace(',', '.')); } catch (NumberFormatException e) { return fallback; }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int top = this.height / 2 - 90;

        g.drawCenteredString(this.font, this.title, cx, top + 4, 0xFFFFFF);
        if (!loaded) {
            g.drawCenteredString(this.font, Component.translatable("npccircling.loading"), cx, top + 190, 0xAAAAAA);
        }
        g.drawString(this.font, Component.translatable("npccircling.slots"), cx - 100, top + 84, 0xFFFFFF);
        g.drawString(this.font, Component.translatable("npccircling.min_radius"), cx - 100, top + 112, 0xFFFFFF);
        g.drawString(this.font, Component.translatable("npccircling.max_radius"), cx - 100, top + 140, 0xFFFFFF);

        super.render(g, mouseX, mouseY, partialTick);
    }
}

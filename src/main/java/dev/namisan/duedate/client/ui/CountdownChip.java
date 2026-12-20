package dev.namisan.duedate.client.ui;

import dev.namisan.duedate.ClientConfig;
import dev.namisan.duedate.client.DueClientState;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Small countdown in the top-right: bill number, time left, and how much is paid. Turns red when it's close. */
public final class CountdownChip {
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        CompoundTag d = DueClientState.data;
        if (d == null || mc.options.hideGui || mc.player == null || !ClientConfig.CHIP.get()) return;
        Font font = mc.font;
        int h = 28, y = 6;
        if (!d.getBoolean("Started")) {
            if (!d.getBoolean("Manage")) return;
            String msg = "Due Date: press K to start";
            int w = font.width(msg) + 14, x = g.guiWidth() - w - 6;
            Cozy.panel(g, x, y, w, 16, Cozy.CREAM, Cozy.CREAM_HI, Cozy.CREAM_LO);
            Cozy.center(g, font, msg, x + w / 2, y + 4, Cozy.TEXT_SOFT);
            return;
        }
        if (d.getBoolean("GameOver")) {
            int w = font.width("GAME OVER") + 24, x = g.guiWidth() - w - 6;
            Cozy.panel(g, x, y, w, 16, 0xFF2A1A1E, 0xFF4A2E34, 0xFF120A0C);
            Cozy.center(g, font, "GAME OVER", x + w / 2, y + 4, Cozy.RED_HI);
            return;
        }
        long left = DueClientState.left();
        int target0 = d.getInt("Target"), paid0 = Math.min(d.getInt("Paid"), target0);
        String left0 = "#" + d.getInt("Term") + "  " + DueClientState.format(left), amt0 = paid0 + "/" + target0;
        int w = Math.max(128, 19 + font.width(left0) + 10 + font.width(amt0) + 8);
        int x = g.guiWidth() - w - 6;
        boolean red = left < 24000, amber = left < 48000;
        int fill = red ? Cozy.RED : amber ? 0xFFF6D27A : Cozy.CREAM;
        int hi = red ? Cozy.RED_HI : amber ? 0xFFFFE6A6 : Cozy.CREAM_HI;
        int lo = red ? Cozy.RED_LO : amber ? 0xFFC99A3A : Cozy.CREAM_LO;
        // under a day: a gentle heartbeat so you notice it
        float beat = 1f;
        if (red) {
            long t = Util.getMillis() % 1400;
            beat = 1f + (t < 140 ? 0.06f * (float) Math.sin(t / 140f * Math.PI) : 0f);
        }
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + h / 2f, 300);
        g.pose().scale(beat, beat, 1);
        g.pose().translate(-(x + w / 2f), -(y + h / 2f), 0);
        Cozy.panel(g, x, y, w, h, fill, hi, lo);
        g.pose().pushPose();
        g.pose().translate(x + 4, y + 3, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.renderItem(new ItemStack(Items.CLOCK), 0, 0);
        g.pose().popPose();
        int txt = red ? Cozy.TEXT_LIGHT : Cozy.TEXT;
        g.drawString(font, "#" + d.getInt("Term") + "  " + DueClientState.format(left), x + 19, y + 5, txt, false);
        int target = d.getInt("Target"), paid = Math.min(d.getInt("Paid"), target);
        String amt = paid + "/" + target;
        g.drawString(font, amt, x + w - 6 - font.width(amt), y + 5, txt, false);
        Cozy.well(g, x + 5, y + 17, w - 10, 6, Cozy.darken(fill, 0.25f));
        int bw = (int) ((w - 14f) * paid / (float) Math.max(1, target));
        if (bw > 0) g.fill(x + 7, y + 19, x + 7 + bw, y + 21, Cozy.GREEN_HI);
        g.pose().popPose();
    }

    private CountdownChip() {}
}

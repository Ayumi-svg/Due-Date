package dev.namisan.duedate.client.ui;

import dev.namisan.duedate.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Emergency pop-ups. A banner drops in with a bounce; urgent ones shake, flash the
 * screen edges red and sound alarms. Paid bills get a green stamp, missed ones a red one.
 * Levels: 0 new bill, 1-3 warnings, 4 paid, 5 overdue, 6 milestone, 7 game over.
 */
public final class Popups {
    private record Pop(int level, String title, String sub) {}
    private record Cue(long at, SoundEvent sound, float pitch, float vol) {}
    private static final Deque<Pop> QUEUE = new ArrayDeque<>();
    private static final List<Cue> CUES = new ArrayList<>();
    private static Pop current;
    private static long startedAt;

    public static void show(int level, String title, String sub) {
        var mode = ClientConfig.POPUPS.get();
        if (mode == ClientConfig.PopupMode.OFF) return;
        if (mode == ClientConfig.PopupMode.URGENT && !(level == 3 || level == 5 || level == 7)) return;
        QUEUE.add(new Pop(level, title, sub));
    }

    private static long duration(int level) {
        return switch (level) { case 7 -> 9000; case 5, 3 -> 7000; default -> 5200; };
    }

    private static void begin(Pop p) {
        current = p;
        startedAt = Util.getMillis();
        CUES.clear();
        long t = startedAt;
        switch (p.level()) {
            case 0 -> { cue(t, SoundEvents.BOOK_PAGE_TURN, 1f, 1f); cue(t + 150, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2f, 0.8f); }
            case 1 -> { cue(t, SoundEvents.BELL_BLOCK, 1.3f, 0.8f); }
            case 2 -> { cue(t, SoundEvents.BELL_BLOCK, 1.2f, 0.9f); cue(t + 450, SoundEvents.BELL_BLOCK, 1.2f, 0.9f); }
            case 3 -> { cue(t, SoundEvents.RAID_HORN.value(), 1.0f, 0.7f);
                for (int i = 0; i < 3; i++) cue(t + 300 + i * 350L, SoundEvents.BELL_BLOCK, 1.5f, 1f); }
            case 4 -> { cue(t, SoundEvents.PLAYER_LEVELUP, 1.2f, 0.8f); cue(t + 300, SoundEvents.ANVIL_LAND, 1.8f, 0.4f);
                cue(t + 420, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 1f); }
            case 5 -> { cue(t, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.9f, 0.6f); cue(t + 300, SoundEvents.ANVIL_LAND, 0.8f, 0.8f);
                cue(t + 500, SoundEvents.RAID_HORN.value(), 0.8f, 0.7f); }
            case 6 -> { cue(t, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f); }
            case 7 -> { cue(t, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6f, 0.8f); cue(t + 600, SoundEvents.ELDER_GUARDIAN_CURSE, 0.7f, 0.8f);
                cue(t + 1400, SoundEvents.ANVIL_LAND, 0.5f, 1f); }
            default -> {}
        }
    }

    private static void cue(long at, SoundEvent s, float pitch, float vol) { CUES.add(new Cue(at, s, pitch, vol)); }

    private static ItemStack icon(int level) {
        return new ItemStack(switch (level) {
            case 0 -> Items.PAPER;
            case 1, 2, 3 -> Items.CLOCK;
            case 4 -> Items.EMERALD;
            case 5 -> Items.TNT;
            case 6 -> Items.NETHER_STAR;
            default -> Items.WITHER_SKELETON_SKULL;
        });
    }

    private static int[] colors(int level) {
        // fill, hi, lo, title colour
        return switch (level) {
            case 0 -> new int[]{Cozy.CREAM, Cozy.CREAM_HI, Cozy.CREAM_LO, Cozy.TEAL};
            case 1 -> new int[]{0xFFF6D27A, 0xFFFFE6A6, 0xFFC99A3A, Cozy.TEXT};
            case 2 -> new int[]{0xFFF0A050, 0xFFFFC07A, 0xFFB86A2A, Cozy.TEXT};
            case 3, 5 -> new int[]{Cozy.RED, Cozy.RED_HI, Cozy.RED_LO, Cozy.TEXT_LIGHT};
            case 4 -> new int[]{Cozy.GREEN, Cozy.GREEN_HI, Cozy.GREEN_LO, Cozy.TEXT_LIGHT};
            case 6 -> new int[]{Cozy.GOLD, Cozy.GOLD_HI, Cozy.GOLD_LO, Cozy.TEXT};
            default -> new int[]{0xFF2A1A1E, 0xFF4A2E34, 0xFF120A0C, Cozy.RED_HI};
        };
    }

    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        if (current == null || now - startedAt > duration(current.level())) {
            current = null;
            if (!QUEUE.isEmpty()) begin(QUEUE.poll());
            else return;
        }
        for (var it = CUES.iterator(); it.hasNext(); ) {
            Cue c = it.next();
            if (now >= c.at()) { mc.getSoundManager().play(SimpleSoundInstance.forUI(c.sound(), c.pitch(), c.vol())); it.remove(); }
        }
        Pop p = current;
        long age = now - startedAt, dur = duration(p.level());
        int w = g.guiWidth(), h = g.guiHeight();
        Font font = mc.font;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);

        // screen effects
        boolean effects = ClientConfig.SCREEN_EFFECTS.get();
        if (p.level() == 7) {
            int a = (int) (Math.min(1, age / 1200f) * 170);
            g.fill(0, 0, w, h, a << 24 | 0x2A0006);
        }
        if (effects && (p.level() == 3 || p.level() == 5 || p.level() == 7)) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(age / 1000f * Math.PI * 2.4f);
            float fade = age > dur - 800 ? (dur - age) / 800f : 1f;
            vignette(g, w, h, (int) (110 * pulse * fade + 30 * fade));
        }

        // banner
        float in = Math.min(1f, age / 380f);
        float out = age > dur - 350 ? (age - (dur - 350)) / 350f : 0f;
        int bw = Math.max(250, Math.min(w - 20, 40 + Math.max(font.width(p.title()) * 2, font.width(p.sub())) + 70));
        int bh = 52;
        int bx = (w - bw) / 2;
        int by = (int) (-bh - 10 + (bh + 10 + (p.level() == 7 ? h / 2 - 50 : 80)) * Cozy.easeOutBack(in)) - (int) (out * (bh + 60));
        if (p.level() == 2 || p.level() == 3 || p.level() == 5 || p.level() == 7) {
            if (age > 300 && age < 1300) bx += (int) Math.round(Math.sin(age * 0.09) * 5 * (1 - (age - 300) / 1000f));
        }
        int[] c = colors(p.level());
        Cozy.panel(g, bx, by, bw, bh, c[0], c[1], c[2]);
        // icon with a hop
        float hop = age < 600 ? (float) Math.abs(Math.sin(age / 600f * Math.PI)) * 6 : 0;
        g.pose().pushPose();
        g.pose().translate(bx + 10, by + 10 - hop, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(icon(p.level()), 0, 0);
        g.pose().popPose();
        // title (big) + subtitle
        g.pose().pushPose();
        g.pose().translate(bx + 50, by + 9, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, p.title(), 1, 1, Cozy.darken(c[2], 0.3f), false);
        g.drawString(font, p.title(), 0, 0, c[3], false);
        g.pose().popPose();
        String sub = font.plainSubstrByWidth(p.sub(), bw - 60);
        g.drawString(font, sub, bx + 50, by + 33, c[3] == Cozy.TEXT_LIGHT || p.level() == 7 ? Cozy.CREAM_HI : Cozy.TEXT_SOFT, false);

        // stamp for paid / overdue / game over
        if (p.level() == 4 || p.level() == 5 || p.level() == 7) {
            float st = Math.max(0, (age - 350) / 220f);
            if (st > 0) {
                float s = st < 1 ? 2.2f - 1.2f * st : 1f;
                String word = p.level() == 4 ? "PAID" : p.level() == 5 ? "OVERDUE" : "COLLECTED";
                int col = p.level() == 4 ? 0xFF2E7D3A : 0xFF9A1E1E;
                int sw = font.width(word) + 10;
                g.pose().pushPose();
                g.pose().translate(bx + bw - sw / 2f * 1.3f - 14, by + bh + 4, 10);
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-12));
                g.pose().scale(s * 1.3f, s * 1.3f, 1);
                Cozy.round(g, -sw / 2 - 1, -8, sw + 2, 16, col);
                Cozy.round(g, -sw / 2 + 1, -6, sw - 2, 12, 0xFFF4E8D2);
                g.drawString(font, word, -font.width(word) / 2, -4, col, false);
                g.pose().popPose();
            }
        }
        g.pose().popPose();
    }

    /** Red glow around the screen edges. */
    private static void vignette(GuiGraphics g, int w, int h, int alpha) {
        int bands = 18;
        for (int i = 0; i < bands; i++) {
            int a = (int) (alpha * Math.pow(1 - i / (float) bands, 2));
            int col = a << 24 | 0xC01010;
            int t = i * 3;
            g.fill(0, t, w, t + 3, col);
            g.fill(0, h - t - 3, w, h - t, col);
            g.fill(t, 0, t + 3, h, col);
            g.fill(w - t - 3, 0, w - t, h, col);
        }
    }

    private Popups() {}
}

package dev.namisan.duedate.client;

import dev.namisan.duedate.client.ui.LedgerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** Latest Due Date state from the server, with a local countdown between updates. */
public final class DueClientState {
    public static CompoundTag data;
    private static long receivedAtDayTime;

    public static void receive(CompoundTag d, boolean open) {
        Minecraft mc = Minecraft.getInstance();
        data = d;
        receivedAtDayTime = mc.level != null ? mc.level.getDayTime() : 0;
        if (open) mc.setScreen(new LedgerScreen());
        else if (mc.screen instanceof LedgerScreen s) s.refresh();
    }

    /** Ticks left on the current bill, counting down locally. */
    public static long left() {
        if (data == null) return 0;
        Minecraft mc = Minecraft.getInstance();
        long elapsed = mc.level == null ? 0 : Math.max(0, mc.level.getDayTime() - receivedAtDayTime);
        return Math.max(0, data.getLong("Left") - elapsed);
    }

    /** "2d 5h", "5h 30m", "40m". One in-game day = 24 hours of 1000 ticks. */
    public static String format(long ticks) {
        long hours = ticks / 1000, days = hours / 24;
        hours %= 24;
        long mins = (ticks % 1000) * 60 / 1000;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + mins + "m";
        return mins + "m";
    }

    private DueClientState() {}
}

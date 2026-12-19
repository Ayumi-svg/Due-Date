package dev.namisan.duedate;

import dev.namisan.duedate.net.DueNet;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Runs the bills: starts terms, takes payments, warns, and collects when you miss. */
public final class DueLogic {
    public static final long DAY = 24000L;
    /** Warnings: ticks before the deadline, and how loud they are (1 amber .. 3 red). */
    public static final long[] WARN_AT = {3 * DAY, 2 * DAY, DAY, 2000L};
    public static final int[] WARN_LEVEL = {1, 2, 3, 3};
    public static final String[] WARN_TITLE = {"3 DAYS LEFT", "2 DAYS LEFT", "1 DAY LEFT!", "FINAL HOURS!"};

    public static long now(MinecraftServer s) { return s.overworld().getDayTime(); }

    public static void start(MinecraftServer s) {
        DueData d = DueData.get(s);
        if (d.restart.locked) return;
        if (!d.gameOver) { d.restart.streak=0; d.restart.recovery=false; }
        int extra=d.restart.settle(s,d);
        if (d.restart.mode==Restart.FOREVER) d.punishment=DueData.Punishment.GAME_OVER;
        restorePlayers(s);
        for (var player:s.getPlayerList().getPlayers()) player.getPersistentData().putBoolean("duedate:participant",true);
        d.started = true;
        d.gameOver = false;
        d.term = 0;
        d.paid = 0;
        d.carried = 0;
        d.strikes = 0;
        d.totalPaid = 0;
        d.milestone = 0;
        d.inDebt = false;
        d.recordAnnounced = d.bestBills == 0; // a first run has nothing to beat
        for (var p : d.payers.values()) { p.run = 0; p.bill = 0; }
        d.history.clear();
        nextTerm(s, d, extra);
    }

    private static void nextTerm(MinecraftServer s, DueData d, int extraDebt) {
        d.term++;
        d.target = (int) Math.min(DueData.MAX_BILL, (long) d.baseTarget(d.term) + extraDebt);
        d.termStart = now(s);
        d.deadline = d.termStart + d.days * DAY;
        d.warned = 0;
        // overpayment from last term counts toward this one
        d.paid = Math.max(0, d.carried);
        d.carried = 0;
        d.setDirty();
        DueNet.popupAll(s, 0, "BILL #" + d.term, "Pay " + d.target + " emeralds within " + d.days + " days", d.target);
        DueNet.syncAll(s);
        if (d.paid >= d.target) complete(s, d);
    }

    /** Called once a second on the server. */
    public static void tick(MinecraftServer s) {
        DueData d = DueData.get(s);
        if (d.restart.locked) {
            for (var p:s.getPlayerList().getPlayers()) enterSpectator(p);
            return;
        }
        if (!d.started || d.gameOver) return;
        long left = d.deadline - now(s);
        long termLen = d.deadline - d.termStart;
        // only the most urgent warning that's due (e.g. after sleeping past two of them)
        for (int i = WARN_AT.length - 1; i >= 0; i--) {
            int bit = 1 << i;
            if ((d.warned & bit) != 0 || WARN_AT[i] >= termLen || left > WARN_AT[i] || left <= 0) continue;
            for (int j = 0; j <= i; j++) d.warned |= 1 << j;
            d.setDirty();
            DueNet.popupAll(s, WARN_LEVEL[i], WARN_TITLE[i], "Still owe " + Math.max(0, d.target - d.paid) + " emeralds", d.target - d.paid);
            break;
        }
        if (d.inDebt && s.getTickCount() % 200 < 20) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 320, 0, true, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 320, 0, true, false, true));
            }
        }
        if (left <= 0) miss(s, d);
        if (s.getTickCount() % 100 < 20) DueNet.syncAll(s);
    }

    /** Pay emeralds (and emerald blocks, worth 9) from a player's inventory. Returns how much was paid. */
    public static int payFromInventory(ServerPlayer p, int max) {
        MinecraftServer s = p.server;
        DueData d = DueData.get(s);
        if (!d.started || d.gameOver || max <= 0) return 0;
        Inventory inv = p.getInventory();
        int paid = 0;
        for (int i = 0; i < inv.getContainerSize() && paid < max; i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(Items.EMERALD)) {
                int n = Math.min(st.getCount(), max - paid);
                st.shrink(n);
                paid += n;
            }
        }
        // break emerald blocks only if still short; change goes back as emeralds
        for (int i = 0; i < inv.getContainerSize() && paid < max; i++) {
            ItemStack st = inv.getItem(i);
            while (st.is(Items.EMERALD_BLOCK) && !st.isEmpty() && paid < max) {
                st.shrink(1);
                int use = Math.min(9, max - paid);
                paid += use;
                if (use < 9) { ItemStack change = new ItemStack(Items.EMERALD, 9 - use); if (!inv.add(change)) p.drop(change, false); }
            }
        }
        if (paid > 0) pay(s, paid, p.getGameProfile().getName(), p.getUUID());
        return paid;
    }

    /** Credit a payment (from anywhere: inventory, a shop till...). */
    public static void pay(MinecraftServer s, int amount, String who) { pay(s, amount, who, null); }

    public static void pay(MinecraftServer s, int amount, String who, java.util.UUID payer) {
        DueData d = DueData.get(s);
        if (!d.started || d.gameOver || amount <= 0) return;
        d.credit(payer, who, amount);
        d.paid += amount;
        d.totalPaid += amount;
        d.setDirty();
        s.getPlayerList().broadcastSystemMessage(Component.literal("✉ " + who + " paid " + amount + " emeralds (" + Math.min(d.paid, d.target) + "/" + d.target + ")")
                .withStyle(ChatFormatting.GREEN), false);
        checkMilestones(s, d);
        if (d.paid >= d.target) complete(s, d);
        updateRecord(s, d);
        DueNet.syncAll(s);
    }

    /** Keeps the world's best run and cheers once when this run beats it. */
    static void updateRecord(MinecraftServer s, DueData d) {
        int bills = d.billsPaid();
        boolean beat = bills > d.bestBills || (bills == d.bestBills && d.totalPaid > d.bestTotal);
        if (!beat) return;
        boolean hadRecord = d.bestBills > 0;
        d.bestBills = bills;
        d.bestTotal = Math.max(d.bestTotal, d.totalPaid);
        d.setDirty();
        if (hadRecord && !d.recordAnnounced) {
            d.recordAnnounced = true;
            DueNet.popupAll(s, 6, "NEW RECORD!", "Best run ever: " + bills + " bills paid", bills);
        }
    }

    private static void checkMilestones(MinecraftServer s, DueData d) {
        while (d.milestone < DueData.MILESTONES.length && d.totalPaid >= DueData.MILESTONES[d.milestone]) {
            int m = DueData.MILESTONES[d.milestone];
            d.milestone++;
            DueNet.popupAll(s, 6, "MILESTONE!", String.format("%,d emeralds paid in total", m), m);
        }
    }

    private static void complete(MinecraftServer s, DueData d) {
        d.restart.paid(s);
        d.carried = d.paid - d.target;
        d.history.add(new DueData.Bill(d.term, d.target, d.target, true));
        if (d.inDebt) d.inDebt = false;
        // top payer of this bill (only worth naming when more than one person chipped in)
        String top = null;
        long best = 0;
        int chipped = 0;
        for (var p : d.payers.values()) {
            if (p.bill > 0) chipped++;
            if (p.bill > best) { best = p.bill; top = p.name; }
        }
        for (var p : d.payers.values()) p.bill = 0;
        String sub = "Bill #" + d.term + " is settled" + (d.carried > 0 ? " (+" + d.carried + " carried over)" : "");
        if (top != null && chipped > 1) sub = "Bill #" + d.term + " settled! Top payer: " + top + " (" + best + ")";
        DueNet.popupAll(s, 4, "PAID!", sub, d.target);
        nextTerm(s, d, 0);
    }

    private static void miss(MinecraftServer s, DueData d) {
        if (d.restart.recovery) d.restart.streak=0;
        int shortfall = Math.max(0, d.target - d.paid);
        d.history.add(new DueData.Bill(d.term, d.target, d.paid, false));
        int extra = 0;
        switch (d.punishment) {
            case GAME_OVER -> { gameOver(s, d); return; }
            case STRIKES -> {
                d.strikes++;
                if (d.strikes >= d.maxStrikes) { gameOver(s, d); return; }
                extra = shortfall;
                DueNet.popupAll(s, 5, "OVERDUE!", "Strike " + d.strikes + " of " + d.maxStrikes + ". " + shortfall + " rolls into the next bill", shortfall);
            }
            case DEBT -> {
                extra = (int) Math.ceil(shortfall * 1.5);
                d.inDebt = true;
                DueNet.popupAll(s, 5, "OVERDUE!", "Debt + interest: " + extra + " added. You feel weak...", extra);
            }
            case NONE -> DueNet.popupAll(s, 5, "OVERDUE!", "You missed bill #" + d.term + ". The next one is bigger.", shortfall);
        }
        d.paid = 0;
        d.carried = 0;
        nextTerm(s, d, extra);
    }

    private static void gameOver(MinecraftServer s, DueData d) {
        d.gameOver = true;
        d.restart.lose(d);
        d.setDirty();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) enterSpectator(p);
        DueNet.popupAll(s, 7, "GAME OVER", "The bill collectors came for bill #" + d.term + ". Total paid: " + d.totalPaid, 0);
        DueNet.syncAll(s);
    }

    private static final String PREVIOUS_MODE = "duedate:previous_mode";

    private static void enterSpectator(ServerPlayer p) {
        if (p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) return;
        p.getPersistentData().putInt(PREVIOUS_MODE, p.gameMode.getGameModeForPlayer().getId());
        p.setGameMode(GameType.SPECTATOR);
    }

    private static void restoreMode(ServerPlayer p) {
        var tag = p.getPersistentData();
        if (!tag.contains(PREVIOUS_MODE)) return;
        if (p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) p.setGameMode(GameType.byId(tag.getInt(PREVIOUS_MODE)));
        tag.remove(PREVIOUS_MODE);
    }

    public static void restorePlayers(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) restoreMode(p);
    }

    public static void onJoin(ServerPlayer p) {
        DueData d = DueData.get(p.server);
        d.restart.collect(p);
        if (d.started && !d.gameOver) p.getPersistentData().putBoolean("duedate:participant",true);
        if (d.gameOver && p.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) enterSpectator(p);
        if (!d.gameOver) restoreMode(p);
        DueNet.sync(p);
    }

    /** Ops, or the host of a single-player / LAN world, can change rules. */
    public static boolean canManage(ServerPlayer p) {
        return p.hasPermissions(2) || p.server.isSingleplayerOwner(p.getGameProfile());
    }

    private DueLogic() {}
}

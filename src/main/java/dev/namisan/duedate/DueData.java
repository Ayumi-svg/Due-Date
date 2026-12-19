package dev.namisan.duedate;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** Everything Due Date remembers for a world: the rules you picked and how you're doing. */
public class DueData extends SavedData {
    public enum Punishment {
        GAME_OVER("Game Over", "Miss once and everyone becomes a spectator. Hardcore."),
        STRIKES("Strikes", "Each miss is a strike. Run out of strikes: game over."),
        DEBT("Debt", "The shortfall + 50% interest rolls over, and you're weakened until it's paid."),
        NONE("Just tracking", "No punishment. Bills still grow.");
        public final String label, help;
        Punishment(String l, String h) { label = l; help = h; }
    }

    public record Preset(String name, int firstGoal, int growth, int days, Punishment punishment, int strikes) {}
    public static final Preset[] PRESETS = {
            new Preset("Cozy", 150, 15, 10, Punishment.DEBT, 3),
            new Preset("Normal", 300, 25, 7, Punishment.STRIKES, 3),
            new Preset("Hardcore", 500, 35, 5, Punishment.GAME_OVER, 1),
    };
    public static final int[] MILESTONES = {1000, 5000, 20000, 50000, 100000, 250000, 500000, 1000000};
    public record Bill(int term, int target, int paid, boolean met) {}

    public final Restart restart = new Restart();
    // rules
    public int firstGoal = 300, growth = 25, days = 7, maxStrikes = 3;
    public Punishment punishment = Punishment.STRIKES;
    // progress
    public boolean started, gameOver;
    public int term, target, paid, strikes, carried;
    public long termStart, deadline;
    public long totalPaid;
    public int warned;      // bit flags of warnings already shown this term
    public int milestone;   // milestones reached
    public boolean inDebt;
    public final List<Bill> history = new ArrayList<>();

    public static DueData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(DueData::new, DueData::load, null), "duedate");
    }

    /** Target for term n (1-based) from the rules, rounded to a tidy number. */
    public static final int MAX_BILL = 1_000_000_000;

    public int baseTarget(int n) {
        double v = firstGoal * Math.pow(1 + growth / 100.0, Math.max(0, n - 1));
        if (!(v < MAX_BILL)) return MAX_BILL; // also catches overflow / infinity
        int step = v < 1000 ? 10 : v < 10000 ? 50 : 100;
        return (int) Math.min(MAX_BILL, Math.max(step, Math.round(v / step) * step));
    }

    /** Bills paid on time in the current run. */
    public int billsPaid() {
        int n = 0;
        for (Bill b : history) if (b.met()) n++;
        return n;
    }

    /** Who paid what: this run, all time, and toward the current bill. */
    public static final class Payer {
        public String name;
        public long run, allTime, bill;
        Payer(String n) { name = n; }
    }
    public final java.util.Map<java.util.UUID, Payer> payers = new java.util.LinkedHashMap<>();

    public void credit(java.util.UUID id, String name, int amount) {
        if (id == null) return;
        Payer p = payers.computeIfAbsent(id, k -> new Payer(name));
        p.name = name;
        p.run += amount;
        p.allTime += amount;
        p.bill += amount;
        setDirty();
    }

    // best run ever in this world (kept across game overs and resets)
    public int bestBills;
    public long bestTotal;
    public boolean recordAnnounced;

    /** Presets match the shop economy: with Bento's default x3 prices, Normal starts at 900. */
    public void applyPreset(Preset p) {
        double scale = dev.namisan.duedate.compat.BentoCompat.priceScale();
        firstGoal = (int) Math.max(10, Math.round(p.firstGoal() * scale / 10.0) * 10);
        growth = p.growth(); days = p.days(); punishment = p.punishment(); maxStrikes = p.strikes();
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
        t.putInt("FirstGoal", firstGoal); t.putInt("Growth", growth); t.putInt("Days", days); t.putInt("MaxStrikes", maxStrikes);
        t.putString("Punishment", punishment.name());
        t.putBoolean("Started", started); t.putBoolean("GameOver", gameOver);
        t.putInt("Term", term); t.putInt("Target", target); t.putInt("Paid", paid); t.putInt("Strikes", strikes); t.putInt("Carried", carried);
        t.putLong("TermStart", termStart); t.putLong("Deadline", deadline); t.putLong("TotalPaid", totalPaid);
        t.putInt("BestBills", bestBills); t.putLong("BestTotal", bestTotal); t.putBoolean("RecordAnnounced", recordAnnounced);
        t.putInt("Warned", warned); t.putInt("Milestone", milestone); t.putBoolean("InDebt", inDebt);
        ListTag pl = new ListTag();
        for (var e : payers.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Id", e.getKey()); c.putString("Name", e.getValue().name);
            c.putLong("Run", e.getValue().run); c.putLong("All", e.getValue().allTime); c.putLong("Bill", e.getValue().bill);
            pl.add(c);
        }
        t.put("Payers", pl);
        ListTag h = new ListTag();
        for (Bill b : history) {
            CompoundTag c = new CompoundTag();
            c.putInt("Term", b.term()); c.putInt("Target", b.target()); c.putInt("Paid", b.paid()); c.putBoolean("Met", b.met());
            h.add(c);
        }
        t.put("History", h);
        restart.write(t);
        ListTag losses = new ListTag();
        for (String entry:restart.records) losses.add(net.minecraft.nbt.StringTag.valueOf(entry));
        t.put("Bankruptcies",losses);
        return t;
    }

    public static DueData load(CompoundTag t, HolderLookup.Provider reg) {
        DueData d = new DueData();
        d.firstGoal = t.getInt("FirstGoal"); d.growth = t.getInt("Growth"); d.days = t.getInt("Days"); d.maxStrikes = t.getInt("MaxStrikes");
        try { d.punishment = Punishment.valueOf(t.getString("Punishment")); } catch (Exception e) { d.punishment = Punishment.STRIKES; }
        d.started = t.getBoolean("Started"); d.gameOver = t.getBoolean("GameOver");
        d.term = t.getInt("Term"); d.target = t.getInt("Target"); d.paid = t.getInt("Paid"); d.strikes = t.getInt("Strikes"); d.carried = t.getInt("Carried");
        d.termStart = t.getLong("TermStart"); d.deadline = t.getLong("Deadline"); d.totalPaid = t.getLong("TotalPaid");
        d.bestBills = t.getInt("BestBills"); d.bestTotal = t.getLong("BestTotal"); d.recordAnnounced = t.getBoolean("RecordAnnounced");
        d.warned = t.getInt("Warned"); d.milestone = t.getInt("Milestone"); d.inDebt = t.getBoolean("InDebt");
        for (Tag x : t.getList("Payers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            Payer p = new Payer(c.getString("Name"));
            p.run = c.getLong("Run"); p.allTime = c.getLong("All"); p.bill = c.getLong("Bill");
            d.payers.put(c.getUUID("Id"), p);
        }
        for (Tag x : t.getList("History", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            d.history.add(new Bill(c.getInt("Term"), c.getInt("Target"), c.getInt("Paid"), c.getBoolean("Met")));
        }
        if (d.firstGoal <= 0) d.firstGoal = 300;
        if (d.days <= 0) d.days = 7;
        d.restart.read(t);
        for (var row:t.getList("Bankruptcies",Tag.TAG_STRING)) d.restart.records.add(row.getAsString());
        return d;
    }
}

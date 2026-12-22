package dev.namisan.duedate.net;

import dev.namisan.duedate.DueData;
import dev.namisan.duedate.DueLogic;
import dev.namisan.duedate.DueDate;
import dev.namisan.duedate.compat.BentoCompat;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLEnvironment;

public final class DueNet {
    public record State(CompoundTag data, boolean open) {}

    /** level: 0 new bill, 1-3 warnings (amber, orange, red), 4 paid, 5 overdue, 6 milestone, 7 game over */
    public record Popup(int level, String title, String sub, int amount) {}

    public record Action(int action, int arg) {}

    public static final int PAY = 0, PAY_TILL = 1, PRESET = 2, SET = 3, START = 4, RESET = 5, OPEN = 6, REFRESH = 7;
    /** SET fields: arg = field * 1000 + (delta + 500) */
    public static final int F_GOAL = 0, F_GROWTH = 1, F_DAYS = 2, F_PUNISH = 3, F_STRIKES = 4;

    public static final net.minecraftforge.network.simple.SimpleChannel CHANNEL =
        net.minecraftforge.network.NetworkRegistry.newSimpleChannel(DueDate.id("main"),()->"1","1"::equals,"1"::equals);
    static void send(ServerPlayer p,Object msg){
        CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->p),msg);
    }
    public static void register(){
        CHANNEL.messageBuilder(State.class,0,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeNbt(m.data);b.writeBoolean(m.open);})
            .decoder(b->new State(b.readNbt(),b.readBoolean()))
            .consumerMainThread((m,c)->onState(m,c.get())).add();
        CHANNEL.messageBuilder(Popup.class,1,net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{b.writeVarInt(m.level);b.writeUtf(m.title,64);b.writeUtf(m.sub,160);b.writeVarInt(m.amount);})
            .decoder(b->new Popup(b.readVarInt(),b.readUtf(64),b.readUtf(160),b.readVarInt()))
            .consumerMainThread((m,c)->onPopup(m,c.get())).add();
        CHANNEL.messageBuilder(Action.class,2,net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{b.writeVarInt(m.action);b.writeInt(m.arg);})
            .decoder(b->new Action(b.readVarInt(),b.readInt()))
            .consumerMainThread((m,c)->onAction(m,c.get())).add();
    }
    private static void onState(State s, net.minecraftforge.network.NetworkEvent.Context ctx) {
        if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> dev.namisan.duedate.client.DueClientState.receive(s.data(), s.open()));
    }

    private static void onPopup(Popup p, net.minecraftforge.network.NetworkEvent.Context ctx) {
        if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> dev.namisan.duedate.client.ui.Popups.show(p.level(), p.title(), p.sub()));
    }

    private static void onAction(Action a, net.minecraftforge.network.NetworkEvent.Context ctx) {
        ctx.enqueueWork(() -> {
            ServerPlayer p=ctx.getSender(); if(p==null)return;
            MinecraftServer s = p.server;
            DueData d = DueData.get(s);
            boolean manage = DueLogic.canManage(p);
            boolean editable = manage && !d.gameOver && (!d.started || d.restart.mode!=dev.namisan.duedate.Restart.FOREVER);
            switch (a.action()) {
                case 8 -> { if (manage) d.restart.configure(d,a.arg()); }
                case PAY -> DueLogic.payFromInventory(p, a.arg() < 0 ? Integer.MAX_VALUE : a.arg());
                case PAY_TILL -> { int n = BentoCompat.takeTill(p); if (n > 0) DueLogic.pay(s, n, p.getGameProfile().getName(), p.getUUID()); }
                case PRESET -> { if (editable && a.arg() >= 0 && a.arg() < DueData.PRESETS.length) d.applyPreset(DueData.PRESETS[a.arg()]); }
                case SET -> { if (editable) set(d, a.arg() / 1000, a.arg() % 1000 - 500); }
                case START -> { if (manage && !d.restart.locked && (!d.started || d.gameOver)
                        && a.arg()==approval(d)) DueLogic.start(s); }
                case RESET -> { if (editable && d.started && !d.restart.recovery && (d.restart.flags==0 || d.restart.streak>=3)) { d.started = false; d.gameOver = false; d.inDebt = false; d.setDirty();
                    DueLogic.restorePlayers(s); } }
                default -> {}
            }
            sync(p, a.action() == OPEN);
            if (a.action() != OPEN && a.action() != REFRESH) syncAll(s);
        });
    }

    private static void set(DueData d, int field, int delta) {
        switch (field) {
            case F_GOAL -> d.firstGoal = Math.max(10, Math.min(1_000_000, d.firstGoal + delta));
            case F_GROWTH -> d.growth = Math.max(0, Math.min(300, d.growth + delta));
            case F_DAYS -> d.days = Math.max(1, Math.min(60, d.days + delta));
            case F_PUNISH -> d.punishment = DueData.Punishment.values()[Math.floorMod(d.punishment.ordinal() + delta, DueData.Punishment.values().length)];
            case F_STRIKES -> d.maxStrikes = Math.max(1, Math.min(10, d.maxStrikes + delta));
            default -> {}
        }
        d.setDirty();
    }

    public static int approval(DueData d) {
        return java.util.Objects.hash(d.restart.mode,d.restart.flags,d.restart.failures,d.gameOver,d.firstGoal,d.days,d.growth,d.punishment.ordinal(),d.maxStrikes);
    }
    public static CompoundTag snapshot(ServerPlayer p) {
        MinecraftServer s = p.server;
        DueData d = DueData.get(s);
        CompoundTag t = new CompoundTag();
        d.restart.write(t);
        var losses=new net.minecraft.nbt.ListTag();
        var records=d.restart.records;
        for (int i=records.size()-1;i>=Math.max(0,records.size()-8);i--)
            losses.add(net.minecraft.nbt.StringTag.valueOf(records.get(i)));
        t.put("Losses",losses);
        t.putInt("Approval",approval(d));
        t.putBoolean("BentoInstalled",BentoCompat.present());
        t.putBoolean("Started", d.started);
        t.putBoolean("GameOver", d.gameOver);
        t.putInt("Term", d.term);
        t.putInt("Target", d.target);
        t.putInt("Paid", d.paid);
        t.putLong("Left", Math.max(0, d.deadline - DueLogic.now(s)));
        t.putLong("Length", Math.max(1, d.deadline - d.termStart));
        t.putLong("Total", d.totalPaid);
        t.putInt("Strikes", d.strikes);
        t.putInt("MaxStrikes", d.maxStrikes);
        t.putString("Punishment", d.punishment.name());
        t.putInt("FirstGoal", d.firstGoal);
        t.putInt("Growth", d.growth);
        t.putInt("Days", d.days);
        t.putBoolean("InDebt", d.inDebt);
        t.putInt("NextMilestone", d.milestone < DueData.MILESTONES.length ? DueData.MILESTONES[d.milestone] : -1);
        t.putInt("Milestones", d.milestone);
        t.putInt("BillsPaid", d.billsPaid());
        t.putInt("BestBills", d.bestBills);
        t.putLong("BestTotal", d.bestTotal);
        t.putBoolean("Manage", DueLogic.canManage(p));
        t.putInt("ShopTill", BentoCompat.tillNear(p));
        int inv = 0;
        for (var st : p.getInventory().items) {
            if (st.is(net.minecraft.world.item.Items.EMERALD)) inv += st.getCount();
            else if (st.is(net.minecraft.world.item.Items.EMERALD_BLOCK)) inv += st.getCount() * 9;
        }
        t.putInt("Wallet", inv);
        int[] preview = new int[5];
        for (int i = 0; i < 5; i++) preview[i] = d.baseTarget(i + 1);
        t.putIntArray("Preview", preview);
        ListTag h = new ListTag();
        for (int i = Math.max(0, d.history.size() - 8); i < d.history.size(); i++) {
            var b = d.history.get(i);
            CompoundTag c = new CompoundTag();
            c.putInt("Term", b.term()); c.putInt("Target", b.target()); c.putInt("Paid", b.paid()); c.putBoolean("Met", b.met());
            h.add(c);
        }
        t.put("History", h);
        ListTag board = new ListTag();
        d.payers.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().run, a.getValue().run) != 0 ? Long.compare(b.getValue().run, a.getValue().run)
                        : Long.compare(b.getValue().allTime, a.getValue().allTime))
                .limit(6)
                .forEach(e -> {
                    CompoundTag c = new CompoundTag();
                    c.putString("Name", e.getValue().name);
                    c.putLong("Run", e.getValue().run);
                    c.putLong("All", e.getValue().allTime);
                    c.putBoolean("Me", e.getKey().equals(p.getUUID()));
                    c.putBoolean("Online", s.getPlayerList().getPlayer(e.getKey()) != null);
                    board.add(c);
                });
        t.put("Board", board);
        return t;
    }

    public static void sync(ServerPlayer p) { sync(p, false); }

    public static void sync(ServerPlayer p, boolean open) {
        if (p.connection == null) return;
        send(p, new State(snapshot(p), open));
    }

    public static void syncAll(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) sync(p);
    }

    public static void popupAll(MinecraftServer s, int level, String title, String sub, int amount) {
        Popup pop = new Popup(level, title, sub, amount);
        for (ServerPlayer p : s.getPlayerList().getPlayers())
            if (p.connection != null) send(p, pop);
        DueDate.LOG.info("[Due Date] {} - {}", title, sub);
    }

    private DueNet() {}
}

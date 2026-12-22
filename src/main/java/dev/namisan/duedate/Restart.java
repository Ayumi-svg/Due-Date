package dev.namisan.duedate;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;
import dev.namisan.duedate.net.DueNet;

/** World rules. Rules are frozen at loss until the host accepts the settlement. */
public final class Restart {
    public static final int DEBT=1, POCKETS=2, TILLS=4, STAFF=8, SALES=16;
    public static final int FOREVER=3, CUSTOM=4;
    public static final String[] NAMES={"Forgiving","Standard","Ruthless","No restarts","Custom"};
    public static final String[] LABELS={"Carry 50%","Emeralds","Half tills","Staff quit","Sales 20%"};
    public int risk, mode, flags, failures, lastBill, lastGap, tillEpoch, staffEpoch, walletEpoch, streak, remainder;
    public boolean locked, recovery;
    public final java.util.ArrayList<String> records = new java.util.ArrayList<>();

    public boolean enabled(int flag) { return (flags & flag)!=0; }
    public void configure(DueData d,int code) {
        if (d.gameOver || locked || recovery) return;
        if (d.started && (mode==FOREVER || code==FOREVER)) return;
        if (code>=0 && code<NAMES.length) {
            mode=code;
            if (mode!=CUSTOM) flags=switch(mode){case 1 -> DEBT; case 2 -> 31; default -> 0;};
        } else if (mode==CUSTOM && code>=10 && code<15) flags ^= 1<<(code-10);
        d.setDirty();
    }
    public void lose(DueData d) {
        if (mode==2 && recovery) risk=Math.min(5,risk+1);
        failures++;
        lastBill=d.term;
        lastGap=Math.max(0,d.target-d.paid);
        records.add("#"+failures+"   Bill "+lastBill+"   Unpaid "+lastGap);
        locked=mode==FOREVER;
        recovery=false;
        streak=0;
        d.setDirty();
    }
    public int rate() { return mode==2 ? 50+5*risk : 50; }
    public int carry() { return enabled(DEBT) ? (int)((lastGap*(long)rate()+99)/100) : 0; }
    public int settle(MinecraftServer s,DueData d) {
        if (!d.gameOver || locked) return 0;
        if (enabled(POCKETS)) walletEpoch++;
        if (enabled(TILLS) && dev.namisan.duedate.compat.BentoCompat.present()) tillEpoch++;
        if (enabled(STAFF) && dev.namisan.duedate.compat.BentoCompat.present()) staffEpoch++;
        for (var p:s.getPlayerList().getPlayers()) collect(p);
        recovery=flags!=0;
        streak=remainder=0;
        return carry();
    }
    public void collect(ServerPlayer p) {
        var data=p.getPersistentData();
        String key="duedate:wallet_epoch";
        if (walletEpoch<=data.getInt(key)) return;
        data.putInt(key,walletEpoch);
        if (!data.getBoolean("duedate:participant") && !data.contains("duedate:previous_mode")) return;
        var inv=p.getInventory();
        for (int i=0;i<inv.getContainerSize();i++) {
            var stack=inv.getItem(i);
            if (stack.is(Items.EMERALD) || stack.is(Items.EMERALD_BLOCK)) inv.removeItemNoUpdate(i);
        }
        inv.setChanged();
        p.displayClientMessage(Component.literal("Bankruptcy collected your carried emeralds and emerald blocks."),false);
    }
    public void paid(MinecraftServer s) {
        if (recovery && ++streak>=3) {
            recovery=false;
            risk=remainder=0;
            DueNet.popupAll(s,4,"GOOD STANDING","Three bills on time. Recovery complete!",0);
        }
    }
    public void write(CompoundTag t) {
        t.putInt("Risk",risk); t.putInt("Carry",carry());
        t.putInt("RestartMode",mode); t.putInt("Penalties",flags);
        t.putInt("Failures",failures); t.putInt("LastBill",lastBill); t.putInt("LastGap",lastGap);
        t.putBoolean("Permanent",locked); t.putBoolean("Recovery",recovery);
        t.putInt("Streak",streak); t.putInt("WalletEpoch",walletEpoch);
        t.putInt("TillEpoch",tillEpoch); t.putInt("StaffEpoch",staffEpoch);
        t.putInt("Remainder",remainder);
    }
    public void read(CompoundTag t) {
        risk=net.minecraft.util.Mth.clamp(t.getInt("Risk"),0,5);
        mode=net.minecraft.util.Mth.clamp(t.getInt("RestartMode"),0,CUSTOM); flags=t.getInt("Penalties")&31;
        failures=t.getInt("Failures"); lastBill=t.getInt("LastBill"); lastGap=t.getInt("LastGap");
        locked=t.getBoolean("Permanent"); recovery=t.getBoolean("Recovery");
        streak=t.getInt("Streak"); walletEpoch=t.getInt("WalletEpoch");
        tillEpoch=t.getInt("TillEpoch"); staffEpoch=t.getInt("StaffEpoch"); remainder=t.getInt("Remainder");
    }
}

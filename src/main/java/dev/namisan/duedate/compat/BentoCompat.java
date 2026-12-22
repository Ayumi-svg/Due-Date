package dev.namisan.duedate.compat;

import dev.namisan.bento.block.RegisterBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

/** Optional Bento hookup. Only ever touched after checking Bento is installed. */
public final class BentoCompat {
    public static boolean present() { return ModList.get().isLoaded("bento"); }

    /** Bento's price multiplier (1.0 without Bento), so bills match the shop economy. */
    public static double priceScale() {
        if (!present()) return 1.0;
        return Impl.scale();
    }

    /** Till of the nearest shop the player can run (within 10 blocks), or -1 if none. */
    public static int tillNear(ServerPlayer p) {
        if (!present()) return -1;
        return Impl.till(p);
    }

    /** Takes the whole till of the nearest usable shop. */
    public static int takeTill(ServerPlayer p) {
        if (!present()) return 0;
        var bill = dev.namisan.duedate.DueData.get(p.server);
        if (!bill.started || bill.gameOver) return 0;
        return Impl.take(p);
    }

    public static void install() {
        if (present()) Impl.install();
    }
    private static final class Impl {
        static void install() { RegisterBlockEntity.economy=Impl::sale; }
        static int sale(RegisterBlockEntity r,int amount) {
            if (!(r.getLevel() instanceof net.minecraft.server.level.ServerLevel sl)) return 0;
            var s=sl.getServer();
            var d=dev.namisan.duedate.DueData.get(s);
            var rules=d.restart;
            if (r.seizureEpoch < rules.tillEpoch) {
                int lost=r.till;
                r.till >>= Math.min(31,rules.tillEpoch-r.seizureEpoch);
                r.seizureEpoch=rules.tillEpoch;
                if (lost>r.till) r.addEvent("Bankruptcy took "+(lost-r.till)+" emeralds.");
                r.setChanged();
            }
            if (r.resignationEpoch < rules.staffEpoch) {
                r.resignationEpoch=rules.staffEpoch;
                r.resignAll(sl);
            }
            if (amount<=0 || !d.started || d.gameOver || !rules.recovery || !rules.enabled(dev.namisan.duedate.Restart.SALES)) return 0;
            long gross=(long)amount+rules.remainder;
            int cut=(int)(gross/5);
            rules.remainder=(int)(gross%5);
            d.setDirty();
            if (cut>0) dev.namisan.duedate.DueLogic.pay(s,cut,r.displayName());
            return cut;
        }
        static RegisterBlockEntity find(ServerPlayer p) {
            RegisterBlockEntity r = RegisterBlockEntity.nearest(p.level(), p.blockPosition(), 10);
            if (r!=null) r.reconcile();
            return r != null && r.canUse(p) ? r : null;
        }
        static double scale() { return dev.namisan.bento.BentoConfig.mult(); }
        static int till(ServerPlayer p) { RegisterBlockEntity r = find(p); return r == null ? -1 : r.till; }
        static int take(ServerPlayer p) {
            RegisterBlockEntity r = find(p);
            if (r == null || r.till <= 0) return 0;
            int n = r.till;
            r.till = 0;
            r.addEvent(p.getGameProfile().getName() + " paid the bill with " + n + " emeralds from the till.");
            r.setChanged();
            return n;
        }
    }

    private BentoCompat() {}
}

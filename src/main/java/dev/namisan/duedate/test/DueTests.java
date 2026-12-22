package dev.namisan.duedate.test;

import dev.namisan.duedate.Restart;
import dev.namisan.duedate.DueData;
import dev.namisan.duedate.DueDate;
import dev.namisan.duedate.DueLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Due Date state is world-wide, so every test gets its own batch (they run one after another). */
@GameTestHolder(DueDate.MODID)
@PrefixGameTestTemplate(false)
public class DueTests {
    // Forge installs network handlers when a player joins. The vanilla test helper
    // passes a connection without a channel, which fails during the Forge handshake.
    private static net.minecraft.server.level.ServerPlayer connectedPlayer(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var profile=new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"test-mock-player");
        var player=new net.minecraft.server.level.ServerPlayer(server,h.getLevel(),profile);
        var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection,player);
        return player;
    }

    private static DueData fresh(GameTestHelper h, DueData.Preset preset) {
        MinecraftServer s = h.getLevel().getServer();
        DueData d = DueData.get(s);
        d.started = false; d.gameOver = false; d.inDebt = false;
        d.restart.locked=false;
        d.restart.recovery=false; d.restart.risk=0;
        d.restart.configure(d,0);
        d.applyPreset(preset);
        DueLogic.start(s);
        return d;
    }

    private static void skipPastDeadline(GameTestHelper h, DueData d) {
        h.getLevel().setDayTime(d.deadline + 10);
        DueLogic.tick(h.getLevel().getServer());
    }

    @GameTest(template = "floor", batch = "dd_pay", timeoutTicks = 40)
    public static void payingSettlesTheBillAndCarriesOver(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[1]);
        int first = d.target;
        double scale = dev.namisan.duedate.compat.BentoCompat.priceScale();
        h.assertTrue(first == (int) Math.round(300 * scale / 10.0) * 10, "Normal's first bill should be 300 x Bento's price scale, got " + first);
        var p = connectedPlayer(h);
        p.getInventory().add(new ItemStack(Items.EMERALD, first - 300 + 64));
        p.getInventory().add(new ItemStack(Items.EMERALD_BLOCK, 32)); // 288
        int paid = DueLogic.payFromInventory(p, Integer.MAX_VALUE);
        h.assertTrue(paid == first + 52, "should pay everything carried, paid " + paid);
        h.assertTrue(d.term == 2, "bill 1 should be settled");
        h.assertTrue(d.paid == 52 && d.target == d.baseTarget(2), "52 should carry into bill 2, got " + d.paid + "/" + d.target);
        h.assertTrue(d.history.get(0).met(), "history should show bill 1 paid");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_partial", timeoutTicks = 40)
    public static void partialPaymentWithBlocksGivesChange(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[1]);
        var p = connectedPlayer(h);
        p.getInventory().add(new ItemStack(Items.EMERALD_BLOCK, 1));
        int paid = DueLogic.payFromInventory(p, 4);
        h.assertTrue(paid == 4 && d.paid == 4, "should pay exactly 4");
        int left = 0;
        for (var st : p.getInventory().items) if (st.is(Items.EMERALD)) left += st.getCount();
        h.assertTrue(left == 5, "should get 5 emeralds change, got " + left);
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_strikes", timeoutTicks = 40)
    public static void missingGivesStrikesThenGameOver(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[1]);
        int first = d.target;
        DueLogic.pay(h.getLevel().getServer(), 100, "test");
        skipPastDeadline(h, d);
        h.assertTrue(d.strikes == 1 && d.term == 2, "one strike, onto bill 2");
        h.assertTrue(d.target == d.baseTarget(2) + first - 100, "shortfall should roll over, target " + d.target);
        skipPastDeadline(h, d);
        skipPastDeadline(h, d);
        h.assertTrue(d.gameOver, "third strike is game over");
        var p = connectedPlayer(h);
        DueLogic.onJoin(p);
        h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR, "players joining a lost world are spectators");
        d.gameOver = false; d.started = false;
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_hardcore", timeoutTicks = 40)
    public static void hardcoreEndsOnFirstMiss(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[2]);
        skipPastDeadline(h, d);
        h.assertTrue(d.gameOver, "hardcore: one miss ends it");
        d.gameOver = false; d.started = false;
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_debt", timeoutTicks = 40)
    public static void debtAddsInterestUntilPaid(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[0]);
        skipPastDeadline(h, d);
        h.assertTrue(d.inDebt, "should be in debt");
        int expect = (int) Math.ceil(d.firstGoal * 1.5);
        h.assertTrue(d.target == d.baseTarget(2) + expect, "shortfall + 50% should be added, target " + d.target);
        DueLogic.pay(h.getLevel().getServer(), d.target, "test");
        h.assertTrue(!d.inDebt && d.term == 3, "paying clears the debt");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_warn", timeoutTicks = 40)
    public static void warningsFireInOrder(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[1]); // 7 days
        var s = h.getLevel().getServer();
        h.getLevel().setDayTime(d.deadline - 3 * DueLogic.DAY - 5);
        DueLogic.tick(s);
        h.assertTrue(d.warned == 0, "no warning before 3 days left");
        h.getLevel().setDayTime(d.deadline - 3 * DueLogic.DAY + 1);
        h.getLevel().setDayTime(d.deadline - 2 * DueLogic.DAY + 100);
        DueLogic.tick(s);
        h.assertTrue((d.warned & 2) != 0 && (d.warned & 1) != 0, "2-day warning (and skipped 3-day) should be marked");
        h.getLevel().setDayTime(d.deadline - 1500);
        DueLogic.tick(s);
        h.assertTrue(d.warned == 15, "all warnings marked by the final hours, got " + d.warned);
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_milestone", timeoutTicks = 40)
    public static void milestonesAndBillsKeepGrowing(GameTestHelper h) {
        DueData d = fresh(h, DueData.PRESETS[1]);
        var s = h.getLevel().getServer();
        while (d.totalPaid < 20000) DueLogic.pay(s, d.target - d.paid, "test");
        h.assertTrue(d.totalPaid > 20000 && d.milestone >= 3, "20,000 milestone reached, total " + d.totalPaid);
        h.assertTrue(d.baseTarget(d.term + 1) > d.baseTarget(d.term), "bills keep growing");
        org.slf4j.LoggerFactory.getLogger("duedate-test").info("20,000 total reached on bill {}", d.term - 1);
        org.slf4j.LoggerFactory.getLogger("duedate-test").info("Normal bills: {} {} {} {} {} {} {} {} {} {}", d.baseTarget(1), d.baseTarget(2), d.baseTarget(3),
                d.baseTarget(4), d.baseTarget(5), d.baseTarget(6), d.baseTarget(7), d.baseTarget(8), d.baseTarget(9), d.baseTarget(10));
        org.slf4j.LoggerFactory.getLogger("duedate-test").info("Normal bills 11-16: {} {} {} {} {} {}", d.baseTarget(11), d.baseTarget(12), d.baseTarget(13), d.baseTarget(14), d.baseTarget(15), d.baseTarget(16));
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_bento", timeoutTicks = 40)
    public static void payFromBentoTill(GameTestHelper h) {
        if (!dev.namisan.duedate.compat.BentoCompat.present()) { h.succeed(); return; }
        DueData d = fresh(h, DueData.PRESETS[1]);
        BlockPos rp = new BlockPos(8, 2, 8);
        h.setBlock(rp, dev.namisan.bento.BentoRegistry.REGISTER.get().defaultBlockState());
        var reg = (dev.namisan.bento.block.RegisterBlockEntity) h.getBlockEntity(rp);
        reg.bonus(120); // Credit through the normal earnings path after any historical settlements.
        var p = connectedPlayer(h);
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(8, 2, 6)));
        h.assertTrue(dev.namisan.duedate.compat.BentoCompat.tillNear(p) == 120, "should see the till");
        d.gameOver = true;
        h.assertTrue(dev.namisan.duedate.compat.BentoCompat.takeTill(p) == 0 && reg.till == 120, "closed bill must preserve till");
        d.gameOver = false;
        d.started = false;
        h.assertTrue(dev.namisan.duedate.compat.BentoCompat.takeTill(p) == 0 && reg.till == 120, "inactive bill must preserve till");
        d.started = true;
        int n = dev.namisan.duedate.compat.BentoCompat.takeTill(p);
        DueLogic.pay(h.getLevel().getServer(), n, "shop");
        h.assertTrue(reg.till == 0 && d.paid == 120, "till should move into the bill");
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_record", timeoutTicks = 40)
    public static void bestRunSurvivesGameOverAndHugeBillsAreCapped(GameTestHelper h) {
        var s = h.getLevel().getServer();
        DueData d = fresh(h, DueData.PRESETS[2]);
        d.bestBills = 0; d.bestTotal = 0;
        for (int i = 0; i < 3; i++) DueLogic.pay(s, d.target - d.paid, "test");
        h.assertTrue(d.bestBills == 3, "record should track 3 bills, got " + d.bestBills);
        skipPastDeadline(h, d);
        h.assertTrue(d.gameOver, "hardcore miss ends the run");
        long best = d.bestTotal;
        DueLogic.start(s);
        h.assertTrue(d.bestBills == 3 && d.bestTotal == best && d.billsPaid() == 0, "best run kept after restarting");
        for (int i = 0; i < 4; i++) DueLogic.pay(s, d.target - d.paid, "test");
        h.assertTrue(d.bestBills == 4 && d.recordAnnounced, "new record after 4 bills");
        h.assertTrue(d.baseTarget(500) == DueData.MAX_BILL && d.baseTarget(90) > 0, "huge bills are capped, never negative");
        d.started = false;
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_board", timeoutTicks = 40)
    public static void whoPaidMost(GameTestHelper h) {
        var s = h.getLevel().getServer();
        DueData d = fresh(h, DueData.PRESETS[1]);
        d.payers.clear();
        java.util.UUID nami = java.util.UUID.randomUUID(), bf = java.util.UUID.randomUUID();
        DueLogic.pay(s, 120, "Nami", nami);
        DueLogic.pay(s, d.target - 120, "Boyfriend", bf);   // settles bill 1
        h.assertTrue(d.term == 2, "bill 1 settled");
        h.assertTrue(d.payers.get(bf).run == d.firstGoal - 120 && d.payers.get(nami).run == 120, "per-player totals");
        h.assertTrue(d.payers.get(bf).bill == 0, "per-bill tally resets after each bill");
        DueLogic.start(s);
        h.assertTrue(d.payers.get(nami).run == 0 && d.payers.get(nami).allTime == 120, "run resets, all-time stays");
        d.started = false;
        h.succeed();
    }

    @GameTest(template = "floor", batch = "dd_restart", timeoutTicks = 60)
    public static void restartRestoresAffectedPlayersOnly(GameTestHelper h) {
        var s = h.getLevel().getServer();
        DueData d = fresh(h, DueData.PRESETS[2]);
        var p = connectedPlayer(h);
        p.setGameMode(GameType.ADVENTURE);
        var observer = connectedPlayer(h);
        observer.setGameMode(GameType.SPECTATOR);
        skipPastDeadline(h, d);
        DueLogic.onJoin(p);
        DueLogic.onJoin(observer);
        h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.SPECTATOR, "missed bill must cause spectator mode");
        DueLogic.start(s);
        DueLogic.onJoin(p);
        DueLogic.onJoin(observer);
        h.assertTrue(p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE, "restart restores previous mode");
        h.assertTrue(observer.gameMode.getGameModeForPlayer() == GameType.SPECTATOR, "unrelated spectators stay spectators");
        h.succeed();
    }

    @GameTest(template="floor",batch="dd_edit_restart",timeoutTicks=40)
    public static void changeRestartDuringRun(GameTestHelper h) {
        var d=fresh(h,DueData.PRESETS[1]);
        long deadline=d.deadline;
        int target=d.target;
        d.paid=7;
        d.restart.configure(d,1);
        h.assertTrue(d.restart.mode==1 && d.restart.enabled(Restart.DEBT),"standard");
        d.restart.configure(d,Restart.FOREVER);
        h.assertTrue(d.restart.mode==1,"cannot enable permanent loss mid-run");
        d.restart.configure(d,Restart.CUSTOM);
        d.restart.configure(d,11);
        h.assertTrue(d.restart.enabled(Restart.POCKETS) && d.deadline==deadline && d.target==target && d.paid==7,"custom kept bill");
        d.restart.recovery=true;
        d.restart.configure(d,0);
        h.assertTrue(d.restart.mode==Restart.CUSTOM,"recovery protected");
        d.restart.recovery=false;
        d.gameOver=true;
        d.restart.configure(d,0);
        h.assertTrue(d.restart.mode==Restart.CUSTOM,"settlement protected");
        d.gameOver=false;
        h.succeed();
    }

    @GameTest(template="floor",batch="dd_permanent",timeoutTicks=60)
    public static void foreverSurvivesSave(GameTestHelper h) {
        var s=h.getLevel().getServer();
        var d=fresh(h,DueData.PRESETS[0]);
        d.started=false;
        d.restart.configure(d,3);
        DueLogic.start(s);
        skipPastDeadline(h,d);
        DueLogic.start(s);
        d.restart.configure(d,0);
        var reg=h.getLevel().registryAccess();
        var copy=DueData.load(d.save(new net.minecraft.nbt.CompoundTag()));
        h.assertTrue(copy.gameOver && copy.restart.locked && copy.restart.mode==3,"permanent lock");
        d.restart.locked=false; d.gameOver=false; d.started=false;
        h.succeed();
    }

    @GameTest(template="floor",batch="dd_bankruptcy",timeoutTicks=60)
    public static void bankruptcyAndRecovery(GameTestHelper h) {
        var s=h.getLevel().getServer();
        var d=fresh(h,DueData.PRESETS[2]);
        d.started=false;
        d.restart.configure(d,4);
        d.restart.configure(d,10);
        d.restart.configure(d,11);
        var p=connectedPlayer(h);
        DueLogic.start(s);
        int base=d.target;
        p.getInventory().add(new ItemStack(Items.EMERALD_BLOCK,2));
        p.getInventory().add(new ItemStack(Items.EMERALD,4));
        p.getInventory().add(new ItemStack(Items.DIAMOND,1));
        DueLogic.pay(s,base-101,"test");
        skipPastDeadline(h,d);
        DueLogic.start(s);
        h.assertTrue(d.target==base+51,"carry half of unpaid amount");
        h.assertTrue(p.getInventory().countItem(Items.EMERALD)==0 && p.getInventory().countItem(Items.EMERALD_BLOCK)==0 && p.getInventory().countItem(Items.DIAMOND)==1,"wallet seizure");
        for(int i=0;i<3;i++) DueLogic.pay(s,d.target,"test");
        h.assertTrue(!d.restart.recovery && d.restart.streak==3,"recovered");
        h.succeed();
    }

    @GameTest(template="floor",batch="dd_shops",timeoutTicks=60)
    public static void shopsAfterLoss(GameTestHelper h) {
        if (!dev.namisan.duedate.compat.BentoCompat.present()) { h.succeed();return; }
        ShopFixture.check(h);
    }

    // Keep optional entity classes out of the standalone test holder's verifier.
    private static final class ShopFixture {
        static void check(GameTestHelper h) {
            var s=h.getLevel().getServer();
            var d=fresh(h,DueData.PRESETS[2]);
            d.started=false;
            d.restart.configure(d,2);
            DueLogic.start(s);
            BlockPos pos=new BlockPos(8,2,8);
            h.setBlock(pos,dev.namisan.bento.BentoRegistry.REGISTER.get().defaultBlockState());
            var r=(dev.namisan.bento.block.RegisterBlockEntity)h.getBlockEntity(pos);
            r.reconcile();
            r.till=101; r.owed=8;
            var w=dev.namisan.bento.BentoRegistry.STAFF.get().create(h.getLevel());
            w.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(8,2,7)));
            h.getLevel().addFreshEntity(w);
            r.staff.add(w.getUUID());
            skipPastDeadline(h,d);
            DueLogic.start(s);
            r.reconcile(); r.reconcile();
            h.assertTrue(r.till==50 && r.owed==0 && r.staff.isEmpty() && w.isRemoved(),"once-only seizure and resignation");
            r.bonus(4); r.bonus(26);
            h.assertTrue(r.till==74 && d.paid==6,"20 percent must go to the bill");
            for(int i=0;i<3;i++) DueLogic.pay(s,d.target-d.paid,"test");
            r.bonus(30);
            h.assertTrue(r.till==104 && d.paid==0,"deductions stop");
            skipPastDeadline(h,d);
            DueLogic.start(s);
            for (int i=0;i<7;i++) { skipPastDeadline(h,d); DueLogic.start(s); }
            h.assertTrue(d.restart.rate()==75,"repeat failure cap");
            h.succeed();
        }
    }
}

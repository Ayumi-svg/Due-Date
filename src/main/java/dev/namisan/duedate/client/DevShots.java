package dev.namisan.duedate.client;

import dev.namisan.duedate.DueData;
import dev.namisan.duedate.DueDate;
import dev.namisan.duedate.DueLogic;
import dev.namisan.duedate.client.ui.LedgerScreen;
import dev.namisan.duedate.client.ui.Popups;
import dev.namisan.duedate.net.DueNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;

/** Developer-only screenshot tour. Runs only with -Dduedate.devshots=true. */
@EventBusSubscriber(modid = DueDate.MODID, value = Dist.CLIENT)
public final class DevShots {
    private static final boolean ON = Boolean.getBoolean("duedate.devshots");
    private static int stage, wait, wait0, pop;
    private static final String[][] POPS = {
            {"0", "BILL #3", "Pay 470 emeralds within 7 days"}, {"1", "3 DAYS LEFT", "Still owe 210 emeralds"},
            {"2", "2 DAYS LEFT", "Still owe 160 emeralds"}, {"3", "1 DAY LEFT!", "Still owe 120 emeralds"},
            {"4", "PAID!", "Bill #3 is settled (+12 carried over)"}, {"5", "OVERDUE!", "Strike 1 of 3. 120 rolls into the next bill"},
            {"6", "MILESTONE!", "20,000 emeralds paid in total"}, {"7", "GAME OVER", "The bill collectors came for bill #9. Total paid: 8,450"}};

    @SubscribeEvent
    static void tick(ClientTickEvent e) {
        if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END)return;
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (wait > 0) { wait--; return; }
        try { step(mc); } catch (Exception ex) { ex.printStackTrace(); mc.stop(); }
    }

    private static void shot(Minecraft mc, String n) { Screenshot.grab(mc.gameDirectory, "dd_" + n + ".png", mc.getMainRenderTarget(), c -> {}); }

    private static void step(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        switch (stage) {
            case 0 -> {
                if (mc.level != null) return;
                if (!(mc.screen instanceof TitleScreen)) { if (mc.screen != null && ++wait0 > 100) mc.setScreen(new TitleScreen()); return; }
                var settings = new LevelSettings("ddshots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("ddshots", settings, new WorldOptions(7L, false, false),
                        reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                stage = 1;
            }
            case 1 -> { if (mc.player == null || server == null) return; wait = 60; stage = 2; }
            case 2 -> {
                server.execute(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                    server.overworld().setDayTime(1000);
                    server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                    // a Bento register next to us, with money in the till
                    var pos = p.blockPosition().offset(2, 0, 0);
                    server.overworld().setBlockAndUpdate(pos, dev.namisan.bento.BentoRegistry.REGISTER.get().defaultBlockState());
                    if (server.overworld().getBlockEntity(pos) instanceof dev.namisan.bento.block.RegisterBlockEntity r) { r.till = 86; r.setOwner(p); }
                    p.getInventory().add(new ItemStack(Items.EMERALD, 40));
                    DueNet.sync(p, false);
                });
                wait = 40; stage = 20;
            }
            case 20 -> { shot(mc, "00_chip_not_started"); mc.setScreen(new LedgerScreen()); wait = 20; stage = 21; }
            case 21 -> { if (mc.screen instanceof LedgerScreen s) s.showDisplay(true); wait = 15; stage = 22; }
            case 22 -> { shot(mc, "00b_display_panel"); if (mc.screen instanceof LedgerScreen s) s.showDisplay(false); wait = 10; stage = 3; }
            case 3 -> { shot(mc, "01_rules_setup"); stage = 4;
                server.execute(() -> {
                    DueData d = DueData.get(server);
                    d.applyPreset(DueData.PRESETS[1]);
                    DueLogic.start(server);
                    ServerPlayer me = server.getPlayerList().getPlayers().get(0);
                    DueLogic.pay(server, 190, me.getGameProfile().getName(), me.getUUID());
                    d.credit(java.util.UUID.randomUUID(), "Boyfriend", 0);
                    var bf = d.payers.values().stream().filter(x -> x.name.equals("Boyfriend")).findFirst().get();
                    bf.run = 245; bf.allTime = 1310;
                    d.credit(java.util.UUID.randomUUID(), "Bestie", 0);
                    var be = d.payers.values().stream().filter(x -> x.name.equals("Bestie")).findFirst().get();
                    be.run = 60; be.allTime = 60;
                    d.history.add(0, new DueData.Bill(0, 300, 300, true));
                    ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                    DueNet.sync(p, true);
                });
                wait = 140; }
            case 4 -> { if (mc.screen instanceof LedgerScreen s) s.setTab(0); wait = 20; stage = 5; }
            case 5 -> { shot(mc, "02_bill"); if (mc.screen instanceof LedgerScreen s) s.setTab(1); wait = 20; stage = 6; }
            case 6 -> { shot(mc, "03_history"); if (mc.screen instanceof LedgerScreen s) s.setTab(2); wait = 20; stage = 60; }
            case 60 -> { shot(mc, "03b_team"); if (mc.screen instanceof LedgerScreen s) s.setTab(3); wait = 20; stage = 7; }
            case 7 -> { shot(mc, "04_rules_running"); mc.setScreen(null);
                server.execute(() -> server.overworld().setDayTime(DueData.get(server).deadline - 20000));
                wait = 120; stage = 8; }
            case 8 -> { shot(mc, "05_chip_world");
                server.execute(() -> { DueData.get(server).started = false; DueNet.syncAll(server); });
                wait = 40; stage = 81; }
            case 81 -> { shot(mc, "06_chip_not_started_late"); stage = 11; }
            case 9 -> {
                if (pop >= POPS.length) { stage = 11; return; }
                String[] p = POPS[pop];
                Popups.show(Integer.parseInt(p[0]), p[1], p[2]);
                wait = 18; stage = 10;
            }
            case 10 -> { shot(mc, "1" + pop + "_popup_" + POPS[pop][0]); pop++; wait = 200; stage = 9; }
            case 11 -> { System.out.println("DUEDATE_DEVSHOTS_DONE"); mc.stop(); stage = 99; }
            default -> {}
        }
    }

    private DevShots() {}
}

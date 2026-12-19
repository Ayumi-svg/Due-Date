package dev.namisan.duedate;

import dev.namisan.duedate.net.DueNet;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DueDate.MODID)
public class DueDate {
    public static final String MODID = "duedate";
    public static final Logger LOG = LoggerFactory.getLogger("Due Date");
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /** The Ledger: right-click to open the bill book. */
    public static final DeferredItem<Item> LEDGER = ITEMS.register("ledger", () -> new Item(new Item.Properties().stacksTo(1)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) DueNet.sync(sp, true);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }
    });

    public DueDate(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        ITEMS.register(bus);
        dev.namisan.duedate.compat.BentoCompat.install();
        bus.addListener(DueNet::register);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> { if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(LEDGER.get()); });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> { if (e.getServer().getTickCount() % 20 == 0) DueLogic.tick(e.getServer()); });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) DueLogic.onJoin(p); });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("duedate")
                .executes(c -> { DueNet.sync(c.getSource().getPlayerOrException(), true); return 1; })
                .then(Commands.literal("pay").executes(c -> {
                    int n = DueLogic.payFromInventory(c.getSource().getPlayerOrException(), Integer.MAX_VALUE);
                    c.getSource().sendSuccess(() -> Component.literal(n > 0 ? "Paid " + n + " emeralds." : "No emeralds to pay with."), false);
                    return n; }))
                .then(Commands.literal("skipday").requires(src -> src.hasPermission(2)).executes(c -> {
                    var s = c.getSource().getServer();
                    s.overworld().setDayTime(s.overworld().getDayTime() + DueLogic.DAY);
                    c.getSource().sendSuccess(() -> Component.literal("Skipped a day."), true);
                    return 1; }))));
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }
}

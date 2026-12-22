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
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DueDate.MODID)
public class DueDate {
    public static final String MODID = "duedate";
    public static final Logger LOG = LoggerFactory.getLogger("Due Date");
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(net.minecraft.core.registries.Registries.ITEM, MODID);

    /** The Ledger: right-click to open the bill book. */
    public static final RegistryObject<Item> LEDGER = ITEMS.register("ledger", () -> new Item(new Item.Properties().stacksTo(1)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) DueNet.sync(sp, true);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }
    });

    public DueDate(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext container) {
        IEventBus bus=container.getModEventBus();
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        ITEMS.register(bus);
        dev.namisan.duedate.compat.BentoCompat.install();
        DueNet.register();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> { if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(LEDGER.get()); });
        MinecraftForge.EVENT_BUS.addListener((ServerTickEvent e) -> { if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END)return; if (e.getServer().getTickCount() % 20 == 0) DueLogic.tick(e.getServer()); });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { if (e.getEntity() instanceof ServerPlayer p) DueLogic.onJoin(p); });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("duedate")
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

    public static ResourceLocation id(String path) { return new ResourceLocation(MODID, path); }
}

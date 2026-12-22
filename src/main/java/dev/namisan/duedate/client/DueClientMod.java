package dev.namisan.duedate.client;

import dev.namisan.duedate.ClientConfig;
import dev.namisan.duedate.DueDate;
import dev.namisan.duedate.client.ui.Cozy;
import dev.namisan.duedate.client.ui.CozyButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** The Mods menu works before joining a world, without a server ledger. */
@Mod.EventBusSubscriber(modid=DueDate.MODID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class DueClientMod extends Screen {
    private final Screen parent;

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(
            ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new DueClientMod(parent)));
    }

    private DueClientMod(Screen parent) {
        super(Component.literal("Due Date display"));
        this.parent=parent;
    }

    @Override protected void init() {
        int cx=width/2, cy=height/2;
        var mode=ClientConfig.POPUPS.get();
        addRenderableWidget(new CozyButton(cx-92,cy-40,184,20,Component.literal("Pop-ups   "+mode.label()),
            CozyButton.Style.STEEL,()->{
                var values=ClientConfig.PopupMode.values();
                ClientConfig.POPUPS.set(values[(mode.ordinal()+1)%values.length]);
                rebuildWidgets();
            }));
        toggle("Countdown",cy-16,ClientConfig.CHIP);
        toggle("Screen flash",cy+8,ClientConfig.SCREEN_EFFECTS);
        addRenderableWidget(new CozyButton(cx-46,cy+36,92,20,Component.literal("Done"),CozyButton.Style.GREEN,this::onClose));
    }

    private void toggle(String label,int y,ForgeConfigSpec.BooleanValue option) {
        addRenderableWidget(new CozyButton(width/2-92,y,184,20,Component.literal(label+(option.get()?"   On":"   Off")),
            option.get()?CozyButton.Style.GREEN:CozyButton.Style.WOOD,
            ()->{option.set(!option.get()); rebuildWidgets();}));
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        Cozy.wood(g,width/2-108,height/2-72,216,144);
        g.drawCenteredString(font,title,width/2,height/2-60,0xfff5df);
        super.render(g,mx,my,partial);
    }

    @Override public void removed() { ClientConfig.SPEC.save(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
}

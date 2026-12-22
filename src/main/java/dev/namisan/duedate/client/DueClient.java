package dev.namisan.duedate.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.namisan.duedate.DueDate;
import dev.namisan.duedate.client.ui.CountdownChip;
import dev.namisan.duedate.client.ui.Popups;
import dev.namisan.duedate.net.DueNet;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = DueDate.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DueClient {
    public static final KeyMapping LEDGER_KEY = new KeyMapping("key.duedate.ledger", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.duedate");

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent e) {
        e.register(LEDGER_KEY);
        MinecraftForge.EVENT_BUS.addListener((ClientTickEvent t) -> {
            if(t.phase!=net.minecraftforge.event.TickEvent.Phase.END)return;
            while (LEDGER_KEY.consumeClick())
                if (net.minecraft.client.Minecraft.getInstance().player != null) dev.namisan.duedate.net.DueNet.CHANNEL.sendToServer(new DueNet.Action(DueNet.OPEN, 0));
        });
    }

    @SubscribeEvent
    static void layers(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("countdown",(gui,g,t,w,h)->CountdownChip.render(g,t));
        e.registerAboveAll("popups",(gui,g,t,w,h)->Popups.render(g,t));
    }

    private DueClient() {}
}

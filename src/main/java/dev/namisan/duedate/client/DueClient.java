package dev.namisan.duedate.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.namisan.duedate.DueDate;
import dev.namisan.duedate.client.ui.CountdownChip;
import dev.namisan.duedate.client.ui.Popups;
import dev.namisan.duedate.net.DueNet;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = DueDate.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DueClient {
    public static final KeyMapping LEDGER_KEY = new KeyMapping("key.duedate.ledger", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.duedate");

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent e) {
        e.register(LEDGER_KEY);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post t) -> {
            while (LEDGER_KEY.consumeClick())
                if (net.minecraft.client.Minecraft.getInstance().player != null) PacketDistributor.sendToServer(new DueNet.Action(DueNet.OPEN, 0));
        });
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent e) {
        e.registerAboveAll(DueDate.id("countdown"), CountdownChip::render);
        e.registerAboveAll(DueDate.id("popups"), Popups::render);
    }

    private DueClient() {}
}

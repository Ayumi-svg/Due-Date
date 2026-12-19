package dev.namisan.duedate.client;

import dev.namisan.duedate.DueDate;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client-only entry: adds the "Config" button in the Mods menu. */
@Mod(value = DueDate.MODID, dist = Dist.CLIENT)
public class DueClientMod {
    public DueClientMod(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}

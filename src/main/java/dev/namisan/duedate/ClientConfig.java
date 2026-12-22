package dev.namisan.duedate;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client options (config/duedate-client.toml). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue CHIP;
    public static final ForgeConfigSpec.BooleanValue SCREEN_EFFECTS;
    public enum PopupMode { ALL, URGENT, OFF;
        public String label() { return this == ALL ? "All" : this == URGENT ? "Urgent only" : "Off"; } }
    public static final ForgeConfigSpec.EnumValue<PopupMode> POPUPS;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CHIP = b.comment("Show the small due-date countdown in the top-right corner.").define("countdownChip", true);
        SCREEN_EFFECTS = b.comment("Flash the screen edges red on urgent warnings.").define("screenEffects", true);
        POPUPS = b.comment("Which pop-ups to show: ALL, URGENT (1 day left, final hours, overdue, game over) or OFF.").defineEnum("popups", PopupMode.ALL);
        SPEC = b.build();
    }
    private ClientConfig() {}
}

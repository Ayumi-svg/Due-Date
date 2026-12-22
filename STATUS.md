## Forge 1.20.1 backport

Draw the active resource pack’s clock and comparator textures directly in square slots. The clock follows Minecraft’s time property.

Kept ledger icons square during button presses, enlarged the settings and payment icons and adjusted team and notification item scaling.

Install `build/libs/duedate-forge-1.20.1-1.4.3.jar` on both client and server. Use Minecraft Java 1.20.1, Forge 47.4.10 and Java 17. Use a separate profile and a fresh 1.20.1 world. Back up existing worlds first. Opening a newer Minecraft save in 1.20.1 can cause permanent data loss.

This branch targets Forge only. The NeoForge 1.21.1 release stays on its original branch. Use the same game, loader and mod versions across players.

Bento is optional. The development JAR under `libs` is only for compilation and paired tests. Install the regular Forge release of Bento to pay from a shop till.

Ported the ledger, payments, rules, history, team contributions and reminders. Kept the optional Bento till integration.

Forge 47.4.10 verification passed all 15 server GameTests standalone and again with Bento and Housy, including the till payment and overdue penalty checks. Checked the ledger at GUI scales 2 and 3.

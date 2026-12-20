# Due Date 1.4.3 • Pre-release

The ledger has configurable deadlines, punishments, restart policies and recovery. K opens the ledger. Version 1.4.2 refines the ledger, Team and Rules screens and adds local button feedback.

Start with DueLogic, DueData, Restart, compat/BentoCompat and client/ui/LedgerScreen under src/main/java/dev/namisan/duedate. The Bento 1.5.0 JAR in libs is a compile-only API dependency. Do not ship it inside Due Date. The current companion for runtime checks is Bento 1.12.2.

1.4.2 verification: 14 required GameTests passed standalone and 14 passed with Bento 1.12.2 installed, including the shop penalty batch.

Checked Team with a long name at scale 2 and Rules at scales 2 and 3. All six OGG files decoded. Client used a null audio device, so listening checks are pending.

1.4.3 passed 15 GameTests standalone and 15 with Bento 1.12.2. Verified the display panel, time above 100%, Rules at two GUI scales and the active Restart page. Live multiplayer not tested.

# Due Date 1.4.1 • Pre-release

The ledger has configurable deadlines, punishments, restart policies and recovery. K opens the ledger. The latest update improved the restart screen. No gameplay change is pending for the import.

Start with DueLogic, DueData, Restart, compat/BentoCompat and client/ui/LedgerScreen under src/main/java/dev/namisan/duedate. The Bento 1.5.0 JAR in libs is a compile-only API dependency. Do not ship it inside Due Date. The current companion for runtime checks is Bento 1.8.2.

Import verification: 14 required GameTests passed standalone and 14 passed with Bento 1.8.2 installed, including the shop penalty batch.

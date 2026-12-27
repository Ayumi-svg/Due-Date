# Pumpkyy development workflow

- Start with STATUS.md and the relevant part of ROADMAP.md. Keep reads focused. Verify the current forge-1.20.1 branch and preserve local edits.
- Commit tested updates directly to forge-1.20.1. Sync first, avoid force pushes and verify the remote commit after pushing. Keep generated builds, game saves and secrets out of Git. Retain the Gradle wrapper and required compile dependencies.
- Use Java 17, Minecraft 1.20.1 and Forge 47.4.10. Run `./gradlew jar runGameTestServer` or the Windows wrapper. Test standalone and paired with the companion when touching integration. Use disposable worlds. Report skipped checks.
- Preserve mod IDs, saved data and optional integration. Keep gameplay server authoritative and client rendering separate. Preserve Pumpkyy and the GPL-3.0-only license; keep third-party materials under their own terms. Do not publish to CurseForge without explicit instructions.
- Keep the cozy wood and cream interface, readable spacing, centered icons, short labels, bouncy controls and unclipped text. Check long names and multiple GUI scales with `./gradlew runClient`.
- For versions, sync build.gradle, mods.toml, LICENSE, README, STATUS and CHANGELOG. Supply direct downloadable installable JAR and editable source ZIP with every update. Include a save-page fallback when useful. Verify archives, metadata and assets. Keep messages concise.

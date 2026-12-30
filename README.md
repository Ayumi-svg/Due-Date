# Due Date (Forge 1.20.1)

[About the development of this mod](#development-transparency)

## Supported versions

- [NeoForge 1.21.1 (Java 21)](https://github.com/Ayumi-svg/Due-Date/tree/main)
- [Forge 1.20.1 (Java 17)](https://github.com/Ayumi-svg/Due-Date/tree/forge-1.20.1)

Both versions are supported. Choose the branch matching your Minecraft version and mod loader.

## Forge 1.20.1 release

Install `build/libs/duedate-forge-1.20.1-1.4.3.jar` on both client and server. Use Minecraft Java 1.20.1, Forge 47.4.10 and Java 17. Use a separate profile and a fresh 1.20.1 world. Back up existing worlds first. Opening a newer Minecraft save in 1.20.1 can cause permanent data loss.

This branch targets Forge only. The NeoForge 1.21.1 release is on the main branch. Use the same game, loader and mod versions across players.

Bento is optional. The development JAR under `libs` is only for compilation and paired tests. Install the regular Forge release of Bento to pay from a shop till.

**1.4.3 · Pumpkyy · GPL-3.0-only**

Your world owes emeralds. Pay each bill before its due date, or face the consequences.
Every bill is bigger than the last, forever. Works on its own; with **Bento** installed you can
pay straight from your shop's till.

For a shop economy with recurring bills, pair it with [Bento](https://github.com/Ayumi-svg/Bento).
[Team standings](docs/team.png) · [Rules preview](docs/rules.png) · [Display](docs/display.png) · [Bill](docs/bill.png) · [Restart](docs/restart.png)

[Status](STATUS.md) · [Roadmap](ROADMAP.md) · [Changelog](CHANGELOG.md)

## Getting started
1. Press **K** (or use a **Due Date Ledger**: book + emerald + paper, or `/duedate`).
2. On the **Rules** tab pick a preset or set your own numbers, then open **Restart** and choose **Start challenge**
   (only the host of a single-player/LAN world, or an op, can change rules).
3. Earn emeralds and pay on the **Bill** tab: Pay 1 / 10 / 64 / all, or "Pay from shop till"
   when you stand near a Bento register. Emerald blocks count as 9. `/duedate pay` pays everything you carry.

## Presets
| Preset | First bill | Grows | Days per bill | If you miss |
|---|---|---|---|---|
| Cozy | 150 | +15% | 10 | Debt |
| Normal | 300 | +25% | 7 | 3 strikes |
| Hardcore | 500 | +35% | 5 | Game over |

Normal: 300, 380, 470, 590, 730, 920, 1150, 1450, 1800, 2250, 2800, 3500 ... You pass 20,000 in
total around bill 13 (about 90 in-game days), and it keeps going.

**With Bento installed** the presets scale with Bento's price multiplier (default x3), so Normal
starts at 900: 900, 1150, 1400, 1750, 2200, 2750, 3450, 4300, 5350, 6700, 8400, 10500, 13100 ...
That keeps pace with a growing shop for a long time and stays tight the whole way.

## Punishments
- **Game Over**: miss once and everyone becomes a spectator (like hardcore). Players who join later too.
- **Strikes**: each miss is a strike and the shortfall rolls into the next bill. Out of strikes: game over.
- **Debt**: the shortfall + 50% interest is added to the next bill, and everyone has Weakness and
  Mining Fatigue until that bill is paid.
- **Just tracking**: no punishment, bills still grow.
Paying more than a bill carries the extra into the next one.

## Warnings
Pop-ups (with sounds) at 3 days, 2 days and 1 day left, and in the final hours. They get more urgent:
amber bell, orange double bell, red shaking banner with a raid horn and flashing screen edges.
Paid bills get a green PAID stamp, missed ones an OVERDUE stamp. Milestones at 1k, 5k, 20k, 50k,
100k, 250k, 500k and 1M emeralds paid in total. A small countdown sits in the top-right corner
(it turns red with a heartbeat on the last day).

**Display options (per player):** the gear button in the Ledger's header.
- Pop-ups: All / Urgent only (1 day left, final hours, overdue, game over) / Off
- Countdown corner chip: on / off
- Screen flash (red edges): on / off
Also in Mods menu -> Due Date -> Config, and saved in `config/duedate-client.toml`.
Ops: `/duedate skipday` (testing).

## Who paid most
You're one team with one shared bill, but the **Team** tab ranks everyone by how much they paid
(this run and all time) with gold, silver and bronze badges and a crown for the leader. When more
than one person chipped in, the PAID pop-up names the bill's top payer. Paying from a Bento till
counts for whoever pressed the button.

## Best run
There's no final bill: the goal is to last. The History tab keeps your world's **best run**
(most bills paid on time, and total paid). It survives game overs and resets, and a NEW RECORD!
pop-up shows the moment you beat it. Single bills are capped at 1,000,000,000.

Days are Minecraft days (sleeping skips time, so it counts).

## Planned first public release
Due Date 1.4.3 by Pumpkyy. GPL-3.0-only. See LICENSE.
Feedback and ideas for future updates are welcome.

## Development
Use JDK 21 and run ./gradlew build (Windows gradlew.bat build).
The libs directory contains Bento 1.5.0 for compilation only. Players can use Due Date alone.
Run ./gradlew runGameTestServer with an empty run/mods directory for standalone tests.
Run `./gradlew runGameTestServer -PwithBento` to include the matching development copy of Bento.
The public upload is the Due Date JAR in build/libs.

## Pairing Due Date 1.4.3 with Bento 1.12.2

Back up your save and replace older JARs. Use Minecraft 1.20.1, Forge 47.4.10 and Java 17. Install the same versions on client and server. Each mod also runs alone.

## Choose your rules

Open the ledger with K. The host or an operator sets bills under Rules, then opens Restart to choose a policy. Everyone shares the result. Existing saves default to Forgiving. For an ongoing Forgiving run, Shift-click Reset under Rules only if you want to end the current run and set up a new one.

Bill 1, Bill 2 and Bill 3 preview base amounts without unpaid balances. Hosts and operators can edit ordinary rules during play. Amounts and deadlines already issued stay in place. Changes to missed-payment penalties can affect the current bill.

On **Restart**, Shift-click a policy or Custom switch to change future bankruptcy terms without resetting progress. Changes apply to everyone. No restarts can only be chosen before starting and stays locked for that run. Pending settlements and recovery also lock policy changes.


Unless you choose No restarts, the bill rules determine when Game Over occurs. Choose Game Over or Strikes to trigger bankruptcy. Debt and tracking alone do not trigger it.

| Policy | What happens |
|---|---|
| Forgiving | Start fresh. The loss record stays. |
| Standard | Half the unpaid balance goes onto the first bill of the next run, rounded up. |
| Ruthless | Standard plus all five consequences below. Repeat failure during recovery adds five percentage points to the carry rate, up to 75%. |
| Custom | Select the effects you want. Each row shows On or Off. |
| No restarts | Overrides the missed-bill rule. The first missed bill puts everyone, including future joiners, in spectator mode. The ledger cannot reset or restart this save. |

**Test No restarts in a disposable world.** Hold Shift when confirming. No world files are deleted. A backup can still restore an earlier state.

## Bankruptcy

After a loss, open Restart to review the settlement. Stay in spectator mode by leaving the ledger, or have the host or an operator Shift-click Accept restart. Penalties apply on acceptance. The Loss record button shows the eight latest losses. The save retains older records.

- Carry 50% adds half the unpaid balance to the first bill, subject to the existing bill cap.
- Emeralds removes loose emeralds and emerald blocks from player inventories. It leaves stored items in chests alone. Returning participants are checked on login.
- Half tills takes half of every Bento till, rounding the remaining balance down.
- Staff quit clears hired cashiers, waiters and their outstanding wage debt. They can be rehired. Stored or unloaded registers reconcile when active again.
- Sales 20% sends one emerald per five earned across shops to the shared bill, retaining fractional progress. A sale of 30 puts 24 in the till and 6 toward the bill.

Three consecutive on-time bills end recovery and reset escalation. A miss breaks the streak. Recovery does not return seized items or rehire staff. Shop effects require Bento. For penalty runs the manual reset becomes available after recovery.

## Quick playtest

In a test world, hire staff, keep 100 emeralds in the till and select Game Over with Ruthless. Miss the first deadline using the operator command /duedate skipday as needed. Accept the settlement. Check for 50 in the till, no hired staff, the inherited balance, and deductions on sales. Pay three consecutive bills and check for full sales proceeds. Test No restarts separately.

## Development Transparency

Hii everybody!! My name's Pumpkyy :> I'm a college student, and I **LOVE** both playing Minecraft and creating things for it.

I originally made these mods for my own gameplay :'> My bf and I play A LOT together, and I've always wanted our modpacks to have a bit more purpose, so we'll have more reason to keep playing and working towards things together. I looked around for mods with the mechanics I had in mind, but I couldn't quite find them :< so I thought, okay... I'll just try making my own, considering how powerful AI is these days (it's honestly scary T^T)

I wanna be really transparent about how I made them. I used AI (**mostly Astra 6.3**) for a big chunk of the coding and implementation. On my end, I worked on the GUIs, layered the SFX, planned out the gameplay mechanics, and spent so much time experimenting, testing, and tweaking little details until it felt right. It's really not a "one prompt and you're done" type of thing T^T

***UPDATE: im learning how to use blockbench now! (i think im pretty good at design, and i wanna use that skill instead of blindly relying on AI, i just need to get used to the interface of blockbench) I'll be remodeling and redesigning the assets myself, now that I have more free time before classes start this January, ngl blockbench is so fun, i wish i knew about this sooner. All of these new designs, along with some new mechanics will drop in the major 2.0.0+ update***

I'll NEVER say my work is on the same level as what mod studios do, I'll **forever be way below that**. Still, I didn't wanna publish something rushed that looks like zero effort went into it. 😭

I'm still learning, and I'm DEFINITELY NOT an experienced mod dev. Profit was never the main goal. I really just wanted something fun for me and my BF to play, and somewhere along the way I thought, "hmm, maybe other people would enjoy this too."

There'll probably be bugs and things that could be done better, but I genuinely wanna keep improving these mods. **Constructive feedback and suggestions are always welcome**, and I hope to learn a lot from the community along the way!

<p align="center">Lastly, tysm for being here and trying my little projects! Little by little, I wanna learn to do more of it myself, so I hope you'll stick around while I figure it out :'&gt; 🧡</p>

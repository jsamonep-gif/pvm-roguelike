# PvM Roguelike

Turn Slayer and bossing into a roguelike run. Clear timed stages, pick your path, draft Boons and Curses,
and see how deep you can go before the clock (or a death) ends it. Cheaper gear earns a bigger score
multiplier, so a rag setup that goes deep can beat a max setup.

## How a run works

1. **Start a run** from the sidebar (red dice icon). Pick **Standard** or **Expedition** and whether it's a
   **Leaderboard run**; your choice is remembered. Your bracket is set from your Combat and Slayer levels:
   - **Initiate**: Combat under 85 or Slayer under 55
   - **Veteran**: Combat 85-110 and Slayer 55-84
   - **Grandmaster**: Combat 111+ and Slayer 85+
2. **Choose a path** from three: a **Safe** task, a **Risky** task (more points, harder) and a **Wildcard**
   that can be either, usually a different kind of task. You're only offered
   tasks you have the Slayer level and quests for.
3. **Clear the stage** before the timer runs out. Tasks are kill counts, damage dealt, or loot value.
4. **Draft a card**: pick 1 of 3 Boons or Curses, then choose your next path.

The run ends when the timer hits zero, you die, you break a Curse, or you log out mid-stage.

### It gets harder

- The timer starts at 12:00 and loses 40 seconds every stage (down to a 1:00 floor).
- Task targets grow 12% per stage.
- Tougher tasks unlock as you go: **Mid** tasks from Stage 4, **Late** tasks from Stage 8.

### Prep time

Choosing a path is free for 2:30. After that, half of any extra time is taken off the next stage's timer
(up to 3:00), and at the cap the Safe task is picked for you. Drafting a card is always free.

## Scoring

Each stage scores `(task points + seconds left) x multiplier`.

The multiplier comes from your **Peak Loadout Value**: the most your worn gear plus inventory gear was worth
at any moment during a stage this run. It never goes down, so swapping to cheap gear after the hard part
doesn't help.

| Peak loadout | Multiplier |
|---|---|
| Under 500K | 2.0x Rag Setup |
| 500K - 5M | 1.6x Budget |
| 5M - 25M | 1.35x Mid-Game |
| 25M - 125M | 1.15x High-End |
| 125M+ | 1.0x Unrestricted |

Food, potions, runes, teleports, coins and noted items don't count. Key untradeables (Fire cape, Infernal
cape, defenders, Void, Barrows gloves and more) have set values so they
aren't treated as free. Crystal armour, the Bow of faerdhinen and the Blade of saeldor are valued at the
live GE price of the seeds they're made from.

## Cards

After each stage you draft 1 of 3 cards. Each card has a rarity: **Common**, **Rare** or **Legendary**.
Rarer cards show up more often the deeper you go:

| Stage cleared | Common | Rare | Legendary |
|---|---|---|---|
| 1-3 | 70% | 25% | 5% |
| 4-7 | 55% | 35% | 10% |
| 8+ | 40% | 42% | 18% |

### Boons

| Card | Common | Rare | Legendary |
|---|---|---|---|
| Chrono Shard (time on future timers, stacks) | +30s | +60s | +2:00 |
| Hand-me-downs (loadout value ignored, stacks) | 2M | 5M | 15M |
| Head Start (next task starts part done, stacks) | 15% | 25% | 50% |
| Treasure Sense (loot tasks count drops at) | 115% | 125% | 150% |
| Overkill (damage tasks count your damage at) | 115% | 125% | 150% |
| Task Reroll (reroll tokens, stacks) | +1 | +2 | +3 |
| Bloodlust: on kill tasks, other monsters count as half a kill | | Rare | |
| Second Wind: survive one death | | | Legendary |
| Heirloom: your most valuable worn item doesn't count | | | Legendary |
| Silver Spoon: your gear multiplier counts one tier cheaper | | | Legendary |

You can upgrade Treasure Sense and Overkill by drafting a rarer copy.

### Curses

Curses add to your score multiplier. Rarer curses are harsher and pay more.

| Card | Rarity | Bonus | Rule |
|---|---|---|---|
| Glass Cannon | Common | +0.3x | Future timers are 90s shorter |
| Cursed Gold | Common | +0.3x | Your loadout counts at 150% of its value |
| Iron Discipline | Rare | +0.4x | Opening a bank ends the run |
| Fasting | Rare | +0.4x | Eating food ends the run (potions are fine) |
| Style Lock | Rare | +0.4x | One combat style, shown when drafted, is banned |
| No Overheads | Rare | +0.5x | Using a protection prayer during a stage ends the run |
| Faithless | Legendary | +0.6x | Using any prayer during a stage ends the run |
| One Style | Legendary | +0.8x | Only one combat style, shown when drafted, is allowed |

A style counts as used when you gain its combat XP while fighting a monster (Attack or Strength for Melee).
No Overheads and Faithless can't be owned together, and neither can Style Lock and One Style.

## Expedition mode (bankless, beta)

Pick **Expedition** on the sidebar's start screen for a bankless run. It's still being tested,
so please report anything that ends a run when it shouldn't.

- **Pack your bag:** before Stage 1 the bank stays open with no clock. Once you choose your first path, the
  bank locks for the rest of the run.
- **After that, these end the run:** opening a bank, deposit box or group storage; the Grand Exchange; a
  player trade; drinking from a restoration pool; or house costume-room storage.
- **Honor rule:** don't send a house servant to the bank. The plugin can't reliably detect it.
- **Allowed:** teleports you packed, your house's portals, jewellery box, fairy ring and spirit tree, picking
  up loot, and shops.
- **Scoring and timers:** +0.5x score on every stage, +1:00 travel time on every stage timer, and 1:00 free
  to choose each path.
- **Separate records:** Expedition has its own personal bests and leaderboard seeds.

Expedition-only cards:

| Card | Type | Effect |
|---|---|---|
| Scavenger | Common boon | Your next loot task counts drops at double value |
| Pathfinder | Rare boon | +1:00 travel time on every future stage (stacks) |
| Sanctuary | Rare boon | Use a restoration pool once without ending the run |
| Supply Cache | Rare boon | Open a bank once without ending the run |
| Rationing | Common curse | +0.2x; timers +1:00, but each food eaten costs 10s |
| Lost | Common curse | +0.3x; no travel allowance |

Iron Discipline isn't offered in Expedition, since banking already ends the run.

## Achievements

39 achievements across Depth, Score, Underdog, Curses, Cards, Clutch, Leaderboard, Variety and Expedition. Most have
Bronze, Silver and Gold goals. Open **Show achievements** at the bottom of the sidebar to see your progress.
Unlocks are announced in chat, and **Copy run summary** includes your total.

Achievements are saved on your computer for each account. Practice-bracket runs, and runs where you use a dev
tool, don't count.

## Leaderboard runs

Tick **Leaderboard run** on the sidebar's start screen for a run that can be compared with other players:

- Fixed rules (your timer, prep and loadout settings are ignored; testing tools are off).
- A fixed task list per bracket. Grandmaster leaderboard runs assume Regicide, Dragon Slayer II, Secrets of the
  North and Desert Treasure II, so Zulrah, Vorkath, Phantom Muspah, Vardorvis and Duke Sucellus can come up.
- A **weekly seed**: everyone in your bracket gets the same tasks and cards each week
  (resets Monday 00:00 UTC).

When a run ends, **Copy run summary** puts a stage-by-stage summary on your clipboard, ready to paste into
Discord. Your personal bests are saved locally for each account.

**Copy as image** makes a picture of the run (score, depth, gear tier, stage-by-stage bars and cards), copies it
to your clipboard and saves it in RuneLite's screenshots folder under "PvM Roguelike". Your character name is
left off unless you turn on **Show name on run image** in the settings.

## Privacy

This plugin doesn't connect to any server. Run history is stored in your RuneLite settings on your computer.

## Testing

The **Testing** section of the settings has a **Practice** bracket (chickens, cows, goblins, men) and dev
tools for completing stages instantly. Neither works in leaderboard runs.

Turn on **Achievements in test runs** to let Practice and dev-tool runs unlock achievements into a separate
test list. Reset it with **Reset test achievements** in the sidebar. Your real achievements aren't touched.

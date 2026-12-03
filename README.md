# PvM Roguelike

Turn Slayer and bossing into a roguelike run. Clear timed stages, pick your path, draft Boons and Curses,
and see how deep you can go before the clock (or a death) ends it. Cheaper gear earns a bigger score
multiplier, so a rag setup that goes deep can beat a max setup.

## How a run works

1. **Start a run** from the sidebar (red dice icon). Your bracket is set from your Combat and Slayer levels:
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

| Card | Type | Effect |
|---|---|---|
| Chrono Shard | Boon | +60s on all future stage timers |
| Second Wind | Boon | Survive one death during a stage |
| Task Reroll | Boon | +1 reroll token for path choices |
| Treasure Sense | Boon | Loot tasks count drops at 125% |
| No Overheads | Curse | +0.5x score; using a protection prayer ends the run |
| Iron Discipline | Curse | +0.4x score; opening a bank ends the run |
| Glass Cannon | Curse | +0.3x score; future timers 90s shorter |

## Leaderboard runs

Tick **Leaderboard run** in the plugin settings for a run that can be compared with other players:

- Fixed rules (your timer, prep and loadout settings are ignored; testing tools are off).
- A fixed task list per bracket that every player in that bracket can do.
- A **weekly seed**: everyone in your bracket gets the same tasks and cards each week
  (resets Monday 00:00 UTC).

When a run ends, **Copy run summary** puts a stage-by-stage summary on your clipboard, ready to paste into
Discord. Your personal bests are saved locally for each account.

## Privacy

This plugin doesn't connect to any server. Run history is stored in your RuneLite settings on your computer.

## Testing

The **Testing** section of the settings has a **Practice** bracket (chickens, cows, goblins, men) and dev
tools for completing stages instantly. Neither works in leaderboard runs.

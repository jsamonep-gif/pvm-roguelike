package com.pvmroguelike.achievements;

import com.pvmroguelike.model.Card;
import com.pvmroguelike.model.StageTask;
import lombok.Getter;

/**
 * Every achievement. IDs (constant names) are stored in saved progress, so never rename one.
 *
 * Tiered achievements have three thresholds (Bronze, Silver, Gold). One-off achievements have none and go
 * straight to Gold. {@code lowerIsBetter} achievements unlock when the value is at or below the threshold.
 */
@Getter
public enum Achievement
{
	// Depth
	INITIATE_DIVER("Depth", "Initiate Diver", "Clear this stage as Initiate", Format.STAGE, false, 5, 10, 15),
	VETERAN_DIVER("Depth", "Veteran Diver", "Clear this stage as Veteran", Format.STAGE, false, 5, 10, 15),
	GRANDMASTER_DIVER("Depth", "Grandmaster Diver", "Clear this stage as Grandmaster", Format.STAGE, false,
		5, 10, 15),
	MARATHON("Depth", "Marathon", "Stages cleared across all runs", Format.COUNT, false, 25, 100, 500),
	// Score
	HIGH_SCORER("Score", "High Scorer", "Score in a single run", Format.SHORT, false, 5_000, 25_000, 100_000),
	BIG_STAGE("Score", "Big Stage", "Score in a single stage", Format.SHORT, false, 1_000, 3_000, 8_000),
	CAREER_POINTS("Score", "Career Points", "Score across all runs", Format.SHORT, false,
		50_000, 250_000, 1_000_000),
	// Underdog
	RAGS_TO_RICHES("Underdog", "Rags to Riches", "Clear this stage with a Rag Setup peak (under 500K)",
		Format.STAGE, false, 6, 9, 12),
	BUDGET_KING("Underdog", "Budget King", "Clear Stage 10 with your peak loadout under 25M / 5M / 500K",
		Format.GP, true, 24_999_999, 4_999_999, 499_999),
	BIG_SPENDER("Underdog", "Big Spender", "Clear a stage on Unrestricted gear (125M+)", Format.NONE, false),
	// Curses
	CURSED("Curses", "Cursed", "Curses held at the same time", Format.COUNT, false, 2, 3, 4),
	MASOCHIST("Curses", "Masochist", "Clear 5 stages in one run while holding 3+ curses", Format.NONE, false),
	HERETIC("Curses", "Heretic", "Clear a stage holding Faithless and One Style", Format.NONE, false),
	HUNGER_STRIKE("Curses", "Hunger Strike", "Stages cleared while holding Fasting", Format.COUNT, false,
		3, 6, 10),
	PURIST("Curses", "Purist", "Stages cleared while holding Style Lock or One Style", Format.COUNT, false,
		3, 6, 10),
	// Cards
	LUCKY_DRAW("Cards", "Lucky Draw", "Draft a Legendary card", Format.NONE, false),
	HOARDER("Cards", "Hoarder", "Legendaries owned in one run", Format.COUNT, false, 2, 3, 4),
	HAND_ME_DOWN_HERO("Cards", "Hand-me-down Hero", "Hand-me-downs total in one run", Format.GP, false,
		10_000_000, 30_000_000, 50_000_000),
	COLLECTOR("Cards", "Collector", "Different cards drafted across all runs", Format.COUNT, false,
		10, 20, Card.values().length),
	TIMEKEEPER("Cards", "Timekeeper", "Chrono Shard time in one run", Format.CLOCK, false, 120, 240, 360),
	// Clutch
	PHOTO_FINISH("Clutch", "Photo Finish", "Clear a stage with under 10s / 5s / 2s left", Format.SECONDS, true,
		9, 4, 1),
	BACK_FROM_THE_BRINK("Clutch", "Back from the Brink", "Clear a stage after Second Wind saved you",
		Format.NONE, false),
	SPEEDRUNNER("Clutch", "Speedrunner", "Clear a stage using only this much of its timer", Format.PERCENT, true,
		50, 30, 15),
	DECISIVE("Clutch", "Decisive", "Clear Stage 10 without ever going past the free prep time",
		Format.NONE, false),
	// Leaderboard
	WEEKLY_REGULAR("Leaderboard", "Weekly Regular", "Weeks with a leaderboard run (1+ stage cleared)",
		Format.COUNT, false, 2, 4, 8),
	STREAK("Leaderboard", "Streak", "Leaderboard runs in consecutive weeks", Format.COUNT, false, 3, 6, 12),
	SELF_IMPROVEMENT("Leaderboard", "Self Improvement", "Beat your weekly best 3 times in one week",
		Format.NONE, false),
	PERSONAL_BEST("Leaderboard", "Personal Best", "Brackets with a leaderboard personal best", Format.COUNT,
		false, 1, 2, 3),
	// Variety
	JACK_OF_ALL_TRADES("Variety", "Jack of All Trades", "Clear a kill, damage and loot task in one run",
		Format.NONE, false),
	RISK_TAKER("Variety", "Risk Taker", "Risky tasks cleared in a row in one run", Format.COUNT, false, 3, 6, 10),
	WILD_CARD("Variety", "Wild Card", "Wildcard choices cleared across all runs", Format.COUNT, false, 5, 15, 40),
	BOSS_HUNTER("Variety", "Boss Hunter", "Boss tasks cleared across all runs", Format.COUNT, false, 10, 50, 150),
	// Expedition
	EXPEDITION_DIVER("Expedition", "Expedition Diver", "Clear this stage on an Expedition", Format.STAGE, false,
		5, 10, 15),
	LIVING_OFF_THE_LAND("Expedition", "Living off the Land", "Clear an Expedition stage with no food left",
		Format.NONE, false),
	SURVIVALIST("Expedition", "Survivalist", "Expedition stages cleared in a row with no food left", Format.COUNT,
		false, 3, 5, 8),
	LIGHT_PACKER("Expedition", "Light Packer", "Embark with 10 or fewer inventory items, then clear Stage 5",
		Format.NONE, false),
	HERMIT("Expedition", "Hermit", "Clear Stage 10 on an Expedition without drafting Supply Cache or Sanctuary",
		Format.NONE, false),
	LONG_HAUL("Expedition", "Long Haul", "Clear Stage 10 on an Expedition holding Rationing or Lost",
		Format.NONE, false),
	TRAILBLAZER("Expedition", "Trailblazer", "Finish a leaderboard Expedition run (1+ stage cleared)",
		Format.NONE, false);

	public enum Format
	{
		NONE, COUNT, STAGE, SHORT, GP, CLOCK, SECONDS, PERCENT
	}

	private final String category;
	private final String displayName;
	private final String goal;
	private final Format format;
	private final boolean lowerIsBetter;
	/** Bronze, Silver, Gold; empty for one-off achievements. */
	private final long[] thresholds;

	Achievement(String category, String displayName, String goal, Format format, boolean lowerIsBetter,
		long... thresholds)
	{
		this.category = category;
		this.displayName = displayName;
		this.goal = goal;
		this.format = format;
		this.lowerIsBetter = lowerIsBetter;
		this.thresholds = thresholds;
	}

	public boolean isOneOff()
	{
		return thresholds.length == 0;
	}

	/** Highest tier reached by {@code value}, or null if none. */
	public AchievementTier tierFor(long value)
	{
		int met = 0;
		for (long t : thresholds)
		{
			if (lowerIsBetter ? value <= t : value >= t)
			{
				met++;
			}
		}
		return met == 0 ? null : AchievementTier.values()[met - 1];
	}

	/** Display text for a threshold. "Under" thresholds are stored as one less (e.g. 9 for under 10s). */
	public String formatThreshold(long t)
	{
		boolean under = lowerIsBetter && (format == Format.GP || format == Format.SECONDS);
		return (under ? "under " : "") + formatValue(under ? t + 1 : t);
	}

	/** Display text for a value in this achievement's units. */
	public String formatValue(long v)
	{
		switch (format)
		{
			case STAGE:
				return "Stage " + v;
			case SHORT:
			case GP:
				return StageTask.shortGp(v);
			case CLOCK:
				return String.format("%d:%02d", v / 60, v % 60);
			case SECONDS:
				return v + "s";
			case PERCENT:
				return v + "%";
			default:
				return String.valueOf(v);
		}
	}
}

package com.pvmroguelike.achievements;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Saved achievement progress for one account (Gson). Fields may be null in old saves; use the getters. */
public class AchievementData
{
	/** Achievement ID -> tier ordinal reached. */
	Map<String, Integer> tiers;
	/** Achievement ID -> epoch millis of the latest tier unlock. */
	Map<String, Long> unlockedAt;
	/** Achievement ID -> best value so far (running total for career achievements). */
	Map<String, Long> best;
	/** Named sets: drafted cards, leaderboard weeks, personal-best brackets. */
	Map<String, Set<String>> sets;
	/** Week ID -> times the weekly best was beaten that week. */
	Map<String, Integer> weeklyBeats;

	Map<String, Integer> tiers()
	{
		return tiers == null ? (tiers = new HashMap<>()) : tiers;
	}

	Map<String, Long> unlockedAt()
	{
		return unlockedAt == null ? (unlockedAt = new HashMap<>()) : unlockedAt;
	}

	Map<String, Long> best()
	{
		return best == null ? (best = new HashMap<>()) : best;
	}

	Set<String> set(String name)
	{
		if (sets == null)
		{
			sets = new HashMap<>();
		}
		return sets.computeIfAbsent(name, k -> new HashSet<>());
	}

	Map<String, Integer> weeklyBeats()
	{
		return weeklyBeats == null ? (weeklyBeats = new HashMap<>()) : weeklyBeats;
	}
}

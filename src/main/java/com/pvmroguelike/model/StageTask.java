package com.pvmroguelike.model;

import java.text.NumberFormat;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import lombok.Getter;

/**
 * A single stage objective.
 *
 * Templates live in {@link com.pvmroguelike.data.TaskPool}; {@link #scaledFor(int)} produces a fresh
 * instance with a stage-scaled target and zero progress, so templates are never mutated.
 */
@Getter
public final class StageTask
{
	/** Target grows 12% per stage after the task's tier unlocks (compounds with the shrinking timer). */
	private static final double TARGET_GROWTH_PER_STAGE = 0.12;
	/** Points grow 15% per stage after Stage 1, so late stages are always worth more. */
	private static final double POINTS_GROWTH_PER_STAGE = 0.15;

	/** Stable ID, e.g. "VET_M_KURASK". Never rename once published; a future ranked list refers to these. */
	private final String id;
	private final String name;
	private final String description;
	private final TaskType type;
	private final TaskRisk risk;
	private final Bracket bracket;
	private final TaskTier tier;
	private final TaskRequirements requirements;
	/** Lower-case NPC names this task accepts. Empty = any NPC. */
	private final Set<String> targetNames;
	private final long baseTarget;
	private final int basePoints;
	/** Extra (or fewer) seconds this task gets on top of the stage limit. Boss tasks get a little more. */
	private final int timeModifierSeconds;

	// Instance (scaled) values
	private final int stage;
	private final long target;
	private final int points;
	private long progress;

	public StageTask(String id, String name, String description, TaskType type, TaskRisk risk, Bracket bracket,
		TaskTier tier, TaskRequirements requirements, Collection<String> targetNames, long baseTarget,
		int basePoints, int timeModifierSeconds)
	{
		this(id, name, description, type, risk, bracket, tier, requirements, targetNames, baseTarget, basePoints,
			timeModifierSeconds, 0, baseTarget, basePoints);
	}

	private StageTask(String id, String name, String description, TaskType type, TaskRisk risk, Bracket bracket,
		TaskTier tier, TaskRequirements requirements, Collection<String> targetNames, long baseTarget,
		int basePoints, int timeModifierSeconds, int stage, long target, int points)
	{
		this.id = id;
		this.name = name;
		this.description = description;
		this.type = type;
		this.risk = risk;
		this.bracket = bracket;
		this.tier = tier;
		this.requirements = requirements == null ? TaskRequirements.NONE : requirements;
		Set<String> lower = new LinkedHashSet<>();
		for (String n : targetNames)
		{
			lower.add(n.toLowerCase(Locale.ROOT));
		}
		this.targetNames = Collections.unmodifiableSet(lower);
		this.baseTarget = baseTarget;
		this.basePoints = basePoints;
		this.timeModifierSeconds = timeModifierSeconds;
		this.stage = stage;
		this.target = target;
		this.points = points;
		this.progress = 0;
	}

	/**
	 * Fresh, zero-progress copy scaled for the given stage (1-based).
	 * Target growth counts from the tier's unlock stage, so a Late task starts at its base size on Stage 8.
	 */
	public StageTask scaledFor(int stageNumber)
	{
		int s = Math.max(1, stageNumber);
		int stagesSinceUnlock = Math.max(0, s - tier.getUnlockStage());
		double targetScale = 1.0 + TARGET_GROWTH_PER_STAGE * stagesSinceUnlock;
		double pointScale = 1.0 + POINTS_GROWTH_PER_STAGE * (s - 1);
		long scaledTarget = Math.max(1, Math.round(baseTarget * targetScale));
		int scaledPoints = (int) Math.round(basePoints * pointScale);
		return new StageTask(id, name, description, type, risk, bracket, tier, requirements, targetNames,
			baseTarget, basePoints, timeModifierSeconds, s, scaledTarget, scaledPoints);
	}

	/**
	 * Allowed in leaderboard runs: level requirements no higher than the bracket's minimums, and only quests
	 * the bracket assumes (Grandmaster: Regicide, Dragon Slayer II, Secrets of the North, Desert Treasure II).
	 * Ranked offers never depend on an individual account, so the weekly seed gives everyone the same tasks.
	 */
	public boolean isRankedEligible()
	{
		return bracket != Bracket.PRACTICE
			&& bracket.getRankedQuests().containsAll(requirements.getQuests())
			&& requirements.getSlayerLevel() <= Math.max(1, bracket.getMinSlayer())
			&& requirements.getCombatLevel() <= Math.max(3, bracket.getMinCombat());
	}

	/** True if the NPC name is a valid target for this task. */
	public boolean matchesTarget(String npcName)
	{
		if (targetNames.isEmpty())
		{
			return true;
		}
		return npcName != null && targetNames.contains(npcName.toLowerCase(Locale.ROOT));
	}

	public void addProgress(long amount)
	{
		if (amount > 0)
		{
			progress = Math.min(target, progress + amount);
		}
	}

	public boolean isComplete()
	{
		return progress >= target;
	}

	public double getProgressFraction()
	{
		return target <= 0 ? 1.0 : Math.min(1.0, (double) progress / target);
	}

	/** e.g. "7 / 15 kills", "4,210 / 6,000 dmg", "312K / 750K gp". */
	public String describeProgress()
	{
		switch (type)
		{
			case KILL_COUNT:
				return progress + " / " + target + " kills";
			case DAMAGE_DEALT:
				return fmt(progress) + " / " + fmt(target) + " dmg";
			case LOOT_VALUE:
				return shortGp(progress) + " / " + shortGp(target) + " gp";
			default:
				return progress + " / " + target;
		}
	}

	/** One-line objective text, e.g. "Kill 15 Bloodveld". */
	public String describeObjective()
	{
		switch (type)
		{
			case KILL_COUNT:
				return "Kill " + target + " " + description;
			case DAMAGE_DEALT:
				return "Deal " + fmt(target) + " damage " + description;
			case LOOT_VALUE:
				return "Loot " + shortGp(target) + " gp " + description;
			default:
				return description;
		}
	}

	private static String fmt(long v)
	{
		return NumberFormat.getIntegerInstance(Locale.US).format(v);
	}

	public static String shortGp(long v)
	{
		if (v >= 1_000_000_000L)
		{
			return String.format(Locale.US, "%.2fB", v / 1_000_000_000.0);
		}
		if (v >= 1_000_000L)
		{
			return String.format(Locale.US, "%.1fM", v / 1_000_000.0);
		}
		if (v >= 1_000L)
		{
			return String.format(Locale.US, "%.0fK", v / 1_000.0);
		}
		return Long.toString(v);
	}
}

package com.pvmroguelike.model;

import com.pvmroguelike.RoguelikeConfig;
import lombok.Builder;
import lombok.Value;

/**
 * The rules a run is played under, snapshotted when the run starts.
 *
 * Normal runs copy the player's settings. Leaderboard (ranked) runs use {@link #RANKED}, which never changes
 * within a ruleset version, so every ranked score is comparable. Changing settings mid-run has no effect.
 */
@Value
@Builder(toBuilder = true)
public class RunRules
{
	/**
	 * Bump whenever anything that affects ranked play changes: these numbers, the ranked task list,
	 * card list or order, scoring, or seed derivation. Old and new scores aren't comparable.
	 */
	public static final int RANKED_RULESET_VERSION = 4;

	public static final RunRules RANKED = RunRules.builder()
		.ranked(true)
		.baseStageSeconds(720)
		.secondsLostPerStage(40)
		.minimumStageSeconds(60)
		.prepGraceSeconds(150)
		.prepPenaltyPercent(50)
		.prepPenaltyCapSeconds(180)
		.autoPickAtCap(true)
		.failOnLogout(true)
		.inventoryGearOnly(true)
		.mode(RunMode.STANDARD)
		.build();

	boolean ranked;
	int baseStageSeconds;
	int secondsLostPerStage;
	int minimumStageSeconds;
	int prepGraceSeconds;
	int prepPenaltyPercent;
	int prepPenaltyCapSeconds;
	boolean autoPickAtCap;
	boolean failOnLogout;
	boolean inventoryGearOnly;
	/** Standard or Expedition. Null in old builders means Standard. */
	RunMode mode;
	/** Extra seconds added to every stage timer for travel (Expedition). */
	int travelSeconds;

	public static RunRules fromConfig(RoguelikeConfig config)
	{
		return RunRules.builder()
			.ranked(false)
			.baseStageSeconds(config.baseStageSeconds())
			.secondsLostPerStage(config.secondsLostPerStage())
			.minimumStageSeconds(config.minimumStageSeconds())
			.prepGraceSeconds(config.prepGraceSeconds())
			.prepPenaltyPercent(config.prepPenaltyPercent())
			.prepPenaltyCapSeconds(config.prepPenaltyCapSeconds())
			.autoPickAtCap(config.autoPickAtCap())
			.failOnLogout(config.failOnLogout())
			.inventoryGearOnly(config.inventoryGearOnly())
			.mode(RunMode.STANDARD)
			.build();
	}

	/** Expedition prep: 1:00 free to choose a path between stages, plus a 1:00 travel allowance per stage. */
	public static final int EXPEDITION_PREP_GRACE_SECONDS = 60;
	public static final int EXPEDITION_TRAVEL_SECONDS = 60;

	/** These rules played in the given mode. */
	public RunRules withMode(RunMode m)
	{
		if (m != RunMode.EXPEDITION)
		{
			return toBuilder().mode(RunMode.STANDARD).travelSeconds(0).build();
		}
		return toBuilder().mode(RunMode.EXPEDITION)
			.prepGraceSeconds(Math.min(prepGraceSeconds, EXPEDITION_PREP_GRACE_SECONDS))
			.travelSeconds(EXPEDITION_TRAVEL_SECONDS)
			.build();
	}

	public RunMode getModeOrStandard()
	{
		return mode == null ? RunMode.STANDARD : mode;
	}

	public boolean isExpedition()
	{
		return mode == RunMode.EXPEDITION;
	}

	public boolean isPrepPenaltyEnabled()
	{
		return prepPenaltyCapSeconds > 0 && prepPenaltyPercent > 0;
	}
}

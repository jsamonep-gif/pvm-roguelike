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
@Builder
public class RunRules
{
	/**
	 * Bump whenever anything that affects ranked play changes: these numbers, the ranked task list,
	 * card list or order, scoring, or seed derivation. Old and new scores aren't comparable.
	 */
	public static final int RANKED_RULESET_VERSION = 2;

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
			.build();
	}

	public boolean isPrepPenaltyEnabled()
	{
		return prepPenaltyCapSeconds > 0 && prepPenaltyPercent > 0;
	}
}

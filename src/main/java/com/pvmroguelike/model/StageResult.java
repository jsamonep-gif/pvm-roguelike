package com.pvmroguelike.model;

import lombok.Value;

/**
 * Immutable record of a cleared stage. Detailed enough to audit a run later (task ID, timing, tier).
 */
@Value
public class StageResult
{
	int stage;
	String taskId;
	String taskName;
	TaskRisk risk;
	TaskTier tier;
	int taskPoints;
	int timeBonus;
	int prepDebtSeconds;
	LoadoutTier lockedTier;
	double curseBonus;
	double totalMultiplier;
	long score;
}

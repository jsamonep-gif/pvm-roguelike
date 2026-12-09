package com.pvmroguelike.model;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A finished run, stored locally (per account) for personal bests and the "Copy run summary" button.
 * Stored as JSON, so only add fields (never rename) to keep old history readable.
 */
@Value
@Builder
public class RunRecord
{
	long endedAtMillis;
	boolean ranked;
	int rulesetVersion;
	/** ISO week, e.g. "2026-W49". Ranked runs only. */
	String weekId;
	String seedLabel;
	Bracket bracket;
	/** Null in records saved before Expedition existed (= Standard). */
	RunMode mode;
	String playerName;
	int stagesCleared;
	long score;
	long peakLoadoutValue;
	LoadoutTier peakTier;
	String endReason;
	List<String> cards;
	List<StageResult> stages;

	public RunMode getModeOrStandard()
	{
		return mode == null ? RunMode.STANDARD : mode;
	}
}

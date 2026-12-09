package com.pvmroguelike;

import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRecord;
import com.pvmroguelike.model.StageResult;
import com.pvmroguelike.model.StageTask;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Plain-text run summary for the "Copy run summary" button (pasted into Discord, etc.).
 *
 * Wrapped in a code block so Discord keeps the columns aligned.
 */
public final class RunSummary
{
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'")
		.withZone(ZoneOffset.UTC);

	private RunSummary()
	{
	}

	public static String format(RunRecord r)
	{
		return format(r, null);
	}

	/** @param extraLine optional line added under the cards, e.g. "Achievements: 14/32" */
	public static String format(RunRecord r, String extraLine)
	{
		StringBuilder sb = new StringBuilder();
		sb.append("```\n");
		sb.append("PvM Roguelike - ");
		if (r.isRanked())
		{
			sb.append(r.getModeOrStandard() == RunMode.EXPEDITION ? "LEADERBOARD EXPEDITION - Week " : "LEADERBOARD RUN - Week ")
				.append(r.getWeekId())
				.append(" (ruleset v").append(r.getRulesetVersion()).append(")");
		}
		else
		{
			sb.append(r.getModeOrStandard() == RunMode.EXPEDITION ? "Casual Expedition" : "Casual run")
				.append(" (custom settings, not leaderboard eligible)");
		}
		sb.append('\n');

		sb.append("Player:  ").append(r.getPlayerName() == null ? "?" : r.getPlayerName())
			.append("  |  Bracket: ").append(r.getBracket().getDisplayName()).append('\n');
		sb.append(String.format(Locale.US, "Score:   %,d  |  Stages cleared: %d%n", r.getScore(), r.getStagesCleared()));
		sb.append("Peak loadout: ").append(StageTask.shortGp(r.getPeakLoadoutValue())).append(" gp");
		if (r.getPeakTier() != null)
		{
			sb.append(" (").append(r.getPeakTier().badge()).append(")");
		}
		sb.append('\n');
		sb.append("Ended:   ").append(r.getEndReason()).append('\n');
		if (r.getCards() != null && !r.getCards().isEmpty())
		{
			sb.append("Cards:   ").append(String.join(", ", r.getCards())).append('\n');
		}
		if (extraLine != null)
		{
			sb.append(extraLine).append('\n');
		}
		sb.append('\n');

		if (r.getStages() != null)
		{
			for (StageResult s : r.getStages())
			{
				sb.append(String.format(Locale.US, "S%-2d %-16s %-6s %6s pts  %.2fx  %s left%s%n",
					s.getStage(),
					s.getTaskId(),
					s.getRisk() == null ? "" : s.getRisk().getDisplayName(),
					String.format(Locale.US, "%,d", s.getScore()),
					s.getTotalMultiplier(),
					RunManager.formatTime(s.getTimeBonus()),
					s.getPrepDebtSeconds() > 0 ? "  (prep -" + RunManager.formatTime(s.getPrepDebtSeconds()) + ")" : ""));
			}
		}

		sb.append('\n').append("Seed ").append(r.getSeedLabel())
			.append("  |  ").append(DATE.format(Instant.ofEpochMilli(r.getEndedAtMillis()))).append('\n');
		sb.append("```");
		return sb.toString();
	}
}

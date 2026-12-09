package com.pvmroguelike.data;

import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRules;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/**
 * Shared seeds for leaderboard runs. Calculated from the date, so no server is needed:
 * everyone in the same bracket during the same ISO week (Monday 00:00 UTC to Monday 00:00 UTC) gets the same seed.
 *
 * Determinism relies on java.util.Random, whose algorithm is fixed by the Java specification.
 */
public final class WeeklySeed
{
	private WeeklySeed()
	{
	}

	/** e.g. "2026-W49". */
	public static String weekId(Instant now)
	{
		LocalDate date = now.atZone(ZoneOffset.UTC).toLocalDate();
		int year = date.get(IsoFields.WEEK_BASED_YEAR);
		int week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
		return String.format(Locale.ROOT, "%d-W%02d", year, week);
	}

	/** Time until the next weekly reset (Monday 00:00 UTC). */
	public static Duration untilReset(Instant now)
	{
		ZonedDateTime utc = now.atZone(ZoneOffset.UTC);
		ZonedDateTime nextMonday = utc.toLocalDate()
			.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
			.atStartOfDay(ZoneOffset.UTC);
		return Duration.between(utc, nextMonday);
	}

	/** Seed for a ranked Standard run. */
	public static long seedFor(String weekId, Bracket bracket)
	{
		return seedFor(weekId, bracket, RunMode.STANDARD);
	}

	/** Seed for a ranked run. Standard seeds are unchanged from before modes existed. */
	public static long seedFor(String weekId, Bracket bracket, RunMode mode)
	{
		if (mode == RunMode.EXPEDITION)
		{
			return fnv1a64("pvm-roguelike|ruleset-" + RunRules.RANKED_RULESET_VERSION + "|" + weekId + "|"
				+ bracket.name() + "|EXPEDITION");
		}
		return fnv1a64("pvm-roguelike|ruleset-" + RunRules.RANKED_RULESET_VERSION + "|" + weekId + "|" + bracket.name());
	}

	/**
	 * Derive an independent sub-seed (e.g. per stage, per reroll) so one player's earlier choices don't
	 * shift the random sequence for later offers.
	 */
	public static long derive(long seed, String purpose, int a, int b)
	{
		return fnv1a64(seed + "|" + purpose + "|" + a + "|" + b);
	}

	/** Short label for a seed, for display. */
	public static String label(long seed)
	{
		return String.format(Locale.ROOT, "%08X", (int) (seed ^ (seed >>> 32)));
	}

	static long fnv1a64(String s)
	{
		long hash = 0xcbf29ce484222325L;
		for (byte b : s.getBytes(StandardCharsets.UTF_8))
		{
			hash ^= (b & 0xff);
			hash *= 0x100000001b3L;
		}
		return hash;
	}
}

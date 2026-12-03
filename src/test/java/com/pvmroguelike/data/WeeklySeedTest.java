package com.pvmroguelike.data;

import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.StageTask;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class WeeklySeedTest
{
	@Test
	public void weekIdUsesIsoWeeksInUtc()
	{
		// Wednesday 2 Dec 2026 is in ISO week 49.
		assertEquals("2026-W49", WeeklySeed.weekId(Instant.parse("2026-12-02T12:00:00Z")));
		// Sunday 23:59 UTC is still the same week; Monday 00:00 UTC is the next one.
		assertEquals("2026-W49", WeeklySeed.weekId(Instant.parse("2026-12-06T23:59:59Z")));
		assertEquals("2026-W50", WeeklySeed.weekId(Instant.parse("2026-12-07T00:00:00Z")));
		// ISO week-based year: 1 Jan 2027 (Friday) belongs to 2026-W53.
		assertEquals("2026-W53", WeeklySeed.weekId(Instant.parse("2027-01-01T10:00:00Z")));
	}

	@Test
	public void untilResetCountsToMondayMidnightUtc()
	{
		assertEquals(Duration.ofHours(12), WeeklySeed.untilReset(Instant.parse("2026-12-06T12:00:00Z")));
		assertEquals(Duration.ofDays(7), WeeklySeed.untilReset(Instant.parse("2026-12-07T00:00:00Z")));
	}

	@Test
	public void seedIsStablePerWeekAndBracket()
	{
		long a = WeeklySeed.seedFor("2026-W49", Bracket.VETERAN);
		assertEquals(a, WeeklySeed.seedFor("2026-W49", Bracket.VETERAN));
		assertNotEquals(a, WeeklySeed.seedFor("2026-W50", Bracket.VETERAN));
		assertNotEquals(a, WeeklySeed.seedFor("2026-W49", Bracket.GRANDMASTER));
	}

	@Test
	public void sameSeedGivesSameOffers()
	{
		long seed = WeeklySeed.seedFor("2026-W49", Bracket.GRANDMASTER);
		for (int stage = 1; stage <= 12; stage++)
		{
			List<String> first = offerIds(seed, stage);
			List<String> second = offerIds(seed, stage);
			assertEquals("Stage " + stage + " offers differ", first, second);
			assertEquals(TaskPool.CHOICE_COUNT, first.size());
		}
	}

	@Test
	public void offersVaryAcrossStages()
	{
		long seed = WeeklySeed.seedFor("2026-W49", Bracket.VETERAN);
		boolean differs = false;
		List<String> stage1 = offerIds(seed, 1);
		for (int stage = 2; stage <= 3; stage++)
		{
			differs |= !offerIds(seed, stage).equals(stage1);
		}
		assertTrue(differs);
	}

	private static List<String> offerIds(long seed, int stage)
	{
		Random random = new Random(WeeklySeed.derive(seed, "path", stage, 0));
		return TaskPool.generateChoices(Bracket.GRANDMASTER, stage, random, Collections.emptySet(),
			StageTask::isRankedEligible).stream().map(StageTask::getId).collect(Collectors.toList());
	}
}

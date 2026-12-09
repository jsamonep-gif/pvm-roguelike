package com.pvmroguelike;

import com.pvmroguelike.model.Card;
import com.pvmroguelike.model.CardRarity;
import com.pvmroguelike.model.LoadoutTier;
import com.pvmroguelike.model.RunMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CardDraftTest
{
	@Test
	public void draftsHaveThreeDraftableCardsWithDistinctEffects()
	{
		Random random = new Random(1);
		List<Card> owned = new ArrayList<>();
		for (int stage = 1; stage <= 30; stage++)
		{
			List<Card> draft = RunManager.drawCards(random, stage, owned, RunMode.STANDARD);
			assertEquals(3, draft.size());
			assertEquals(3, draft.stream().map(Card::getEffect).distinct().count());
			for (Card c : draft)
			{
				assertTrue(c + " not draftable", c.isDraftable(owned));
			}
			owned.add(draft.get(stage % 3)); // keep drafting to exercise exclusions
		}
	}

	@Test
	public void cardsOnlyAppearInTheirMode()
	{
		Random random = new Random(5);
		for (int i = 0; i < 3000; i++)
		{
			int stage = 1 + i % 12;
			for (Card c : RunManager.drawCards(random, stage, Collections.emptyList(), RunMode.STANDARD))
			{
				assertTrue(c + " offered in Standard", c.getOnlyMode() == null && c.isAvailableIn(RunMode.STANDARD));
			}
			for (Card c : RunManager.drawCards(random, stage, Collections.emptyList(), RunMode.EXPEDITION))
			{
				assertTrue(c + " offered in Expedition", c != Card.IRON_DISCIPLINE);
			}
		}
		assertFalse(Card.LOST.isDraftable(Collections.singletonList(Card.PATHFINDER)));
		assertFalse(Card.RATIONING.isDraftable(Collections.singletonList(Card.FASTING)));
	}

	@Test
	public void expeditionRules()
	{
		com.pvmroguelike.model.RunRules exp = com.pvmroguelike.model.RunRules.RANKED.withMode(RunMode.EXPEDITION);
		assertTrue(exp.isExpedition());
		assertEquals(60, exp.getPrepGraceSeconds());
		assertEquals(60, exp.getTravelSeconds());
		assertEquals(0, com.pvmroguelike.model.RunRules.RANKED.withMode(RunMode.STANDARD).getTravelSeconds());
		assertEquals(com.pvmroguelike.data.WeeklySeed.seedFor("2026-W50", com.pvmroguelike.model.Bracket.VETERAN),
			com.pvmroguelike.data.WeeklySeed.seedFor("2026-W50", com.pvmroguelike.model.Bracket.VETERAN, RunMode.STANDARD));
		assertTrue(com.pvmroguelike.data.WeeklySeed.seedFor("2026-W50", com.pvmroguelike.model.Bracket.VETERAN,
			RunMode.EXPEDITION) != com.pvmroguelike.data.WeeklySeed.seedFor("2026-W50",
			com.pvmroguelike.model.Bracket.VETERAN, RunMode.STANDARD));
	}

	@Test
	public void sameSeedSameDraft()
	{
		List<Card> owned = Arrays.asList(Card.GLASS_CANNON, Card.CHRONO_SHARD_C);
		for (int stage = 1; stage <= 12; stage++)
		{
			assertEquals(RunManager.drawCards(new Random(99 + stage), stage, owned, RunMode.STANDARD),
				RunManager.drawCards(new Random(99 + stage), stage, owned, RunMode.STANDARD));
		}
	}

	@Test
	public void legendariesGetMoreCommonDeeper()
	{
		assertEquals(0.05, legendaryShare(1), 0.01);
		assertEquals(0.10, legendaryShare(5), 0.015);
		assertEquals(0.18, legendaryShare(10), 0.015);
	}

	private static double legendaryShare(int stage)
	{
		Random random = new Random(stage);
		int legendary = 0;
		int n = 40_000;
		for (int i = 0; i < n; i++)
		{
			if (CardRarity.roll(random.nextDouble(), stage) == CardRarity.LEGENDARY)
			{
				legendary++;
			}
		}
		return (double) legendary / n;
	}

	@Test
	public void upgradesAndExclusions()
	{
		List<Card> owned = Collections.singletonList(Card.TREASURE_SENSE_R);
		assertFalse(Card.TREASURE_SENSE_C.isDraftable(owned));
		assertFalse(Card.TREASURE_SENSE_R.isDraftable(owned));
		assertTrue(Card.TREASURE_SENSE_L.isDraftable(owned));

		assertFalse(Card.FAITHLESS.isDraftable(Collections.singletonList(Card.NO_OVERHEADS)));
		assertFalse(Card.ONE_STYLE.isDraftable(Collections.singletonList(Card.STYLE_LOCK)));
		assertFalse(Card.HEIRLOOM.isDraftable(Collections.singletonList(Card.HEIRLOOM)));
		assertTrue(Card.HAND_ME_DOWNS_R.isDraftable(Collections.singletonList(Card.HAND_ME_DOWNS_L)));
	}

	@Test
	public void everyRarityHasBoonsAndCurses()
	{
		for (CardRarity r : CardRarity.values())
		{
			List<Card> cards = Arrays.stream(Card.values()).filter(c -> c.getRarity() == r).collect(Collectors.toList());
			assertTrue(r + " has no boons", cards.stream().anyMatch(c -> !c.isCurse()));
			assertTrue(r + " has no curses", cards.stream().anyMatch(Card::isCurse));
		}
	}

	@Test
	public void tierBadgesAndThresholds()
	{
		assertEquals("2.0x Rag Setup", LoadoutTier.RAG_SETUP.badge());
		assertEquals("1.35x Mid-Game", LoadoutTier.MID_GAME.badge());
		assertEquals(LoadoutTier.HIGH_END, LoadoutTier.forValue(124_999_999L));
		assertEquals(LoadoutTier.UNRESTRICTED, LoadoutTier.forValue(125_000_000L));
		assertEquals(LoadoutTier.RAG_SETUP, LoadoutTier.forValue(0));
	}
}

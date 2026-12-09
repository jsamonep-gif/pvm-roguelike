package com.pvmroguelike.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import lombok.Getter;
import net.runelite.api.Quest;
import lombok.RequiredArgsConstructor;

/**
 * Difficulty bracket, detected once when a run starts.
 */
@Getter
@RequiredArgsConstructor
public enum Bracket
{
	INITIATE("Initiate", 3, 1),
	VETERAN("Veteran", 85, 55),
	GRANDMASTER("Grandmaster", 111, 85),
	/** Testing only: never auto-detected, chosen via the "Bracket override" config option. Not allowed in ranked. */
	PRACTICE("Practice", 3, 1);

	private final String displayName;
	/** Lowest combat level a player in this bracket can have (guaranteed by {@link #detect}). */
	private final int minCombat;
	/** Lowest Slayer level a player in this bracket can have (guaranteed by {@link #detect}). */
	private final int minSlayer;

	/**
	 * Quests every player in this bracket is assumed to have in leaderboard runs. Grandmasters almost always
	 * have these, and allowing them roughly doubles the Grandmaster leaderboard pool.
	 */
	private static final Set<Quest> GRANDMASTER_RANKED_QUESTS = Collections.unmodifiableSet(EnumSet.copyOf(
		Arrays.asList(Quest.REGICIDE, Quest.DRAGON_SLAYER_II, Quest.SECRETS_OF_THE_NORTH,
			Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE)));

	/** Quests that leaderboard tasks in this bracket may require. */
	public Set<Quest> getRankedQuests()
	{
		return this == GRANDMASTER ? GRANDMASTER_RANKED_QUESTS : Collections.emptySet();
	}

	/**
	 * INITIATE    : Combat < 85  OR  Slayer < 55
	 * GRANDMASTER : Combat 111+ AND Slayer 85+
	 * VETERAN     : everything in between (Combat 85-110 / Slayer 55-84)
	 */
	public static Bracket detect(int combatLevel, int slayerLevel)
	{
		if (combatLevel < 85 || slayerLevel < 55)
		{
			return INITIATE;
		}
		if (combatLevel >= 111 && slayerLevel >= 85)
		{
			return GRANDMASTER;
		}
		return VETERAN;
	}
}

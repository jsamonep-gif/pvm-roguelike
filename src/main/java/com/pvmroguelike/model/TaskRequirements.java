package com.pvmroguelike.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import lombok.Getter;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/**
 * What a player needs before a task can be offered to them.
 *
 * Only things the client can verify are listed. Task-only Slayer bosses and key-gated bosses are left out of
 * the pool entirely, because a slayer assignment or a key in the bank can't be checked reliably.
 */
@Getter
public final class TaskRequirements
{
	public static final TaskRequirements NONE = new TaskRequirements(0, 0, Collections.emptyList());

	private final int slayerLevel;
	private final int combatLevel;
	/** Quests that must be FINISHED. */
	private final List<Quest> quests;

	private TaskRequirements(int slayerLevel, int combatLevel, List<Quest> quests)
	{
		this.slayerLevel = slayerLevel;
		this.combatLevel = combatLevel;
		this.quests = Collections.unmodifiableList(new ArrayList<>(quests));
	}

	public static TaskRequirements slayer(int level)
	{
		return new TaskRequirements(level, 0, Collections.emptyList());
	}

	public static TaskRequirements quests(Quest... quests)
	{
		return new TaskRequirements(0, 0, Arrays.asList(quests));
	}

	public TaskRequirements andSlayer(int level)
	{
		return new TaskRequirements(Math.max(slayerLevel, level), combatLevel, quests);
	}

	public TaskRequirements andCombat(int level)
	{
		return new TaskRequirements(slayerLevel, Math.max(combatLevel, level), quests);
	}

	public TaskRequirements andQuests(Quest... more)
	{
		List<Quest> all = new ArrayList<>(quests);
		all.addAll(Arrays.asList(more));
		return new TaskRequirements(slayerLevel, combatLevel, all);
	}

	public boolean isEmpty()
	{
		return slayerLevel <= 1 && combatLevel <= 3 && quests.isEmpty();
	}

	/**
	 * Client thread only: {@link Quest#getState(Client)} runs a client script.
	 */
	public boolean isMet(Client client)
	{
		if (slayerLevel > 1 && client.getRealSkillLevel(Skill.SLAYER) < slayerLevel)
		{
			return false;
		}
		if (combatLevel > 3)
		{
			Player local = client.getLocalPlayer();
			if (local == null || local.getCombatLevel() < combatLevel)
			{
				return false;
			}
		}
		for (Quest q : quests)
		{
			if (q.getState(client) != QuestState.FINISHED)
			{
				return false;
			}
		}
		return true;
	}

	/** e.g. "75 Slayer, Dragon Slayer II". Empty string if none. */
	public String describe()
	{
		List<String> parts = new ArrayList<>();
		if (slayerLevel > 1)
		{
			parts.add(slayerLevel + " Slayer");
		}
		if (combatLevel > 3)
		{
			parts.add(combatLevel + " Combat");
		}
		for (Quest q : quests)
		{
			parts.add(q.getName());
		}
		return String.join(", ", parts);
	}
}

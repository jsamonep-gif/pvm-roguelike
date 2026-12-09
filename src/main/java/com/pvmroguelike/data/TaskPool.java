package com.pvmroguelike.data;

import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.StageTask;
import com.pvmroguelike.model.TaskRequirements;
import com.pvmroguelike.model.TaskRisk;
import com.pvmroguelike.model.TaskTier;
import com.pvmroguelike.model.TaskType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.runelite.api.Quest;

/**
 * The task list for every bracket, plus path-choice generation.
 *
 * Rules for adding tasks:
 *  - IDs are permanent: BRACKET_TIER_NAME (e.g. VET_M_KURASK). Never rename or reuse one.
 *  - Every requirement must be checkable by the client (Slayer level, combat level, finished quests).
 *    Task-only Slayer bosses (Cerberus, Hydra, Kraken, Thermy, Sire, Grotesque Guardians) and key-gated
 *    bosses (Obor, Bryophyta) are deliberately excluded.
 *  - Every bracket's EARLY tier must keep at least one SAFE and one RISKY task with no requirements
 *    (the damage and loot tasks), so offers can never come up empty. A unit test enforces this.
 *
 * Description semantics (see {@link StageTask#describeObjective()}):
 *   KILL_COUNT   -> plural NPC noun, e.g. "Bloodveld"       => "Kill 15 Bloodveld"
 *   DAMAGE_DEALT -> trailing phrase, e.g. "to any monster"  => "Deal 1,500 damage to any monster"
 *   LOOT_VALUE   -> trailing phrase, e.g. "from any drops"  => "Loot 150K gp from any drops"
 *
 * NPC names must match {@code NPC#getName()} (case-insensitive).
 */
public final class TaskPool
{
	/** Chance the RISKY option comes from the newest unlocked tier (otherwise any unlocked tier). */
	private static final double RISKY_NEWEST_TIER_CHANCE = 0.75;
	/** Path options per stage: Safe, Risky and a wildcard. */
	public static final int CHOICE_COUNT = 3;

	private static final TaskRequirements NONE = TaskRequirements.NONE;
	private static final String[] WILDY_BOSSES = {
		"Callisto", "Venenatis", "Vet'ion", "Artio", "Spindel", "Calvar'ion"
	};
	private static final String[] REVENANTS = {
		"Revenant imp", "Revenant goblin", "Revenant pyrefiend", "Revenant hobgoblin", "Revenant cyclops",
		"Revenant hellhound", "Revenant demon", "Revenant ork", "Revenant dark beast", "Revenant knight",
		"Revenant dragon", "Revenant maledictus"
	};
	private static final String[] BARROWS = {
		"Ahrim the Blighted", "Dharok the Wretched", "Guthan the Infested",
		"Karil the Tainted", "Torag the Corrupted", "Verac the Defiled"
	};

	private static final Map<Bracket, List<StageTask>> POOL = new EnumMap<>(Bracket.class);

	static
	{
		// ============================================================== PRACTICE (testing on low-level accounts)
		register(Bracket.PRACTICE,
			// Early
			kill("PRC_E_CHICKEN", TaskTier.EARLY, TaskRisk.SAFE, "Coop Clearing", "Chickens", 5, 50, 0, NONE,
				"Chicken"),
			kill("PRC_E_COW", TaskTier.EARLY, TaskRisk.SAFE, "Pasture Patrol", "Cows", 5, 50, 0, NONE,
				"Cow", "Cow calf"),
			dmg("PRC_E_DAMAGE", TaskTier.EARLY, TaskRisk.SAFE, "Sparring", 150, 40),
			kill("PRC_E_GOBLIN", TaskTier.EARLY, TaskRisk.RISKY, "Goblin Raid", "Goblins", 8, 90, 0, NONE,
				"Goblin"),
			kill("PRC_E_MEN", TaskTier.EARLY, TaskRisk.RISKY, "Town Brawl", "Men/Women", 6, 90, 0, NONE,
				"Man", "Woman"),
			loot("PRC_E_LOOT", TaskTier.EARLY, TaskRisk.RISKY, "Pocket Change", 1_000, 80),
			// Mid
			kill("PRC_M_FROG", TaskTier.MID, TaskRisk.SAFE, "Swamp Hop", "Giant/Big frogs", 6, 70, 0, NONE,
				"Giant frog", "Big frog"),
			dmg("PRC_M_DAMAGE", TaskTier.MID, TaskRisk.SAFE, "Sparring II", 300, 60),
			kill("PRC_M_WARRIOR", TaskTier.MID, TaskRisk.RISKY, "Palace Guard Duty", "Al-Kharid warriors", 6, 120,
				0, NONE, "Al-Kharid warrior"),
			// Late
			kill("PRC_L_GUARD", TaskTier.LATE, TaskRisk.SAFE, "Watch Rotation", "Guards", 5, 90, 0, NONE,
				"Guard"),
			dmg("PRC_L_DAMAGE", TaskTier.LATE, TaskRisk.SAFE, "Sparring III", 500, 80),
			kill("PRC_L_HILLGIANT", TaskTier.LATE, TaskRisk.RISKY, "Giant Steps", "Hill Giants", 3, 160, 0, NONE,
				"Hill Giant")
		);

		// ============================================================== INITIATE
		register(Bracket.INITIATE,
			// Early
			kill("INI_E_GIANTS", TaskTier.EARLY, TaskRisk.SAFE, "Giant Cull", "Hill/Moss Giants", 12, 100, 0, NONE,
				"Hill Giant", "Moss giant"),
			kill("INI_E_CRAWLERS", TaskTier.EARLY, TaskRisk.SAFE, "Creepy Crawlies", "Cave crawlers", 15, 100, 0,
				TaskRequirements.slayer(10), "Cave crawler"),
			dmg("INI_E_DAMAGE", TaskTier.EARLY, TaskRisk.SAFE, "Warm-Up Bout", 500, 90),
			kill("INI_E_SCURRIUS", TaskTier.EARLY, TaskRisk.RISKY, "Sewer King", "Scurrius", 2, 200, 60, NONE,
				"Scurrius"),
			kill("INI_E_LESSER", TaskTier.EARLY, TaskRisk.RISKY, "Imp Season", "Lesser demons", 10, 190, 0, NONE,
				"Lesser demon"),
			loot("INI_E_LOOT", TaskTier.EARLY, TaskRisk.RISKY, "Scavenger", 150_000, 180),
			kill("INI_E_ICEGIANT", TaskTier.EARLY, TaskRisk.SAFE, "Frost Bite", "Ice giants", 12, 100, 0, NONE,
				"Ice giant"),
			dmg("INI_E_BRAWL", TaskTier.EARLY, TaskRisk.RISKY, "Brawler", 900, 170),
			// Mid
			kill("INI_M_BLOODVELD", TaskTier.MID, TaskRisk.SAFE, "Bloodveld Sweep", "Bloodveld", 15, 150, 0,
				TaskRequirements.slayer(50), "Bloodveld", "Mutated Bloodveld"),
			kill("INI_M_HELLHOUND", TaskTier.MID, TaskRisk.SAFE, "Hound Hunt", "Hellhounds", 12, 150, 0, NONE,
				"Hellhound"),
			dmg("INI_M_DAMAGE", TaskTier.MID, TaskRisk.SAFE, "Second Round", 800, 140),
			kill("INI_M_MOLE", TaskTier.MID, TaskRisk.RISKY, "Burrow Breaker", "Giant Moles", 2, 280, 60, NONE,
				"Giant Mole"),
			kill("INI_M_BARROWS", TaskTier.MID, TaskRisk.RISKY, "Crypt Raider", "Barrows Brothers", 6, 280, 90,
				TaskRequirements.quests(Quest.PRIEST_IN_PERIL), BARROWS),
			kill("INI_M_KBD", TaskTier.MID, TaskRisk.RISKY, "Dragon's Lair", "King Black Dragon", 2, 290, 60, NONE,
				"King Black Dragon"),
			kill("INI_M_GREENDRAG", TaskTier.MID, TaskRisk.RISKY, "Wild Greens", "Green dragons", 8, 270, 60, NONE,
				"Green dragon"),
			kill("INI_M_FANATIC", TaskTier.MID, TaskRisk.RISKY, "Faith Breaker", "Chaos Fanatic", 2, 280, 60, NONE,
				"Chaos Fanatic"),
			loot("INI_M_LOOT", TaskTier.MID, TaskRisk.RISKY, "Rummager", 250_000, 260),
			// Late
			kill("INI_L_GREATER", TaskTier.LATE, TaskRisk.SAFE, "Demon Hunter", "Greater demons", 12, 200, 0, NONE,
				"Greater demon"),
			kill("INI_L_ANKOU", TaskTier.LATE, TaskRisk.SAFE, "Restless Dead", "Ankou", 15, 190, 0, NONE,
				"Ankou"),
			dmg("INI_L_DAMAGE", TaskTier.LATE, TaskRisk.SAFE, "Final Round", 1_100, 180),
			kill("INI_L_SARACHNIS", TaskTier.LATE, TaskRisk.RISKY, "Web of Lies", "Sarachnis", 2, 360, 60, NONE,
				"Sarachnis"),
			loot("INI_L_LOOT", TaskTier.LATE, TaskRisk.RISKY, "Treasure Seeker", 400_000, 340),
			kill("INI_L_ARCHAEO", TaskTier.LATE, TaskRisk.RISKY, "Dig Site Dispute", "Crazy Archaeologist", 3, 350,
				60, NONE, "Crazy archaeologist"),
			dmg("INI_L_BRAWL", TaskTier.LATE, TaskRisk.RISKY, "Main Event", 1_800, 330)
		);

		// ============================================================== VETERAN
		register(Bracket.VETERAN,
			// Early
			kill("VET_E_FIREGIANT", TaskTier.EARLY, TaskRisk.SAFE, "Firestarter", "Fire giants", 20, 110, 0, NONE,
				"Fire giant"),
			kill("VET_E_DUSTDEVIL", TaskTier.EARLY, TaskRisk.SAFE, "Dust Storm", "Dust devils", 25, 120, 0,
				TaskRequirements.slayer(65), "Dust devil"),
			dmg("VET_E_DAMAGE", TaskTier.EARLY, TaskRisk.SAFE, "Heavy Hitter", 900, 100),
			kill("VET_E_MOLE", TaskTier.EARLY, TaskRisk.RISKY, "Mole Patrol", "Giant Moles", 4, 230, 60, NONE,
				"Giant Mole"),
			kill("VET_E_SARACHNIS", TaskTier.EARLY, TaskRisk.RISKY, "Web of Lies", "Sarachnis", 3, 240, 60, NONE,
				"Sarachnis"),
			loot("VET_E_LOOT", TaskTier.EARLY, TaskRisk.RISKY, "Fortune Hunter", 600_000, 220),
			kill("VET_E_KALPHITE", TaskTier.EARLY, TaskRisk.SAFE, "Soldier Ants", "Kalphite soldiers", 15, 120, 0,
				NONE, "Kalphite Soldier"),
			dmg("VET_E_BRAWL", TaskTier.EARLY, TaskRisk.RISKY, "Bruiser", 1_600, 200),
			// Mid
			kill("VET_M_KURASK", TaskTier.MID, TaskRisk.SAFE, "Leaf Cutter", "Kurask", 20, 160, 0,
				TaskRequirements.slayer(70), "Kurask"),
			kill("VET_M_GARGOYLE", TaskTier.MID, TaskRisk.SAFE, "Gargoyle Smash", "Gargoyles", 20, 160, 0,
				TaskRequirements.slayer(75), "Gargoyle"),
			dmg("VET_M_DAMAGE", TaskTier.MID, TaskRisk.SAFE, "Heavier Hitter", 1_400, 150),
			kill("VET_M_GREATER", TaskTier.MID, TaskRisk.SAFE, "Demon Hunter", "Greater demons", 15, 160, 0, NONE,
				"Greater demon"),
			kill("VET_M_KQ", TaskTier.MID, TaskRisk.RISKY, "Hive Queen", "Kalphite Queen", 2, 320, 90, NONE,
				"Kalphite Queen"),
			kill("VET_M_BARROWS", TaskTier.MID, TaskRisk.RISKY, "Crypt Raider", "Barrows Brothers", 6, 300, 60,
				TaskRequirements.quests(Quest.PRIEST_IN_PERIL), BARROWS),
			kill("VET_M_ZULRAH", TaskTier.MID, TaskRisk.RISKY, "Serpent Shrine", "Zulrah", 2, 320, 90,
				TaskRequirements.quests(Quest.REGICIDE), "Zulrah"),
			kill("VET_M_SCORPIA", TaskTier.MID, TaskRisk.RISKY, "Scorpion Queen", "Scorpia", 2, 320, 90, NONE,
				"Scorpia"),
			loot("VET_M_LOOT", TaskTier.MID, TaskRisk.RISKY, "Rich Pickings", 1_000_000, 300),
			// Late
			kill("VET_L_NECH", TaskTier.LATE, TaskRisk.SAFE, "Nech Burst", "Nechryael", 25, 210, 0,
				TaskRequirements.slayer(80), "Nechryael", "Greater Nechryael"),
			kill("VET_L_BLACKDEMON", TaskTier.LATE, TaskRisk.SAFE, "Shadow Hunt", "Black demons", 15, 200, 0, NONE,
				"Black demon"),
			dmg("VET_L_DAMAGE", TaskTier.LATE, TaskRisk.SAFE, "Heaviest Hitter", 1_800, 190),
			kill("VET_L_VORKATH", TaskTier.LATE, TaskRisk.RISKY, "Dragonslayer", "Vorkath", 2, 380, 90,
				TaskRequirements.quests(Quest.DRAGON_SLAYER_II), "Vorkath"),
			kill("VET_L_KBD", TaskTier.LATE, TaskRisk.RISKY, "Dragon's Lair", "King Black Dragon", 3, 360, 60, NONE,
				"King Black Dragon"),
			loot("VET_L_LOOT", TaskTier.LATE, TaskRisk.RISKY, "Big Score", 1_500_000, 350),
			kill("VET_L_CHAOSELE", TaskTier.LATE, TaskRisk.RISKY, "Elemental Chaos", "Chaos Elemental", 2, 370, 90,
				NONE, "Chaos Elemental"),
			kill("VET_L_REVENANT", TaskTier.LATE, TaskRisk.RISKY, "Restless Spirits", "Revenants", 12, 360, 60, NONE,
				REVENANTS),
			dmg("VET_L_BRAWL", TaskTier.LATE, TaskRisk.RISKY, "Heavyweight", 3_000, 340)
		);

		// ============================================================== GRANDMASTER
		register(Bracket.GRANDMASTER,
			// Early
			kill("GM_E_ABYSSAL", TaskTier.EARLY, TaskRisk.SAFE, "Abyssal Purge", "Abyssal demons", 30, 130, 0,
				TaskRequirements.slayer(85), "Abyssal demon"),
			kill("GM_E_GARGOYLE", TaskTier.EARLY, TaskRisk.SAFE, "Gargoyle Smash", "Gargoyles", 25, 130, 0,
				TaskRequirements.slayer(75), "Gargoyle"),
			dmg("GM_E_DAMAGE", TaskTier.EARLY, TaskRisk.SAFE, "Relentless", 1_400, 120),
			kill("GM_E_ZULRAH", TaskTier.EARLY, TaskRisk.RISKY, "Serpent Shrine", "Zulrah", 3, 280, 90,
				TaskRequirements.quests(Quest.REGICIDE), "Zulrah"),
			kill("GM_E_VORKATH", TaskTier.EARLY, TaskRisk.RISKY, "Dragonslayer", "Vorkath", 3, 280, 90,
				TaskRequirements.quests(Quest.DRAGON_SLAYER_II), "Vorkath"),
			kill("GM_E_KQ", TaskTier.EARLY, TaskRisk.RISKY, "Hive Queen", "Kalphite Queen", 3, 270, 90, NONE,
				"Kalphite Queen"),
			loot("GM_E_LOOT", TaskTier.EARLY, TaskRisk.RISKY, "High Roller", 3_000_000, 260),
			kill("GM_E_BRUTALBLACK", TaskTier.EARLY, TaskRisk.SAFE, "Brutal Force", "Brutal black dragons", 10, 140,
				0, NONE, "Brutal black dragon"),
			dmg("GM_E_BRAWL", TaskTier.EARLY, TaskRisk.RISKY, "Onslaught", 2_400, 240),
			// Mid
			kill("GM_M_SMOKEDEVIL", TaskTier.MID, TaskRisk.SAFE, "Smoke Out", "Smoke devils", 30, 180, 0,
				TaskRequirements.slayer(93), "Smoke devil"),
			kill("GM_M_DRAKE", TaskTier.MID, TaskRisk.SAFE, "Drake Hunt", "Drakes", 20, 180, 0,
				TaskRequirements.slayer(84), "Drake"),
			dmg("GM_M_DAMAGE", TaskTier.MID, TaskRisk.SAFE, "Unrelenting", 2_000, 170),
			kill("GM_M_MUSPAH", TaskTier.MID, TaskRisk.RISKY, "Phantom Menace", "Phantom Muspah", 2, 340, 90,
				TaskRequirements.quests(Quest.SECRETS_OF_THE_NORTH), "Phantom Muspah"),
			kill("GM_M_VARDORVIS", TaskTier.MID, TaskRisk.RISKY, "Blade Dancer", "Vardorvis", 2, 340, 90,
				TaskRequirements.quests(Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE), "Vardorvis"),
			kill("GM_M_WILDY", TaskTier.MID, TaskRisk.RISKY, "Wilderness Hunt", "wilderness bosses", 2, 340, 60,
				NONE, WILDY_BOSSES),
			loot("GM_M_LOOT", TaskTier.MID, TaskRisk.RISKY, "Windfall", 5_000_000, 320),
			// Late
			kill("GM_L_DARKBEAST", TaskTier.LATE, TaskRisk.SAFE, "Into the Dark", "Dark beasts", 15, 240, 0,
				TaskRequirements.slayer(90).andQuests(Quest.MOURNINGS_END_PART_II), "Dark beast"),
			kill("GM_L_TORMENTED", TaskTier.LATE, TaskRisk.SAFE, "Torment", "Tormented Demons", 8, 240, 0,
				TaskRequirements.quests(Quest.WHILE_GUTHIX_SLEEPS), "Tormented Demon"),
			dmg("GM_L_DAMAGE", TaskTier.LATE, TaskRisk.SAFE, "Unstoppable", 2_600, 220),
			kill("GM_L_NECH", TaskTier.LATE, TaskRisk.SAFE, "Nech Burst", "Nechryael", 30, 230, 0,
				TaskRequirements.slayer(80), "Nechryael", "Greater Nechryael"),
			kill("GM_L_WILDY", TaskTier.LATE, TaskRisk.RISKY, "Wilderness Reign", "wilderness bosses", 4, 420, 90,
				NONE, WILDY_BOSSES),
			kill("GM_L_ARAXXOR", TaskTier.LATE, TaskRisk.RISKY, "Brood Mother", "Araxxor", 2, 420, 90,
				TaskRequirements.slayer(92), "Araxxor"),
			kill("GM_L_DUKE", TaskTier.LATE, TaskRisk.RISKY, "Rude Awakening", "Duke Sucellus", 2, 420, 90,
				TaskRequirements.quests(Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE), "Duke Sucellus"),
			loot("GM_L_LOOT", TaskTier.LATE, TaskRisk.RISKY, "Jackpot", 8_000_000, 400),
			dmg("GM_L_BRAWL", TaskTier.LATE, TaskRisk.RISKY, "Annihilation", 4_200, 380)
		);
	}

	private TaskPool()
	{
	}

	public static List<StageTask> templatesFor(Bracket bracket)
	{
		return Collections.unmodifiableList(POOL.getOrDefault(bracket, Collections.emptyList()));
	}

	/** Every task in every bracket (for tests and a future published ranked list). */
	public static List<StageTask> allTemplates()
	{
		List<StageTask> all = new ArrayList<>();
		POOL.values().forEach(all::addAll);
		return all;
	}

	/**
	 * Generate 3 distinct, stage-scaled choices: one SAFE, one RISKY and a wildcard of either risk.
	 *
	 * - Only tasks whose tier is unlocked at {@code stage} and that pass {@code eligible} are considered.
	 * - The RISKY option usually comes from the newest unlocked tier that has an eligible risky task.
	 * - The SAFE option is drawn from any unlocked tier, so there's always a fallback.
	 * - The wildcard prefers a task type (kill/damage/loot) the other two do not already offer.
	 *
	 * @param excludeIds task IDs to avoid if possible (the previous offer, so rerolls feel fresh)
	 * @param eligible   requirement check (client thread); use {@code t -> true} to skip
	 */
	public static List<StageTask> generateChoices(Bracket bracket, int stage, Random random, Set<String> excludeIds,
		Predicate<StageTask> eligible)
	{
		List<StageTask> unlocked = templatesFor(bracket).stream()
			.filter(t -> t.getTier().isUnlockedAt(stage))
			.collect(Collectors.toList());

		List<StageTask> available = unlocked.stream().filter(eligible).collect(Collectors.toList());
		if (available.isEmpty())
		{
			// Should be impossible (early damage/loot tasks have no requirements), but never offer nothing.
			available = unlocked.stream().filter(t -> t.getRequirements().isEmpty()).collect(Collectors.toList());
		}

		List<StageTask> fresh = available.stream()
			.filter(t -> !excludeIds.contains(t.getId()))
			.collect(Collectors.toList());
		List<StageTask> source = hasBothRisks(fresh) ? fresh : available;

		List<StageTask> safe = source.stream().filter(t -> t.getRisk() == TaskRisk.SAFE).collect(Collectors.toList());
		List<StageTask> risky = source.stream().filter(t -> t.getRisk() == TaskRisk.RISKY).collect(Collectors.toList());

		List<StageTask> picks = new ArrayList<>(CHOICE_COUNT);
		if (!safe.isEmpty() && !risky.isEmpty())
		{
			picks.add(safe.get(random.nextInt(safe.size())));
			picks.add(pickRisky(risky, random));
		}
		else
		{
			List<StageTask> shuffled = new ArrayList<>(source);
			Collections.shuffle(shuffled, random);
			picks.addAll(shuffled.subList(0, Math.min(2, shuffled.size())));
		}

		// Third option: a wildcard of either risk, preferring a task type not already on offer.
		StageTask wildcard = pickWildcard(source, picks, random);
		if (wildcard == null && source != available)
		{
			wildcard = pickWildcard(available, picks, random);
		}
		if (wildcard != null)
		{
			picks.add(wildcard);
		}

		return picks.stream().map(t -> t.scaledFor(stage)).collect(Collectors.toList());
	}

	private static StageTask pickWildcard(List<StageTask> source, List<StageTask> picks, Random random)
	{
		Set<String> taken = picks.stream().map(StageTask::getId).collect(Collectors.toSet());
		Set<TaskType> shownTypes = picks.stream().map(StageTask::getType).collect(Collectors.toSet());
		List<StageTask> rest = source.stream()
			.filter(t -> !taken.contains(t.getId()))
			.collect(Collectors.toList());
		if (rest.isEmpty())
		{
			return null;
		}
		List<StageTask> newType = rest.stream()
			.filter(t -> !shownTypes.contains(t.getType()))
			.collect(Collectors.toList());
		List<StageTask> from = newType.isEmpty() ? rest : newType;
		return from.get(random.nextInt(from.size()));
	}

	private static StageTask pickRisky(List<StageTask> risky, Random random)
	{
		Optional<TaskTier> newest = risky.stream().map(StageTask::getTier).max(Comparator.naturalOrder());
		if (newest.isPresent() && random.nextDouble() < RISKY_NEWEST_TIER_CHANCE)
		{
			List<StageTask> top = risky.stream()
				.filter(t -> t.getTier() == newest.get())
				.collect(Collectors.toList());
			return top.get(random.nextInt(top.size()));
		}
		return risky.get(random.nextInt(risky.size()));
	}

	private static boolean hasBothRisks(List<StageTask> tasks)
	{
		boolean safe = false;
		boolean risky = false;
		for (StageTask t : tasks)
		{
			safe |= t.getRisk() == TaskRisk.SAFE;
			risky |= t.getRisk() == TaskRisk.RISKY;
		}
		return safe && risky;
	}

	// ------------------------------------------------------------------ builders

	private static void register(Bracket bracket, StageTask... tasks)
	{
		POOL.put(bracket, Collections.unmodifiableList(Arrays.asList(tasks)));
	}

	private static StageTask kill(String id, TaskTier tier, TaskRisk risk, String name, String noun, long count,
		int points, int timeMod, TaskRequirements req, String... npcNames)
	{
		return new StageTask(id, name, noun, TaskType.KILL_COUNT, risk, bracketFromId(id), tier, req,
			Arrays.asList(npcNames), count, points, timeMod);
	}

	private static StageTask dmg(String id, TaskTier tier, TaskRisk risk, String name, long amount, int points)
	{
		return new StageTask(id, name, "to any monster", TaskType.DAMAGE_DEALT, risk, bracketFromId(id), tier,
			NONE, Collections.emptyList(), amount, points, 0);
	}

	private static StageTask loot(String id, TaskTier tier, TaskRisk risk, String name, long gp, int points)
	{
		return new StageTask(id, name, "from any drops", TaskType.LOOT_VALUE, risk, bracketFromId(id), tier,
			NONE, Collections.emptyList(), gp, points, 0);
	}

	/** IDs are prefixed with the bracket, so the bracket can't be mislabelled. */
	private static Bracket bracketFromId(String id)
	{
		if (id.startsWith("PRC_"))
		{
			return Bracket.PRACTICE;
		}
		if (id.startsWith("INI_"))
		{
			return Bracket.INITIATE;
		}
		if (id.startsWith("VET_"))
		{
			return Bracket.VETERAN;
		}
		if (id.startsWith("GM_"))
		{
			return Bracket.GRANDMASTER;
		}
		throw new IllegalArgumentException("Task ID must start with a bracket prefix: " + id);
	}
}

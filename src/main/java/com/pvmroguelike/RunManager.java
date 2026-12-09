package com.pvmroguelike;

import com.pvmroguelike.achievements.Achievement;
import com.pvmroguelike.achievements.AchievementManager;
import com.pvmroguelike.data.TaskPool;
import com.pvmroguelike.data.WeeklySeed;
import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.Card;
import com.pvmroguelike.model.CardEffect;
import com.pvmroguelike.model.CardRarity;
import com.pvmroguelike.model.CombatStyle;
import com.pvmroguelike.model.LoadoutTier;
import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRecord;
import com.pvmroguelike.model.RunRules;
import com.pvmroguelike.model.RunState;
import com.pvmroguelike.model.StageResult;
import com.pvmroguelike.model.StageTask;
import com.pvmroguelike.model.TaskRisk;
import com.pvmroguelike.model.TaskType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Skill;

/**
 * The roguelike state machine.
 *
 * Threading: every mutating method is called on the RuneLite client thread (event handlers, or
 * {@code clientThread.invokeLater} from Swing buttons). Getters are synchronized so the Swing panel
 * and overlay can read a consistent view.
 *
 * Randomness: each run has a seed (the shared weekly seed for leaderboard runs). Every offer draws from its
 * own sub-seed (per stage, per reroll), so two players on the same seed who make the same choices see the
 * same offers, regardless of anything else they did.
 */
@Slf4j
@Singleton
public class RunManager
{
	private static final double SECONDS_PER_TICK = 0.6;
	private static final int ABSOLUTE_MIN_STAGE_SECONDS = 30;
	private static final int DRAFT_SIZE = 3;
	/** Head Start never completes a task outright. */
	private static final double MAX_HEAD_START = 0.9;

	private final Client client;
	private final LoadoutEvaluator loadoutEvaluator;
	private final RoguelikeConfig config;
	private final RunHistory runHistory;
	private final AchievementManager achievements;
	private final Random seedSource = new Random();

	/** Whether this run's events count toward achievements, and into which save. */
	private enum AchievementMode
	{
		OFF, REAL, TEST
	}

	// ---- run identity / rules (fixed at run start)
	private RunRules rules;
	private long runSeed;
	private String weekId;
	private String playerName;

	// ---- run state
	private RunState state = RunState.IDLE;
	private Bracket bracket;
	private int stage;
	private int rerollsThisStage;
	private long totalScore;
	private List<StageTask> pathChoices = Collections.emptyList();
	private StageTask currentTask;
	private List<Card> draftChoices = Collections.emptyList();
	private final List<Card> activeCards = new ArrayList<>();
	private final List<StageResult> results = new ArrayList<>();
	private int secondWindCharges;
	private int rerollTokens;
	private int chronoBonusSeconds;
	private int timePenaltySeconds;
	private double curseBonus;
	private double pendingHeadStart;
	private int bloodlustHalves;
	private double damageRemainder;
	/** Combat styles that end the run (Style Lock / One Style). */
	private final Set<CombatStyle> bannedStyles = EnumSet.noneOf(CombatStyle.class);
	/** Extra text shown next to an owned card, e.g. "no Magic". */
	private final Map<Card, String> cardNotes = new EnumMap<>(Card.class);

	// ---- achievement tracking (per run)
	private AchievementMode achievementMode = AchievementMode.OFF;
	private int stagesWithThreeCurses;
	private int riskyStreak;
	private final Set<TaskType> typesCleared = EnumSet.noneOf(TaskType.class);
	private boolean prepDebtEver;
	private boolean secondWindSavedThisStage;
	private boolean currentIsWildcard;
	/** Inventory slots used when the Expedition embarked (Light Packer). */
	private int embarkItemCount = Integer.MAX_VALUE;
	private int noFoodStreak;
	private boolean reliefDrafted;

	// ---- Expedition
	/** True once the first path is chosen: from then on the bank is locked in Expedition runs. */
	private boolean embarked;
	private int pendingScavenger;
	private boolean scavengerActive;
	private int stageTicksRemaining;
	private int stageTicksTotal;
	private LoadoutTier lastLockedTier;
	private String gameOverReason;
	private String statusMessage;
	private RunRecord lastRecord;
	private boolean lastRecordWasBest;

	// ---- prep clock (real time, CHOOSING_PATH only; drafting is free)
	private long prepStartedAtNanos;
	private int lastPrepDebtSeconds;

	// ---- kill attribution (NPC indices this player has hit during the stage)
	private final Set<Integer> engagedNpcs = new HashSet<>();
	private final Set<Integer> countedKills = new HashSet<>();

	/** Bumped whenever the panel's action area needs rebuilding (state / choices change). */
	private int structureVersion;

	private Runnable changeListener = () -> { };
	private Consumer<String> announcer = s -> { };

	@Inject
	public RunManager(Client client, LoadoutEvaluator loadoutEvaluator, RoguelikeConfig config, RunHistory runHistory,
		AchievementManager achievements)
	{
		this.client = client;
		this.loadoutEvaluator = loadoutEvaluator;
		this.config = config;
		this.runHistory = runHistory;
		this.achievements = achievements;
		this.rules = RunRules.fromConfig(config);
	}

	public void setChangeListener(Runnable listener)
	{
		this.changeListener = listener == null ? () -> { } : listener;
	}

	public void setAnnouncer(Consumer<String> announcer)
	{
		this.announcer = announcer == null ? s -> { } : announcer;
	}

	// =====================================================================================
	// Lifecycle actions (client thread)
	// =====================================================================================

	/** IDLE/GAME_OVER -> CHOOSING_PATH. Client thread only. */
	public synchronized boolean startRun()
	{
		Player local = client.getLocalPlayer();
		if (local == null)
		{
			statusMessage = "Log in to start a run.";
			notifyChange(true);
			return false;
		}

		int combat = local.getCombatLevel();
		int slayer = client.getRealSkillLevel(Skill.SLAYER);
		boolean ranked = config.rankedRun();

		resetFields();
		rules = (ranked ? RunRules.RANKED : RunRules.fromConfig(config)).withMode(config.runMode());
		loadoutEvaluator.setForceGearOnly(rules.isInventoryGearOnly());
		playerName = local.getName();

		// Leaderboard runs always auto-detect the bracket; the override is a testing tool.
		RoguelikeConfig.BracketOverride override = config.bracketOverride();
		bracket = ranked || override == RoguelikeConfig.BracketOverride.AUTO
			? Bracket.detect(combat, slayer)
			: Bracket.valueOf(override.name());

		if (ranked)
		{
			weekId = WeeklySeed.weekId(Instant.now());
			runSeed = WeeklySeed.seedFor(weekId, bracket, rules.getModeOrStandard());
		}
		else
		{
			weekId = null;
			runSeed = seedSource.nextLong();
		}

		if (ranked)
		{
			achievementMode = AchievementMode.REAL;
		}
		else if (config.testAchievements())
		{
			achievementMode = AchievementMode.TEST;
		}
		else
		{
			achievementMode = bracket == Bracket.PRACTICE ? AchievementMode.OFF : AchievementMode.REAL;
		}

		stage = 1;
		loadoutEvaluator.recalculate();
		loadoutEvaluator.resetPeak();

		generatePathChoices(Collections.emptySet());
		enterChoosingPath();
		String modeName = rules.isExpedition() ? "Expedition" : "Run";
		statusMessage = (ranked ? "Leaderboard " + modeName.toLowerCase() + " (week " + weekId + ")" : modeName)
			+ " started as " + bracket.getDisplayName() + " (Cb " + combat + ", Slayer " + slayer + ")."
			+ (rules.isExpedition() ? " Pack your bag: the bank locks when you choose your first path." : "");
		announcer.accept(statusMessage);
		notifyChange(true);
		return true;
	}

	/** CHOOSING_PATH -> IN_STAGE. */
	public synchronized void choosePath(int index)
	{
		if (state != RunState.CHOOSING_PATH || index < 0 || index >= pathChoices.size())
		{
			return;
		}

		currentTask = pathChoices.get(index);
		currentIsWildcard = index == 2;
		secondWindSavedThisStage = false;
		lastPrepDebtSeconds = computePrepDebtSeconds();
		prepDebtEver |= lastPrepDebtSeconds > 0;
		if (!embarked)
		{
			embarkItemCount = loadoutEvaluator.getInventoryItemCount();
		}
		embarked = true;
		scavengerActive = false;
		if (pendingScavenger > 0 && currentTask.getType() == TaskType.LOOT_VALUE)
		{
			pendingScavenger--;
			scavengerActive = true;
		}
		int seconds = Math.max(ABSOLUTE_MIN_STAGE_SECONDS, computeStageSeconds(currentTask) - lastPrepDebtSeconds);
		stageTicksTotal = (int) Math.ceil(seconds / SECONDS_PER_TICK);
		stageTicksRemaining = stageTicksTotal;
		engagedNpcs.clear();
		countedKills.clear();
		bloodlustHalves = 0;
		damageRemainder = 0;
		if (pendingHeadStart > 0)
		{
			double frac = Math.min(MAX_HEAD_START, pendingHeadStart);
			currentTask.addProgress(Math.min(currentTask.getTarget() - 1, Math.round(currentTask.getTarget() * frac)));
			pendingHeadStart = 0;
		}

		// Seed the peak with what the player walks in with.
		loadoutEvaluator.recalculate();
		loadoutEvaluator.capturePeak();

		state = RunState.IN_STAGE;
		statusMessage = "Stage " + stage + ": " + currentTask.describeObjective();
		String debtNote = lastPrepDebtSeconds > 0 ? ", -" + formatTime(lastPrepDebtSeconds) + " prep debt" : "";
		announcer.accept(statusMessage + " (" + formatTime(seconds) + debtNote + ")");
		notifyChange(true);
	}

	/** Spend a reroll token to regenerate path choices. */
	public synchronized void rerollPaths()
	{
		if (state != RunState.CHOOSING_PATH || rerollTokens <= 0)
		{
			return;
		}
		rerollTokens--;
		rerollsThisStage++;
		Set<String> previous = new HashSet<>();
		for (StageTask t : pathChoices)
		{
			previous.add(t.getId());
		}
		generatePathChoices(previous);
		statusMessage = "Paths rerolled. " + rerollTokens + " token(s) left.";
		notifyChange(true);
	}

	/** DRAFTING -> CHOOSING_PATH (next stage). */
	public synchronized void pickCard(int index)
	{
		if (state != RunState.DRAFTING || index < 0 || index >= draftChoices.size())
		{
			return;
		}

		Card card = draftChoices.get(index);
		activeCards.add(card);
		curseBonus += card.getMultiplierBonus();

		switch (card.getEffect())
		{
			case CHRONO:
				chronoBonusSeconds += (int) card.getValue();
				break;
			case SECOND_WIND:
				secondWindCharges++;
				break;
			case REROLL:
				rerollTokens += (int) card.getValue();
				break;
			case HEAD_START:
				pendingHeadStart += card.getValue();
				break;
			case GLASS_CANNON:
				timePenaltySeconds += (int) card.getValue();
				break;
			case SCAVENGER:
				pendingScavenger++;
				break;
			case STYLE_LOCK:
			{
				CombatStyle banned = seededStyle();
				bannedStyles.add(banned);
				cardNotes.put(card, "no " + banned.getDisplayName());
				break;
			}
			case ONE_STYLE:
			{
				CombatStyle allowed = seededStyle();
				for (CombatStyle s : CombatStyle.values())
				{
					if (s != allowed)
					{
						bannedStyles.add(s);
					}
				}
				cardNotes.put(card, allowed.getDisplayName() + " only");
				break;
			}
			default:
				// Loadout, loot, damage and kill effects are read when needed; other curses by event handlers.
				break;
		}
		applyLoadoutModifiers();
		trackDraft(card);

		stage++;
		rerollsThisStage = 0;
		generatePathChoices(Collections.emptySet());
		enterChoosingPath();
		String note = cardNotes.get(card);
		statusMessage = "Drafted " + card.getFullName() + (note == null ? "" : " - " + note) + ". Choose your Stage "
			+ stage + " path.";
		announcer.accept(statusMessage);
		notifyChange(true);
	}

	/** Any active state -> GAME_OVER. */
	public synchronized void abandonRun()
	{
		if (state.isRunActive())
		{
			gameOver("Run abandoned.");
		}
	}

	/** GAME_OVER -> IDLE. */
	public synchronized void resetToIdle()
	{
		resetFields();
		state = RunState.IDLE;
		notifyChange(true);
	}

	// =====================================================================================
	// Event inputs (client thread)
	// =====================================================================================

	public synchronized void onGameTick()
	{
		if (state == RunState.CHOOSING_PATH)
		{
			if (rules.isAutoPickAtCap() && isPrepDebtCapped())
			{
				autoPickSafePath();
			}
			else
			{
				notifyChange(false); // refresh the prep countdown
			}
			return;
		}
		if (state != RunState.IN_STAGE)
		{
			return;
		}
		stageTicksRemaining--;
		if (stageTicksRemaining <= 0)
		{
			stageTicksRemaining = 0;
			gameOver("Time expired on Stage " + stage + ".");
			return;
		}
		notifyChange(false);
	}

	public synchronized void onLocalPlayerDeath()
	{
		if (state != RunState.IN_STAGE)
		{
			return;
		}
		if (secondWindCharges > 0)
		{
			secondWindCharges--;
			activeCards.remove(Card.SECOND_WIND);
			secondWindSavedThisStage = true;
			statusMessage = "Second Wind consumed! The run continues.";
			announcer.accept(statusMessage);
			notifyChange(true);
			return;
		}
		gameOver("You died on Stage " + stage + ".");
	}

	/** Logging out mid-stage would freeze the tick-based timer, so it ends the run (if the rules say so). */
	public synchronized void onLoggedOut()
	{
		if (state == RunState.IN_STAGE && rules.isFailOnLogout())
		{
			gameOver("Logged out during Stage " + stage + ".");
		}
	}

	/** A curse rule was broken. Only ends the run if a card with that effect is owned. */
	public synchronized void onCurseViolation(CardEffect effect, String what)
	{
		if (!state.isRunActive())
		{
			return;
		}
		for (Card c : activeCards)
		{
			if (c.getEffect() == effect)
			{
				gameOver(c.getDisplayName() + " broken: " + what);
				return;
			}
		}
	}

	// ------------------------------------------------------------------ Expedition

	/** True while an Expedition run is past packing: banking, trading and resting now end it. */
	public synchronized boolean isExpeditionLocked()
	{
		return rules.isExpedition() && embarked && state.isRunActive();
	}

	/** True while an Expedition is in its packing phase (bank open, no clock). */
	public synchronized boolean isPacking()
	{
		return rules.isExpedition() && !embarked && state == RunState.CHOOSING_PATH;
	}

	/** A bank, deposit box or group storage opened. A Supply Cache covers one visit. */
	public synchronized void onBankOpened(String what)
	{
		if (!isExpeditionLocked())
		{
			return;
		}
		if (activeCards.remove(Card.SUPPLY_CACHE))
		{
			statusMessage = "Supply Cache used: " + what + " opened.";
			announcer.accept(statusMessage);
			notifyChange(true);
			return;
		}
		gameOver("Expedition broken: " + what + " opened.");
	}

	/** Grand Exchange, trade, house storage or a servant's bank trip. Nothing excuses these. */
	public synchronized void onExpeditionViolation(String what)
	{
		if (isExpeditionLocked())
		{
			gameOver("Expedition broken: " + what);
		}
	}

	/** Clicked to drink from a restoration pool. A Sanctuary covers one use. */
	public synchronized void onPoolUsed()
	{
		if (!isExpeditionLocked())
		{
			return;
		}
		if (activeCards.remove(Card.SANCTUARY))
		{
			statusMessage = "Sanctuary used: rest well.";
			announcer.accept(statusMessage);
			notifyChange(true);
			return;
		}
		gameOver("Expedition broken: you rested at a restoration pool.");
	}

	/** Ate food (Rationing costs time). Fasting is handled as a curse violation by the plugin. */
	public synchronized void onFoodEaten()
	{
		if (state != RunState.IN_STAGE || !has(CardEffect.RATIONING))
		{
			return;
		}
		int ticks = (int) Math.ceil(strongest(CardEffect.RATIONING) / SECONDS_PER_TICK);
		stageTicksRemaining = Math.max(1, stageTicksRemaining - ticks);
		notifyChange(false);
	}

	public synchronized RunMode getRunMode()
	{
		return rules.getModeOrStandard();
	}

	/** Combat XP gained in a style while fighting (Style Lock / One Style). */
	public synchronized void onCombatStyleUsed(CombatStyle style)
	{
		if (state == RunState.IN_STAGE && bannedStyles.contains(style))
		{
			CardEffect effect = has(CardEffect.ONE_STYLE) ? CardEffect.ONE_STYLE : CardEffect.STYLE_LOCK;
			onCurseViolation(effect, style.getDisplayName() + " used.");
		}
	}

	/** Called each tick with the player's prayer state (No Overheads / Faithless). */
	public synchronized void onPrayers(boolean anyActive, boolean overheadActive)
	{
		if (anyActive)
		{
			onCurseViolation(CardEffect.FAITHLESS, "a prayer was activated.");
		}
		if (overheadActive)
		{
			onCurseViolation(CardEffect.NO_OVERHEADS, "a protection prayer was activated.");
		}
	}

	/** True if the run owns a curse that needs per-tick prayer checks. */
	public synchronized boolean needsPrayerChecks()
	{
		return state == RunState.IN_STAGE && (has(CardEffect.FAITHLESS) || has(CardEffect.NO_OVERHEADS));
	}

	/** Local player's hitsplat landed on an NPC. */
	public synchronized void onDamageDealt(NPC npc, int amount)
	{
		if (state != RunState.IN_STAGE || npc == null)
		{
			return;
		}
		engagedNpcs.add(npc.getIndex());
		if (amount > 0 && currentTask.getType() == TaskType.DAMAGE_DEALT && currentTask.matchesTarget(npc.getName()))
		{
			double counted = amount * Math.max(1.0, strongest(CardEffect.DAMAGE_BOOST)) + damageRemainder;
			long whole = (long) Math.floor(counted);
			damageRemainder = counted - whole;
			currentTask.addProgress(whole);
			checkStageComplete();
		}
	}

	/** Mark an NPC as engaged without damage (e.g. the player is interacting with it). */
	public synchronized void onNpcEngaged(NPC npc)
	{
		if (state == RunState.IN_STAGE && npc != null)
		{
			engagedNpcs.add(npc.getIndex());
		}
	}

	/** NPC died (ActorDeath, or NpcDespawned with isDead()). De-duplicated per NPC index. */
	public synchronized void onNpcDeath(NPC npc)
	{
		if (state != RunState.IN_STAGE || npc == null)
		{
			return;
		}
		int idx = npc.getIndex();
		if (!engagedNpcs.contains(idx) || !countedKills.add(idx))
		{
			return;
		}
		if (currentTask.getType() != TaskType.KILL_COUNT)
		{
			return;
		}
		if (currentTask.matchesTarget(npc.getName()))
		{
			currentTask.addProgress(1);
			checkStageComplete();
		}
		else if (has(CardEffect.BLOODLUST) && ++bloodlustHalves % 2 == 0)
		{
			currentTask.addProgress(1);
			checkStageComplete();
		}
	}

	/** Clean up tracking once an NPC leaves the scene (indices get reused). */
	public synchronized void onNpcDespawned(NPC npc)
	{
		if (npc == null)
		{
			return;
		}
		if (npc.isDead())
		{
			onNpcDeath(npc);
		}
		engagedNpcs.remove(npc.getIndex());
		countedKills.remove(npc.getIndex());
	}

	public synchronized void onLootReceived(String npcName, long gpValue)
	{
		if (state != RunState.IN_STAGE || gpValue <= 0)
		{
			return;
		}
		if (currentTask.getType() == TaskType.LOOT_VALUE && currentTask.matchesTarget(npcName))
		{
			double factor = Math.max(1.0, strongest(CardEffect.LOOT_BOOST)) * (scavengerActive ? 2.0 : 1.0);
			long counted = Math.round(gpValue * factor);
			currentTask.addProgress(counted);
			checkStageComplete();
		}
	}

	/** Loadout changed. Evaluator has already recalculated; capture peak only mid-stage. */
	public synchronized void onLoadoutChanged()
	{
		if (state == RunState.IN_STAGE)
		{
			loadoutEvaluator.capturePeak();
		}
		notifyChange(false);
	}

	// =====================================================================================
	// Dev tools (testing only; disabled in leaderboard runs)
	// =====================================================================================

	private boolean devToolsAllowed()
	{
		boolean allowed = state == RunState.IN_STAGE && !rules.isRanked();
		if (allowed && achievementMode == AchievementMode.REAL)
		{
			// Using a dev tool stops the run counting toward real achievements.
			achievementMode = AchievementMode.OFF;
		}
		return allowed;
	}

	/** Add a fraction (0-1) of the current task's target as progress. */
	public synchronized void debugAddProgress(double fraction)
	{
		if (!devToolsAllowed())
		{
			return;
		}
		currentTask.addProgress(Math.max(1, Math.round(currentTask.getTarget() * fraction)));
		checkStageComplete();
	}

	/** Instantly finish the current task (scored normally, including time bonus). */
	public synchronized void debugCompleteStage()
	{
		if (!devToolsAllowed())
		{
			return;
		}
		currentTask.addProgress(currentTask.getTarget());
		checkStageComplete();
	}

	/** Set the stage timer, e.g. to 10s to watch the red countdown and timeout. */
	public synchronized void debugSetSecondsRemaining(int seconds)
	{
		if (!devToolsAllowed())
		{
			return;
		}
		stageTicksRemaining = Math.max(1, (int) Math.ceil(seconds / SECONDS_PER_TICK));
		notifyChange(false);
	}

	/** Behaves exactly like the local player dying (consumes Second Wind if owned). */
	public synchronized void debugSimulateDeath()
	{
		if (devToolsAllowed())
		{
			onLocalPlayerDeath();
		}
	}

	// =====================================================================================
	// Internals
	// =====================================================================================

	private void enterChoosingPath()
	{
		state = RunState.CHOOSING_PATH;
		prepStartedAtNanos = System.nanoTime();
	}

	/** Real seconds spent in the current CHOOSING_PATH (rerolls don't reset it). */
	private int prepElapsedSeconds()
	{
		if (state != RunState.CHOOSING_PATH)
		{
			return 0;
		}
		return (int) ((System.nanoTime() - prepStartedAtNanos) / 1_000_000_000L);
	}

	private int computePrepDebtSeconds()
	{
		if (!rules.isPrepPenaltyEnabled() || (rules.isExpedition() && !embarked))
		{
			return 0; // Expedition packing before Stage 1 has no clock
		}
		int overtime = Math.max(0, prepElapsedSeconds() - rules.getPrepGraceSeconds());
		int debt = (int) ((long) overtime * rules.getPrepPenaltyPercent() / 100);
		return Math.min(rules.getPrepPenaltyCapSeconds(), debt);
	}

	private boolean isPrepDebtCapped()
	{
		return rules.isPrepPenaltyEnabled() && computePrepDebtSeconds() >= rules.getPrepPenaltyCapSeconds();
	}

	/** Max prep debt reached: pick the SAFE choice (or the first one) for the player. */
	private void autoPickSafePath()
	{
		int pick = 0;
		for (int i = 0; i < pathChoices.size(); i++)
		{
			if (pathChoices.get(i).getRisk() == TaskRisk.SAFE)
			{
				pick = i;
				break;
			}
		}
		announcer.accept("Max prep debt reached - the safe path was chosen for you.");
		choosePath(pick);
	}

	private void checkStageComplete()
	{
		if (currentTask != null && currentTask.isComplete())
		{
			completeStage();
		}
		else
		{
			notifyChange(false);
		}
	}

	/** IN_STAGE -> DRAFTING. Locks the peak-loadout multiplier for this stage. */
	private void completeStage()
	{
		loadoutEvaluator.recalculate();
		loadoutEvaluator.capturePeak();
		lastLockedTier = loadoutEvaluator.getPeakTier();

		int secondsLeft = (int) Math.floor(stageTicksRemaining * SECONDS_PER_TICK);
		int timeBonus = secondsLeft; // 1 point per second left
		double multiplier = lastLockedTier.getMultiplier() + curseBonus + rules.getModeOrStandard().getMultiplierBonus();
		long score = Math.round((currentTask.getPoints() + timeBonus) * multiplier);

		results.add(new StageResult(stage, currentTask.getId(), currentTask.getName(), currentTask.getRisk(),
			currentTask.getTier(), currentTask.getPoints(), timeBonus, lastPrepDebtSeconds, lastLockedTier,
			curseBonus, multiplier, score));
		totalScore += score;
		trackStage(score, secondsLeft);

		draftChoices = drawCards();
		state = RunState.DRAFTING;
		statusMessage = String.format("Stage %d cleared! +%,d pts (%.2fx).", stage, score, multiplier);
		announcer.accept(statusMessage);
		notifyChange(true);
	}

	private void gameOver(String reason)
	{
		state = RunState.GAME_OVER;
		gameOverReason = reason;
		stageTicksRemaining = 0;
		pathChoices = Collections.emptyList();
		draftChoices = Collections.emptyList();
		statusMessage = reason;

		lastRecord = RunRecord.builder()
			.endedAtMillis(System.currentTimeMillis())
			.ranked(rules.isRanked())
			.rulesetVersion(RunRules.RANKED_RULESET_VERSION)
			.weekId(weekId)
			.seedLabel(WeeklySeed.label(runSeed))
			.bracket(bracket)
			.mode(rules.getModeOrStandard())
			.playerName(playerName)
			.stagesCleared(results.size())
			.score(totalScore)
			.peakLoadoutValue(loadoutEvaluator.getPeakValue())
			.peakTier(loadoutEvaluator.getPeakTier())
			.endReason(reason)
			.cards(activeCards.stream().map(this::cardLabel).collect(Collectors.toList()))
			.stages(new ArrayList<>(results))
			.build();
		Optional<RunRecord> previousWeekly = rules.isRanked() && weekId != null
			? runHistory.weeklyBest(weekId, rules.getModeOrStandard(), bracket)
			: Optional.empty();
		lastRecordWasBest = runHistory.add(lastRecord);
		trackRunEnd(previousWeekly);

		announcer.accept(String.format("GAME OVER - %s Final score: %,d (%d stage(s) cleared).%s",
			reason, totalScore, results.size(), lastRecordWasBest ? " New personal best!" : ""));
		notifyChange(true);
	}

	/** Client thread: requirement checks read skills and quest states. */
	private void generatePathChoices(Set<String> excludeIds)
	{
		// Leaderboard runs use the fixed ranked list (same for everyone in the bracket);
		// casual runs use everything the player personally qualifies for.
		Predicate<StageTask> eligible = rules.isRanked()
			? StageTask::isRankedEligible
			: t -> t.getRequirements().isMet(client);
		Random random = new Random(WeeklySeed.derive(runSeed, "path", stage, rerollsThisStage));
		pathChoices = TaskPool.generateChoices(bracket, stage, random, excludeIds, eligible);
	}

	/**
	 * Each slot rolls a rarity (odds improve with depth), then a card of that rarity the player can still draft,
	 * never two cards with the same effect in one draft. Uses this stage's sub-seed and a fixed number of draws per
	 * slot, so players on the same seed who drafted the same cards see the same offers.
	 */
	private List<Card> drawCards()
	{
		return drawCards(new Random(WeeklySeed.derive(runSeed, "cards", stage, 0)), stage, activeCards,
			rules.getModeOrStandard());
	}

	static List<Card> drawCards(Random random, int stage, List<Card> owned, RunMode mode)
	{
		List<Card> picks = new ArrayList<>(DRAFT_SIZE);
		Set<CardEffect> shown = EnumSet.noneOf(CardEffect.class);
		for (int slot = 0; slot < DRAFT_SIZE; slot++)
		{
			CardRarity rolled = CardRarity.roll(random.nextDouble(), stage);
			int pickRoll = random.nextInt(Integer.MAX_VALUE);
			// Rolled rarity first, then the others from most to least common.
			List<CardRarity> order = new ArrayList<>(Arrays.asList(CardRarity.values()));
			order.remove(rolled);
			order.add(0, rolled);
			for (CardRarity rarity : order)
			{
				List<Card> candidates = new ArrayList<>();
				for (Card c : Card.values())
				{
					if (c.getRarity() == rarity && c.isAvailableIn(mode) && !shown.contains(c.getEffect())
						&& c.isDraftable(owned))
					{
						candidates.add(c);
					}
				}
				if (!candidates.isEmpty())
				{
					Card pick = candidates.get(pickRoll % candidates.size());
					picks.add(pick);
					shown.add(pick.getEffect());
					break;
				}
			}
		}
		return picks;
	}

	private CombatStyle seededStyle()
	{
		Random random = new Random(WeeklySeed.derive(runSeed, "style", stage, 0));
		List<CombatStyle> options = new ArrayList<>();
		for (CombatStyle s : CombatStyle.values())
		{
			if (!bannedStyles.contains(s))
			{
				options.add(s);
			}
		}
		return options.get(random.nextInt(options.size()));
	}

	private boolean has(CardEffect effect)
	{
		for (Card c : activeCards)
		{
			if (c.getEffect() == effect)
			{
				return true;
			}
		}
		return false;
	}

	/** Highest value among owned cards with this effect, or 0. */
	private double strongest(CardEffect effect)
	{
		double best = 0;
		for (Card c : activeCards)
		{
			if (c.getEffect() == effect)
			{
				best = Math.max(best, c.getValue());
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ achievements

	private boolean tracking()
	{
		return achievementMode != AchievementMode.OFF;
	}

	private void trackStage(long stageScore, int secondsLeft)
	{
		if (!tracking())
		{
			return;
		}
		boolean test = achievementMode == AchievementMode.TEST;
		int curses = (int) activeCards.stream().filter(Card::isCurse).count();
		LoadoutTier peakTier = loadoutEvaluator.getPeakTier();

		Bracket b = bracket == Bracket.PRACTICE ? Bracket.INITIATE : bracket;
		switch (b)
		{
			case INITIATE:
				achievements.record(Achievement.INITIATE_DIVER, stage, test);
				break;
			case VETERAN:
				achievements.record(Achievement.VETERAN_DIVER, stage, test);
				break;
			case GRANDMASTER:
				achievements.record(Achievement.GRANDMASTER_DIVER, stage, test);
				break;
			default:
				break;
		}
		achievements.add(Achievement.MARATHON, 1, test);
		if (rules.isExpedition())
		{
			achievements.record(Achievement.EXPEDITION_DIVER, stage, test);
			if (!loadoutEvaluator.hasFoodInInventory())
			{
				achievements.grant(Achievement.LIVING_OFF_THE_LAND, test);
				achievements.record(Achievement.SURVIVALIST, ++noFoodStreak, test);
			}
			else
			{
				noFoodStreak = 0;
			}
			if (stage >= 5 && embarkItemCount <= 10)
			{
				achievements.grant(Achievement.LIGHT_PACKER, test);
			}
			if (stage >= 10 && !reliefDrafted)
			{
				achievements.grant(Achievement.HERMIT, test);
			}
			if (stage >= 10 && (has(CardEffect.RATIONING) || has(CardEffect.LOST)))
			{
				achievements.grant(Achievement.LONG_HAUL, test);
			}
		}
		achievements.record(Achievement.HIGH_SCORER, totalScore, test);
		achievements.record(Achievement.BIG_STAGE, stageScore, test);
		achievements.add(Achievement.CAREER_POINTS, stageScore, test);

		if (peakTier == LoadoutTier.RAG_SETUP)
		{
			achievements.record(Achievement.RAGS_TO_RICHES, stage, test);
		}
		if (stage >= 10)
		{
			achievements.record(Achievement.BUDGET_KING, loadoutEvaluator.getPeakValue(), test);
			if (!prepDebtEver)
			{
				achievements.grant(Achievement.DECISIVE, test);
			}
		}
		if (peakTier == LoadoutTier.UNRESTRICTED)
		{
			achievements.grant(Achievement.BIG_SPENDER, test);
		}

		if (curses >= 3 && ++stagesWithThreeCurses >= 5)
		{
			achievements.grant(Achievement.MASOCHIST, test);
		}
		if (has(CardEffect.FAITHLESS) && has(CardEffect.ONE_STYLE))
		{
			achievements.grant(Achievement.HERETIC, test);
		}
		if (has(CardEffect.FASTING))
		{
			achievements.add(Achievement.HUNGER_STRIKE, 1, test);
		}
		if (has(CardEffect.STYLE_LOCK) || has(CardEffect.ONE_STYLE))
		{
			achievements.add(Achievement.PURIST, 1, test);
		}

		achievements.record(Achievement.PHOTO_FINISH, secondsLeft, test);
		if (secondWindSavedThisStage)
		{
			achievements.grant(Achievement.BACK_FROM_THE_BRINK, test);
		}
		int total = getStageSecondsTotal();
		if (total > 0)
		{
			long usedPercent = Math.round(100.0 * (total - secondsLeft) / total);
			achievements.record(Achievement.SPEEDRUNNER, Math.max(0, usedPercent), test);
		}

		typesCleared.add(currentTask.getType());
		if (typesCleared.size() == TaskType.values().length)
		{
			achievements.grant(Achievement.JACK_OF_ALL_TRADES, test);
		}
		riskyStreak = currentTask.getRisk() == TaskRisk.RISKY ? riskyStreak + 1 : 0;
		if (riskyStreak > 0)
		{
			achievements.record(Achievement.RISK_TAKER, riskyStreak, test);
		}
		if (currentIsWildcard)
		{
			achievements.add(Achievement.WILD_CARD, 1, test);
		}
		if (currentTask.getType() == TaskType.KILL_COUNT && currentTask.getTimeModifierSeconds() > 0)
		{
			achievements.add(Achievement.BOSS_HUNTER, 1, test);
		}
	}

	private void trackDraft(Card card)
	{
		if (card.getEffect() == CardEffect.SUPPLY_CACHE || card.getEffect() == CardEffect.SANCTUARY)
		{
			reliefDrafted = true;
		}
		if (!tracking())
		{
			return;
		}
		boolean test = achievementMode == AchievementMode.TEST;
		achievements.record(Achievement.CURSED, activeCards.stream().filter(Card::isCurse).count(), test);
		if (card.getRarity() == CardRarity.LEGENDARY)
		{
			achievements.grant(Achievement.LUCKY_DRAW, test);
		}
		achievements.record(Achievement.HOARDER,
			activeCards.stream().filter(c -> c.getRarity() == CardRarity.LEGENDARY).count(), test);
		long allowance = activeCards.stream().filter(c -> c.getEffect() == CardEffect.GEAR_ALLOWANCE)
			.mapToLong(c -> (long) c.getValue()).sum();
		if (allowance > 0)
		{
			achievements.record(Achievement.HAND_ME_DOWN_HERO, allowance, test);
		}
		achievements.record(Achievement.COLLECTOR, achievements.addToSet("cards", card.name(), test), test);
		if (chronoBonusSeconds > 0)
		{
			achievements.record(Achievement.TIMEKEEPER, chronoBonusSeconds, test);
		}
	}

	private void trackRunEnd(Optional<RunRecord> previousWeekly)
	{
		// Leaderboard achievements only; runs with no stage cleared don't count.
		if (!tracking() || !rules.isRanked() || weekId == null || results.isEmpty())
		{
			return;
		}
		boolean test = achievementMode == AchievementMode.TEST;
		achievements.record(Achievement.WEEKLY_REGULAR, achievements.addToSet("weeks", weekId, test), test);
		achievements.record(Achievement.STREAK, achievements.longestWeekStreak("weeks", test), test);
		if (rules.isExpedition())
		{
			achievements.grant(Achievement.TRAILBLAZER, test);
		}
		if (previousWeekly.isPresent() && totalScore > previousWeekly.get().getScore()
			&& achievements.addWeeklyBeat(weekId, test) >= 3)
		{
			achievements.grant(Achievement.SELF_IMPROVEMENT, test);
		}
		if (lastRecordWasBest)
		{
			achievements.record(Achievement.PERSONAL_BEST, achievements.addToSet("pbBrackets", bracket.name(), test),
				test);
		}
	}

	/** True if the current run counts toward achievements (any save). */
	public synchronized boolean isTrackingAchievements()
	{
		return tracking();
	}

	/** True if the current run counts toward the test save. */
	public synchronized boolean isTestAchievementRun()
	{
		return achievementMode == AchievementMode.TEST;
	}

	private void applyLoadoutModifiers()
	{
		long allowance = 0;
		for (Card c : activeCards)
		{
			if (c.getEffect() == CardEffect.GEAR_ALLOWANCE)
			{
				allowance += (long) c.getValue();
			}
		}
		double factor = has(CardEffect.CURSED_GOLD) ? strongest(CardEffect.CURSED_GOLD) : 1.0;
		loadoutEvaluator.setModifiers(allowance, has(CardEffect.HEIRLOOM), has(CardEffect.SILVER_SPOON), factor);
	}

	private int computeStageSeconds(StageTask task)
	{
		int base = rules.getBaseStageSeconds() - (stage - 1) * rules.getSecondsLostPerStage();
		base = Math.max(rules.getMinimumStageSeconds(), base);
		int total = base + chronoBonusSeconds - timePenaltySeconds + task.getTimeModifierSeconds() + travelSeconds();
		if (has(CardEffect.RATIONING))
		{
			total += 60;
		}
		return Math.max(ABSOLUTE_MIN_STAGE_SECONDS, total);
	}

	/** Expedition travel allowance: the mode's base plus Pathfinder, or nothing with Lost. */
	private int travelSeconds()
	{
		if (has(CardEffect.LOST))
		{
			return 0;
		}
		int pathfinder = activeCards.stream().filter(c -> c.getEffect() == CardEffect.PATHFINDER)
			.mapToInt(c -> (int) c.getValue()).sum();
		return rules.getTravelSeconds() + pathfinder;
	}

	/** Preview of the time limit the given choice would get, before prep debt (for the panel). */
	public synchronized int previewStageSeconds(StageTask task)
	{
		return computeStageSeconds(task);
	}

	private void resetFields()
	{
		bracket = null;
		stage = 0;
		rerollsThisStage = 0;
		totalScore = 0;
		pathChoices = Collections.emptyList();
		currentTask = null;
		draftChoices = Collections.emptyList();
		activeCards.clear();
		results.clear();
		secondWindCharges = 0;
		rerollTokens = 0;
		chronoBonusSeconds = 0;
		timePenaltySeconds = 0;
		curseBonus = 0;
		pendingHeadStart = 0;
		bloodlustHalves = 0;
		damageRemainder = 0;
		bannedStyles.clear();
		cardNotes.clear();
		achievementMode = AchievementMode.OFF;
		stagesWithThreeCurses = 0;
		riskyStreak = 0;
		typesCleared.clear();
		prepDebtEver = false;
		secondWindSavedThisStage = false;
		currentIsWildcard = false;
		embarkItemCount = Integer.MAX_VALUE;
		noFoodStreak = 0;
		reliefDrafted = false;
		embarked = false;
		pendingScavenger = 0;
		scavengerActive = false;
		loadoutEvaluator.setModifiers(0, false, false, 1.0);
		stageTicksRemaining = 0;
		stageTicksTotal = 0;
		lastLockedTier = null;
		gameOverReason = null;
		statusMessage = null;
		prepStartedAtNanos = 0;
		lastPrepDebtSeconds = 0;
		lastRecord = null;
		lastRecordWasBest = false;
		weekId = null;
		playerName = null;
		engagedNpcs.clear();
		countedKills.clear();
		rules = RunRules.fromConfig(config);
		loadoutEvaluator.setForceGearOnly(null);
	}

	private void notifyChange(boolean structural)
	{
		if (structural)
		{
			structureVersion++;
		}
		changeListener.run();
	}

	public static String formatTime(int totalSeconds)
	{
		int s = Math.max(0, totalSeconds);
		return String.format("%02d:%02d", s / 60, s % 60);
	}

	// =====================================================================================
	// Read-only accessors (any thread)
	// =====================================================================================

	public synchronized RunState getState()
	{
		return state;
	}

	public synchronized Bracket getBracket()
	{
		return bracket;
	}

	public synchronized int getStage()
	{
		return stage;
	}

	public synchronized long getTotalScore()
	{
		return totalScore;
	}

	public synchronized List<StageTask> getPathChoices()
	{
		return new ArrayList<>(pathChoices);
	}

	public synchronized StageTask getCurrentTask()
	{
		return currentTask;
	}

	/** Thread-safe snapshot of the current task's progress text. */
	public synchronized String getCurrentProgressText()
	{
		return currentTask == null ? "" : currentTask.describeProgress();
	}

	public synchronized double getCurrentProgressFraction()
	{
		return currentTask == null ? 0 : currentTask.getProgressFraction();
	}

	public synchronized List<Card> getDraftChoices()
	{
		return new ArrayList<>(draftChoices);
	}

	public synchronized List<Card> getActiveCards()
	{
		return new ArrayList<>(activeCards);
	}

	/** e.g. "Style Lock (Rare) - no Magic". */
	public synchronized String cardLabel(Card card)
	{
		String note = cardNotes.get(card);
		return card.getFullName() + (note == null ? "" : " - " + note);
	}

	/** Head Start progress waiting for the next task (0 if none). */
	public synchronized double getPendingHeadStart()
	{
		return Math.min(MAX_HEAD_START, pendingHeadStart);
	}

	public synchronized List<StageResult> getResults()
	{
		return new ArrayList<>(results);
	}

	public synchronized int getSecondWindCharges()
	{
		return secondWindCharges;
	}

	public synchronized int getRerollTokens()
	{
		return rerollTokens;
	}

	public synchronized double getCurseBonus()
	{
		return curseBonus;
	}

	public synchronized int getSecondsRemaining()
	{
		return (int) Math.ceil(stageTicksRemaining * SECONDS_PER_TICK);
	}

	public synchronized int getStageSecondsTotal()
	{
		return (int) Math.ceil(stageTicksTotal * SECONDS_PER_TICK);
	}

	public synchronized LoadoutTier getLastLockedTier()
	{
		return lastLockedTier;
	}

	public synchronized String getGameOverReason()
	{
		return gameOverReason;
	}

	public synchronized String getStatusMessage()
	{
		return statusMessage;
	}

	/** True if the current (or just-finished) run is a leaderboard run. */
	public synchronized boolean isRanked()
	{
		return rules.isRanked();
	}

	public synchronized String getWeekId()
	{
		return weekId;
	}

	public synchronized RunRecord getLastRecord()
	{
		return lastRecord;
	}

	public synchronized boolean isLastRecordBest()
	{
		return lastRecordWasBest;
	}

	/** Free prep seconds left while CHOOSING_PATH (0 once overtime starts). */
	public synchronized int getPrepFreeSecondsLeft()
	{
		return Math.max(0, rules.getPrepGraceSeconds() - prepElapsedSeconds());
	}

	/** Stage seconds the next stage would lose if a path were chosen right now. */
	public synchronized int getPrepDebtSeconds()
	{
		return computePrepDebtSeconds();
	}

	public synchronized boolean isPrepPenaltyEnabled()
	{
		return rules.isPrepPenaltyEnabled();
	}

	/** Prep debt applied to the current/last stage. */
	public synchronized int getLastPrepDebtSeconds()
	{
		return lastPrepDebtSeconds;
	}

	public synchronized int getStructureVersion()
	{
		return structureVersion;
	}

	/**
	 * The tier that currently applies: live loadout in IDLE / CHOOSING_PATH / GAME_OVER (preview),
	 * run peak while IN_STAGE / DRAFTING (what will be / was locked).
	 */
	public synchronized LoadoutTier getEffectiveTier()
	{
		if (state == RunState.IN_STAGE || state == RunState.DRAFTING)
		{
			return loadoutEvaluator.getPeakTier();
		}
		return loadoutEvaluator.getCurrentTier();
	}

	public synchronized double getEffectiveMultiplier()
	{
		return getEffectiveTier().getMultiplier() + curseBonus + rules.getModeOrStandard().getMultiplierBonus();
	}
}

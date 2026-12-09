package com.pvmroguelike;

import com.google.inject.Provides;
import com.pvmroguelike.achievements.AchievementManager;
import com.pvmroguelike.model.CardEffect;
import com.pvmroguelike.model.CombatStyle;
import com.pvmroguelike.model.RunState;
import com.pvmroguelike.ui.RoguelikeOverlay;
import com.pvmroguelike.ui.RoguelikePanel;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
	name = "PvM Roguelike",
	description = "Roguelike Slayer/Bossing runs: escalating timed stages, branching paths, boon/curse drafts "
		+ "and an underdog Peak Loadout multiplier.",
	tags = {"pvm", "slayer", "boss", "roguelike", "challenge", "score"}
)
public class RoguelikePlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private RoguelikeConfig config;

	@Inject
	private RoguelikeOverlay overlay;

	@Inject
	private RunManager runManager;

	@Inject
	private LoadoutEvaluator loadoutEvaluator;

	@Inject
	private RunHistory runHistory;

	@Inject
	private AchievementManager achievementManager;

	private RoguelikePanel panel;
	/** Last seen XP per combat skill, to tell which style the player is attacking with. */
	private final Map<Skill, Integer> lastXp = new EnumMap<>(Skill.class);
	/** House servants; one mentioning the bank means a bank trip (Expedition). */
	private static final Set<String> SERVANTS = new HashSet<>(Arrays.asList(
		"rick", "maid", "cook", "butler", "demon butler"));
	private String lastServantLine;
	private NavigationButton navButton;

	@Provides
	RoguelikeConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RoguelikeConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = injector.getInstance(RoguelikePanel.class);
		navButton = NavigationButton.builder()
			.tooltip("PvM Roguelike")
			.icon(createIcon())
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		overlayManager.add(overlay);

		runManager.setChangeListener(() -> SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.refresh();
			}
		}));
		runManager.setAnnouncer(this::announce);
		achievementManager.setAnnouncer(this::announce);
		achievementManager.setChangeListener(() -> SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.refresh();
			}
		}));

		// Prime the live loadout preview if already logged in.
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				runHistory.setAccount(client.getAccountHash());
				achievementManager.setAccount(client.getAccountHash());
				loadoutEvaluator.recalculate();
				runManager.onLoadoutChanged();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		clientToolbar.removeNavigation(navButton);
		runManager.setChangeListener(null);
		runManager.setAnnouncer(null);
		achievementManager.setAnnouncer(null);
		achievementManager.setChangeListener(null);
		clientThread.invokeLater(runManager::resetToIdle);
		panel = null;
		navButton = null;
	}

	// =====================================================================================
	// Event hooks
	// =====================================================================================

	@Subscribe
	public void onGameTick(GameTick event)
	{
		// Treat the NPC the player is attacking as "engaged" for kill attribution.
		Player local = client.getLocalPlayer();
		if (local != null && local.getInteracting() instanceof NPC)
		{
			runManager.onNpcEngaged((NPC) local.getInteracting());
		}
		if (runManager.needsPrayerChecks())
		{
			boolean any = false;
			for (Prayer p : Prayer.values())
			{
				if (client.isPrayerActive(p))
				{
					any = true;
					break;
				}
			}
			boolean overhead = client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC)
				|| client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES)
				|| client.isPrayerActive(Prayer.PROTECT_FROM_MELEE);
			runManager.onPrayers(any, overhead);
		}
		if (runManager.isExpeditionLocked())
		{
			checkServantBankTrip();
		}
		runManager.onGameTick();
	}

	/** Expedition: a house servant talking about the bank means they're fetching or depositing for you. */
	private void checkServantBankTrip()
	{
		Widget name = client.getWidget(InterfaceID.ChatLeft.NAME);
		Widget text = client.getWidget(InterfaceID.ChatLeft.TEXT);
		if (name == null || text == null || name.isHidden() || text.isHidden())
		{
			lastServantLine = null;
			return;
		}
		String speaker = Text.removeTags(name.getText()).toLowerCase(Locale.ROOT).trim();
		String line = Text.removeTags(text.getText()).toLowerCase(Locale.ROOT);
		if (line.equals(lastServantLine))
		{
			return;
		}
		lastServantLine = line;
		if (SERVANTS.contains(speaker) && line.contains("bank"))
		{
			runManager.onExpeditionViolation("your servant made a bank trip.");
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!"drink".equalsIgnoreCase(event.getMenuOption()))
		{
			return;
		}
		String target = Text.removeTags(event.getMenuTarget()).toLowerCase(Locale.ROOT);
		if (target.contains("pool"))
		{
			runManager.onPoolUsed();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		Skill skill = event.getSkill();
		CombatStyle style;
		switch (skill)
		{
			case ATTACK:
			case STRENGTH:
				style = CombatStyle.MELEE;
				break;
			case RANGED:
				style = CombatStyle.RANGED;
				break;
			case MAGIC:
				style = CombatStyle.MAGIC;
				break;
			default:
				return;
		}
		Integer previous = lastXp.put(skill, event.getXp());
		if (previous == null || event.getXp() <= previous)
		{
			return; // first sighting after login, or no gain
		}
		// Only count XP gained while fighting an NPC, so alching or teleporting doesn't break a Magic lock.
		Player local = client.getLocalPlayer();
		if (local != null && local.getInteracting() instanceof NPC)
		{
			runManager.onCombatStyleUsed(style);
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		ChatMessageType type = event.getType();
		if ((type == ChatMessageType.SPAM || type == ChatMessageType.GAMEMESSAGE)
			&& event.getMessage().startsWith("You eat"))
		{
			runManager.onCurseViolation(CardEffect.FASTING, "you ate.");
			runManager.onFoodEaten();
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		Actor actor = event.getActor();
		if (actor == null)
		{
			return;
		}
		if (actor == client.getLocalPlayer())
		{
			runManager.onLocalPlayerDeath();
		}
		else if (actor instanceof NPC)
		{
			runManager.onNpcDeath((NPC) actor);
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		runManager.onNpcDespawned(event.getNpc());
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		Hitsplat hitsplat = event.getHitsplat();
		Actor target = event.getActor();
		// isMine() on an NPC target == damage dealt by the local player.
		if (hitsplat == null || !hitsplat.isMine() || !(target instanceof NPC))
		{
			return;
		}
		runManager.onDamageDealt((NPC) target, hitsplat.getAmount());
	}

	@Subscribe
	public void onNpcLootReceived(NpcLootReceived event)
	{
		if (runManager.getState() != RunState.IN_STAGE)
		{
			return;
		}
		long total = 0;
		for (ItemStack stack : event.getItems())
		{
			total += (long) itemManager.getItemPrice(stack.getId()) * stack.getQuantity();
		}
		NPC npc = event.getNpc();
		runManager.onLootReceived(npc == null ? null : npc.getName(), total);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int id = event.getContainerId();
		if (id == LoadoutEvaluator.EQUIPMENT_CONTAINER_ID || id == LoadoutEvaluator.INVENTORY_CONTAINER_ID)
		{
			loadoutEvaluator.recalculate();
			runManager.onLoadoutChanged(); // captures peak only while IN_STAGE
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getValue() != 1)
		{
			return;
		}
		switch (event.getVarbitId())
		{
			case VarbitID.PRAYER_PROTECTFROMMAGIC:
				runManager.onCurseViolation(CardEffect.NO_OVERHEADS, "Protect from Magic activated.");
				break;
			case VarbitID.PRAYER_PROTECTFROMMISSILES:
				runManager.onCurseViolation(CardEffect.NO_OVERHEADS, "Protect from Missiles activated.");
				break;
			case VarbitID.PRAYER_PROTECTFROMMELEE:
				runManager.onCurseViolation(CardEffect.NO_OVERHEADS, "Protect from Melee activated.");
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		switch (event.getGroupId())
		{
			case InterfaceID.BANKMAIN:
				runManager.onCurseViolation(CardEffect.IRON_DISCIPLINE, "bank opened.");
				runManager.onBankOpened("a bank");
				break;
			case InterfaceID.BANK_DEPOSITBOX:
				runManager.onBankOpened("a deposit box");
				break;
			case InterfaceID.SHARED_BANK:
				runManager.onBankOpened("group storage");
				break;
			case InterfaceID.GE_OFFERS:
			case InterfaceID.GE_COLLECT:
				runManager.onExpeditionViolation("the Grand Exchange was opened.");
				break;
			case InterfaceID.TRADEMAIN:
				runManager.onExpeditionViolation("a trade was opened.");
				break;
			case InterfaceID.POH_COSTUMES:
				runManager.onExpeditionViolation("house storage was opened.");
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (RoguelikeConfig.GROUP.equals(event.getGroup()))
		{
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.forceRebuild();
				}
			});
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState gs = event.getGameState();
		if (gs == GameState.LOGIN_SCREEN || gs == GameState.HOPPING)
		{
			lastXp.clear();
		}
		if (gs == GameState.LOGIN_SCREEN)
		{
			runManager.onLoggedOut(); // checks the run's own rules
		}
		else if (gs == GameState.LOGGED_IN)
		{
			runHistory.setAccount(client.getAccountHash());
			achievementManager.setAccount(client.getAccountHash());
			// Containers may not be populated yet; defer one tick.
			clientThread.invokeLater(() ->
			{
				loadoutEvaluator.recalculate();
				runManager.onLoadoutChanged();
			});
		}
	}

	// =====================================================================================
	// Helpers
	// =====================================================================================

	private void announce(String message)
	{
		if (!config.chatAnnouncements() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		client.addChatMessage(ChatMessageType.GAMEMESSAGE, "",
			"<col=ff9040>[Roguelike]</col> " + message, null);
	}

	/** Simple generated 16x16 icon (a red die) so no resource file is required. */
	private static BufferedImage createIcon()
	{
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(170, 40, 40));
		g.fillRoundRect(1, 1, 14, 14, 4, 4);
		g.setColor(Color.WHITE);
		g.fillOval(3, 3, 3, 3);
		g.fillOval(10, 3, 3, 3);
		g.fillOval(6, 6, 3, 3);
		g.fillOval(3, 10, 3, 3);
		g.fillOval(10, 10, 3, 3);
		g.dispose();
		return img;
	}
}

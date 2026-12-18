package com.hiscoreschaser;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.Skill;
import net.runelite.api.WorldType;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.util.Text;
import okhttp3.OkHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = "Hiscores Chaser",
	description = "Chat messages when you overtake other players on the hiscores",
	tags = {"hiscores", "rank", "xp", "overtake", "tracker"}
)
public class HiscoresChaserPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(HiscoresChaserPlugin.class);

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private HiscoresChaserConfig config;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private OkHttpClient okHttpClient;

	@Inject
	private Gson gson;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private EventBus eventBus;

	@Inject
	private GoalOverlay overlay;

	private static final String OVERALL = "Overall";
	private static final int MIN_REFRESH_MINUTES = 5;
	private static final int MAX_REFRESH_MINUTES = 240;

	static final List<String> SKILL_NAMES = Arrays.asList(
		"Overall",
		"Attack",
		"Defence",
		"Strength",
		"Hitpoints",
		"Ranged",
		"Prayer",
		"Magic",
		"Cooking",
		"Woodcutting",
		"Fletching",
		"Fishing",
		"Firemaking",
		"Crafting",
		"Smithing",
		"Mining",
		"Herblore",
		"Agility",
		"Thieving",
		"Slayer",
		"Farming",
		"Runecraft",
		"Hunter",
		"Construction",
		"Sailing");

	// Keyed by skill name so we never depend on Skill enum constants.
	private final Map<String, Long> lastXp = new ConcurrentHashMap<>();
	private final Map<String, SkillRankTracker> trackers = new ConcurrentHashMap<>();
	private final Map<String, Integer> goalStarts = new ConcurrentHashMap<>();
	private final Map<String, long[]> savedStates = new ConcurrentHashMap<>();

	private HiscoreFetcher fetcher;
	private ExecutorService executor;

	@Provides
	HiscoresChaserConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(HiscoresChaserConfig.class);
	}

	@Override
	protected void startUp()
	{
		fetcher = new HiscoreFetcher(okHttpClient, gson);
		overlayManager.add(overlay);
		clientThread.invoke(this::seedBaselines);
		// One thread: hiscore requests are strictly sequential and rate limited.
		executor = Executors.newSingleThreadExecutor(r ->
		{
			Thread t = new Thread(r, "hiscores-chaser-hiscores");
			t.setDaemon(true);
			return t;
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		if (executor != null)
		{
			executor.shutdownNow();
		}
		goalStarts.clear();
		savedStates.clear();
		lastXp.clear();
		trackers.clear();
	}

	private boolean isTracked(String skill)
	{
		switch (skill)
		{
			case "Overall":
				return config.trackOverall();
			case "Attack":
				return config.trackAttack();
			case "Defence":
				return config.trackDefence();
			case "Strength":
				return config.trackStrength();
			case "Hitpoints":
				return config.trackHitpoints();
			case "Ranged":
				return config.trackRanged();
			case "Prayer":
				return config.trackPrayer();
			case "Magic":
				return config.trackMagic();
			case "Cooking":
				return config.trackCooking();
			case "Woodcutting":
				return config.trackWoodcutting();
			case "Fletching":
				return config.trackFletching();
			case "Fishing":
				return config.trackFishing();
			case "Firemaking":
				return config.trackFiremaking();
			case "Crafting":
				return config.trackCrafting();
			case "Smithing":
				return config.trackSmithing();
			case "Mining":
				return config.trackMining();
			case "Herblore":
				return config.trackHerblore();
			case "Agility":
				return config.trackAgility();
			case "Thieving":
				return config.trackThieving();
			case "Slayer":
				return config.trackSlayer();
			case "Farming":
				return config.trackFarming();
			case "Runecraft":
				return config.trackRunecraft();
			case "Hunter":
				return config.trackHunter();
			case "Construction":
				return config.trackConstruction();
			case "Sailing":
				return config.trackSailing();
			default:
				return false;
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			lastXp.clear();
			trackers.clear();
			goalStarts.clear();
			savedStates.clear();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!HiscoresChaserConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		String key = event.getKey();

		// The spinner would silently revert out-of-range input, so we accept anything and snap it into range here.
		if ("refreshMinutes".equals(key))
		{
			int value = config.refreshMinutes();
			int clamped = refreshMinutes();
			if (clamped != value)
			{
				configManager.setConfiguration(HiscoresChaserConfig.GROUP, key, clamped);
			}
			return;
		}

		if ("hiscoreType".equals(key))
		{
			trackers.clear(); // different table -> different ranks
			String acct = accountSuffix();
			if (acct != null)
			{
				for (String name : SKILL_NAMES)
				{
					configManager.unsetConfiguration(HiscoresChaserConfig.GROUP, saveKey(name, acct));
				}
			}
			savedStates.clear();
			return;
		}

		// Master "Check all / none" box: copy its state onto every skill tick box.
		if ("checkAllSkills".equals(key))
		{
			boolean value = config.checkAllSkills();
			for (String name : SKILL_NAMES)
			{
				configManager.setConfiguration(HiscoresChaserConfig.GROUP, "track" + name, value);
			}
			debug("Check all/none: set " + SKILL_NAMES.size() + " skills to " + (value ? "ticked" : "unticked"));
			reopenSettingsPanel();
			return;
		}

		// Changing a goal restarts its progress bar from your current rank.
		if (key.startsWith("goal"))
		{
			String skill = key.substring(4);
			if (SKILL_NAMES.contains(skill))
			{
				goalStarts.remove(skill);
				savedStates.remove(skill);
				String acct = accountSuffix();
				if (acct != null)
				{
					configManager.unsetConfiguration(HiscoresChaserConfig.GROUP, startKey(skill, acct));
					configManager.unsetConfiguration(HiscoresChaserConfig.GROUP, saveKey(skill, acct));
				}
			}
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		String skill = event.getSkill().getName();
		if (OVERALL.equals(skill))
		{
			return;
		}

		long xp = event.getXp();
		Long prev = lastXp.put(skill, xp);
		// The first event per skill after login is just the initial sync, not a gain.
		if (prev == null || xp <= prev)
		{
			return;
		}
		if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null || !isSupportedWorld())
		{
			return;
		}

		String player = Text.sanitize(client.getLocalPlayer().getName());
		handleGain(skill, xp, prev, player);

		long total = client.getOverallExperience();
		Long prevTotal = lastXp.put(OVERALL, total);
		handleGain(OVERALL, total, prevTotal != null ? prevTotal : total - (xp - prev), player);
	}

	private void handleGain(String skill, long xp, long previousXp, String player)
	{
		if (!isTracked(skill) && goalRank(skill) <= 0)
		{
			return;
		}

		SkillRankTracker tracker = trackers.computeIfAbsent(skill, s -> new SkillRankTracker(s, previousXp));
		tracker.onXp(xp);
		maybeLoad(tracker, player);
		sendIfDue(tracker);
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null || !isSupportedWorld())
		{
			return;
		}

		String player = null;
		for (String name : SKILL_NAMES)
		{
			if (goalRank(name) <= 0)
			{
				continue;
			}

			if (player == null)
			{
				player = Text.sanitize(client.getLocalPlayer().getName());
			}

			SkillRankTracker tracker = trackers.get(name);
			if (tracker == null)
			{
				Long xp = OVERALL.equals(name) ? Long.valueOf(client.getOverallExperience()) : lastXp.get(name);
				if (xp == null || xp <= 0)
				{
					continue;
				}
				final long startXp = xp;
				tracker = trackers.computeIfAbsent(name, n -> new SkillRankTracker(n, startXp));
				tracker.onXp(startXp);
			}

			maybeLoad(tracker, player); // no-op unless a (re)load is due
			updateGoalStart(name, tracker);
		}
	}

	/** Starts from the XP the game already has, so toggling the plugin on mid-session works straight away. */
	private void seedBaselines()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		for (Skill skill : Skill.values())
		{
			String name = skill.getName();
			if (!OVERALL.equals(name))
			{
				lastXp.putIfAbsent(name, (long) client.getSkillExperience(skill));
			}
		}
	}

	/** Per-account suffix for saved settings, so switching characters never mixes up ranks. */
	private String accountSuffix()
	{
		if (client.getLocalPlayer() == null || client.getLocalPlayer().getName() == null)
		{
			return null;
		}
		return Text.sanitize(client.getLocalPlayer().getName()).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
	}

	private static String startKey(String skill, String acct)
	{
		return "gstart_" + skill + "_" + acct;
	}

	private static String saveKey(String skill, String acct)
	{
		return "gsave_" + skill + "_" + acct;
	}

	private Long currentXp(String skill)
	{
		return OVERALL.equals(skill) ? Long.valueOf(client.getOverallExperience()) : lastXp.get(skill);
	}

	/** The rank a goal started from (0% on the progress bar). */
	private Integer getGoalStart(String skill)
	{
		Integer cached = goalStarts.get(skill);
		if (cached != null)
		{
			return cached;
		}
		String acct = accountSuffix();
		String stored = acct == null ? null : configManager.getConfiguration(HiscoresChaserConfig.GROUP, startKey(skill, acct));
		if (stored == null)
		{
			return null;
		}
		try
		{
			int value = Integer.parseInt(stored);
			goalStarts.put(skill, value);
			return value;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	/** The last values we saw for a skill (possibly from a previous session): {rank, nextXp, goalXp}. */
	private long[] getSavedState(String skill)
	{
		long[] cached = savedStates.get(skill);
		if (cached != null)
		{
			return cached;
		}
		String acct = accountSuffix();
		String stored = acct == null ? null : configManager.getConfiguration(HiscoresChaserConfig.GROUP, saveKey(skill, acct));
		if (stored == null)
		{
			return null;
		}
		try
		{
			String[] parts = stored.split(",");
			long goalXp = parts.length > 2 ? Long.parseLong(parts[2]) : -1;
			long[] state = {Long.parseLong(parts[0]), Long.parseLong(parts[1]), goalXp};
			savedStates.put(skill, state);
			return state;
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}

	/** Remembers each goal's starting rank and the latest known rank, so they survive toggling the plugin or relogging. */
	private void updateGoalStart(String name, SkillRankTracker tracker)
	{
		SkillRankTracker.Snapshot snap = tracker.snapshot();
		String acct = accountSuffix();
		if (!snap.loaded || acct == null)
		{
			return;
		}

		Integer start = getGoalStart(name);
		if (start == null || snap.rank > start)
		{
			goalStarts.put(name, snap.rank);
			configManager.setConfiguration(HiscoresChaserConfig.GROUP, startKey(name, acct), snap.rank);
		}

		long[] saved = getSavedState(name);
		if (saved == null || saved[0] != snap.rank || saved[1] != snap.nextXp || saved[2] != snap.goalXp)
		{
			savedStates.put(name, new long[] {snap.rank, snap.nextXp, snap.goalXp});
			configManager.setConfiguration(HiscoresChaserConfig.GROUP, saveKey(name, acct),
				snap.rank + "," + snap.nextXp + "," + snap.goalXp);
		}
	}

	static final class GoalView
	{
		final String skill;
		final int goal;
		final boolean loaded;
		final boolean unranked;
		final boolean failed;
		/** true = showing the last saved values while fresh hiscores load */
		final boolean stale;
		final int rank;
		final long xpToNext;
		final long xpToGoal;
		final double progress;

		GoalView(String skill, int goal, boolean loaded, boolean unranked, boolean failed, boolean stale,
			int rank, long xpToNext, long xpToGoal, double progress)
		{
			this.skill = skill;
			this.goal = goal;
			this.loaded = loaded;
			this.unranked = unranked;
			this.failed = failed;
			this.stale = stale;
			this.rank = rank;
			this.xpToNext = xpToNext;
			this.xpToGoal = xpToGoal;
			this.progress = progress;
		}
	}

	private double progress(String skill, int rank, int goal)
	{
		if (rank <= goal)
		{
			return 1;
		}
		Integer start = getGoalStart(skill);
		if (start != null && start > goal)
		{
			return Math.max(0, Math.min(1, (double) (start - rank) / (start - goal)));
		}
		return 0;
	}

	/** Called by the overlay every frame; cheap and thread-safe. */
	List<GoalView> getGoalViews()
	{
		List<GoalView> views = new ArrayList<>();
		for (String name : SKILL_NAMES)
		{
			int goal = goalRank(name);
			if (goal <= 0)
			{
				continue;
			}

			SkillRankTracker tracker = trackers.get(name);
			SkillRankTracker.Snapshot snap = tracker == null ? null : tracker.snapshot();
			if (snap != null && snap.loaded)
			{
				views.add(new GoalView(name, goal, true, false, false, false, snap.rank, snap.xpToNext,
					snap.xpToGoal, progress(name, snap.rank, goal)));
				continue;
			}

			boolean unranked = snap != null && snap.unranked;
			boolean failed = snap != null && snap.failed;
			long[] saved = unranked ? null : getSavedState(name);
			if (saved != null)
			{
				int rank = (int) saved[0];
				long xpToNext = -1;
				Long xp = currentXp(name);
				if (saved[1] > 0 && xp != null && saved[1] - xp + 1 > 0)
				{
					xpToNext = saved[1] - xp + 1;
				}
				long xpToGoal = -1;
				if (saved.length > 2 && saved[2] >= 0 && xp != null)
				{
					xpToGoal = Math.max(0, saved[2] - xp + 1);
				}
				views.add(new GoalView(name, goal, true, false, failed, true, rank, xpToNext, xpToGoal,
					progress(name, rank, goal)));
			}
			else
			{
				views.add(new GoalView(name, goal, false, unranked, failed, false, 0, -1, -1, 0));
			}
		}
		return views;
	}

	private int goalRank(String skill)
	{
		switch (skill)
		{
			case "Overall":
				return config.goalOverall();
			case "Attack":
				return config.goalAttack();
			case "Defence":
				return config.goalDefence();
			case "Strength":
				return config.goalStrength();
			case "Hitpoints":
				return config.goalHitpoints();
			case "Ranged":
				return config.goalRanged();
			case "Prayer":
				return config.goalPrayer();
			case "Magic":
				return config.goalMagic();
			case "Cooking":
				return config.goalCooking();
			case "Woodcutting":
				return config.goalWoodcutting();
			case "Fletching":
				return config.goalFletching();
			case "Fishing":
				return config.goalFishing();
			case "Firemaking":
				return config.goalFiremaking();
			case "Crafting":
				return config.goalCrafting();
			case "Smithing":
				return config.goalSmithing();
			case "Mining":
				return config.goalMining();
			case "Herblore":
				return config.goalHerblore();
			case "Agility":
				return config.goalAgility();
			case "Thieving":
				return config.goalThieving();
			case "Slayer":
				return config.goalSlayer();
			case "Farming":
				return config.goalFarming();
			case "Runecraft":
				return config.goalRunecraft();
			case "Hunter":
				return config.goalHunter();
			case "Construction":
				return config.goalConstruction();
			case "Sailing":
				return config.goalSailing();
			default:
				return 0;
		}
	}

	private int refreshMinutes()
	{
		return Math.max(MIN_REFRESH_MINUTES, Math.min(MAX_REFRESH_MINUTES, config.refreshMinutes()));
	}

	private boolean isSupportedWorld()
	{
		EnumSet<WorldType> types = client.getWorldType();
		return !(types.contains(WorldType.DEADMAN)
			|| types.contains(WorldType.SEASONAL)
			|| types.contains(WorldType.TOURNAMENT_WORLD)
			|| types.contains(WorldType.NOSAVE_MODE));
	}

	private HiscoreType resolveType()
	{
		HiscoreType configured = config.hiscoreType();
		if (configured != HiscoreType.AUTO)
		{
			return configured;
		}
		return HiscoreType.fromIronmanVarbit(client.getVarbitValue(VarbitID.IRONMAN));
	}

	private void maybeLoad(SkillRankTracker tracker, String player)
	{
		long refreshMs = TimeUnit.MINUTES.toMillis(refreshMinutes());
		SkillRankTracker.LoadPlan plan = tracker.planLoad(System.currentTimeMillis(), refreshMs,
			goalRank(tracker.getSkillName()));
		if (plan == null)
		{
			return;
		}

		HiscoreType type = resolveType();
		try
		{
			executor.submit(() -> load(tracker, plan, player, type, refreshMs));
		}
		catch (RejectedExecutionException e)
		{
			tracker.markFailed(System.currentTimeMillis());
		}
	}

	/** Runs on the background thread. */
	private void load(SkillRankTracker tracker, SkillRankTracker.LoadPlan plan, String player, HiscoreType type, long refreshMs)
	{
		long now = System.currentTimeMillis();
		try
		{
			int tableId = plan.tableId;
			int baseRank = plan.rank;

			if (plan.fullRefresh)
			{
				Map<String, HiscoreFetcher.PlayerSkill> stats = fetcher.lookup(player, type);
				HiscoreFetcher.PlayerSkill mine = stats.get(tracker.getSkillName().toLowerCase(Locale.ROOT));
				if (mine == null || mine.rank <= 0)
				{
					tracker.markUnranked(now, refreshMs);
					debug(tracker.getSkillName() + ": \"" + player + "\" isn't ranked on the " + type
						+ " hiscores (wrong table? try changing 'Hiscore table' in Advanced)");
					return;
				}
				tableId = mine.id;
				baseRank = mine.rank;
			}

			List<HiscoreFetcher.Row> rows = null;
			if (plan.needAbove)
			{
				rows = baseRank > 1
					? fetcher.fetchAbove(type, tableId, baseRank)
					: Collections.emptyList();
			}

			// XP of whoever holds the goal rank right now. A failure here only delays the "XP till goal" line.
			long goalXp = -1;
			if (plan.needGoal)
			{
				if (baseRank <= plan.goal)
				{
					goalXp = 0; // already there
				}
				else
				{
					try
					{
						goalXp = fetcher.fetchXpAtRank(type, tableId, plan.goal);
					}
					catch (Exception e)
					{
						log.warn("Hiscores Chaser: couldn't look up goal rank {} for {}: {}",
							plan.goal, tracker.getSkillName(), e.toString());
						debug(tracker.getSkillName() + ": couldn't look up goal rank #" + plan.goal + " - " + e);
					}
				}
			}

			tracker.applyLoad(plan, tableId, baseRank, rows, goalXp, System.currentTimeMillis());

			if (rows != null)
			{
				long toNext = tracker.xpToNextRank();
				debug(String.format("%s: rank #%,d on the %s hiscores, %d players loaded above you, %s",
					tracker.getSkillName(), baseRank, type, rows.size(),
					toNext > 0 ? String.format("%,d xp to your next rank", toNext) : "none to chase"));
			}
			if (plan.needGoal && goalXp > 0)
			{
				debug(String.format("%s: goal rank #%,d is held by someone with %,d xp",
					tracker.getSkillName(), plan.goal, goalXp));
			}
			clientThread.invoke(() -> sendIfDue(tracker));
		}
		catch (Exception e)
		{
			log.warn("Hiscores Chaser: hiscore load failed for {}: {}", tracker.getSkillName(), e.toString());
			tracker.markFailed(now);
			debug(tracker.getSkillName() + ": hiscore load failed - " + e);
		}
	}

	private void debug(String message)
	{
		if (!config.debugMessages())
		{
			return;
		}
		clientThread.invoke(() -> chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage("[Hiscores Chaser debug] " + message)
			.build()));
	}

	private void sendIfDue(SkillRankTracker tracker)
	{
		// Always evaluate, so pending overtakes are consumed even when no message is sent
		// (chat off, or a goal-only skill). Turning chat back on then doesn't dump a backlog.
		SkillRankTracker.Update update = tracker.evaluate(
			System.currentTimeMillis(),
			config.minXp(),
			TimeUnit.SECONDS.toMillis(config.minSeconds()));
		if (update != null && config.showChatMessages() && isTracked(tracker.getSkillName()))
		{
			sendMessage(update);
		}
	}

	/**
	 * RuneLite's settings panel doesn't redraw when we change config values from code, so ask the config
	 * plugin to open this plugin's panel again, which rebuilds it from the current values.
	 */
	private void reopenSettingsPanel()
	{
		SwingUtilities.invokeLater(() -> eventBus.post(new OverlayMenuClicked(
			new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE,
				"Hiscores Chaser overlay"),
			overlay)));
	}

	private void sendMessage(SkillRankTracker.Update u)
	{
		String skillName = OVERALL.equals(u.skillName) ? "Overall XP" : u.skillName;
		boolean named = config.showPlayerName() && u.overtaken != null;

		ChatMessageBuilder b = new ChatMessageBuilder()
			.append(ChatColorType.NORMAL)
			.append("[Hiscores Chaser] ");

		if (u.newRank == 1)
		{
			b.append("You are now ranked ")
				.append(ChatColorType.HIGHLIGHT).append("#1")
				.append(ChatColorType.NORMAL).append(" in " + skillName + "!");
		}
		else
		{
			b.append("You overtook ");
			if (u.places == 1)
			{
				if (named)
				{
					b.append(ChatColorType.HIGHLIGHT).append(u.overtaken).append(ChatColorType.NORMAL);
				}
				else
				{
					b.append("a player");
				}
			}
			else
			{
				b.append(ChatColorType.HIGHLIGHT).append(u.places + " players").append(ChatColorType.NORMAL);
				if (named)
				{
					b.append(" (latest: " + u.overtaken + ")");
				}
			}
			b.append(" in " + skillName + "! New rank: ")
				.append(ChatColorType.HIGHLIGHT).append("#" + String.format("%,d", u.newRank))
				.append(ChatColorType.NORMAL).append(".");

			if (config.showXpToNextRank() && u.xpToNext > 0)
			{
				b.append(" Next rank in ")
					.append(ChatColorType.HIGHLIGHT).append(String.format("%,d", u.xpToNext))
					.append(ChatColorType.NORMAL).append(" xp.");
			}
		}

		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage(b.build())
			.build());
	}
}

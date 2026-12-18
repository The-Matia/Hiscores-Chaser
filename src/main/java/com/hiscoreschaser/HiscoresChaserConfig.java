package com.hiscoreschaser;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(HiscoresChaserConfig.GROUP)
public interface HiscoresChaserConfig extends Config
{
	String GROUP = "hiscoreschaser";

	@ConfigSection(
		name = "Messages",
		description = "What the chat messages say and how often they appear",
		position = 0
	)
	String messagesSection = "messages";

	@ConfigSection(
		name = "Skills & rank goals",
		description = "Tick = chat messages for that skill. Target rank = your rank goal for it (0 = off).",
		position = 10
	)
	String skillsSection = "skills";

	@ConfigSection(
		name = "Goal overlay",
		description = "The on-screen progress bars for your rank goals",
		position = 20
	)
	String overlaySection = "overlay";

	@ConfigSection(
		name = "Advanced",
		description = "Hiscore lookup settings",
		position = 30,
		closedByDefault = true
	)
	String advancedSection = "advanced";

	@ConfigItem(
		keyName = "showChatMessages",
		name = "Chat messages",
		description = "Send a chat message when you overtake someone. Turn this off to keep only the goal overlay.",
		section = messagesSection,
		position = 0
	)
	default boolean showChatMessages()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showPlayerName",
		name = "Show overtaken player's name",
		description = "Include the name of the player you just passed (public hiscores data)",
		section = messagesSection,
		position = 1
	)
	default boolean showPlayerName()
	{
		return true;
	}

	@ConfigItem(
		keyName = "minXp",
		name = "Min XP between messages",
		description = "Per skill: only send a message once you've gained at least this much XP since the last one.<br>"
			+ "Overtakes in between are batched into the next message. 0 = message on every overtake.",
		section = messagesSection,
		position = 2
	)
	@Range(max = 100_000_000)
	@Units(" xp")
	default int minXp()
	{
		return 1000;
	}

	@ConfigItem(
		keyName = "minSeconds",
		name = "Min time between messages",
		description = "Per skill: minimum time between two messages. 0 = no limit.",
		section = messagesSection,
		position = 3
	)
	@Range(max = 3600)
	@Units(Units.SECONDS)
	default int minSeconds()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "checkAllSkills",
		name = "Check all / none",
		description = "Tick to tick every skill below, untick to untick them all. You can then adjust individual skills.",
		section = skillsSection,
		position = -1
	)
	default boolean checkAllSkills()
	{
		return true;
	}

	@ConfigItem(
		keyName = "trackOverall",
		name = "Overall",
		description = "Chat messages for Overall",
		section = skillsSection,
		position = 0
	)
	default boolean trackOverall()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalOverall",
		name = "Target rank",
		description = "Your target hiscore rank for Overall, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 1
	)
	@Range(max = 10_000_000)
	default int goalOverall()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackAttack",
		name = "Attack",
		description = "Chat messages for Attack",
		section = skillsSection,
		position = 2
	)
	default boolean trackAttack()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalAttack",
		name = "Target rank",
		description = "Your target hiscore rank for Attack, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 3
	)
	@Range(max = 10_000_000)
	default int goalAttack()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackDefence",
		name = "Defence",
		description = "Chat messages for Defence",
		section = skillsSection,
		position = 4
	)
	default boolean trackDefence()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalDefence",
		name = "Target rank",
		description = "Your target hiscore rank for Defence, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 5
	)
	@Range(max = 10_000_000)
	default int goalDefence()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackStrength",
		name = "Strength",
		description = "Chat messages for Strength",
		section = skillsSection,
		position = 6
	)
	default boolean trackStrength()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalStrength",
		name = "Target rank",
		description = "Your target hiscore rank for Strength, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 7
	)
	@Range(max = 10_000_000)
	default int goalStrength()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackHitpoints",
		name = "Hitpoints",
		description = "Chat messages for Hitpoints",
		section = skillsSection,
		position = 8
	)
	default boolean trackHitpoints()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalHitpoints",
		name = "Target rank",
		description = "Your target hiscore rank for Hitpoints, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 9
	)
	@Range(max = 10_000_000)
	default int goalHitpoints()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackRanged",
		name = "Ranged",
		description = "Chat messages for Ranged",
		section = skillsSection,
		position = 10
	)
	default boolean trackRanged()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalRanged",
		name = "Target rank",
		description = "Your target hiscore rank for Ranged, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 11
	)
	@Range(max = 10_000_000)
	default int goalRanged()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackPrayer",
		name = "Prayer",
		description = "Chat messages for Prayer",
		section = skillsSection,
		position = 12
	)
	default boolean trackPrayer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalPrayer",
		name = "Target rank",
		description = "Your target hiscore rank for Prayer, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 13
	)
	@Range(max = 10_000_000)
	default int goalPrayer()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackMagic",
		name = "Magic",
		description = "Chat messages for Magic",
		section = skillsSection,
		position = 14
	)
	default boolean trackMagic()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalMagic",
		name = "Target rank",
		description = "Your target hiscore rank for Magic, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 15
	)
	@Range(max = 10_000_000)
	default int goalMagic()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackCooking",
		name = "Cooking",
		description = "Chat messages for Cooking",
		section = skillsSection,
		position = 16
	)
	default boolean trackCooking()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalCooking",
		name = "Target rank",
		description = "Your target hiscore rank for Cooking, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 17
	)
	@Range(max = 10_000_000)
	default int goalCooking()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackWoodcutting",
		name = "Woodcutting",
		description = "Chat messages for Woodcutting",
		section = skillsSection,
		position = 18
	)
	default boolean trackWoodcutting()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalWoodcutting",
		name = "Target rank",
		description = "Your target hiscore rank for Woodcutting, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 19
	)
	@Range(max = 10_000_000)
	default int goalWoodcutting()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackFletching",
		name = "Fletching",
		description = "Chat messages for Fletching",
		section = skillsSection,
		position = 20
	)
	default boolean trackFletching()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalFletching",
		name = "Target rank",
		description = "Your target hiscore rank for Fletching, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 21
	)
	@Range(max = 10_000_000)
	default int goalFletching()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackFishing",
		name = "Fishing",
		description = "Chat messages for Fishing",
		section = skillsSection,
		position = 22
	)
	default boolean trackFishing()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalFishing",
		name = "Target rank",
		description = "Your target hiscore rank for Fishing, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 23
	)
	@Range(max = 10_000_000)
	default int goalFishing()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackFiremaking",
		name = "Firemaking",
		description = "Chat messages for Firemaking",
		section = skillsSection,
		position = 24
	)
	default boolean trackFiremaking()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalFiremaking",
		name = "Target rank",
		description = "Your target hiscore rank for Firemaking, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 25
	)
	@Range(max = 10_000_000)
	default int goalFiremaking()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackCrafting",
		name = "Crafting",
		description = "Chat messages for Crafting",
		section = skillsSection,
		position = 26
	)
	default boolean trackCrafting()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalCrafting",
		name = "Target rank",
		description = "Your target hiscore rank for Crafting, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 27
	)
	@Range(max = 10_000_000)
	default int goalCrafting()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackSmithing",
		name = "Smithing",
		description = "Chat messages for Smithing",
		section = skillsSection,
		position = 28
	)
	default boolean trackSmithing()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalSmithing",
		name = "Target rank",
		description = "Your target hiscore rank for Smithing, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 29
	)
	@Range(max = 10_000_000)
	default int goalSmithing()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackMining",
		name = "Mining",
		description = "Chat messages for Mining",
		section = skillsSection,
		position = 30
	)
	default boolean trackMining()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalMining",
		name = "Target rank",
		description = "Your target hiscore rank for Mining, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 31
	)
	@Range(max = 10_000_000)
	default int goalMining()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackHerblore",
		name = "Herblore",
		description = "Chat messages for Herblore",
		section = skillsSection,
		position = 32
	)
	default boolean trackHerblore()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalHerblore",
		name = "Target rank",
		description = "Your target hiscore rank for Herblore, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 33
	)
	@Range(max = 10_000_000)
	default int goalHerblore()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackAgility",
		name = "Agility",
		description = "Chat messages for Agility",
		section = skillsSection,
		position = 34
	)
	default boolean trackAgility()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalAgility",
		name = "Target rank",
		description = "Your target hiscore rank for Agility, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 35
	)
	@Range(max = 10_000_000)
	default int goalAgility()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackThieving",
		name = "Thieving",
		description = "Chat messages for Thieving",
		section = skillsSection,
		position = 36
	)
	default boolean trackThieving()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalThieving",
		name = "Target rank",
		description = "Your target hiscore rank for Thieving, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 37
	)
	@Range(max = 10_000_000)
	default int goalThieving()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackSlayer",
		name = "Slayer",
		description = "Chat messages for Slayer",
		section = skillsSection,
		position = 38
	)
	default boolean trackSlayer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalSlayer",
		name = "Target rank",
		description = "Your target hiscore rank for Slayer, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 39
	)
	@Range(max = 10_000_000)
	default int goalSlayer()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackFarming",
		name = "Farming",
		description = "Chat messages for Farming",
		section = skillsSection,
		position = 40
	)
	default boolean trackFarming()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalFarming",
		name = "Target rank",
		description = "Your target hiscore rank for Farming, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 41
	)
	@Range(max = 10_000_000)
	default int goalFarming()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackRunecraft",
		name = "Runecraft",
		description = "Chat messages for Runecraft",
		section = skillsSection,
		position = 42
	)
	default boolean trackRunecraft()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalRunecraft",
		name = "Target rank",
		description = "Your target hiscore rank for Runecraft, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 43
	)
	@Range(max = 10_000_000)
	default int goalRunecraft()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackHunter",
		name = "Hunter",
		description = "Chat messages for Hunter",
		section = skillsSection,
		position = 44
	)
	default boolean trackHunter()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalHunter",
		name = "Target rank",
		description = "Your target hiscore rank for Hunter, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 45
	)
	@Range(max = 10_000_000)
	default int goalHunter()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackConstruction",
		name = "Construction",
		description = "Chat messages for Construction",
		section = skillsSection,
		position = 46
	)
	default boolean trackConstruction()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalConstruction",
		name = "Target rank",
		description = "Your target hiscore rank for Construction, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 47
	)
	@Range(max = 10_000_000)
	default int goalConstruction()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "trackSailing",
		name = "Sailing",
		description = "Chat messages for Sailing",
		section = skillsSection,
		position = 48
	)
	default boolean trackSailing()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalSailing",
		name = "Target rank",
		description = "Your target hiscore rank for Sailing, e.g. 9000. 0 = no target.",
		section = skillsSection,
		position = 49
	)
	@Range(max = 10_000_000)
	default int goalSailing()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "showGoalOverlay",
		name = "Show goal overlay",
		description = "Show rank goal progress bars on screen. Hold Alt (Option on Mac) and drag to move it.",
		section = overlaySection,
		position = 0
	)
	default boolean showGoalOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showXpToNextRank",
		name = "Show XP to next rank",
		description = "Show how much XP you need to overtake the next player above you, on the goal overlay and in chat messages",
		section = overlaySection,
		position = 1
	)
	default boolean showXpToNextRank()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showXpToGoal",
		name = "Show XP till goal",
		description = "Show how much XP you need to reach your goal rank, based on whoever holds that rank right now",
		section = overlaySection,
		position = 2
	)
	default boolean showXpToGoal()
	{
		return true;
	}

	@ConfigItem(
		keyName = "goalBarColour",
		name = "Progress bar colour",
		description = "Colour of the filled part of the progress bar",
		section = overlaySection,
		position = 3
	)
	default Color goalBarColour()
	{
		return new Color(46, 204, 113);
	}

	@ConfigItem(
		keyName = "overlayWidth",
		name = "Overlay width",
		description = "Width of the goal overlay in pixels (100-300)",
		section = overlaySection,
		position = 4
	)
	@Range(min = 100, max = 300)
	@Units(Units.PIXELS)
	default int overlayWidth()
	{
		return 140;
	}

	@ConfigItem(
		keyName = "refreshMinutes",
		name = "Hiscores refresh interval",
		description = "How often your rank and the players above you are re-downloaded while you're gaining XP.<br>"
			+ "Minimum 5 minutes, maximum 240.",
		section = advancedSection,
		position = 0
	)
	@Range(min = 5, max = 240)
	@Units(Units.MINUTES)
	default int refreshMinutes()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "hiscoreType",
		name = "Hiscore table",
		description = "Which hiscores to compare against. Auto-detect uses your account type.",
		section = advancedSection,
		position = 1
	)
	default HiscoreType hiscoreType()
	{
		return HiscoreType.AUTO;
	}

	@ConfigItem(
		keyName = "debugMessages",
		name = "Debug messages",
		description = "Show status messages in chat about hiscore loading (use this to find out why nothing is happening)",
		section = advancedSection,
		position = 2
	)
	default boolean debugMessages()
	{
		return false;
	}
}

package com.hiscoreschaser;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class HiscoresChaserPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(HiscoresChaserPlugin.class);
		RuneLite.main(args);
	}
}

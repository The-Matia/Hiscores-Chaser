package com.hiscoreschaser;

public enum HiscoreType
{
	AUTO("Auto-detect", null),
	NORMAL("Regular", "hiscore_oldschool"),
	IRONMAN("Ironman", "hiscore_oldschool_ironman"),
	HARDCORE("Hardcore Ironman", "hiscore_oldschool_hardcore_ironman"),
	ULTIMATE("Ultimate Ironman", "hiscore_oldschool_ultimate");

	private final String label;
	private final String path;

	HiscoreType(String label, String path)
	{
		this.label = label;
		this.path = path;
	}

	String getPath()
	{
		return path;
	}

	/** Maps the in-game ironman varbit (0 none, 1 ironman, 2 ultimate, 3 hardcore) to a table. */
	static HiscoreType fromIronmanVarbit(int value)
	{
		switch (value)
		{
			case 1:
				return IRONMAN;
			case 2:
				return ULTIMATE;
			case 3:
				return HARDCORE;
			default:
				return NORMAL;
		}
	}

	@Override
	public String toString()
	{
		return label;
	}
}

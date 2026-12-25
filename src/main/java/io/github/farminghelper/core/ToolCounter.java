package io.github.farminghelper.core;

/** Farming tools count the crops they harvest. The change in that number is the crops you just got. */
public final class ToolCounter {
	private String tool = "";
	private long count = -1;

	/** Returns the new crops since the last call. Holding another tool starts over and returns 0. */
	public long update(String toolId, long newCount) {
		boolean sameTool = toolId.equals(tool) && count >= 0;
		long gained = sameTool ? Math.max(0, newCount - count) : 0;
		tool = toolId;
		count = newCount;
		return gained;
	}
}

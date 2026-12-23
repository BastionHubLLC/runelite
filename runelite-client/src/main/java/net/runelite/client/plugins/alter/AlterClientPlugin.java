/*
 * Copyright (c) 2026, Alter contributors
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED,
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package net.runelite.client.plugins.alter;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemID;
import net.runelite.api.Menu;
import net.runelite.api.MenuEntry;
import net.runelite.api.Skill;
import net.runelite.api.VarPlayer;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.widgets.ComponentID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.regenmeter.RegenMeterPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = "Alter Server Support",
	description = "Fixes axe reversion menu actions on Alter",
	hidden = true
)
public class AlterClientPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(AlterClientPlugin.class);
	private static final int ALTER_WORLD_ID = 255;
	private static final Set<Integer> REVERSION_AXES = Set.of(
		ItemID.INFERNAL_AXE,
		ItemID.INFERNAL_AXE_OR,
		ItemID.INFERNAL_AXE_OR_30347,
		ItemID.CRYSTAL_AXE);

	@Inject
	private Client client;

	@Inject
	private PluginManager pluginManager;

	private boolean loggedRegenDiagnostics;

	static boolean isAlterWorld(int worldId)
	{
		return worldId == ALTER_WORLD_ID;
	}

	static boolean isReversionAxe(int itemId)
	{
		return REVERSION_AXES.contains(itemId);
	}

	static int getRevertItemOp(int itemId, String[] inventoryActions)
	{
		if (!isReversionAxe(itemId) || inventoryActions == null)
		{
			return -1;
		}

		int checkIndex = getActionIndex(inventoryActions, "Check");
		if (checkIndex >= 0)
		{
			return checkIndex + 1;
		}

		int revertIndex = getActionIndex(inventoryActions, "Revert");
		return revertIndex >= 0 ? revertIndex + 1 : -1;
	}

	private static int getActionIndex(String[] inventoryActions, String action)
	{
		for (int i = 0; i < inventoryActions.length; i++)
		{
			if (action.equalsIgnoreCase(inventoryActions[i]))
			{
				return i;
			}
		}
		return -1;
	}

	private void logRegenDiagnosticsOnce()
	{
		if (loggedRegenDiagnostics || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		loggedRegenDiagnostics = true;
		Widget healthOrb = client.getWidget(ComponentID.MINIMAP_HEALTH_ORB);
		Widget specialOrb = client.getWidget(ComponentID.MINIMAP_SPEC_ORB);
		List<Integer> rootWidgetIds = new ArrayList<>();
		List<String> topRightTextWidgets = new ArrayList<>();
		Set<Integer> visitedWidgetIds = new HashSet<>();
		for (Widget root : client.getWidgetRoots())
		{
			if (root != null)
			{
				rootWidgetIds.add(root.getId());
				collectTopRightTextWidgets(root, visitedWidgetIds, topRightTextWidgets);
			}
		}
		int[] clientVarps = client.getVarps();
		int[] serverVarps = client.getServerVarps();
		RegenMeterPlugin regenMeter = pluginManager.getPlugins().stream()
			.filter(RegenMeterPlugin.class::isInstance)
			.map(RegenMeterPlugin.class::cast)
			.findFirst()
			.orElse(null);

		log.info("RuneLite regen diagnostics: world={}, isAlterWorld={}, regenMeterLoaded={}, regenMeterEnabled={}, " +
			"hpPercent={}, specPercent={}, hpCurrent={}, hpBase={}, specialEnergy={}, clientVarp300={}, " +
			"serverVarp300={}, healthOrb={}, specialOrb={}, rootWidgetIds={}, topRightTextWidgets={}",
			client.getWorld(),
			isAlterWorld(client.getWorld()),
			regenMeter != null,
			regenMeter != null && pluginManager.isPluginEnabled(regenMeter),
			regenMeter == null ? null : regenMeter.getHitpointsPercentage(),
			regenMeter == null ? null : regenMeter.getSpecialPercentage(),
			client.getBoostedSkillLevel(Skill.HITPOINTS),
			client.getRealSkillLevel(Skill.HITPOINTS),
			client.getVarpValue(VarPlayer.SPECIAL_ATTACK_PERCENT),
			clientVarps.length > 300 ? clientVarps[300] : -1,
			serverVarps.length > 300 ? serverVarps[300] : -1,
			getWidgetStatus(healthOrb),
			getWidgetStatus(specialOrb),
			rootWidgetIds,
			topRightTextWidgets);
	}

	private void collectTopRightTextWidgets(Widget widget, Set<Integer> visitedWidgetIds, List<String> textWidgets)
	{
		if (widget == null || textWidgets.size() >= 80 || !visitedWidgetIds.add(widget.getId()))
		{
			return;
		}

		Rectangle bounds = widget.getBounds();
		String text = widget.getText();
		if (bounds != null && bounds.x + bounds.width >= client.getCanvasWidth() / 2 &&
			bounds.y < 240 && text != null && !text.isBlank())
		{
			textWidgets.add("id=" + widget.getId() + ", text=" + text + ", bounds=" + bounds);
		}

		collectTopRightTextWidgets(widget.getChildren(), visitedWidgetIds, textWidgets);
		collectTopRightTextWidgets(widget.getDynamicChildren(), visitedWidgetIds, textWidgets);
		collectTopRightTextWidgets(widget.getStaticChildren(), visitedWidgetIds, textWidgets);
		collectTopRightTextWidgets(widget.getNestedChildren(), visitedWidgetIds, textWidgets);
	}

	private void collectTopRightTextWidgets(Widget[] widgets, Set<Integer> visitedWidgetIds, List<String> textWidgets)
	{
		if (widgets == null)
		{
			return;
		}

		for (Widget widget : widgets)
		{
			collectTopRightTextWidgets(widget, visitedWidgetIds, textWidgets);
		}
	}

	private static String getWidgetStatus(Widget widget)
	{
		return widget == null ? "missing" : "hidden=" + widget.isHidden() + ", bounds=" + widget.getBounds();
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		logRegenDiagnosticsOnce();

		if (!isAlterWorld(client.getWorld()))
		{
			return;
		}

		MenuEntry entry = event.getMenuEntry();
		int itemId = event.getItemId();
		if (!entry.isItemOp() || !isReversionAxe(itemId))
		{
			return;
		}

		int revertItemOp = getRevertItemOp(itemId, client.getItemDefinition(itemId).getInventoryActions());
		if (revertItemOp < 1)
		{
			return;
		}

		Menu menu = client.getMenu();
		boolean keptRevert = false;
		for (MenuEntry menuEntry : menu.getMenuEntries())
		{
			if (menuEntry.getItemId() != itemId ||
				menuEntry.getParam0() != entry.getParam0() ||
				menuEntry.getParam1() != entry.getParam1() ||
				!menuEntry.isItemOp())
			{
				continue;
			}

			if ("Check".equalsIgnoreCase(menuEntry.getOption()))
			{
				if (menuEntry.getItemOp() == revertItemOp)
				{
					menuEntry.setOption("Revert");
				}
				else
				{
					menu.removeMenuEntry(menuEntry);
					continue;
				}
			}

			if ("Revert".equalsIgnoreCase(menuEntry.getOption()))
			{
				if (menuEntry.getItemOp() != revertItemOp || keptRevert)
				{
					menu.removeMenuEntry(menuEntry);
				}
				else
				{
					keptRevert = true;
				}
			}
		}
	}
}
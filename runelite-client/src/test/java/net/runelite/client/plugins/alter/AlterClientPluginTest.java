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

import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemID;
import net.runelite.api.Menu;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.client.menus.TestMenuEntry;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class AlterClientPluginTest
{
	@Mock
	private Client client;

	@Mock
	private Menu menu;

	@Mock
	private ItemComposition itemComposition;

	@InjectMocks
	private AlterClientPlugin plugin;

	@Test
	public void testCrystalAxeCheckBecomesOneWorkingRevert()
	{
		TestMenuEntry check = createItemEntry("Check", ItemID.CRYSTAL_AXE, 2, 4, 149);
		TestMenuEntry nativeRevert = createItemEntry("Revert", ItemID.CRYSTAL_AXE, 3, 4, 149);
		when(client.getWorld()).thenReturn(255);
		when(client.getItemDefinition(ItemID.CRYSTAL_AXE)).thenReturn(itemComposition);
		when(itemComposition.getInventoryActions()).thenReturn(new String[]{"Wield", "Check", "Revert", null, "Drop"});
		when(client.getMenu()).thenReturn(menu);
		when(menu.getMenuEntries()).thenReturn(new MenuEntry[]{nativeRevert, check});

		plugin.onMenuEntryAdded(new MenuEntryAdded(check));

		assertEquals("Revert", check.getOption());
		assertEquals(2, check.getItemOp());
		verify(menu).removeMenuEntry(nativeRevert);
		verify(menu, never()).removeMenuEntry(check);
	}

	@Test
	public void testInfernalAxeCheckBecomesRevert()
	{
		TestMenuEntry check = createItemEntry("Check", ItemID.INFERNAL_AXE_OR_30347, 2, 6, 149);
		when(client.getWorld()).thenReturn(255);
		when(client.getItemDefinition(ItemID.INFERNAL_AXE_OR_30347)).thenReturn(itemComposition);
		when(itemComposition.getInventoryActions()).thenReturn(new String[]{"Wield", "Check", null, null, "Drop"});
		when(client.getMenu()).thenReturn(menu);
		when(menu.getMenuEntries()).thenReturn(new MenuEntry[]{check});

		plugin.onMenuEntryAdded(new MenuEntryAdded(check));

		assertEquals("Revert", check.getOption());
		assertEquals(2, check.getItemOp());
		verify(menu, never()).removeMenuEntry(check);
	}

	@Test
	public void testDoesNotChangeMenusOutsideAlterWorld()
	{
		TestMenuEntry check = createItemEntry("Check", ItemID.INFERNAL_AXE, 2, 6, 149);
		when(client.getWorld()).thenReturn(301);

		plugin.onMenuEntryAdded(new MenuEntryAdded(check));

		assertEquals("Check", check.getOption());
		verify(client, never()).getMenu();
	}

	@Test
	public void testOnlyRegisteredAxeVariantsAreChanged()
	{
		assertTrue(AlterClientPlugin.isAlterWorld(255));
		assertFalse(AlterClientPlugin.isAlterWorld(301));
		assertTrue(AlterClientPlugin.isReversionAxe(ItemID.INFERNAL_AXE));
		assertTrue(AlterClientPlugin.isReversionAxe(ItemID.INFERNAL_AXE_OR));
		assertTrue(AlterClientPlugin.isReversionAxe(ItemID.INFERNAL_AXE_OR_30347));
		assertTrue(AlterClientPlugin.isReversionAxe(ItemID.CRYSTAL_AXE));
		assertFalse(AlterClientPlugin.isReversionAxe(ItemID.INFERNAL_AXE_UNCHARGED));
		assertFalse(AlterClientPlugin.isReversionAxe(ItemID.CRYSTAL_AXE_INACTIVE));
	}

	private static TestMenuEntry createItemEntry(String option, int itemId, int itemOp, int slot, int widgetId)
	{
		TestMenuEntry entry = new TestMenuEntry();
		entry.setOption(option);
		entry.setItemId(itemId);
		entry.setItemOp(itemOp);
		entry.setParam0(slot);
		entry.setParam1(widgetId);
		return entry;
	}
}
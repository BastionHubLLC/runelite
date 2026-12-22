/*
 * Copyright (c) 2026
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
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package net.runelite.client.chat;

import java.lang.reflect.Method;
import net.runelite.api.Client;
import net.runelite.api.VarClientStr;
import net.runelite.api.events.CommandExecuted;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class ChatInputManagerTest
{
	@Mock
	private Client client;

	@Mock
	private EventBus eventBus;

	@Mock
	private ClientThread clientThread;

	@InjectMocks
	private ChatInputManager chatInputManager;

	@Test
	public void testBankCommandBypassesLocalHandlingOnAlterWorld() throws Exception
	{
		when(client.getVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT)).thenReturn("::bank");
		when(client.getWorld()).thenReturn(255);

		invokeRunCommand();

		verify(client).setVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT, "::alterbankforward");
		verify(eventBus, never()).post(any(CommandExecuted.class));
	}

	@Test
	public void testBankCommandRemainsLocalOnOtherWorlds() throws Exception
	{
		when(client.getVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT)).thenReturn("::bank");
		when(client.getWorld()).thenReturn(301);

		invokeRunCommand();

		verify(client, never()).setVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT, "::alterbankforward");
		verify(eventBus).post(any(CommandExecuted.class));
	}

	@Test
	public void testOnlyExactBankCommandIsForwarded() throws Exception
	{
		when(client.getVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT)).thenReturn("::bank extra");
		when(client.getWorld()).thenReturn(255);

		invokeRunCommand();

		verify(client, never()).setVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT, "::alterbankforward");
		verify(eventBus).post(any(CommandExecuted.class));
	}

	@Test
	public void testBankCommandMatchingIsCaseInsensitive() throws Exception
	{
		when(client.getVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT)).thenReturn("::BANK");
		when(client.getWorld()).thenReturn(255);

		invokeRunCommand();

		verify(client).setVarcStrValue(VarClientStr.CHATBOX_TYPED_TEXT, "::alterbankforward");
		verify(eventBus, never()).post(any(CommandExecuted.class));
	}

	private void invokeRunCommand() throws Exception
	{
		Method runCommand = ChatInputManager.class.getDeclaredMethod("runCommand");
		runCommand.setAccessible(true);
		runCommand.invoke(chatInputManager);
	}
}
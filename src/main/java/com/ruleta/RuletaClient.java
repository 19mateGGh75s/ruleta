package com.ruleta;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class RuletaClient implements ClientModInitializer {

	// Se abre la pantalla en el siguiente tick, porque al terminar de ejecutar
	// un comando el chat cierra la pantalla actual (y taparía la nuestra).
	private static boolean pendingOpen = false;
	private static RuletaScreen.Color pendingChoice = null;

	private static void request(RuletaScreen.Color choice) {
		pendingOpen = true;
		pendingChoice = choice;
	}

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(
				ClientCommandManager.literal("ruleta")
					.executes(ctx -> {
						request(null);
						return 1;
					})
					.then(ClientCommandManager.literal("roja").executes(ctx -> {
						request(RuletaScreen.Color.ROJO);
						return 1;
					}))
					.then(ClientCommandManager.literal("negra").executes(ctx -> {
						request(RuletaScreen.Color.NEGRO);
						return 1;
					}))
			)
		);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (pendingOpen) {
				pendingOpen = false;
				RuletaScreen.Color choice = pendingChoice;
				pendingChoice = null;
				client.setScreen(new RuletaScreen(choice));
			}
		});
	}
}

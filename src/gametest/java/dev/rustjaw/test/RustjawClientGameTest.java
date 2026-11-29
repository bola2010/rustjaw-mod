package dev.rustjaw.test;

import dev.rustjaw.client.fx.ClientConfig;
import dev.rustjaw.client.fx.HauntClient;
import dev.rustjaw.client.fx.JumpscareOverlay;
import dev.rustjaw.client.fx.JumpscareStyle;
import dev.rustjaw.client.screen.ShowtimeRemoteScreen;
import dev.rustjaw.registry.RustjawEntities;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;

/**
 * End-to-end check on a real dedicated server + client: renders Rustjaw, the
 * haunted ambience, every jumpscare style and the remote menu (screenshots),
 * then lets the AI hunt a survival player and asserts it lands a jumpscare.
 */
public class RustjawClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestDedicatedServerContext server = ctx.worldBuilder().createServer();
			 TestDedicatedServerConnection conn = server.connect()) {
			conn.waitForChunksRender();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("execute as @a at @s run fill ~-8 ~-1 ~-8 ~8 ~-1 ~12 minecraft:polished_deepslate");
			server.runCommand("execute as @a at @s run fill ~-8 ~ ~-8 ~8 ~5 ~12 minecraft:air");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
			ctx.waitTicks(20);

			// 1. Rustjaw standing in daylight, 4 blocks in front of the camera
			server.runCommand("execute as @a at @s run summon rustjaw:rustjaw ~ ~ ~4 {NoAI:1b,Rotation:[180f,0f]}");
			conn.waitForClientboundEntityUpdates(RustjawEntities.RUSTJAW);
			ctx.waitTicks(30);
			ctx.takeScreenshot("01-rustjaw-day");

			// 2. the haunting: night, storm, red fog, vignette, heartbeat (Rustjaw is close)
			server.runCommand("rustjaw haunt on");
			ctx.waitFor(mc -> HauntClient.isActive(), 100);
			ctx.waitTicks(140);
			ctx.takeScreenshot("02-haunted");

			// 3. every jumpscare style
			int n = 3;
			for (JumpscareStyle style : new JumpscareStyle[]{JumpscareStyle.LUNGE, JumpscareStyle.STATIC, JumpscareStyle.GLITCH, JumpscareStyle.SOUND_ONLY}) {
				ctx.runOnClient(mc -> ClientConfig.setStyle(style));
				server.runCommand("rustjaw jumpscare @a");
				ctx.waitFor(mc -> JumpscareOverlay.isPlaying(), 100);
				ctx.waitTicks(style == JumpscareStyle.STATIC ? 4 : 2);
				ctx.takeScreenshot(String.format("%02d-jumpscare-%s-a", n, style.key()));
				ctx.waitTicks(10);
				ctx.takeScreenshot(String.format("%02d-jumpscare-%s-b", n, style.key()));
				ctx.waitFor(mc -> !JumpscareOverlay.isPlaying(), 200);
				n++;
			}
			ctx.runOnClient(mc -> ClientConfig.setStyle(JumpscareStyle.LUNGE));

			// 4. the remote menu, opened by right-clicking the item
			server.runCommand("rustjaw dismiss");
			server.runCommand("item replace entity @a weapon.mainhand with rustjaw:showtime_remote");
			ctx.waitTicks(10);
			ctx.getInput().pressKey(options -> options.keyUse);
			ctx.waitForScreen(ShowtimeRemoteScreen.class);
			ctx.waitTicks(5);
			ctx.takeScreenshot("07-remote-menu");

			// 5. AI: survival player, Rustjaw summoned from the remote must hunt and catch them
			server.runCommand("gamemode survival @a");
			server.runCommand("effect give @a resistance 120 4 true");
			server.runCommand("effect give @a regeneration 120 4 true");
			ctx.waitTicks(5);
			ctx.clickScreenButton("screen.rustjaw.remote.summon_behind");
			ctx.waitFor(mc -> mc.gui.screen() == null, 100);
			ctx.waitFor(mc -> mc.level != null && !mc.level.getEntitiesOfClass(dev.rustjaw.entity.RustjawEntity.class,
				mc.player.getBoundingBox().inflate(32)).isEmpty(), 100);
			ctx.takeScreenshot("08-summoned-behind");
			ctx.waitFor(mc -> JumpscareOverlay.isPlaying(), 600);
			ctx.waitTicks(4);
			ctx.takeScreenshot("09-caught");
			ctx.waitFor(mc -> !JumpscareOverlay.isPlaying(), 200);

			server.runCommand("rustjaw haunt off");
			server.runCommand("rustjaw dismiss");
			ctx.waitTicks(20);
		}
	}
}

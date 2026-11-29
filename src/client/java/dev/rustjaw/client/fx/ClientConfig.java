package dev.rustjaw.client.fx;

import dev.rustjaw.Rustjaw;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** Per-player visual preferences, stored in config/rustjaw-client.properties. */
public final class ClientConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rustjaw-client.properties");
	private static JumpscareStyle style = JumpscareStyle.LUNGE;

	private ClientConfig() {
	}

	public static JumpscareStyle style() {
		return style;
	}

	public static void setStyle(JumpscareStyle value) {
		style = value;
		save();
	}

	public static void load() {
		if (!Files.exists(FILE)) {
			return;
		}
		Properties props = new Properties();
		try (Reader reader = Files.newBufferedReader(FILE)) {
			props.load(reader);
			style = JumpscareStyle.byKey(props.getProperty("jumpscare_style", "lunge"));
		} catch (IOException e) {
			Rustjaw.LOGGER.warn("Could not read {}", FILE, e);
		}
	}

	private static void save() {
		Properties props = new Properties();
		props.setProperty("jumpscare_style", style.key());
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			props.store(writer, "Rustjaw client settings");
		} catch (IOException e) {
			Rustjaw.LOGGER.warn("Could not write {}", FILE, e);
		}
	}
}

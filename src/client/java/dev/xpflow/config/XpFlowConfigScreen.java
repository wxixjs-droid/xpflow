package dev.xpflow.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

public class XpFlowConfigScreen extends Screen {
	private final Screen parent;

	public XpFlowConfigScreen(Screen parent) {
		super(Component.translatable("xpflow.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		XpFlowConfig c = XpFlowConfig.get();
		int w = 310;
		int x = this.width / 2 - w / 2;
		int half = (w - 6) / 2;
		int y = this.height / 2 - 90;

		toggle(x, y, half, "xpflow.option.enabled", () -> c.enabled, v -> c.enabled = v);
		toggle(x + half + 6, y, half, "xpflow.option.physics", () -> c.physics, v -> c.physics = v);
		y += 24;
		toggle(x, y, w, "xpflow.option.bar_sound", () -> c.barSound, v -> c.barSound = v);
		y += 30;

		slider(x, y, w, (c.bounciness - 0.1) / 0.75,
				v -> c.bounciness = (float) (0.1 + v * 0.75),
				v -> Component.translatable("xpflow.option.bounciness", Math.round((0.1 + v * 0.75) * 100)));
		y += 24;
		slider(x, y, w, (c.orbScale - 0.3) / 1.2,
				v -> c.orbScale = (float) (0.3 + v * 1.2),
				v -> Component.translatable("xpflow.option.orb_scale", Math.round((0.3 + v * 1.2) * 100)));
		y += 24;
		slider(x, y, w, (c.flightTime - 0.25) / 0.95,
				v -> c.flightTime = (float) (0.25 + v * 0.95),
				v -> Component.translatable("xpflow.option.flight_time", String.format(Locale.ROOT, "%.2f", 0.25 + v * 0.95)));
		y += 24;
		slider(x, y, w, c.waveStrength / 2.0,
				v -> c.waveStrength = (float) (v * 2.0),
				v -> Component.translatable("xpflow.option.wave", Math.round(v * 200)));
		y += 32;

		addRenderableWidget(Button.builder(Component.translatable("xpflow.reset"), b -> {
			XpFlowConfig.reset();
			this.minecraft.gui.setScreen(new XpFlowConfigScreen(this.parent));
		}).bounds(x, y, half, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("xpflow.done"), b -> onClose())
				.bounds(x + half + 6, y, half, 20).build());
	}

	private void toggle(int x, int y, int w, String key, BooleanSupplier get, Consumer<Boolean> set) {
		addRenderableWidget(Button.builder(label(key, get.getAsBoolean()), b -> {
			boolean next = !get.getAsBoolean();
			set.accept(next);
			b.setMessage(label(key, next));
			XpFlowConfig.save();
		}).bounds(x, y, w, 20).build());
	}

	private static Component label(String key, boolean on) {
		return Component.translatable(key).append(": ").append(Component.translatable(on ? "xpflow.on" : "xpflow.off"));
	}

	private void slider(int x, int y, int w, double value, DoubleConsumer set, DoubleFunction<Component> text) {
		double v0 = Math.clamp(value, 0.0, 1.0);
		addRenderableWidget(new AbstractSliderButton(x, y, w, 20, text.apply(v0), v0) {
			@Override
			protected void updateMessage() {
				setMessage(text.apply(this.value));
			}

			@Override
			protected void applyValue() {
				set.accept(this.value);
				XpFlowConfig.save();
			}
		});
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor gui) {
		super.extractRenderState(gui);
		gui.centeredText(this.font, this.title, this.width / 2, this.height / 2 - 112, 0xFF80FF20);
	}

	@Override
	public void onClose() {
		XpFlowConfig.save();
		this.minecraft.gui.setScreen(this.parent);
	}
}

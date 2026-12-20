package com.ruleta;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.util.Random;

public class RuletaScreen extends Screen {

	public enum Color { NEGRO, ROJO }

	// Colores (ARGB)
	private static final int C_NEGRO = 0xFF101010;
	private static final int C_ROJO = 0xFFC8141E;
	private static final int C_ORO = 0xFFD4AF37;

	private static final long DURACION_MS = 6000;
	private static final int VUELTAS = 6;

	private final Random random = new Random();

	private Color pendienteInicial;
	private Color eleccion = null;
	private boolean girando = false;
	private boolean terminado = false;

	private long inicioMs;
	private double anguloInicial = 90;   // grados, 0 = derecha, 90 = arriba (sentido antihorario)
	private double anguloFinal = 90;
	private double anguloTotal = 0;
	private double anguloActual = 90;

	private ButtonWidget botonRojo;
	private ButtonWidget botonNegro;

	public RuletaScreen(Color inicial) {
		super(Text.literal("Ruleta"));
		this.pendienteInicial = inicial;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int s = radio();
		int cy = centroY();
		int by = cy + s + 12;

		botonRojo = ButtonWidget.builder(
			Text.literal("Rojo").formatted(Formatting.RED),
			b -> iniciar(Color.ROJO)
		).dimensions(cx - 105, by, 100, 20).build();

		botonNegro = ButtonWidget.builder(
			Text.literal("Negro").formatted(Formatting.DARK_GRAY),
			b -> iniciar(Color.NEGRO)
		).dimensions(cx + 5, by, 100, 20).build();

		this.addDrawableChild(botonRojo);
		this.addDrawableChild(botonNegro);

		botonRojo.active = !girando;
		botonNegro.active = !girando;

		if (pendienteInicial != null) {
			Color c = pendienteInicial;
			pendienteInicial = null;
			iniciar(c);
		}
	}

	private int radio() {
		return Math.max(40, Math.min(90, (this.height - 110) / 2));
	}

	private int centroY() {
		return this.height / 2 - 10;
	}

	private static double normalizar(double grados) {
		double r = grados % 360.0;
		if (r < 0) r += 360.0;
		return r;
	}

	private void iniciar(Color color) {
		if (girando) return;
		eleccion = color;
		terminado = false;
		girando = true;
		inicioMs = Util.getMeasuringTimeMs();

		// Negro = triángulos de arriba y derecha  -> de -45° a 135°
		// Rojo  = triángulos de abajo e izquierda -> de 135° a 315°
		// Dejamos 15° de margen para que la pelota no pare sobre una línea.
		double objetivo;
		if (color == Color.NEGRO) {
			objetivo = -30 + random.nextDouble() * 150;   // -30 .. 120
		} else {
			objetivo = 150 + random.nextDouble() * 150;   // 150 .. 300
		}
		anguloFinal = normalizar(objetivo);
		anguloInicial = anguloActual;
		anguloTotal = 360.0 * VUELTAS + normalizar(anguloFinal - anguloInicial);

		if (botonRojo != null) botonRojo.active = false;
		if (botonNegro != null) botonNegro.active = false;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);

		// Actualizar la pelota
		if (girando) {
			double p = (Util.getMeasuringTimeMs() - inicioMs) / (double) DURACION_MS;
			if (p >= 1.0) {
				p = 1.0;
				girando = false;
				terminado = true;
				anguloActual = anguloFinal;
				if (botonRojo != null) botonRojo.active = true;
				if (botonNegro != null) botonNegro.active = true;
				avisarResultado();
			} else {
				double ease = 1.0 - Math.pow(1.0 - p, 3.0); // frena poco a poco
				anguloActual = anguloInicial + anguloTotal * ease;
			}
		}

		int cx = this.width / 2;
		int cy = centroY();
		int s = radio();

		context.drawCenteredTextWithShadow(this.textRenderer,
			Text.literal("RULETA").formatted(Formatting.GOLD, Formatting.BOLD),
			cx, cy - s - 18, 0xFFFFFFFF);

		dibujarRuleta(context, cx, cy, s);
		dibujarPelota(context, cx, cy, s);

		// Texto de estado
		Text estado;
		if (girando) {
			estado = Text.literal("Girando...").formatted(Formatting.YELLOW);
		} else if (terminado && eleccion != null) {
			estado = eleccion == Color.ROJO
				? Text.literal("¡Cayó en ROJO!").formatted(Formatting.RED, Formatting.BOLD)
				: Text.literal("¡Cayó en NEGRO!").formatted(Formatting.GRAY, Formatting.BOLD);
		} else {
			estado = Text.literal("Elegí un color (o usá /ruleta roja, /ruleta negra)").formatted(Formatting.WHITE);
		}
		context.drawCenteredTextWithShadow(this.textRenderer, estado, cx, cy + s + 38, 0xFFFFFFFF);
	}

	private void avisarResultado() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null && eleccion != null) {
			Text t = eleccion == Color.ROJO
				? Text.literal("[Ruleta] La pelota cayó en ROJO").formatted(Formatting.RED)
				: Text.literal("[Ruleta] La pelota cayó en NEGRO").formatted(Formatting.GRAY);
			mc.player.sendMessage(t, false);
		}
	}

	/**
	 * Cuadrado partido por sus dos diagonales en 4 triángulos:
	 * arriba = negro, derecha = negro, abajo = rojo, izquierda = rojo.
	 * Se dibuja fila por fila con rectángulos para no depender de APIs de render internas.
	 */
	private void dibujarRuleta(DrawContext ctx, int cx, int cy, int s) {
		// Marco dorado
		ctx.fill(cx - s - 5, cy - s - 5, cx + s + 5, cy + s + 5, C_ORO);
		ctx.fill(cx - s - 2, cy - s - 2, cx + s + 2, cy + s + 2, 0xFF2A2A2A);

		for (int i = 0; i < 2 * s; i++) {
			int dy = i - s;
			int y = cy + dy;
			int a = Math.abs(dy);

			// Triángulo izquierdo (rojo)
			if (a > 0) ctx.fill(cx - s, y, cx - a, y + 1, C_ROJO);
			// Triángulo derecho (negro)
			if (a > 0) ctx.fill(cx + a, y, cx + s, y + 1, C_NEGRO);
			// Triángulo superior (negro) o inferior (rojo)
			ctx.fill(cx - a, y, cx + a, y + 1, dy < 0 ? C_NEGRO : C_ROJO);

			// Líneas doradas en las diagonales
			ctx.fill(cx - a, y, cx - a + 1, y + 1, C_ORO);
			ctx.fill(cx + a, y, cx + a + 1, y + 1, C_ORO);
		}
	}

	private void dibujarPelota(DrawContext ctx, int cx, int cy, int s) {
		double r = s * 0.68;
		double rad = Math.toRadians(anguloActual);
		int bx = (int) Math.round(cx + r * Math.cos(rad));
		int by = (int) Math.round(cy - r * Math.sin(rad));

		disco(ctx, bx, by, 7, 0xFF444444);   // borde
		disco(ctx, bx, by, 6, 0xFFFFFFFF);   // pelota
		disco(ctx, bx - 2, by - 2, 2, 0xFFDDDDDD); // brillo
	}

	private void disco(DrawContext ctx, int x, int y, int radio, int color) {
		for (int dy = -radio; dy <= radio; dy++) {
			int w = (int) Math.floor(Math.sqrt((double) radio * radio - (double) dy * dy));
			ctx.fill(x - w, y + dy, x + w + 1, y + dy + 1, color);
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}

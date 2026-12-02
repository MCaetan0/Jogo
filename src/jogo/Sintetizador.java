package jogo;

import java.util.Random;

/**
 * Gera os efeitos sonoros e as músicas por código (estilo 8-bit),
 * assim o jogo não depende de arquivos de áudio extras.
 */
public final class Sintetizador {

	private Sintetizador() {
	}

	static final float TAXA = Audio.TAXA;
	private static final Random rnd = new Random(7);

	// ------------------------------------------------------------ formas de onda

	static float quadrada(double fase, double duty) {
		return (fase - Math.floor(fase)) < duty ? 1f : -1f;
	}

	static float triangulo(double fase) {
		double f = fase - Math.floor(fase);
		return (float) (f < 0.5 ? 4 * f - 1 : 3 - 4 * f);
	}

	static float serra(double fase) {
		double f = fase - Math.floor(fase);
		return (float) (2 * f - 1);
	}

	static double freqNota(int midi) {
		return 440.0 * Math.pow(2, (midi - 69) / 12.0);
	}

	/** "A4", "C#5", "Bb3" -> número MIDI */
	static int nota(String n) {
		int base;
		switch (Character.toUpperCase(n.charAt(0))) {
		case 'C': base = 0; break;
		case 'D': base = 2; break;
		case 'E': base = 4; break;
		case 'F': base = 5; break;
		case 'G': base = 7; break;
		case 'A': base = 9; break;
		default: base = 11; break;
		}
		int i = 1;
		if (n.charAt(i) == '#') {
			base++;
			i++;
		} else if (n.charAt(i) == 'b') {
			base--;
			i++;
		}
		int oitava = Integer.parseInt(n.substring(i));
		return 12 * (oitava + 1) + base;
	}

	// ------------------------------------------------------------ efeitos

	/** Tom com glissando de f0 até f1. tipo: 0 quadrada, 1 triângulo, 2 serra, 3 seno */
	static float[] tom(double f0, double f1, double dur, int tipo, double vol, double ataque) {
		int n = (int) (dur * TAXA);
		float[] s = new float[n];
		double fase = 0;
		for (int i = 0; i < n; i++) {
			double t = i / (double) n;
			double f = f0 * Math.pow(f1 / f0, t);
			fase += f / TAXA;
			float v;
			switch (tipo) {
			case 0: v = quadrada(fase, 0.5) * 0.5f; break;
			case 1: v = triangulo(fase); break;
			case 2: v = serra(fase) * 0.6f; break;
			default: v = (float) Math.sin(fase * 2 * Math.PI); break;
			}
			s[i] = (float) (v * vol * envelope(i, n, ataque));
		}
		return s;
	}

	static double envelope(int i, int n, double ataque) {
		double t = i / TAXA;
		double a = ataque <= 0 ? 1 : Math.min(1, t / ataque);
		double r = 1 - i / (double) n;
		return a * r * r;
	}

	static float[] ruido(double dur, double vol, double suavizar) {
		int n = (int) (dur * TAXA);
		float[] s = new float[n];
		float ultimo = 0;
		for (int i = 0; i < n; i++) {
			float r = rnd.nextFloat() * 2 - 1;
			ultimo += (r - ultimo) * (float) (1 - suavizar);
			s[i] = (float) (ultimo * vol * envelope(i, n, 0.002));
		}
		return s;
	}

	static float[] mixar(float[]... partes) {
		int n = 0;
		for (float[] p : partes)
			n = Math.max(n, p.length);
		float[] r = new float[n];
		for (float[] p : partes)
			for (int i = 0; i < p.length; i++)
				r[i] += p[i];
		return r;
	}

	static float[] emSequencia(double espaco, float[]... partes) {
		int passo = (int) (espaco * TAXA);
		int n = passo * (partes.length - 1) + partes[partes.length - 1].length;
		for (int k = 0; k < partes.length; k++)
			n = Math.max(n, passo * k + partes[k].length);
		float[] r = new float[n];
		for (int k = 0; k < partes.length; k++)
			for (int i = 0; i < partes[k].length; i++)
				r[passo * k + i] += partes[k][i];
		return r;
	}

	static float[] acerto() {
		return mixar(ruido(0.07, 0.35, 0.6), tom(260, 90, 0.09, 3, 0.5, 0));
	}

	static float[] morteInimigo() {
		int n = (int) (0.32 * TAXA);
		float[] s = new float[n];
		double fase = 0;
		for (int i = 0; i < n; i++) {
			double t = i / (double) n;
			double f = 340 * Math.pow(0.18, t) * (1 + 0.25 * Math.sin(i / TAXA * 2 * Math.PI * 28));
			fase += f / TAXA;
			s[i] = (float) (Math.sin(fase * 2 * Math.PI) * 0.55 * (1 - t) * (1 - t));
		}
		return mixar(s, ruido(0.18, 0.25, 0.85));
	}

	static float[] danoJogador() {
		return mixar(tom(240, 90, 0.28, 0, 0.45, 0), ruido(0.12, 0.2, 0.3));
	}

	static float[] item() {
		return emSequencia(0.05, tom(1046, 1046, 0.09, 0, 0.3, 0), tom(1318, 1318, 0.09, 0, 0.3, 0),
				tom(1568, 1568, 0.09, 0, 0.3, 0), tom(2093, 2093, 0.16, 0, 0.3, 0));
	}

	static float[] powerUp() {
		float[][] p = new float[8][];
		for (int i = 0; i < 8; i++) {
			double f = freqNota(nota("C5") + new int[] { 0, 4, 7, 12, 4, 7, 12, 16 }[i]);
			p[i] = tom(f, f, 0.1, 0, 0.28, 0);
		}
		return emSequencia(0.045, p);
	}

	static float[] menuMover() {
		return tom(880, 880, 0.045, 0, 0.25, 0);
	}

	static float[] menuOk() {
		return emSequencia(0.06, tom(660, 660, 0.08, 0, 0.28, 0), tom(990, 990, 0.12, 0, 0.28, 0));
	}

	static float[] menuVoltar() {
		return emSequencia(0.06, tom(660, 660, 0.08, 0, 0.25, 0), tom(440, 440, 0.12, 0, 0.25, 0));
	}

	static float[] surgir() {
		return tom(110, 260, 0.16, 3, 0.4, 0.01);
	}

	static float[] novaOnda() {
		return emSequencia(0.11, tom(523, 523, 0.12, 0, 0.3, 0), tom(659, 659, 0.12, 0, 0.3, 0),
				tom(784, 784, 0.12, 0, 0.3, 0), tom(1046, 1046, 0.35, 0, 0.3, 0));
	}

	static float[] rugidoChefe() {
		int n = (int) (1.0 * TAXA);
		float[] s = new float[n];
		double fase = 0;
		for (int i = 0; i < n; i++) {
			double t = i / (double) n;
			double f = 70 + 25 * Math.sin(t * 40);
			fase += f / TAXA;
			s[i] = (float) (serra(fase) * 0.55 * Math.min(1, t * 8) * (1 - t));
		}
		return mixar(s, ruido(0.9, 0.3, 0.92));
	}

	static float[] investida() {
		return mixar(tom(90, 300, 0.25, 2, 0.35, 0.02), ruido(0.25, 0.25, 0.7));
	}

	static float[] vitoria() {
		String[] ns = { "C5", "E5", "G5", "C6", "G5", "C6", "E6" };
		double[] dur = { 0.12, 0.12, 0.12, 0.3, 0.12, 0.12, 0.7 };
		float[][] p = new float[ns.length][];
		for (int i = 0; i < ns.length; i++) {
			double f = freqNota(nota(ns[i]));
			p[i] = mixar(tom(f, f, dur[i] + 0.1, 0, 0.25, 0.005), tom(f / 2, f / 2, dur[i] + 0.1, 1, 0.25, 0.005));
		}
		return emSequencia(0.13, p);
	}

	static float[] derrota() {
		String[] ns = { "E4", "D#4", "D4", "C#4" };
		float[][] p = new float[ns.length][];
		for (int i = 0; i < ns.length; i++) {
			double f = freqNota(nota(ns[i]));
			p[i] = tom(f, i == 3 ? f * 0.7 : f, i == 3 ? 0.9 : 0.3, 0, 0.3, 0.005);
		}
		return emSequencia(0.3, p);
	}

	// ------------------------------------------------------------ músicas

	/** Escreve uma nota num buffer de música. */
	private static void escreverNota(float[] buf, int inicio, int dur, double freq, int tipo, double vol, double duty) {
		double fase = 0;
		int ataque = (int) (0.004 * TAXA);
		int soltura = Math.min(dur / 3, (int) (0.05 * TAXA));
		for (int i = 0; i < dur && inicio + i < buf.length; i++) {
			fase += freq / TAXA;
			float v;
			switch (tipo) {
			case 0: v = quadrada(fase, duty) * 0.5f; break;
			case 1: v = triangulo(fase); break;
			default: v = (float) Math.sin(fase * 2 * Math.PI); break;
			}
			double env = 1;
			if (i < ataque)
				env = i / (double) ataque;
			else if (i > dur - soltura)
				env = (dur - i) / (double) soltura;
			// leve decaimento natural
			env *= 1 - 0.35 * (i / (double) dur);
			buf[inicio + i] += (float) (v * vol * env);
		}
	}

	private static void bumbo(float[] buf, int inicio, double vol) {
		int n = (int) (0.14 * TAXA);
		double fase = 0;
		for (int i = 0; i < n && inicio + i < buf.length; i++) {
			double t = i / (double) n;
			fase += (50 + 110 * (1 - t) * (1 - t)) / TAXA;
			buf[inicio + i] += (float) (Math.sin(fase * 2 * Math.PI) * vol * (1 - t));
		}
	}

	private static void caixa(float[] buf, int inicio, double vol) {
		int n = (int) (0.12 * TAXA);
		for (int i = 0; i < n && inicio + i < buf.length; i++) {
			double t = i / (double) n;
			buf[inicio + i] += (float) ((rnd.nextFloat() * 2 - 1) * vol * (1 - t) * (1 - t));
		}
	}

	private static void chimbal(float[] buf, int inicio, double vol) {
		int n = (int) (0.035 * TAXA);
		float ant = 0;
		for (int i = 0; i < n && inicio + i < buf.length; i++) {
			float r = rnd.nextFloat() * 2 - 1;
			float hp = r - ant; // passa-alta simples
			ant = r;
			buf[inicio + i] += (float) (hp * vol * (1 - i / (double) n));
		}
	}

	/** Acordes por compasso: [raiz do baixo, notas do acorde...] */
	private static final String[][] ACORDES = { { "A2", "A4", "C5", "E5" }, { "F2", "F4", "A4", "C5" },
			{ "C3", "G4", "C5", "E5" }, { "G2", "G4", "B4", "D5" }, { "A2", "A4", "C5", "E5" },
			{ "F2", "F4", "A4", "C5" }, { "G2", "G4", "B4", "D5" }, { "E2", "E4", "G#4", "B4" } };

	/** Melodia em colcheias, "-" segura a nota anterior e "." é pausa. */
	private static final String[] MELODIA = { "A4 - C5 E5 - D5 C5 -", "A4 - - F4 A4 C5 - A4",
			"G4 - E4 G4 C5 - B4 C5", "D5 - - B4 G4 - D5 -", "E5 - D5 C5 - B4 A4 -", "C5 - A4 F4 - A4 C5 -",
			"B4 - D5 G5 - F5 D5 B4", "E5 - - - G#4 - B4 -" };

	public static float[] musicaJogo() {
		double bpm = 138;
		int semicolcheia = (int) (TAXA * 60 / bpm / 4);
		int compasso = semicolcheia * 16;
		int compassos = 16;
		float[] buf = new float[compasso * compassos];

		for (int c = 0; c < compassos; c++) {
			String[] ac = ACORDES[c % 8];
			int ini = c * compasso;
			// Baixo: colcheias com salto de oitava
			int raiz = nota(ac[0]);
			for (int k = 0; k < 8; k++) {
				int n = raiz + (k % 2 == 1 ? 12 : 0);
				escreverNota(buf, ini + k * semicolcheia * 2, (int) (semicolcheia * 1.8), freqNota(n), 1, 0.30, 0);
			}
			// Arpejo: semicolcheias
			for (int k = 0; k < 16; k++) {
				int n = nota(ac[1 + (k % 3)]) + (k >= 8 && c >= 8 ? 12 : 0);
				escreverNota(buf, ini + k * semicolcheia, (int) (semicolcheia * 0.8), freqNota(n), 0, 0.07, 0.125);
			}
			// Bateria
			for (int k = 0; k < 16; k++) {
				int p = ini + k * semicolcheia;
				if (k == 0 || k == 8 || k == 10 && c % 2 == 1)
					bumbo(buf, p, 0.55);
				if (k == 4 || k == 12)
					caixa(buf, p, 0.22);
				if (k % 2 == 0)
					chimbal(buf, p, 0.12);
			}
			// Melodia só na segunda metade (a primeira é a "introdução")
			if (c >= 8)
				escreverMelodia(buf, ini, semicolcheia * 2, MELODIA[c % 8], 0.16, 0.25);
		}
		normalizar(buf, 0.8f);
		return buf;
	}

	public static float[] musicaMenu() {
		double bpm = 84;
		int colcheia = (int) (TAXA * 60 / bpm / 2);
		int compasso = colcheia * 8;
		float[] buf = new float[compasso * 8];
		for (int c = 0; c < 8; c++) {
			String[] ac = ACORDES[c];
			int ini = c * compasso;
			// Acorde longo e suave
			for (int k = 1; k < 4; k++)
				escreverNota(buf, ini, compasso, freqNota(nota(ac[k]) - 12), 1, 0.09, 0);
			escreverNota(buf, ini, compasso, freqNota(nota(ac[0])), 1, 0.25, 0);
			// Arpejo calmo
			for (int k = 0; k < 8; k++) {
				int n = nota(ac[1 + new int[] { 0, 1, 2, 1, 0, 1, 2, 1 }[k]]) + 12;
				escreverNota(buf, ini + k * colcheia, (int) (colcheia * 0.9), freqNota(n), 2, 0.07, 0);
			}
			for (int k = 0; k < 8; k += 2)
				chimbal(buf, ini + k * colcheia + colcheia, 0.05);
		}
		normalizar(buf, 0.7f);
		return buf;
	}

	private static void escreverMelodia(float[] buf, int inicio, int passo, String linha, double vol, double duty) {
		String[] t = linha.trim().split("\\s+");
		for (int i = 0; i < t.length; i++) {
			if (t[i].equals("-") || t[i].equals("."))
				continue;
			int dur = 1;
			while (i + dur < t.length && t[i + dur].equals("-"))
				dur++;
			escreverNota(buf, inicio + i * passo, (int) (passo * dur * 0.92), freqNota(nota(t[i])), 0, vol, duty);
		}
	}

	private static void normalizar(float[] buf, float alvo) {
		float max = 0;
		for (float v : buf)
			max = Math.max(max, Math.abs(v));
		if (max > 0) {
			float k = alvo / max;
			for (int i = 0; i < buf.length; i++)
				buf[i] *= k;
		}
	}
}

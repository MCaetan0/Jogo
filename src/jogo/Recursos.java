package jogo;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

/** Carrega e guarda imagens e fontes (uma vez só). */
public final class Recursos {

	private Recursos() {
	}

	private static final Map<String, BufferedImage> cache = new HashMap<>();

	public static final Font FONTE_TITULO = new Font(Font.SANS_SERIF, Font.BOLD, 40);
	public static final Font FONTE_GRANDE = new Font(Font.SANS_SERIF, Font.BOLD, 28);
	public static final Font FONTE_MEDIA = new Font(Font.SANS_SERIF, Font.BOLD, 20);
	public static final Font FONTE_PEQUENA = new Font(Font.SANS_SERIF, Font.BOLD, 15);
	public static final Font FONTE_MINI = new Font(Font.SANS_SERIF, Font.PLAIN, 13);

	// Sprites já recortados
	public static BufferedImage[] jogador; // 20 quadros
	public static BufferedImage[] jogadorDireita; // quadros 4-7 espelhados
	public static BufferedImage[][] inimigos; // [tipo][quadro]
	public static BufferedImage[] tiro; // 12 quadros
	public static BufferedImage menu, historia, gameOver, vitoria;

	public static void carregarTudo() {
		BufferedImage pj = imagem("sprites/jogador.png");
		jogador = recortar(pj, 20);
		jogadorDireita = new BufferedImage[4];
		for (int i = 0; i < 4; i++)
			jogadorDireita[i] = espelhar(jogador[4 + i]);

		BufferedImage pi = imagem("sprites/inimigo.png");
		BufferedImage[] verde = recortar(pi, 12);
		inimigos = new BufferedImage[4][];
		inimigos[0] = verde; // comum
		inimigos[1] = tingir(verde, 0.45f, 1.0f, 1.05f); // roxo, rápido
		inimigos[2] = tingir(verde, -0.30f, 1.1f, 0.85f); // vermelho, tanque
		inimigos[3] = tingir(verde, -0.12f, 0.9f, 0.75f); // marrom, chefe

		tiro = recortar(imagem("sprites/tiro.png"), 12);
		menu = imagem("sprites/menu.jpg");
		historia = imagem("sprites/historia.jpg");
		gameOver = imagem("sprites/GameOver.jpg");
		vitoria = imagem("sprites/win.jpg");
	}

	public static BufferedImage imagem(String caminho) {
		return cache.computeIfAbsent(caminho, c -> {
			try (InputStream in = Recursos.class.getResourceAsStream("/recursos/" + c)) {
				if (in == null)
					throw new IllegalStateException("Arquivo não encontrado: recursos/" + c);
				BufferedImage lida = ImageIO.read(in);
				// Converte para um formato rápido de desenhar
				BufferedImage b = new BufferedImage(lida.getWidth(), lida.getHeight(), BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = b.createGraphics();
				g.drawImage(lida, 0, 0, null);
				g.dispose();
				return b;
			} catch (java.io.IOException e) {
				throw new IllegalStateException("Erro ao ler recursos/" + c, e);
			}
		});
	}

	/** Recorta uma tira horizontal em n quadros (aceita larguras não exatas). */
	public static BufferedImage[] recortar(BufferedImage tira, int n) {
		BufferedImage[] q = new BufferedImage[n];
		double w = tira.getWidth() / (double) n;
		int larg = (int) Math.floor(w);
		for (int i = 0; i < n; i++) {
			int x = (int) Math.round(i * w);
			x = Math.min(x, tira.getWidth() - larg);
			q[i] = tira.getSubimage(x, 0, larg, tira.getHeight());
		}
		return q;
	}

	public static BufferedImage espelhar(BufferedImage img) {
		BufferedImage b = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = b.createGraphics();
		g.drawImage(img, new AffineTransform(-1, 0, 0, 1, img.getWidth(), 0), null);
		g.dispose();
		return b;
	}

	/** Muda o matiz/saturação/brilho de cada quadro para criar variações de inimigo. */
	public static BufferedImage[] tingir(BufferedImage[] quadros, float deslocMatiz, float multSat, float multBrilho) {
		BufferedImage[] r = new BufferedImage[quadros.length];
		float[] hsb = new float[3];
		for (int i = 0; i < quadros.length; i++) {
			BufferedImage src = quadros[i];
			BufferedImage b = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < src.getHeight(); y++) {
				for (int x = 0; x < src.getWidth(); x++) {
					int argb = src.getRGB(x, y);
					int a = argb >>> 24;
					if (a == 0)
						continue;
					Color.RGBtoHSB((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, hsb);
					float h = hsb[0] + deslocMatiz;
					h -= (float) Math.floor(h);
					int rgb = Color.HSBtoRGB(h, Math.min(1f, hsb[1] * multSat), Math.min(1f, hsb[2] * multBrilho));
					b.setRGB(x, y, (a << 24) | (rgb & 0xFFFFFF));
				}
			}
			r[i] = b;
		}
		return r;
	}

	/** Versão toda branca do quadro (para o "piscar" ao levar dano). */
	public static BufferedImage silhuetaBranca(BufferedImage src) {
		BufferedImage b = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < src.getHeight(); y++)
			for (int x = 0; x < src.getWidth(); x++) {
				int a = src.getRGB(x, y) >>> 24;
				if (a > 0)
					b.setRGB(x, y, (a << 24) | 0xFFFFFF);
			}
		return b;
	}

	private static final Map<BufferedImage, BufferedImage> brancos = new HashMap<>();

	public static BufferedImage branco(BufferedImage src) {
		return brancos.computeIfAbsent(src, Recursos::silhuetaBranca);
	}

	public static Image icone() {
		if (jogador == null)
			carregarTudo();
		return jogador[0];
	}
}

package jogo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

/** Partículas, poças no chão, textos flutuantes e itens. */
public final class Efeitos {

	private Efeitos() {
	}

	public static class Particula {
		double x, y, vx, vy, vida, vidaMax, tamanho;
		Color cor;

		Particula(double x, double y, double vx, double vy, double vida, double tamanho, Color cor) {
			this.x = x;
			this.y = y;
			this.vx = vx;
			this.vy = vy;
			this.vida = this.vidaMax = vida;
			this.tamanho = tamanho;
			this.cor = cor;
		}

		boolean atualizar(double dt) {
			x += vx * dt;
			y += vy * dt;
			double atrito = Math.pow(0.02, dt);
			vx *= atrito;
			vy *= atrito;
			vida -= dt;
			return vida > 0;
		}

		void desenhar(Graphics2D g) {
			double f = vida / vidaMax;
			int a = (int) (255 * Math.min(1, f * 1.5));
			g.setColor(new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), Math.max(0, Math.min(255, a))));
			double s = tamanho * (0.4 + 0.6 * f);
			g.fillOval((int) (x - s / 2), (int) (y - s / 2), (int) Math.max(1, s), (int) Math.max(1, s));
		}
	}

	/** Mancha de gosma que fica no chão por um tempo. */
	public static class Poca {
		double x, y, r, vida = 9;
		Color cor;
		final double[] forma = new double[8];

		Poca(double x, double y, double r, Color cor) {
			this.x = x;
			this.y = y;
			this.r = r;
			this.cor = cor;
			for (int i = 0; i < forma.length; i++)
				forma[i] = 0.7 + Math.random() * 0.5;
		}

		boolean atualizar(double dt) {
			vida -= dt;
			return vida > 0;
		}

		void desenhar(Graphics2D g) {
			int a = (int) (110 * Math.min(1, vida / 2.5));
			g.setColor(new Color(cor.getRed() / 2, cor.getGreen() / 2, cor.getBlue() / 2, Math.max(0, a)));
			Path2D p = new Path2D.Double();
			for (int i = 0; i <= forma.length; i++) {
				double ang = i / (double) forma.length * Math.PI * 2;
				double rr = r * forma[i % forma.length];
				double px = x + Math.cos(ang) * rr, py = y + Math.sin(ang) * rr * 0.45;
				if (i == 0)
					p.moveTo(px, py);
				else
					p.lineTo(px, py);
			}
			p.closePath();
			g.fill(p);
		}
	}

	public static class Texto {
		double x, y, vida = 1.0;
		String s;
		Color cor;
		Font fonte;

		Texto(double x, double y, String s, Color cor, Font fonte) {
			this.x = x;
			this.y = y;
			this.s = s;
			this.cor = cor;
			this.fonte = fonte;
		}

		boolean atualizar(double dt) {
			y -= 38 * dt;
			vida -= dt;
			return vida > 0;
		}

		void desenhar(Graphics2D g) {
			int a = (int) (255 * Math.min(1, vida * 2.5));
			Ui.texto(g, s, x, y, fonte, new Color(cor.getRed(), cor.getGreen(), cor.getBlue(), Math.max(0, a)),
					Ui.CENTRO);
		}
	}

	public static class Item {
		public static final int VIDA = 0, TRIPLO = 1, TURBO = 2;
		public static final String[] NOMES = { "+25 VIDA", "JATO TRIPLO!", "TURBO!" };
		double x, y, vida = 11, t = Math.random() * 5;
		final int tipo;

		Item(int tipo, double x, double y) {
			this.tipo = tipo;
			this.x = x;
			this.y = y;
		}

		boolean atualizar(double dt) {
			t += dt;
			vida -= dt;
			return vida > 0;
		}

		void desenhar(Graphics2D g) {
			if (vida < 3 && (int) (vida * 8) % 2 == 0)
				return; // pisca antes de sumir
			double flut = Math.sin(t * 4) * 3;
			int cx = (int) x, cy = (int) (y - 12 + flut);
			g.setColor(new Color(0, 0, 0, 60));
			g.fillOval(cx - 9, (int) y - 3, 18, 6);
			// brilho
			int br = (int) (14 + 3 * Math.sin(t * 6));
			g.setColor(new Color(255, 255, 255, 50));
			g.fillOval(cx - br, cy - br, br * 2, br * 2);
			desenharIcone(g, tipo, cx, cy, 1.0);
		}

		static void desenharIcone(Graphics2D g, int tipo, int cx, int cy, double esc) {
			if (tipo == VIDA) {
				coracao(g, cx, cy, 10 * esc, new Color(240, 60, 80));
			} else {
				int r = (int) (10 * esc);
				g.setColor(tipo == TRIPLO ? new Color(60, 170, 255) : new Color(255, 190, 40));
				g.fillOval(cx - r, cy - r, r * 2, r * 2);
				g.setColor(Color.WHITE);
				g.setStroke(new BasicStroke((float) (2 * esc)));
				g.drawOval(cx - r, cy - r, r * 2, r * 2);
				if (tipo == TRIPLO) {
					// três gotinhas em leque
					for (int i = -1; i <= 1; i++) {
						double a = -Math.PI / 2 + i * 0.6;
						int px = (int) (cx + Math.cos(a) * r * 0.5), py = (int) (cy + Math.sin(a) * r * 0.5 + 2 * esc);
						g.fillOval(px - (int) (2 * esc), py - (int) (2 * esc), (int) (4 * esc), (int) (4 * esc));
					}
				} else {
					// raio
					Path2D p = new Path2D.Double();
					p.moveTo(cx + 2 * esc, cy - 7 * esc);
					p.lineTo(cx - 4 * esc, cy + 1 * esc);
					p.lineTo(cx, cy + 1 * esc);
					p.lineTo(cx - 2 * esc, cy + 7 * esc);
					p.lineTo(cx + 4 * esc, cy - 1 * esc);
					p.lineTo(cx, cy - 1 * esc);
					p.closePath();
					g.fill(p);
				}
				g.setStroke(new BasicStroke(1f));
			}
		}
	}

	public static void coracao(Graphics2D g, double cx, double cy, double r, Color cor) {
		Path2D p = new Path2D.Double();
		p.moveTo(cx, cy + r);
		p.curveTo(cx - r * 1.6, cy - r * 0.2, cx - r * 0.7, cy - r * 1.3, cx, cy - r * 0.45);
		p.curveTo(cx + r * 0.7, cy - r * 1.3, cx + r * 1.6, cy - r * 0.2, cx, cy + r);
		p.closePath();
		g.setColor(cor);
		g.fill(p);
		g.setColor(new Color(255, 255, 255, 120));
		g.fillOval((int) (cx - r * 0.65), (int) (cy - r * 0.6), (int) (r * 0.45), (int) (r * 0.35));
		g.setColor(new Color(60, 0, 10));
		g.setStroke(new BasicStroke(1.5f));
		g.draw(p);
		g.setStroke(new BasicStroke(1f));
	}
}

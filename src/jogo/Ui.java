package jogo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Funções de desenho de interface e um menu genérico (teclado + mouse). */
public final class Ui {

	private Ui() {
	}

	public static final Color AMARELO = new Color(255, 214, 64);
	public static final Color VERDE = new Color(120, 220, 90);
	public static final Color CIANO = new Color(90, 220, 240);
	public static final Color PAINEL = new Color(12, 18, 30, 215);
	public static final Color BORDA = new Color(90, 220, 240, 170);

	public static final int ESQ = 0, CENTRO = 1, DIR = 2;

	public static void texto(Graphics2D g, String s, double x, double y, Font f, Color cor, int alinhamento) {
		g.setFont(f);
		FontMetrics fm = g.getFontMetrics();
		int w = fm.stringWidth(s);
		int px = (int) (alinhamento == CENTRO ? x - w / 2.0 : alinhamento == DIR ? x - w : x);
		int py = (int) y;
		g.setColor(new Color(0, 0, 0, Math.min(200, cor.getAlpha())));
		g.drawString(s, px + 2, py + 2);
		g.setColor(cor);
		g.drawString(s, px, py);
	}

	/** Texto com contorno grosso (bom para títulos por cima de imagens). */
	public static void textoContorno(Graphics2D g, String s, double x, double y, Font f, Color cor, int alinhamento) {
		g.setFont(f);
		FontMetrics fm = g.getFontMetrics();
		int w = fm.stringWidth(s);
		int px = (int) (alinhamento == CENTRO ? x - w / 2.0 : alinhamento == DIR ? x - w : x);
		int py = (int) y;
		g.setColor(new Color(0, 0, 0, cor.getAlpha()));
		for (int dx = -2; dx <= 2; dx++)
			for (int dy = -2; dy <= 3; dy++)
				if (dx != 0 || dy != 0)
					g.drawString(s, px + dx, py + dy);
		g.setColor(cor);
		g.drawString(s, px, py);
	}

	public static int largura(Graphics2D g, String s, Font f) {
		return g.getFontMetrics(f).stringWidth(s);
	}

	/** Painel totalmente opaco (para esconder textos antigos das imagens de fundo). */
	public static void painelSolido(Graphics2D g, int x, int y, int w, int h) {
		g.setColor(new Color(14, 20, 34));
		g.fillRoundRect(x, y, w, h, 18, 18);
		painel(g, x, y, w, h);
	}

	public static void painel(Graphics2D g, int x, int y, int w, int h) {
		g.setColor(PAINEL);
		g.fillRoundRect(x, y, w, h, 18, 18);
		g.setStroke(new BasicStroke(2f));
		g.setColor(BORDA);
		g.drawRoundRect(x, y, w, h, 18, 18);
		g.setStroke(new BasicStroke(1f));
	}

	public static void barra(Graphics2D g, int x, int y, int w, int h, double fracao, Color cheio, Color fundo) {
		fracao = Math.max(0, Math.min(1, fracao));
		g.setColor(new Color(0, 0, 0, 160));
		g.fillRoundRect(x - 2, y - 2, w + 4, h + 4, h, h);
		g.setColor(fundo);
		g.fillRoundRect(x, y, w, h, h, h);
		int fw = (int) Math.round(w * fracao);
		if (fw > 0) {
			g.setPaint(new GradientPaint(x, y, cheio.brighter(), x, y + h, cheio.darker()));
			g.fillRoundRect(x, y, fw, h, h, h);
		}
	}

	/** Escurece a tela inteira. */
	public static void escurecer(Graphics2D g, int alfa) {
		g.setColor(new Color(0, 0, 0, Math.max(0, Math.min(255, alfa))));
		g.fillRect(0, 0, Janela.LARGURA, Janela.ALTURA);
	}

	// ====================================================================
	// Menu em lista
	// ====================================================================

	public static class Item {
		final String rotulo;
		final Supplier<String> valor; // null = item de ação simples
		final Runnable acao; // Enter / clique
		final IntConsumer ajuste; // esquerda (-1) / direita (+1)
		final Supplier<Double> fracao; // se não for null, mostra um controle deslizante
		final DoubleConsumer definir;

		Item(String rotulo, Supplier<String> valor, Runnable acao, IntConsumer ajuste, Supplier<Double> fracao,
				DoubleConsumer definir) {
			this.rotulo = rotulo;
			this.valor = valor;
			this.acao = acao;
			this.ajuste = ajuste;
			this.fracao = fracao;
			this.definir = definir;
		}
	}

	public static class Menu {
		public final List<Item> itens = new ArrayList<>();
		public int selecionado = 0;
		private final Audio audio;
		private final Entrada entrada;

		// Layout
		public int x, y, largura, alturaItem = 44;
		public boolean comValores;
		private double brilho; // animação do item selecionado
		private double repetirTimer;
		private int ultimaDirecao;
		private int arrastando = -1;

		public Menu(Jogo jogo, int x, int y, int largura, boolean comValores) {
			this.audio = jogo.audio;
			this.entrada = jogo.entrada;
			this.x = x;
			this.y = y;
			this.largura = largura;
			this.comValores = comValores;
		}

		public Menu acao(String rotulo, Runnable acao) {
			itens.add(new Item(rotulo, null, acao, null, null, null));
			return this;
		}

		public Menu opcao(String rotulo, Supplier<String> valor, IntConsumer ajuste) {
			itens.add(new Item(rotulo, valor, () -> ajuste.accept(1), ajuste, null, null));
			return this;
		}

		/** Controle deslizante de 0 a 1, ajustado em passos de 5%. */
		public Menu deslizante(String rotulo, Supplier<Double> fracao, DoubleConsumer definir) {
			IntConsumer ajuste = d -> definir.accept(Math.max(0, Math.min(1, Math.round(fracao.get() * 20 + d) / 20.0)));
			itens.add(new Item(rotulo, () -> Math.round(fracao.get() * 100) + "%", null, ajuste, fracao, definir));
			return this;
		}

		private int itemNoMouse() {
			double mx = entrada.mouseX, my = entrada.mouseY;
			if (mx < x || mx > x + largura)
				return -1;
			int i = (int) Math.floor((my - y) / alturaItem);
			if (my < y || i < 0 || i >= itens.size())
				return -1;
			return i;
		}

		public void atualizar(double dt) {
			brilho += dt;
			int n = itens.size();
			if (entrada.apertouAlguma(KeyEvent.VK_UP, KeyEvent.VK_W)) {
				selecionado = (selecionado - 1 + n) % n;
				audio.tocar("mover");
				entrada.desativarMouse();
			}
			if (entrada.apertouAlguma(KeyEvent.VK_DOWN, KeyEvent.VK_S)) {
				selecionado = (selecionado + 1) % n;
				audio.tocar("mover");
				entrada.desativarMouse();
			}

			// Mouse: passar por cima seleciona
			int sob = itemNoMouse();
			if (sob >= 0 && entrada.mouseAtivo && sob != selecionado) {
				selecionado = sob;
				audio.tocar("mover", 0.6f, 0);
			}

			Item it = itens.get(selecionado);
			if (it.ajuste != null) {
				int dir = 0;
				if (entrada.segurandoAlguma(KeyEvent.VK_LEFT, KeyEvent.VK_A))
					dir = -1;
				else if (entrada.segurandoAlguma(KeyEvent.VK_RIGHT, KeyEvent.VK_D))
					dir = 1;
				boolean novo = entrada.apertouAlguma(KeyEvent.VK_LEFT, KeyEvent.VK_A, KeyEvent.VK_RIGHT, KeyEvent.VK_D);
				if (dir != 0) {
					// Segurar a seta repete (só para controles deslizantes)
					if (novo || dir != ultimaDirecao) {
						ajustar(it, dir);
						repetirTimer = 0.35;
					} else if (it.fracao != null) {
						repetirTimer -= dt;
						if (repetirTimer <= 0) {
							ajustar(it, dir);
							repetirTimer = 0.06;
						}
					}
				}
				ultimaDirecao = dir;
				if (entrada.rodinha != 0 && sob == selecionado) {
					ajustar(it, -Integer.signum(entrada.rodinha));
				}
			}

			if (entrada.confirmou() && it.acao != null) {
				audio.tocar("ok");
				it.acao.run();
				return;
			}
			// Arrastar o controle deslizante com o mouse
			if (arrastando >= 0) {
				if (!entrada.mouseSegurando(1)) {
					arrastando = -1;
				} else {
					Item a = itens.get(arrastando);
					double[] r = areaDeslizante();
					double f = Math.max(0, Math.min(1, (entrada.mouseX - r[0]) / r[1]));
					f = Math.round(f * 20) / 20.0;
					if (Math.abs(f - a.fracao.get()) > 0.001) {
						a.definir.accept(f);
						audio.tocar("mover", 0.5f, 0);
					}
				}
			}
			if (entrada.clicou(1) && sob >= 0) {
				Item clicado = itens.get(sob);
				if (clicado.fracao != null) {
					double[] r = areaDeslizante();
					if (entrada.mouseX >= r[0] - 12 && entrada.mouseX <= r[0] + r[1] + 12)
						arrastando = sob;
				} else if (clicado.ajuste != null && comValores) {
					// clicar à esquerda do valor diminui, à direita aumenta
					double meio = x + largura * 0.72;
					ajustar(clicado, entrada.mouseX < meio ? -1 : 1);
				} else if (clicado.acao != null) {
					audio.tocar("ok");
					clicado.acao.run();
				}
			}
		}

		private void ajustar(Item it, int dir) {
			it.ajuste.accept(dir);
			audio.tocar("mover");
		}

		private double[] areaDeslizante() {
			double inicio = x + largura * 0.52;
			double w = largura * 0.36;
			return new double[] { inicio, w };
		}

		public void desenhar(Graphics2D g) {
			for (int i = 0; i < itens.size(); i++) {
				Item it = itens.get(i);
				int iy = y + i * alturaItem;
				boolean sel = i == selecionado;
				if (sel) {
					int a = (int) (70 + 30 * Math.sin(brilho * 5));
					g.setColor(new Color(90, 220, 240, a));
					g.fillRoundRect(x, iy + 4, largura, alturaItem - 8, 12, 12);
					g.setColor(BORDA);
					g.drawRoundRect(x, iy + 4, largura, alturaItem - 8, 12, 12);
				}
				Color cor = sel ? AMARELO : Color.WHITE;
				int base = iy + alturaItem / 2 + 8;
				if (!comValores) {
					texto(g, it.rotulo, x + largura / 2.0, base, FONTE(), cor, CENTRO);
					if (sel) {
						int w = largura(g, it.rotulo, FONTE());
						double o = Math.sin(brilho * 6) * 4;
						texto(g, "»", x + largura / 2.0 - w / 2.0 - 26 - o, base, FONTE(), cor, CENTRO);
						texto(g, "«", x + largura / 2.0 + w / 2.0 + 26 + o, base, FONTE(), cor, CENTRO);
					}
				} else {
					texto(g, it.rotulo, x + 20, base, Recursos.FONTE_MEDIA, cor, ESQ);
					if (it.fracao != null) {
						double[] r = areaDeslizante();
						int bx = (int) r[0], bw = (int) r[1];
						barra(g, bx, iy + alturaItem / 2 - 6, bw, 12, it.fracao.get(), sel ? AMARELO : CIANO,
								new Color(40, 50, 70));
						int kx = bx + (int) (bw * it.fracao.get());
						g.setColor(Color.WHITE);
						g.fillOval(kx - 8, iy + alturaItem / 2 - 8, 16, 16);
						g.setColor(Color.DARK_GRAY);
						g.drawOval(kx - 8, iy + alturaItem / 2 - 8, 16, 16);
						texto(g, it.valor.get(), x + largura - 16, base, Recursos.FONTE_PEQUENA, cor, DIR);
					} else if (it.valor != null) {
						double cx = x + largura * 0.72;
						String v = it.valor.get();
						texto(g, v, cx, base, Recursos.FONTE_MEDIA, cor, CENTRO);
						if (sel) {
							int w = largura(g, v, Recursos.FONTE_MEDIA);
							texto(g, "◄", cx - w / 2.0 - 22, base, Recursos.FONTE_PEQUENA, cor, CENTRO);
							texto(g, "►", cx + w / 2.0 + 22, base, Recursos.FONTE_PEQUENA, cor, CENTRO);
						}
					}
				}
			}
		}

		private static Font FONTE() {
			return Recursos.FONTE_GRANDE;
		}

		public int altura() {
			return itens.size() * alturaItem;
		}
	}
}

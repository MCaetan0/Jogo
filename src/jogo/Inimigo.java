package jogo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/** Monstros de lixo. Cada tipo tem vida, velocidade e comportamento diferentes. */
public class Inimigo extends Entidade {

	public static final int COMUM = 0, RAPIDO = 1, TANQUE = 2, CHEFE = 3;

	public static final String[] NOMES = { "Gosma", "Gosma Ligeira", "Gosma Blindada", "Rei do Lixo" };
	private static final double[] ESCALA = { 0.85, 0.7, 1.15, 2.3 };
	private static final double[] VIDA = { 3, 2, 8, 85 };
	private static final double[] VELOC = { 66, 118, 46, 50 };
	private static final double[] DANO = { 12, 8, 22, 25 };
	public static final int[] PONTOS = { 100, 150, 300, 5000 };
	public static final double[] PESO = { 1, 1.3, 0.35, 0 }; // quanto é empurrado ao levar tiro
	public static final Color[] COR = { new Color(110, 200, 60), new Color(190, 110, 230), new Color(220, 80, 60),
			new Color(150, 120, 60) };

	public final int tipo;
	public final double escala;
	public double vida, vidaMax;
	private final double velocidade;
	public final double dano;
	public double flash = 0;
	public double surgindo; // tempo até aparecer (enquanto isso mostra uma poça)
	public boolean vivo = true;
	private double anim = Math.random() * 10;
	private boolean paraDireita = false;
	private final double fase0 = Math.random() * Math.PI * 2;

	// Comportamento do chefe
	public double tempoInvestida = 4.5, carregando = 0, investindo = 0;
	public double tempoInvocar = 6;
	private double invX, invY;

	public Inimigo(int tipo, double x, double y, Config cfg) {
		this.tipo = tipo;
		this.x = x;
		this.y = y;
		this.escala = ESCALA[tipo];
		this.vidaMax = this.vida = VIDA[tipo] * (tipo == CHEFE ? new double[] { 0.75, 1, 1.25 }[cfg.dificuldade] : 1);
		this.velocidade = VELOC[tipo] * cfg.multVelInimigo() * (0.9 + Math.random() * 0.2);
		this.dano = DANO[tipo] * cfg.multDanoInimigo();
		this.surgindo = tipo == CHEFE ? 1.6 : 0.8;
		if (tipo == CHEFE) {
			caixaL = 40;
			caixaA = 14;
		} else {
			caixaL = 12;
			caixaA = 8;
		}
	}

	/** Raio do "corpo" para acertar tiros e encostar no jogador. */
	public double raio() {
		return 18 * escala;
	}

	public double cx() {
		return x;
	}

	public double cy() {
		return y - 11 * escala;
	}

	public boolean ativo() {
		return vivo && surgindo <= 0;
	}

	public void atualizar(Fase fase, double dt) {
		flash = Math.max(0, flash - dt);
		if (surgindo > 0) {
			surgindo -= dt;
			return;
		}
		Jogador j = fase.jogador;
		double vel = velocidade;
		double dx = 0, dy = 0;

		if (tipo == CHEFE) {
			atualizarChefe(fase, dt);
			if (carregando > 0 || investindo > 0)
				return;
			if (vida < vidaMax * 0.5)
				vel *= 1.35;
		}

		if (!j.morto) {
			double px = j.x, py = j.y;
			double dist = Math.hypot(px - x, py - y);
			Mapa.Campo campo = tipo == CHEFE ? fase.campoGrande : fase.campoPequeno;
			if (dist < 260 && fase.mapa.visaoLivre(x, y - 4, px, py - 4)) {
				dx = (px - x) / Math.max(1, dist);
				dy = (py - y) / Math.max(1, dist);
			} else {
				double[] d = campo.direcao(x, y - caixaA / 2);
				if (d == null) {
					dx = (px - x) / Math.max(1, dist);
					dy = (py - y) / Math.max(1, dist);
				} else {
					dx = d[0];
					dy = d[1];
				}
			}
			// A gosma ligeira anda em zigue-zague
			if (tipo == RAPIDO) {
				double z = Math.sin(anim * 6 + fase0) * 0.7;
				double ox = -dy * z, oy = dx * z;
				dx += ox;
				dy += oy;
				double m = Math.hypot(dx, dy);
				dx /= m;
				dy /= m;
			}
		}

		// Separação: não ficam todos empilhados no mesmo lugar
		for (Inimigo o : fase.inimigos) {
			if (o == this || !o.ativo())
				continue;
			double ox = x - o.x, oy = y - o.y;
			double d = Math.hypot(ox, oy);
			double min = (raio() + o.raio()) * 0.8;
			if (d < min && d > 0.01) {
				double f = (min - d) / min * (o.tipo == CHEFE ? 2.5 : 1.2);
				dx += ox / d * f;
				dy += oy / d * f;
			}
		}

		// O inimigo "pulsa": anda mais rápido no meio do pulo da animação
		double pulso = 0.75 + 0.5 * Math.abs(Math.sin(anim * 4));
		mover(fase.mapa, dx * vel * pulso * dt, dy * vel * pulso * dt);
		aplicarEmpurrao(fase.mapa, dt);
		if (Math.abs(dx) > 0.2)
			paraDireita = dx > 0;
		anim += dt;
	}

	private void atualizarChefe(Fase fase, double dt) {
		Jogador j = fase.jogador;
		boolean furioso = vida < vidaMax * 0.5;
		anim += dt * (investindo > 0 ? 3 : 1);
		if (investindo > 0) {
			investindo -= dt;
			boolean bateu = mover(fase.mapa, invX * 380 * dt, invY * 380 * dt);
			if (bateu || investindo <= 0) {
				investindo = 0;
				fase.tremer(7, 0.3);
				fase.respingos(x, y, COR[tipo], 18, 200);
			}
			return;
		}
		if (carregando > 0) {
			carregando -= dt;
			// Treme no lugar antes de investir (aviso para o jogador)
			if (carregando <= 0) {
				double m = Math.max(1, Math.hypot(j.x - x, j.y - y));
				invX = (j.x - x) / m;
				invY = (j.y - y) / m;
				investindo = 0.55;
				fase.jogo.audio.tocar("investida");
			}
			return;
		}
		if (j.morto)
			return;
		tempoInvestida -= dt;
		tempoInvocar -= dt;
		if (tempoInvestida <= 0) {
			tempoInvestida = furioso ? 3.2 : 4.8;
			carregando = 0.8;
			fase.jogo.audio.tocar("chefe", 0.8f, 0.05f);
		}
		if (tempoInvocar <= 0) {
			tempoInvocar = furioso ? 5.5 : 8;
			int n = furioso ? 3 : 2;
			for (int i = 0; i < n; i++) {
				double a = Math.random() * Math.PI * 2;
				fase.invocar(Math.random() < 0.3 ? RAPIDO : COMUM, x + Math.cos(a) * 50, y + Math.sin(a) * 30);
			}
		}
	}

	public boolean investindo() {
		return investindo > 0;
	}

	private BufferedImage quadro() {
		int q = (int) (anim * (tipo == RAPIDO ? 12 : 8)) % 6;
		return Recursos.inimigos[tipo][(paraDireita ? 6 : 0) + q];
	}

	@Override
	public void desenhar(Graphics2D g) {
		if (surgindo > 0) {
			// Poça de lixo borbulhando no chão: aviso de onde ele vai sair
			double t = 1 - surgindo / (tipo == CHEFE ? 1.6 : 0.8);
			int r = (int) (raio() * (0.4 + 0.8 * t));
			g.setColor(new Color(30, 40, 20, (int) (90 + 100 * t)));
			g.fillOval((int) x - r, (int) y - r / 2 - 4, r * 2, r);
			g.setColor(COR[tipo]);
			for (int i = 0; i < 3; i++) {
				double a = anim + i * 2.1 + t * 9;
				int bx = (int) (x + Math.cos(a) * r * 0.5), by = (int) (y - 4 + Math.sin(a * 1.3) * r * 0.2);
				int br = (int) (3 + 3 * Math.abs(Math.sin(t * 12 + i)));
				g.fillOval(bx - br, by - br, br * 2, br * 2);
			}
			anim += 0.016;
			return;
		}
		BufferedImage q = quadro();
		double w = q.getWidth() * escala, h = q.getHeight() * escala;

		// Sombra
		g.setColor(new Color(0, 0, 0, 60));
		g.fillOval((int) (x - w * 0.32), (int) (y - 5 * escala), (int) (w * 0.64), (int) (9 * escala));

		AffineTransform t = g.getTransform();
		double tremor = carregando > 0 ? (Math.random() - 0.5) * 6 : 0;
		// Os quadros têm o corpo na parte de baixo (~linha 42 de 51)
		g.translate(x - w / 2 + tremor, y - 42 * escala);
		if (investindo > 0) {
			// Estica na direção da investida
			g.translate(w / 2, h / 2);
			g.scale(1.2, 0.85);
			g.translate(-w / 2, -h / 2);
		}
		g.scale(escala, escala);
		BufferedImage img = flash > 0 ? Recursos.branco(q) : q;
		g.drawImage(img, 0, 0, null);
		if (carregando > 0 && (int) (carregando * 16) % 2 == 0) {
			java.awt.Composite c = g.getComposite();
			g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.5f));
			g.drawImage(Recursos.branco(q), 0, 0, null);
			g.setComposite(c);
		}
		g.setTransform(t);

		// Barrinha de vida para os mais fortes (o chefe tem a barra grande no topo)
		if (tipo == TANQUE && vida < vidaMax) {
			int bw = 34;
			Ui.barra(g, (int) x - bw / 2, (int) (y - 34 * escala), bw, 4, vida / vidaMax, COR[tipo],
					new Color(40, 20, 20));
		}
	}
}

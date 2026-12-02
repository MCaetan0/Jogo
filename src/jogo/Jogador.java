package jogo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

/** O guardião da cidade, com sua arma de água. */
public class Jogador extends Entidade {

	public static final double VELOCIDADE = 150;
	public static final double RECARGA_TIRO = 0.19;
	public static final double DURACAO_PODER = 10;

	public double vida, vidaMax = 100;
	public double invencivel = 0;
	public double flash = 0;
	private double recarga = 0;
	public double poderTriplo = 0, poderTurbo = 0;

	/** 0 baixo, 1 esquerda, 2 direita, 3 cima */
	private int direcao = 0;
	private double animTempo = 0;
	private boolean andando = false;
	/** Última direção em que andou (para atirar só com o teclado). */
	private double olharX = 0, olharY = 1;
	public double miraAngulo = Math.PI / 2;
	public boolean morto = false;
	public double tempoMorto = 0;

	public Jogador(double x, double y) {
		this.x = x;
		this.y = y;
		this.vida = vidaMax;
		caixaL = 14;
		caixaA = 10;
	}

	/** Centro do corpo (para tiros e colisão com inimigos). */
	public double cx() {
		return x;
	}

	public double cy() {
		return y - 20;
	}

	public void atualizar(Fase fase, Entrada in, double dt, boolean miraMouse, double mouseMundoX, double mouseMundoY) {
		if (morto) {
			tempoMorto += dt;
			return;
		}
		invencivel = Math.max(0, invencivel - dt);
		flash = Math.max(0, flash - dt);
		recarga -= dt;
		poderTriplo = Math.max(0, poderTriplo - dt);
		poderTurbo = Math.max(0, poderTurbo - dt);

		// ---- Movimento (WASD ou setas), diagonal com a mesma velocidade
		double mx = 0, my = 0;
		if (in.segurandoAlguma(KeyEvent.VK_LEFT, KeyEvent.VK_A))
			mx -= 1;
		if (in.segurandoAlguma(KeyEvent.VK_RIGHT, KeyEvent.VK_D))
			mx += 1;
		if (in.segurandoAlguma(KeyEvent.VK_UP, KeyEvent.VK_W))
			my -= 1;
		if (in.segurandoAlguma(KeyEvent.VK_DOWN, KeyEvent.VK_S))
			my += 1;
		andando = mx != 0 || my != 0;
		if (andando) {
			double m = Math.hypot(mx, my);
			mx /= m;
			my /= m;
			olharX = mx;
			olharY = my;
			mover(fase.mapa, mx * VELOCIDADE * dt, my * VELOCIDADE * dt);
			animTempo += dt;
		} else {
			animTempo = 0;
		}
		aplicarEmpurrao(fase.mapa, dt);
		// Nunca sai do mapa
		x = Math.max(caixaL / 2, Math.min(fase.mapa.largura - caixaL / 2, x));
		y = Math.max(caixaA + 20, Math.min(fase.mapa.altura, y));

		// ---- Mira
		boolean tiroTeclado = in.segurandoAlguma(KeyEvent.VK_SPACE, KeyEvent.VK_J, KeyEvent.VK_K, KeyEvent.VK_Z);
		boolean tiroMouse = in.mouseSegurando(1);
		if (tiroMouse || (miraMouse && !tiroTeclado)) {
			miraAngulo = Math.atan2(mouseMundoY - cy(), mouseMundoX - cx());
		} else {
			miraAngulo = Math.atan2(olharY, olharX);
		}

		// O personagem olha para onde está mirando
		double ax = Math.cos(miraAngulo), ay = Math.sin(miraAngulo);
		if (Math.abs(ax) > Math.abs(ay))
			direcao = ax < 0 ? 1 : 2;
		else
			direcao = ay < 0 ? 3 : 0;

		// ---- Tiro (segurar = rajada automática)
		if ((tiroTeclado || tiroMouse) && recarga <= 0) {
			recarga = poderTurbo > 0 ? RECARGA_TIRO * 0.5 : RECARGA_TIRO;
			double bx = cx() + ax * 16, by = cy() + 4 + ay * 12;
			fase.disparar(bx, by, miraAngulo);
			if (poderTriplo > 0) {
				fase.disparar(bx, by, miraAngulo - 0.22);
				fase.disparar(bx, by, miraAngulo + 0.22);
			}
			// Pequeno recuo
			mover(fase.mapa, -ax * 1.5, -ay * 1.5);
		}
	}

	/** Leva dano. Retorna true se realmente levou (não estava invencível). */
	public boolean levarDano(double dano, double deX, double deY) {
		if (invencivel > 0 || morto)
			return false;
		vida -= dano;
		invencivel = 1.0;
		flash = 0.12;
		double dx = x - deX, dy = y - deY;
		double m = Math.max(0.01, Math.hypot(dx, dy));
		empX = dx / m * 320;
		empY = dy / m * 320;
		if (vida <= 0) {
			vida = 0;
			morto = true;
		}
		return true;
	}

	private BufferedImage quadroAtual() {
		int passo = (int) (animTempo * 9) % 4;
		switch (direcao) {
		case 1:
			return Recursos.jogador[4 + (andando ? passo : 0)];
		case 2:
			return Recursos.jogadorDireita[andando ? passo : 0];
		case 3:
			return Recursos.jogador[12 + (andando ? passo : 1)];
		default:
			return Recursos.jogador[andando ? passo : 1];
		}
	}

	@Override
	public void desenhar(Graphics2D g) {
		// Sombra
		g.setColor(new Color(0, 0, 0, 70));
		g.fillOval((int) x - 13, (int) y - 5, 26, 9);

		if (morto) {
			// Cai e some piscando
			if ((int) (tempoMorto * 12) % 2 == 0 || tempoMorto < 0.3) {
				BufferedImage q = Recursos.jogador[1];
				java.awt.geom.AffineTransform t = g.getTransform();
				g.translate(x, y - 6);
				g.rotate(Math.min(1, tempoMorto * 3) * Math.PI / 2);
				g.drawImage(q, -20, -45, null);
				g.setTransform(t);
			}
			return;
		}
		if (invencivel > 0 && flash <= 0 && (int) (invencivel * 14) % 2 == 0)
			return; // piscando
		BufferedImage q = quadroAtual();
		int dx = (int) Math.round(x - q.getWidth() / 2.0), dy = (int) Math.round(y - q.getHeight() + 3);
		g.drawImage(flash > 0 ? Recursos.branco(q) : q, dx, dy, null);
	}
}

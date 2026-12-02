package jogo;

import java.awt.Graphics2D;

/**
 * Base para tudo que anda pelo mapa. A posição (x, y) é o ponto entre os pés,
 * assim a ordem de desenho (quem está mais "embaixo" na tela fica na frente)
 * e a colisão com prédios ficam naturais para um jogo visto de cima.
 */
public abstract class Entidade {

	public double x, y;
	/** Caixa de colisão com paredes (em volta dos pés). */
	protected double caixaL = 14, caixaA = 10;
	/** Empurrão (ao levar dano), diminui com o tempo. */
	public double empX, empY;

	/** Move tentando cada eixo separadamente, para "deslizar" nas paredes. Retorna true se bateu. */
	public boolean mover(Mapa mapa, double dx, double dy) {
		boolean bateu = false;
		// Passos pequenos para nunca atravessar uma parede fina em velocidade alta
		int passos = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) / 6.0);
		passos = Math.max(1, passos);
		double sx = dx / passos, sy = dy / passos;
		for (int i = 0; i < passos; i++) {
			if (sx != 0) {
				if (!mapa.colide(x + sx - caixaL / 2, y - caixaA, caixaL, caixaA))
					x += sx;
				else {
					bateu = true;
					sx = 0;
				}
			}
			if (sy != 0) {
				if (!mapa.colide(x - caixaL / 2, y + sy - caixaA, caixaL, caixaA))
					y += sy;
				else {
					bateu = true;
					sy = 0;
				}
			}
		}
		return bateu;
	}

	/** Aplica e amortece o empurrão. */
	protected void aplicarEmpurrao(Mapa mapa, double dt) {
		if (Math.abs(empX) + Math.abs(empY) < 1) {
			empX = empY = 0;
			return;
		}
		mover(mapa, empX * dt, empY * dt);
		double atrito = Math.pow(0.0008, dt); // some rápido
		empX *= atrito;
		empY *= atrito;
	}

	public double distancia(Entidade o) {
		return Math.hypot(o.x - x, o.y - y);
	}

	public abstract void desenhar(Graphics2D g);
}

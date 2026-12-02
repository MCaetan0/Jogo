package jogo;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/** Jato de água. Vai em qualquer ângulo (a imagem é girada). */
public class Tiro {

	public static final double VELOCIDADE = 440;
	public static final double ALCANCE = 0.75; // segundos de vida
	public static final double RAIO = 6;

	public double x, y, vx, vy, angulo;
	public double vida = ALCANCE;
	public double dano = 1;
	public boolean ativo = true;
	private double anim = 0;

	public Tiro(double x, double y, double angulo) {
		this.x = x;
		this.y = y;
		this.angulo = angulo;
		this.vx = Math.cos(angulo) * VELOCIDADE;
		this.vy = Math.sin(angulo) * VELOCIDADE;
	}

	public void desenhar(Graphics2D g) {
		anim += 0.016;
		// Quadros 6..8 da folha são o jato apontando para a direita
		BufferedImage q = Recursos.tiro[6 + (int) (anim * 14) % 3];
		AffineTransform t = g.getTransform();
		g.translate(x, y);
		g.rotate(angulo);
		// some um pouco no fim do alcance
		if (vida < 0.12)
			g.scale(vida / 0.12, vida / 0.12);
		g.drawImage(q, -q.getWidth() / 2 - 2, -q.getHeight() / 2 - 1, null);
		g.setTransform(t);
	}
}

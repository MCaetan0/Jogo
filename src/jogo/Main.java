package jogo;

/** Ponto de entrada do City Guardian. */
public class Main {

	public static void main(String[] args) {
		// Impede o Windows de ampliar a janela sozinho (DPI); o próprio jogo cuida da escala.
		System.setProperty("sun.java2d.uiScale", "1");

		new Jogo().iniciar();
	}
}

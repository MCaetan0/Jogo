package jogo;

import java.awt.Graphics2D;

/** Uma "tela" do jogo: menu, opções, fase, fim de jogo... */
public interface Cena {

	void atualizar(double dt);

	void desenhar(Graphics2D g);

	/** Chamado quando a cena aparece. */
	default void entrar() {
	}

	/** Chamado quando a janela perde o foco (ex.: Alt+Tab). */
	default void perdeuFoco() {
	}

	/** Mostrar o cursor do sistema nesta cena? */
	default boolean mostraCursor() {
		return true;
	}
}

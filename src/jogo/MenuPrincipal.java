package jogo;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;

/** Tela inicial: Iniciar, Como jogar, Opções e Sair. */
public class MenuPrincipal implements Cena {

	private final Jogo jogo;
	private final Ui.Menu menu;
	private double t = 0;

	public MenuPrincipal(Jogo jogo) {
		this.jogo = jogo;
		menu = new Ui.Menu(jogo, 285, 340, 230, false);
		menu.alturaItem = 48;
		menu.acao("Iniciar", () -> jogo.trocarCena(new TelaHistoria(jogo, true)));
		menu.acao("Como jogar", () -> jogo.trocarCena(new TelaHistoria(jogo, false)));
		menu.acao("Opções", () -> jogo.trocarCenaDireto(new MenuOpcoes(jogo, this, () -> jogo.trocarCenaDireto(this))));
		menu.acao("Sair", jogo::sair);
	}

	@Override
	public void entrar() {
		jogo.audio.tocarMusica("musica_menu");
	}

	@Override
	public void atualizar(double dt) {
		t += dt;
		menu.atualizar(dt);
		if (jogo.entrada.voltou()) {
			// Esc no menu principal leva até "Sair" (sem fechar de surpresa)
			menu.selecionado = menu.itens.size() - 1;
			jogo.audio.tocar("mover");
		}
	}

	@Override
	public void desenhar(Graphics2D g) {
		desenharFundo(g, false);
		Ui.painel(g, menu.x - 15, menu.y - 10, menu.largura + 30, menu.altura() + 20);
		menu.desenhar(g);
	}

	/** Também usado como fundo da tela de opções. */
	public void desenharFundo(Graphics2D g) {
		desenharFundo(g, false);
	}

	public void desenharFundo(Graphics2D g, boolean semRodape) {
		g.drawImage(Recursos.menu, 0, 0, null);
		// Faixa de baixo cobre o "aperte enter" antigo da imagem
		g.setPaint(new GradientPaint(0, 520, new Color(0, 0, 0, 0), 0, 546, new Color(8, 10, 16)));
		g.fillRect(0, 520, Janela.LARGURA, 26);
		g.setColor(new Color(8, 10, 16));
		g.fillRect(0, 546, Janela.LARGURA, 54);
		if (semRodape)
			return;
		Ui.texto(g, "Setas / mouse para escolher   •   Enter para confirmar   •   F11 tela cheia", 14, 590,
				Recursos.FONTE_MINI, new Color(220, 220, 220), Ui.ESQ);
		if (jogo.config.recorde > 0)
			Ui.texto(g, "Recorde: " + jogo.config.recorde, 786, 590, Recursos.FONTE_PEQUENA, Ui.AMARELO, Ui.DIR);
	}
}

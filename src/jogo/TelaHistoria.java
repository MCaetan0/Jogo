package jogo;

import java.awt.Color;
import java.awt.Graphics2D;

/** História + controles. Aparece antes da partida e no item "Como jogar". */
public class TelaHistoria implements Cena {

	private final Jogo jogo;
	private final boolean antesDoJogo;
	private double t = 0;

	public TelaHistoria(Jogo jogo, boolean antesDoJogo) {
		this.jogo = jogo;
		this.antesDoJogo = antesDoJogo;
	}

	@Override
	public void atualizar(double dt) {
		t += dt;
		Entrada in = jogo.entrada;
		if (t < 0.25)
			return; // evita pular sem querer com o mesmo Enter do menu
		if (in.voltou()) {
			jogo.audio.tocar("voltar");
			jogo.trocarCena(new MenuPrincipal(jogo));
		} else if (in.confirmou() || in.clicou(1)) {
			jogo.audio.tocar("ok");
			jogo.trocarCena(antesDoJogo ? new Fase(jogo) : new MenuPrincipal(jogo));
		}
	}

	@Override
	public void desenhar(Graphics2D g) {
		g.drawImage(Recursos.historia, 0, 0, Janela.LARGURA, Janela.ALTURA, null);

		// Painel novo de controles por cima dos controles antigos da imagem
		g.setColor(new Color(0, 0, 0, 150));
		g.fillRect(0, 312, Janela.LARGURA, Janela.ALTURA - 312);
		Ui.painelSolido(g, 8, 318, 784, 274);
		Ui.texto(g, "CONTROLES", 400, 348, Recursos.FONTE_MEDIA, Ui.AMARELO, Ui.CENTRO);

		String[][] linhas = { { "Andar", "W A S D  ou  setas" }, { "Atirar", "Espaço / J  ou  clique (segure p/ rajada)" },
				{ "Mirar", "Mouse  (ou para onde estiver andando)" }, { "Pausar", "Esc  ou  P" },
				{ "Tela cheia", "F11  ou  Alt+Enter" } };
		int y = 380;
		for (String[] l : linhas) {
			Ui.texto(g, l[0], 250, y, Recursos.FONTE_PEQUENA, Ui.CIANO, Ui.DIR);
			Ui.texto(g, l[1], 270, y, Recursos.FONTE_PEQUENA, Color.WHITE, Ui.ESQ);
			y += 26;
		}
		Ui.texto(g, "Sobreviva a " + Fase.TOTAL_ONDAS + " ondas e derrote o Rei do Lixo!  Pegue os itens que caem:", 400,
				y + 8, Recursos.FONTE_MINI, new Color(230, 230, 230), Ui.CENTRO);
		y += 30;
		int x = 200;
		String[] nomes = { "Vida", "Jato triplo", "Turbo" };
		for (int i = 0; i < 3; i++) {
			Efeitos.Item.desenharIcone(g, i, x, y - 5, 0.9);
			Ui.texto(g, nomes[i], x + 16, y, Recursos.FONTE_MINI, Color.WHITE, Ui.ESQ);
			x += 150;
		}

		int a = (int) (180 + 75 * Math.sin(t * 5));
		String msg = antesDoJogo ? "ENTER para começar   •   Esc para voltar" : "ENTER ou Esc para voltar";
		Ui.texto(g, msg, 400, 578, Recursos.FONTE_PEQUENA, new Color(255, 214, 64, a), Ui.CENTRO);
	}
}

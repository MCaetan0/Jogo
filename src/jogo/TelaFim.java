package jogo;

import java.awt.Color;
import java.awt.Graphics2D;

/** Fim de jogo (vitória ou derrota) com estatísticas e recorde. */
public class TelaFim implements Cena {

	private final Jogo jogo;
	private final boolean vitoria;
	private final int pontos, onda, abates;
	private final double tempo;
	private final boolean novoRecorde;
	private final Ui.Menu menu;
	private double t = 0;
	private double pontosMostrados = 0;

	public TelaFim(Jogo jogo, boolean vitoria, int pontos, int onda, int abates, double tempo) {
		this.jogo = jogo;
		this.vitoria = vitoria;
		this.pontos = pontos;
		this.onda = onda;
		this.abates = abates;
		this.tempo = tempo;
		this.novoRecorde = pontos > jogo.config.recorde;
		if (novoRecorde) {
			jogo.config.recorde = pontos;
			jogo.config.salvar();
		}
		menu = new Ui.Menu(jogo, 452, 362, 270, false);
		menu.alturaItem = 52;
		menu.acao("Jogar de novo", () -> jogo.trocarCena(new Fase(jogo)));
		menu.acao("Menu principal", () -> jogo.trocarCena(new MenuPrincipal(jogo)));
		menu.acao("Sair", jogo::sair);
	}

	@Override
	public void entrar() {
		jogo.audio.tocarMusica("musica_menu");
	}

	@Override
	public void atualizar(double dt) {
		t += dt;
		// Contagem animada dos pontos
		pontosMostrados = Math.min(pontos, pontosMostrados + Math.max(pontos, 1) * dt / 1.2);
		if (t < 0.4)
			return;
		if (pontosMostrados < pontos && (jogo.entrada.confirmou() || jogo.entrada.clicou(1))) {
			pontosMostrados = pontos; // pula a animação
			return;
		}
		menu.atualizar(dt);
		if (jogo.entrada.voltou())
			jogo.trocarCena(new MenuPrincipal(jogo));
	}

	@Override
	public void desenhar(Graphics2D g) {
		g.drawImage(vitoria ? Recursos.vitoria : Recursos.gameOver, 0, 0, null);

		// Painel largo: cobre o texto antigo "aperte ESC" que vem nas imagens
		g.setColor(new Color(0, 0, 0, 120));
		g.fillRect(0, 300, Janela.LARGURA, 300);
		Ui.painelSolido(g, 30, 308, 740, 280);

		// Coluna da esquerda: pontuação e estatísticas
		int cx = 225;
		Ui.texto(g, "PONTUAÇÃO", cx, 345, Recursos.FONTE_PEQUENA, Ui.CIANO, Ui.CENTRO);
		String numero = String.format("%,d", (int) pontosMostrados).replace(',', '.');
		Ui.textoContorno(g, numero, cx, 395, Recursos.FONTE_TITULO, Color.WHITE, Ui.CENTRO);
		if (novoRecorde && pontosMostrados >= pontos) {
			double s = 1 + 0.08 * Math.sin(t * 8);
			Ui.textoContorno(g, "NOVO RECORDE!", cx, 432, Recursos.FONTE_MEDIA.deriveFont((float) (22 * s)),
					Ui.AMARELO, Ui.CENTRO);
		} else {
			Ui.texto(g, "Recorde: " + jogo.config.recorde, cx, 430, Recursos.FONTE_PEQUENA, Ui.AMARELO, Ui.CENTRO);
		}
		int min = (int) tempo / 60, seg = (int) tempo % 60;
		String[][] stats = { { "Onda", vitoria ? "todas!" : onda + " de " + Fase.TOTAL_ONDAS },
				{ "Monstros limpos", "" + abates }, { "Tempo", min + ":" + String.format("%02d", seg) },
				{ "Dificuldade", Config.DIFICULDADES[jogo.config.dificuldade] } };
		int y = 470;
		for (String[] st : stats) {
			Ui.texto(g, st[0], cx - 10, y, Recursos.FONTE_MINI, new Color(200, 200, 200), Ui.DIR);
			Ui.texto(g, st[1], cx + 10, y, Recursos.FONTE_PEQUENA, Color.WHITE, Ui.ESQ);
			y += 26;
		}

		// Divisória e menu à direita
		g.setColor(new Color(90, 220, 240, 90));
		g.fillRect(420, 330, 2, 236);
		Ui.texto(g, vitoria ? "Você salvou a cidade!" : "A cidade ainda precisa de você!", 587, 345,
				Recursos.FONTE_PEQUENA, vitoria ? Ui.VERDE : new Color(255, 130, 110), Ui.CENTRO);
		menu.desenhar(g);
	}
}

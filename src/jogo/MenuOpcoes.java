package jogo;

import java.awt.Color;
import java.awt.Graphics2D;

/** Opções: brilho, volumes, modo/tamanho da tela, dificuldade e extras. */
public class MenuOpcoes implements Cena {

	private final Jogo jogo;
	private final Cena fundo;
	private final Runnable voltar;
	private final Ui.Menu menu;
	private final Config c;

	public MenuOpcoes(Jogo jogo, Cena fundo, Runnable voltar) {
		this.jogo = jogo;
		this.fundo = fundo;
		this.voltar = voltar;
		this.c = jogo.config;

		menu = new Ui.Menu(jogo, 140, 92, 520, true);
		menu.alturaItem = 38;
		menu.deslizante("Brilho", () -> c.brilho / 100.0, v -> c.brilho = (int) Math.round(v * 100));
		menu.deslizante("Volume geral", () -> c.volumeGeral / 100.0, v -> {
			c.volumeGeral = (int) Math.round(v * 100);
			jogo.aplicarVolumes();
		});
		menu.deslizante("Música", () -> c.volumeMusica / 100.0, v -> {
			c.volumeMusica = (int) Math.round(v * 100);
			jogo.aplicarVolumes();
		});
		menu.deslizante("Efeitos sonoros", () -> c.volumeEfeitos / 100.0, v -> {
			c.volumeEfeitos = (int) Math.round(v * 100);
			jogo.aplicarVolumes();
			jogo.audio.tocar("acerto"); // amostra do volume
		});
		menu.opcao("Modo de tela", () -> c.telaCheia ? "Tela cheia" : "Janela", d -> {
			c.telaCheia = !c.telaCheia;
			jogo.aplicarModoTela();
		});
		menu.opcao("Tamanho da janela", this::textoTamanho, d -> {
			int max = maiorTamanhoQueCabe();
			c.tamanhoJanela = Math.min(c.tamanhoJanela, max);
			c.tamanhoJanela = (c.tamanhoJanela + d + max + 1) % (max + 1);
			if (!c.telaCheia)
				jogo.aplicarModoTela();
		});
		menu.opcao("Dificuldade", () -> Config.DIFICULDADES[c.dificuldade],
				d -> c.dificuldade = (c.dificuldade + d + 3) % 3);
		menu.opcao("Tremor de tela", () -> c.tremorTela ? "Ligado" : "Desligado", d -> c.tremorTela = !c.tremorTela);
		menu.opcao("Mostrar FPS", () -> c.mostrarFps ? "Sim" : "Não", d -> c.mostrarFps = !c.mostrarFps);
		menu.acao("Restaurar padrão", this::restaurar);
		menu.acao("Voltar", this::sair);
	}

	private String textoTamanho() {
		int[] t = Config.TAMANHOS[Math.min(c.tamanhoJanela, maiorTamanhoQueCabe())];
		return t[0] + " x " + t[1] + (c.telaCheia ? " (janela)" : "");
	}

	private static int maiorTamanhoQueCabe() {
		int max = 0;
		for (int i = 0; i < Config.TAMANHOS.length; i++)
			if (Janela.tamanhoQueCabe(i) == Config.TAMANHOS[i])
				max = i;
		return max;
	}

	private void restaurar() {
		boolean eraCheia = c.telaCheia;
		int tamanhoAntes = c.tamanhoJanela;
		Config p = new Config();
		c.brilho = p.brilho;
		c.volumeGeral = p.volumeGeral;
		c.volumeMusica = p.volumeMusica;
		c.volumeEfeitos = p.volumeEfeitos;
		c.telaCheia = p.telaCheia;
		c.tamanhoJanela = p.tamanhoJanela;
		c.tremorTela = p.tremorTela;
		c.mostrarFps = p.mostrarFps;
		c.dificuldade = p.dificuldade;
		jogo.aplicarVolumes();
		if (eraCheia != c.telaCheia || tamanhoAntes != c.tamanhoJanela)
			jogo.aplicarModoTela();
	}

	private void sair() {
		c.salvar();
		voltar.run();
	}

	@Override
	public void atualizar(double dt) {
		if (jogo.entrada.voltou()) {
			jogo.audio.tocar("voltar");
			sair();
			return;
		}
		menu.atualizar(dt);
	}

	@Override
	public void desenhar(Graphics2D g) {
		if (fundo instanceof Fase)
			((Fase) fundo).desenharFundo(g);
		else if (fundo instanceof MenuPrincipal)
			((MenuPrincipal) fundo).desenharFundo(g, true);
		Ui.escurecer(g, 140);

		Ui.painel(g, 120, 30, 560, 520);
		Ui.textoContorno(g, "OPÇÕES", 400, 75, Recursos.FONTE_TITULO, Ui.AMARELO, Ui.CENTRO);
		menu.desenhar(g);

		// Referência para ajustar o brilho: os quadrados mais escuros devem ficar quase invisíveis
		if (menu.selecionado == 0) {
			for (int i = 0; i < 6; i++) {
				int v = 6 + i * 10;
				g.setColor(new Color(v, v, v));
				g.fillRect(290 + i * 38, 516, 32, 20);
			}
			Ui.texto(g, "Ajuste até o 1º quadrado ficar quase invisível", 400, 576, Recursos.FONTE_MINI,
					new Color(220, 220, 220), Ui.CENTRO);
		} else {
			Ui.texto(g, "◄ ► ajusta   •   Enter seleciona   •   Esc volta", 400, 576, Recursos.FONTE_MINI,
					new Color(220, 220, 220), Ui.CENTRO);
		}
	}
}

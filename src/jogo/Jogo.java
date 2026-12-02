package jogo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

/**
 * Núcleo do jogo: guarda as configurações, o áudio, a entrada e a cena atual,
 * e roda o laço principal com passo fixo de 60 atualizações por segundo.
 */
public class Jogo {

	public static final double PASSO = 1.0 / 60.0;

	public final Config config = new Config();
	public final Audio audio = new Audio();
	public final Entrada entrada = new Entrada();
	public Janela janela;

	private Cena cena;
	private Cena proximaCena;
	private double transicao = 0; // 0..1 escurecendo; usado para trocar de cena com fade
	private boolean trocando = false;

	private volatile boolean rodando = true;
	private volatile boolean focoPerdido = false;
	private volatile boolean pedidoModoTela = false;

	private final BufferedImage quadro = new BufferedImage(Janela.LARGURA, Janela.ALTURA, BufferedImage.TYPE_INT_RGB);
	private int fps, contadorQuadros;
	private long inicioSegundo;

	public void iniciar() {
		config.carregar();
		Recursos.carregarTudo();
		audio.iniciar();
		aplicarVolumes();

		janela = new Janela(entrada, this::sair, () -> focoPerdido = true);
		janela.aplicarModo(config.telaCheia, config.tamanhoJanela);

		cena = new MenuPrincipal(this);
		cena.entrar();
		laco();
	}

	public void aplicarVolumes() {
		audio.setVolumes(config.volumeMusicaFinal(), config.volumeEfeitosFinal());
	}

	/** Pede para recriar a janela com o modo atual da configuração (feito entre quadros). */
	public void aplicarModoTela() {
		pedidoModoTela = true;
	}

	public void trocarCena(Cena nova) {
		if (trocando)
			return;
		proximaCena = nova;
		trocando = true;
	}

	/** Troca imediata, sem fade (usado em sub-menus como Opções). */
	public void trocarCenaDireto(Cena nova) {
		cena = nova;
		cena.entrar();
	}

	public void sair() {
		rodando = false;
	}

	private void laco() {
		long anterior = System.nanoTime();
		double acumulado = 0;
		inicioSegundo = anterior;

		while (rodando) {
			long agora = System.nanoTime();
			double dt = (agora - anterior) / 1e9;
			anterior = agora;
			// Se o jogo travou (ex.: arrastando a janela), não tenta "compensar" demais
			acumulado += Math.min(dt, 0.25);

			if (pedidoModoTela) {
				pedidoModoTela = false;
				janela.aplicarModo(config.telaCheia, config.tamanhoJanela);
			}
			if (focoPerdido) {
				focoPerdido = false;
				entrada.limpar();
				cena.perdeuFoco();
			}

			boolean atualizou = false;
			while (acumulado >= PASSO) {
				atualizar(PASSO);
				acumulado -= PASSO;
				atualizou = true;
			}

			if (atualizou) {
				desenhar();
				contadorQuadros++;
				if (agora - inicioSegundo >= 1_000_000_000L) {
					fps = contadorQuadros;
					contadorQuadros = 0;
					inicioSegundo = agora;
				}
			}

			// Dorme até o próximo passo, sem ocupar 100% da CPU
			long falta = (long) ((PASSO - acumulado) * 1e9) - 1_000_000L;
			if (falta > 0) {
				try {
					Thread.sleep(falta / 1_000_000L, (int) (falta % 1_000_000L));
				} catch (InterruptedException e) {
					break;
				}
			} else {
				Thread.yield();
			}
		}
		config.salvar();
		audio.parar();
		janela.fechar();
		System.exit(0);
	}

	private void atualizar(double dt) {
		entrada.processar(janela);

		// Atalhos globais: F11 ou Alt+Enter alternam tela cheia
		if (entrada.apertou(KeyEvent.VK_F11)
				|| (entrada.apertou(KeyEvent.VK_ENTER) && entrada.segurando(KeyEvent.VK_ALT))) {
			config.telaCheia = !config.telaCheia;
			config.salvar();
			aplicarModoTela();
			return;
		}

		if (trocando) {
			transicao += dt / 0.22;
			if (transicao >= 1) {
				transicao = 1;
				trocando = false;
				cena = proximaCena;
				proximaCena = null;
				entrada.limpar();
				cena.entrar();
			}
			return;
		}
		if (transicao > 0)
			transicao = Math.max(0, transicao - dt / 0.22);

		cena.atualizar(dt);
		janela.setCursorVisivel(cena.mostraCursor());
	}

	private void desenhar() {
		Graphics2D g = quadro.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, Janela.LARGURA, Janela.ALTURA);
		cena.desenhar(g);
		if (transicao > 0)
			Ui.escurecer(g, (int) (transicao * 255));
		if (config.mostrarFps)
			Ui.texto(g, fps + " FPS", Janela.LARGURA - 8, Janela.ALTURA - 8, Recursos.FONTE_MINI, Color.WHITE,
					Ui.DIR);
		g.dispose();
		janela.mostrar(quadro, config.fatorBrilho());
	}

	/** Desenha a cena atual num quadro avulso (usado para testes/capturas). */
	public BufferedImage capturar() {
		desenhar();
		return quadro;
	}

	public Cena getCena() {
		return cena;
	}
}

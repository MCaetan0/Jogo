package jogo;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.ArrayDeque;

/**
 * Teclado e mouse. Os eventos chegam pela thread do Swing e são aplicados
 * no início de cada atualização do jogo, assim nenhum toque rápido é perdido.
 */
public class Entrada {

	private static final int MAX_TECLAS = 1024;

	private final boolean[] segurando = new boolean[MAX_TECLAS];
	private final boolean[] apertouAgora = new boolean[MAX_TECLAS];
	private final boolean[] mouseSegurando = new boolean[4];
	private final boolean[] mouseApertouAgora = new boolean[4];

	/** Posição do mouse na tela virtual (800x600). */
	public double mouseX = -100, mouseY = -100;
	/** true quando o mouse foi usado recentemente (para mostrar a mira). */
	public boolean mouseAtivo = false;
	public int rodinha = 0;

	private final ArrayDeque<int[]> fila = new ArrayDeque<>();
	private double mouseTelaX, mouseTelaY;
	private boolean mouseMexeu;
	private int rodinhaAcumulada;

	// Tipos de evento na fila
	private static final int TECLA_DESCE = 0, TECLA_SOBE = 1, MOUSE_DESCE = 2, MOUSE_SOBE = 3;

	public final KeyAdapter teclado = new KeyAdapter() {
		@Override
		public void keyPressed(KeyEvent e) {
			enfileirar(TECLA_DESCE, e.getKeyCode());
		}

		@Override
		public void keyReleased(KeyEvent e) {
			enfileirar(TECLA_SOBE, e.getKeyCode());
		}
	};

	public final MouseAdapter mouse = new MouseAdapter() {
		@Override
		public void mousePressed(MouseEvent e) {
			moveu(e);
			enfileirar(MOUSE_DESCE, botao(e));
		}

		@Override
		public void mouseReleased(MouseEvent e) {
			moveu(e);
			enfileirar(MOUSE_SOBE, botao(e));
		}

		@Override
		public void mouseMoved(MouseEvent e) {
			moveu(e);
		}

		@Override
		public void mouseDragged(MouseEvent e) {
			moveu(e);
		}

		@Override
		public void mouseWheelMoved(MouseWheelEvent e) {
			synchronized (fila) {
				rodinhaAcumulada += e.getWheelRotation();
			}
		}
	};

	private static int botao(MouseEvent e) {
		int b = e.getButton();
		return (b >= 1 && b <= 3) ? b : 0;
	}

	private void moveu(MouseEvent e) {
		synchronized (fila) {
			mouseTelaX = e.getX();
			mouseTelaY = e.getY();
			mouseMexeu = true;
		}
	}

	private void enfileirar(int tipo, int codigo) {
		synchronized (fila) {
			fila.add(new int[] { tipo, codigo });
		}
	}

	/** Chamado uma vez por atualização, antes da lógica do jogo. */
	public void processar(Janela janela) {
		java.util.Arrays.fill(apertouAgora, false);
		java.util.Arrays.fill(mouseApertouAgora, false);
		synchronized (fila) {
			while (!fila.isEmpty()) {
				int[] ev = fila.poll();
				switch (ev[0]) {
				case TECLA_DESCE:
					if (ev[1] >= 0 && ev[1] < MAX_TECLAS) {
						if (!segurando[ev[1]])
							apertouAgora[ev[1]] = true;
						segurando[ev[1]] = true;
					}
					break;
				case TECLA_SOBE:
					if (ev[1] >= 0 && ev[1] < MAX_TECLAS)
						segurando[ev[1]] = false;
					break;
				case MOUSE_DESCE:
					if (!mouseSegurando[ev[1]])
						mouseApertouAgora[ev[1]] = true;
					mouseSegurando[ev[1]] = true;
					mouseAtivo = true;
					break;
				case MOUSE_SOBE:
					mouseSegurando[ev[1]] = false;
					break;
				}
			}
			if (mouseMexeu) {
				mouseMexeu = false;
				mouseAtivo = true;
			}
			double[] v = janela.telaParaVirtual(mouseTelaX, mouseTelaY);
			mouseX = v[0];
			mouseY = v[1];
			rodinha = rodinhaAcumulada;
			rodinhaAcumulada = 0;
		}
	}

	/** Solta tudo (ex.: quando a janela perde o foco). */
	public void limpar() {
		synchronized (fila) {
			fila.clear();
		}
		java.util.Arrays.fill(segurando, false);
		java.util.Arrays.fill(mouseSegurando, false);
	}

	public boolean segurando(int tecla) {
		return segurando[tecla];
	}

	public boolean apertou(int tecla) {
		return apertouAgora[tecla];
	}

	public boolean apertouAlguma(int... teclas) {
		for (int t : teclas)
			if (apertouAgora[t])
				return true;
		return false;
	}

	public boolean segurandoAlguma(int... teclas) {
		for (int t : teclas)
			if (segurando[t])
				return true;
		return false;
	}

	public boolean mouseSegurando(int botao) {
		return mouseSegurando[botao];
	}

	public boolean clicou(int botao) {
		return mouseApertouAgora[botao];
	}

	/** Usado por teclas de "confirmar" nos menus. */
	public boolean confirmou() {
		return apertouAlguma(KeyEvent.VK_ENTER, KeyEvent.VK_SPACE);
	}

	public boolean voltou() {
		return apertouAlguma(KeyEvent.VK_ESCAPE, KeyEvent.VK_BACK_SPACE);
	}

	/** Esquece o mouse até ele ser mexido de novo (quando o jogador volta ao teclado). */
	public void desativarMouse() {
		mouseAtivo = false;
	}
}

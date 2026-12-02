package jogo;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * Janela do jogo. O jogo é sempre desenhado em 800x600 e depois ampliado
 * para o tamanho da janela (ou da tela cheia) mantendo a proporção, com
 * faixas pretas quando necessário.
 */
public class Janela {

	public static final int LARGURA = 800, ALTURA = 600;

	private JFrame frame;
	private Canvas canvas;
	private final Entrada entrada;
	private final Runnable aoFechar;
	private final Runnable aoPerderFoco;

	private volatile boolean telaCheia;
	private volatile Rectangle areaJogo = new Rectangle(0, 0, LARGURA, ALTURA);
	private BufferedImage imagemBrilho;
	/** Backbuffer da janela (softRender): evita piscar fill+draw no Canvas. */
	private BufferedImage softBuffer;
	private volatile BufferedImage ultimoExibido;
	private final Cursor cursorInvisivel;
	private boolean cursorVisivel = true;
	/** CheerpJ/browser: BufferStrategy costuma ficar preto; desenha via getGraphics. */
	private final boolean softRender = softRenderAtivo();

	public Janela(Entrada entrada, Runnable aoFechar, Runnable aoPerderFoco) {
		this.entrada = entrada;
		this.aoFechar = aoFechar;
		this.aoPerderFoco = aoPerderFoco;
		BufferedImage vazio = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		cursorInvisivel = Toolkit.getDefaultToolkit().createCustomCursor(vazio, new Point(0, 0), "invisivel");
	}

	/** Cria a janela (ou recria, ao trocar entre janela e tela cheia). */
	public void aplicarModo(boolean cheia, int indiceTamanho) {
		rodarNaEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
			telaCheia = cheia;
			frame = new JFrame("City Guardian");
			frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
			frame.addWindowListener(new WindowAdapter() {
				@Override
				public void windowClosing(WindowEvent e) {
					aoFechar.run();
				}

				@Override
				public void windowDeactivated(WindowEvent e) {
					aoPerderFoco.run();
				}
			});
			try {
				frame.setIconImage(Recursos.icone());
			} catch (Exception ignorado) {
			}

			if (softRender) {
				// paint() redesenha o último quadro se o AWT limpar a superfície (sem isso pisca).
				canvas = new Canvas() {
					@Override
					public void update(Graphics g) {
						paint(g);
					}

					@Override
					public void paint(Graphics g) {
						BufferedImage img = ultimoExibido;
						if (img != null)
							g.drawImage(img, 0, 0, null);
					}
				};
				canvas.setIgnoreRepaint(false);
				frame.setIgnoreRepaint(false);
			} else {
				canvas = new Canvas();
				canvas.setIgnoreRepaint(true);
				frame.setIgnoreRepaint(true);
			}
			canvas.setBackground(Color.BLACK);
			canvas.setFocusTraversalKeysEnabled(false); // para o TAB chegar ao jogo
			canvas.addKeyListener(entrada.teclado);
			canvas.addMouseListener(entrada.mouse);
			canvas.addMouseMotionListener(entrada.mouse);
			canvas.addMouseWheelListener(entrada.mouse);
			canvas.addFocusListener(new FocusAdapter() {
				@Override
				public void focusLost(FocusEvent e) {
					entrada.limpar();
				}
			});
			frame.add(canvas);

			GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()
					.getDefaultConfiguration();
			Rectangle tela = gc.getBounds();

			if (cheia) {
				// "Tela cheia sem bordas": funciona bem em qualquer sistema e troca rápido.
				frame.setUndecorated(true);
				frame.setResizable(false);
				frame.setBounds(tela);
				frame.setVisible(true);
				frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
			} else {
				int[] t = tamanhoQueCabe(indiceTamanho);
				canvas.setPreferredSize(new Dimension(t[0], t[1]));
				frame.setResizable(true);
				frame.pack();
				frame.setLocationRelativeTo(null);
				frame.setVisible(true);
			}
			if (!softRender) {
				try {
					canvas.createBufferStrategy(2);
				} catch (Exception ignorado) {
					// Ambientes sem double-buffer (ex.: CheerpJ) usam softRender no mostrar().
				}
			}
			canvas.requestFocus();
			canvas.setCursor(cursorVisivel ? Cursor.getDefaultCursor() : cursorInvisivel);
			entrada.limpar();
		});
	}

	private static boolean softRenderAtivo() {
		if (Boolean.getBoolean("cityguardian.softRender"))
			return true;
		String vendor = System.getProperty("java.vendor", "").toLowerCase();
		String vm = System.getProperty("java.vm.name", "").toLowerCase();
		return vendor.contains("leaning") || vm.contains("cheerpj");
	}

	/** Se o tamanho escolhido não couber no monitor, usa o maior que cabe. */
	public static int[] tamanhoQueCabe(int indice) {
		Rectangle util;
		try {
			util = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
		} catch (Exception e) {
			util = new Rectangle(0, 0, 1920, 1080);
		}
		for (int i = indice; i > 0; i--) {
			int[] t = Config.TAMANHOS[i];
			if (t[0] <= util.width - 16 && t[1] <= util.height - 40)
				return t;
		}
		return Config.TAMANHOS[0];
	}

	public boolean isTelaCheia() {
		return telaCheia;
	}

	public void setCursorVisivel(boolean visivel) {
		if (visivel == cursorVisivel)
			return;
		cursorVisivel = visivel;
		Canvas c = canvas;
		if (c != null)
			SwingUtilities.invokeLater(() -> c.setCursor(visivel ? Cursor.getDefaultCursor() : cursorInvisivel));
	}

	/** Mostra a imagem de 800x600 na janela, aplicando o brilho. */
	public void mostrar(BufferedImage quadro, float brilho) {
		Canvas c = canvas;
		if (c == null || !c.isDisplayable())
			return;

		BufferedImage origem = quadro;
		if (brilho > 1.01f) {
			if (imagemBrilho == null)
				imagemBrilho = new BufferedImage(LARGURA, ALTURA, BufferedImage.TYPE_INT_RGB);
			new RescaleOp(brilho, 0, null).filter(quadro, imagemBrilho);
			origem = imagemBrilho;
		}

		int w = c.getWidth(), h = c.getHeight();
		if (w <= 0 || h <= 0)
			return;
		double escala = Math.min(w / (double) LARGURA, h / (double) ALTURA);
		int dw = (int) Math.round(LARGURA * escala), dh = (int) Math.round(ALTURA * escala);
		int dx = (w - dw) / 2, dy = (h - dh) / 2;
		areaJogo = new Rectangle(dx, dy, dw, dh);

		if (softRender) {
			if (softBuffer == null || softBuffer.getWidth() != w || softBuffer.getHeight() != h)
				softBuffer = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
			Graphics2D gb = softBuffer.createGraphics();
			try {
				pintarQuadro(gb, origem, w, h, dx, dy, dw, dh, escala, brilho);
			} finally {
				gb.dispose();
			}
			ultimoExibido = softBuffer;
			Graphics g0 = c.getGraphics();
			if (g0 != null) {
				try {
					g0.drawImage(softBuffer, 0, 0, null);
				} finally {
					g0.dispose();
				}
			} else {
				c.repaint();
			}
			Toolkit.getDefaultToolkit().sync();
			return;
		}

		BufferStrategy bs = c.getBufferStrategy();
		if (bs == null)
			return;

		try {
			do {
				do {
					Graphics2D g = (Graphics2D) bs.getDrawGraphics();
					pintarQuadro(g, origem, w, h, dx, dy, dw, dh, escala, brilho);
					g.dispose();
				} while (bs.contentsRestored());
				bs.show();
			} while (bs.contentsLost());
			Toolkit.getDefaultToolkit().sync();
		} catch (IllegalStateException e) {
			// A janela estava sendo recriada; tudo bem, o próximo quadro sai normal.
		}
	}

	private static void pintarQuadro(Graphics2D g, BufferedImage origem, int w, int h, int dx, int dy, int dw, int dh,
			double escala, float brilho) {
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, w, h);
		boolean inteira = Math.abs(escala - Math.rint(escala)) < 0.001;
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
				inteira ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
						: RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(origem, dx, dy, dw, dh, null);
		if (brilho < 0.99f) {
			g.setColor(new Color(0, 0, 0, Math.min(255, Math.round((1f - brilho) * 255))));
			g.fillRect(dx, dy, dw, dh);
		}
	}

	/** Converte a posição do mouse na janela para a tela virtual de 800x600. */
	public double[] telaParaVirtual(double x, double y) {
		Rectangle a = areaJogo;
		if (a.width == 0 || a.height == 0)
			return new double[] { x, y };
		return new double[] { (x - a.x) * LARGURA / (double) a.width, (y - a.y) * ALTURA / (double) a.height };
	}

	public void fechar() {
		rodarNaEdt(() -> {
			if (frame != null)
				frame.dispose();
		});
	}

	private static void rodarNaEdt(Runnable r) {
		if (SwingUtilities.isEventDispatchThread()) {
			r.run();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(r);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}
}

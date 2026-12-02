package jogo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê o cenário no formato do JPlay (.scn), desenha tudo numa imagem só
 * (muito mais rápido do que desenhar tile por tile) e calcula um "mapa de
 * caminhos" para os inimigos contornarem os prédios até o jogador.
 */
public class Mapa {

	public static final int TILE = 16;
	/** Mesma regra do projeto original: tiles a partir do 34 são paredes/prédios. */
	private static final int PRIMEIRO_SOLIDO = 34;
	/** Água também bloqueia (no original dava para andar por cima do lago). */
	private static final int[] OUTROS_SOLIDOS = { 9 };

	public final int colunas, linhas;
	public final int largura, altura;
	private final int[][] ids;
	private final boolean[][] solido;
	public final BufferedImage imagem;


	public Mapa(String arquivo) {
		List<String> linhasArq = new ArrayList<>();
		try (InputStream in = Mapa.class.getResourceAsStream("/recursos/scn/" + arquivo);
				BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
			String l;
			while ((l = br.readLine()) != null)
				linhasArq.add(l.trim());
		} catch (Exception e) {
			throw new IllegalStateException("Não foi possível ler o cenário " + arquivo, e);
		}

		int n = Integer.parseInt(linhasArq.get(0));
		BufferedImage[] tiles = new BufferedImage[n + 1];
		for (int i = 1; i <= n; i++) {
			String caminho = linhasArq.get(i);
			int k = caminho.indexOf("recursos/");
			if (k >= 0 && (caminho.endsWith(".png") || caminho.endsWith(".jpg"))) {
				try {
					tiles[i] = Recursos.imagem(caminho.substring(k + "recursos/".length()));
				} catch (Exception e) {
					tiles[i] = null; // linha "vazia" do editor do JPlay
				}
			}
		}

		List<int[]> grade = new ArrayList<>();
		for (int i = n + 1; i < linhasArq.size(); i++) {
			String l = linhasArq.get(i);
			if (l.equals("%"))
				break;
			if (l.isEmpty())
				continue;
			String[] p = l.split("\\s+");
			int[] row = new int[p.length];
			for (int j = 0; j < p.length; j++)
				row[j] = Integer.parseInt(p[j]);
			grade.add(row);
		}
		linhas = grade.size();
		colunas = grade.get(0).length;
		largura = colunas * TILE;
		altura = linhas * TILE;
		ids = new int[linhas][colunas];
		solido = new boolean[linhas][colunas];

		imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = imagem.createGraphics();
		for (int y = 0; y < linhas; y++) {
			for (int x = 0; x < colunas; x++) {
				int id = x < grade.get(y).length ? grade.get(y)[x] : 0;
				ids[y][x] = id;
				solido[y][x] = id >= PRIMEIRO_SOLIDO;
				for (int s : OUTROS_SOLIDOS)
					if (id == s)
						solido[y][x] = true;
				if (id > 0 && id <= n && tiles[id] != null)
					g.drawImage(tiles[id], x * TILE, y * TILE, TILE, TILE, null);
			}
		}
		g.dispose();
	}

	public boolean solidoTile(int col, int lin) {
		if (col < 0 || lin < 0 || col >= colunas || lin >= linhas)
			return true; // fora do mapa = parede
		return solido[lin][col];
	}

	/** Há alguma parede dentro deste retângulo? */
	public boolean colide(double x, double y, double w, double h) {
		int c0 = (int) Math.floor(x / TILE), c1 = (int) Math.floor((x + w - 0.001) / TILE);
		int l0 = (int) Math.floor(y / TILE), l1 = (int) Math.floor((y + h - 0.001) / TILE);
		for (int l = l0; l <= l1; l++)
			for (int c = c0; c <= c1; c++)
				if (solidoTile(c, l))
					return true;
		return false;
	}

	public boolean solidoPonto(double x, double y) {
		return solidoTile((int) Math.floor(x / TILE), (int) Math.floor(y / TILE));
	}

	/** Linha de visão livre entre dois pontos (sem prédios no meio)? */
	public boolean visaoLivre(double x0, double y0, double x1, double y1) {
		double dx = x1 - x0, dy = y1 - y0;
		double d = Math.hypot(dx, dy);
		int passos = (int) (d / (TILE / 3.0)) + 1;
		for (int i = 0; i <= passos; i++) {
			double t = i / (double) passos;
			if (solidoPonto(x0 + dx * t, y0 + dy * t))
				return false;
		}
		return true;
	}

	/**
	 * Campo de fluxo: guarda, para cada tile, a distância (andando) até o
	 * jogador. O inimigo só precisa ir sempre para o vizinho com menor
	 * distância e assim contorna os prédios. "folga" é quantos tiles livres
	 * o inimigo precisa ao redor (o chefe é gordo e precisa de ruas largas).
	 */
	public class Campo {
		private final int folga;
		private final int[][] dist = new int[linhas][colunas];
		private int alvoCol = -1, alvoLin = -1;

		Campo(int folga) {
			this.folga = folga;
		}

		private boolean livre(int c, int l) {
			for (int dy = -folga; dy <= folga; dy++)
				for (int dx = -folga; dx <= folga; dx++)
					if (solidoTile(c + dx, l + dy))
						return false;
			return true;
		}

		/** Recalcula (BFS) só quando o jogador muda de tile. */
		public void atualizar(double alvoX, double alvoY) {
			int c = (int) Math.floor(alvoX / TILE), l = (int) Math.floor(alvoY / TILE);
			if (c == alvoCol && l == alvoLin)
				return;
			alvoCol = c;
			alvoLin = l;
			for (int[] row : dist)
				java.util.Arrays.fill(row, Integer.MAX_VALUE);
			ArrayDeque<int[]> fila = new ArrayDeque<>();
			// Começa no tile do jogador ou, se for apertado demais, nos tiles livres ao redor
			for (int r = 0; r <= 3 && fila.isEmpty(); r++) {
				for (int dy = -r; dy <= r; dy++)
					for (int dx = -r; dx <= r; dx++) {
						int nc = c + dx, nl = l + dy;
						if (nc < 0 || nl < 0 || nc >= colunas || nl >= linhas)
							continue;
						if (dist[nl][nc] == Integer.MAX_VALUE && livre(nc, nl)) {
							dist[nl][nc] = r;
							fila.add(new int[] { nc, nl });
						}
					}
			}
			int[][] viz = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
			while (!fila.isEmpty()) {
				int[] p = fila.poll();
				int d = dist[p[1]][p[0]];
				for (int[] v : viz) {
					int nc = p[0] + v[0], nl = p[1] + v[1];
					if (nc < 0 || nl < 0 || nc >= colunas || nl >= linhas)
						continue;
					if (dist[nl][nc] == Integer.MAX_VALUE && livre(nc, nl)) {
						dist[nl][nc] = d + 1;
						fila.add(new int[] { nc, nl });
					}
				}
			}
		}

		/** Direção unitária que aproxima do jogador, ou null se não souber. */
		public double[] direcao(double x, double y) {
			int c = (int) Math.floor(x / TILE), l = (int) Math.floor(y / TILE);
			if (c < 0 || l < 0 || c >= colunas || l >= linhas)
				return null;
			int atual = dist[l][c];
			if (atual == Integer.MAX_VALUE)
				return null;
			int melhor = atual;
			int bx = 0, by = 0;
			for (int dy = -1; dy <= 1; dy++) {
				for (int dx = -1; dx <= 1; dx++) {
					if (dx == 0 && dy == 0)
						continue;
					int nc = c + dx, nl = l + dy;
					if (nc < 0 || nl < 0 || nc >= colunas || nl >= linhas)
						continue;
					// sem "cortar quina" de prédio na diagonal
					if (dx != 0 && dy != 0 && (dist[l][c + dx] == Integer.MAX_VALUE || dist[l + dy][c] == Integer.MAX_VALUE))
						continue;
					int d = dist[nl][nc];
					if (d < melhor) {
						melhor = d;
						bx = dx;
						by = dy;
					}
				}
			}
			if (melhor >= atual)
				return null;
			double tx = (c + bx + 0.5) * TILE - x, ty = (l + by + 0.5) * TILE - y;
			double m = Math.hypot(tx, ty);
			return m < 0.001 ? null : new double[] { tx / m, ty / m };
		}
	}

	public Campo novoCampo(int folga) {
		return new Campo(folga);
	}

	/** Pontos livres na borda do mapa (ruas que "saem" da tela) para os inimigos surgirem. */
	public List<double[]> pontosDeEntrada() {
		List<double[]> r = new ArrayList<>();
		for (int c = 0; c < colunas; c++) {
			if (!solidoTile(c, 0) && !solidoTile(c, 1))
				r.add(new double[] { (c + 0.5) * TILE, TILE * 1.0 });
			if (!solidoTile(c, linhas - 1) && !solidoTile(c, linhas - 2))
				r.add(new double[] { (c + 0.5) * TILE, (linhas - 1) * TILE });
		}
		for (int l = 0; l < linhas; l++) {
			if (!solidoTile(0, l) && !solidoTile(1, l))
				r.add(new double[] { TILE * 1.0, (l + 0.5) * TILE });
			if (!solidoTile(colunas - 1, l) && !solidoTile(colunas - 2, l))
				r.add(new double[] { (colunas - 1) * TILE, (l + 0.5) * TILE });
		}
		return r;
	}
}

package jogo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * Configurações do jogo, salvas em ~/.cityguardian/config.properties
 * para que sejam lembradas entre uma partida e outra.
 */
public class Config {

	/** Tamanhos de janela disponíveis (sempre 4:3, igual à resolução interna). */
	public static final int[][] TAMANHOS = { { 800, 600 }, { 1024, 768 }, { 1280, 960 }, { 1440, 1080 }, { 1600, 1200 } };

	public static final String[] DIFICULDADES = { "Fácil", "Normal", "Difícil" };

	// Valores de 0 a 100
	public int brilho = 50; // 50 = normal
	public int volumeGeral = 80;
	public int volumeMusica = 60;
	public int volumeEfeitos = 80;

	public boolean telaCheia = false;
	public int tamanhoJanela = 0; // índice em TAMANHOS
	public boolean tremorTela = true;
	public boolean mostrarFps = false;
	public int dificuldade = 1;

	public int recorde = 0;

	private final File arquivo;

	public Config() {
		File pasta = new File(System.getProperty("user.home"), ".cityguardian");
		arquivo = new File(pasta, "config.properties");
	}

	public void carregar() {
		if (!arquivo.exists())
			return;
		Properties p = new Properties();
		try (InputStream in = new FileInputStream(arquivo)) {
			p.load(in);
			brilho = lerInt(p, "brilho", brilho, 0, 100);
			volumeGeral = lerInt(p, "volumeGeral", volumeGeral, 0, 100);
			volumeMusica = lerInt(p, "volumeMusica", volumeMusica, 0, 100);
			volumeEfeitos = lerInt(p, "volumeEfeitos", volumeEfeitos, 0, 100);
			telaCheia = Boolean.parseBoolean(p.getProperty("telaCheia", "" + telaCheia));
			tamanhoJanela = lerInt(p, "tamanhoJanela", tamanhoJanela, 0, TAMANHOS.length - 1);
			tremorTela = Boolean.parseBoolean(p.getProperty("tremorTela", "" + tremorTela));
			mostrarFps = Boolean.parseBoolean(p.getProperty("mostrarFps", "" + mostrarFps));
			dificuldade = lerInt(p, "dificuldade", dificuldade, 0, DIFICULDADES.length - 1);
			recorde = lerInt(p, "recorde", 0, 0, Integer.MAX_VALUE);
		} catch (Exception e) {
			System.err.println("Não foi possível ler as configurações: " + e.getMessage());
		}
	}

	public void salvar() {
		Properties p = new Properties();
		p.setProperty("brilho", "" + brilho);
		p.setProperty("volumeGeral", "" + volumeGeral);
		p.setProperty("volumeMusica", "" + volumeMusica);
		p.setProperty("volumeEfeitos", "" + volumeEfeitos);
		p.setProperty("telaCheia", "" + telaCheia);
		p.setProperty("tamanhoJanela", "" + tamanhoJanela);
		p.setProperty("tremorTela", "" + tremorTela);
		p.setProperty("mostrarFps", "" + mostrarFps);
		p.setProperty("dificuldade", "" + dificuldade);
		p.setProperty("recorde", "" + recorde);
		try {
			arquivo.getParentFile().mkdirs();
			try (OutputStream out = new FileOutputStream(arquivo)) {
				p.store(out, "City Guardian - configuracoes");
			}
		} catch (Exception e) {
			System.err.println("Não foi possível salvar as configurações: " + e.getMessage());
		}
	}

	private static int lerInt(Properties p, String chave, int padrao, int min, int max) {
		try {
			int v = Integer.parseInt(p.getProperty(chave, "" + padrao).trim());
			return Math.max(min, Math.min(max, v));
		} catch (NumberFormatException e) {
			return padrao;
		}
	}

	/** Fator de brilho: 0 -> 0.4x, 50 -> 1.0x, 100 -> 1.6x */
	public float fatorBrilho() {
		return 0.4f + brilho / 100f * 1.2f;
	}

	public float volumeMusicaFinal() {
		return volumeGeral / 100f * volumeMusica / 100f;
	}

	public float volumeEfeitosFinal() {
		return volumeGeral / 100f * volumeEfeitos / 100f;
	}

	// Multiplicadores de dificuldade
	public double multDanoInimigo() {
		return new double[] { 0.6, 1.0, 1.4 }[dificuldade];
	}

	public double multVelInimigo() {
		return new double[] { 0.85, 1.0, 1.2 }[dificuldade];
	}

	public double multQuantidade() {
		return new double[] { 0.75, 1.0, 1.3 }[dificuldade];
	}
}

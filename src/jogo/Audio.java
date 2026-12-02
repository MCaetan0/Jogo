package jogo;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Line;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;

/**
 * Mixer de áudio próprio: uma única linha de saída onde todos os sons e a
 * música são somados. Assim o volume muda na hora e não há limite de sons
 * tocando juntos. Se o computador não tiver saída de som, o jogo segue mudo.
 */
public class Audio {

	public static final float TAXA = 44100f;
	private static final int BLOCO = 512;

	private static class Voz {
		final float[] dados;
		double pos;
		final double passo;
		final float vol;
		final boolean musica;
		boolean loop;
		float fade = 1f, fadeAlvo = 1f;

		Voz(float[] dados, float vol, double passo, boolean musica) {
			this.dados = dados;
			this.vol = vol;
			this.passo = passo;
			this.musica = musica;
		}
	}

	private final List<Voz> vozes = new ArrayList<>();
	private final Map<String, float[]> sons = new java.util.concurrent.ConcurrentHashMap<>();
	private final Map<String, Long> ultimoToque = new HashMap<>();
	private final Random rnd = new Random();

	private volatile float volMusica = 0.5f, volEfeitos = 0.8f;
	private volatile boolean rodando = false;
	private volatile boolean pausado = false;
	private String musicaAtual = null;
	private Voz vozMusica = null;

	/** Fallback CheerpJ: implementado em JavaScript (Web Audio API + ring buffer). */
	private static native boolean jsAudioInit();

	private static native void jsAudioWrite(byte[] pcmStereoLe, int len);

	/** Quantos frames stereo ainda estão no ring buffer do browser. */
	private static native int jsAudioBufferedFrames();

	public void iniciar() {
		// Efeitos são rápidos de gerar; as músicas são geradas em segundo plano.
		sons.put("tiro", carregarWav("audio/somtiro.wav", 0.42, 0.55f));
		sons.put("acerto", Sintetizador.acerto());
		sons.put("morte", Sintetizador.morteInimigo());
		sons.put("dano", Sintetizador.danoJogador());
		sons.put("item", Sintetizador.item());
		sons.put("powerup", Sintetizador.powerUp());
		sons.put("mover", Sintetizador.menuMover());
		sons.put("ok", Sintetizador.menuOk());
		sons.put("voltar", Sintetizador.menuVoltar());
		sons.put("surgir", Sintetizador.surgir());
		sons.put("onda", Sintetizador.novaOnda());
		sons.put("chefe", Sintetizador.rugidoChefe());
		sons.put("investida", Sintetizador.investida());
		sons.put("vitoria", Sintetizador.vitoria());
		sons.put("derrota", Sintetizador.derrota());

		Thread gerador = new Thread(() -> {
			float[] menu = Sintetizador.musicaMenu();
			float[] jogo = Sintetizador.musicaJogo();
			synchronized (vozes) {
				sons.put("musica_menu", menu);
				sons.put("musica_jogo", jogo);
				if (musicaAtual != null && vozMusica == null) {
					String m = musicaAtual;
					musicaAtual = null;
					tocarMusica(m);
				}
			}
		}, "gerador-musica");
		gerador.setDaemon(true);
		gerador.start();

		Thread t = new Thread(this::laco, "mixer-audio");
		t.setDaemon(true);
		rodando = true;
		t.start();
	}

	public void setVolumes(float musica, float efeitos) {
		volMusica = curva(musica);
		volEfeitos = curva(efeitos);
	}

	/** O ouvido percebe volume de forma logarítmica; isso deixa o controle mais natural. */
	private static float curva(float v) {
		return (float) Math.pow(Math.max(0, Math.min(1, v)), 1.7);
	}

	public void tocar(String nome) {
		tocar(nome, 1f, 0f);
	}

	/** @param variacao variação aleatória de tom (0.08 = ±8%) para os sons não ficarem repetitivos */
	public void tocar(String nome, float vol, float variacao) {
		float[] d = sons.get(nome);
		if (d == null || !rodando)
			return;
		// Evita o mesmo som "empilhar" dezenas de vezes no mesmo instante
		long agora = System.nanoTime();
		Long ult = ultimoToque.get(nome);
		if (ult != null && agora - ult < 25_000_000L)
			return;
		ultimoToque.put(nome, agora);
		double passo = 1 + (variacao > 0 ? (rnd.nextDouble() * 2 - 1) * variacao : 0);
		synchronized (vozes) {
			int efeitos = 0;
			for (Voz v : vozes)
				if (!v.musica)
					efeitos++;
			if (efeitos > 24)
				return;
			vozes.add(new Voz(d, vol, passo, false));
		}
	}

	public void tocarMusica(String nome) {
		synchronized (vozes) {
			if (nome != null && nome.equals(musicaAtual))
				return;
			musicaAtual = nome;
			for (Voz v : vozes)
				if (v.musica)
					v.fadeAlvo = 0f; // some suavemente
			vozMusica = null;
			if (nome == null)
				return;
			float[] d = sons.get(nome);
			if (d == null)
				return; // ainda gerando; começa quando ficar pronta
			Voz v = new Voz(d, 1f, 1, true);
			v.loop = true;
			v.fade = 0f;
			v.fadeAlvo = 1f;
			vozMusica = v;
			vozes.add(v);
		}
	}

	/** Abaixa a música (ex.: no menu de pausa). */
	public void abafarMusica(boolean abafar) {
		synchronized (vozes) {
			if (vozMusica != null)
				vozMusica.fadeAlvo = abafar ? 0.35f : 1f;
		}
	}

	public void pausarTudo(boolean p) {
		pausado = p;
	}

	private void laco() {
		boolean web = ambienteWeb();
		SourceDataLine linha = web ? null : abrirLinha();
		boolean usarJs = false;
		if (linha == null) {
			try {
				usarJs = jsAudioInit();
			} catch (UnsatisfiedLinkError | Exception e) {
				usarJs = false;
			}
			if (!usarJs) {
				System.err.println("Sem saída de áudio disponível, o jogo vai rodar sem som.");
				rodando = false;
				return;
			}
			System.err.println("Áudio OK: Web Audio API (JS bridge)");
		}

		// No browser: blocos maiores = menos chamadas nativas e menos engasgo.
		final int bloco = usarJs ? BLOCO * 4 : BLOCO;
		final int canais = usarJs ? 2
				: Math.max(1, linha.getFormat().getChannels());
		final int bytesPorAmostra = usarJs ? 2
				: Math.max(1, linha.getFormat().getSampleSizeInBits() / 8);
		final boolean little = usarJs || !linha.getFormat().isBigEndian();
		float[] mix = new float[bloco];
		byte[] saida = new byte[bloco * bytesPorAmostra * canais];
		float passoFade = 1f / (TAXA * 0.6f) * bloco; // ~0.6s de fade
		if (!usarJs)
			System.err.println("Áudio OK: " + linha.getFormat());

		// Mantém ~180–320 ms no ring do browser (evita underrun sem atrasar demais).
		final int jsAlvoMin = (int) (TAXA * 0.18f);
		final int jsAlvoMax = (int) (TAXA * 0.32f);

		while (rodando) {
			if (usarJs) {
				int buffered = 0;
				try {
					buffered = jsAudioBufferedFrames();
				} catch (UnsatisfiedLinkError | Exception e) {
					buffered = 0;
				}
				if (buffered > jsAlvoMax) {
					try {
						Thread.sleep(8);
					} catch (InterruptedException e) {
						break;
					}
					continue;
				}
			}

			java.util.Arrays.fill(mix, 0f);
			if (!pausado) {
				float vm = volMusica, ve = volEfeitos;
				synchronized (vozes) {
					for (int k = vozes.size() - 1; k >= 0; k--) {
						Voz v = vozes.get(k);
						if (v.fade < v.fadeAlvo)
							v.fade = Math.min(v.fadeAlvo, v.fade + passoFade);
						else if (v.fade > v.fadeAlvo)
							v.fade = Math.max(v.fadeAlvo, v.fade - passoFade);
						float g = v.vol * v.fade * (v.musica ? vm : ve);
						boolean acabou = false;
						for (int i = 0; i < bloco; i++) {
							int p = (int) v.pos;
							if (p >= v.dados.length - 1) {
								if (v.loop) {
									v.pos -= v.dados.length - 1;
									p = (int) v.pos;
								} else {
									acabou = true;
									break;
								}
							}
							double fr = v.pos - p;
							mix[i] += (float) (v.dados[p] * (1 - fr) + v.dados[p + 1] * fr) * g;
							v.pos += v.passo;
						}
						if (acabou || (v.musica && v.fadeAlvo == 0f && v.fade == 0f))
							vozes.remove(k);
					}
				}
			}
			for (int i = 0; i < bloco; i++) {
				float s = mix[i];
				// Limitador suave para não estourar quando muitos sons tocam juntos
				s = (float) Math.tanh(s * 1.1);
				int amostra = (int) (s * 32000);
				int base = i * bytesPorAmostra * canais;
				for (int c = 0; c < canais; c++) {
					int o = base + c * bytesPorAmostra;
					if (bytesPorAmostra >= 2) {
						if (little) {
							saida[o] = (byte) amostra;
							saida[o + 1] = (byte) (amostra >> 8);
						} else {
							saida[o] = (byte) (amostra >> 8);
							saida[o + 1] = (byte) amostra;
						}
					} else {
						saida[o] = (byte) (amostra >> 8);
					}
				}
			}
			if (usarJs) {
				jsAudioWrite(saida, saida.length);
				try {
					int buffered = jsAudioBufferedFrames();
					if (buffered < jsAlvoMin)
						continue; // enche o ring rápido no início
					Thread.sleep(2);
				} catch (UnsatisfiedLinkError | Exception e) {
					// segue
				}
			} else {
				linha.write(saida, 0, saida.length);
			}
		}
		if (linha != null) {
			linha.drain();
			linha.close();
		}
	}

	private static boolean ambienteWeb() {
		return Boolean.getBoolean("cityguardian.softRender")
				|| System.getProperty("java.vendor", "").toLowerCase().contains("leaning")
				|| System.getProperty("java.vm.name", "").toLowerCase().contains("cheerpj");
	}

	/** Tenta vários formatos/mixers (desktop). No CheerpJ usamos o bridge JS. */
	private static SourceDataLine abrirLinha() {
		boolean web = ambienteWeb();

		AudioFormat[] formatos = {
				new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, TAXA, 16, 2, 4, TAXA, false),
				new AudioFormat(TAXA, 16, 2, true, false),
				new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, 22050f, 16, 2, 4, 22050f, false),
				new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, TAXA, 16, 2, 4, TAXA, true),
				new AudioFormat(TAXA, 16, 1, true, false),
		};
		if (!web) {
			formatos = new AudioFormat[] {
					new AudioFormat(TAXA, 16, 1, true, false),
					new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, TAXA, 16, 2, 4, TAXA, false),
					new AudioFormat(TAXA, 16, 2, true, false),
			};
		}

		StringBuilder erros = new StringBuilder();
		for (AudioFormat fmt : formatos) {
			SourceDataLine linha = tentarAbrir(fmt, web, erros);
			if (linha != null)
				return linha;
		}

		// Última chance: qualquer SourceDataLine que o mixer oferecer
		try {
			for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
				Mixer mixer = AudioSystem.getMixer(mi);
				for (Line.Info li : mixer.getSourceLineInfo()) {
					if (!SourceDataLine.class.isAssignableFrom(li.getLineClass()))
						continue;
					SourceDataLine linha = null;
					try {
						linha = (SourceDataLine) mixer.getLine(li);
						linha.open();
						linha.start();
						return linha;
					} catch (Throwable e) {
						erros.append(" | mixer=").append(mi.getName()).append(": ").append(e.getMessage());
						if (linha != null) {
							try {
								linha.close();
							} catch (Throwable ignorado) {
							}
						}
					}
				}
			}
		} catch (Throwable e) {
			erros.append(" | enum: ").append(e.getMessage());
		}

		// Silencioso: no browser o fallback JS assume; no desktop o caller avisa.
		return null;
	}

	private static SourceDataLine tentarAbrir(AudioFormat fmt, boolean web, StringBuilder erros) {
		int frame = Math.max(1, fmt.getFrameSize());
		int bufferBytes = BLOCO * frame * (web ? 32 : 6);
		try {
			DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
			SourceDataLine linha;
			if (AudioSystem.isLineSupported(info))
				linha = (SourceDataLine) AudioSystem.getLine(info);
			else
				linha = AudioSystem.getSourceDataLine(fmt);
			try {
				linha.open(fmt, bufferBytes);
			} catch (Throwable e) {
				linha.open(fmt); // sem tamanho explícito
			}
			linha.start();
			return linha;
		} catch (Throwable e) {
			erros.append(" [").append(fmt).append(" -> ").append(e.getMessage()).append(']');
			return null;
		}
	}

	public void parar() {
		rodando = false;
	}

	/** Lê um WAV do jogo, converte para mono 44.1kHz e corta no tempo indicado (com fade). */
	private static float[] carregarWav(String caminho, double maxSegundos, float ganho) {
		try (InputStream bruto = Audio.class.getResourceAsStream("/recursos/" + caminho)) {
			if (bruto == null)
				return new float[0];
			AudioInputStream ais = AudioSystem.getAudioInputStream(new BufferedInputStream(bruto));
			AudioFormat f = ais.getFormat();
			AudioFormat alvo = new AudioFormat(f.getSampleRate(), 16, f.getChannels(), true, false);
			AudioInputStream conv = AudioSystem.getAudioInputStream(alvo, ais);
			byte[] b = conv.readAllBytes();
			int canais = f.getChannels();
			int quadros = b.length / (2 * canais);
			float[] mono = new float[quadros];
			for (int i = 0; i < quadros; i++) {
				float s = 0;
				for (int c = 0; c < canais; c++) {
					int idx = (i * canais + c) * 2;
					s += (short) ((b[idx] & 255) | (b[idx + 1] << 8)) / 32768f;
				}
				mono[i] = s / canais;
			}
			// Reamostra para a taxa do mixer
			double razao = f.getSampleRate() / TAXA;
			int n = (int) Math.min(quadros / razao, maxSegundos * TAXA);
			float[] r = new float[n];
			int fade = (int) (0.08 * TAXA);
			for (int i = 0; i < n; i++) {
				double p = i * razao;
				int a = (int) p;
				double fr = p - a;
				float v = (float) (mono[a] * (1 - fr) + mono[Math.min(a + 1, quadros - 1)] * fr);
				if (i > n - fade)
					v *= (n - i) / (float) fade;
				r[i] = v * ganho;
			}
			return r;
		} catch (Exception e) {
			System.err.println("Erro ao carregar " + caminho + ": " + e.getMessage());
			return new float[0];
		}
	}
}

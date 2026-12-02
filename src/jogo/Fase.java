package jogo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * A partida em si: ondas de inimigos, tiros, itens, chefe, HUD e pausa.
 */
public class Fase implements Cena {

	/** Quantos inimigos de cada tipo (comum, rápido, tanque, chefe) em cada onda. */
	private static final int[][] ONDAS = { { 10, 0, 0, 0 }, { 12, 5, 0, 0 }, { 14, 7, 3, 0 }, { 16, 10, 6, 0 },
			{ 8, 3, 1, 1 } };
	public static final int TOTAL_ONDAS = ONDAS.length;

	private enum Estado {
		ANUNCIO, LUTA, INTERVALO, VITORIA
	}

	private static Mapa mapaCache;

	final Jogo jogo;
	final Mapa mapa;
	final Mapa.Campo campoPequeno, campoGrande;
	final Jogador jogador;
	final List<Inimigo> inimigos = new ArrayList<>();
	private final List<Tiro> tiros = new ArrayList<>();
	private final List<Efeitos.Particula> particulas = new ArrayList<>();
	private final List<Efeitos.Poca> pocas = new ArrayList<>();
	private final List<Efeitos.Texto> textos = new ArrayList<>();
	private final List<Efeitos.Item> itens = new ArrayList<>();
	private final List<Inimigo> novos = new ArrayList<>();
	private final List<double[]> entradas;
	private final Random rnd = new Random();

	// Placar
	private int pontos = 0, abates = 0;
	private double tempoJogo = 0;
	private int combo = 0;
	private double comboTimer = 0;

	// Ondas
	private Estado estado = Estado.ANUNCIO;
	private int onda = 0;
	private final List<Integer> filaSpawn = new ArrayList<>();
	private double timerSpawn = 0, timerEstado = 0;
	private Inimigo chefe;
	private String banner = "", bannerSub = "";
	private double bannerTempo = 0;
	private double dicaTempo = 9;

	// Câmera e "suco"
	private double camX, camY;
	private double tremorForca = 0, tremorTempo = 0;
	private double pausaImpacto = 0;
	private double vinheta = 0;

	// Mira com mouse
	private double ultMouseX, ultMouseY, tempoSemMouse = 99;

	// Pausa
	private boolean pausado = false;
	private final Ui.Menu menuPausa;
	private boolean iniciada = false;
	private boolean saindo = false;
	private boolean comoFundo = false;

	public Fase(Jogo jogo) {
		this.jogo = jogo;
		if (mapaCache == null)
			mapaCache = new Mapa("Cenario1.scn");
		mapa = mapaCache;
		campoPequeno = mapa.novoCampo(0);
		campoGrande = mapa.novoCampo(1);
		entradas = mapa.pontosDeEntrada();
		jogador = new Jogador(560, 300);
		if (jogo.config.dificuldade == 0) {
			jogador.vidaMax = 130;
			jogador.vida = 130;
		}

		menuPausa = new Ui.Menu(jogo, 275, 230, 250, false);
		menuPausa.alturaItem = 50;
		menuPausa.acao("Continuar", this::continuar);
		menuPausa.acao("Opções", () -> jogo.trocarCenaDireto(new MenuOpcoes(jogo, this, () -> jogo.trocarCenaDireto(this))));
		menuPausa.acao("Reiniciar", () -> {
			jogo.audio.abafarMusica(false);
			jogo.trocarCena(new Fase(jogo));
		});
		menuPausa.acao("Menu principal", () -> {
			jogo.audio.abafarMusica(false);
			jogo.trocarCena(new MenuPrincipal(jogo));
		});
	}

	@Override
	public void entrar() {
		if (iniciada)
			return; // voltando do menu de opções
		iniciada = true;
		jogo.audio.tocarMusica("musica_jogo");
		iniciarOnda(1);
	}

	@Override
	public boolean mostraCursor() {
		return pausado;
	}

	@Override
	public void perdeuFoco() {
		if (!pausado && !jogador.morto && estado != Estado.VITORIA)
			pausar();
	}

	private void pausar() {
		pausado = true;
		menuPausa.selecionado = 0;
		jogo.audio.abafarMusica(true);
		jogo.audio.tocar("voltar", 0.7f, 0);
	}

	private void continuar() {
		pausado = false;
		jogo.audio.abafarMusica(false);
		jogo.entrada.limpar();
	}

	// =====================================================================
	// Ondas
	// =====================================================================

	private void iniciarOnda(int n) {
		onda = n;
		filaSpawn.clear();
		int[] q = ONDAS[n - 1];
		double mult = jogo.config.multQuantidade();
		for (int tipo = 0; tipo < 3; tipo++) {
			int qtd = q[tipo] == 0 ? 0 : Math.max(1, (int) Math.round(q[tipo] * mult));
			for (int i = 0; i < qtd; i++)
				filaSpawn.add(tipo);
		}
		Collections.shuffle(filaSpawn, rnd);
		if (q[Inimigo.CHEFE] > 0)
			filaSpawn.add(0, Inimigo.CHEFE); // o chefe chega primeiro
		estado = Estado.ANUNCIO;
		timerEstado = 2.2;
		timerSpawn = 0;
		if (n == TOTAL_ONDAS)
			mostrarBanner("ONDA FINAL", "O Rei do Lixo está chegando!");
		else
			mostrarBanner("ONDA " + n, n == 1 ? "Limpe a cidade!" : "Prepare-se!");
		jogo.audio.tocar("onda");
	}

	private void mostrarBanner(String titulo, String sub) {
		banner = titulo;
		bannerSub = sub;
		bannerTempo = 2.4;
	}

	private int maxVivos() {
		return 7 + onda * 2;
	}

	private double intervaloSpawn() {
		return Math.max(0.35, 1.0 - onda * 0.12) / (jogo.config.dificuldade == 2 ? 1.25 : 1);
	}

	private void atualizarOndas(double dt) {
		switch (estado) {
		case ANUNCIO:
			timerEstado -= dt;
			if (timerEstado <= 0)
				estado = Estado.LUTA;
			break;
		case LUTA:
			timerSpawn -= dt;
			int vivos = 0;
			for (Inimigo e : inimigos)
				if (e.vivo)
					vivos++;
			if (!filaSpawn.isEmpty() && timerSpawn <= 0 && vivos < maxVivos()) {
				int tipo = filaSpawn.remove(0);
				gerarInimigo(tipo);
				timerSpawn = tipo == Inimigo.CHEFE ? 3.0 : intervaloSpawn() * (0.7 + rnd.nextDouble() * 0.6);
			}
			if (filaSpawn.isEmpty() && vivos == 0) {
				if (onda >= TOTAL_ONDAS) {
					vencer();
				} else {
					int bonus = 500 * onda;
					pontos += bonus;
					double cura = Math.min(20, jogador.vidaMax - jogador.vida);
					jogador.vida += cura;
					mostrarBanner("ONDA " + onda + " CONCLUÍDA!", "Bônus +" + bonus + (cura > 0 ? "   •   Vida +" + (int) cura : ""));
					estado = Estado.INTERVALO;
					timerEstado = 3.2;
					jogo.audio.tocar("item");
				}
			}
			break;
		case INTERVALO:
			timerEstado -= dt;
			if (timerEstado <= 0)
				iniciarOnda(onda + 1);
			break;
		case VITORIA:
			timerEstado -= dt;
			if (timerEstado <= 0 && !saindo) {
				saindo = true;
				jogo.trocarCena(new TelaFim(jogo, true, pontos, onda, abates, tempoJogo));
			}
			break;
		}
	}

	private void vencer() {
		estado = Estado.VITORIA;
		timerEstado = 3.0;
		mostrarBanner("CIDADE SALVA!", "Você derrotou o Rei do Lixo!");
		jogo.audio.tocarMusica(null);
		jogo.audio.tocar("vitoria");
	}

	private void gerarInimigo(int tipo) {
		double[] p = null;
		boolean grande = tipo == Inimigo.CHEFE;
		for (int tentativa = 0; tentativa < 40; tentativa++) {
			double[] c = entradas.get(rnd.nextInt(entradas.size()));
			double d = Math.hypot(c[0] - jogador.x, c[1] - jogador.y);
			if (d < (grande ? 300 : 230))
				continue;
			if (grande && mapa.colide(c[0] - 22, c[1] - 16, 44, 16))
				continue;
			p = c;
			break;
		}
		if (p == null)
			p = entradas.get(rnd.nextInt(entradas.size()));
		Inimigo e = new Inimigo(tipo, p[0], p[1] + (grande ? 0 : 4), jogo.config);
		inimigos.add(e);
		if (grande) {
			chefe = e;
			jogo.audio.tocar("chefe");
			tremer(5, 1.0);
		} else {
			jogo.audio.tocar("surgir", 0.5f, 0.15f);
		}
	}

	/** Chamado pelo chefe para trazer ajudantes. */
	void invocar(int tipo, double x, double y) {
		if (mapa.colide(x - 6, y - 8, 12, 8)) {
			x = chefe != null ? chefe.x : x;
			y = chefe != null ? chefe.y : y;
		}
		int vivos = 0;
		for (Inimigo e : inimigos)
			if (e.vivo)
				vivos++;
		if (vivos > 14)
			return;
		Inimigo e = new Inimigo(tipo, x, y, jogo.config);
		e.surgindo = 0.5;
		novos.add(e);
		jogo.audio.tocar("surgir", 0.5f, 0.15f);
	}

	// =====================================================================
	// Ações usadas pelas entidades
	// =====================================================================

	void disparar(double x, double y, double ang) {
		if (mapa.solidoPonto(x, y))
			return;
		tiros.add(new Tiro(x, y, ang));
		jogo.audio.tocar("tiro", 0.5f, 0.07f);
	}

	void tremer(double forca, double tempo) {
		if (!jogo.config.tremorTela)
			return;
		if (forca >= tremorForca || tremorTempo <= 0) {
			tremorForca = forca;
			tremorTempo = tempo;
		}
	}

	void respingos(double x, double y, Color cor, int n, double vel) {
		for (int i = 0; i < n; i++) {
			double a = rnd.nextDouble() * Math.PI * 2;
			double v = vel * (0.3 + rnd.nextDouble() * 0.7);
			particulas.add(new Efeitos.Particula(x, y, Math.cos(a) * v, Math.sin(a) * v * 0.7,
					0.3 + rnd.nextDouble() * 0.4, 3 + rnd.nextDouble() * 5, cor));
		}
	}

	private void matar(Inimigo e) {
		if (!e.vivo)
			return;
		e.vivo = false;
		abates++;
		combo++;
		comboTimer = 2.2;
		double mult = 1 + Math.min(combo - 1, 8) * 0.25;
		int ganho = (int) Math.round(Inimigo.PONTOS[e.tipo] * mult);
		pontos += ganho;
		textos.add(new Efeitos.Texto(e.cx(), e.cy() - 14 * e.escala, "+" + ganho, Ui.AMARELO, Recursos.FONTE_PEQUENA));
		if (combo >= 3)
			textos.add(new Efeitos.Texto(e.cx(), e.cy() - 14 * e.escala - 18, "COMBO x" + combo, Ui.CIANO,
					Recursos.FONTE_MINI));
		respingos(e.cx(), e.cy(), Inimigo.COR[e.tipo], (int) (12 * e.escala), 170 * e.escala);
		pocas.add(new Efeitos.Poca(e.x, e.y - 3, 16 * e.escala, Inimigo.COR[e.tipo]));
		jogo.audio.tocar("morte", e.tipo == Inimigo.CHEFE ? 1f : 0.7f, 0.12f);
		tremer(e.tipo == Inimigo.CHEFE ? 10 : 2, e.tipo == Inimigo.CHEFE ? 0.8 : 0.1);

		if (e.tipo == Inimigo.CHEFE) {
			// O chefe leva os ajudantes junto
			for (Inimigo o : inimigos)
				if (o != e && o.vivo) {
					o.surgindo = 0;
					matar(o);
				}
			filaSpawn.clear();
			chefe = null;
			for (int i = 0; i < 4; i++)
				respingos(e.cx() + rnd.nextGaussian() * 25, e.cy() + rnd.nextGaussian() * 15, Inimigo.COR[e.tipo], 14, 260);
			return;
		}

		// Itens
		double r = rnd.nextDouble();
		double chanceVida = jogador.vida < jogador.vidaMax * 0.4 ? 0.14 : 0.07;
		double bonusTanque = e.tipo == Inimigo.TANQUE ? 2 : 1;
		if (r < chanceVida * bonusTanque)
			itens.add(new Efeitos.Item(Efeitos.Item.VIDA, e.x, e.y));
		else if (r < (chanceVida + 0.04) * bonusTanque)
			itens.add(new Efeitos.Item(Efeitos.Item.TRIPLO, e.x, e.y));
		else if (r < (chanceVida + 0.08) * bonusTanque)
			itens.add(new Efeitos.Item(Efeitos.Item.TURBO, e.x, e.y));
	}

	// =====================================================================
	// Atualização
	// =====================================================================

	@Override
	public void atualizar(double dt) {
		Entrada in = jogo.entrada;

		if (pausado) {
			if (in.apertouAlguma(KeyEvent.VK_ESCAPE, KeyEvent.VK_P)) {
				jogo.audio.tocar("ok");
				continuar();
				return;
			}
			menuPausa.atualizar(dt);
			return;
		}
		if (in.apertouAlguma(KeyEvent.VK_ESCAPE, KeyEvent.VK_P) && !jogador.morto && estado != Estado.VITORIA) {
			pausar();
			return;
		}

		// Mira com mouse: ativa quando o mouse mexe ou clica
		if (Math.abs(in.mouseX - ultMouseX) + Math.abs(in.mouseY - ultMouseY) > 0.5 || in.mouseSegurando(1))
			tempoSemMouse = 0;
		else
			tempoSemMouse += dt;
		ultMouseX = in.mouseX;
		ultMouseY = in.mouseY;
		boolean miraMouse = tempoSemMouse < 4;

		bannerTempo -= dt;
		dicaTempo -= dt;
		vinheta = Math.max(0, vinheta - dt * 2);
		if (tremorTempo > 0)
			tremorTempo -= dt;

		// Pequena "pausa de impacto" quando o jogador é atingido
		if (pausaImpacto > 0) {
			pausaImpacto -= dt;
			return;
		}
		// Câmera lenta quando o jogador morre ou o chefe cai
		final double dtj = jogador.morto ? dt * 0.35 : (estado == Estado.VITORIA && timerEstado > 2.2) ? dt * 0.4 : dt;

		tempoJogo += dt;
		campoPequeno.atualizar(jogador.x, jogador.y - 5);
		campoGrande.atualizar(jogador.x, jogador.y - 5);

		jogador.atualizar(this, in, dtj, miraMouse, in.mouseX + camX, in.mouseY + camY);
		atualizarOndas(dt);

		// Inimigos
		for (Inimigo e : inimigos) {
			if (!e.vivo)
				continue;
			e.atualizar(this, dtj);
			if (e.ativo() && !jogador.morto) {
				double d = Math.hypot(e.cx() - jogador.cx(), e.cy() - (jogador.y - 12));
				if (d < e.raio() * 0.75 + 10) {
					double dano = e.dano * (e.investindo() ? 1.3 : 1);
					if (jogador.levarDano(dano, e.x, e.y)) {
						jogo.audio.tocar("dano", 0.9f, 0.05f);
						tremer(8, 0.3);
						pausaImpacto = 0.06;
						vinheta = 1;
						respingos(jogador.cx(), jogador.cy(), new Color(255, 80, 80), 10, 150);
						combo = 0;
						if (jogador.morto) {
							jogo.audio.tocarMusica(null);
							jogo.audio.tocar("derrota");
						}
					}
				}
			}
		}
		inimigos.addAll(novos);
		novos.clear();
		inimigos.removeIf(e -> !e.vivo);

		// Tiros
		for (Tiro t : tiros) {
			t.vida -= dtj;
			if (t.vida <= 0) {
				t.ativo = false;
				continue;
			}
			// Sub-passos para não "atravessar" inimigos pequenos
			int passos = 3;
			for (int s = 0; s < passos && t.ativo; s++) {
				t.x += t.vx * dtj / passos;
				t.y += t.vy * dtj / passos;
				if (mapa.solidoPonto(t.x, t.y) || t.x < -20 || t.y < -20 || t.x > mapa.largura + 20
						|| t.y > mapa.altura + 20) {
					t.ativo = false;
					respingos(t.x - t.vx * 0.01, t.y - t.vy * 0.01, Ui.CIANO, 5, 90);
					break;
				}
				for (Inimigo e : inimigos) {
					if (!e.ativo())
						continue;
					double d = Math.hypot(t.x - e.cx(), t.y - e.cy());
					if (d < e.raio() + Tiro.RAIO) {
						t.ativo = false;
						e.vida -= t.dano;
						e.flash = 0.08;
						double m = Math.hypot(t.vx, t.vy);
						double peso = Inimigo.PESO[e.tipo];
						e.empX += t.vx / m * 190 * peso;
						e.empY += t.vy / m * 190 * peso;
						respingos(t.x, t.y, Ui.CIANO, 6, 120);
						jogo.audio.tocar("acerto", 0.6f, 0.15f);
						if (e.vida <= 0)
							matar(e);
						break;
					}
				}
			}
		}
		tiros.removeIf(t -> !t.ativo);

		// Itens
		for (Efeitos.Item it : itens) {
			if (!jogador.morto && Math.hypot(it.x - jogador.x, it.y - jogador.y) < 24) {
				it.vida = 0;
				pegarItem(it);
			}
		}
		itens.removeIf(it -> !it.atualizar(dtj));

		// Combo
		if (comboTimer > 0) {
			comboTimer -= dtj;
			if (comboTimer <= 0)
				combo = 0;
		}

		particulas.removeIf(p -> !p.atualizar(dtj));
		pocas.removeIf(p -> !p.atualizar(dtj));
		textos.removeIf(t -> !t.atualizar(dt));

		// Câmera segue o jogador (o mapa é só um pouquinho maior que a tela)
		camX = clamp(jogador.x - Janela.LARGURA / 2.0, 0, Math.max(0, mapa.largura - Janela.LARGURA));
		camY = clamp(jogador.y - Janela.ALTURA / 2.0, 0, Math.max(0, mapa.altura - Janela.ALTURA));

		if (jogador.morto && jogador.tempoMorto > 0.75 && !saindo) {
			saindo = true;
			jogo.trocarCena(new TelaFim(jogo, false, pontos, onda, abates, tempoJogo));
		}
	}

	private void pegarItem(Efeitos.Item it) {
		Color cor;
		switch (it.tipo) {
		case Efeitos.Item.VIDA:
			jogador.vida = Math.min(jogador.vidaMax, jogador.vida + 25);
			jogo.audio.tocar("item");
			cor = new Color(255, 110, 130);
			break;
		case Efeitos.Item.TRIPLO:
			jogador.poderTriplo = Jogador.DURACAO_PODER;
			jogo.audio.tocar("powerup");
			cor = new Color(110, 190, 255);
			break;
		default:
			jogador.poderTurbo = Jogador.DURACAO_PODER;
			jogo.audio.tocar("powerup");
			cor = new Color(255, 200, 60);
			break;
		}
		textos.add(new Efeitos.Texto(it.x, it.y - 30, Efeitos.Item.NOMES[it.tipo], cor, Recursos.FONTE_PEQUENA));
		respingos(it.x, it.y - 10, cor, 12, 140);
	}

	private static double clamp(double v, double a, double b) {
		return Math.max(a, Math.min(b, v));
	}

	// =====================================================================
	// Desenho
	// =====================================================================

	@Override
	public void desenhar(Graphics2D g) {
		AffineTransform original = g.getTransform();
		double tx = 0, ty = 0;
		if (tremorTempo > 0 && !pausado) {
			double f = tremorForca * Math.min(1, tremorTempo / 0.15);
			tx = (rnd.nextDouble() - 0.5) * 2 * f;
			ty = (rnd.nextDouble() - 0.5) * 2 * f;
		}
		g.translate(-Math.round(camX) + Math.round(tx), -Math.round(camY) + Math.round(ty));

		g.drawImage(mapa.imagem, 0, 0, null);
		for (Efeitos.Poca p : pocas)
			p.desenhar(g);

		// Ordena por Y para quem está mais embaixo ficar na frente
		List<Object> desenhaveis = new ArrayList<>(inimigos.size() + itens.size() + 1);
		desenhaveis.addAll(itens);
		desenhaveis.addAll(inimigos);
		desenhaveis.add(jogador);
		desenhaveis.sort((a, b) -> Double.compare(yDe(a), yDe(b)));
		for (Object o : desenhaveis) {
			if (o instanceof Entidade)
				((Entidade) o).desenhar(g);
			else
				((Efeitos.Item) o).desenhar(g);
		}

		for (Tiro t : tiros)
			t.desenhar(g);
		for (Efeitos.Particula p : particulas)
			p.desenhar(g);
		for (Efeitos.Texto t : textos)
			t.desenhar(g);

		g.setTransform(original);

		desenharVinheta(g);
		desenharHud(g);

		if (!pausado && !comoFundo && !jogador.morto && tempoSemMouse < 4)
			desenharMira(g, jogo.entrada.mouseX, jogo.entrada.mouseY);

		if (pausado)
			desenharPausa(g);
	}

	private static double yDe(Object o) {
		if (o instanceof Entidade)
			return ((Entidade) o).y;
		return ((Efeitos.Item) o).y - 1;
	}

	private void desenharVinheta(Graphics2D g) {
		double baixa = jogador.vida / jogador.vidaMax;
		double intensidade = vinheta;
		if (baixa < 0.3 && !jogador.morto)
			intensidade = Math.max(intensidade, 0.35 + 0.25 * Math.sin(tempoJogo * 6));
		if (intensidade <= 0.01)
			return;
		int a = (int) (170 * Math.min(1, intensidade));
		g.setPaint(new RadialGradientPaint(400, 300, 520, new float[] { 0.55f, 1f },
				new Color[] { new Color(200, 0, 0, 0), new Color(200, 0, 0, a) }));
		g.fillRect(0, 0, Janela.LARGURA, Janela.ALTURA);
	}

	private void desenharMira(Graphics2D g, double mx, double my) {
		int x = (int) mx, y = (int) my;
		g.setStroke(new BasicStroke(3f));
		g.setColor(new Color(0, 0, 0, 140));
		g.drawOval(x - 9, y - 9, 18, 18);
		g.setStroke(new BasicStroke(2f));
		g.setColor(Ui.CIANO);
		g.drawOval(x - 9, y - 9, 18, 18);
		g.drawLine(x - 14, y, x - 5, y);
		g.drawLine(x + 5, y, x + 14, y);
		g.drawLine(x, y - 14, x, y - 5);
		g.drawLine(x, y + 5, x, y + 14);
		g.fillOval(x - 1, y - 1, 3, 3);
		g.setStroke(new BasicStroke(1f));
	}

	private void desenharHud(Graphics2D g) {
		// ---- Vida
		Ui.painel(g, 10, 10, 250, 46);
		double pulso = jogador.vida < jogador.vidaMax * 0.3 ? 1 + 0.15 * Math.sin(tempoJogo * 10) : 1;
		Efeitos.coracao(g, 33, 33, 11 * pulso, new Color(240, 60, 80));
		double frac = jogador.vida / jogador.vidaMax;
		Color corVida = frac > 0.6 ? Ui.VERDE : frac > 0.3 ? Ui.AMARELO : new Color(240, 70, 70);
		Ui.barra(g, 54, 25, 140, 16, frac, corVida, new Color(50, 25, 30));
		Ui.texto(g, (int) Math.ceil(jogador.vida) + "/" + (int) jogador.vidaMax, 250, 40, Recursos.FONTE_PEQUENA,
				Color.WHITE, Ui.DIR);

		// ---- Poderes ativos
		int py = 64;
		if (jogador.poderTriplo > 0) {
			desenharPoder(g, Efeitos.Item.TRIPLO, "Jato triplo", jogador.poderTriplo, py);
			py += 30;
		}
		if (jogador.poderTurbo > 0)
			desenharPoder(g, Efeitos.Item.TURBO, "Turbo", jogador.poderTurbo, py);

		// ---- Onda e inimigos
		Ui.painel(g, 300, 10, 200, 46);
		Ui.texto(g, onda >= TOTAL_ONDAS ? "ONDA FINAL" : "ONDA " + onda + "/" + TOTAL_ONDAS, 400, 32,
				Recursos.FONTE_MEDIA, Ui.AMARELO, Ui.CENTRO);
		int restantes = filaSpawn.size();
		for (Inimigo e : inimigos)
			if (e.vivo)
				restantes++;
		Ui.texto(g, "Inimigos restantes: " + restantes, 400, 50, Recursos.FONTE_MINI, Color.WHITE, Ui.CENTRO);

		// ---- Pontos
		Ui.painel(g, 540, 10, 250, 46);
		Ui.texto(g, String.format("%,d", pontos).replace(',', '.'), 780, 36, Recursos.FONTE_GRANDE, Color.WHITE,
				Ui.DIR);
		Ui.texto(g, "PONTOS", 552, 30, Recursos.FONTE_MINI, Ui.CIANO, Ui.ESQ);
		int rec = Math.max(jogo.config.recorde, pontos);
		Ui.texto(g, "Recorde " + rec, 552, 48, Recursos.FONTE_MINI, new Color(200, 200, 200), Ui.ESQ);
		if (combo >= 2) {
			double s = 1 + 0.1 * Math.sin(tempoJogo * 12);
			double mult = 1 + Math.min(combo - 1, 8) * 0.25;
			java.awt.Font f = Recursos.FONTE_MEDIA.deriveFont((float) (20 * s));
			Ui.texto(g, "COMBO x" + String.format("%.2f", mult).replace(".00", "").replace('.', ','), 780, 82, f,
					Ui.AMARELO, Ui.DIR);
			Ui.barra(g, 660, 90, 120, 4, comboTimer / 2.2, Ui.AMARELO, new Color(40, 40, 40));
		}

		// ---- Barra do chefe
		if (chefe != null && chefe.vivo && chefe.surgindo <= 0) {
			Ui.painel(g, 150, 540, 500, 46);
			Ui.texto(g, Inimigo.NOMES[Inimigo.CHEFE].toUpperCase(), 400, 560, Recursos.FONTE_PEQUENA, new Color(255, 180, 90),
					Ui.CENTRO);
			Ui.barra(g, 165, 567, 470, 10, chefe.vida / chefe.vidaMax, new Color(220, 120, 40), new Color(50, 30, 20));
		}

		// ---- Banner de onda
		if (bannerTempo > 0) {
			double t = bannerTempo;
			double alfa = Math.min(1, Math.min(t / 0.4, (2.4 - t) / 0.25));
			alfa = Math.max(0, Math.min(1, alfa));
			int a = (int) (alfa * 255);
			g.setColor(new Color(0, 0, 0, (int) (alfa * 140)));
			g.fillRect(0, 240, Janela.LARGURA, 100);
			double desliza = (1 - Math.min(1, (2.4 - t) / 0.25)) * 60;
			Ui.textoContorno(g, banner, 400 - desliza, 290, Recursos.FONTE_TITULO, new Color(255, 214, 64, a), Ui.CENTRO);
			Ui.texto(g, bannerSub, 400 + desliza, 322, Recursos.FONTE_MEDIA, new Color(255, 255, 255, a), Ui.CENTRO);
		}

		// ---- Dica de controles no começo
		if (dicaTempo > 0 && onda == 1) {
			int a = (int) (255 * Math.min(1, dicaTempo));
			g.setColor(new Color(0, 0, 0, (int) (a * 0.6)));
			g.fillRoundRect(110, 552, 580, 34, 14, 14);
			Ui.texto(g, "WASD/Setas: andar   •   Espaço ou clique: atirar   •   Mouse: mirar   •   Esc: pausa", 400, 574,
					Recursos.FONTE_MINI, new Color(255, 255, 255, a), Ui.CENTRO);
		}
	}

	private void desenharPoder(Graphics2D g, int tipo, String nome, double tempo, int y) {
		g.setColor(new Color(12, 18, 30, 190));
		g.fillRoundRect(10, y, 170, 26, 12, 12);
		Efeitos.Item.desenharIcone(g, tipo, 25, y + 13, 0.8);
		Ui.texto(g, nome, 42, y + 18, Recursos.FONTE_MINI, Color.WHITE, Ui.ESQ);
		Ui.barra(g, 125, y + 10, 46, 6, tempo / Jogador.DURACAO_PODER,
				tipo == Efeitos.Item.TRIPLO ? new Color(60, 170, 255) : new Color(255, 190, 40), new Color(40, 40, 40));
	}

	private void desenharPausa(Graphics2D g) {
		Ui.escurecer(g, 150);
		Ui.painel(g, 250, 150, 300, 300);
		Ui.textoContorno(g, "PAUSA", 400, 205, Recursos.FONTE_TITULO, Ui.AMARELO, Ui.CENTRO);
		menuPausa.desenhar(g);
		Ui.texto(g, "Esc para voltar ao jogo", 400, 480, Recursos.FONTE_MINI, new Color(220, 220, 220), Ui.CENTRO);
	}

	/** Usado pelo menu de opções (aberto pela pausa) para desenhar o jogo ao fundo. */
	public void desenharFundo(Graphics2D g) {
		boolean p = pausado;
		pausado = false;
		comoFundo = true;
		desenhar(g);
		comoFundo = false;
		pausado = p;
	}
}

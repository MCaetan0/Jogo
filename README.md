# City Guardian
Jogo em Java — APS 3º semestre UNIP, Ciência da Computação.

O lixo das pessoas criou vida! Defenda a cidade com sua arma de água por 5 ondas
e derrote o **Rei do Lixo**.

## Como jogar
| Ação | Teclas |
|---|---|
| Andar | W A S D ou setas |
| Atirar | Espaço / J ou clique do mouse (segure para rajada) |
| Mirar | Mouse (ou na direção em que está andando) |
| Pausar | Esc ou P |
| Tela cheia | F11 ou Alt+Enter |

Inimigos: Gosma (verde), Gosma Ligeira (roxa, rápida e em zigue-zague),
Gosma Blindada (vermelha, aguenta muito) e o chefe Rei do Lixo (investe contra
você e chama ajudantes). Itens que caem: Vida, Jato triplo e Turbo.
Matar em sequência faz combo e multiplica os pontos.

## Opções
Brilho, volume geral/música/efeitos, modo de tela (janela ou tela cheia),
tamanho da janela, dificuldade, tremor de tela e mostrar FPS.
Tudo é salvo em `~/.cityguardian/config.properties` (junto com o recorde).

## Executar
- Duplo clique em `CityGuardian.jar` (precisa do Java 17 ou mais novo), ou
- `java -jar CityGuardian.jar`, ou
- No Eclipse: importe o projeto e rode `jogo.Main`.

Compilar na mão:
```
javac --release 17 -encoding UTF-8 -d bin src/jogo/*.java
cp -r src/recursos bin/
java -cp bin jogo.Main
```

## Estrutura
Java puro (Java2D + javax.sound), sem bibliotecas externas.
- `Jogo` laço principal (60 atualizações/s), troca de cenas
- `Janela` janela/tela cheia, escala 800x600 com proporção, brilho
- `Audio` / `Sintetizador` mixer próprio, música e efeitos gerados por código
- `MenuPrincipal`, `MenuOpcoes`, `TelaHistoria`, `TelaFim` telas
- `Fase` ondas, colisões, itens, HUD e pausa
- `Mapa` lê o cenário `.scn`, colisão e caminhos (os inimigos contornam prédios)
- `Jogador`, `Inimigo`, `Tiro`, `Efeitos` entidades

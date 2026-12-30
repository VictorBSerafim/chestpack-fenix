# Chestpack Fenix

[![Switch to English](https://img.shields.io/badge/English-30363d?style=for-the-badge)](README.md)
[![Português](https://img.shields.io/badge/Portugu%C3%AAs-1f6feb?style=for-the-badge)](README.pt-BR.md)

Um plugin para Paper 1.21.4 que permite carregar nas costas um baú, barril ou caixa de shulker com tudo o que tem dentro. Ele também traz versões maiores deles, do baú do fim, das trouxas e dos baús de botes, burros, mulas e lhamas. Cavalos e camelos também podem levar baú.

É a minha versão do data pack [Chestpack Backpacks](https://modrinth.com/datapack/chestpack-backpacks) 1.5, de **RedSyven**, reescrita como plugin para poder respeitar outros plugins. Não é oficial: relate problemas dela aqui, e não ao autor original.

## O que ele faz

- Bata em um baú, baú com armadilha, barril, caixa de shulker ou baú do fim com a mochila vazia para pegá-lo. Ele vai direto para a mão secundária, que são as costas. O que estava ali passa para a mão principal.
- Use a mochila cheia no chão para colocar o baú de volta, com os itens e o nome dele.
- Na mão secundária, a mochila cheia dá 5 de armadura, 0,1 de resistência a empurrão e 3% de velocidade.
- Cada jogador carrega no máximo uma mochila cheia, nas costas ou em qualquer lugar do inventário. Quem ainda tiver mais de uma, de uma versão antiga, fica lento.
- De um baú duplo, só a metade em que você bateu é levada.

## Baús, barris, caixas de shulker e baús do fim maiores

| Tamanho | Espaços | Material |
|---|---|---|
| Ferro | 36 | 8 lingotes de ferro |
| Ouro | 45 | 8 lingotes de ouro |
| Diamante | 54, como um baú duplo | 8 diamantes |

- **Na bancada:** cerque o anterior com 8 unidades do material. O de ferro começa com o bloco normal.
- **Com o bloco já no chão:** agache e use 8 unidades do material nele. Os itens continuam dentro.
- **Na mochila:** funcionam como os normais, com todos os itens.
- **Funis, carrinhos com funil e comparadores** enxergam todos os espaços, menos no baú do fim, como no jogo normal.
- **Baús com armadilha** têm os seus próprios três tamanhos e continuam dando sinal de redstone.
- Baús maiores não formam baú duplo.

**Caixas de shulker** guardam os itens quando são quebradas, melhoradas na bancada ou tingidas, nas 17 cores. Elas continuam recusando outras caixas de shulker. Ejetores não colocam as maiores.

**Baús do fim** mostram os mesmos itens em qualquer lugar, separados por jogador. O tamanho só define quantos espaços você alcança: ao abrir um de ferro, você vê os 36 primeiros dos seus 54. Os outros continuam guardados. Os maiores sempre soltam a si mesmos quando quebrados. Na mochila, o baú do fim não leva nada dentro, então perdê-lo não perde itens.

## Baús em botes e animais

São os mesmos três tamanhos, com 36, 45 e 54 espaços.

- **Botes e jangadas com baú, em todas as madeiras:** junte um bote com um baú maior, cerque um bote com baú com 8 do material, ou agache e use o material no bote. Os funis alcançam todos os espaços.
- **Burros, mulas e lhamas:** use um baú maior em um animal domado, ou agache e use 8 do material em um que já tenha baú.
  - Montado, aperte a tecla do inventário, ou agache e use o animal, para abrir o baú inteiro.
  - Com o baú aberto, clique fora da janela para ver a tela normal, só com a sela ou o tapete.
  - Em burros e mulas, o baú mostra o tamanho. Em lhamas, continua com a aparência normal.
- **Cavalos e camelos:** use um baú comum ou maior em um adulto domado, sem ninguém montado. O comum dá 15 espaços, como no burro, na mesma tela da sela. Os maiores, as melhorias e as teclas funcionam como acima.
  - Os baús ficam dos dois lados e mostram o tamanho. No camelo, os dois assentos continuam livres.
  - Como no burro, o baú só sai quando o animal morre. Ele solta o baú e tudo o que está dentro.

## Trouxas maiores

| Tamanho | Cabem |
|---|---|
| Comum | 1 pack |
| Ferro | 2 packs |
| Ouro | 3 packs |
| Diamante | 4 packs |

Cerque a anterior com 8 do material na bancada. Os itens, a cor e o nome continuam. O jogo desenha a barra como cheia depois do primeiro pack, então olhe o texto do item, que mostra o uso de verdade.

## Sem inventário infinito

- **Mochilas cheias** não entram em nenhum recipiente, trouxa ou funil. Baú sem mochila entra.
- **Trouxas maiores com itens** seguem a regra das caixas de shulker: não entram em uma caixa de shulker e impedem que o baú seja levado.
- **Caixas de shulker com itens** impedem que o baú ou barril seja levado. Tire-as primeiro; as vazias podem ficar. No inventário, você continua levando quantas caixas couberem.
- Mochilas guardadas em um recipiente antes desta regra podem ser tiradas, uma de cada vez.

## O que ele protege

- **Tesouros do mundo:** baús e barris gerados pelo mundo ficam no lugar, abertos ou não. Isso preserva o tesouro por jogador do Lootin.
- **Terrenos protegidos:** em uma região do [vane](https://github.com/oddlama/vane), o jogador precisa ter permissão de construir e de abrir baús para levar um baú.
- **Seus itens:** se outro plugin recusar a colocação, a mochila continua cheia. A mochila cheia não serve de combustível em fornalha, nem pode ser usada em receitas, animais ou ejetores.

Fora de terreno protegido, qualquer um pode levar um baú colocado por outro jogador.

## Receita

| | |
|---|---|
| Couro | Linha |
| Sela | Qualquer tábua |

## Instalação

1. Faça um backup do mundo.
2. Coloque o [`chestpack-fenix-1.6.1.jar`](dist/chestpack-fenix-1.6.1.jar) na pasta `plugins` do servidor.
3. Reinicie o servidor.

Não use junto com o data pack original. O vane e o Lootin são opcionais.

**Só funciona no Minecraft 1.21.4**, porque os blocos maiores usam partes internas do servidor. Enquanto o plugin estiver fora, não quebre nem mova um deles: o que passa dos 27 primeiros espaços fica guardado, mas se perde junto com o bloco, bote ou animal. Os espaços extras do baú do fim ficam salvos com o jogador e voltam com o plugin.

## Texturas

Ao entrar, cada jogador recebe a oferta do pacote de texturas original, vindo da página do autor no Modrinth. Quem recusar ainda joga, mas vê a mochila sem textura. O link e a opção `required` ficam em `plugins/ChestpackFenix/config.yml`.

Os blocos maiores ficam em um segundo pacote, o [Fenix Textures](https://github.com/VictorBSerafim/fenix-textures), compartilhado com meus outros plugins e também oferecido ao entrar. Quem recusar vê os normais, e nenhum baú em cavalos e camelos. A opção é `larger-chests-resource-pack`. Qualquer pacote pode ter um `id` fixo (um UUID), para outros plugins o reconhecerem.

Para oferecer também outros pacotes, como os que os data packs precisam, adicione-os em `extra-resource-packs`, no mesmo arquivo.

Os textos dentro do jogo estão em português do Brasil.

## Compilação

Você precisa do JDK 21, da pasta de um servidor Paper 1.21.4 (build 232) que já tenha sido ligado uma vez e de uma pasta com o `vane-core` e o `vane-regions` 1.17.3.

```sh
./build.sh /caminho/do/jdk-21/bin /caminho/do/servidor /caminho/dos/jars-do-vane
```

## Situação dos testes

Testado em um servidor Paper 1.21.4 separado, com vane 1.17.3, Lootin 14.0.2 e um jogador simulado.

- **Mochila:** baús de tesouro, terrenos protegidos, colocação recusada, baús duplos e uso repetido. O limite de uma mochila cheia foi testado com cliques, arrastar, teclas numéricas, funis, trouxas, itens do chão e suportes de armadura.
- **Baús, baús com armadilha, barris e caixas de shulker maiores:** fabricação, melhoria, transporte, quebra, explosão, funis e comparadores, sem perder nem duplicar itens. A recarga do mapa foi testada com baús, baús com armadilha e barris, e o reinício do servidor com baús, barris e caixas de shulker. As caixas de shulker também passaram por pistão, tingimento e lavagem.
- **Baús do fim maiores:** itens iguais entre os tamanhos, espaços escondidos, morte e reinício do servidor.
- **Botes:** os 30 botes fabricados, colocação, remo, abertura, melhoria, quebra, explosão, funis, ejetor, outra dimensão e reinício do servidor.
- **Burros, mulas, lhamas e lhamas de mercador:** colocação do baú, abertura, melhoria e morte. O reinício do servidor foi testado com um burro.
- **A aparência em burros e mulas:** o que o servidor informa ao jogo com e sem as texturas, ao colocar, melhorar, montar, sair de perto e voltar, e depois de reiniciar.
- **Cavalos e camelos:** colocação, as duas telas, melhoria, montaria, morte, sair de perto e voltar, e reinício do servidor. O lugar onde os baús aparecem foi calculado pelo código do cliente do jogo.
- **Trouxas:** todos os cliques, itens misturados, tingimento, a regra das caixas de shulker, jogar os itens no chão e reinício do servidor.
- **Itens feitos na versão 1.2.2** continuam servindo nas receitas e mantêm o conteúdo.

Ainda não testado: dois jogadores no mesmo baú do fim, bote ou animal, fabricador, pausa depois de comer e a aparência das trouxas e dos baús em burros e mulas em um jogo de verdade.

## Licença

[MIT](LICENSE), como o original. As texturas originais da mochila pertencem a RedSyven.

A pasta `resource-pack` e o zip de texturas são [GPL-3.0](resource-pack/LICENSE.txt), porque usam as texturas do mod [Iron Chests](https://github.com/progwml6/ironchest). Os créditos completos estão em [CREDITS.txt](resource-pack/CREDITS.txt).

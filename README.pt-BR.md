# Chestpack Fenix

[![Switch to English](https://img.shields.io/badge/English-30363d?style=for-the-badge)](README.md)
[![Português](https://img.shields.io/badge/Portugu%C3%AAs-1f6feb?style=for-the-badge)](README.pt-BR.md)

Um plugin para Paper 1.21.4 que permite carregar nas costas um baú ou barril com tudo o que tem dentro.

É a minha versão do data pack [Chestpack Backpacks](https://modrinth.com/datapack/chestpack-backpacks) 1.5, de **RedSyven**, reescrita como plugin para poder respeitar outros plugins. Não é oficial: relate problemas dela aqui, e não ao autor original.

## O que ele faz

- Bata em um baú, baú com armadilha ou barril com a mochila vazia para pegá-lo.
- Use a mochila cheia no chão para colocar o baú de volta, com os itens e o nome dele.
- Na mão secundária, a mochila cheia dá 5 de armadura, 0,1 de resistência a empurrão e 3% de velocidade.
- Carregar duas ou mais mochilas cheias deixa o jogador lento.
- De um baú duplo, só a metade em que você bateu é levada.

## O que ele protege

- **Tesouros do mundo:** baús e barris gerados pelo mundo ficam no lugar, abertos ou não. Isso preserva o tesouro por jogador do Lootin.
- **Terrenos protegidos:** em uma região do [vane](https://github.com/oddlama/vane), o jogador precisa ter permissão de construir e de abrir baús para levar um baú.
- **Seus itens:** se outro plugin recusar a colocação, a mochila continua cheia. A mochila cheia não serve de combustível em fornalha, nem pode ser usada em receitas, burros ou ejetores.

Fora de terreno protegido, qualquer um pode levar um baú colocado por outro jogador.

## Receita

| | |
|---|---|
| Couro | Linha |
| Sela | Qualquer tábua |

## Instalação

1. Faça um backup do mundo.
2. Coloque o [`chestpack-fenix-1.1.0.jar`](dist/chestpack-fenix-1.1.0.jar) na pasta `plugins` do servidor.
3. Reinicie o servidor.

Não use junto com o data pack original. O vane e o Lootin são opcionais.

## Texturas

Ao entrar, cada jogador recebe a oferta do pacote de texturas original, vindo da página do autor no Modrinth. Quem recusar ainda joga, mas vê a mochila sem textura. O link e a opção `required` ficam em `plugins/ChestpackFenix/config.yml`.

Para oferecer também outros pacotes, como os que os data packs precisam, adicione-os em `extra-resource-packs`, no mesmo arquivo.

Os textos dentro do jogo estão em português do Brasil.

## Compilação

Você precisa do JDK 21, da pasta `libraries` que o Paper 1.21.4 (build 232) cria na primeira vez que liga e de uma pasta com o `vane-core` e o `vane-regions` 1.17.3.

```sh
./build.sh /caminho/do/jdk-21/bin /caminho/do/servidor/libraries /caminho/dos/jars-do-vane
```

## Situação dos testes

Testado em um servidor Paper 1.21.4 separado, com vane 1.17.3, Lootin 14.0.2 e um jogador simulado: baús de tesouro, terrenos protegidos, colocação recusada, baús duplos, uso repetido, sobrecarga e fornalha. Ainda não testado: montagem na bancada, pausa depois de comer, receitas, burros, ejetores e as texturas em um jogo de verdade.

## Licença

[MIT](LICENSE), como o original. As texturas pertencem a RedSyven e não estão incluídas aqui.

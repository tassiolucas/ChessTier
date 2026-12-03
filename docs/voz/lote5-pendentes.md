# Voz da Sarah — pendentes do lote 5 (sem áudio gerado)

| id sugerido | texto | onde fala | observação |
|---|---|---|---|
| TREINO.temas.1 | Escolha um tema e vamos revisar o que você errou. | Treino livre, lista de erros por tema (#694) | hoje o balão usa `sarah.opening-lines.07` ("Vamos treinar! Errar também ensina."), do catálogo, só em texto |
| TREINO.em_dia.1 | Esse tema está em dia. Volto nele em outro dia. | toque num tema sem posição devida (#694) | hoje a linha só mostra "Em dia ✓", sem fala |
| REV.cena.custou.4 | Esse lance custou caro. A seta mostra o que era melhor. | revisão de partida, cena "custou caro" (#737) | substitui `REV.cena.custou.1` ("A seta verde…", áudio publicado, tirado do catálogo: a seta tem cor única). Entra no `pt-BR.json` junto com o MP3; até lá a cena usa `custou.2` e `.3` |

Até o MP3 entrar, as falas ficam só em texto (a Sarah nunca cai no TTS, #643).

## Nome falado das aberturas (#759, fase 1): lista final e créditos

Fonte: `tools/voice-gen/nomes_aberturas.py` (`--report DIR` regera `lista.tsv`, `lista.md`, `estimativa.md`; a pasta `/work/work/qa/lote5` não existe nas qaboxes, por isso a lista fica aqui).
**98 falas curtas `NOME.040` a `NOME.137`**, todas com `"pronto": false`, nenhuma chamada à API. Alcance conferido por lances (`OpeningNameReachByMovesTest`, AC-VOZ-07): as 98, mais as 12 longas já gravadas, são anunciadas pela sequência de lances do livro de alguma linha (inclui a Vienense `1.e4 e5 2.Nc3` = `NOME.27`); nenhuma saiu da lista nesta rodada.

| Item | Valor |
|---|---:|
| Falas | 98 |
| Caracteres do texto falado | 2.668 |
| Caracteres com a tag `[thoughtful] ` | 3.942 |
| Créditos (meia taxa do `eleven_v4` a taxa cheia com tag) | 1.334 a 3.942 |
| Meses do Creator (~110.000) | 0,012 a 0,036 |

Lista completa (id, texto):

- `NOME.040`: Essa é a Defesa Indiana.
- `NOME.041`: Essa é a Defesa Nimzowitsch.
- `NOME.042`: Essa é a Defesa Moderna.
- `NOME.043`: Essa é a Abertura do Peão do Rei.
- `NOME.044`: Essa é a Abertura Van Geet.
- `NOME.045`: Essa é a Defesa Pterodactyl.
- `NOME.046`: Essa é a Abertura Polonesa.
- `NOME.047`: Esse é o Ataque Índia do Rei.
- `NOME.048`: Essa é a Defesa Neo-Grünfeld.
- `NOME.049`: Esse é o Gambito Blackmar-Diemer Aceito.
- `NOME.050`: Essa é a Defesa Bogo-Indiana.
- `NOME.051`: Essa é a Abertura Grob.
- `NOME.052`: Essa é a Abertura Húngara.
- `NOME.053`: Esse é o Ataque Nimzo-Larsen.
- `NOME.054`: Esse é o Gambito Blackmar-Diemer.
- `NOME.055`: Esse é o Gambito Letão.
- `NOME.056`: Esse é o Gambito Vienense.
- `NOME.057`: Essa é a Defesa Antiga Indiana.
- `NOME.058`: Essa é a Defesa Rat.
- `NOME.059`: Esse é o Gambito Benko Aceito.
- `NOME.060`: Essa é a Abertura Kádas.
- `NOME.061`: Esse é o Gambito Englund.
- `NOME.062`: Esse é o Gambito Letão Aceito.
- `NOME.063`: Esse é o Gambito Blackmar-Diemer Recusado.
- `NOME.064`: Esse é o Gambito Benko.
- `NOME.065`: Essa é a Defesa Owen.
- `NOME.066`: Esse é o Ataque Richter-Veresov.
- `NOME.067`: Essa é a Abertura Ware.
- `NOME.068`: Essa é a Defesa Inglesa.
- `NOME.069`: Esse é o Gambito Englund Recusado.
- `NOME.070`: Essa é a Abertura Barnes.
- `NOME.071`: Esse é o Gambito Benko Recusado.
- `NOME.072`: Essa é a Defesa Lion.
- `NOME.073`: Esse é o Gambito Dinamarquês Aceito.
- `NOME.074`: Essa é a Abertura dos Três Cavalos.
- `NOME.075`: Essa é a Abertura Rubinstein.
- `NOME.076`: Essa é a Abertura Van't Kruijs.
- `NOME.077`: Essa é a Defesa Borg.
- `NOME.078`: Essa é a Abertura Mieses.
- `NOME.079`: Esse é o Ataque Sodium.
- `NOME.080`: Essa é a Defesa Mikenas.
- `NOME.081`: Essa é a Defesa St. George.
- `NOME.082`: Esse é o Gambito Elephant.
- `NOME.083`: Esse é o Sistema Rapport-Jobava.
- `NOME.084`: Essa é a Abertura Amar.
- `NOME.085`: Esse é o Sistema Colle.
- `NOME.086`: Essa é a Abertura Portuguesa.
- `NOME.087`: Esse é o Contragambito Blumenfeld.
- `NOME.088`: Essa é a Abertura Anderssen.
- `NOME.089`: Essa é a Abertura Clemenz.
- `NOME.090`: Essa é a Formação.
- `NOME.091`: Essa é a Defesa Zukertort.
- `NOME.092`: Esse é o Inglês Orangutan.
- `NOME.093`: Essa é a Defesa Horwitz.
- `NOME.094`: Essa é a Defesa Kangaroo.
- `NOME.095`: Essa é a Defesa Polonesa.
- `NOME.096`: Esse é o Eslavo Indiano.
- `NOME.097`: Esse é o Ataque Amazon.
- `NOME.098`: Esse é o Sistema Marienbad.
- `NOME.099`: Essa é a Pseudo Defesa Índia da Dama.
- `NOME.100`: Essa é a Defesa Mexican.
- `NOME.101`: Essa é a Defesa Carr.
- `NOME.102`: Essa é a Defesa Goldsmith.
- `NOME.103`: Essa é a Defesa Hippopotamus.
- `NOME.104`: Essa é a Defesa Ware.
- `NOME.105`: Esse é o Ataque Amsterdam.
- `NOME.106`: Essa é a Formação Creepy Crawly.
- `NOME.107`: Essa é a Abertura Global.
- `NOME.108`: Esse é o Lasker Simul Special.
- `NOME.109`: Essa é a Abertura Saragossa.
- `NOME.110`: Essa é a Abertura Valencia.
- `NOME.111`: Essa é a Defesa Australian.
- `NOME.112`: Essa é a Defesa Montevideo.
- `NOME.113`: Essa é a Defesa Zaire.
- `NOME.114`: Essa é a Defesa Robatsch.
- `NOME.115`: Essa é a Defesa Wade.
- `NOME.116`: Essa é a Abertura Basque.
- `NOME.117`: Essa é a Abertura Canard.
- `NOME.118`: Esse é o Ataque Paleface.
- `NOME.119`: Essa é a Defesa Döry.
- `NOME.120`: Esse é o Sistema Yusupov-Rubinstein.
- `NOME.121`: Essa é a Defesa East Indiana.
- `NOME.122`: Esse é o Índia da Dama Acelerado.
- `NOME.123`: Essa é a Defesa Vulture.
- `NOME.124`: Essa é a Defesa Barnes.
- `NOME.125`: Esse é o Gambito Duras.
- `NOME.126`: Essa é a Defesa Fried Fox.
- `NOME.127`: Essa é a Defesa Lemming.
- `NOME.128`: Essa é a Defesa Tcheca.
- `NOME.129`: Esse é o Ataque Bongcloud.
- `NOME.130`: Essa é a Abertura do Centro Aceita.
- `NOME.131`: Esse é o Gambito Dinamarquês.
- `NOME.132`: Esse é o Gambito Dinamarquês Recusado.
- `NOME.133`: Essa é a Defesa Gunderam.
- `NOME.134`: Essa é a Abertura Dresden.
- `NOME.135`: Esse é o Gambito Irish.
- `NOME.136`: Essa é a Defesa Semi-Eslava Aceita.
- `NOME.137`: Esse é o Contragambito Blumenfeld Aceito.

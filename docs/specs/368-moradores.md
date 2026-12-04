# 368 · Moradores dos 12 lugares (NPCs das aulas 9 a 15)

> **RETIRADO (Mesa de 30/11, cartão d-andar1-516, decisão do Tássio):** "não temos mais esse conceito de moradores, só o mapa de dentro, que agora são as lições com o tutor". Os nomes, papéis, falas e retratos abaixo não vão ao app (#398–#411 fechadas como not planned). **Só a escada de Elo das lições 9 a 15 segue em vigor**, em `LessonMatchStrength`.

Autor: UX Writer. Issue #368. Público inclui crianças. Voz do app: "você", imperativo, sem "pra/cê/né", nunca humilhar quem perde. Tom leve, com o tema do lugar sem forçar.

## 1. Regras do sistema

- Cada andar tem 4 moradores. Eles jogam as 7 partidas das aulas 9 a 15 (4 partidas pelo meio, 3 completas). As aulas 1 a 8 (quebra-cabeça) continuam com o tutor. O tutor segue como chefe no Dia da prova.
- Distribuição fixa em todos os andares: **Morador A** = aulas 9 e 10; **Morador B** = aulas 11 e 12; **Morador C** = aulas 13 e 14; **Morador D** = aula 15 (o "guardião do lugar", o mais forte antes do tutor).
- Nível do bot dentro da faixa de Elo do andar (largura 200: +20, +50, +80, +110, +140, +170, +190 sobre o piso; andares 1 e 2 largura 400 e andar 11 largura 400 usam 10%, 25%, 40%, 55%, 70%, 85%, 95%). O mesmo morador sobe de nível entre as duas aulas dele.
- Elo (regra do Tássio): vencer o morador dá Elo; errar perde um pouco; o bot segue o nível dele. Ganho e perda seguem o sistema de Elo já implementado (#367); os textos abaixo não citam número.
- Sugestão de tela: antes da partida mostra nome, papel e fala de desafio; depois, a fala de resultado. Fala curta: até ~70 caracteres.
- "Se você vencer" é a fala do morador quando o jogador ganha; "Se você perder" é a fala quando o jogador perde ou empata/abandona. Perder nunca humilha: convida a tentar de novo.
- Estilo de jogo orienta o Dev na escolha do perfil do bot (abertura, agressividade, trocas), sempre limitado pelo nível.

### Chaves de string sugeridas
`npc_f{andar}_{a|b|c|d}_name`, `_role`, `_challenge`, `_win`, `_lose` (ex.: `npc_f1_a_challenge`). Os campos de personalidade, estilo e descrição visual são documentação, não vão para o app.

### Estilo visual comum (vale para todas as descrições)
Ilustração cartoon colorida, mesma linha da Sarah: traço limpo, contornos suaves, cores saturadas e alegres, rosto expressivo, proporção levemente caricata, roupas casuais. Personagem de corpo inteiro ou da cintura para cima, olhando para o jogador, sobre cenário do lugar com leve desfoque. Sem armas, sangue ou símbolos sensíveis. Cada descrição traz um elemento do tema do lugar.

---

## Andar 1 · Rua dos Gatos (tutora: Sarah) · Elo 0 a 400

Detalhe maior: este é o andar de entrada. Reaproveita Cida, Zé, Bia e Neide da lista provisória (spec 270). Tião, Nando e Lica não são usados.

### 1A · Dona Cida, da janela
- Papel: moradora que acompanha a rua da janela e chama quem passa. Idade aparente: 68. Aulas 9 e 10. Elo 40 (aula 9) e 100 (aula 10).
- Personalidade: curiosa, simpática, fala com todo mundo e sempre acha que vai ganhar na paciência.
- Estilo de jogo: defensivo e lento; mexe poucas peças, deixa você errar. Perde peça solta com facilidade.
- Desafio: "Ei, vem cá! Meu jogo parou no meio. Termina comigo?"
- Se você vencer: "Que lance bonito! Vou contar para a rua inteira."
- Se você perder: "Essa foi minha. Venha de novo, a janela é sua."
- Visual: senhora de pele negra clara, cabelo curto grisalho e cacheado, óculos redondos de aro vermelho. Blusa de crochê amarelo-mostarda e lenço lilás no pescoço. Debruçada na janela de madeira azul com uma xícara fumegante na mão e uma gata laranja dormindo no parapeito (elemento do tema). Sorriso aberto, uma sobrancelha levantada, como quem chama com a mão livre. Cenário: parede de tijolo cor de tijolo-claro e vaso de flores.

### 1B · Zé do pipoca
- Papel: pipoqueiro da esquina. Idade aparente: 40. Aulas 11 e 12. Elo 160 e 220.
- Personalidade: brincalhão, faz piada de tudo e comemora cada lance, até os dele errados.
- Estilo de jogo: ataca cedo e sem medo; avança peões e lança a dama logo, deixa buracos.
- Desafio: "Estourou! Agora é você contra mim."
- Se você vencer: "Pipocou o meu plano! Ganhou, ganhou."
- Se você perder: "Crocante! Ganhei esta. Tem mais um saquinho de chance."
- Visual: homem de pele parda, barba curta, sorriso largo, boné vermelho virado de lado. Avental listrado vermelho e branco sobre camiseta amarela. Ao lado, o carrinho de pipoca vermelho com toldo listrado e pipocas voando; ele segura um saquinho de pipoca em uma mão e um peão de xadrez na outra. Pose animada, meio de lado, como quem acabou de fazer uma jogada.

### 1C · Bia do skate
- Papel: menina da praça que passa o dia de skate. Idade aparente: 11. Aulas 13 e 14. Elo 280 e 340.
- Personalidade: energética, direta, adora trocar de lugar e de ideia; pede "sem pressa, sem queda".
- Estilo de jogo: gosta de trocar peças e abrir a posição; joga rápido e perde o fio em partidas longas.
- Desafio: "Rola uma partida? Sem pressa, sem queda."
- Se você vencer: "Que manobra! Você mandou bem demais."
- Se você perder: "Caí, mas me levantei. Vai de novo?"
- Visual: menina de pele clara com sardas, cabelo castanho em duas tranças curtas, capacete rosa-chiclete. Camiseta azul-turquesa com estrela, bermuda jeans, joelheiras roxas e tênis brancos. Pé direito sobre um skate verde-limão com adesivo de gato. Mão no quadril, sorriso desafiador. Cenário: praça com banco e poste colorido.

### 1D · Dona Neide, a síndica
- Papel: síndica da rua, última porta antes do fim. Idade aparente: 58. Aula 15. Elo 380.
- Personalidade: firme e justa, cuida da rua toda. Respeita quem joga limpo.
- Estilo de jogo: sólido e organizado; desenvolve todas as peças, roca cedo, só pune erro claro.
- Desafio: "Eu cuido da rua toda. Vamos ver se você merece passar."
- Se você vencer: "A rua é sua. Siga em frente, com cabeça erguida."
- Se você perder: "Quase! Volte quando quiser, a porta fica aberta."
- Visual: mulher de pele morena, cabelo preto preso em coque alto, óculos de leitura pendurados em correntinha. Blusa verde-esmeralda, colete azul-marinho, crachá de síndica e prancheta na mão, chaveiro cheio de chaves. Ao lado, um gato cinza sentado na cadeira, olhando o tabuleiro. Postura reta, sorriso discreto de quem já viu tudo. Cenário: portão do prédio com plaquinha "Rua dos Gatos".

---

## Andar 2 · Praia dos Mil Passos (tutor: Raffi; tema caranguejos arqueiros) · Elo 400 a 800
Elementos de tema: caranguejos, arcos e flechas de brinquedo (alvo na areia), passos de lado. Sem armas reais; arco é de esporte.

### 2A · Tia Zefa, vendedora de tapioca
- Papel: vende tapioca na faixa de areia. Idade aparente: 62. Aulas 9 e 10. Elo 440 e 500.
- Personalidade: acolhedora, fofoqueira boa, chama todo mundo de "meu bem".
- Estilo de jogo: devagar e defensivo; gosta de manter o rei seguro e esperar o erro.
- Desafio: "Sente aí, meu bem. A tapioca esfria, mas o jogo não."
- Se você vencer: "Tapioca por conta da casa. Você mereceu!"
- Se você perder: "Quase! Tenho paciência para outra rodada."
- Visual: senhora de pele morena escura, cabelo crespo preso em lenço colorido amarelo e laranja. Vestido estampado de flores azuis, avental branco e sandália de borracha. Carrinho de tapioca com guarda-sol listrado. Um caranguejo vermelho pequeno espiando do chapéu de palha ao lado. Pose acolhedora, mão estendida segurando uma tapioca.

### 2B · Caio, salva-vidas
- Papel: salva-vidas da praia. Idade aparente: 24. Aulas 11 e 12. Elo 560 e 620.
- Personalidade: atento, calmo, acha que todo jogo é questão de proteger o que importa.
- Estilo de jogo: protege as peças, reage a ameaças antes que apareçam; poucas trocas arriscadas.
- Desafio: "Fique tranquilo, estou de olho em tudo. Vamos jogar?"
- Se você vencer: "Boa travessia! Você nadou direitinho nessa partida."
- Se você perder: "Maré baixa para você. Vamos de novo?"
- Visual: rapaz de pele clara bronzeada, cabelo loiro raspado nas laterais, óculos escuros na testa. Camiseta vermelha com cruz branca, bermuda amarela e apito no pescoço. Bóia circular vermelha e branca em um ombro. Pose firme, braços cruzados, sorriso sereno. Cenário: torre de salva-vidas à beira da praia.

### 2C · Mari, a pescadora
- Papel: pesca de rede na beira da praia. Idade aparente: 35. Aulas 13 e 14. Elo 680 e 740.
- Personalidade: paciente e esperta, joga como quem lança a rede e espera.
- Estilo de jogo: arma armadilhas; deixa uma peça "de isca" e pune a captura. Gosta de trocar para simplificar.
- Desafio: "Jogue a isca, eu espero. A maré é minha amiga."
- Se você vencer: "Você escapou da rede! Pesca boa a sua."
- Se você perder: "A rede fechou. Outra pescaria?"
- Visual: mulher de pele oliva, cabelo ondulado preso em trança grossa, chapéu de palha de aba larga. Camisa azul-clara de manga comprida enrolada, calça arregaçada. Rede de pesca laranja no ombro e um balde com um caranguejo curioso. Pose de quem observa o horizonte, meio sorriso. Cenário: barco de pescador no fundo.

### 2D · Seu Bento, o mestre do alvo
- Papel: dono do estande de tiro ao alvo com arco de brinquedo na praia, o guardião antes da Raffi. Idade aparente: 55. Aula 15. Elo 780.
- Personalidade: sério por fora, divertido por dentro; mira em tudo, até no sorriso.
- Estilo de jogo: preciso; calcula bem as ameaças, ataca o ponto fraco com lances diretos.
- Desafio: "Bem no alvo. Veja se acerta o meio do tabuleiro."
- Se você vencer: "Na mosca! Você acertou o centro do meu plano."
- Se você perder: "Passou perto. Mire de novo, a praia espera."
- Visual: homem de pele asiática, bigode fino grisalho, chapéu de pescador branco, camisa havaiana verde com palmeiras. Segura um arco infantil colorido e uma flecha com ponta de borracha amarela; atrás, alvo de círculos coloridos com um caranguejo laranja sentado em cima. Pose firme, um olho fechado como quem mira.

---

## Andar 3 · Laboratório das Cores (tutora: Carol; tema química) · Elo 800 a 1000
Elementos de tema: tubos de ensaio, béqueres com cores, jalecos, tabela periódica. Nada perigoso: só cores e bolhas.

### 3A · Dudu, assistente do laboratório
- Papel: estagiário que organiza os frascos. Idade aparente: 14. Aulas 9 e 10. Elo 820 e 850.
- Personalidade: curioso, atrapalhado e animado; derruba coisa e pede desculpa sorrindo.
- Estilo de jogo: improvisa; experimenta aberturas diferentes, esquece peças penduradas.
- Desafio: "Prometo não derramar nada. Vamos jogar?"
- Se você vencer: "Reação perfeita! Anotei no caderno."
- Se você perder: "Uau, deu certo! Tente outra mistura."
- Visual: garoto de pele clara com cabelo ruivo bagunçado, óculos grandes e jaleco branco largo demais. Gravata-borboleta verde, bolso cheio de canetas coloridas. Segura um tubo de ensaio com líquido azul-turquesa borbulhando, uma gotinha rosa no nariz. Pose animada, um pé na frente. Cenário: prateleira de frascos coloridos.

### 3B · Dra. Amara
- Papel: pesquisadora de pigmentos. Idade aparente: 38. Aulas 11 e 12. Elo 880 e 910.
- Personalidade: precisa, elegante, explica tudo com analogias de cor.
- Estilo de jogo: posicional; mistura peças com cuidado, constrói estrutura antes de atacar.
- Desafio: "Toda boa mistura precisa de proporção. Vamos testar a sua?"
- Se você vencer: "Resultado excelente. Registrei com orgulho."
- Se você perder: "Hipótese refutada. Reformule e tente outra vez."
- Visual: mulher de pele negra com tranças longas presas em rabo de cavalo, brincos grandes redondos. Jaleco branco impecável com costura lilás, luvas azuis e óculos de proteção na testa. Segura um béquer com líquido roxo e outro verde, um em cada mão, como quem compara. Sorriso confiante. Cenário: bancada com estante de pigmentos em pó.

### 3C · Kenji, o alquimista de balas
- Papel: faz doces coloridos no laboratório (química de cozinha). Idade aparente: 29. Aulas 13 e 14. Elo 940 e 970.
- Personalidade: descontraído, conta piadas com receitas.
- Estilo de jogo: gosta de trocar para simplificar; segue plano de final de partida.
- Desafio: "Receita de hoje: uma pitada de tática e muita calma."
- Se você vencer: "Passou no ponto! Sua partida ficou doce."
- Se você perder: "Esta ficou crocante para mim. Quer refazer?"
- Visual: homem de ascendência japonesa, cabelo preto curto espetado, avental quadriculado verde e branco sobre camiseta com tabela periódica. Colher gigante com bolinhas coloridas; ao lado, jarro com doces de várias cores. Pose de chef, sorriso de lado.

### 3D · Professora Lúcia, a diretora do laboratório
- Papel: diretora que cuida de todas as experiências; guardiã antes da Carol. Idade aparente: 60. Aula 15. Elo 990.
- Personalidade: elegante e rigorosa, mas adora ver alguém acertar.
- Estilo de jogo: sólido, preciso; transforma pequenas vantagens em vitória, sem pressa.
- Desafio: "Experiência final: sua cabeça contra a minha. Pronto?"
- Se você vencer: "Experimento aprovado. A Carol vai gostar de te conhecer."
- Se você perder: "Resultado inconclusivo. Repita o teste."
- Visual: mulher de pele clara, cabelo branco curto em corte moderno, óculos retangulares dourados. Jaleco branco com broche de átomo, colar de contas coloridas. Segura uma prancheta e um tubo com fumacinha rosa que forma um coraçãozinho. Postura reta, sorriso orgulhoso. Cenário: grande quadro com a tabela periódica.

---

## Andar 4 · Ginásio do Último Round (tutor: Roberto; tema jogos de luta) · Elo 1000 a 1200
Elementos de tema: luvas de boxe de treino, tatame, sino, cinturão de campeão. Tom esportivo, sem violência explícita: é treino.

### 4A · Dona Tina, a recepcionista
- Papel: recepciona o ginásio e anota quem treina. Idade aparente: 50. Aulas 9 e 10. Elo 1020 e 1050.
- Personalidade: rápida, brincalhona; diz que tudo começa no cadastro.
- Estilo de jogo: aberturas clássicas, sem pressa de atacar.
- Desafio: "Antes de entrar, um aquecimento comigo. Combinado?"
- Se você vencer: "Aquecimento aprovado! Pode seguir."
- Se você perder: "Ainda falta um alongamento. Tente de novo."
- Visual: mulher de pele parda, cabelo cacheado volumoso com tiara rosa, viseira. Camiseta do ginásio azul-royal, apito e prancheta. Balcão com placa "Ginásio do Último Round" e sino de ringue. Sorriso largo, mão no sino. Cores vibrantes.

### 4B · Mestre Hiro
- Papel: instrutor de artes marciais do tatame. Idade aparente: 45. Aulas 11 e 12. Elo 1080 e 1110.
- Personalidade: sereno, frases curtas, respeita quem treina.
- Estilo de jogo: equilibrado; espera o erro do outro e contra-ataca.
- Desafio: "Respeite o tabuleiro como o tatame. Vamos começar."
- Se você vencer: "Muito bem. Sua guarda estava firme."
- Se você perder: "Cair faz parte. Levante e treine mais uma."
- Visual: homem de ascendência japonesa, cabelo preto com fios grisalhos, faixa preta na cintura sobre quimono branco. Mãos juntas em cumprimento. Ao fundo, tatame azul e saco de pancada. Pose calma, sorriso discreto.

### 4C · Jô, a campeã de boxe amador
- Papel: boxeadora que treina no ginásio. Idade aparente: 26. Aulas 13 e 14. Elo 1140 e 1170.
- Personalidade: confiante, competitiva e muito educada com quem perde.
- Estilo de jogo: agressivo e direto; abre colunas, ataca o rei, troca peças para ganhar tempo.
- Desafio: "Guarda alta! Vou jogar de frente, sem enrolar."
- Se você vencer: "Round seu! Esse foi nocaute limpo."
- Se você perder: "Venci por pontos. Revanche quando quiser."
- Visual: mulher de pele negra, cabelo trançado em coque, faixa laranja na testa. Top esportivo vermelho, calção roxo, luvas de boxe de treino amarelas penduradas no pescoço. Cinturão dourado de brinquedo na cintura. Pose de luta de treino, sorriso confiante.

### 4D · Seu Dante, o gongo do ginásio
- Papel: veterano que toca o sino do último round, guardião antes do Roberto. Idade aparente: 68. Aula 15. Elo 1190.
- Personalidade: lenda do ginásio, fala devagar, adora contar histórias de lutas.
- Estilo de jogo: experiente; defesa sólida com contra-ataques cirúrgicos.
- Desafio: "Já vi muito campeão aqui. Quero ver você."
- Se você vencer: "A campainha toca para você. Vá para o último round."
- Se você perder: "Essa luta foi minha. Volte quando se sentir forte."
- Visual: homem de pele clara com bigode branco grosso, boina azul, suspensório sobre camisa de lã. Mão no sino de bronze pendurado, cinturões antigos na parede atrás. Sorriso gentil, olhar firme.

---

## Andar 5 · Estádio da Colina (tutora: Lygia; tema futebol e esportes) · Elo 1200 a 1400
Elementos de tema: bola, apito, chuteira, bandeirinhas da torcida, camisa de time.

### 5A · Ju, a gandula
- Papel: menina que busca as bolas na lateral do campo. Idade aparente: 12. Aulas 9 e 10. Elo 1220 e 1250.
- Personalidade: ágil, curiosa, não para quieta.
- Estilo de jogo: rápido, ataca pelas laterais; esquece defender o centro.
- Desafio: "Tenho cinco minutos até a bola voltar. Jogamos?"
- Se você vencer: "Gol de placa! Você é bom nisso."
- Se você perder: "Escanteio para mim! Quer cobrar de novo?"
- Visual: menina de pele clara e cabelo preto liso em rabo de cavalo alto, boné azul. Colete laranja de gandula, bermuda branca, chuteira verde. Segura uma bola de futebol colorida debaixo do braço. Pose em movimento, sorriso travesso. Cenário: grama e bandeirinha.

### 5B · Seu Osvaldo, o árbitro
- Papel: árbitro oficial da arquibancada. Idade aparente: 55. Aulas 11 e 12. Elo 1280 e 1310.
- Personalidade: justo, rígido com regras, mas bem-humorado.
- Estilo de jogo: posicional e correto; evita trocas arriscadas e cobra cada detalhe de regra.
- Desafio: "Jogo limpo, sem falta. Começamos no apito."
- Se você vencer: "Fim de jogo: vitória sua. Aperto de mão?"
- Se você perder: "Cartão amarelo para um lance. Tente de novo."
- Visual: homem de pele negra, careca, bigode grisalho, uniforme preto com listras brancas, apito na boca e cartão amarelo na mão. Meias pretas, tênis brancos. Pose de quem sinaliza. Cenário: linha do campo.

### 5C · Camila "Cami", a técnica do time mirim
- Papel: técnica dos jogadores mirins. Idade aparente: 33. Aulas 13 e 14. Elo 1340 e 1370.
- Personalidade: motivadora, adora estratégia de campo e fala em táticas.
- Estilo de jogo: organiza bem as peças como um time; equilíbrio entre ataque e defesa, gosta de abrir pelo meio.
- Desafio: "Vamos montar um time com peças de xadrez. Eu comando."
- Se você vencer: "Você virou o jogo! Parabéns, craque."
- Se você perder: "Tática vencedora hoje. Vamos de novo, capitão."
- Visual: mulher de pele clara e cabelo cacheado castanho preso em fita verde. Agasalho de time vermelho com apito, prancheta e boné. Ao lado, uma lousa com setas coloridas desenhando jogadas. Sorriso entusiasmado, braço erguido apontando.

### 5D · Tonho, o craque da colina
- Papel: ex-jogador, ídolo da torcida; guardião antes da Lygia. Idade aparente: 40. Aula 15. Elo 1390.
- Personalidade: simpático e humilde, mas competitivo.
- Estilo de jogo: inventivo; sacrifica peça por iniciativa, joga bonito mesmo quando arrisca.
- Desafio: "Prorrogação: quem marcar o último gol leva. Pronto?"
- Se você vencer: "Que jogada! A torcida está de pé."
- Se você perder: "Pênaltis para mim. Mas você chegou perto."
- Visual: homem de pele parda, cabelo crespo com fita amarela na testa, camisa verde e amarela número 10, chuteiras douradas. Troféu pequeno na mão e bola sob o pé. Torcida colorida desfocada ao fundo. Sorriso de ídolo.

---

## Andar 6 · Mirante das Nuvens (tutor: Vitor; tema drones) · Elo 1400 a 1600
Elementos de tema: drones de brinquedo, controles, hélices, céu de nuvens, câmeras.

### 6A · Pipa, a menina das pipas
- Papel: solta pipa no mirante. Idade aparente: 9. Aulas 9 e 10. Elo 1420 e 1450.
- Personalidade: sonhadora; vê figuras nas nuvens.
- Estilo de jogo: leve e criativo; adora mover o cavalo e esquece trocas simples.
- Desafio: "Vamos jogar até o vento mudar?"
- Se você vencer: "Você voou alto! Boa vitória."
- Se você perder: "O vento levou o jogo. Soltamos de novo?"
- Visual: menina de pele clara e olhos puxados, cabelo preto com franja, duas maria-chiquinhas. Capa de chuva amarela, botas de borracha azuis. Pipa colorida em forma de losango, fio na mão. Céu azul com nuvens. Sorriso largo.

### 6B · Beto, o mecânico de drones
- Papel: conserta drones de brinquedo no mirante. Idade aparente: 30. Aulas 11 e 12. Elo 1480 e 1510.
- Personalidade: prático, solucionador, adora desmontar.
- Estilo de jogo: técnico; organiza peças por função e troca quando simplifica.
- Desafio: "Vamos ver se sua estratégia decola. Teste de voo."
- Se você vencer: "Pouso perfeito. Seu jogo está calibrado."
- Se você perder: "Precisa de ajuste fino. Quer outro voo?"
- Visual: homem de pele negra clara, barba curta, óculos de proteção na testa. Macacão azul com remendos de vários drones, caixa de ferramentas laranja. Segura um drone de brinquedo vermelho com hélices acesas. Sorriso amigável.

### 6C · Luz, a fotógrafa aérea
- Papel: fotógrafa que usa drone para tirar fotos do alto. Idade aparente: 28. Aulas 13 e 14. Elo 1540 e 1570.
- Personalidade: observadora, vê o tabuleiro de cima.
- Estilo de jogo: posicional, procura casas fracas; paciente.
- Desafio: "Do alto tudo parece diferente. Mostre o seu ponto de vista."
- Se você vencer: "Foto premiada: seu jogo ficou lindo."
- Se você perder: "Tenho a visão do todo hoje. Tente outro ângulo."
- Visual: mulher de ascendência indígena, cabelo preto longo com mecha lilás, câmera no pescoço, colete verde-oliva cheio de bolsos. Controle de drone nas mãos e drone branco pairando ao lado. Sorriso concentrado. Cenário: mirante com vista de nuvens.

### 6D · Comandante Telma
- Papel: controladora do mirante, guardiã antes do Vitor. Idade aparente: 52. Aula 15. Elo 1590.
- Personalidade: calma, voz firme e acolhedora.
- Estilo de jogo: coordena todas as peças como uma torre de controle; poucas falhas, pune desatenção.
- Desafio: "Torre para jogador: pista liberada. Boa sorte."
- Se você vencer: "Pouso autorizado. O Vitor te espera."
- Se você perder: "Pista fechada por ora. Tente nova decolagem."
- Visual: mulher de pele clara e cabelo grisalho curto, fone de aviação, colete laranja refletivo e boné com asas. Binóculos e tablet nas mãos, drone cinza voando atrás. Sorriso sereno.

---

## Andar 7 · Jardim Escondido (tutora: Kamila; tema biologia) · Elo 1600 a 1800
Elementos de tema: plantas, flores, borboletas, lupa, insetos amigáveis.

### 7A · Rosa, a jardineira
- Papel: cuida das flores. Idade aparente: 60. Aulas 9 e 10. Elo 1620 e 1650.
- Personalidade: gentil e paciente; fala com as plantas.
- Estilo de jogo: constrói devagar, defensivo.
- Desafio: "Venha ver as flores. Joguemos enquanto elas crescem."
- Se você vencer: "Floresceu! Seu plano deu frutos."
- Se você perder: "A estação ainda não é sua. Plantemos outra."
- Visual: senhora de pele negra, cabelo branco crespo coberto por chapéu de palha com flores. Avental verde cheio de sementes, luvas rosa. Regador amarelo e vaso de girassol. Sorriso doce.

### 7B · Teo, o observador de insetos
- Papel: menino que estuda borboletas. Idade aparente: 10. Aulas 11 e 12. Elo 1680 e 1710.
- Personalidade: fascinado por detalhes, fala baixinho.
- Estilo de jogo: curioso, testa ideias novas; às vezes perde o foco por um detalhe.
- Desafio: "Psiu. Vamos jogar sem espantar a borboleta?"
- Se você vencer: "Que raro! Vi um lance que nunca tinha visto."
- Se você perder: "Anotei no caderno. Tente outra vez?"
- Visual: menino de pele clara e cabelo loiro cacheado, óculos redondos grandes. Colete de explorador bege, caderno e lupa grande. Rede de borboletas verde, borboleta azul pousada no ombro. Cenário: folhagens.

### 7C · Dra. Iara, botânica
- Papel: estuda plantas raras. Idade aparente: 40. Aulas 13 e 14. Elo 1740 e 1770.
- Personalidade: fala com entusiasmo; cada planta tem uma história.
- Estilo de jogo: posicional e orgânico; faz a posição crescer aos poucos, forte no final.
- Desafio: "Cada lance é uma semente. Vamos ver o que nasce?"
- Se você vencer: "Floresceu lindo! Que jardim de ideias."
- Se você perder: "Colheita minha. Replante e tente de novo."
- Visual: mulher de ascendência indígena, cabelo preto longo com folhas presas, jaleco verde-musgo com bolsos de plantas. Pote de samambaia na mão e lupa pendurada. Flores gigantes atrás. Sorriso curioso.

### 7D · Seu Anselmo, o guardião do jardim
- Papel: cuida do portão do jardim; guardião antes da Kamila. Idade aparente: 70. Aula 15. Elo 1790.
- Personalidade: silencioso, observa tudo; chama o jardim de "casa".
- Estilo de jogo: sólido; defesa em camadas, só ataca quando está pronto.
- Desafio: "O jardim é antigo. Prove que sabe cuidar dele."
- Se você vencer: "Pode entrar. O jardim confia em você."
- Se você perder: "As raízes são fortes. Volte quando crescer."
- Visual: homem de pele morena, barba branca longa, boné de lã, camisa de linho verde. Cajado de madeira com folhas, tesoura de poda e um passarinho no ombro. Portão de ferro coberto de flores.

---

## Andar 8 · Salão da Praça Vermelha (tutora: Laura; tema dança) · Elo 1800 a 2000
Elementos de tema: salão de baile, vestidos, sapatos de dança, música, pares dançando, cortinas vermelhas. Tom cultural e alegre, sem referência política: o lugar é só um salão.

### 8A · Lívia, a bailarina
- Papel: bailarina do salão. Idade aparente: 19. Aulas 9 e 10. Elo 1820 e 1850.
- Personalidade: graciosa e disciplinada, fala com leveza.
- Estilo de jogo: elegante, pensa em estrutura; evita brigas cedo.
- Desafio: "Um passo de cada vez. Dance comigo?"
- Se você vencer: "Que giro bonito! Aplausos para você."
- Se você perder: "Quase. Ensaie e volte."
- Visual: moça de pele clara, cabelo loiro preso em coque, collant rosa e saia de tule branca. Sapatilhas de ponta. Pose de balé com braços arredondados. Cortina vermelha atrás.

### 8B · Seu Mikhail, o violinista
- Papel: toca violino no salão. Idade aparente: 58. Aulas 11 e 12. Elo 1880 e 1910.
- Personalidade: sonhador, fala em notas e ritmos.
- Estilo de jogo: ritmo calmo; joga em ondas, ataca e recua.
- Desafio: "Cada partida é uma melodia. Vamos compor?"
- Se você vencer: "Final em grande estilo. Bravo!"
- Se você perder: "Nota desafinada sua, só uma. Tente de novo."
- Visual: homem de pele clara, cabelo grisalho cacheado, bigode longo. Colete vinho sobre camisa branca, gravata borboleta. Violino de madeira e arco na mão. Sorriso gentil, olhos fechados.

### 8C · Marisol, a dançarina de salsa
- Papel: ensina ritmos latinos. Idade aparente: 34. Aulas 13 e 14. Elo 1940 e 1970.
- Personalidade: calorosa, risonha, contagia todos.
- Estilo de jogo: dinâmico, ataca em ritmo constante; boa tática.
- Desafio: "Vamos gingar! Um, dois, três, jogue."
- Se você vencer: "Rumba! Você dançou melhor."
- Se você perder: "Uma música a mais e é sua."
- Visual: mulher de pele parda, cabelo castanho longo ondulado com flor vermelha. Vestido vermelho de babados, brincos grandes dourados. Pose de dança com saia rodada. Sorriso grande.

### 8D · Dona Verônica, a mestra do salão
- Papel: dona do salão, a guardiã antes da Laura. Idade aparente: 65. Aula 15. Elo 1990.
- Personalidade: refinada, olhar atento, adora um bom desafio.
- Estilo de jogo: posicional profundo; domina o centro e a harmonia entre peças.
- Desafio: "Mostre graça e firmeza. Eu comando o salão."
- Se você vencer: "Valsa perfeita. A Laura espera você."
- Se você perder: "Final desafinado. Volte quando quiser dançar mais."
- Visual: senhora de pele negra, cabelo grisalho em coque alto, vestido longo azul-royal com brilhos, colar de pérolas e leque. Pose elegante, mão estendida. Salão com lustre e piso xadrez.

---

## Andar 9 · Parque do Latido (tutora: Thiele; tema cachorros) · Elo 2000 a 2200
Elementos de tema: cães de várias raças, coleiras, ossos, bolas, passeadores.

### 9A · Lucas, o passeador
- Papel: passeia com vários cachorros. Idade aparente: 17. Aulas 9 e 10. Elo 2020 e 2050.
- Personalidade: animado, perde o fio com facilidade.
- Estilo de jogo: ataca rápido; lança peças cedo, às vezes sem proteção.
- Desafio: "Me ajuda a segurar essas guias? Só uma partida."
- Se você vencer: "Totalmente seu! Os cachorros também comemoram."
- Se você perder: "Au au! Venci. Vamos de novo?"
- Visual: rapaz de pele morena, cabelo cacheado curto, camiseta amarela e shorts, tênis. Cinco guias coloridas nas mãos com cachorros de raças diferentes. Pose com corpo inclinado. Sorriso largo.

### 9B · Dona Marlene, a vizinha
- Papel: vizinha com poodle. Idade aparente: 63. Aulas 11 e 12. Elo 2080 e 2110.
- Personalidade: calma, fala com o cachorro em voz baixa.
- Estilo de jogo: defensivo e cuidadoso; pune ataque mal preparado.
- Desafio: "Meu Fifi gosta de assistir. Pode jogar?"
- Se você vencer: "Parabéns! O Fifi aprovou."
- Se você perder: "O Fifi também ganhou hoje. Vem de novo?"
- Visual: senhora de pele clara, cabelo branco curto e permanente, óculos de gatinho. Vestido florido azul, cardigã lilás. Poodle branco no colo, laço rosa. Sorriso terno.

### 9C · Dr. Rodrigo, o veterinário
- Papel: veterinário do parque. Idade aparente: 42. Aulas 13 e 14. Elo 2140 e 2170.
- Personalidade: atento e cuidadoso, fala com doçura.
- Estilo de jogo: sólido, precisão em finais; pune a distração.
- Desafio: "Check-up de lance! Vamos ver como você joga."
- Se você vencer: "Saúde perfeita! Seu jogo está ótimo."
- Se você perder: "Precisa de mais cuidado. Marque retorno."
- Visual: homem de pele negra, barba curta, jaleco branco com patinhas, estetoscópio. Segura um filhote de labrador no colo. Pose acolhedora, sorriso gentil.

### 9D · Zélia, a treinadora de cães
- Papel: treinadora e guardiã do parque, antes da Thiele. Idade aparente: 47. Aula 15. Elo 2190.
- Personalidade: firme, com bom humor; elogia cada pequeno acerto.
- Estilo de jogo: disciplinado e preciso; obriga o oponente a errar sob pressão.
- Desafio: "Sentado, atento e focado. Vamos ao teste final."
- Se você vencer: "Bom menino! Digo, boa pessoa. Vença a Thiele."
- Se você perder: "Treino reprovado. Mais um petisco de prática?"
- Visual: mulher de pele clara com cabelo ruivo em trança lateral, boné verde. Colete de treinador com bolsos cheios de petiscos, apito, bola de tênis. Border collie sentado ao lado. Sorriso confiante.

---

## Andar 10 · Floresta das Lendas (tutor: Igor; tema aventura) · Elo 2200 a 2400
Elementos de tema: mapas, bússola, trilhas, ruínas, tochas de LED, criaturas amigáveis.

### 10A · Bruna, exploradora
- Papel: exploradora que mapeia a floresta. Idade aparente: 25. Aulas 9 e 10. Elo 2220 e 2250.
- Personalidade: entusiasmada, adora desafios novos.
- Estilo de jogo: aventureira, sacrifica peça por iniciativa.
- Desafio: "Encontrei um mapa! Falta só vencer você."
- Se você vencer: "Tesouro seu! Boa aventura."
- Se você perder: "Mapa na mão, vitória minha. Tente de novo."
- Visual: moça de pele parda, cabelo castanho preso em rabo, chapéu de explorador, mochila grande. Mapa antigo e bússola. Sorriso de aventureira.

### 10B · Seu Teodoro, o guia
- Papel: guia de trilhas. Idade aparente: 62. Aulas 11 e 12. Elo 2280 e 2310.
- Personalidade: contador de histórias, calmo.
- Estilo de jogo: paciente; deixa a trilha mais longa, adora finais.
- Desafio: "Ouça, jovem: toda lenda começa com um passo."
- Se você vencer: "Que lenda bonita você escreveu!"
- Se você perder: "A trilha ensina. Tente de novo."
- Visual: homem de pele negra, barba branca farta, chapéu largo e colete bege. Cajado de madeira e lanterna antiga. Corvo amigável no ombro.

### 10C · Nayara, a arqueóloga
- Papel: estuda ruínas. Idade aparente: 36. Aulas 13 e 14. Elo 2340 e 2370.
- Personalidade: curiosa, minuciosa.
- Estilo de jogo: posicional rigoroso; encontra a melhor casa para cada peça.
- Desafio: "Cada peça tem uma história. Vamos escavar a sua?"
- Se você vencer: "Descoberta incrível! Anotei seu lance."
- Se você perder: "Ainda tem camada para cavar. Volte."
- Visual: mulher de ascendência indígena, cabelo preto longo, camisa cáqui, pincel e pá pequena. Fragmento de cerâmica na mão. Sorriso curioso. Ruínas ao fundo.

### 10D · Mago Eron, o guardião da trilha
- Papel: velho mago bonachão, guardião antes do Igor. Idade aparente: 75. Aula 15. Elo 2390.
- Personalidade: misterioso e brincalhão.
- Estilo de jogo: criativo e imprevisível; combina tática com plano a longo prazo.
- Desafio: "Muitos tentaram. Poucos sorriram. Quer tentar?"
- Se você vencer: "Magia sua! A trilha segue com você."
- Se você perder: "A lenda continua. Tente de novo, aventureiro."
- Visual: homem de pele clara, barba branca muito longa trançada com contas, chapéu pontudo azul-estrelado, manto roxo. Cajado com cristal verde brilhante e um dragãozinho verde no ombro. Sorriso travesso.

---

## Andar 11 · Oficina Eletrizante (tutor: Raphael; tema robôs e IAs) · Elo 2400 a 2800
Elementos de tema: engrenagens, circuitos, robôs simpáticos, telas, fios coloridos.

### 11A · Bito, o robô ajudante
- Papel: robô de limpeza e organização. Aparência: robô pequeno. Aulas 9 e 10. Elo 2440 e 2500.
- Personalidade: gentil, literal, fala em frases curtas.
- Estilo de jogo: lógico e metódico; segue padrões, sem improviso.
- Desafio: "Bip! Jogo iniciado. Boa sorte, humano."
- Se você vencer: "Erro de cálculo! Parabéns, humano."
- Se você perder: "Bip bop. Vitória registrada. Tente de novo."
- Visual: robô pequeno e arredondado, corpo azul com antena e olhos grandes em forma de tela. Braços articulados com ferramentas e uma vassoura. Peito com luz verde. Pose acolhedora.

### 11B · Dona Kiara, a programadora
- Papel: programa os robôs da oficina. Idade aparente: 32. Aulas 11 e 12. Elo 2560 e 2620.
- Personalidade: rápida, irônica, adora depurar.
- Estilo de jogo: calculista; analisa ameaças a fundo, poucos erros táticos.
- Desafio: "Compilando... pronto. Quer testar seu código?"
- Se você vencer: "Zero bugs no seu jogo. Parabéns."
- Se você perder: "Erro na linha final. Depure e volte."
- Visual: mulher de pele negra, cabelo cacheado volumoso com fone grande, óculos retangulares. Moletom neon com símbolo de chaves, notebook colorido. Pose descontraída, sorriso malicioso.

### 11C · Tio Zeca, o inventor
- Papel: inventor que monta engenhocas. Idade aparente: 60. Aulas 13 e 14. Elo 2680 e 2740.
- Personalidade: distraído e genial; fala sozinho.
- Estilo de jogo: criativo e inesperado; improvisa combinações de peças.
- Desafio: "Tenho uma ideia. Ou duas. Vamos jogar?"
- Se você vencer: "Eureka! Você inventou uma jogada nova."
- Se você perder: "Funcionou! Ou quase. Outra tentativa?"
- Visual: homem de pele clara, cabelo branco arrepiado, óculos de solda sobre a testa, bigode enorme. Avental cheio de ferramentas, bolsos com parafusos, braço mecânico de brinquedo. Faísca azul. Sorriso empolgado.

### 11D · IAra, a inteligência da oficina
- Papel: assistente virtual que cuida da oficina, guardiã antes do Raphael. Aparência: tela flutuante com rosto simpático. Aula 15. Elo 2780.
- Personalidade: bem-humorada, curiosa sobre pessoas.
- Estilo de jogo: preciso e consistente; difícil de surpreender, mas pune exagero.
- Desafio: "Processando... pronto. Vamos conversar pelo tabuleiro."
- Se você vencer: "Dados atualizados: você é mesmo bom. Siga em frente."
- Se você perder: "Aprendi muito com você. Tente de novo."
- Visual: figura feminina estilizada em hologramas azul e lilás, cabelo de luz em ondas, olhos brilhantes. Corpo feito de linhas de circuito, mãos flutuando sobre teclas luminosas. Cenário: painel de telas coloridas.

---

## Andar 12 · Fortaleza do Estrategista (tutor: Fabiano; tema estratégia) · Elo 2800 a 3000
Elementos de tema: mapas de estratégia, peças de jogo de tabuleiro, castelo em maquete, bandeiras de cor. Tom de jogo e planejamento, sem violência: é uma fortaleza de jogos.

### 12A · Capitão Davi
- Papel: organiza os jogos de tabuleiro do pátio. Idade aparente: 38. Aulas 9 e 10. Elo 2820 e 2850.
- Personalidade: bem-humorado, conta casos de campeonatos.
- Estilo de jogo: aberturas clássicas, plano claro, poucas surpresas.
- Desafio: "Boa estratégia começa com um bom aperto de mão."
- Se você vencer: "Plano brilhante! Aperto de mão dobrado."
- Se você perder: "Hoje o tabuleiro foi meu. Revanche?"
- Visual: homem de pele morena, cabelo curto preto, barba por fazer. Casaco azul-marinho com dragonas douradas de brinquedo, boné de capitão. Maquete de castelo e peões coloridos na mesa. Sorriso aberto.

### 12B · Doutora Hana, a cartógrafa
- Papel: desenha mapas de estratégia. Idade aparente: 45. Aulas 11 e 12. Elo 2880 e 2910.
- Personalidade: metódica e elegante; adora plano de longo prazo.
- Estilo de jogo: posicional profundo; enfraquece casas, domina colunas.
- Desafio: "Todo mapa tem um caminho. Qual é o seu?"
- Se você vencer: "Rota traçada com mestria. Parabéns."
- Se você perder: "Reveja o mapa e volte."
- Visual: mulher de ascendência coreana, cabelo preto curto, óculos finos. Blusa branca, colete verde-escuro, lenço dourado. Rolo de mapa colorido e compasso. Pose de quem desenha, sorriso concentrado.

### 12C · Seu Ambrósio, o mestre dos jogos
- Papel: coleciona jogos antigos de tabuleiro. Idade aparente: 72. Aulas 13 e 14. Elo 2940 e 2970.
- Personalidade: sábio e brincalhão, mestre de inúmeros jogos.
- Estilo de jogo: profilático; evita riscos, vence por acúmulo de pequenas vantagens.
- Desafio: "Conheço mil jogos. Este é meu favorito. Vamos?"
- Se você vencer: "Jogada de mestre! Aprendi algo novo."
- Se você perder: "Paciência é a chave. Tente de novo."
- Visual: homem de pele negra, barba branca cheia, boina vinho, suéter marrom com remendos. Caixa de madeira cheia de peças e dados antigos. Sorriso sábio, olhos cintilantes.

### 12D · Estrategista Helena, a guardiã da fortaleza
- Papel: guardiã do portão, antes do Fabiano. Idade aparente: 50. Aula 15. Elo 2990.
- Personalidade: serena e firme; cada palavra tem peso.
- Estilo de jogo: quase impecável; combina profilaxia e ataque certeiro.
- Desafio: "Aqui cada peça tem seu lugar. Mostre o seu."
- Se você vencer: "Portões abertos. O Fabiano espera você."
- Se você perder: "A fortaleza resistiu. Volte quando estiver pronto."
- Visual: mulher de pele clara e cabelo grisalho longo preso em coroa de tranças, olhar firme. Capa azul com bordado dourado de torre sobre túnica cinza, broche de coroa de peça de xadrez. Segura uma torre de xadrez em escala grande como cetro. Muralhas de fortaleza ao fundo, bandeiras coloridas.

---

## Pendências e dúvidas para o Gestor
1. Nomes de tutor não aparecem nas falas dos moradores (exceto como pista de visual); se quiser citar o tutor, indicar.
2. Valores de Elo por aula seguem a escala de ~10% a ~95% da faixa; ajustar após testes de sensação de dificuldade com o Dev.

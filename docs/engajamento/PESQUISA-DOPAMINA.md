# Engajamento do ChessTier: o que a pesquisa diz e onde isso entra no jogo

Escrito em 24/12/2026, a pedido do Tássio ("faça uma pesquisa das estratégias de dopaminas e vamos aplicar no jogo todo").
Complementa a estratégia de engajamento de 19/12 (seis pilares, fases 1 a 3). Aqui fica o porquê de cada mecânica e onde ela está.

## A ideia em uma frase

Dopamina não paga o prêmio, paga a surpresa boa e a expectativa dele. O jogo prende quando o próximo passo é pequeno,
o retorno do lance é imediato, o desafio fica um pouco acima do que a pessoa já sabe, e existe um motivo honesto para voltar amanhã.

## Achados e o que cada um pede do jogo

| O que a pesquisa mostra | O que isso pede do jogo | No ChessTier |
|---|---|---|
| **Erro de previsão de recompensa.** Os neurônios de dopamina disparam quando o resultado sai melhor que o esperado e ficam na linha de base quando ele era certo (Schultz, Dayan e Montague, 1997). | Recompensa previsível cansa. Variar o tamanho e a hora da celebração, sem esconder a regra. | Estrelas que caem uma a uma e celebração só quando algo sobe (lições, fase 1). Baú de nível com item visual sorteado (#977, PR #998). Recorde da corrida (#978). |
| **Gradiente de meta.** Quanto mais perto do fim, mais esforço a pessoa põe (Kivetz, Urminsky e Zheng, 2006). | Mostrar sempre quanto falta, em passos curtos. | Tanque de Elo, pontos de progresso do treino, "Lição 7 de 15" no Início (agora do tutor do andar, AC-AUL-49). Uma linha de "o que falta para a próxima medalha" no fim do treino e "faltaram 2 para o seu recorde" na corrida. |
| **Progresso de saída.** Quem começa com parte do caminho já andada termina mais (Nunes e Drèze, 2006). | A primeira tela nunca começa do zero. | A corrida começa abaixo do Elo da pessoa: os primeiros puzzles são acertos rápidos. O combo conta desde a fase guiada do treino. |
| **Regra dos 85%.** O aprendizado é mais rápido com cerca de 15% de erro (Wilson e colegas, 2019). | Dificuldade que acompanha a pessoa. Fácil demais não ensina, difícil demais afasta. | Puzzle do dia escolhido pelo Elo (AC-TRE-29); corrida que sobe de dificuldade a cada puzzle (#978). |
| **Efeito de teste.** Tentar lembrar fixa mais que reler, e o retorno depois do erro aumenta o efeito (Roediger e Karpicke, 2006). | Jogar antes de ler. Depois do erro, mostrar a resposta. | Fase "Sozinho" e o monte de cartas do treino. Porquê em uma linha e pergunta antes do plano (#979, PR #997). Na corrida, mostrar o lance certo depois do erro. |
| **Espaçamento.** Lembrar em dias diferentes vale mais que repetir no mesmo dia. | Dar um motivo para voltar que seja o próprio aprendizado. | Revisão marcada pelo monte de cartas. Proposta: a medalha de ouro de uma linha pedir treino limpo em dois dias diferentes. |
| **Aversão à perda e ofensiva.** A sequência de dias segura a volta; baixar a meta do dia e ter um congelamento seguram mais que cobrar muito (relatos de produto do Duolingo). | Meta diária pequena, com rede de proteção. | Treino de hoje, ofensiva com congelamentos e marcos (fase 1, AC-TRE-19 a 22). |
| **Retorno redundante ("juiciness").** Som, movimento e toque juntos melhoram a experiência; exagero atrapalha a sensação de competência (Hicks e colegas, 2019; Kao, 2020). | Cada lance responde na hora, em mais de um canal, sem poluir. | Combo com tom que sobe e toque nas lições (AC-TRE-26), confete e contagem do Elo no fim; tudo respeita "Reduzir movimento" e o mudo. O combo do treino da Academia é contado e ainda não aparece na tela. |
| **Autodeterminação.** Competência, autonomia e vínculo sustentam a motivação de dentro (Ryan e Deci, 2000). | Mostrar que a pessoa ficou melhor, deixar escolher, dar um rosto ao caminho. | Histórico com aproveitamento e recorde de vitórias (AC-PAR-06), 12 tutores com fala própria e o Início que acompanha o tutor do andar (AC-AUL-49 a 51), escolha livre do que treinar na Academia. |

## O que não fazemos

- **Quase-acerto fabricado.** O "quase" de caça-níquel aumenta a vontade de continuar justamente por enganar (Clark e colegas, 2009). Aqui o "faltaram 2" é sempre o número real.
- **Punição por faltar.** A ofensiva tem congelamento; estrela e medalha nunca descem; refazer não tira nada.
- **Recompensa que vale dinheiro ou vantagem.** Itens de baú são só visuais (decisão de 19/12).
- **Lembrete sem pedido.** Notificação só com permissão (decisão de 19/12, #980).
- **XP por repetição vazia.** Refazer sem melhorar paga pouco ou nada a mais.

## Estado por fase

- **Fase 1 (na main):** Treino de hoje, ofensiva, estrelas e combo nas lições, XP e nível.
- **Fase 2 (em PRs abertos em 24/12):** baú (#977, PR #998), corrida de puzzles (#978, PR #999), Academia "jogar antes de ler" (#979, PR #997). A branch `feat/historico-engajamento-f2` tem uma segunda versão da corrida e do treino com medalhas, feita sem saber desses PRs; dela valem como proposta o ouro em dois dias diferentes, o combo visível no treino, o XP do treino da Academia e a resposta na tela depois do erro da corrida.
- **Fase 3:** lembretes locais (#980), chefe da semana e revanche (#981), compartilhar recorde e insígnia (#982).

## Como saber se funcionou

Sem telemetria no aparelho hoje, o que dá para conferir é o que o próprio perfil guarda: dias de ofensiva, treinos por dia,
partidas e aproveitamento no histórico, recorde da corrida ao longo das semanas. Se a telemetria entrar,
as três medidas que respondem à pergunta são: volta no dia seguinte, sessões por dia e treinos concluídos por sessão.

## Referências

- Schultz, W., Dayan, P., Montague, P. R. (1997). A neural substrate of prediction and reward. *Science*, 275.
- Kivetz, R., Urminsky, O., Zheng, Y. (2006). The goal-gradient hypothesis resurrected. *Journal of Marketing Research*, 43.
- Nunes, J. C., Drèze, X. (2006). The endowed progress effect. *Journal of Consumer Research*, 32.
- Wilson, R. C., Shenhav, A., Straccia, M., Cohen, J. D. (2019). The Eighty Five Percent Rule for optimal learning. *Nature Communications*, 10.
- Roediger, H. L., Karpicke, J. D. (2006). Test-enhanced learning. *Psychological Science*, 17.
- Clark, L., Lawrence, A. J., Astley-Jones, F., Gray, N. (2009). Gambling near-misses enhance motivation to gamble and recruit win-related brain circuitry. *Neuron*, 61.
- Ryan, R. M., Deci, E. L. (2000). Self-determination theory and the facilitation of intrinsic motivation, social development, and well-being. *American Psychologist*, 55.
- Hicks, K., Gerling, K., Dickinson, P., Vanden Abeele, V. (2019). Juicy game design: understanding the impact of visual embellishments on player experience. *CHI PLAY*.
- Kao, D. (2020). The effects of juiciness in an action RPG. *Entertainment Computing*, 34.
- Duolingo, blog de produto sobre a ofensiva (números de retenção relatados pela empresa, não revisados por pares).
- Chess.com (Puzzle Rush) e Lichess (Puzzle Storm): formato de corrida de puzzles com tempo, vidas e sem rating.

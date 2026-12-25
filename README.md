# CashHawk

Controle financeiro pessoal em Kotlin (Jetpack Compose, Room, MVVM). Funciona offline.

## Funções
- Início com saldo, previsto, atalhos de receitas/despesas/cartões e blocos reordenáveis
- Extrato compacto com filtro (despesas, receitas, transferências), busca e exportação CSV
- Cartões com limite, fatura por mês, gastos por dia, pagar e reabrir
- Categorias e subcategorias com ícone, cor, gráfico e totais por mês
- Quem me deve: pessoas cadastradas e despesa dividida (só a sua parte entra na categoria), com extrato por pessoa e exportação em PDF
- Contas fixas, parcelamentos, pendentes, encargos/desconto, tags, multicategorias, data e hora
- Sugestões a partir das notificações dos bancos (você confirma)
- Backup e restauração em arquivo (sem senha)

## Organização (`app/src/main/java/com/fabio/cashcontrol`)
| Pasta | Conteúdo |
|---|---|
| `domain` | Modelos, cálculos e leitura do texto das notificações (Kotlin puro) |
| `data` | Room, repositório e preferências |
| `notifications` | Serviço que recebe as notificações |
| `ui` | ViewModel, navegação, tema, componentes, formulário (`form`) e telas (`screens`) |

## Gerar o APK
No Android Studio: abra a pasta e clique em Run. No GitHub: aba **Actions**, baixe `CashHawk-apk`.

## Ativar as notificações
No app: **Mais > Ativar leitura**. Em Android 13 ou mais novo, com APK instalado por fora da loja,
pode ser preciso antes: Configurações > Apps > CashHawk > menu ⋮ > Permitir configurações restritas.

Se um banco não aparecer, depois de uma notificação dele o pacote surge em **Mais**: ligue a chave.
As próximas notificações passam a virar sugestões.

## Limitações
- Os textos variam por banco e mudam com o tempo. Ajuste `domain/NotificationParser.kt`
  e acrescente um teste em `DomainTest.kt` com a mensagem real.
- Os nomes de pacote em `domain/Banks.kt` precisam ser conferidos em um aparelho.
- O ícone do banco vem do app instalado; sem ele, aparecem a cor e as iniciais.

## Licença e créditos
O visual (cores, formas, organização das telas) é baseado no
[Ivy Wallet](https://github.com/Ivy-Apps/ivy-wallet), licença GPL-3.0, adaptado em dezembro de 2026.
Este projeto também é distribuído sob a GPL-3.0 (arquivo `LICENSE`).
Fontes Raleway e Open Sans: SIL Open Font License.

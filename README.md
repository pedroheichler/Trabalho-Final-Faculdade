# Caça-Estrelas

Jogo Android em **Java + layouts XML** (sem Kotlin, sem Jetpack Compose, sem engine de jogo).
Estrelas aparecem numa grade 4×4 e somem depressa: toque nelas para pontuar e desvie dos meteoros.
Cada partida é registrada num **WebService JSON** e aparece no **Histórico de Jogadas**, com as últimas
partidas e o Top 10.

<p>
  <img src="docs/capturas/02-inicio.png" width="200" alt="Tela inicial">
  <img src="docs/capturas/03-partida.png" width="200" alt="Partida em andamento">
  <img src="docs/capturas/04-fim-de-partida.png" width="200" alt="Fim de partida">
  <img src="docs/capturas/06-historico-top10.png" width="200" alt="Top 10">
</p>

---

## Regras do jogo

| Item | Efeito |
|---|---|
| ⭐ Estrela | +10 pontos |
| 🌟 Estrela dourada | +30 pontos |
| ⏱️ Relógio | +3 segundos (no máximo +30 s por partida) |
| ☄️ Meteoro | −15 pontos e −1 vida |

- A partida dura **45 segundos** e o jogador tem **3 vidas**.
- **Fim da partida:** o tempo acaba **ou** as vidas acabam. Como os relógios somam no máximo 30 s,
  nenhuma partida passa de 75 s.
- **Toque rápido:** tocar numa estrela em até 0,5 s depois que ela surgiu dá +5 de bônus.
- **Combo:** a cada 5 acertos seguidos o multiplicador sobe (x2, x3, até x4). Tocar num meteoro ou
  deixar uma estrela sumir zera o combo.
- **Níveis:** a cada 150 pontos o nível sobe (até o 6). Os itens surgem mais rápido, somem mais cedo
  e aparecem mais meteoros.
- **Dificuldade** (escolhida na tela inicial): Fácil, Normal ou Difícil muda a velocidade dos itens,
  quanto tempo eles ficam na tela e a chance de meteoro.

---

## Como cada requisito foi atendido

| Requisito | Onde está |
|---|---|
| **Tela inicial** com nome e identidade visual, botão de iniciar partida, botão de histórico e recorde | [`MainActivity`](app/src/main/java/br/com/cacaestrelas/ui/MainActivity.java), [`activity_main.xml`](app/src/main/res/layout/activity_main.xml). Logo animado, fundo de estrelas ([`CampoEstrelasView`](app/src/main/java/br/com/cacaestrelas/ui/CampoEstrelasView.java)), ícone próprio |
| **Pontuação em tempo real** | Placar no topo da [`JogoActivity`](app/src/main/java/br/com/cacaestrelas/ui/JogoActivity.java), atualizado a cada quadro |
| **Limite de tempo / condição de término** | 45 s com cronômetro e barra de tempo; fim também quando as 3 vidas acabam ([`MotorJogo`](app/src/main/java/br/com/cacaestrelas/jogo/MotorJogo.java)) |
| **Feedback visual** | Anel de tempo em cada item ([`AnelTempoView`](app/src/main/java/br/com/cacaestrelas/ui/AnelTempoView.java)), pontos flutuantes, brilho na casa, tremor e flash vermelho no meteoro, faixas "Nível X" / "Combo xN", corações |
| **Jogar novamente** | Botão "Jogar novamente" no diálogo de fim de partida |
| **SharedPreferences: recorde** salvo, exibido na tela inicial, atualizado ao ser superado e mantido após fechar o app | [`Preferencias`](app/src/main/java/br/com/cacaestrelas/dados/Preferencias.java) (`atualizarRecordeSeMaior`), lido em `MainActivity.onResume` |
| **AlertDialog de fim de partida** com pontuação final, "Jogar novamente" e "Voltar à tela inicial" | `JogoActivity.mostrarDialogoFim` ([`dialog_fim_partida.xml`](app/src/main/res/layout/dialog_fim_partida.xml)), com estatísticas e situação do envio ao servidor |
| **Confirmação de saída** (opcional) | Botão de pausa ou botão "voltar" do aparelho abrem um AlertDialog "Continuar / Desistir" |
| **WebService POST** ao fim da partida com apelido, data, pontuação, duração e novo recorde | [`PartidaService.registrarPartida`](app/src/main/java/br/com/cacaestrelas/rede/PartidaService.java) → `POST /api/partidas` |
| **WebService GET** das últimas partidas e das maiores pontuações | `PartidaService.listarPartidas` → `GET /api/partidas?ordem=recentes` e `?ordem=pontuacao` |
| **Sem dados fixos (mock)** | Tudo o que o histórico mostra vem do servidor ([`servidor/ServidorPartidas.java`](servidor/ServidorPartidas.java)), que grava em `servidor/dados/partidas.json` |
| **Funciona sem internet** e mantém o recorde local | O recorde é salvo antes de qualquer chamada de rede; se o POST falhar, a partida entra numa fila e é reenviada depois ([`SincronizadorPendentes`](app/src/main/java/br/com/cacaestrelas/rede/SincronizadorPendentes.java)) |
| **Histórico de Jogadas com RecyclerView**: 10 mais recentes e Top 10, com data, pontuação e jogador | [`HistoricoActivity`](app/src/main/java/br/com/cacaestrelas/ui/HistoricoActivity.java) + [`PartidaAdapter`](app/src/main/java/br/com/cacaestrelas/ui/PartidaAdapter.java), abas "Recentes" e "Top 10" |
| **Top 3 em destaque** | Borda, fundo e selo de ouro, prata e bronze ([`Destaques`](app/src/main/java/br/com/cacaestrelas/dados/Destaques.java)) |
| **Aviso de lista vazia ou de falha na consulta** | Painéis "Nenhuma partida registrada" e "Não foi possível consultar o servidor" (com o endereço usado e botão "Tentar novamente") |
| **Chamadas HTTP e JSON identificáveis** | Logcat (tag `CacaEstrelasHTTP`), tela "Chamadas HTTP" dentro do app e console do servidor. Veja [Onde ver as chamadas HTTP](#onde-ver-as-chamadas-http-e-o-json) |

### Extras (AED)

- **Áudio:** efeitos sonoros próprios (acerto, estrela dourada, relógio, meteoro, nível, contagem,
  tique nos últimos 5 s, fim e recorde) com `SoundPool`; pode ser desligado no ícone de alto-falante.
- **Animações:** contagem 3-2-1-VAI, entrada e saída dos itens, pontos flutuantes, tremor da grade,
  contagem da pontuação final, troféu balançando no recorde, entrada das linhas do histórico,
  estrelas piscando no fundo.
- **Níveis de dificuldade:** Fácil, Normal e Difícil, além dos níveis 1 a 6 dentro da partida.
- **Câmera:** toque no avatar da tela inicial para tirar uma foto de perfil
  (`ActivityResultContracts.TakePicturePreview`; a foto fica só no aparelho).
- **Vibração** ao tocar num meteoro.
- AdMob não foi incluído, para o app não depender de SDK de anúncios nem enviar dados a terceiros.

### Outras telas

<p>
  <img src="docs/capturas/01-inicio-primeira-vez.png" width="200" alt="Primeira abertura do app">
  <img src="docs/capturas/09-como-jogar.png" width="200" alt="Como jogar">
  <img src="docs/capturas/05-historico-recentes.png" width="200" alt="Histórico: recentes">
</p>

As capturas foram geradas rodando o app de verdade contra o WebService local, com partidas jogadas
automaticamente.

---

## Como rodar

### 1. Iniciar o WebService

É preciso ter Java 11 ou mais novo. O JDK que vem com o Android Studio serve.

- **Windows:** dê dois cliques em `servidor\iniciar-servidor.bat`.
  Se o comando `java` não estiver no PATH, o script usa o Java do Android Studio.
- **Linux/macOS:** `./servidor/iniciar-servidor.sh`
- **Ou direto:** `cd servidor` e depois `java ServidorPartidas.java`

O console mostra os endereços de acesso:

```
  ==============================================
   Caça-Estrelas WebService rodando na porta 8080
  ==============================================
   Neste computador:  http://localhost:8080/api/status
   No emulador:       http://10.0.2.2:8080
   No celular (Wi-Fi): http://192.168.0.15:8080
```

O servidor não tem dependências: é um único arquivo Java que usa só a biblioteca padrão
(`com.sun.net.httpserver`). As partidas ficam em `servidor/dados/partidas.json` e continuam lá
depois de reiniciar o servidor.

### 2. Abrir o app no Android Studio

1. **File → Open** e escolha a pasta `CacaEstrelas`.
2. Espere o Gradle sincronizar e rode a configuração `app` num emulador ou celular.

Requisitos: Android 8.0 (API 26) ou mais novo. O projeto compila com o SDK 36.

### 3. Apontar o app para o servidor

O endereço padrão é `http://10.0.2.2:8080`, que no **emulador** chega ao computador.
Com o emulador, não é preciso configurar nada.

Em um **celular de verdade**, há duas opções:

- **Cabo USB (mais simples):** rode `adb reverse tcp:8080 tcp:8080`. Depois, toque na engrenagem da
  tela inicial e use `http://127.0.0.1:8080`.
- **Mesma rede Wi-Fi:** toque na engrenagem e informe o IP que o servidor mostrou
  (ex.: `http://192.168.0.15:8080`). Se não conectar, libere a porta 8080 no firewall do Windows.

O botão **Testar** do diálogo faz um `GET /api/status` e mostra se a conexão funcionou.

### 4. Testes automatizados

```
./gradlew testDebugUnitTest        (Linux/macOS)
gradlew.bat testDebugUnitTest      (Windows)
```

Ou, no Android Studio, clique com o botão direito em `app/src/test` → **Run 'Tests in…'**.

São 40 testes JUnit, que rodam na JVM sem precisar de emulador:

- [`MotorJogoTest`](app/src/test/java/br/com/cacaestrelas/jogo/MotorJogoTest.java) (25 testes):
  pontuação, toque rápido, combo, meteoros, vidas, níveis, relógio, limite de bônus e fim de partida.
- [`PartidaTest`](app/src/test/java/br/com/cacaestrelas/dados/PartidaTest.java) (9 testes):
  JSON de ida e volta e medalhas do top 3.
- [`FormatadoresTest`](app/src/test/java/br/com/cacaestrelas/util/FormatadoresTest.java) (6 testes):
  datas e durações.

As regras do jogo ficam em `MotorJogo`, em Java puro, separadas da tela. Por isso dá para testá-las
sem Android.

---

## WebService

Base: `http://<servidor>:8080`. Todas as respostas são JSON em UTF-8.

| Método | Caminho | Para que serve |
|---|---|---|
| `GET` | `/api/status` | Ver se o servidor está no ar e quantas partidas tem |
| `POST` | `/api/partidas` | Registrar uma partida (chamado pelo app no fim de cada partida) |
| `GET` | `/api/partidas?ordem=recentes&limite=10` | As 10 partidas mais recentes |
| `GET` | `/api/partidas?ordem=pontuacao&limite=10` | As 10 maiores pontuações |

### POST /api/partidas

JSON que o app envia:

```json
{
  "id": "7af8301e-b1fa-45e1-9f33-6b691704bc4c",
  "jogador": "Pedro",
  "data": "2026-12-11T08:59:30-03:00",
  "pontuacao": 1805,
  "duracaoSegundos": 36,
  "novoRecorde": true,
  "dificuldade": "NORMAL",
  "acertos": 48,
  "erros": 3
}
```

Resposta `201 Created`: a mesma partida, mais o horário em que o servidor a recebeu.

```json
{
  "id": "7af8301e-b1fa-45e1-9f33-6b691704bc4c",
  "jogador": "Pedro",
  "data": "2026-12-11T08:59:30-03:00",
  "pontuacao": 1805,
  "duracaoSegundos": 36,
  "novoRecorde": true,
  "dificuldade": "NORMAL",
  "acertos": 48,
  "erros": 3,
  "registradoEm": "2026-12-11T08:59:30-03:00"
}
```

- Campos obrigatórios: `jogador` (1 a 30 caracteres), `data` (ISO 8601), `pontuacao`,
  `duracaoSegundos` (inteiros ≥ 0) e `novoRecorde` (booleano). Os outros são opcionais.
- `novoRecorde` diz se a partida bateu o recorde **do aparelho**, guardado em SharedPreferences.
- O `id` é gerado pelo app (UUID). Se a mesma partida chegar duas vezes (por exemplo, um reenvio
  depois de uma queda de conexão), o servidor responde `200 OK` com o registro existente e não
  duplica a partida.
- Dados inválidos recebem `400` com uma mensagem, por exemplo:
  `{"erro": "'pontuacao' é obrigatório e deve ser um número inteiro maior ou igual a 0"}`.
- Corpos acima de 16 KB recebem `413`, e JSON com mais de 32 níveis de aninhamento recebe `400`.
  Uma partida tem menos de 1 KB, então esses limites só barram envios abusivos.
- **Limitação conhecida:** o servidor não tem autenticação. Qualquer cliente que alcance a porta
  8080 pode registrar uma partida com a pontuação que quiser. Para um ranking público, seria
  preciso um token por jogador e uma validação da pontuação no servidor. Para aceitar só este
  computador e o emulador, rode com `--local`.

### GET /api/partidas

```json
{
  "ordem": "recentes",
  "limite": 10,
  "total": 8,
  "partidas": [
    {
      "id": "a1b2…",
      "jogador": "Pedro",
      "data": "2026-12-11T08:59:33-03:00",
      "pontuacao": 4455,
      "duracaoSegundos": 60,
      "novoRecorde": false,
      "dificuldade": "NORMAL",
      "acertos": 85,
      "erros": 1,
      "registradoEm": "2026-12-11T08:59:33-03:00"
    }
  ]
}
```

- `ordem=recentes`: da mais nova para a mais antiga, pela data da partida.
- `ordem=pontuacao`: da maior para a menor; no empate, quem fez primeiro fica na frente.
- `limite`: de 1 a 100 (padrão 10). `total` é quantas partidas o servidor guarda ao todo.

O arquivo [`servidor/exemplos.http`](servidor/exemplos.http) traz essas requisições prontas para rodar
pelo HTTP Client do Android Studio ou pela extensão REST Client do VS Code.

---

## Onde ver as chamadas HTTP e o JSON

As chamadas podem ser vistas em três lugares:

1. **Dentro do app:** no Histórico, toque no ícone `< >` da barra superior para abrir a tela
   **Chamadas HTTP**. Ela lista as últimas 40 chamadas com método, URL, código de resposta, tempo,
   JSON enviado e JSON recebido.
   <br><img src="docs/capturas/07-chamadas-http.png" width="220" alt="Tela Chamadas HTTP">
2. **Logcat do Android Studio:** filtre pela tag `CacaEstrelasHTTP`.
   ```
   --> POST http://10.0.2.2:8080/api/partidas
   { "id": "…", "jogador": "Pedro", "pontuacao": 1805, … }
   <-- 201 POST http://10.0.2.2:8080/api/partidas (12 ms)
   { "id": "…", …, "registradoEm": "2026-12-11T08:59:30-03:00" }
   ```
3. **Console do servidor:** cada requisição aparece com o corpo recebido e a resposta.
   ```
   [08:59:30] <- POST /api/partidas
      {"id":"7af8301e-…","jogador":"Pedro","pontuacao":1805,…}
   [08:59:30] -> 201  {"id":"7af8301e-…",…,"registradoEm":"2026-12-11T08:59:30-03:00"}
   ```

No código, o HTTP fica todo em [`ClienteHttp`](app/src/main/java/br/com/cacaestrelas/rede/ClienteHttp.java)
(`HttpURLConnection`, rodando em segundo plano com `ExecutorService`). O JSON é montado e lido em
[`Partida`](app/src/main/java/br/com/cacaestrelas/dados/Partida.java) com `org.json`, e os endpoints
ficam em [`PartidaService`](app/src/main/java/br/com/cacaestrelas/rede/PartidaService.java).

---

## Sem internet

- O recorde é salvo em SharedPreferences **antes** de qualquer chamada de rede, então funciona sem
  servidor.
- Se o POST falhar por falta de conexão ou erro do servidor (5xx), a partida vai para uma fila,
  também em SharedPreferences. O diálogo de fim de partida avisa que ela será enviada depois.
- A fila é reenviada automaticamente ao abrir a tela inicial ou o histórico, e a tela inicial mostra
  quantas partidas ainda aguardam envio.
- Se o servidor recusar uma partida (erro 4xx), ela sai da fila, porque reenviar não resolveria.
- A tela inicial mostra a situação do servidor: online ou offline.

<img src="docs/capturas/08-historico-sem-servidor.png" width="220" alt="Histórico sem servidor">

### Dados salvos em SharedPreferences (`caca_estrelas_prefs`)

| Chave | Conteúdo |
|---|---|
| `recorde` | Maior pontuação feita no aparelho |
| `recorde_data` | Data e hora do recorde |
| `apelido` | Apelido do jogador |
| `dificuldade` | Última dificuldade escolhida |
| `som_ativo` | Som ligado ou desligado |
| `url_servidor` | Endereço do WebService |
| `partidas_pendentes` | Fila (array JSON) de partidas ainda não enviadas |

---

## Organização do código

```
app/src/main/java/br/com/cacaestrelas/
├── jogo/    regras do jogo em Java puro (MotorJogo, Dificuldade, TipoItem, ResultadoPartida…)
├── dados/   Partida (modelo + JSON), Preferencias (SharedPreferences), Destaques (top 3)
├── rede/    ClienteHttp, PartidaService (endpoints), fila de pendentes, monitor de chamadas
├── ui/      Activities, adapter do RecyclerView e as Views desenhadas à mão
└── util/    sons, vibração, formatação de datas, JSON legível
servidor/    WebService (ServidorPartidas.java), scripts de início e exemplos.http
ferramentas/ scripts Python que geraram os sons e os vetores do jogo
docs/        capturas de tela
```

- O Gradle usa a sintaxe Groovy (`build.gradle`), então não há nenhum arquivo Kotlin no projeto.
- Dependências: só bibliotecas AndroidX (appcompat, activity, constraintlayout, recyclerview,
  swiperefreshlayout) e Material Components.
- Os sons e as ilustrações (estrela, meteoro, relógio, ícone do app) foram criados para o projeto
  pelos scripts em `ferramentas/` (`python ferramentas/gerar_sons.py app/src/main/res/raw` e
  `python ferramentas/gerar_vetores.py app/src/main/res`). Os ícones de interface seguem o desenho
  dos Material Icons (licença Apache 2.0).

---

## Roteiro para a demonstração

1. Inicie o servidor e mostre o console.
2. Abra o app. A tela inicial mostra recorde 0, servidor online e o pedido de apelido.
3. Defina o apelido e, se quiser, tire a foto de perfil. Escolha a dificuldade e toque em **Jogar**.
4. Jogue: mostre o placar, o cronômetro, o combo, o relógio (+3 s) e um meteoro (−1 vida).
5. Mostre o diálogo de fim de partida ("Novo recorde!" e "Partida registrada no servidor") e o POST no
   console do servidor.
6. Toque em **Tela inicial** para ver o recorde atualizado.
7. Abra o **Histórico de Jogadas**: abas Recentes e Top 10, com medalhas no top 3.
8. Toque em `< >` para abrir **Chamadas HTTP** com o JSON enviado e recebido. Mostre também o Logcat
   com o filtro `CacaEstrelasHTTP`.
9. Feche e reabra o app para mostrar que o recorde continua lá (SharedPreferences).
10. Desligue o servidor:
    - O histórico mostra o aviso de falha.
    - Uma nova partida fica pendente.
    - O jogo e o recorde continuam funcionando.
    - Religue o servidor e volte à tela inicial: a partida pendente é enviada.

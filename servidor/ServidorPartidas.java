import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * WebService do Caça-Estrelas: registra e consulta partidas trocando JSON.
 *
 * <p>Feito só com a biblioteca padrão do Java (nenhuma dependência), para rodar com um comando:</p>
 * <pre>
 *   java ServidorPartidas.java              (porta 8080, aceita conexões da rede local)
 *   java ServidorPartidas.java 9090         (outra porta)
 *   java ServidorPartidas.java --local      (só aceita conexões deste computador e do emulador)
 * </pre>
 *
 * <p>Endpoints:</p>
 * <pre>
 *   GET  /api/status                                  situação do servidor
 *   POST /api/partidas                                registra uma partida (JSON no corpo)
 *   GET  /api/partidas?ordem=recentes&amp;limite=10   últimas partidas
 *   GET  /api/partidas?ordem=pontuacao&amp;limite=10  maiores pontuações
 * </pre>
 *
 * <p>As partidas ficam salvas em {@code dados/partidas.json}, então sobrevivem a reinícios do servidor.</p>
 */
public class ServidorPartidas {

    private static final Path ARQUIVO_DADOS = Paths.get("dados", "partidas.json");
    private static final int LIMITE_PADRAO = 10;
    private static final int LIMITE_MAXIMO = 100;
    /** Uma partida em JSON tem menos de 1 KB; corpos acima disso são recusados com 413. */
    private static final int TAMANHO_MAXIMO_CORPO = 16 * 1024;
    private static final List<String> DIFICULDADES = List.of("FACIL", "NORMAL", "DIFICIL");
    private static final DateTimeFormatter HORA_LOG = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Todas as partidas registradas (acesso sempre sincronizado em {@code partidas}). */
    private static final List<Map<String, Object>> partidas = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        int porta = 8080;
        String endereco = "0.0.0.0";
        for (String arg : args) {
            if (arg.equals("--local")) {
                endereco = "127.0.0.1";
            } else {
                porta = Integer.parseInt(arg);
            }
        }

        carregar();
        HttpServer servidor = HttpServer.create(new InetSocketAddress(endereco, porta), 0);
        servidor.createContext("/", ServidorPartidas::atender);
        servidor.setExecutor(Executors.newFixedThreadPool(4));
        servidor.start();
        mostrarBoasVindas(porta, endereco);
    }

    // ================================================================== roteamento

    private static void atender(HttpExchange troca) throws IOException {
        String metodo = troca.getRequestMethod();
        URI uri = troca.getRequestURI();
        String caminho = uri.getPath().replaceAll("/+$", "");
        String corpo = lerCorpo(troca.getRequestBody());
        if (corpo == null) {
            log("<- " + metodo + " " + uri + "  (corpo acima de " + TAMANHO_MAXIMO_CORPO / 1024 + " KB, recusado)");
            responderErro(troca, 413, "O corpo da requisição passa do limite de " + TAMANHO_MAXIMO_CORPO / 1024 + " KB");
            return;
        }
        log("<- " + metodo + " " + uri + (corpo.isEmpty() ? "" : "\n   " + paraLog(corpo)));

        try {
            if (caminho.isEmpty() || caminho.equals("/api")) {
                responder(troca, 200, indice());
            } else if (caminho.equals("/api/status")) {
                if (!metodo.equals("GET")) {
                    responderErro(troca, 405, "Use GET em /api/status");
                } else {
                    responder(troca, 200, status());
                }
            } else if (caminho.equals("/api/partidas")) {
                if (metodo.equals("GET")) {
                    listar(troca, uri.getRawQuery());
                } else if (metodo.equals("POST")) {
                    registrar(troca, corpo);
                } else {
                    responderErro(troca, 405, "Use GET ou POST em /api/partidas");
                }
            } else {
                responderErro(troca, 404, "Rota não encontrada: " + caminho);
            }
        } catch (RuntimeException e) {
            e.printStackTrace();
            responderErro(troca, 500, "Erro interno: " + e.getMessage());
        }
    }

    private static Map<String, Object> indice() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("servico", "Caça-Estrelas WebService");
        info.put("endpoints", List.of(
                "GET  /api/status",
                "POST /api/partidas",
                "GET  /api/partidas?ordem=recentes&limite=10",
                "GET  /api/partidas?ordem=pontuacao&limite=10"));
        return info;
    }

    private static Map<String, Object> status() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("status", "online");
        info.put("servico", "Caça-Estrelas WebService");
        synchronized (partidas) {
            info.put("totalPartidas", partidas.size());
        }
        info.put("horario", agoraIso());
        return info;
    }

    // ================================================================== POST /api/partidas

    private static void registrar(HttpExchange troca, String corpo) throws IOException {
        Object lido;
        try {
            lido = Json.ler(corpo);
        } catch (IllegalArgumentException e) {
            responderErro(troca, 400, "JSON inválido: " + e.getMessage());
            return;
        }
        if (!(lido instanceof Map)) {
            responderErro(troca, 400, "O corpo deve ser um objeto JSON");
            return;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> dados = (Map<String, Object>) lido;

        Map<String, Object> partida;
        try {
            partida = validar(dados);
        } catch (IllegalArgumentException e) {
            responderErro(troca, 400, e.getMessage());
            return;
        }

        synchronized (partidas) {
            // Reenvio da mesma partida (mesmo id): devolve a já registrada, sem duplicar.
            for (Map<String, Object> existente : partidas) {
                if (existente.get("id").equals(partida.get("id"))) {
                    responder(troca, 200, existente);
                    return;
                }
            }
            partidas.add(partida);
            salvar();
        }
        responder(troca, 201, partida);
    }

    /** Confere os campos e devolve a partida "limpa", na ordem padrão dos campos. */
    private static Map<String, Object> validar(Map<String, Object> dados) {
        String jogador = texto(dados, "jogador", true);
        if (jogador.isEmpty() || jogador.length() > 30) {
            throw new IllegalArgumentException("'jogador' deve ter de 1 a 30 caracteres");
        }
        String data = texto(dados, "data", false);
        if (data.isEmpty()) {
            data = agoraIso();
        } else {
            try {
                OffsetDateTime.parse(data);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("'data' deve estar em ISO-8601, ex.: 2026-12-11T14:30:00-03:00");
            }
        }
        long pontuacao = inteiro(dados, "pontuacao", true);
        long duracao = inteiro(dados, "duracaoSegundos", true);
        Object novoRecorde = dados.get("novoRecorde");
        if (!(novoRecorde instanceof Boolean)) {
            throw new IllegalArgumentException("'novoRecorde' é obrigatório e deve ser true ou false");
        }
        String dificuldade = texto(dados, "dificuldade", false).toUpperCase();
        if (dificuldade.isEmpty()) {
            dificuldade = "NORMAL";
        } else if (!DIFICULDADES.contains(dificuldade)) {
            throw new IllegalArgumentException("'dificuldade' deve ser FACIL, NORMAL ou DIFICIL");
        }
        String id = texto(dados, "id", false);
        if (id.isEmpty() || id.length() > 64) {
            id = UUID.randomUUID().toString();
        }

        Map<String, Object> partida = new LinkedHashMap<>();
        partida.put("id", id);
        partida.put("jogador", jogador);
        partida.put("data", data);
        partida.put("pontuacao", pontuacao);
        partida.put("duracaoSegundos", duracao);
        partida.put("novoRecorde", novoRecorde);
        partida.put("dificuldade", dificuldade);
        partida.put("acertos", dados.containsKey("acertos") ? inteiro(dados, "acertos", false) : 0L);
        partida.put("erros", dados.containsKey("erros") ? inteiro(dados, "erros", false) : 0L);
        partida.put("registradoEm", agoraIso());
        return partida;
    }

    private static String texto(Map<String, Object> dados, String campo, boolean obrigatorio) {
        Object valor = dados.get(campo);
        if (valor == null) {
            if (obrigatorio) {
                throw new IllegalArgumentException("Campo obrigatório ausente: '" + campo + "'");
            }
            return "";
        }
        if (!(valor instanceof String)) {
            throw new IllegalArgumentException("'" + campo + "' deve ser texto");
        }
        return ((String) valor).trim();
    }

    private static long inteiro(Map<String, Object> dados, String campo, boolean obrigatorio) {
        Object valor = dados.get(campo);
        if (valor == null && !obrigatorio) {
            return 0;
        }
        if (!(valor instanceof Long) || (Long) valor < 0) {
            throw new IllegalArgumentException("'" + campo + "' é obrigatório e deve ser um número inteiro maior ou igual a 0");
        }
        return (Long) valor;
    }

    // ================================================================== GET /api/partidas

    private static void listar(HttpExchange troca, String consulta) throws IOException {
        Map<String, String> parametros = lerParametros(consulta);
        String ordem = parametros.getOrDefault("ordem", "recentes");
        int limite;
        try {
            limite = Integer.parseInt(parametros.getOrDefault("limite", String.valueOf(LIMITE_PADRAO)));
        } catch (NumberFormatException e) {
            responderErro(troca, 400, "'limite' deve ser um número");
            return;
        }
        limite = Math.max(1, Math.min(LIMITE_MAXIMO, limite));

        Comparator<Map<String, Object>> comparador;
        if (ordem.equals("recentes")) {
            // Mais recente primeiro (pela data em que a partida foi jogada).
            comparador = Comparator.comparing(ServidorPartidas::instante).reversed();
        } else if (ordem.equals("pontuacao")) {
            // Maior pontuação primeiro; no empate, quem fez antes fica na frente.
            comparador = Comparator.<Map<String, Object>>comparingLong(p -> (Long) p.get("pontuacao")).reversed()
                    .thenComparing(ServidorPartidas::instante);
        } else {
            responderErro(troca, 400, "'ordem' deve ser 'recentes' ou 'pontuacao'");
            return;
        }

        List<Map<String, Object>> copia;
        synchronized (partidas) {
            copia = new ArrayList<>(partidas);
        }
        if (ordem.equals("recentes")) {
            // Partidas com o mesmo horário (precisão de segundos): a registrada por último vem antes.
            // A ordenação é estável, então basta inverter a ordem de chegada antes de ordenar.
            Collections.reverse(copia);
        }
        copia.sort(comparador);
        List<Map<String, Object>> pagina = copia.subList(0, Math.min(limite, copia.size()));

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("ordem", ordem);
        resposta.put("limite", limite);
        resposta.put("total", copia.size());
        resposta.put("partidas", pagina);
        responder(troca, 200, resposta);
    }

    private static OffsetDateTime instante(Map<String, Object> partida) {
        try {
            return OffsetDateTime.parse((String) partida.get("data"));
        } catch (RuntimeException e) {
            return OffsetDateTime.MIN;
        }
    }

    private static Map<String, String> lerParametros(String consulta) {
        Map<String, String> parametros = new LinkedHashMap<>();
        if (consulta == null || consulta.isEmpty()) {
            return parametros;
        }
        for (String par : consulta.split("&")) {
            int igual = par.indexOf('=');
            String chave = igual < 0 ? par : par.substring(0, igual);
            String valor = igual < 0 ? "" : par.substring(igual + 1);
            parametros.put(URLDecoder.decode(chave, StandardCharsets.UTF_8),
                    URLDecoder.decode(valor, StandardCharsets.UTF_8).trim().toLowerCase());
        }
        return parametros;
    }

    // ================================================================== persistência

    @SuppressWarnings("unchecked")
    private static void carregar() throws IOException {
        if (!Files.exists(ARQUIVO_DADOS)) {
            return;
        }
        String conteudo = Files.readString(ARQUIVO_DADOS, StandardCharsets.UTF_8);
        if (conteudo.isBlank()) {
            return;
        }
        for (Object item : (List<Object>) Json.ler(conteudo)) {
            partidas.add((Map<String, Object>) item);
        }
    }

    /** Grava num arquivo temporário e depois troca, para nunca deixar o arquivo pela metade. */
    private static void salvar() {
        try {
            Files.createDirectories(ARQUIVO_DADOS.getParent());
            Path temporario = ARQUIVO_DADOS.resolveSibling("partidas.json.tmp");
            Files.writeString(temporario, Json.escrever(partidas, true), StandardCharsets.UTF_8);
            try {
                Files.move(temporario, ARQUIVO_DADOS, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporario, ARQUIVO_DADOS, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            log("!! Não foi possível salvar " + ARQUIVO_DADOS.toAbsolutePath() + ": " + e.getMessage());
        }
    }

    // ================================================================== HTTP

    /** Lê o corpo da requisição. Devolve {@code null} se ele passar de {@link #TAMANHO_MAXIMO_CORPO}. */
    private static String lerCorpo(InputStream entrada) throws IOException {
        try (InputStream in = entrada) {
            byte[] bytes = in.readNBytes(TAMANHO_MAXIMO_CORPO + 1);
            if (bytes.length > TAMANHO_MAXIMO_CORPO) {
                return null;
            }
            return new String(bytes, StandardCharsets.UTF_8).trim();
        }
    }

    private static void responder(HttpExchange troca, int codigo, Object json) throws IOException {
        byte[] bytes = Json.escrever(json, true).getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        troca.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        troca.sendResponseHeaders(codigo, bytes.length);
        try (OutputStream saida = troca.getResponseBody()) {
            saida.write(bytes);
        }
        String resumo = Json.escrever(json, false);
        if (resumo.length() > 400) {
            resumo = resumo.substring(0, 400) + "…";
        }
        log("-> " + codigo + "  " + resumo);
    }

    private static void responderErro(HttpExchange troca, int codigo, String mensagem) throws IOException {
        Map<String, Object> erro = new LinkedHashMap<>();
        erro.put("erro", mensagem);
        responder(troca, codigo, erro);
    }

    // ================================================================== utilidades

    private static String agoraIso() {
        return OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString();
    }

    /**
     * Prepara um texto vindo do cliente para o console: troca quebras de linha e outros caracteres
     * de controle por espaço (assim ninguém forja linhas falsas no log) e corta textos longos.
     */
    private static String paraLog(String texto) {
        String limpo = texto.replaceAll("\\p{Cntrl}+", " ");
        return limpo.length() > 2000 ? limpo.substring(0, 2000) + "…" : limpo;
    }

    private static void log(String mensagem) {
        System.out.println("[" + LocalTime.now().format(HORA_LOG) + "] " + mensagem);
    }

    private static void mostrarBoasVindas(int porta, String endereco) {
        System.out.println();
        System.out.println("  ==============================================");
        System.out.println("   Caça-Estrelas WebService rodando na porta " + porta);
        System.out.println("  ==============================================");
        System.out.println("   Partidas carregadas: " + partidas.size() + "  (" + ARQUIVO_DADOS.toAbsolutePath() + ")");
        System.out.println();
        System.out.println("   Neste computador:  http://localhost:" + porta + "/api/status");
        System.out.println("   No emulador:       http://10.0.2.2:" + porta);
        if (endereco.equals("0.0.0.0")) {
            for (String ip : ipsDaRedeLocal()) {
                System.out.println("   No celular (Wi-Fi): http://" + ip + ":" + porta);
            }
        } else {
            System.out.println("   (modo --local: celulares na rede não conseguem acessar)");
        }
        System.out.println();
        System.out.println("   Pressione Ctrl+C para encerrar.");
        System.out.println();
    }

    private static List<String> ipsDaRedeLocal() {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            for (NetworkInterface rede : Collections.list(interfaces)) {
                if (!rede.isUp() || rede.isLoopback() || rede.isVirtual()) {
                    continue;
                }
                for (InetAddress ip : Collections.list(rede.getInetAddresses())) {
                    if (ip instanceof Inet4Address && ip.isSiteLocalAddress()) {
                        ips.add(ip.getHostAddress());
                    }
                }
            }
        } catch (IOException e) {
            // sem lista de IPs: o resto funciona normalmente
        }
        return ips;
    }

    // ================================================================== JSON (leitor e escritor mínimos)

    /**
     * Leitor/escritor de JSON simples, para não depender de bibliotecas externas.
     * Objetos viram {@code Map}, listas viram {@code List}, números inteiros viram {@code Long}.
     */
    static final class Json {

        /** Uma partida tem só 1 nível; o limite evita estouro de pilha com algo como [[[[…]]]]. */
        private static final int PROFUNDIDADE_MAXIMA = 32;

        private final String texto;
        private int pos;
        private int profundidade;

        private Json(String texto) {
            this.texto = texto;
        }

        static Object ler(String texto) {
            Json leitor = new Json(texto == null ? "" : texto);
            leitor.pularEspacos();
            Object valor = leitor.valor();
            leitor.pularEspacos();
            if (leitor.pos != leitor.texto.length()) {
                throw leitor.erro("conteúdo inesperado após o fim do JSON");
            }
            return valor;
        }

        private Object valor() {
            if (pos >= texto.length()) {
                throw erro("JSON vazio ou incompleto");
            }
            char c = texto.charAt(pos);
            switch (c) {
                case '{':
                case '[':
                    if (++profundidade > PROFUNDIDADE_MAXIMA) {
                        throw erro("JSON aninhado demais (máximo de " + PROFUNDIDADE_MAXIMA + " níveis)");
                    }
                    Object composto = c == '{' ? objeto() : lista();
                    profundidade--;
                    return composto;
                case '"':
                    return textoEntreAspas();
                case 't':
                    return palavra("true", Boolean.TRUE);
                case 'f':
                    return palavra("false", Boolean.FALSE);
                case 'n':
                    return palavra("null", null);
                default:
                    if (c == '-' || Character.isDigit(c)) {
                        return numero();
                    }
                    throw erro("caractere inesperado '" + c + "'");
            }
        }

        private Map<String, Object> objeto() {
            Map<String, Object> mapa = new LinkedHashMap<>();
            pos++; // {
            pularEspacos();
            if (proximo('}')) {
                return mapa;
            }
            while (true) {
                pularEspacos();
                if (pos >= texto.length() || texto.charAt(pos) != '"') {
                    throw erro("esperava o nome de um campo entre aspas");
                }
                String chave = textoEntreAspas();
                pularEspacos();
                if (!proximo(':')) {
                    throw erro("esperava ':'");
                }
                pularEspacos();
                mapa.put(chave, valor());
                pularEspacos();
                if (proximo('}')) {
                    return mapa;
                }
                if (!proximo(',')) {
                    throw erro("esperava ',' ou '}'");
                }
            }
        }

        private List<Object> lista() {
            List<Object> itens = new ArrayList<>();
            pos++; // [
            pularEspacos();
            if (proximo(']')) {
                return itens;
            }
            while (true) {
                pularEspacos();
                itens.add(valor());
                pularEspacos();
                if (proximo(']')) {
                    return itens;
                }
                if (!proximo(',')) {
                    throw erro("esperava ',' ou ']'");
                }
            }
        }

        private String textoEntreAspas() {
            StringBuilder sb = new StringBuilder();
            pos++; // "
            while (pos < texto.length()) {
                char c = texto.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= texto.length()) {
                        break;
                    }
                    char e = texto.charAt(pos++);
                    switch (e) {
                        case 'n': sb.append('\n'); break;
                        case 't': sb.append('\t'); break;
                        case 'r': sb.append('\r'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'u':
                            if (pos + 4 > texto.length()) {
                                throw erro("escape \\u incompleto");
                            }
                            sb.append((char) Integer.parseInt(texto.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default: sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw erro("texto sem aspas de fechamento");
        }

        private Object numero() {
            int inicio = pos;
            if (texto.charAt(pos) == '-') {
                pos++;
            }
            while (pos < texto.length() && "0123456789.eE+-".indexOf(texto.charAt(pos)) >= 0) {
                pos++;
            }
            String bruto = texto.substring(inicio, pos);
            try {
                if (bruto.contains(".") || bruto.contains("e") || bruto.contains("E")) {
                    double d = Double.parseDouble(bruto);
                    return d == Math.rint(d) && Math.abs(d) < 1e15 ? (Object) (long) d : (Object) d;
                }
                return Long.parseLong(bruto);
            } catch (NumberFormatException e) {
                throw erro("número inválido '" + bruto + "'");
            }
        }

        private Object palavra(String esperada, Object valor) {
            if (!texto.startsWith(esperada, pos)) {
                throw erro("esperava '" + esperada + "'");
            }
            pos += esperada.length();
            return valor;
        }

        private boolean proximo(char c) {
            if (pos < texto.length() && texto.charAt(pos) == c) {
                pos++;
                return true;
            }
            return false;
        }

        private void pularEspacos() {
            while (pos < texto.length() && Character.isWhitespace(texto.charAt(pos))) {
                pos++;
            }
        }

        private IllegalArgumentException erro(String mensagem) {
            return new IllegalArgumentException(mensagem + " (posição " + pos + ")");
        }

        static String escrever(Object valor, boolean bonito) {
            StringBuilder sb = new StringBuilder();
            escrever(sb, valor, bonito, 0);
            return sb.toString();
        }

        @SuppressWarnings("unchecked")
        private static void escrever(StringBuilder sb, Object valor, boolean bonito, int nivel) {
            if (valor == null) {
                sb.append("null");
            } else if (valor instanceof String) {
                escreverTexto(sb, (String) valor);
            } else if (valor instanceof Number || valor instanceof Boolean) {
                sb.append(valor);
            } else if (valor instanceof Map) {
                Map<String, Object> mapa = (Map<String, Object>) valor;
                if (mapa.isEmpty()) {
                    sb.append("{}");
                    return;
                }
                sb.append('{');
                boolean primeiro = true;
                for (Map.Entry<String, Object> campo : mapa.entrySet()) {
                    if (!primeiro) {
                        sb.append(',');
                    }
                    primeiro = false;
                    quebrarLinha(sb, bonito, nivel + 1);
                    escreverTexto(sb, campo.getKey());
                    sb.append(bonito ? ": " : ":");
                    escrever(sb, campo.getValue(), bonito, nivel + 1);
                }
                quebrarLinha(sb, bonito, nivel);
                sb.append('}');
            } else if (valor instanceof List) {
                List<Object> lista = (List<Object>) valor;
                if (lista.isEmpty()) {
                    sb.append("[]");
                    return;
                }
                sb.append('[');
                for (int i = 0; i < lista.size(); i++) {
                    if (i > 0) {
                        sb.append(',');
                    }
                    quebrarLinha(sb, bonito, nivel + 1);
                    escrever(sb, lista.get(i), bonito, nivel + 1);
                }
                quebrarLinha(sb, bonito, nivel);
                sb.append(']');
            } else {
                escreverTexto(sb, valor.toString());
            }
        }

        private static void quebrarLinha(StringBuilder sb, boolean bonito, int nivel) {
            if (bonito) {
                sb.append('\n');
                sb.append("  ".repeat(nivel));
            }
        }

        private static void escreverTexto(StringBuilder sb, String s) {
            sb.append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default:
                        if (c < 0x20) {
                            sb.append(String.format("\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                }
            }
            sb.append('"');
        }
    }
}

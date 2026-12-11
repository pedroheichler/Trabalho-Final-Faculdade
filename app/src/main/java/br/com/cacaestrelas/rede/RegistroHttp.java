package br.com.cacaestrelas.rede;

/**
 * Uma chamada HTTP feita pelo app: o que foi enviado, o que voltou e quanto tempo levou.
 * Exibida na tela "Chamadas HTTP" e também impressa no Logcat (tag {@value ClienteHttp#TAG}).
 */
public final class RegistroHttp {

    private final long momento;
    private final String metodo;
    private final String url;
    private final String corpoEnviado;
    private final int codigoResposta;
    private final String corpoRecebido;
    private final String erro;
    private final long duracaoMs;

    public RegistroHttp(long momento, String metodo, String url, String corpoEnviado,
                        int codigoResposta, String corpoRecebido, String erro, long duracaoMs) {
        this.momento = momento;
        this.metodo = metodo;
        this.url = url;
        this.corpoEnviado = corpoEnviado;
        this.codigoResposta = codigoResposta;
        this.corpoRecebido = corpoRecebido;
        this.erro = erro;
        this.duracaoMs = duracaoMs;
    }

    public long getMomento() {
        return momento;
    }

    public String getMetodo() {
        return metodo;
    }

    public String getUrl() {
        return url;
    }

    /** JSON enviado no corpo (só no POST), ou {@code null}. */
    public String getCorpoEnviado() {
        return corpoEnviado;
    }

    /** Código HTTP da resposta, ou -1 se não houve resposta (falha de conexão). */
    public int getCodigoResposta() {
        return codigoResposta;
    }

    public String getCorpoRecebido() {
        return corpoRecebido;
    }

    /** Descrição da falha de rede, ou {@code null} se houve resposta. */
    public String getErro() {
        return erro;
    }

    public long getDuracaoMs() {
        return duracaoMs;
    }

    public boolean isSucesso() {
        return codigoResposta >= 200 && codigoResposta < 300;
    }
}

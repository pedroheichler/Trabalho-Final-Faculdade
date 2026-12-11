package br.com.cacaestrelas.rede;

/**
 * Falha numa chamada ao WebService, com uma mensagem pronta para mostrar ao jogador.
 */
public final class ErroServico extends Exception {

    /** Código HTTP da resposta, ou {@link #SEM_RESPOSTA} quando não houve conexão. */
    private final int codigoHttp;

    public static final int SEM_RESPOSTA = -1;

    public ErroServico(String mensagem, int codigoHttp) {
        super(mensagem);
        this.codigoHttp = codigoHttp;
    }

    public int getCodigoHttp() {
        return codigoHttp;
    }

    /**
     * Vale a pena tentar de novo mais tarde? Sim quando não houve resposta (servidor desligado,
     * sem rede) ou quando o erro foi do servidor (5xx). Erros 4xx indicam dado inválido.
     */
    public boolean isTemporario() {
        return codigoHttp == SEM_RESPOSTA || codigoHttp >= 500;
    }
}

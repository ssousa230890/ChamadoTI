package br.com.chamadoti.domain.chamado;
public enum TipoChamado {
    INCIDENTE("INC"), REQUISICAO_SERVICO("REQ"), DUVIDA("DUV");
    private final String prefixo;
    TipoChamado(String prefixo) { this.prefixo=prefixo; }
    public String protocolo(int ano,long numero) { return "%s-%d-%04d".formatted(prefixo,ano,numero); }
}

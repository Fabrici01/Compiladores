import java.util.List;

public final class Simbolo {
    private final String nome;
    private final Categoria categoria;
    private final Tipo tipo;
    private final int linha;
    private List<Tipo> parametros = List.of();   // so para PROCEDIMENTO e FUNCAO
    private String escopo = "-";
    private boolean usado;
    private Token declaracao;

    public Simbolo(String nome, Categoria categoria, Tipo tipo, int linha){
        this.nome = nome;
        this.categoria = categoria;
        this.tipo = tipo;
        this.linha = linha;
    }

    public Simbolo(String nome, Categoria categoria){
        this.nome = nome;
        this.categoria = categoria;
        this.tipo = Tipo.VAZIO;
        this.linha = 0;
    }

    public String getNome(){
        return this.nome;
    }

    public Categoria getCategoria(){
        return this.categoria;
    }

    public Tipo getTipo(){
        return this.tipo;
    }

    public int getLinha(){
        return this.linha;
    }

    public List<Tipo> getParametros(){ return parametros; }
    public void setParametros(List<Tipo> p){ this.parametros = p; }
    public String getEscopo(){ return escopo; }
    public void setEscopo(String e){ this.escopo = e; }
    public boolean foiUsado(){ return usado; }
    public void marcarUsado(){ this.usado = true; }
    public Token getDeclaracao(){ return declaracao; }
    public void setDeclaracao(Token t){ this.declaracao = t; }

    public String getPrimeiraLinha(){
        if(this.linha <= 0){
            return "-";
        }

        return String.valueOf(this.linha);
    }
}

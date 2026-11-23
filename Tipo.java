import java.util.*;

public final class Tipo {
    public static final Tipo INTEGER = new Tipo("INTEGER");
    public static final Tipo REAL    = new Tipo("REAL");
    public static final Tipo CHAR    = new Tipo("CHAR");
    public static final Tipo STRING  = new Tipo("STRING");
    public static final Tipo BOOLEAN = new Tipo("BOOLEAN");
    public static final Tipo ERRO    = new Tipo("ERRO");
    public static final Tipo VAZIO   = new Tipo("VAZIO");

    private final String nome;
    private final List<String> constantes;   // só para enumeração
    private final Map<String, Tipo> campos;  // só para registro

    private Tipo(String nome){ this(nome, null, null); }
    private Tipo(String nome, List<String> constantes, Map<String, Tipo> campos){
        this.nome = nome; this.constantes = constantes; this.campos = campos;
    }

    public static Tipo enumeracao(String nome, List<String> constantes){
        return new Tipo(nome, constantes, null);
    }
    public static Tipo registro(String nome, Map<String, Tipo> campos){
        return new Tipo(nome, null, campos);
    }

    public boolean ehNumerico(){ return this == INTEGER || this == REAL; }
    public boolean ehTexto(){ return this == CHAR || this == STRING; }
    public boolean ehEnumeracao(){ return constantes != null; }
    public boolean ehRegistro(){ return campos != null; }
    public Tipo campo(String nomeCampo){ return campos.get(nomeCampo.toUpperCase()); }

    @Override public String toString(){ return nome; }
}
